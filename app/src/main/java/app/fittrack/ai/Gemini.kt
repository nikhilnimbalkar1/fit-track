package app.fittrack.ai

import android.util.Base64
import app.fittrack.data.AppData
import app.fittrack.data.DEFAULT_MODEL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class AiError(message: String) : Exception(message)

/** Calls the Gemini API straight from the phone with the person's own key. */
object Gemini {
    suspend fun ask(d: AppData, prompt: String, image: ByteArray? = null): JSONObject = withContext(Dispatchers.IO) {
        val key = d.apiKey.trim()
        if (key.isEmpty()) throw AiError("Add your Gemini API key in Settings → AI first.")
        val model = d.model.trim().removePrefix("models/").ifEmpty { DEFAULT_MODEL }
        val parts = JSONArray().put(JSONObject().put("text", prompt))
        if (image != null) {
            parts.put(JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", Base64.encodeToString(image, Base64.NO_WRAP))))
        }
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
            .put("generationConfig", JSONObject().put("responseMimeType", "application/json"))
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/" + URLEncoder.encode(model, "UTF-8") + ":generateContent")
        val conn = url.openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 20_000
            conn.readTimeout = 90_000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.setRequestProperty("x-goog-api-key", key)
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(text).getJSONObject("error").getString("message") }.getOrDefault("")
                throw AiError(
                    when {
                        code == 400 && msg.contains("API key", ignoreCase = true) -> "Gemini didn't accept your API key. Check it in Settings → AI."
                        code == 401 || code == 403 -> "Gemini didn't accept your API key. Check it in Settings → AI."
                        code == 404 -> "Gemini model \"$model\" wasn't found. Change it in Settings → AI."
                        code == 429 -> "Gemini says too many requests. Wait a minute and try again."
                        else -> "Gemini error $code. ${msg.take(140)}"
                    }
                )
            }
            val cand = JSONObject(text).optJSONArray("candidates")?.optJSONObject(0) ?: throw AiError("Gemini gave no answer. Try again.")
            val ps = cand.optJSONObject("content")?.optJSONArray("parts") ?: throw AiError("Gemini gave no answer (${cand.optString("finishReason")}).")
            val out = StringBuilder()
            for (i in 0 until ps.length()) {
                val p = ps.getJSONObject(i)
                if (!p.optBoolean("thought")) out.append(p.optString("text"))
            }
            parseJson(out.toString()) ?: throw AiError("Gemini's answer couldn't be read. Try again.")
        } catch (e: IOException) {
            throw AiError("Couldn't reach Gemini. Check your internet connection.")
        } finally {
            conn.disconnect()
        }
    }

    fun parseJson(s: String): JSONObject? {
        val t = s.replace("```json", "").replace("```", "")
        val i = t.indexOf('{')
        val j = t.lastIndexOf('}')
        if (i < 0 || j <= i) return null
        return runCatching { JSONObject(t.substring(i, j + 1)) }.getOrNull()
    }
}
