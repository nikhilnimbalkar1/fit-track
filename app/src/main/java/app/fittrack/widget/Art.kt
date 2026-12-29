package app.fittrack.widget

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

    /**
     * [text] in the app's serif on at most [lines] lines, [widthDp] wide and at most [most] high: as big as fits from [sp] down
     * to [least]. Words stay whole; what still doesn't fit ends in "…".
     */
    fun words(context: Context, text: String, sp: Float, least: Float, widthDp: Float, lines: Int, most: Float): Pic {
        val s = scale(context)
        val w = (widthDp * s).toInt().coerceAtLeast(1)
        val p = TextPaint(paint()).apply { typeface = runCatching { ResourcesCompat.getFont(context, R.font.newsreader_medium) }.getOrNull() }
        fun lay(size: Float, max: Int): StaticLayout {
            p.textSize = size * s
            return StaticLayout.Builder.obtain(text, 0, text.length, p, w).setMaxLines(max).setEllipsize(TextUtils.TruncateAt.END).setIncludePad(false).setLineSpacing(0f, 0.95f).build()
        }
        fun fits(size: Float): Boolean {
            val l = lay(size, Int.MAX_VALUE)
            return l.lineCount <= lines && l.height <= most * s && text.split(' ').all { p.measureText(it) <= w }
        }
        val size = generateSequence(sp) { it - 1f }.takeWhile { it > least }.firstOrNull { fits(it) } ?: least
        val oneLine = lay(size, 1).height
        val l = lay(size, (most * s / oneLine).toInt().coerceIn(1, lines))
        val b = Bitmap.createBitmap(w, l.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        l.draw(Canvas(b))
        return Pic(b, w / s, b.height / s)
    }

    /** The moment of an exercise that shows best what it is: the middle of the move. */
    private const val MIDDLE = 0.5f

    /** An exercise's picture on a rounded card of its own, in the app's colours for light or dark. */
    fun move(context: Context, a: Anim, wDp: Float, hDp: Float, dark: Boolean, black: Boolean): Pic {
        val s = scale(context)
        val w = (wDp * s).toInt().coerceAtLeast(1)
        val h = (hDp * s).toInt().coerceAtLeast(1)
        val c = Paper.scheme(dark, Tab.Workout, black)
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val size = Size(w.toFloat(), h.toFloat())
        CanvasDrawScope().draw(Density(s), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(b.asImageBitmap()), size) {
            drawRoundRect(c.surfaceContainer, cornerRadius = CornerRadius(18f * s))
            inset(6f * s) { drawAnim(a, poseAt(a, MIDDLE), animColorsFor(c.surfaceContainer, c.onSurface, c.onSurfaceVariant)) }
        }
        return Pic(b, wDp, hDp)
    }

    /** The three layers of a drinking glass [hDp] tall: its body, the water in it at [full] (0 to 1), and its outline. */
    class Glass(val body: Pic, val water: Pic, val rim: Pic)

    fun glass(context: Context, hDp: Float, full: Float): Glass {
        val s = scale(context)
        val h = (hDp * s).roundToInt().coerceAtLeast(8)
        val w = (h * 0.8f).roundToInt()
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
