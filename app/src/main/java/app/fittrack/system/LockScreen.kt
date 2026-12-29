package app.fittrack.system

import android.app.WallpaperManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.text.TextPaint
import android.text.TextUtils
import android.view.Display
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.content.res.ResourcesCompat
import app.fittrack.R
import app.fittrack.data.Day
import app.fittrack.data.LockStatus
import app.fittrack.data.Store
import app.fittrack.data.fmt
import app.fittrack.data.lockStatus
import app.fittrack.ui.Paper
import app.fittrack.ui.Tab
import app.fittrack.ui.isDark
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Today's status as a Paper card on the lock screen wallpaper, over the person's own photo. */
object LockScreen {
    private const val PREFS = "lock"
    private const val DRAWN = "drawn"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + Crashes.background)
    private val mutex = Mutex()
    private var job: Job? = null

    /** While the app is open the lock screen can't be seen, so it's redrawn once on leaving rather than at every set. */
    @Volatile var appOpen = false

    /** Sets the lock screen wallpaper; null goes back to the home screen's. Replaced in tests. */
    internal var setWallpaper: (Context, Bitmap?) -> Unit = { context, bmp ->
        val wm = WallpaperManager.getInstance(context)
        if (bmp != null) wm.setBitmap(bmp, null, false, WallpaperManager.FLAG_LOCK) else wm.clear(WallpaperManager.FLAG_LOCK)
    }

    /** Redraws soon if anything on it changed. */
    @Synchronized
    fun refresh(context: Context) {
        if (appOpen) return
        val app = context.applicationContext
        job?.cancel()
        job = scope.launch {
            delay(1000)
            update(app)
        }
    }

    /** Redraws if what it says, its photo or its colours changed; clears it once it's switched off. True if it changed. */
    suspend fun update(context: Context): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val before = prefs.getString(DRAWN, null)
            val d = Store.load(context)
            val s = d.settings
            if (!s.lockOn) {
                if (before == null) return@withLock false
                setWallpaper(context, null)
                prefs.edit { remove(DRAWN) }
                return@withLock true
            }
            val status = lockStatus(d, Day.today())
            val dark = isDark(s, night(context))
            val (w, h) = screen(context)
            val key = "$status|$dark|${s.lockPhoto}|$w|$h"
            if (key == before) return@withLock false
            val photo = s.lockPhoto?.let { BitmapFactory.decodeFile(photoFile(context, it).path) }
            setWallpaper(context, draw(context, status, dark, photo, w, h))
            prefs.edit { putString(DRAWN, key) }
            true
        }
    }

    private fun night(context: Context) =
        context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

    private fun screen(context: Context): Pair<Int, Int> {
        val mode = context.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)?.mode
        val a = mode?.physicalWidth?.takeIf { it > 0 } ?: 1080
        val b = mode?.physicalHeight?.takeIf { it > 0 } ?: 2340
        return min(a, b) to max(a, b)
    }

    private fun photoFile(context: Context, name: String) = File(context.filesDir, File(name).name)

    /** Copies the picked photo into the app at screen size, and drops the one before. False if it can't be read. */
    suspend fun savePhoto(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val name = "lock-${System.currentTimeMillis()}.jpg"
        val saved = runCatching {
            val (w, h) = screen(context)
            val bmp = decode(context, uri, max(w, h))
            photoFile(context, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        }.isSuccess
        if (saved) setPhoto(context, name) else photoFile(context, name).delete()
        saved
    }

    suspend fun setPhoto(context: Context, name: String?) {
        val old = Store.load(context).settings.lockPhoto
        Store.update(context) { it.copy(settings = it.settings.copy(lockPhoto = name)) }
        if (old != null && old != name) photoFile(context, old).delete()
    }

    private fun decode(context: Context, uri: Uri, longest: Int): Bitmap {
        if (Build.VERSION.SDK_INT >= 28) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { dec, info, _ ->
                // The short side still covers the screen after cropping.
                val k = min(1f, longest.toFloat() / min(info.size.width, info.size.height))
                dec.setTargetSize((info.size.width * k).toInt().coerceAtLeast(1), (info.size.height * k).toInt().coerceAtLeast(1))
                dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (min(bounds.outWidth, bounds.outHeight) / (sample * 2) >= longest) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: error("no image")
    }

    /**
     * The wallpaper: [photo] filling the screen (Paper's green without one), and the card below the clock and above the
     * fingerprint reader. Everything is laid out on a screen 390 units wide.
     */
    fun draw(context: Context, s: LockStatus, dark: Boolean, photo: Bitmap?, w: Int, h: Int): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(out)
        val u = w / 390f
        val page = Paper.scheme(dark)
        val work = Paper.colors(Tab.Workout, dark)
        val food = Paper.colors(Tab.Food, dark)
        val clay = Paper.colors(Tab.Today, dark)
        if (photo == null) {
            cv.drawColor(work.band.toArgb())
        } else {
            val k = max(w.toFloat() / photo.width, h.toFloat() / photo.height)
            val pw = photo.width * k
            val ph = photo.height * k
            cv.drawBitmap(photo, null, RectF((w - pw) / 2, (h - ph) / 2, (w + pw) / 2, (h + ph) / 2), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        fun box(x: Float, y: Float, bw: Float, bh: Float, r: Float, c: Color) {
            fill.color = c.toArgb()
            cv.drawRoundRect(x, y, x + bw, y + bh, r * u, r * u, fill)
        }
        fun type(font: Int, size: Float, c: Color) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = ResourcesCompat.getFont(context, font)
            textSize = size * u
            color = c.toArgb()
        }
        fun text(t: String, x: Float, base: Float, p: TextPaint, room: Float) =
            cv.drawText(TextUtils.ellipsize(t, p, room, TextUtils.TruncateAt.END).toString(), x, base, p)

        val x = 20 * u
        val cw = w - 40 * u
        val top = h * 0.478f
        val pad = 14 * u
        val inner = cw - pad * 2
        val bandH = 90 * u
        val tileH = 72 * u
        box(x, top, cw, pad * 2 + bandH + 12 * u + tileH, 28f, page.background)

        // The workout: its state above its name, or the name alone on a rest day.
        val bx = x + pad
        val by = top + pad
        box(bx, by, inner, bandH, 18f, work.band)
        val room = inner - 36 * u
        val name = type(R.font.newsreader_medium, 32f, work.onBand)
        while (name.textSize > 22 * u && name.measureText(s.title) > room) name.textSize -= u
        if (s.state.isEmpty()) {
            text(s.title, bx + 18 * u, by + bandH / 2 - (name.ascent() + name.descent()) / 2, name, room)
        } else {
            text(s.state, bx + 18 * u, by + 31 * u, type(R.font.instrument_semibold, 14f, work.label), room)
            text(s.title, bx + 18 * u, by + 66 * u, name, room)
        }

        fun tile(tx: Float, tw: Float, bg: Color, icon: Int, tint: Color, number: String, unit: String, ink: Color) {
            val ty = by + bandH + 12 * u
            box(tx, ty, tw, tileH, 18f, bg)
            ContextCompat.getDrawable(context, icon)?.mutate()?.apply {
                setTint(tint.toArgb())
                val iy = ty + (tileH - 24 * u) / 2
                setBounds((tx + 14 * u).toInt(), iy.toInt(), (tx + 38 * u).toInt(), (iy + 24 * u).toInt())
                draw(cv)
            }
            text(number, tx + 48 * u, ty + 35 * u, type(R.font.instrument_semibold, 22f, ink), tw - 58 * u)
            text(unit, tx + 48 * u, ty + 54 * u, type(R.font.instrument_regular, 14f, page.onSurfaceVariant), tw - 58 * u)
        }
        val over = s.kcalLeft < 0
        // With no streak yet, calories take the whole row.
        val half = if (s.streak > 0) (inner - 12 * u) / 2 else inner
        tile(bx, half, food.soft, R.drawable.ic_w_food, if (over) page.error else food.accent, fmt(abs(s.kcalLeft)), if (over) "kcal over" else "kcal left", if (over) page.error else page.onSurface)
        if (s.streak > 0) tile(bx + half + 12 * u, half, clay.soft, R.drawable.ic_w_fire, clay.accent, "${s.streak}", "day streak", page.onSurface)
        return out
    }
}
