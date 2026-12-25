package app.fittrack

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.fittrack.system.Crashes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowActivityManager.ApplicationExitInfoBuilder
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CrashesTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Before
    fun clean() {
        File(ctx.filesDir, "errors.txt").delete()
        Crashes.install(ctx)
    }

    @Test
    fun theLastExitsAreListedWithTheirReasons() {
        val am = shadowOf(ctx.getSystemService(ActivityManager::class.java))
        am.addApplicationExitInfo(
            ApplicationExitInfoBuilder.newBuilder().setProcessName(ctx.packageName).setReason(ApplicationExitInfo.REASON_CRASH)
                .setTimestamp(1_000L).setDescription("crash").build(),
        )
        am.addApplicationExitInfo(
            ApplicationExitInfoBuilder.newBuilder().setProcessName(ctx.packageName).setReason(ApplicationExitInfo.REASON_USER_REQUESTED)
                .setTimestamp(2_000L).setDescription("remove task").build(),
        )
        val exits = Crashes.exits(ctx)
        // Newest first.
        assertEquals(listOf("Force stopped or swiped away", "Crashed"), exits.map { it.reason })
        assertEquals("Can't write to the…", Crashes.short("Can't write to the backup folder", 20))
        val report = Crashes.report(ctx, "2.5.2")
        assertTrue(report.startsWith("FitTrack 2.5.2"))
        assertTrue("remove task" in report && "Crashed" in report)
    }

    @Test
    fun anErrorInBackgroundWorkIsRecordedAndTheAppKeepsRunning() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + Crashes.background)
        runBlocking { scope.launch { error("backup folder is gone") }.join() }
        val errors = Crashes.errors(ctx)
        assertTrue(errors, "Error, kept running" in errors && "backup folder is gone" in errors)
        // The newest error comes first, and the record stays small.
        Crashes.record(ctx, IllegalStateException("second"), "Crashed on main")
        assertTrue(Crashes.errors(ctx).indexOf("second") < Crashes.errors(ctx).indexOf("backup folder is gone"))
        repeat(40) { Crashes.record(ctx, RuntimeException("x".repeat(2000)), "Crashed on main") }
        assertTrue(Crashes.errors(ctx).length <= 30_000)
        assertTrue("backup folder is gone" in Crashes.report(ctx, "2.5.2") || Crashes.report(ctx, "2.5.2").length > 1000)
    }
}
