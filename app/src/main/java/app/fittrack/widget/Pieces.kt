package app.fittrack.widget

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.util.TypedValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import kotlin.math.min

/** How much type on a widget grows with the phone's text size. A widget stays as big as it is, so more would only cut words off. */
private const val GROW = 1.15f

/** Below this height there's room for one line of things: no tiles with a button under them. */
internal val SLIM = 150.dp

private fun px(context: Context, size: Float): Float {
    val m = context.resources.displayMetrics
    return min(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, size, m), size * GROW * m.density)
}

/** [size] for text on a widget. */
internal fun typeSize(context: Context, size: Int): TextUnit {
    val m = context.resources.displayMetrics
    val px = px(context, size.toFloat())
    @Suppress("DEPRECATION")
    return (if (Build.VERSION.SDK_INT >= 34) TypedValue.deriveDimension(TypedValue.COMPLEX_UNIT_SP, px, m) else px / m.scaledDensity).sp
}

@Composable
internal fun type(size: Int): TextUnit = typeSize(LocalContext.current, size)

private fun paint(context: Context, size: Int, bold: Boolean) = Paint().apply {
    textSize = px(context, size.toFloat())
    typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
}

/** The width [text] takes on a widget, with a little to spare: the launcher draws it in the phone's own font. */
internal fun wordWidth(context: Context, text: String, size: Int = 15): Dp =
    (paint(context, size, bold = true).measureText(text) * 1.08f / context.resources.displayMetrics.density).dp

/** The height of one line of type on a widget, in the phone's own font. */
internal fun lineHeight(context: Context, size: Int): Dp =
    paint(context, size, bold = false).fontMetrics.let { (it.bottom - it.top) / context.resources.displayMetrics.density + 1f }.dp

/** [text] cut to [room], ending in "…" if it's too long, as a widget can't do that itself on every phone. */
internal fun cut(context: Context, text: String, size: Int, room: Dp): String {
    if (wordWidth(context, text, size) <= room) return text
    var n = text.length
    while (n > 1 && wordWidth(context, text.take(n).trimEnd() + "…", size) > room) n--
    return text.take(n).trimEnd() + "…"
}

/** An icon and what the tile is about; the icon alone when there's no [room] for the word. */
@Composable
internal fun Label(icon: Int, text: String, tint: ColorProvider, modifier: GlanceModifier = GlanceModifier, room: Dp = Dp.Infinity) {
    val word = 16.dp + wordWidth(LocalContext.current, " $text", 14) <= room
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Image(ImageProvider(icon), contentDescription = if (word) null else text, modifier = GlanceModifier.size(16.dp), colorFilter = ColorFilter.tint(tint))
        if (word) Text(" $text", style = TextStyle(color = tint, fontSize = type(14), fontWeight = FontWeight.Medium), maxLines = 1)
    }
}

/** A picture drawn in white, in the colour [tint]. */
@Composable
internal fun Tinted(pic: Art.Pic, tint: ColorProvider, says: String?) =
    Image(ImageProvider(pic.bitmap), contentDescription = says, colorFilter = ColorFilter.tint(tint), modifier = GlanceModifier.size(pic.wDp.dp, pic.hDp.dp))

/** "5/12": how many are done; only the 5 when there's no [room] for more. */
@Composable
internal fun Count(done: Int, of: Int, tint: ColorProvider, size: Int = 15, room: Dp = Dp.Infinity) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text("$done", style = TextStyle(color = tint, fontSize = type(size), fontWeight = FontWeight.Bold), maxLines = 1)
        if (wordWidth(LocalContext.current, "$done/$of", size) <= room) Text("/$of", style = TextStyle(color = tint, fontSize = type(size)), maxLines = 1)
    }
}

/** The height of a widget's buttons. */
internal val BUTTON = 44.dp

private val PILL_SIDE = 10.dp
private val PILL_ICON = 22.dp

/** The width a pill needs for [text], with or without its icon. */
internal fun pillWidth(context: Context, text: String, icon: Boolean): Dp = wordWidth(context, text) + PILL_SIDE * 2 + (if (icon) PILL_ICON else 0.dp)

/**
 * A filled, rounded button [room] wide with an icon and a word; tighter than Glance's own, so a word stays in one piece.
 * Without room for both it shows the word alone, then the [short]er one, and at last only the icon.
 */
@Composable
internal fun PillButton(text: String, icon: Int?, onClick: Action, bg: ColorProvider, fg: ColorProvider, modifier: GlanceModifier, room: Dp, says: String? = null, short: String = text) {
    val ctx = LocalContext.current
    val (word, pic) = listOf(text to icon, text to null, short to icon, short to null).firstOrNull { (w, i) -> w.isNotEmpty() && pillWidth(ctx, w, i != null) <= room } ?: ("" to icon)
    val told = says ?: text.takeIf { it != word }
    Row(
        modifier.height(BUTTON).cornerRadius(BUTTON / 2).background(bg).clickable(onClick).padding(horizontal = PILL_SIDE)
            .let { m -> told?.let { m.semantics { contentDescription = it } } ?: m },
        horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (pic != null) Image(ImageProvider(pic), contentDescription = null, modifier = GlanceModifier.size(18.dp), colorFilter = ColorFilter.tint(fg))
        if (pic != null && word.isNotEmpty()) Spacer(GlanceModifier.width(4.dp))
        if (word.isNotEmpty()) Text(word, style = TextStyle(color = fg, fontSize = type(15), fontWeight = FontWeight.Medium), maxLines = 1)
    }
}
