package app.fittrack.ui

import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.tappableElement
import app.fittrack.anim.LocalCovered
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.updateTransition
import androidx.compose.ui.platform.LocalDensity
import app.fittrack.data.reopenSession
import app.fittrack.data.canReopen
import app.fittrack.ACTION_WATER
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRail
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.background
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Info
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import app.fittrack.system.Sounds
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Timeline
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.delay
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.os.SystemClock
import app.fittrack.ACTION_ADD_FOOD
import app.fittrack.ACTION_CAMERA
import app.fittrack.ACTION_ADD_MEAL
import app.fittrack.data.MEALS
import app.fittrack.ACTION_GATE
import app.fittrack.ACTION_REPORT
import app.fittrack.ACTION_WEIGH
import app.fittrack.ACTION_WORKOUT
import app.fittrack.data.AppData
import app.fittrack.data.Change
import app.fittrack.data.Day
import app.fittrack.data.Store
import app.fittrack.data.StoreProblem
import app.fittrack.data.rollOver
import app.fittrack.data.sessionName
import app.fittrack.system.AutoBackup
import app.fittrack.system.Notify
import app.fittrack.system.Reminders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

private data class TabItem(val label: String, val on: ImageVector, val off: ImageVector)

private val TABS = listOf(
    TabItem("Today", Icons.Filled.Home, Icons.Outlined.Home),
    TabItem("Workout", Icons.Filled.FitnessCenter, Icons.Outlined.FitnessCenter),
    TabItem("Food", Icons.Filled.Restaurant, Icons.Outlined.Restaurant),
    TabItem("Progress", Icons.Filled.Timeline, Icons.Outlined.Timeline),
)

/** Each tab's part of the app, for its colour. */
val TAB_PARTS = listOf(Tab.Today, Tab.Workout, Tab.Food, Tab.Progress)


const val TAB_TODAY = 0
const val TAB_WORKOUT = 1
const val TAB_FOOD = 2
const val TAB_PROGRESS = 3

/**
 * Pages that open over the tabs, as plain strings so they survive rotation:
 * "profile", "goals", "coach", "settings", "settings/<section>", "report", "report/<monday>",
 * "library", "library/swap/<liftId>/<name>", "library/add/<letter>", "ex/<id>", "ex/<id>/swap/<liftId>/<name>", "ex/<id>/add/<letter>",
 * "history" (every finished workout), "history/<time>" (one of them, to change or delete),
 * "plan" (saved workouts and the weekly schedule), "plan/<letter>" (one workout's editor), "plan/<letter>/<liftId>" (one exercise's sets), "programs" (ready-made plans).
 */
class Nav(
    val push: (String) -> Unit,
    val pop: () -> Unit,
    val tab: (Int) -> Unit,
    /** Opens the Food tab with its add sheet: "food", "camera", or a meal key. "water" shows the water card instead. */
    val food: (String) -> Unit,
    /** Opens the Workout tab; "activity" also opens the page for logging an activity. */
    val workout: (String) -> Unit,
    /** Work that should finish even when the screen that started it closes (such as a snackbar after going back). */
    val scope: CoroutineScope,
    /** Opens the side menu. */
    val menu: () -> Unit = {},
    /** Opens the Progress tab's Body page, with the weight field ready to type in if true. */
    val weigh: (Boolean) -> Unit = {},
)

val LocalNav = compositionLocalOf { Nav({}, {}, {}, {}, {}, CoroutineScope(Dispatchers.Main)) }

@Composable
fun App(launches: MutableStateFlow<String?>, source: StateFlow<AppData?> = Store.data) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) {
        val d = Store.load(ctx)
        Notify.channels(ctx)
        Reminders.reschedule(ctx, d)
        AutoBackup.run(ctx)
        // Steps: keep the 15-minute readings going and take one now, so today's count is fresh.
        if (d.steps.on) {
            app.fittrack.system.StepCounter.schedule(ctx, true)
            app.fittrack.system.StepCounter.read(ctx)?.let { app.fittrack.system.StepCounter.record(ctx, it) }
        }
    }
    val data by source.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { Sounds.init(ctx) }
    LaunchedEffect(data?.settings?.sounds, data?.settings?.ticks) {
        data?.settings?.let { Sounds.on = it.sounds; Sounds.ticks = it.ticks }
    }
    val today = rememberToday()
    // How often each tab was opened anew: see [LocalFresh].
    val fresh = remember { mutableStateListOf(0, 0, 0, 0) }
    var left by remember { mutableLongStateOf(0L) }
    LifecycleResumeEffect(Unit) {
        if (left > 0 && SystemClock.elapsedRealtime() - left > AWAY_MS) fresh.indices.forEach { fresh[it]++ }
        onPauseOrDispose { left = SystemClock.elapsedRealtime() }
    }
    var tab by rememberSaveable { mutableIntStateOf(TAB_TODAY) }
    var stack by rememberSaveable { mutableStateOf("") }
    val routes = stack.split('|').filter { it.isNotEmpty() }
    var foodRequest by remember { mutableStateOf<String?>(null) }
    var workoutRequest by remember { mutableStateOf<String?>(null) }
    var weighRequest by remember { mutableStateOf<Weighing?>(null) }
    val launch by launches.collectAsStateWithLifecycle()
    val appScope = rememberCoroutineScope()
    // Every tab and every open page keeps its own saved state (scroll position, chosen section, filters), so going
    // back or switching tabs lands where you were. A page's state is dropped when it's closed, so opening it again starts fresh.
    val saved = rememberSaveableStateHolder()
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val underTab = remember { Pinned() }
    val underPage = remember { Pinned() }
    val nav = remember {
        fun closeFrom(depth: Int) {
            val now = stack.split('|').filter { it.isNotEmpty() }
            for (i in depth until now.size) saved.removeState(pageKey(i, now[i]))
            stack = now.take(depth).joinToString("|")
        }
        fun open(t: Int) {
            closeFrom(0)
            tab = t
            fresh[t]++
        }
        Nav(
            push = { r -> stack = (stack.split('|').filter { it.isNotEmpty() } + r).joinToString("|") },
            pop = { closeFrom((stack.split('|').count { it.isNotEmpty() } - 1).coerceAtLeast(0)) },
            tab = { t -> open(t) },
            food = { req -> open(TAB_FOOD); foodRequest = req },
            workout = { req -> open(TAB_WORKOUT); workoutRequest = req },
            scope = appScope,
            menu = { appScope.launch { drawer.open() } },
            weigh = { type -> open(TAB_PROGRESS); weighRequest = if (type) Weighing.Type else Weighing.Look },
        )
    }
    LaunchedEffect(launch) {
        when (launch) {
            ACTION_ADD_FOOD -> nav.food("food")
            ACTION_CAMERA -> nav.food("camera")
            ACTION_WATER -> nav.food("water")
            ACTION_WORKOUT -> nav.tab(TAB_WORKOUT)
            ACTION_WEIGH -> nav.weigh(true)
            ACTION_REPORT -> { nav.tab(TAB_PROGRESS); nav.push("report") }
            ACTION_GATE -> { nav.tab(TAB_TODAY); nav.push("settings/ignore") }
            else -> launch?.removePrefix(ACTION_ADD_MEAL)?.takeIf { it != launch && it in MEALS }?.let { nav.food(it) }
        }
        if (launch != null) launches.value = null
    }
    val snack = remember { SnackbarHostState() }
    KeepScreenOn(data)
    LaunchedEffect(today, data == null) {
        if (data != null) Store.update(ctx) { rollOver(it, today) }
    }
    // A workout left open was saved by itself, here or at midnight: the person is told once, and can go on with it.
    val savedAlone = data?.workout?.savedAlone
    LaunchedEffect(savedAlone) {
        val w = data?.workout ?: return@LaunchedEffect
        val s = w.sessions.firstOrNull { it.t == savedAlone } ?: return@LaunchedEffect
        appScope.launch {
            val message = "${sessionName(w, s)} saved to ${Day.label(s.day, today)}"
            val again = snack.offer(message, "Go on with it".takeIf { canReopen(w, s, today) })
            Store.update(ctx) { (if (again) reopenSession(it, s.t, today) else it).let { x -> x.copy(workout = x.workout.copy(savedAlone = null)) } }
            if (again) nav.tab(TAB_WORKOUT)
        }
    }
    val problem by Store.problem.collectAsStateWithLifecycle()
    LaunchedEffect(problem) { if (problem == StoreProblem.Full) snack.say("Not saved: the phone's storage is full") }
    BackHandler(enabled = routes.isNotEmpty() && !drawer.isOpen) { nav.pop() }
    BackHandler(enabled = drawer.isOpen) { appScope.launch { drawer.close() } }
    BackHandler(enabled = routes.isEmpty() && tab != TAB_TODAY) { tab = TAB_TODAY }
    CompositionLocalProvider(LocalNav provides nav, LocalToday provides today) {
        val first = data
        if (first != null && !first.setupDone) {
            Box(Modifier.fillMaxSize()) {
                SetupScreen(first, snack)
                SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding().padding(bottom = 96.dp))
            }
            return@CompositionLocalProvider
        }
        // The side menu: everything that isn't one of the four tabs. It slides in only over a tab, not over a page.
        ModalNavigationDrawer(
            drawerState = drawer,
            gesturesEnabled = drawer.isOpen || routes.isEmpty(),
            drawerContent = {
                // The menu has its full width from the first frame, even before the data is read. An empty, zero-wide
                // menu makes the drawer think "closed" is on screen, and it then shows open once the menu fills in.
                val d = data
                if (d == null) ModalDrawerSheet(Modifier.width(DRAWER_WIDTH)) {}
                else AppDrawer(d, current = routes.lastOrNull()) { r ->
                    appScope.launch { drawer.close() }
                    val now = stack.split('|').filter { it.isNotEmpty() }
                    if (now.lastOrNull() != r) nav.push(r)
                }
            },
        ) {
        val low = lowScreen()
        // On its side, the phone's camera hole and buttons sit left and right of the page.
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
            val top = if (data == null) null else routes.lastOrNull()?.let { pageKey(routes.size - 1, it) }
            // A new one once the data is there, so a page that was open is there at once.
            val pages = key(data == null) { updateTransition(top, label = "page") }
            // Under a page the tabs aren't drawn and nothing moves. On Android 10 their icons came through it.
            val covered = pages.currentState != null && pages.targetState != null
            Row(Modifier.fillMaxSize().graphicsLayer { alpha = if (covered) 0f else 1f }) {
            // Little height: the tabs stand at the side.
            if (low) NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer, windowInsets = WindowInsets.systemBars.only(WindowInsetsSides.Vertical)) {
                TABS.forEachIndexed { i, t ->
                    val tc = tabColors(TAB_PARTS[i])
                    NavigationRailItem(
                        selected = tab == i, onClick = { nav.tab(i) },
                        icon = { Icon(if (tab == i) t.on else t.off, contentDescription = null) },
                        label = { Tight { Text(t.label, maxLines = 1, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Medium) } },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = tc.accent, selectedTextColor = tc.accent, indicatorColor = tc.soft,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant, unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    )
                }
            }
            Scaffold(
                modifier = Modifier.weight(1f),
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (low) return@Scaffold
                    // Each tab lights up in its own colour.
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 0.dp) {
                            TABS.forEachIndexed { i, t ->
                                val tc = tabColors(TAB_PARTS[i])
                                NavigationBarItem(
                                    selected = tab == i, onClick = { nav.tab(i) },
                                    icon = { Icon(if (tab == i) t.on else t.off, contentDescription = null) },
                                    label = { Tight { Text(t.label, maxLines = 1, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Medium) } },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = tc.accent, selectedTextColor = tc.accent, indicatorColor = tc.soft,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant, unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                )
                            }
                        }
                    }
                },
            ) { pad ->
                val d = data
                val below = PaddingValues(bottom = pad.calculateBottomPadding())
                Box(Modifier.fillMaxSize().padding(below).consumeWindowInsets(below)) {
                    if (d == null) {
                        CircularProgressIndicator(Modifier.align(Alignment.Center))
                    } else {
                        AnimatedContent(tab, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "tab") { t ->
                            CompositionLocalProvider(LocalFresh provides fresh[t], LocalPinned provides underTab, LocalCovered provides covered) {
                                saved.SaveableStateProvider("tab$t") {
                                    when (t) {
                                        TAB_TODAY -> TodayScreen(d, snack)
                                        TAB_WORKOUT -> WorkoutScreen(d, snack, workoutRequest, onRequestHandled = { workoutRequest = null })
                                        TAB_FOOD -> FoodScreen(d, snack, foodRequest, onRequestHandled = { foodRequest = null })
                                        else -> ProgressScreen(d, snack, weighRequest, onRequestHandled = { weighRequest = null })
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }
            val d = data
            if (d != null) {
                pages.AnimatedContent(transitionSpec = { (slideInHorizontally { it / 5 } + fadeIn()) togetherWith fadeOut() }) { k ->
                    if (k != null) CompositionLocalProvider(LocalPinned provides underPage) {
                        saved.SaveableStateProvider(k) {
                            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) { Route(k.substringAfter(':'), d, snack) }
                        }
                    }
                }
            }
            // The phone's three buttons get a ground of their own, or a page scrolls by between them. With gestures there's none.
            if (routes.isNotEmpty() || low) Box(
                Modifier.align(Alignment.BottomCenter).padding(start = if (routes.isEmpty()) RAIL.dp else 0.dp).fillMaxWidth().windowInsetsBottomHeight(WindowInsets.tappableElement).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)),
            )
            // Messages show above the tabs and the page's main button, so neither has to wait for them.
            val button = with(LocalDensity.current) { (if (routes.isEmpty()) underTab else underPage).height.toDp() }
            SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding().padding(bottom = button + if (routes.isEmpty() && !low) 80.dp else if (button > 0.dp) 0.dp else 8.dp))
        }
        }
    }
}

/** The side menu's places, in order; null makes a divider. */
private val DRAWER: List<Triple<String, String, ImageVector>?> = listOf(
    Triple("Profile", "profile", Icons.Filled.Person),
    Triple("Plan", "plan", Icons.Filled.EditCalendar),
    Triple("Coach", "coach", Icons.Filled.AutoAwesome),
    Triple("Weekly report", "report", Icons.Filled.Assessment),
    Triple("Exercise library", "library", Icons.AutoMirrored.Filled.MenuBook),
    null,
    Triple("Settings", "settings", Icons.Filled.Settings),
    Triple("Backup and restore", "settings/backup", Icons.Filled.Backup),
    Triple("About", "settings/about", Icons.Filled.Info),
)

private val DRAWER_WIDTH = 300.dp

@Composable
fun AppDrawer(d: AppData, current: String?, onOpen: (String) -> Unit) {
    ModalDrawerSheet(Modifier.width(DRAWER_WIDTH)) {
        Column(Modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(top = 16.dp, bottom = 12.dp).clip(RoundedCornerShape(24.dp))
                    .clickable(onClickLabel = "Open your profile") { onOpen("profile") }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(d.profile.name, 48.dp)
                Text(d.profile.name.ifBlank { "Your profile" }, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 14.dp))
            }
            DRAWER.forEach { item ->
                if (item == null) HorizontalDivider(Modifier.padding(vertical = 8.dp, horizontal = 16.dp))
                else NavigationDrawerItem(
                    label = { Text(item.first) },
                    icon = { Icon(item.third, contentDescription = null) },
                    selected = current == item.second,
                    onClick = { onOpen(item.second) },
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** One saved-state slot per page in the stack: its depth and route, so the same page at two depths doesn't clash. */
private fun pageKey(depth: Int, route: String) = "$depth:$route"

@Composable
private fun Route(r: String, d: AppData, snack: SnackbarHostState) {
    val parts = r.split('/')
    when (parts[0]) {
        "profile" -> ProfileScreen(d)
        "goals" -> GoalsScreen(d, snack)
        "coach" -> CoachScreen(d)
        "library" -> LibraryScreen(d, snack, mode = parts.drop(1))
        "plan" -> PlanScreen(d, snack, parts.getOrNull(1), parts.getOrNull(2))
        "programs" -> ProgramsScreen(d, snack)
        "ex" -> ExerciseScreen(d, snack, id = parts.getOrElse(1) { "" }, mode = parts.drop(2))
        "report" -> ReportScreen(d, parts.getOrNull(1))
        "history" -> if (parts.size > 1) SessionScreen(d, snack, parts[1].toLongOrNull() ?: 0) else HistoryScreen(d)
        "settings" -> SettingsScreen(d, snack, section = parts.getOrNull(1))
        "setup" -> SetupScreen(d, snack, onClose = LocalNav.current.pop)
        "activity" -> ActivityScreen(d, snack)
        else -> Text("Not found")
    }
}

/**
 * Keeps the screen awake while a set is being timed or a rest or finisher countdown runs, so the timer stays
 * in view at the gym; it lets the screen sleep again as soon as the last one ends.
 */
@Composable
private fun KeepScreenOn(d: AppData?) {
    val view = LocalView.current
    val w = d?.workout
    val enabled = d?.settings?.keepScreenOn != false
    LaunchedEffect(w?.setStart, w?.restEnd, w?.finisherEnd, enabled) {
        while (true) {
            val now = System.currentTimeMillis()
            val ends = listOfNotNull(w?.restEnd, w?.finisherEnd).filter { it > now }
            val on = enabled && (w?.setStart != null || ends.isNotEmpty())
            view.keepScreenOn = on
            if (!on || ends.isEmpty()) break
            delay(ends.min() - now + 50)
        }
    }
    DisposableEffect(view) { onDispose { view.keepScreenOn = false } }
}


/** Encodes a value for a route segment. */
fun seg(s: String) = s.replace("/", "∕").replace("|", "¦")

/**
 * Shows a message with Undo, which takes back [change] alone and nothing done since. True if it was taken back.
 * It stays twice as [long] after something was removed, a workout finished or the whole plan changed.
 */
suspend fun SnackbarHostState.undoable(context: Context, message: String, change: Change? = Store.lastChange, long: Boolean = false): Boolean {
    if (change == null || change.before == change.after) {
        say(message)
        return false
    }
    currentSnackbarData?.dismiss()
    val r = showSnackbar(message, actionLabel = "Undo", duration = if (long) SnackbarDuration.Long else SnackbarDuration.Short)
    return r == SnackbarResult.ActionPerformed && Store.undo(context, change)
}

/** Shows [message] for a while, with a button if there's an [action]. True if it was tapped. */
suspend fun SnackbarHostState.offer(message: String, action: String?): Boolean {
    currentSnackbarData?.dismiss()
    return showSnackbar(message, actionLabel = action, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed
}

suspend fun SnackbarHostState.say(message: String) {
    currentSnackbarData?.dismiss()
    showSnackbar(message, duration = SnackbarDuration.Short)
}
