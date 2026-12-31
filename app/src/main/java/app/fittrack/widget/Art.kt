package app.fittrack.widget

import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.min
import app.fittrack.anim.Pose
import app.fittrack.anim.AnimColors
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Color
import android.graphics.RectF
import app.fittrack.ui.Tab
import app.fittrack.ui.Paper
import app.fittrack.anim.poseAt
import app.fittrack.anim.drawAnim
import app.fittrack.anim.animColorsFor
import app.fittrack.anim.Anim
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import android.text.TextUtils
import android.text.TextPaint
import android.text.StaticLayout
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import androidx.core.content.res.ResourcesCompat
import app.fittrack.R
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pictures a widget can't draw itself: home-screen widgets have no canvas and only the phone's own fonts.
 * Each is drawn in white and tinted where it is shown, so it follows light and dark mode with the rest of the widget.
 */
object Art {
    /** A drawing and its size on screen in dp. */
    class Pic(val bitmap: Bitmap, val wDp: Float, val hDp: Float)

    private fun scale(context: Context) = context.resources.displayMetrics.density.coerceAtMost(2.5f)

    private fun paint() = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }

    /** [text] in the app's serif, cropped to its letters, [sp] high type. */
    fun serif(context: Context, text: String, sp: Float): Pic {
        val s = scale(context)
        val p = paint().apply {
            typeface = runCatching { ResourcesCompat.getFont(context, R.font.newsreader_medium) }.getOrNull()
            textSize = sp * s
        }
        val r = Rect()
        p.getTextBounds(text, 0, text.length, r)
        val pad = ceil(s).toInt()
        val w = max(1, ceil(p.measureText(text)).toInt() + pad * 2)
        val h = max(1, r.height() + pad * 2)
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(b).drawText(text, pad.toFloat(), (pad - r.top).toFloat(), p)
        return Pic(b, w / s, h / s)
    }

    /** [text] set in the app's serif, [widthDp] wide. */
    private class Words(context: Context, private val text: String, widthDp: Float) {
        val s = scale(context)
        val w = (widthDp * s).toInt().coerceAtLeast(1)
        private val p = TextPaint(paint()).apply { typeface = runCatching { ResourcesCompat.getFont(context, R.font.newsreader_medium) }.getOrNull() }

        fun lay(size: Float, max: Int): StaticLayout {
            p.textSize = size * s
            return StaticLayout.Builder.obtain(text, 0, text.length, p, w).setMaxLines(max).setEllipsize(TextUtils.TruncateAt.END).setIncludePad(false).setLineSpacing(0f, 0.95f).build()
        }

        fun fits(size: Float, lines: Int, most: Float): Boolean {
            val l = lay(size, Int.MAX_VALUE)
            return l.lineCount <= lines && l.height <= most * s && text.split(' ').all { p.measureText(it) <= w }
        }
    }

    /** Whether [text] shows whole at [sp] on at most [lines] lines, [widthDp] wide and at most [most] high. */
    fun fits(context: Context, text: String, sp: Float, widthDp: Float, lines: Int, most: Float): Boolean = Words(context, text, widthDp).fits(sp, lines, most)

    /**
     * [text] in the app's serif on at most [lines] lines, [widthDp] wide and at most [most] high: as big as fits from [sp] down
     * to [least]. Words stay whole; what still doesn't fit ends in "…".
     */
    fun words(context: Context, text: String, sp: Float, least: Float, widthDp: Float, lines: Int, most: Float): Pic {
        val t = Words(context, text, widthDp)
        val size = generateSequence(sp) { it - 1f }.takeWhile { it > least }.firstOrNull { t.fits(it, lines, most) } ?: least
        val l = (lines downTo 1).map { t.lay(size, it) }.let { all -> all.firstOrNull { it.height <= most * t.s } ?: all.last() }
        val b = Bitmap.createBitmap(t.w, l.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        l.draw(Canvas(b))
        return Pic(b, t.w / t.s, b.height / t.s)
    }

    /** The moment of an exercise that shows best what it is: the middle of the move. */
    private const val MIDDLE = 0.5f

    /**
     * The part of an exercise's square scene, from 0 to 1, that the figure and its equipment take up at this moment. A still
     * picture needs no room for the rest of the move.
     */
    internal fun taken(a: Anim, p: Pose, c: AnimColors): RectF {
        // Drawn with room around it, as a head or a bar can stick out of the scene.
        val n = 140
        val room = 20
        val b = ImageBitmap(n, n)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(b), Size(n.toFloat(), n.toFloat())) {
            inset(room.toFloat()) { drawAnim(a, p, c.copy(floor = Color.Transparent, shadow = Color.Transparent)) }
        }
        val px = IntArray(n * n).also { b.readPixels(it) }
        val on = px.indices.filter { px[it] ushr 24 > 60 }.ifEmpty { return RectF(0f, 0f, 1f, 1f) }
        fun at(i: Int) = (i - room).toFloat() / (n - room * 2)
        return RectF(at(on.minOf { it % n }), at(on.first() / n), at(on.maxOf { it % n } + 1), at(on.last() / n + 1))
    }

    /** Draws this moment of an exercise in the middle, as large as fits with [edge] left around it. */
    internal fun DrawScope.still(a: Anim, p: Pose, c: AnimColors, edge: Float) {
        val at = taken(a, p, c)
        // The side of the whole square scene.
        val side = min((size.width - edge * 2) / at.width(), (size.height - edge * 2) / at.height())
        val left = (size.width - (at.left + at.right) * side) / 2
        val top = (size.height - (at.top + at.bottom) * side) / 2
        clipRect { inset(left, top, size.width - left - side, size.height - top - side) { drawAnim(a, p, c) } }
    }

    /** An exercise's picture on a rounded card of its own, in the app's colours for light or dark. */
    fun move(context: Context, a: Anim, wDp: Float, hDp: Float, dark: Boolean, black: Boolean): Pic {
        val s = scale(context)
        val w = (wDp * s).toInt().coerceAtLeast(1)
        val h = (hDp * s).toInt().coerceAtLeast(1)
        val c = Paper.scheme(dark, Tab.Workout, black)
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        CanvasDrawScope().draw(Density(s), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(b.asImageBitmap()), Size(w.toFloat(), h.toFloat())) {
            drawRoundRect(c.surfaceContainer, cornerRadius = CornerRadius(18f * s))
            still(a, poseAt(a, MIDDLE), animColorsFor(c.surfaceContainer, c.onSurface, c.onSurfaceVariant), 7f * s)
        }
        return Pic(b, wDp, hDp)
    }

    /** The three layers of a drinking glass [hDp] tall: its body, the water in it at [full] (0 to 1), and its outline. */
    class Glass(val body: Pic, val water: Pic, val rim: Pic)

    /** How wide a glass is for its height. */
    const val GLASS = 0.8f

    fun glass(context: Context, hDp: Float, full: Float): Glass {
        val s = scale(context)
        val h = (hDp * s).roundToInt().coerceAtLeast(8)
        val w = (h * GLASS).roundToInt()
        val stroke = (2f * s).coerceAtLeast(2f)
        val cup = Path().apply {
            val top = stroke
            val bottom = h - stroke
            moveTo(w * 0.1f, top)
            lineTo(w * 0.9f, top)
            lineTo(w * 0.79f, bottom - 3 * s)
            quadTo(w * 0.78f, bottom, w * 0.74f, bottom)
            lineTo(w * 0.26f, bottom)
            quadTo(w * 0.22f, bottom, w * 0.21f, bottom - 3 * s)
            close()
        }
        fun layer(draw: Canvas.() -> Unit): Pic {
            val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            Canvas(b).draw()
            return Pic(b, w / s, h / s)
        }
        val body = layer { drawPath(cup, paint()) }
        val f = full.coerceIn(0f, 1f)
        val water = layer {
            if (f <= 0f) return@layer
            // The water rises with each glass; a soft wave on top unless the glass is full.
            val level = stroke + (h - 2 * stroke) * (1f - f) + (if (f >= 1f) 0f else 3 * s)
            val wave = Path().apply {
                moveTo(0f, level)
                if (f < 1f) {
                    quadTo(w * 0.25f, level - 4 * s, w * 0.5f, level)
                    quadTo(w * 0.75f, level + 4 * s, w.toFloat(), level)
                } else lineTo(w.toFloat(), level)
                lineTo(w.toFloat(), h.toFloat())
                lineTo(0f, h.toFloat())
                close()
            }
            save()
            clipPath(cup)
            drawPath(wave, paint())
            restore()
        }
        val rim = layer {
            drawPath(cup, paint().apply { style = Paint.Style.STROKE; strokeWidth = stroke; strokeJoin = Paint.Join.ROUND })
        }
        return Glass(body, water, rim)
    }
}
