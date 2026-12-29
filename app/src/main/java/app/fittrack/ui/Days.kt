package app.fittrack.ui

import java.time.LocalTime
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.fittrack.data.Day
import kotlinx.coroutines.delay

/** Today's date from [rememberToday], for every screen in the app; null where a screen is shown on its own. */
val LocalToday = compositionLocalOf<String?> { null }

/** Today's date. A screen that's open at midnight, or that the person comes back to the next day, moves on to the new day. */
@Composable
fun today(): String = LocalToday.current ?: Day.today()

/** How often the app checks whether the day has changed. The phone's clock or time zone can also jump. */
private const val DAY_CHECK_MS = 20_000L

/** Today's date, read again on coming back to the app and past midnight. */
@Composable
fun rememberToday(): String {
    var day by remember { mutableStateOf(Day.today()) }
    LifecycleResumeEffect(Unit) {
        day = Day.today()
        onPauseOrDispose { }
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(DAY_CHECK_MS)
            day = Day.today()
        }
    }
    return day
}

/** The hour of the day, for the greeting: read again on coming back to the app, and as it changes. */
@Composable
fun rememberHour(): Int {
    var hour by remember { mutableIntStateOf(LocalTime.now().hour) }
    LifecycleResumeEffect(Unit) {
        hour = LocalTime.now().hour
        onPauseOrDispose { }
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(DAY_CHECK_MS)
            hour = LocalTime.now().hour
        }
    }
    return hour
}

/** Goes up each time a tab is opened anew: tapped, opened from a widget, or come back to after a while. */
val LocalFresh = compositionLocalOf { 0 }

/** After this long away, a tab starts at today again. */
const val AWAY_MS = 15 * 60_000L

/**
 * The day a tab shows. It starts at [today], and again each time the tab is opened anew or a new day begins; opening a
 * page over the tab and coming back, or turning the phone, keeps the day the person chose.
 */
@Composable
fun rememberDay(today: String = today()): MutableState<String> {
    val key = "$today ${LocalFresh.current}"
    val day = rememberSaveable { mutableStateOf(today) }
    var seen by rememberSaveable { mutableStateOf(key) }
    if (seen != key) {
        seen = key
        day.value = today
    }
    return day
}

/** Every day from [from] up to [to]. */
fun daysFrom(from: String, to: String): List<String> {
    val a = java.time.LocalDate.parse(from)
    val n = java.time.temporal.ChronoUnit.DAYS.between(a, java.time.LocalDate.parse(to)).coerceAtLeast(0)
    return (0..n).map { a.plusDays(it).toString() }
}
