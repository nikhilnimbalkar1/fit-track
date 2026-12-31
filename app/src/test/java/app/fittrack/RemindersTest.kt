package app.fittrack

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.Food
import app.fittrack.data.Progress
import app.fittrack.data.Settings
import app.fittrack.data.Store
import app.fittrack.data.WorkoutState
import app.fittrack.data.addWater
import app.fittrack.data.dayLog
import app.fittrack.data.withDay
import app.fittrack.system.Notify
import app.fittrack.system.Reminders
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Reminders as they show on the phone, and the alarms behind them. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RemindersTest {
    private val ctx = ApplicationProvider.getApplicationContext<Application>()
    private val nm get() = ctx.getSystemService(NotificationManager::class.java)!!
    private val today = Day.today()
    private val all = Settings(remindMeals = true, remindWorkout = true, remindWater = true, remindWeigh = true, remindReport = true)

    @Before
    fun fresh() {
        shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        Notify.channels(ctx)
        save { AppData(setupDone = true, settings = all) }
        nm.cancelAll()
    }

    private fun save(change: (AppData) -> AppData) = runBlocking { Store.update(ctx, change = change) }

    /** The alarm for [kind] goes off. */
    private fun due(kind: String) = send(Intent().putExtra("kind", kind))

    private fun send(i: Intent) {
        val done = CountDownLatch(1)
        Reminders.receive(ctx, i) { done.countDown() }
        assertTrue(done.await(10, TimeUnit.SECONDS))
    }

    private fun shown(): List<Notification> = nm.activeNotifications.map { it.notification }
    private fun Notification.title() = extras.getCharSequence(Notification.EXTRA_TITLE).toString()
    private fun titles() = shown().map { it.title() }.sorted()
    private fun one(title: String) = shown().single { it.title() == title }

    private fun waitFor(what: String, check: () -> Boolean) {
        val until = System.currentTimeMillis() + 10_000
        while (!check()) {
            assertTrue("Timed out waiting for $what: ${titles()}", System.currentTimeMillis() < until)
            Thread.sleep(40)
        }
    }

    @Test
    fun mealsDontPileUp() {
        due("breakfast")
        assertEquals(listOf("Log breakfast"), titles())
        due("lunch")
        due("dinner")
        assertEquals("only the last meal's", listOf("Log dinner"), titles())
        assertEquals(ACTION_ADD_MEAL + "dinner", shadowOf(one("Log dinner").contentIntent).savedIntent.action)
    }

    @Test
    fun differentOnesFoldIntoOneLineThatOpensTheNewest() {
        due("lunch")
        due("water")
        due("workout")
        assertEquals(listOf("3 reminders", "Log lunch", "Water: 0 of 8 glasses", "Workout A today"), titles())
        val line = one("3 reminders")
        assertTrue("a group of its own", line.flags and Notification.FLAG_GROUP_SUMMARY != 0)
        assertEquals(ACTION_WORKOUT, shadowOf(line.contentIntent).savedIntent.action)
        assertEquals(ACTION_WATER, shadowOf(one("Water: 0 of 8 glasses").contentIntent).savedIntent.action)
    }

    @Test
    fun whatsDoneIsNotRemindedOfAndItsReminderGoes() {
        due("lunch")
        due("weigh")
        save { it.withDay(today) { l -> l.copy(food = l.food + Food(1, "Dal", 300, meal = "lunch")) } }
        waitFor("lunch's reminder to go") { "Log lunch" !in titles() }
        assertTrue("the other one stays", "Weigh-in day" in titles())
        nm.cancelAll()
        due("lunch")
        assertTrue("not again", titles().isEmpty())
        save { addWater(it, today, 8) }
        due("water")
        assertTrue("enough water", titles().isEmpty())
    }

    @Test
    fun aGlassCanBeLoggedFromTheReminder() {
        due("water")
        val add = one("Water: 0 of 8 glasses").actions.single()
        assertEquals("Drank a glass", add.title.toString())
        send(shadowOf(add.actionIntent).savedIntent)
        assertEquals(1, dayLog(Store.data.value!!, today).water)
        waitFor("the reminder to go") { titles().isEmpty() }
    }

    @Test
    fun everyKindHasItsAlarmAndTheDayTooAtMidnight() {
        val am = shadowOf(ctx.getSystemService(AlarmManager::class.java))
        Reminders.reschedule(ctx, Store.data.value!!)
        fun kinds() = am.scheduledAlarms.mapNotNull { a -> a.operation?.let { shadowOf(it).savedIntent.getStringExtra("kind") } }.sorted()
        assertEquals(listOf("breakfast", "day", "dinner", "lunch", "report", "water", "weigh", "workout"), kinds())
        val midnight = LocalDate.parse(today).plusDays(1).atTime(0, 0, 2).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        assertEquals(midnight, am.scheduledAlarms.single { shadowOf(it.operation).savedIntent.getStringExtra("kind") == "day" }.triggerAtMs)
        save { it.copy(settings = Settings()) }
        Reminders.reschedule(ctx, Store.data.value!!)
        assertEquals("the new day comes with every reminder off", listOf("day"), kinds())
    }

    @Test
    fun aWorkoutLeftOpenIsSavedWhenTheDayChanges() {
        val evening = LocalDate.parse(today).minusDays(1).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        // Its last set is more than six hours old at any time of today.
        val old = Progress(sets = mapOf("gs" to 2), startedAt = evening - 36 * 3_600_000L, last = evening - 35 * 3_600_000L)
        save { it.copy(workout = WorkoutState(progress = mapOf("A" to old))) }
        due("day")
        val s = Store.data.value!!.workout.sessions.single()
        assertTrue("on the day it was done", s.day < today)
        assertTrue(Store.data.value!!.workout.progress.isEmpty())
    }
}
