package app.fittrack.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.fittrack.ACTION_ADD_FOOD
import app.fittrack.ACTION_CAMERA
import app.fittrack.ACTION_REPORT
import app.fittrack.ACTION_WEIGH
import app.fittrack.ACTION_WORKOUT
import app.fittrack.data.AppData
import app.fittrack.data.Store
import app.fittrack.system.AutoBackup
import app.fittrack.system.Notify
import app.fittrack.system.Reminders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow

private data class TabItem(val label: String, val icon: ImageVector)

private val TABS = listOf(
    TabItem("Workout", Icons.Filled.FitnessCenter),
    TabItem("Food", Icons.Filled.Restaurant),
    TabItem("Progress", Icons.Filled.Timeline),
    TabItem("Coach", Icons.Filled.AutoAwesome),
    TabItem("Goals", Icons.Filled.Flag),
)

/**
 * Screens that open over the tabs, as plain strings so they survive rotation:
 * "library", "library/swap/<liftId>/<name>", "library/add/<letter>", "ex/<id>", "ex/<id>/swap/<liftId>/<name>", "ex/<id>/add/<letter>", "report", "report/<monday>", "settings".
 */
class Nav(val push: (String) -> Unit, val pop: () -> Unit, val tab: (Int) -> Unit, val scope: CoroutineScope)

/** Work that should finish even when the screen that started it closes (such as a snackbar after going back). */
val LocalNav = compositionLocalOf { Nav({}, {}, {}, CoroutineScope(Dispatchers.Main)) }

@Composable
fun App(launches: MutableStateFlow<String?>) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) {
        val d = Store.load(ctx)
        Notify.channels(ctx)
        Reminders.reschedule(ctx, d)
        AutoBackup.run(ctx)
    }
    val data by Store.data.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var stack by rememberSaveable { mutableStateOf("") }
    val routes = stack.split('|').filter { it.isNotEmpty() }
    var foodRequest by remember { mutableStateOf<String?>(null) }
    val launch by launches.collectAsStateWithLifecycle()
    val appScope = rememberCoroutineScope()
    val nav = remember {
        Nav(
            push = { r -> stack = (stack.split('|').filter { it.isNotEmpty() } + r).joinToString("|") },
            pop = { stack = stack.split('|').filter { it.isNotEmpty() }.dropLast(1).joinToString("|") },
            tab = { t -> stack = ""; tab = t },
            scope = appScope,
        )
    }
    LaunchedEffect(launch) {
        when (launch) {
            ACTION_ADD_FOOD -> { stack = ""; tab = 1; foodRequest = "food" }
            ACTION_CAMERA -> { stack = ""; tab = 1; foodRequest = "camera" }
            ACTION_WORKOUT -> { stack = ""; tab = 0 }
            ACTION_WEIGH -> { stack = ""; tab = 2 }
            ACTION_REPORT -> { tab = 2; stack = "report" }
        }
        if (launch != null) launches.value = null
    }
    val snack = remember { SnackbarHostState() }
    BackHandler(enabled = routes.isNotEmpty()) { nav.pop() }
    CompositionLocalProvider(LocalNav provides nav) {
        Scaffold(
            bottomBar = {
                NavigationBar {
                    TABS.forEachIndexed { i, t ->
                        NavigationBarItem(selected = tab == i && routes.isEmpty(), onClick = { nav.tab(i) }, icon = { Icon(t.icon, contentDescription = null) }, label = { Text(t.label) })
                    }
                }
            },
            snackbarHost = { SnackbarHost(snack) },
        ) { pad ->
            val d = data
            Box(Modifier.fillMaxSize().padding(pad)) {
                if (d == null) {
                    CircularProgressIndicator(Modifier.align(Alignment.Center))
                } else {
                    when (tab) {
                        0 -> WorkoutScreen(d, snack)
                        1 -> FoodScreen(d, snack, foodRequest, onRequestHandled = { foodRequest = null }, openGoals = { nav.tab(4) })
                        2 -> ProgressScreen(d, snack)
                        3 -> CoachScreen(d, openGoals = { nav.push("settings") })
                        else -> GoalsScreen(d, snack)
                    }
                    routes.lastOrNull()?.let { r ->
                        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) { Route(r, d, snack) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Route(r: String, d: AppData, snack: SnackbarHostState) {
    val parts = r.split('/')
    when (parts[0]) {
        "library" -> LibraryScreen(d, snack, mode = parts.drop(1))
        "ex" -> ExerciseScreen(d, snack, id = parts.getOrElse(1) { "" }, mode = parts.drop(2))
        "report" -> ReportScreen(d, parts.getOrNull(1))
        "settings" -> SettingsScreen(d, snack)
        else -> Text("Not found")
    }
}

/** Encodes a value for a route segment. */
fun seg(s: String) = s.replace("/", "∕").replace("|", "¦")

/** Shows a message with Undo; Undo brings the last saved state back. */
suspend fun SnackbarHostState.undoable(context: Context, message: String) {
    currentSnackbarData?.dismiss()
    val r = showSnackbar(message, actionLabel = "Undo", duration = SnackbarDuration.Short)
    if (r == SnackbarResult.ActionPerformed) Store.undo(context)
}

suspend fun SnackbarHostState.say(message: String) {
    currentSnackbarData?.dismiss()
    showSnackbar(message, duration = SnackbarDuration.Short)
}
