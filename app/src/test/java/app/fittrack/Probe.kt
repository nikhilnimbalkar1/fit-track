package app.fittrack

import androidx.compose.runtime.snapshots.ObserverHandle
import androidx.compose.runtime.snapshots.Snapshot
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread

/** Temporary: what the app is busy with when a test never comes to rest. */
class Probe : TestWatcher() {
    private val said = linkedSetOf<String>()
    @Volatile private var done = false
    @Volatile private var late = false
    private var watch: ObserverHandle? = null
    private val writes = ConcurrentHashMap<Int, Int>()
    private val where = ConcurrentHashMap<Int, String>()

    fun say(s: String) { said += s }

    override fun starting(d: Description) {
        val main = Thread.currentThread()
        watch = Snapshot.registerGlobalWriteObserver { o ->
            if (late) {
                val id = System.identityHashCode(o)
                if (writes.merge(id, 1, Int::plus) == 3) where[id] = "$o\n" + Throwable().stackTrace.drop(1).take(45).joinToString("\n") { "      $it" }
            }
        }
        thread(isDaemon = true) {
            Thread.sleep(20_000)
            if (done) return@thread
            late = true
            val seen = mutableMapOf<String, Int>()
            repeat(60) {
                if (!done) {
                    seen.merge(main.stackTrace.take(70).joinToString("\n") { "      $it" }, 1, Int::plus)
                    Thread.sleep(53)
                }
            }
            late = false
            out(d).appendText("busy after 20 s\n" + seen.entries.sortedByDescending { it.value }.take(6).joinToString("\n") { "    ${it.value} times\n${it.key}" } +
                "\nwritten most\n" + writes.entries.sortedByDescending { it.value }.take(6).joinToString("\n") { "    ${it.value} times: ${where[it.key]}" } + "\n")
        }
    }

    override fun finished(d: Description) {
        done = true
        watch?.dispose()
        if (said.isNotEmpty()) out(d).appendText(said.joinToString("\n") + "\n")
    }

    private fun out(d: Description) = File("build/probe").apply { mkdirs() }.resolve("${d.testClass.simpleName}.${d.methodName}.txt")
}
