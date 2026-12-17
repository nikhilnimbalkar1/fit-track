package app.fittrack.widget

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
