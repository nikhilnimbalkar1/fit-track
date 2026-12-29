package app.fittrack.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.min

/** Meal photos: shrunk to 1024 px JPEG before they go to Gemini. Nothing is kept. */
object Photos {
    /** Where the camera puts a photo: the meal, or with [side] its photo from the side. Each has its own file. */
    fun cameraUri(context: Context, side: Boolean = false): Uri {
        val dir = File(context.cacheDir, "photos").apply { mkdirs() }
        val file = File(dir, if (side) "side.jpg" else "meal.jpg")
        return FileProvider.getUriForFile(context, context.packageName + ".files", file)
    }

    /** Reads a photo at about 1024 px; swapped out in tests, whose Android can't decode from a content address. */
    internal var decode: (Context, Uri) -> Bitmap = ::read

    fun load(context: Context, uri: Uri): ByteArray? = runCatching {
        val out = ByteArrayOutputStream()
        decode(context, uri).compress(Bitmap.CompressFormat.JPEG, 80, out)
        out.toByteArray()
    }.getOrNull()

    private fun read(context: Context, uri: Uri): Bitmap =
        if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { dec, info, _ ->
                val s = info.size
                val scale = min(1f, 1024f / max(s.width, s.height))
                dec.setTargetSize((s.width * scale).toInt().coerceAtLeast(1), (s.height * scale).toInt().coerceAtLeast(1))
                dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1024) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: error("no image")
        }
}
