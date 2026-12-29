package app.fittrack

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.core.app.ActivityOptionsCompat
import java.io.ByteArrayOutputStream
import java.io.File

/** Stands in for the phone's camera app and photo picker: every shot or pick hands back a drawn meal at once. */
class FakeCamera(private val ctx: Context) : ActivityResultRegistry(), ActivityResultRegistryOwner {
    override val activityResultRegistry: ActivityResultRegistry get() = this

    init {
        // Every test has its own cache folder, but FileProvider remembers the first one it saw.
        val cache = androidx.core.content.FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }.get(null) as MutableMap<*, *>
        synchronized(cache) { cache.clear() }
    }

    /** The file each camera shot was written to, in order. */
    val shots = mutableListOf<String>()
    var picks = 0

    var launches = 0

    override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
        launches++
        when (contract) {
            is ActivityResultContracts.TakePicture -> {
                val name = (input as Uri).lastPathSegment!!
                shots += name
                photoFile(name).writeBytes(if (name == "side.jpg") sideOn() else fromAbove())
                dispatchResult(requestCode, true)
            }
            is ActivityResultContracts.PickVisualMedia -> {
                picks++
                photoFile("picked.jpg").writeBytes(sideOn())
                dispatchResult(requestCode, androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", photoFile("picked.jpg")))
            }
            else -> error("Unexpected $contract")
        }
    }

    private fun photoFile(name: String) = File(File(ctx.cacheDir, "photos").apply { mkdirs() }, name)

    /** Why a photo didn't show up, for a failing test's message. */
    fun trouble(): String = "launches $launches, shots $shots, picks $picks; " + listOf("meal.jpg", "side.jpg").joinToString { n ->
        runCatching {
            val uri = app.fittrack.ai.Photos.cameraUri(ctx, n == "side.jpg")
            android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(ctx.contentResolver, uri)).run { "$n $width x $height" }
        }.getOrElse { "$n ${it.stackTraceToString().take(3000)}" }
    }

    /** Shows [content] with this camera in place of the phone's. */
    @Composable
    fun Provide(content: @Composable () -> Unit) = CompositionLocalProvider(LocalActivityResultRegistryOwner provides this, content = content)

    private fun draw(paint: Canvas.(Paint) -> Unit): ByteArray {
        val bmp = Bitmap.createBitmap(1200, 900, Bitmap.Config.ARGB_8888)
        Canvas(bmp).apply { drawColor(Color.rgb(146, 104, 72)); paint(Paint(Paint.ANTI_ALIAS_FLAG)) }
        return ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
    }

    private fun fromAbove() = draw { p ->
        fun disc(x: Float, y: Float, r: Float, c: Int) { p.color = c; drawCircle(x, y, r, p) }
        disc(600f, 450f, 400f, Color.rgb(226, 226, 222))
        disc(600f, 450f, 350f, Color.rgb(242, 242, 238))
        disc(470f, 520f, 170f, Color.rgb(250, 246, 226))
        disc(740f, 340f, 130f, Color.rgb(200, 200, 198))
        disc(740f, 340f, 112f, Color.rgb(222, 164, 48))
        disc(740f, 620f, 110f, Color.rgb(206, 160, 100))
    }

    private fun sideOn() = draw { p ->
        p.color = Color.rgb(250, 246, 226)
        drawArc(RectF(300f, 360f, 640f, 760f), 180f, 180f, true, p)
        p.color = Color.rgb(200, 200, 198)
        drawArc(RectF(680f, 340f, 940f, 640f), 0f, 180f, true, p)
        p.color = Color.rgb(242, 242, 238)
        drawRoundRect(RectF(200f, 560f, 1000f, 610f), 25f, 25f, p)
    }
}
