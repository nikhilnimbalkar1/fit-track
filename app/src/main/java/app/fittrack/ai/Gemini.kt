package app.fittrack.ai

import android.util.Base64
import app.fittrack.data.AppData
import app.fittrack.data.DEFAULT_MODEL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.random.Random

class AiError(message: String) : Exception(message)

/** One HTTP answer: status code and body. */
data class Reply(val code: Int, val body: String)

/** How requests reach Google; swapped out in tests. */
interface GeminiTransport {
    /** Throws IOException when the network fails. */
    fun generate(model: String, key: String, body: String, timeoutMs: Int): Reply
    fun listModels(key: String): Reply
}

object HttpTransport : GeminiTransport {
    private const val BASE = "https://generativelanguage.googleapis.com/v1beta/models"

    private fun call(url: String, key: String, body: String?, timeoutMs: Int): Reply {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = timeoutMs
            conn.setRequestProperty("x-goog-api-key", key)
            if (body != null) {
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            return Reply(code, text)
        } finally {
            conn.disconnect()
        }
    }

    override fun generate(model: String, key: String, body: String, timeoutMs: Int) =
        call("$BASE/" + URLEncoder.encode(model, "UTF-8") + ":generateContent", key, body, timeoutMs)

    override fun listModels(key: String) = call("$BASE?pageSize=200", key, null, 20_000)
}

/**
 * Calls the Gemini API straight from the phone with the person's own key.
 *
 * Google answers 503 when a model is overloaded and 429 when its quota is used up; both are about that one model.
 * So each request retries with growing, jittered waits, then moves on to the backup model, then to other Flash
 * models the key can use (looked up once with models.list). Only bad keys and bad requests stop it at once.
 */
object Gemini {
    var transport: GeminiTransport = HttpTransport
    var sleep: suspend (Long) -> Unit = { delay(it) }

    /** The model that answered last; the UI can mention a backup was used. */
    @Volatile var lastModel: String? = null

    @Volatile private var discovered: List<String>? = null

    /** The thinking setting each model accepted, so a model that refuses one isn't asked twice. */
    private val thinkingFor = java.util.concurrent.ConcurrentHashMap<String, String>()

    /**
     * How much the model may think before answering. Thinking is most of the wait on Flash models, and food
     * estimates don't need it: Gemini 3 takes thinkingLevel "minimal" (some newer Flash models only "low"),
     * Gemini 2.5 Flash takes a budget of 0. "none" leaves the model's own default.
     */
    internal fun firstThinking(model: String, speed: String): String = when {
        speed == "thorough" -> "none"
        thinkingFor[model] != null -> thinkingFor.getValue(model)
        "2.5-pro" in model || "1.5" in model || "2.0" in model -> "none"
        "2.5" in model -> "budget0"
        else -> "minimal"
    }

    private fun lessStrict(t: String) = when (t) { "minimal" -> "low"; "low", "budget0" -> "none"; else -> null }

    internal fun body(prompt: String, images: List<ByteArray>, thinking: String): String {
        val parts = JSONArray().put(JSONObject().put("text", prompt))
        for (image in images) {
            parts.put(JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", Base64.encodeToString(image, Base64.NO_WRAP))))
        }
        val config = JSONObject().put("responseMimeType", "application/json")
        when (thinking) {
            "minimal", "low" -> config.put("thinkingConfig", JSONObject().put("thinkingLevel", thinking))
            "budget0" -> config.put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
        }
        return JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
            .put("generationConfig", config)
            .toString()
    }

    private fun clean(m: String) = m.trim().removePrefix("models/")

    /** Flash models the key can call, newest-looking first; the "-latest" aliases lead. */
    fun pickFallbacks(listJson: String): List<String> {
        val arr = runCatching { JSONObject(listJson).optJSONArray("models") }.getOrNull() ?: return emptyList()
        val skip = listOf("image", "tts", "audio", "live", "embedding", "thinking", "exp", "native", "computer", "robotics", "veo", "imagen", "learnlm", "8b")
        val names = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.filter { m ->
            val methods = m.optJSONArray("supportedGenerationMethods")
            methods != null && (0 until methods.length()).any { methods.optString(it) == "generateContent" }
        }.map { clean(it.optString("name")) }.filter { n -> n.startsWith("gemini") && "flash" in n && skip.none { it in n } }
        fun version(n: String) = Regex("gemini-(\\d+(?:\\.\\d+)?)").find(n)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
        return names.sortedWith(
            compareByDescending<String> { it.endsWith("-latest") }
                .thenBy { "preview" in it }
                .thenByDescending { version(it) }
                .thenBy { "lite" in it },
        ).distinct()
    }

    private fun backoff(attempt: Int): Long = 1000L * (1 shl attempt) + Random.nextLong(0, 400)

    private fun errorMessage(r: Reply): String = runCatching { JSONObject(r.body).getJSONObject("error").getString("message") }.getOrDefault("")

    /** Asks [prompt] about [images] (JPEGs, sent in this order after the text). */
    suspend fun ask(d: AppData, prompt: String, images: List<ByteArray> = emptyList()): JSONObject = withContext(Dispatchers.IO) {
        val key = d.apiKey.trim()
        if (key.isEmpty()) throw AiError("Add your Gemini API key in Settings → AI assistant first.")
        val timeout = if (images.isNotEmpty()) 60_000 else 40_000
        val speed = d.aiSpeed

        val primary = clean(d.model).ifEmpty { DEFAULT_MODEL }
        val backup = clean(d.fallbackModel)
        val chain = if (speed == "fastest" && backup.isNotEmpty()) mutableListOf(backup, primary) else mutableListOf(primary).also { if (backup.isNotEmpty()) it += backup }
        val chain0 = chain.distinct(); chain.clear(); chain += chain0
        var discoveryDone = false
        var busy = 0
        var networkFailures = 0
        var lastStatus = ""
        var i = 0
        while (i < chain.size && i < 4) {
            val model = chain[i]
            val tries = if (i == 0) 3 else 2
            var thinking = firstThinking(model, speed)
            var attempt = 0
            attempts@ while (attempt < tries) {
                val r = try {
                    transport.generate(model, key, body(prompt, images, thinking), timeout)
                } catch (e: IOException) {
                    networkFailures++
                    if (networkFailures >= 2) throw AiError("Couldn't reach Gemini. Check your internet connection and try again.")
                    sleep(backoff(attempt))
                    attempt++
                    continue@attempts
                }
                when {
                    r.code in 200..299 -> {
                        lastModel = model
                        if (speed != "thorough") thinkingFor[model] = thinking
                        return@withContext answer(r.body)
                    }
                    // This model doesn't take that thinking setting: ask again at once with a looser one.
                    r.code == 400 && thinking != "none" && errorMessage(r).contains("thinking", ignoreCase = true) -> {
                        thinking = lessStrict(thinking) ?: "none"
                        thinkingFor[model] = thinking
                        continue@attempts
                    }
                    r.code == 400 && errorMessage(r).contains("API key", ignoreCase = true) -> throw AiError("Gemini didn't accept your API key. Check it in Settings → AI assistant.")
                    r.code == 401 || r.code == 403 -> throw AiError("Gemini didn't accept your API key. Check it in Settings → AI assistant.")
                    r.code == 404 -> {
                        lastStatus = "\"$model\" isn't available to your key"
                        break@attempts
                    }
                    r.code == 429 -> {
                        // Quota is per model, so another model is the quickest way through.
                        busy++
                        lastStatus = "out of quota"
                        break@attempts
                    }
                    r.code in 500..599 -> {
                        busy++
                        lastStatus = "overloaded"
                        if (attempt < tries - 1) sleep(backoff(attempt))
                    }
                    else -> throw AiError("Gemini error ${r.code}. ${errorMessage(r).take(140)}")
                }
                attempt++
            }
            if (i == chain.size - 1 && !discoveryDone) {
                discoveryDone = true
                val found = discovered ?: runCatching { transport.listModels(key) }.getOrNull()?.takeIf { it.code in 200..299 }?.let { pickFallbacks(it.body) }?.also { discovered = it }
                found.orEmpty().filter { it !in chain }.take(2).forEach { chain += it }
            }
            i++
        }
        throw AiError(
            when {
                busy > 0 -> "Gemini is overloaded right now. That's on Google's side, not your phone. Tried ${chain.size} model" + (if (chain.size == 1) "" else "s") + " over a few seconds. Try again in a minute; the food list and barcodes work without AI."
                else -> "Gemini couldn't answer ($lastStatus). Check the model in Settings → AI assistant."
            },
        )
    }

    private fun answer(text: String): JSONObject {
        val cand = JSONObject(text).optJSONArray("candidates")?.optJSONObject(0) ?: throw AiError("Gemini gave no answer. Try again.")
        val ps = cand.optJSONObject("content")?.optJSONArray("parts") ?: throw AiError("Gemini gave no answer (${cand.optString("finishReason")}).")
        val out = StringBuilder()
        for (i in 0 until ps.length()) {
            val p = ps.getJSONObject(i)
            if (!p.optBoolean("thought")) out.append(p.optString("text"))
        }
        return parseJson(out.toString()) ?: throw AiError("Gemini's answer couldn't be read. Try again.")
    }

    fun parseJson(s: String): JSONObject? {
        val t = s.replace("```json", "").replace("```", "")
        val i = t.indexOf('{')
        val j = t.lastIndexOf('}')
        if (i < 0 || j <= i) return null
        return runCatching { JSONObject(t.substring(i, j + 1)) }.getOrNull()
    }

    /** For tests. */
    fun reset() {
        discovered = null
        thinkingFor.clear()
        lastModel = null
    }
}
