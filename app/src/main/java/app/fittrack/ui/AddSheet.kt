package app.fittrack.ui

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ColumnScope
import android.content.Context
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.key
import android.graphics.BitmapFactory
import android.net.Uri
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.vector.ImageVector
import app.fittrack.data.FoodDb
import app.fittrack.data.FoodRef
import app.fittrack.data.FoodSearch
import app.fittrack.data.Parsed
import app.fittrack.data.dec2
import app.fittrack.data.logMeal
import app.fittrack.data.portion
import app.fittrack.system.Barcodes
import app.fittrack.system.Packaged
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.fittrack.ai.AiError
import app.fittrack.ai.Gemini
import app.fittrack.ai.Photos
import app.fittrack.ai.Prompts
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.Food
import app.fittrack.data.FoodItem
import app.fittrack.data.MEALS
import app.fittrack.data.MEAL_NAMES
import app.fittrack.data.Regular
import app.fittrack.data.Store
import app.fittrack.data.Totals
import app.fittrack.data.dayLog
import app.fittrack.data.fmt
import app.fittrack.data.isRegular
import app.fittrack.data.mealNow
import app.fittrack.data.newId
import app.fittrack.data.quickParse
import app.fittrack.data.target
import app.fittrack.data.totals
import app.fittrack.data.withDay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.math.roundToInt

@Serializable
private data class EItem(val n: String, val q: String, val k0: Int, val kcal: Int, val p: Int, val c: Int, val f: Int)

@Serializable
private data class Estimate(val title: String, val items: List<EItem>, val tip: String, val conf: String, val src: String, val mult: Double = 1.0, val reg: Boolean = false) {
    fun scaled(i: EItem): FoodItem {
        val s = (if (i.k0 > 0) i.kcal.toDouble() / i.k0 else 1.0) * mult
        return FoodItem(i.n, i.q, (i.kcal * mult).roundToInt(), (i.p * s).roundToInt(), (i.c * s).roundToInt(), (i.f * s).roundToInt())
    }
    fun totals(): Totals {
        val xs = items.map { scaled(it) }
        return Totals(xs.sumOf { it.kcal }, xs.sumOf { it.p }, xs.sumOf { it.c }, xs.sumOf { it.f })
    }

    companion object {
        fun from(r: JSONObject, photo: Boolean): Estimate? {
            val arr = r.optJSONArray("items") ?: return null
            val items = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.map { o ->
                val k = o.optDouble("kcal", 0.0).roundToInt().coerceAtLeast(0)
                EItem(o.optString("name", "Item"), o.optString("portion", ""), k, k, o.optDouble("protein", 0.0).roundToInt(), o.optDouble("carbs", 0.0).roundToInt(), o.optDouble("fat", 0.0).roundToInt())
            }
            if (items.isEmpty()) return null
            val title = r.optString("title").ifBlank { items.joinToString(", ") { it.n } }
            return Estimate(title, items, r.optString("tip"), r.optString("confidence"), if (photo) "photo" else "text")
        }
    }
}

/** How long to wait for the phone to get its barcode scanner ready. */
private const val SCANNER_WAIT_MS = 20_000L

/** Keeps a picture when Android closes the app behind the camera: the picture goes to a file, and the file's place is remembered. */
private fun pictureSaver(context: Context, name: String) = Saver<ByteArray?, String>(
    save = { b -> if (b == null) null else runCatching { File(context.cacheDir, name).apply { writeBytes(b) }.path }.getOrNull() },
    restore = { p -> runCatching { File(p).readBytes() }.getOrNull() },
)

/** The sheet for logging food: search, voice, photo, barcode and saved meals. [start] is "food", "camera" or a meal key. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodSheet(d: AppData, day: String, start: String, scope: CoroutineScope, snack: SnackbarHostState, onClose: () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onClose, sheetState = state) {
        FoodPane(d, day, start == "camera", start.takeIf { it in MEALS }, scope, snack, onClose)
    }
}

/** What logs the food, under a list that scrolls: it's on the screen however long the list is, and above the keyboard. */
@Composable
private fun PaneWithFoot(foot: @Composable ColumnScope.() -> Unit, content: @Composable ColumnScope.() -> Unit) {
    // With the keyboard open on a phone on its side there's room for the field alone.
    val loose = lowScreen() && WindowInsets.ime.getBottom(LocalDensity.current) > 0
    Column(Modifier.fillMaxWidth().imePadding()) {
        Column(
            Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            content()
            if (loose) foot()
        }
        if (!loose) Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { foot() }
    }
}

@Composable
private fun rememberPicture(jpeg: ByteArray?): ImageBitmap? = remember(jpeg) { jpeg?.let { b -> BitmapFactory.decodeByteArray(b, 0, b.size)?.asImageBitmap() } }

@Composable
private fun PhotoPreview(img: ImageBitmap, what: String, removeLabel: String, maxHeight: Dp, onRemove: () -> Unit) {
    Box {
        Image(img, contentDescription = what, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().heightIn(max = maxHeight).clip(RoundedCornerShape(16.dp)))
        FilledTonalIconButton(onClick = onRemove, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) { Icon(Icons.Filled.Close, contentDescription = removeLabel) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FoodPane(d: AppData, day: String, openCamera: Boolean, startMeal: String?, scope: CoroutineScope, snack: SnackbarHostState, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val local = rememberCoroutineScope()
    val today = today()
    val once = rememberTaps()
    // What's typed, chosen and photographed stays when the phone is turned or Android closes the app behind the camera.
    var meal by rememberSaveable { mutableStateOf(startMeal ?: if (day == today) mealNow() else "snack") }
    var photo by rememberSaveable(stateSaver = pictureSaver(ctx, "photo.jpg")) { mutableStateOf(null) }
    val preview = rememberPicture(photo)
    // The same meal from the side, to show how high the food is. Only ever sent along with [photo].
    var side by rememberSaveable(stateSaver = pictureSaver(ctx, "side.jpg")) { mutableStateOf(null) }
    val sidePreview = rememberPicture(side)
    var text by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var est by rememberSaveable(stateSaver = jsonSaver<Estimate?>()) { mutableStateOf(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
    var packaged by remember { mutableStateOf<Packaged?>(null) }
    var notFound by remember { mutableStateOf(false) }
    val foods by produceState<FoodSearch?>(null) { value = runCatching { FoodDb.load(ctx) }.getOrNull() }
    // The camera writes to one fixed file, so its address is worked out when it's needed, not on every screen.
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) local.launch { photo = withContext(Dispatchers.IO) { Photos.load(ctx, Photos.cameraUri(ctx)) }; if (photo == null) error = "That photo couldn't be read." }
    }
    fun shoot() = runCatching { camera.launch(Photos.cameraUri(ctx)) }
    fun loadSide(uri: Uri) = local.launch {
        val b = withContext(Dispatchers.IO) { Photos.load(ctx, uri) }
        if (b != null) side = b else error = "That photo couldn't be read."
    }
    val sideCamera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) loadSide(Photos.cameraUri(ctx, side = true)) }
    val sideGallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) loadSide(uri) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) local.launch { photo = withContext(Dispatchers.IO) { Photos.load(ctx, uri) }; if (photo == null) error = "That photo couldn't be read." }
    }
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { said ->
            text = (if (text.isBlank()) said else "$text, $said").take(400)
            error = null
        }
    }
    var shot by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (openCamera && !shot) shoot()
        shot = true
    }

    fun log(name: String, kcal: Int, p: Int?, c: Int?, f: Int?, items: List<FoodItem>, src: String, reg: Boolean) {
        val food = Food(newId(), name, kcal, p, c, f, meal, System.currentTimeMillis(), items, src)
        scope.launch {
            val done = Store.change(ctx) { cur ->
                val next = cur.withDay(day) { l -> l.copy(food = l.food + food) }
                if (reg && !isRegular(cur, name)) next.copy(regulars = next.regulars + Regular(newId(), name, kcal, p, c, f)) else next
            }
            snack.undoable(ctx, "Added $name", done)
        }
        onClose()
    }

    fun scanBarcode() {
        if (busy) return
        error = null
        notFound = false
        busy = true
        // Like an estimate, it can be stopped, and it gives up by itself when the phone never gets the scanner ready.
        job = local.launch {
            try {
                val ready = withTimeoutOrNull(SCANNER_WAIT_MS) {
                    try {
                        Barcodes.ready(ctx)
                    } catch (x: CancellationException) {
                        throw x
                    } catch (_: Exception) {
                        true
                    }
                } ?: false
                busy = false
                if (!ready) {
                    error = "The scanner isn't ready yet. Try again in a minute."
                    return@launch
                }
                val code = Barcodes.scan(ctx) ?: return@launch
                busy = true
                val p = Barcodes.lookup(code)
                if (p == null) notFound = true else packaged = p
            } catch (x: CancellationException) {
                throw x
            } catch (x: java.io.IOException) {
                error = "Couldn't reach Open Food Facts"
            } catch (x: Exception) {
                error = "Scanner needs Google Play services"
            } finally {
                busy = false
            }
        }
    }

    val parsed = remember(text, foods, photo) { if (photo == null && text.isNotBlank() && quickParse(text) == null) foods?.parse(text) else null }
    val allLocal = parsed != null && parsed.items.isNotEmpty() && parsed.unknown.isEmpty()
    val suggestions = remember(text, foods) {
        val t = text.trim()
        if (t.length < 2 || t.contains(',') || foods == null) emptyList() else foods!!.search(t, 6)
    }

    fun estimate(useAi: Boolean = !allLocal) {
        if (busy) {
            job?.cancel()
            busy = false
            return
        }
        val q = if (photo == null) quickParse(text) else null
        if (q != null) {
            log(q.first, q.second, null, null, null, emptyList(), "manual", false)
            return
        }
        if (text.isBlank() && photo == null) {
            error = "Describe the food, or add a photo."
            return
        }
        if (!useAi && parsed != null) {
            val items = parsed.items.map { it.item() }.map { EItem(it.n, it.q, it.kcal, it.kcal, it.p, it.c, it.f) }
            est = Estimate(items.joinToString(", ") { it.n }, items, "", "", "list")
            return
        }
        error = null
        busy = true
        job = local.launch {
            try {
                val r = Gemini.ask(d, Prompts.food(d, day, text, meal, photo != null, photo != null && side != null), if (photo == null) emptyList() else listOfNotNull(photo, side))
                val e = Estimate.from(r, photo != null)
                if (e == null) error = r.optString("tip").ifBlank { "No food found. Try again." } else est = e
            } catch (x: AiError) {
                error = x.message
            } catch (x: CancellationException) {
                throw x
            } catch (x: Exception) {
                error = "Something went wrong. Try again."
            } finally {
                busy = false
            }
        }
    }

    val title: @Composable () -> Unit = {
        Text("Log food", style = MaterialTheme.typography.headlineSmall)
        if (day != today) Text("Logging for ${Day.label(day)}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
    }
    val e = est
    if (e != null) {
        fun logIt() {
            val tt = e.totals()
            val name = e.title + when (e.mult) { 1.0 -> ""; 0.5 -> " (½×)"; else -> " (${e.mult}×)" }
            once { log(name, tt.kcal, tt.p, tt.c, tt.f, e.items.map { e.scaled(it) }, e.src, e.reg) }
        }
        PaneWithFoot(foot = {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { est = null }, modifier = Modifier.weight(1f).height(52.dp)) { Text("Discard") }
                Button(onClick = ::logIt, modifier = Modifier.weight(1f).height(52.dp)) { Text("Log it") }
            }
        }) {
            title()
            EstimateView(d, day, e, onChange = { est = it }, onDiscard = { est = null })
        }
        return
    }

    PaneWithFoot(foot = {
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(onClick = { estimate() }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            when {
                busy -> {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
                    Text("  Working… tap to stop")
                }
                photo == null && quickParse(text) != null -> Text("Log it")
                allLocal -> {
                    Icon(Icons.Filled.Check, contentDescription = null)
                    Text("  Add from the food list")
                }
                else -> {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                    Fit("  Estimate with Gemini")
                }
            }
        }
    }) {
        title()
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MEALS.forEach { m -> FilterChip(selected = meal == m, onClick = { meal = m }, label = { Text(MEAL_NAMES.getValue(m)) }) }
        }
        if (d.meals.isNotEmpty()) {
            Text("Saved meals", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                d.meals.forEach { m ->
                    AssistChip(
                        onClick = {
                            once {
                                scope.launch { snack.undoable(ctx, "Added ${m.name}", Store.change(ctx) { logMeal(it, day, m, meal) }) }
                                onClose()
                            }
                        },
                        label = { ChipLabel(m.name, fmt(m.parts.sumOf { it.kcal })) },
                        leadingIcon = { Icon(Icons.Filled.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SourceButton("Camera", Icons.Filled.PhotoCamera, Modifier.weight(1f)) { shoot() }
            SourceButton("Gallery", Icons.Filled.PhotoLibrary, Modifier.weight(1f)) { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            SourceButton("Barcode", Icons.Filled.QrCodeScanner, Modifier.weight(1f)) { scanBarcode() }
        }
        if (notFound) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Column(Modifier.padding(12.dp)) {
                    Text("Barcode not found", fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = {
                        notFound = false
                        side = null
                        text = "Packaged food: read the nutrition label and log one serving"
                        shoot()
                    }) { Text("Photo of the label") }
                }
            }
        }
        preview?.let { img ->
            PhotoPreview(img, "Your meal photo", "Remove photo", 240.dp) { photo = null; side = null }
            if (sidePreview != null) {
                PhotoPreview(sidePreview, "Your side photo", "Remove side photo", 160.dp) { side = null }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton(onClick = { runCatching { sideCamera.launch(Photos.cameraUri(ctx, side = true)) } }, modifier = Modifier.weight(1f).height(48.dp)) {
                        Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(20.dp))
                        Text("  Add side photo")
                    }
                    FilledTonalIconButton(onClick = { sideGallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = "Side photo from gallery")
                    }
                }
            }
        }
        OutlinedTextField(
            value = text, onValueChange = { text = it.take(400); error = null },
            label = { Text(if (photo != null) "Add details (optional)" else "What did you eat?") },
            placeholder = { Text("2 rotis, dal, a bowl of curd") },
            trailingIcon = {
                IconButton(onClick = {
                    val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                        .putExtra(RecognizerIntent.EXTRA_PROMPT, "What did you eat?")
                    try { voice.launch(i) } catch (x: ActivityNotFoundException) { error = "Voice typing isn't available" }
                }) { Icon(Icons.Filled.Mic, contentDescription = "Say it") }
            },
            minLines = 2, modifier = Modifier.fillMaxWidth(),
        )
        if (suggestions.isNotEmpty()) {
            Text("From the food list", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                suggestions.forEach { f ->
                    AssistChip(onClick = { picking = f.n }, label = { ChipLabel(f.n, "${f.k}") })
                }
            }
        }
        if (parsed != null && parsed.items.isNotEmpty() && parsed.unknown.isNotEmpty()) {
            Text("Not in the food list: " + parsed.unknown.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (allLocal && !busy) {
            TextButton(onClick = { estimate(useAi = true) }, modifier = Modifier.fillMaxWidth()) { Text("Ask Gemini instead") }
        }
    }

    val portion = picking?.let { n -> foods?.byName(n) }
    if (portion != null) {
        val f = portion
        PortionDialog(f, onDismiss = { picking = null }) { m ->
            picking = null
            val p = Parsed(f, m, f.n).item()
            log(f.n, p.kcal, p.p, p.c, p.f, listOf(p), "list", false)
        }
    }
    packaged?.let { pk ->
        PackagedDialog(pk, onDismiss = { packaged = null }) { grams ->
            packaged = null
            val k = grams / 100.0
            val item = FoodItem(pk.name, "${grams.roundToInt()} g", (pk.kcal100 * k).roundToInt(), (pk.p100 * k).roundToInt(), (pk.c100 * k).roundToInt(), (pk.f100 * k).roundToInt())
            log(pk.name, item.kcal, item.p, item.c, item.f, listOf(item), "barcode", false)
        }
    }
}

@Composable
private fun SourceButton(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, modifier = modifier.height(64.dp), contentPadding = PaddingValues(horizontal = 4.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null)
            Fit(label, MaterialTheme.typography.labelLarge)
        }
    }
}

/** Pick how much of a food-list item: servings in halves, or grams for foods counted by weight. */
@Composable
private fun PortionDialog(f: FoodRef, onDismiss: () -> Unit, onAdd: (Double) -> Unit) {
    val byWeight = f.unit == "g" || f.unit == "ml"
    var m by rememberSaveable { mutableStateOf(1.0) }
    val step = if (byWeight) 10.0 / f.g else 0.5
    val kcal = (f.k * m).roundToInt()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(f.n) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("1 serving: ${f.s}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { Amount(if (byWeight) "Amount" else portion(f, m), MaterialTheme.typography.titleSmall, MaterialTheme.colorScheme.onSurface) }
                    Stepper(if (byWeight) "${(f.g * m).roundToInt()} ${if (f.unit == "ml") "ml" else "g"}" else if (m == 0.5) "½" else dec2(m), { m = ((m - step) * 100).roundToInt() / 100.0 }, { m = ((m + step) * 100).roundToInt() / 100.0 }, "amount", minusEnabled = m > step + 1e-9)
                }
                Text("${fmt(kcal)} kcal", style = MaterialTheme.typography.displaySmall.copy(fontSize = 28.sp, lineHeight = 36.sp), fontWeight = FontWeight.Bold)
                Stats(listOf("${(f.p * m).roundToInt()} g" to "protein", "${(f.cb * m).roundToInt()} g" to "carbs", "${(f.f * m).roundToInt()} g" to "fat"))
            }
        },
        confirmButton = { TextButton(onClick = { onAdd(m) }) { Text("Log it") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun PackagedDialog(p: Packaged, onDismiss: () -> Unit, onAdd: (Double) -> Unit) {
    var grams by remember { mutableStateOf(p.servingG ?: 100.0) }
    val k = grams / 100.0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(p.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${fmt(p.kcal100)} kcal per 100 g", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Amount", modifier = Modifier.weight(1f))
                    Stepper("${grams.roundToInt()} g", { grams = (grams - 10).coerceAtLeast(5.0) }, { grams += 10 }, "grams", minusEnabled = grams > 10)
                }
                if (p.servingG != null) TextButton(onClick = { grams = p.servingG }) { Text("One serving (${p.servingG.roundToInt()} g)") }
                Text("${fmt(p.kcal100 * k)} kcal", style = MaterialTheme.typography.displaySmall.copy(fontSize = 28.sp, lineHeight = 36.sp), fontWeight = FontWeight.Bold)
                Stats(listOf("${(p.p100 * k).roundToInt()} g" to "protein", "${(p.c100 * k).roundToInt()} g" to "carbs", "${(p.f100 * k).roundToInt()} g" to "fat"))
            }
        },
        confirmButton = { TextButton(onClick = { onAdd(grams) }) { Text("Log it") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun EstimateView(d: AppData, day: String, e: Estimate, onChange: (Estimate) -> Unit, onDiscard: () -> Unit) {
    Row(verticalAlignment = Alignment.Top) {
        Text(e.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (e.conf.isNotBlank()) Text("${e.conf} confidence", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    e.items.forEachIndexed { i, it ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(it.n, fontWeight = FontWeight.SemiBold)
                if (it.q.isNotBlank()) Amount(it.q)
            }
            OutlinedTextField(
                value = if (it.kcal == 0) "" else it.kcal.toString(),
                onValueChange = { v -> onChange(e.copy(items = e.items.toMutableList().also { l -> l[i] = it.copy(kcal = digits(v, 5).toIntOrNull() ?: 0) })) },
                singleLine = true, suffix = { Text("kcal") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.width(120.dp),
            )
            IconButton(onClick = {
                val rest = e.items.filterIndexed { j, _ -> j != i }
                // The name says what's in it, so it's made anew from what's left.
                if (rest.isEmpty()) onDiscard() else onChange(e.copy(items = rest, title = rest.joinToString(", ") { x -> x.n }))
            }) { Icon(Icons.Filled.Close, contentDescription = "Remove ${it.n}") }
        }
    }
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        val ms = listOf(0.5, 1.0, 1.5, 2.0)
        ms.forEachIndexed { i, m ->
            SegmentedButton(selected = e.mult == m, onClick = { onChange(e.copy(mult = m)) }, shape = SegmentedButtonDefaults.itemShape(i, ms.size)) {
                Fit(when (m) { 0.5 -> "½×"; 1.0 -> "1×"; 1.5 -> "1.5×"; else -> "2×" })
            }
        }
    }
    val tt = e.totals()
    Row(verticalAlignment = Alignment.Bottom) {
        Text("${fmt(tt.kcal)} kcal", style = MaterialTheme.typography.displaySmall.copy(fontSize = 28.sp, lineHeight = 36.sp), fontWeight = FontWeight.Bold)
    }
    Stats(listOf("${tt.p} g" to "protein", "${tt.c} g" to "carbs", "${tt.f} g" to "fat"))
    val left = target(d, day) - totals(dayLog(d, day).food).kcal - tt.kcal
    Text(
        if (left < 0) "${fmt(-left)} kcal over" else "${fmt(left)} kcal left",
        color = if (left < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold,
    )
    if (e.tip.isNotBlank()) {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Row(Modifier.padding(12.dp)) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
                Text("  " + e.tip)
            }
        }
    }
    Row(Modifier.fillMaxWidth().clickable { onChange(e.copy(reg = !e.reg)) }, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = e.reg, onCheckedChange = { onChange(e.copy(reg = it)) })
        Text("Add to favourites")
    }
}
