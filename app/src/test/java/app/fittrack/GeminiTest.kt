package app.fittrack

import app.fittrack.ai.AiError
import app.fittrack.ai.Gemini
import app.fittrack.ai.GeminiTransport
import app.fittrack.ai.Prompts
import app.fittrack.ai.Reply
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.Dishes
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

/** Retries, backup model and model discovery when Gemini is overloaded (503) or out of quota (429). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GeminiTest {
    private val ok = Reply(200, """{"candidates":[{"content":{"parts":[{"text":"{\"ok\":true}"}]}}]}""")
    private val busy = Reply(503, """{"error":{"code":503,"message":"The model is overloaded. Please try again later.","status":"UNAVAILABLE"}}""")
    private val quota = Reply(429, """{"error":{"code":429,"message":"Resource exhausted","status":"RESOURCE_EXHAUSTED"}}""")
    private val list = Reply(
        200,
        """{"models":[
            {"name":"models/gemini-3.5-pro","supportedGenerationMethods":["generateContent"]},
            {"name":"models/gemini-3.1-flash-lite","supportedGenerationMethods":["generateContent"]},
            {"name":"models/gemini-3.5-flash","supportedGenerationMethods":["generateContent","countTokens"]},
            {"name":"models/gemini-3.5-flash-image-preview","supportedGenerationMethods":["generateContent"]},
            {"name":"models/gemini-embedding-001","supportedGenerationMethods":["embedContent"]},
            {"name":"models/gemini-flash-lite-latest","supportedGenerationMethods":["generateContent"]},
            {"name":"models/gemini-flash-latest","supportedGenerationMethods":["generateContent"]}
        ]}""",
    )

    private val calls = mutableListOf<String>()
    private val sleeps = mutableListOf<Long>()
    private var listed = 0
    private val d = AppData(apiKey = "k", model = "gemini-flash-latest", fallbackModel = "gemini-flash-lite-latest")

    private fun fake(vararg answers: Pair<String, Any>) {
        val queue = answers.toMutableList()
        Gemini.transport = object : GeminiTransport {
            override fun generate(model: String, key: String, body: String, timeoutMs: Int): Reply {
                calls += model
                val i = queue.indexOfFirst { it.first == model || it.first == "*" }
                val a = if (i >= 0) queue.removeAt(i).second else busy
                if (a is IOException) throw a
                return a as Reply
            }

            override fun listModels(key: String): Reply {
                listed++
                return list
            }
        }
    }

    @Before
    fun setUp() {
        Gemini.reset()
        Gemini.sleep = { sleeps += it }
    }

    @After
    fun tearDown() = Gemini.reset()

    @Test
    fun retriesTheSameModelWithGrowingWaits() = runBlocking {
        fake("gemini-flash-latest" to busy, "gemini-flash-latest" to busy, "gemini-flash-latest" to ok)
        assertTrue(Gemini.ask(d, "hi").getBoolean("ok"))
        assertEquals(List(3) { "gemini-flash-latest" }, calls)
        assertEquals(2, sleeps.size)
        assertTrue("about 1 s, then about 2 s", sleeps[0] in 1000..1400 && sleeps[1] in 2000..2400)
        assertEquals("gemini-flash-latest", Gemini.lastModel)
    }

    @Test
    fun movesToTheBackupModelWhenOverloaded() = runBlocking {
        fake("gemini-flash-lite-latest" to ok)
        assertTrue(Gemini.ask(d, "hi").getBoolean("ok"))
        assertEquals(listOf("gemini-flash-latest", "gemini-flash-latest", "gemini-flash-latest", "gemini-flash-lite-latest"), calls)
        assertEquals("gemini-flash-lite-latest", Gemini.lastModel)
    }

    @Test
    fun outOfQuotaSwitchesModelAtOnce() = runBlocking {
        fake("gemini-flash-latest" to quota, "gemini-flash-lite-latest" to ok)
        Gemini.ask(d, "hi")
        assertEquals(listOf("gemini-flash-latest", "gemini-flash-lite-latest"), calls)
        assertTrue(sleeps.isEmpty())
    }

    @Test
    fun findsOtherFlashModelsWhenBothAreBusy() = runBlocking {
        fake("gemini-3.5-flash" to ok)
        Gemini.ask(d, "hi")
        assertEquals(1, listed)
        assertEquals("gemini-3.5-flash", calls.last())
        assertEquals("gemini-3.5-flash", Gemini.lastModel)
    }

    @Test
    fun givesUpWithAClearMessage() = runBlocking {
        fake()
        try {
            Gemini.ask(d, "hi")
            fail()
        } catch (e: AiError) {
            assertTrue(e.message!!, e.message!!.contains("overloaded") && e.message!!.contains("Google"))
        }
        assertEquals("3 + 2 + 2 + 2 tries over four models", 9, calls.size)
        assertEquals(listOf("gemini-flash-latest", "gemini-flash-lite-latest", "gemini-3.5-flash", "gemini-3.1-flash-lite"), calls.distinct())
    }

    @Test
    fun aBadKeyStopsAtOnce() = runBlocking {
        fake("*" to Reply(403, """{"error":{"message":"Permission denied"}}"""))
        try {
            Gemini.ask(d, "hi")
            fail()
        } catch (e: AiError) {
            assertTrue(e.message!!.contains("API key"))
        }
        assertEquals(1, calls.size)
    }

    @Test
    fun anUnknownModelFallsThrough() = runBlocking {
        fake("gemini-flash-latest" to Reply(404, "{}"), "gemini-flash-lite-latest" to ok)
        Gemini.ask(d, "hi")
        assertEquals(listOf("gemini-flash-latest", "gemini-flash-lite-latest"), calls)
    }

    @Test
    fun noNetworkSaysSo() = runBlocking {
        fake("*" to IOException("no route"), "*" to IOException("no route"))
        try {
            Gemini.ask(d, "hi")
            fail()
        } catch (e: AiError) {
            assertTrue(e.message!!.contains("internet"))
        }
        assertEquals(2, calls.size)
    }

    @Test
    fun picksFlashModelsNewestFirst() {
        assertEquals(
            listOf("gemini-flash-latest", "gemini-flash-lite-latest", "gemini-3.5-flash", "gemini-3.1-flash-lite"),
            Gemini.pickFallbacks(list.body),
        )
    }

    private val bodies = mutableListOf<String>()

    private fun recording(vararg answers: Reply) {
        val queue = answers.toMutableList()
        Gemini.transport = object : GeminiTransport {
            override fun generate(model: String, key: String, body: String, timeoutMs: Int): Reply {
                calls += model; bodies += body
                return if (queue.isEmpty()) ok else queue.removeAt(0)
            }
            override fun listModels(key: String): Reply = list
        }
    }

    @Test
    fun fastAsksForMinimalThinking() = runBlocking {
        recording()
        Gemini.ask(d, "hi")
        assertTrue(bodies.single().contains("\"thinkingLevel\":\"minimal\""))
    }

    @Test
    fun aModelThatRefusesMinimalGetsLowThenNoSetting() = runBlocking {
        val refuse = Reply(400, """{"error":{"code":400,"message":"Thinking level MINIMAL is not supported for this model.","status":"INVALID_ARGUMENT"}}""")
        recording(refuse, refuse.copy(body = refuse.body.replace("MINIMAL", "LOW")))
        Gemini.ask(d, "hi")
        assertEquals(3, bodies.size)
        assertTrue(bodies[1].contains("\"thinkingLevel\":\"low\""))
        assertTrue(!bodies[2].contains("thinking"))
        assertTrue(sleeps.isEmpty())
        // Remembered: the next request goes straight to what worked.
        bodies.clear()
        Gemini.ask(d, "again")
        assertTrue(!bodies.single().contains("thinking"))
    }

    @Test
    fun gemini25GetsABudgetOfZeroAndThoroughLeavesThinkingAlone() = runBlocking {
        recording()
        Gemini.ask(d.copy(model = "gemini-2.5-flash"), "hi")
        assertTrue(bodies.last().contains("\"thinkingBudget\":0"))
        Gemini.ask(d.copy(aiSpeed = "thorough"), "hi")
        assertTrue(!bodies.last().contains("thinking"))
    }

    @Test
    fun fastestTriesTheLiteModelFirst() = runBlocking {
        recording()
        Gemini.ask(d.copy(aiSpeed = "fastest"), "hi")
        assertEquals(listOf("gemini-flash-lite-latest"), calls)
    }

    private fun parts(body: String) = JSONObject(body).getJSONArray("contents").getJSONObject(0).getJSONArray("parts")

    @Test
    fun photosAreSentInOrderAfterThePrompt() = runBlocking {
        recording()
        Gemini.ask(d, "hi", listOf(byteArrayOf(1), byteArrayOf(2)))
        val ps = parts(bodies.last())
        assertEquals(3, ps.length())
        assertEquals("hi", ps.getJSONObject(0).getString("text"))
        assertEquals(listOf("AQ==", "Ag=="), (1..2).map { ps.getJSONObject(it).getJSONObject("inline_data").getString("data") })
        Gemini.ask(d, "hi")
        assertEquals(1, parts(bodies.last()).length())
    }

    private fun sized(x: Dishes) = d.copy(settings = d.settings.copy(dishes = x))

    @Test
    fun dishWidthsAreInThePhotoPromptOnlyWhenSaved() {
        val today = Day.today()
        val none = Prompts.food(d, today, "", "lunch", hasPhoto = true)
        // Nothing saved and one photo: the rules are the ones from before there were dish widths.
        assertTrue(none.contains("If unsure, lean slightly high rather than low.\n- Use kcal and grams, whole numbers."))
        assertTrue(none.contains("what is in the attached photo."))

        val some = Prompts.food(sized(Dishes(plateCm = 26, bowlCm = 12)), today, "", "lunch", hasPhoto = true)
        assertTrue(some.contains("plate 26 cm, bowl 12 cm."))
        assertTrue("a width that isn't saved isn't mentioned", !some.contains("thali"))
        assertTrue(!some.contains("two photos"))

        assertEquals("words alone have nothing to scale", Prompts.food(d, today, "2 rotis", "lunch", false), Prompts.food(sized(Dishes(26, 31, 12)), today, "2 rotis", "lunch", false))
    }

    @Test
    fun aSidePhotoIsExplainedInThePrompt() {
        val p = Prompts.food(d, Day.today(), "", "lunch", hasPhoto = true, hasSide = true)
        assertTrue(p.contains("what is in the attached photos."))
        assertTrue(p.contains("the second is from the side"))
        assertTrue(!p.contains("usual dishes"))
    }
}
