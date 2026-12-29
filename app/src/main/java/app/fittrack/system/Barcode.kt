package app.fittrack.system

import android.content.Context
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.barcode.common.Barcode
import kotlinx.coroutines.delay
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** A packaged food from Open Food Facts, per 100 g (or ml). */
data class Packaged(
    val code: String,
    val name: String,
    val kcal100: Double,
    val p100: Double,
    val c100: Double,
    val f100: Double,
    val servingG: Double?,
    val serving: String?,
)

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { if (cont.isActive) cont.resume(it) }
    addOnFailureListener { if (cont.isActive) cont.resumeWithException(it) }
    addOnCanceledListener { if (cont.isActive) cont.cancel() }
}

object Barcodes {
    /** Makes sure Google Play services has the scanner, downloading it if needed. Whoever calls it decides how long to wait. */
    suspend fun ready(context: Context): Boolean {
        val modules = ModuleInstall.getClient(context)
        val scanner = GmsBarcodeScanning.getClient(context)
        if (modules.areModulesAvailable(scanner).await().areModulesAvailable()) return true
        modules.installModules(ModuleInstallRequest.newBuilder().addApi(scanner).build()).await()
        while (!modules.areModulesAvailable(scanner).await().areModulesAvailable()) delay(1000)
        return true
    }

    /** Opens Google's scanner (no camera permission needed); null if the person backs out. */
    suspend fun scan(context: Context): String? = suspendCancellableCoroutine { cont ->
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E)
            .enableAutoZoom()
            .build()
        GmsBarcodeScanning.getClient(context, options).startScan()
            .addOnSuccessListener { if (cont.isActive) cont.resume(it.rawValue) }
            .addOnCanceledListener { if (cont.isActive) cont.resume(null) }
            .addOnFailureListener { if (cont.isActive) cont.resumeWithException(it) }
    }

    fun parse(code: String, text: String): Packaged? {
        val o = JSONObject(text)
        if (o.optInt("status", 0) != 1) return null
        val p = o.optJSONObject("product") ?: return null
        val n = p.optJSONObject("nutriments") ?: JSONObject()
        fun v(k: String): Double? = if (n.has(k) && !n.isNull(k)) n.optDouble(k).takeIf { !it.isNaN() } else null
        val kcal = v("energy-kcal_100g") ?: v("energy_100g")?.let { it / 4.184 } ?: return null
        val name = listOf(p.optString("product_name"), p.optString("brands").substringBefore(",")).filter { it.isNotBlank() }.let {
            if (it.size == 2 && !it[0].contains(it[1], ignoreCase = true)) "${it[1]} ${it[0]}" else it.firstOrNull() ?: "Packaged food"
        }
        val sq = if (p.has("serving_quantity")) p.optDouble("serving_quantity").takeIf { !it.isNaN() && it > 0 } else null
        return Packaged(code, name.trim(), kcal, v("proteins_100g") ?: 0.0, v("carbohydrates_100g") ?: 0.0, v("fat_100g") ?: 0.0, sq, p.optString("serving_size").takeIf { it.isNotBlank() })
    }

    /** Looks the code up on Open Food Facts; null if it isn't listed or has no calories. */
    suspend fun lookup(code: String): Packaged? = withContext(Dispatchers.IO) {
        val url = URL("https://world.openfoodfacts.org/api/v2/product/${code.filter { it.isDigit() }}.json?fields=product_name,brands,nutriments,serving_size,serving_quantity")
        val conn = url.openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = 20_000
            conn.setRequestProperty("User-Agent", "FitTrack/${app.fittrack.BuildConfig.VERSION_NAME} (Android; personal food log)")
            val status = conn.responseCode
            if (status == 404) return@withContext null
            if (status !in 200..299) throw IOException("HTTP $status")
            parse(code, conn.inputStream.bufferedReader().use { it.readText() })
        } finally {
            conn.disconnect()
        }
    }
}
