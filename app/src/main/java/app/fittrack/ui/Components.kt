package app.fittrack.ui

import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.TopAppBar
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.ime
import java.time.LocalDate
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePicker
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.layout.layout
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.fittrack.data.Day

/** The app's basic surface: a white card (charcoal at night) with a hairline edge on the off-white page. */
@Composable
fun FitCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    border: BorderStroke? = null,
    padding: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val edge = border ?: if (color == c.surfaceContainer) BorderStroke(1.dp, c.outlineVariant) else null
    val inner: @Composable () -> Unit = { Column(Modifier.fillMaxWidth().padding(padding), content = content) }
    if (onClick != null) Surface(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = color, border = edge, content = inner)
    else Surface(modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = color, border = edge, content = inner)
}

/** Widens a list item by [x] on each side, past the list's side padding, so a header can run edge to edge. */
fun Modifier.bleed(x: Dp) = layout { m, cs ->
    val e = x.roundToPx() * 2
    val p = m.measure(cs.copy(minWidth = cs.minWidth + e, maxWidth = if (cs.hasBoundedWidth) cs.maxWidth + e else cs.maxWidth))
    layout((p.width - e).coerceAtLeast(0), p.height) { p.place(-e / 2, 0) }
}

/**
 * A tab's header: its colour band with rounded lower corners, running under the status bar, holding the ☰ button,
 * any [actions], a small [label] above the serif [title], and [extra] content such as a day switcher.
 */
@Composable
fun TabHeader(
    title: String,
    onMenu: (() -> Unit)?,
    modifier: Modifier = Modifier,
    label: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    extra: (@Composable ColumnScope.() -> Unit)? = null,
    /** Makes the title a button, such as a workout's name opening it to edit. */
    onTitle: Pair<String, () -> Unit>? = null,
) {
    val t = tabColors()
    // On its side a phone has no height to spare: the title moves up between the buttons.
    if (lowScreen()) {
        Column(
            modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)).background(t.band)
                .statusBarsPadding().padding(start = 8.dp, end = 8.dp, bottom = 10.dp),
        ) {
            CompositionLocalProvider(LocalContentColor provides t.onBand) {
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (onMenu != null) IconButton(onClick = onMenu) { Icon(Icons.Filled.Menu, contentDescription = "Open menu") }
                    Text(
                        title, color = t.onBand, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                            .then(if (onTitle != null) Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = onTitle.first, onClick = onTitle.second) else Modifier),
                    )
                    actions()
                }
                if (extra != null) Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 2.dp), content = extra)
            }
        }
        return
    }
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)).background(t.band)
            .statusBarsPadding().padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 24.dp),
    ) {
        CompositionLocalProvider(LocalContentColor provides t.onBand) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onMenu != null) IconButton(onClick = onMenu) { Icon(Icons.Filled.Menu, contentDescription = "Open menu") }
                Spacer(Modifier.weight(1f))
                actions()
            }
            Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp)) {
                if (label != null) Fit(label, MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.sp), color = t.label)
                Text(
                    title, color = t.onBand, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = if (onTitle != null) Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = onTitle.first, onClick = onTitle.second) else Modifier,
                    style = MaterialTheme.typography.headlineLarge.copy(fontSize = if (title.length <= 12) 38.sp else 32.sp, lineHeight = if (title.length <= 12) 44.sp else 38.sp),
                )
                if (extra != null) Column(Modifier.padding(top = 14.dp), content = extra)
            }
        }
    }
}

/** Fills the status bar's strip: the band's colour while the header shows, the page's once it has scrolled away. */
@Composable
fun StatusScrim(state: LazyListState, modifier: Modifier = Modifier) {
    val atTop by remember(state) { derivedStateOf { state.firstVisibleItemIndex == 0 } }
    Box(modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(if (atTop) tabColors().band else MaterialTheme.colorScheme.surface))
}

/** An icon in a tinted circle, as list rows and tiles use. */
@Composable
fun IconBadge(icon: ImageVector, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.onPrimaryContainer, background: Color = MaterialTheme.colorScheme.primaryContainer, size: Dp = 40.dp) {
    Box(modifier.size(size).clip(CircleShape).background(background), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.5f))
    }
}

/** A heading above a group of cards, with an optional text action. */
@Composable
fun Header(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 16.dp, start = 4.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.headlineSmall.copy(fontSize = 22.sp), modifier = Modifier.weight(1f))
        if (action != null && onAction != null) TextButton(onClick = onAction) { Text(action) }
        else if (action != null) Text(action, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 12.dp))
    }
}

/** Corner shape for row [i] of [n] in a grouped list: round at the ends, slight in between. */
fun groupShape(i: Int, n: Int): Shape {
    val big = 24.dp
    val small = 6.dp
    return RoundedCornerShape(
        topStart = if (i == 0) big else small, topEnd = if (i == 0) big else small,
        bottomStart = if (i == n - 1) big else small, bottomEnd = if (i == n - 1) big else small,
    )
}

class GroupScope {
    internal val rows = mutableListOf<@Composable (Shape) -> Unit>()
    fun row(content: @Composable (Shape) -> Unit) {
        rows += content
    }
}

/** Rows joined into one rounded block, like the settings of recent Android versions. */
@Composable
fun Group(modifier: Modifier = Modifier, title: String? = null, build: GroupScope.() -> Unit) {
    val g = GroupScope().apply(build)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (title != null) Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 8.dp))
        g.rows.forEachIndexed { i, r -> r(groupShape(i, g.rows.size)) }
    }
}

@Composable
fun GroupItem(shape: Shape, onClick: (() -> Unit)? = null, role: Role? = null, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surfaceContainer).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .then(if (onClick != null) Modifier.clickable(role = role, onClick = onClick) else Modifier)
            .heightIn(min = 72.dp).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** A list row: icon badge, title and subtitle, then a chevron or [trailing]. */
@Composable
fun ListRow(
    shape: Shape, title: String, subtitle: String? = null, icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.onSecondaryContainer, iconBg: Color = MaterialTheme.colorScheme.secondaryContainer,
    onClick: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null,
) {
    GroupItem(shape, onClick) {
        if (icon != null) {
            IconBadge(icon, tint = iconTint, background = iconBg, size = 44.dp)
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f)) {
            Fit(title, MaterialTheme.typography.titleMedium, lines = 4)
            if (!subtitle.isNullOrEmpty()) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        when {
            trailing != null -> { Spacer(Modifier.width(8.dp)); trailing() }
            onClick != null -> Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun SwitchItem(shape: Shape, title: String, subtitle: String?, checked: Boolean, icon: ImageVector? = null, onChange: (Boolean) -> Unit) {
    GroupItem(shape, onClick = { onChange(!checked) }, role = Role.Switch) {
        if (icon != null) {
            IconBadge(icon, tint = MaterialTheme.colorScheme.onSecondaryContainer, background = MaterialTheme.colorScheme.secondaryContainer, size = 44.dp)
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f)) {
            Fit(title, MaterialTheme.typography.titleMedium, lines = 4)
            if (!subtitle.isNullOrEmpty()) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** The person's initial in a circle; a person icon until they add a name. */
@Composable
fun Avatar(name: String, size: Dp = 36.dp, onClick: (() -> Unit)? = null) {
    val c = MaterialTheme.colorScheme
    val initial = name.trim().firstOrNull()?.uppercase()
    Box(
        Modifier.size(size).clip(CircleShape).background(c.tertiaryContainer)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics { contentDescription = "Profile" },
        contentAlignment = Alignment.Center,
    ) {
        if (initial != null) Text(initial, style = if (size >= 56.dp) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium, color = c.onTertiaryContainer)
        else Icon(Icons.Filled.Person, contentDescription = null, tint = c.onTertiaryContainer, modifier = Modifier.size(size * 0.6f))
    }
}

/** How high the buttons pinned under a page are, in pixels, so that messages show above them and not over them. */
class Pinned {
    var height by mutableIntStateOf(0)
        private set
    private var owner: Any? = null

    /** The page that opened last counts: while one page makes way for the next, both are there. */
    fun set(page: Any, px: Int) {
        owner = page
        height = px
    }

    fun clear(page: Any) {
        if (owner == page) height = 0
    }
}

val LocalPinned = staticCompositionLocalOf { Pinned() }

/**
 * A page with a large title that collapses as the list scrolls, like current Android apps.
 * [onBack] adds a back arrow; [bottomBar] stays pinned (such as a main button).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenScaffold(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    /** On a tab: the ☰ button that opens the side menu. A tab gets its colour band in place of the plain top bar. */
    onMenu: (() -> Unit)? = null,
    /** On a tab: small caps above the title in the band. */
    label: String? = null,
    /** On a tab: content in the band under the title. */
    headerExtra: (@Composable ColumnScope.() -> Unit)? = null,
    /** On a tab: what tapping the title does, and its label for screen readers. */
    onTitle: Pair<String, () -> Unit>? = null,
    bottomBar: (@Composable () -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
    spacing: Dp = 12.dp,
    edgeToEdgeBottom: Boolean = false,
    listState: LazyListState? = null,
    content: LazyListScope.() -> Unit,
) {
    val state = listState ?: rememberLazyListState()
    val low = lowScreen()
    // With the keyboard open on a phone on its side there's room for the field alone.
    val bar = bottomBar?.takeUnless { low && WindowInsets.ime.getBottom(LocalDensity.current) > 0 }
    val under = LocalPinned.current
    val me = remember { Any() }
    val pinned: @Composable () -> Unit = {
        if (bar != null) {
            Surface(color = MaterialTheme.colorScheme.surface) {
                // Above the phone's own bar, unless the tabs are between them.
                Column(Modifier.navigationBarsPadding().onSizeChanged { under.set(me, it.height) }) { bar() }
            }
            DisposableEffect(under) { onDispose { under.clear(me) } }
        }
    }
    if (onMenu != null && onBack == null) {
        // A tab: the header is a colour band at the top of the list and scrolls away with it.
        val dir = LocalLayoutDirection.current
        val side = contentPadding.calculateStartPadding(dir)
        Scaffold(
            // The page ends above the keyboard, so the list scrolls the field being typed in into view.
            modifier = Modifier.imePadding(),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = pinned,
            containerColor = MaterialTheme.colorScheme.surface,
        ) { pad ->
            Box(Modifier.fillMaxSize().padding(pad)) {
                LazyColumn(
                    Modifier.fillMaxSize(), state = state, verticalArrangement = Arrangement.spacedBy(spacing),
                    contentPadding = PaddingValues(start = side, end = contentPadding.calculateEndPadding(dir), bottom = contentPadding.calculateBottomPadding()),
                ) {
                    item(key = "band") { TabHeader(title, onMenu, Modifier.bleed(side).padding(bottom = 4.dp), label = label, actions = actions, extra = headerExtra, onTitle = onTitle) }
                    content()
                    if (edgeToEdgeBottom && bottomBar == null) item { Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars)) }
                }
                StatusScrim(state)
            }
        }
        return
    }
    // How far the title has slid away is kept in pixels. A large title's slide is more than a small title is high, so
    // turning the phone (or changing its display size) starts with the whole title again.
    val top = key(low, LocalDensity.current.density) { rememberTopAppBarState() }
    val behavior = if (low) TopAppBarDefaults.enterAlwaysScrollBehavior(top) else TopAppBarDefaults.exitUntilCollapsedScrollBehavior(top)
    Scaffold(
        modifier = Modifier.imePadding().nestedScroll(behavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            val name: @Composable () -> Unit = { Fit(title) }
            val back: @Composable () -> Unit = {
                if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                else if (onMenu != null) IconButton(onClick = onMenu) { Icon(Icons.Filled.Menu, contentDescription = "Open menu") }
            }
            val c = MaterialTheme.colorScheme
            // Measured at its full height whatever room there is: turned with the keyboard open, a page can for a moment be
            // lower than its title had slid away, and a height below zero closes the app.
            val whole = Modifier.wrapContentHeight(Alignment.Top, unbounded = true)
            if (low) TopAppBar(name, whole, navigationIcon = back, actions = actions, scrollBehavior = behavior, colors = TopAppBarDefaults.topAppBarColors(containerColor = c.surface, scrolledContainerColor = c.surfaceContainer))
            else LargeTopAppBar(name, whole, navigationIcon = back, actions = actions, scrollBehavior = behavior, colors = TopAppBarDefaults.largeTopAppBarColors(containerColor = c.surface, scrolledContainerColor = c.surfaceContainer))
        },
        bottomBar = pinned,
        containerColor = MaterialTheme.colorScheme.surface,
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), state = state, contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(spacing)) {
            content()
            if (edgeToEdgeBottom && bottomBar == null) item { Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars)) }
        }
    }
}

/** A calendar to jump to any day up to [today]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayPickerDialog(selected: String, today: String, onDismiss: () -> Unit, action: String = "Open", onPick: (String) -> Unit) {
    fun ms(day: String) = LocalDate.parse(day).toEpochDay() * DAY_MS
    val state = rememberDatePickerState(
        initialSelectedDateMillis = ms(selected), yearRange = 2000..LocalDate.parse(today).year,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= ms(today)
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(enabled = state.selectedDateMillis != null, onClick = { state.selectedDateMillis?.let { onPick(LocalDate.ofEpochDay(it / DAY_MS).toString()) } }) { Text(action) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) {
        val format = remember { DatePickerDefaults.dateFormatter() }
        DatePicker(
            state, showModeToggle = false, title = null, dateFormatter = format, modifier = Modifier.verticalScroll(rememberScrollState()),
            // Without a title above it, the date needs its own distance from the edge.
            headline = { DatePickerDefaults.DatePickerHeadline(state.selectedDateMillis, state.displayMode, format, Modifier.padding(start = 24.dp, end = 12.dp, top = 20.dp, bottom = 12.dp)) },
        )
    }
}

private const val DAY_MS = 86_400_000L

/**
 * A row of day pills to pick a date, as calendar and fitness apps show.
 * [badge] adds a small line under the date, such as the workout letter.
 */
@Composable
fun DateStrip(days: List<String>, selected: String, today: String, onPick: (String) -> Unit, badge: (String) -> String? = { null }) {
    val c = MaterialTheme.colorScheme
    val start = (days.indexOf(selected) - 2).coerceAtLeast(0)
    val state = rememberLazyListState(initialFirstVisibleItemIndex = start)
    // The chosen day stays in view when it changes, and when turning the phone gives the row another width.
    LaunchedEffect(selected, days.size) {
        snapshotFlow { state.layoutInfo.viewportSize.width }.collect { w ->
            val i = days.indexOf(selected)
            val seen = state.layoutInfo.visibleItemsInfo.any { it.index == i && it.offset >= 0 && it.offset + it.size <= w }
            if (w > 0 && i >= 0 && !seen) state.scrollToItem((i - 2).coerceAtLeast(0))
        }
    }
    val low = lowScreen()
    LazyRow(state = state, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(days, key = { _, d -> d }) { _, day ->
            val on = day == selected
            val isToday = day == today
            // On its side a phone has no height to spare: the weekday and the number share a line.
            if (low) {
                Row(
                    Modifier.height(48.dp).clip(CircleShape).background(if (on) c.primary else c.surfaceContainer)
                        .then(if (isToday && !on) Modifier.border(1.5.dp, c.primary, CircleShape) else Modifier)
                        .clickable(role = Role.Tab) { onPick(day) }
                        .semantics { this.selected = on; contentDescription = Day.label(day, today) + (badge(day)?.let { ", $it" } ?: "") }
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (isToday) "Today" else Day.weekday(day), style = MaterialTheme.typography.labelMedium, color = if (on) c.onPrimary else c.onSurfaceVariant, maxLines = 1)
                    Text(day.takeLast(2).trimStart('0'), style = MaterialTheme.typography.titleMedium, color = if (on) c.onPrimary else c.onSurface, maxLines = 1)
                }
                return@itemsIndexed
            }
            Column(
                Modifier.width(60.dp).clip(RoundedCornerShape(24.dp))
                    .background(if (on) c.primary else c.surfaceContainer)
                    .then(if (isToday && !on) Modifier.border(1.5.dp, c.primary, RoundedCornerShape(24.dp)) else Modifier)
                    .clickable(role = Role.Tab) { onPick(day) }
                    .semantics { this.selected = on; contentDescription = Day.label(day, today) + (badge(day)?.let { ", $it" } ?: "") }
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(if (isToday) "Today" else Day.weekday(day), style = MaterialTheme.typography.labelSmall, color = if (on) c.onPrimary else c.onSurfaceVariant, maxLines = 1)
                Text(day.takeLast(2).trimStart('0'), style = MaterialTheme.typography.titleLarge, color = if (on) c.onPrimary else c.onSurface)
                val b = badge(day)
                Text(b ?: " ", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = if (on) c.onPrimary else c.primary, maxLines = 1)
            }
        }
    }
}

/** A small tile with a label, a big value and a note, for rows of two or three. */
@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, note: String? = null, icon: ImageVector? = null, highlight: Boolean = false, onClick: (() -> Unit)? = null) {
    val c = MaterialTheme.colorScheme
    val bg = if (highlight) c.primaryContainer else c.surfaceContainer
    val fg = if (highlight) c.onPrimaryContainer else c.onSurface
    val soft = if (highlight) c.onPrimaryContainer else c.onSurfaceVariant
    Tight { FitCard(modifier, onClick = onClick, color = bg, padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = if (highlight) fg else c.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
            }
            Fit(label, MaterialTheme.typography.labelLarge, color = soft)
        }
        Fit(value, MaterialTheme.typography.displaySmall.copy(fontSize = 26.sp, lineHeight = 32.sp), Modifier.padding(top = 6.dp), fg)
        if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = soft, maxLines = 2, overflow = TextOverflow.Ellipsis)
    } }
}

/** A pill-shaped label for one small fact, like "Deload week". */
@Composable
fun Pill(text: String, color: Color = MaterialTheme.colorScheme.secondaryContainer, content: Color = MaterialTheme.colorScheme.onSecondaryContainer, icon: ImageVector? = null) {
    Row(Modifier.clip(CircleShape).background(color).padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = content, maxLines = 1)
    }
}

/** A centred empty state: an icon and one line. */
@Composable
fun Empty(icon: ImageVector, title: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        IconBadge(icon, size = 56.dp)
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp), textAlign = TextAlign.Center)
    }
}

/** A few numbers side by side, each with a small label under it: in place of "51 min · 23 sets · 5 rounds". */
@Composable
fun Stats(items: List<Pair<String, String>>, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface, soft: Color = MaterialTheme.colorScheme.onSurfaceVariant) = Tight(1.3f) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items.forEach { (value, label) ->
            Column(Modifier.weight(1f)) {
                Fit(value, MaterialTheme.typography.titleLarge, color = color)
                Fit(label, MaterialTheme.typography.labelMedium, color = soft)
            }
        }
        // Fewer than three short numbers keep the width of three, so they line up across cards; long ones get the room.
        if (items.all { it.first.length <= 6 }) repeat((3 - items.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
    }
}

/** An amount of food, which is kept as "2 pieces · 80 g", as two facts side by side. */
@Composable
fun Amount(q: String, style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodySmall, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) =
    Facts(q.substringBefore(" · "), q.substringAfter(" · ", ""), color = color, style = style)

/** Two short facts on one line with space between them, in place of "4 × 8–10 · 12 kg". */
@Composable
fun Facts(first: String, second: String?, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant, style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyMedium) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Fit(first, style, color = color)
        if (!second.isNullOrEmpty()) Text(second, style = style.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = color, maxLines = 1)
    }
}
