package app.fittrack

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.fittrack.data.AppData
import app.fittrack.data.Backup
import app.fittrack.data.Profile
import app.fittrack.data.Settings
import app.fittrack.data.SetupDraft
import app.fittrack.data.Store
import app.fittrack.data.StoreProblem
import app.fittrack.data.Weigh
import app.fittrack.data.readBackup
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** The one file that holds everything: a full phone, a damaged file, and putting a backup in its place. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StoreTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val file = File(ctx.filesDir, "fittrack.json")
    private val tmp = File(ctx.filesDir, "fittrack.json.tmp")
    private val spare = File(ctx.filesDir, "fittrack.json.bak")
    private val one = AppData(setupDone = true, profile = Profile(name = "Sam"), weights = listOf(Weigh("2026-12-01", 80.0)))
    private val two = one.copy(weights = one.weights + Weigh("2026-12-02", 79.8))

    /** As when the app was closed: nothing is in memory. */
    private fun close() {
        for (name in listOf("state", "trouble")) Store::class.java.getDeclaredField(name).apply { isAccessible = true }.let { (it.get(Store) as MutableStateFlow<*>).also { f -> @Suppress("UNCHECKED_CAST") (f as MutableStateFlow<Any?>).value = null } }
    }

    private fun save(d: AppData) = runBlocking { Store.update(ctx) { d } }
    private fun load() = runBlocking { Store.load(ctx) }
    private fun onDisk() = readBackup(file.readText())?.data

    @Before
    fun empty() {
        ctx.filesDir.listFiles()?.forEach { it.deleteRecursively() }
        close()
    }

    @After
    fun leaveNothing() = empty()

    @Test
    fun aNewAppIsEmptyAndSaysNothing() {
        assertEquals(AppData(), load())
        assertNull(Store.problem.value)
    }

    @Test
    fun onAFullPhoneNothingIsLostAndSavingGoesOnLater() {
        save(one)
        // Something that can't be written to, as on a phone without room.
        tmp.mkdirs()
        File(tmp, "x").writeText("x")
        save(two)
        assertEquals("the screen shows it", two, Store.data.value)
        assertEquals("and the person is told", StoreProblem.Full, Store.problem.value)
        assertEquals("what was saved before is still whole", one, onDisk())

        assertFalse(runBlocking { Store.retry(ctx) })
        tmp.deleteRecursively()
        assertTrue(runBlocking { Store.retry(ctx) })
        assertNull(Store.problem.value)
        assertEquals(two, onDisk())
        close()
        assertEquals(two, load())
    }

    @Test
    fun aDamagedFileGivesTheOneBeforeItAndIsKept() {
        save(one)
        save(two)
        val cut = file.readText().take(40)
        file.writeText(cut)
        close()
        assertEquals("one change older", one, load())
        assertNull("nothing to put right by hand", Store.problem.value)
        assertEquals(cut, Store.damaged(ctx).readText())
        save(two)
        close()
        assertEquals(two, load())
    }

    @Test
    fun aDamagedFileWithoutACopyIsSaidAndABackupPutsItRight() {
        save(one)
        file.writeText("not the data")
        spare.delete()
        close()
        assertEquals(AppData(), load())
        assertEquals(StoreProblem.Damaged, Store.problem.value)
        assertEquals("not the data", Store.damaged(ctx).readText())
        // Logging goes on, and the damaged file is still there to take out.
        save(AppData(setupDone = true))
        assertTrue(Store.damaged(ctx).exists())
        assertEquals(StoreProblem.Damaged, Store.problem.value)

        runBlocking { Store.restore(ctx, backup(two)) }
        assertEquals(two, Store.data.value)
        assertNull(Store.problem.value)
        assertFalse(Store.damaged(ctx).exists())
    }

    @Test
    fun cutOffWhileSavingTheNewestIsFound() {
        save(one)
        save(two)
        // The phone went off after the old file was moved away and before the new one was in its place.
        file.renameTo(tmp)
        close()
        assertEquals(two, load())
        assertNull(Store.problem.value)
    }

    private fun backup(d: AppData): Backup = readBackup(Store.export(d))!!

    @Test
    fun aBackupReplacesTheDataButNotWhatBelongsToThisPhone() {
        val here = one.copy(apiKey = "key", model = "my-model", settings = Settings(backupUri = "content://folder", lastBackup = "2026-12-20", lockPhoto = "mine.jpg", waterGoal = 6))
        save(here)
        val there = two.copy(setupDone = false, setup = SetupDraft(step = 3), settings = Settings(backupUri = "content://other", lockPhoto = "theirs.jpg", waterGoal = 12))
        val change = runBlocking { Store.restore(ctx, backup(there)) }
        val now = Store.data.value!!
        assertEquals(two.weights, now.weights)
        assertEquals(12, now.settings.waterGoal)
        assertEquals(listOf("key", "my-model"), listOf(now.apiKey, now.model))
        assertEquals(listOf("content://folder", "2026-12-20", "mine.jpg"), listOf(now.settings.backupUri, now.settings.lastBackup, now.settings.lockPhoto))
        assertTrue("no setup for data that's in use", now.setupDone && now.setup == null)

        val kept = Store.beforeRestore(ctx).readText()
        assertFalse("the key isn't written to it", "\"key\"" in kept)
        assertEquals(here.weights, readBackup(kept)!!.data.weights)
        runBlocking { Store.undo(ctx, change) }
        assertEquals(here, Store.data.value)
    }

    @Test
    fun startingOverLeavesNothingBehind() {
        save(one.copy(apiKey = "key"))
        save(two.copy(apiKey = "key"))
        runBlocking { Store.restore(ctx, backup(one)) }
        assertTrue(spare.exists() && Store.beforeRestore(ctx).exists())
        runBlocking { Store.reset(ctx) }
        assertEquals(AppData(apiKey = "key"), Store.data.value)
        assertTrue("Sam" !in ctx.filesDir.walk().filter { it.isFile }.joinToString { it.readText() })
        close()
        assertEquals(AppData(apiKey = "key"), load())
    }

    @Test
    fun aChangeThatChangesNothingIsntSaved() {
        save(one)
        val at = file.lastModified() - 10_000
        file.setLastModified(at)
        val c = runBlocking { Store.change(ctx) { it.copy() } }
        assertEquals(at / 1000, file.lastModified() / 1000)
        assertFalse("nothing to take back", runBlocking { Store.undo(ctx, c) })
    }
}
