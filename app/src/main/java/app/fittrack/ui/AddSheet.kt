package app.fittrack.ui

import androidx.compose.runtime.key
import android.graphics.BitmapFactory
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
import androidx.compose.ui.text.style.TextOverflow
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
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.fittrack.ai.AiError
import app.fittrack.ai.Gemini
import app.fittrack.ai.Photos
import app.fittrack.ai.Prompts
import app.fittrack.data.Activity
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.ExLog
import app.fittrack.data.Food
import app.fittrack.data.FoodItem
import app.fittrack.data.INTENSITY_NAMES
import app.fittrack.data.MEALS
import app.fittrack.data.MEAL_NAMES
import app.fittrack.data.Regular
import app.fittrack.data.Store
import app.fittrack.data.Totals
import app.fittrack.data.WORKOUT_TYPES
import app.fittrack.data.currentKg
import app.fittrack.data.dayLog
import app.fittrack.data.fmt
import app.fittrack.data.isRegular
import app.fittrack.data.mealNow
import app.fittrack.data.metKcal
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

private data class EItem(val n: String, val q: String, val k0: Int, val kcal: Int, val p: Int, val c: Int, val f: Int)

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

/** The sheet for logging food: search, voice, photo, barcode and saved meals. [start] is "food", "camera" or a meal key. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodSheet(d: AppData, day: String, start: String, scope: CoroutineScope, snack: SnackbarHostState, onClose: () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onClose, sheetState = state) {
        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Log food", style = MaterialTheme.typography.headlineSmall)
            if (day != Day.today()) Text("Logging for ${Day.label(day)}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            FoodPane(d, day, start == "camera", start.takeIf { it in MEALS }, scope, snack, onClose)
        }
    }
}

/** The sheet for logging an activity: a walk, a run, a sport or a workout done elsewhere. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivitySheet(d: AppData, day: String, scope: CoroutineScope, snack: SnackbarHostState, onClose: () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onClose, sheetState = state) {
        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            var forDay by remember { mutableStateOf(day) }
            Text("Log activity", style = MaterialTheme.typography.headlineSmall)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (0..2).map { Day.add(day, -it.toLong()) }.forEach { x ->
                    FilterChip(selected = forDay == x, onClick = { forDay = x }, label = { Text(Day.label(x)) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            ActivityPane(d, forDay, scope, snack, onClose)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FoodPane(d: AppData, day: String, openCamera: Boolean, startMeal: String?, scope: CoroutineScope, snack: SnackbarHostState, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val local = rememberCoroutineScope()
    var meal by remember { mutableStateOf(startMeal ?: if (day == Day.today()) mealNow() else "snack") }
    var photo by remember { mutableStateOf<ByteArray?>(null) }
    val preview = remember(photo) { photo?.let { b -> BitmapFactory.decodeByteArray(b, 0, b.size)?.asImageBitmap() } }
    var text by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var est by remember { mutableStateOf<Estimate?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    var picking by remember { mutableStateOf<FoodRef?>(null) }
    var packaged by remember { mutableStateOf<Packaged?>(null) }
    var notFound by remember { mutableStateOf(false) }
    val foods by produceState<FoodSearch?>(null) { value = runCatching { FoodDb.load(ctx) }.getOrNull() }
    val camUri = remember { Photos.cameraUri(ctx) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) local.launch { photo = withContext(Dispatchers.IO) { Photos.load(ctx, camUri) }; if (photo == null) error = "That photo couldn't be read." }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) local.launch { photo = withContext(Dispatchers.IO) { Photos.load(ctx, uri) }; if (photo == null) error = "That photo couldn't be read." }
    }
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { said ->
            text = (if (text.isBlank()) said else "$text, $said").take(400)
            error = null
        }
    }
    LaunchedEffect(Unit) { if (openCamera) runCatching { camera.launch(camUri) } }

    fun log(name: String, kcal: Int, p: Int?, c: Int?, f: Int?, items: List<FoodItem>, src: String, reg: Boolean) {
        val food = Food(newId(), name, kcal, p, c, f, meal, System.currentTimeMillis(), items, src)
        scope.launch {
            Store.update(ctx, undoable = true) { cur ->
                val next = cur.withDay(day) { l -> l.copy(food = l.food + food) }
                if (reg && !isRegular(cur, name)) next.copy(regulars = next.regulars + Regular(newId(), name, kcal, p, c, f)) else next
            }
            snack.undoable(ctx, "$name · ${fmt(kcal)} kcal")
        }
        onClose()
    }

    fun scanBarcode() {
        error = null
        notFound = false
        local.launch {
            try {
                busy = true
                val ready = runCatching { Barcodes.ready(ctx) }.getOrDefault(true)
                busy = false
                if (!ready) {
                    error = "The barcode scanner is still downloading in Google Play services. Try again in a minute."
                    return@launch
                }
                val code = Barcodes.scan(ctx) ?: return@launch
                busy = true
                val p = Barcodes.lookup(code)
                if (p == null) notFound = true else packaged = p
            } catch (x: CancellationException) {
                throw x
            } catch (x: java.io.IOException) {
                error = "Couldn't reach Open Food Facts. Check the connection and try again."
            } catch (x: Exception) {
                error = "The scanner didn't start. It needs Google Play services."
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
                val r = Gemini.ask(d, Prompts.food(d, day, text, meal, photo != null), photo)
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

    val e = est
    if (e != null) {
        EstimateView(d, day, e, onChange = { est = it }, onDiscard = { est = null }) {
            val tt = e.totals()
            val name = e.title + when (e.mult) { 1.0 -> ""; 0.5 -> " (½×)"; else -> " (${e.mult}×)" }
            log(name, tt.kcal, tt.p, tt.c, tt.f, e.items.map { e.scaled(it) }, e.src, e.reg)
        }
        return
    }

    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MEALS.forEach { m -> FilterChip(selected = meal == m, onClick = { meal = m }, label = { Text(MEAL_NAMES.getValue(m)) }) }
    }
    if (d.meals.isNotEmpty()) {
        Text("Saved meals", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            d.meals.forEach { m ->
                AssistChip(
                    onClick = {
                        scope.launch {
                            Store.update(ctx, undoable = true) { logMeal(it, day, m, meal) }
                            snack.undoable(ctx, "${m.name} · ${fmt(m.parts.sumOf { it.kcal })} kcal")
                        }
                        onClose()
                    },
                    label = { Text("${m.name} · ${fmt(m.parts.sumOf { it.kcal })}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Filled.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SourceButton("Camera", Icons.Filled.PhotoCamera, Modifier.weight(1f)) { runCatching { camera.launch(camUri) } }
        SourceButton("Gallery", Icons.Filled.PhotoLibrary, Modifier.weight(1f)) { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        SourceButton("Barcode", Icons.Filled.QrCodeScanner, Modifier.weight(1f)) { scanBarcode() }
    }
    if (notFound) {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Column(Modifier.padding(12.dp)) {
                Text("That barcode isn't on Open Food Facts yet.", fontWeight = FontWeight.SemiBold)
                Text("Take a photo of the nutrition label and Gemini will read it.", style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = {
                    notFound = false
                    text = "Packaged food: read the nutrition label and log one serving"
                    runCatching { camera.launch(camUri) }
                }) { Text("Photo of the label") }
            }
        }
    }
    preview?.let { img ->
        Box {
            Image(img, contentDescription = "Your meal photo", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp).clip(RoundedCornerShape(16.dp)))
            FilledTonalIconButton(onClick = { photo = null }, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) { Icon(Icons.Filled.Close, contentDescription = "Remove photo") }
        }
    }
    OutlinedTextField(
        value = text, onValueChange = { text = it.take(400); error = null },
        label = { Text(if (photo != null) "Add details (optional)" else "What did you eat?") },
        placeholder = { Text("e.g. 2 rotis, dal, a bowl of curd") },
        trailingIcon = {
            IconButton(onClick = {
                val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                    .putExtra(RecognizerIntent.EXTRA_PROMPT, "What did you eat?")
                try { voice.launch(i) } catch (x: ActivityNotFoundException) { error = "Voice typing isn't available on this phone." }
            }) { Icon(Icons.Filled.Mic, contentDescription = "Say it") }
        },
        minLines = 2, modifier = Modifier.fillMaxWidth(),
    )
    if (suggestions.isNotEmpty()) {
        Text("From the food list", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            suggestions.forEach { f ->
                AssistChip(onClick = { picking = f }, label = { Text("${f.n} · ${f.k}", maxLines = 1, overflow = TextOverflow.Ellipsis) })
            }
        }
    }
    if (parsed != null && parsed.items.isNotEmpty() && parsed.unknown.isNotEmpty()) {
        Text("Not in the food list: " + parsed.unknown.joinToString(", ") + ". Gemini will estimate it all.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    } else if (!allLocal) {
        Text("Or log a number as is: \"Banana 105 kcal\" or \"250\".", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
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
                Text("  Estimate with Gemini")
            }
        }
    }
    if (allLocal && !busy) {
        TextButton(onClick = { estimate(useAi = true) }, modifier = Modifier.fillMaxWidth()) { Text("Ask Gemini instead") }
    }

    picking?.let { f ->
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
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

/** Pick how much of a food-list item: servings in halves, or grams for foods counted by weight. */
@Composable
private fun PortionDialog(f: FoodRef, onDismiss: () -> Unit, onAdd: (Double) -> Unit) {
    val byWeight = f.unit == "g" || f.unit == "ml"
    var m by remember { mutableStateOf(1.0) }
    val step = if (byWeight) 10.0 / f.g else 0.5
    val kcal = (f.k * m).roundToInt()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(f.n) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("1 serving: ${f.s}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (byWeight) "Amount" else portion(f, m), modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Stepper(if (byWeight) "${(f.g * m).roundToInt()} ${if (f.unit == "ml") "ml" else "g"}" else if (m == 0.5) "½" else dec2(m), { m = ((m - step) * 100).roundToInt() / 100.0 }, { m = ((m + step) * 100).roundToInt() / 100.0 }, "amount", minusEnabled = m > step + 1e-9)
                }
                Text("${fmt(kcal)} kcal", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("P ${(f.p * m).roundToInt()} · C ${(f.cb * m).roundToInt()} · F ${(f.f * m).roundToInt()} g", color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                Text("Per 100 g: ${fmt(p.kcal100)} kcal · P ${p.p100.roundToInt()} · C ${p.c100.roundToInt()} · F ${p.f100.roundToInt()}" + (p.serving?.let { "\nServing on the pack: $it" } ?: ""), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Amount", modifier = Modifier.weight(1f))
                    Stepper("${grams.roundToInt()} g", { grams = (grams - 10).coerceAtLeast(5.0) }, { grams += 10 }, "grams", minusEnabled = grams > 10)
                }
                if (p.servingG != null) TextButton(onClick = { grams = p.servingG }) { Text("One serving (${p.servingG.roundToInt()} g)") }
                Text("${fmt(p.kcal100 * k)} kcal", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("From Open Food Facts. Check it against the pack.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = { onAdd(grams) }) { Text("Log it") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun EstimateView(d: AppData, day: String, e: Estimate, onChange: (Estimate) -> Unit, onDiscard: () -> Unit, onLog: () -> Unit) {
    Row(verticalAlignment = Alignment.Top) {
        Text(e.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (e.conf.isNotBlank()) Text("${e.conf} confidence", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    e.items.forEachIndexed { i, it ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(it.n, fontWeight = FontWeight.SemiBold)
                if (it.q.isNotBlank()) Text(it.q, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                if (rest.isEmpty()) onDiscard() else onChange(e.copy(items = rest))
            }) { Icon(Icons.Filled.Close, contentDescription = "Remove ${it.n}") }
        }
    }
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        val ms = listOf(0.5, 1.0, 1.5, 2.0)
        ms.forEachIndexed { i, m ->
            SegmentedButton(selected = e.mult == m, onClick = { onChange(e.copy(mult = m)) }, shape = SegmentedButtonDefaults.itemShape(i, ms.size)) {
                Text(when (m) { 0.5 -> "½×"; 1.0 -> "1×"; 1.5 -> "1.5×"; else -> "2×" })
            }
        }
    }
    val tt = e.totals()
    Row(verticalAlignment = Alignment.Bottom) {
        Text("${fmt(tt.kcal)} kcal", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("   P ${tt.p} · C ${tt.c} · F ${tt.f}", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
    }
    val left = target(d, day) - totals(dayLog(d, day).food).kcal - tt.kcal
    Text(
        if (left < 0) "${fmt(-left)} kcal over after this" else "${fmt(left)} kcal left after this",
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
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(onClick = onDiscard, modifier = Modifier.weight(1f).height(52.dp)) { Text("Discard") }
        Button(onClick = onLog, modifier = Modifier.weight(1f).height(52.dp)) { Text("Log it") }
    }
}

private data class ExRow(val n: String = "", val sets: String = "", val reps: String = "", val kg: String = "")

@Composable
private fun ActivityPane(d: AppData, day: String, scope: CoroutineScope, snack: SnackbarHostState, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val local = rememberCoroutineScope()
    var type by remember { mutableStateOf("walk") }
    var minutes by remember { mutableStateOf("") }
    var intensity by remember { mutableStateOf("mod") }
    var name by remember { mutableStateOf("") }
    var kcal by remember { mutableStateOf("") }
    var describe by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val ex = remember { mutableStateListOf<ExRow>() }
    val auto = metKcal(type, intensity, minutes.toIntOrNull() ?: 0, currentKg(d))
    val today = Day.today()
    val recent = remember(d) {
        val seen = mutableSetOf<String>()
        d.days.keys.filter { it <= today }.sortedDescending().take(30).flatMap { k -> d.days.getValue(k).act.sortedByDescending { it.t } }
            .filter { seen.add(it.name.lowercase() + "|" + it.type + "|" + it.min) }.take(6)
    }

    fun save(a: Activity) {
        scope.launch {
            Store.update(ctx, undoable = true) { it.withDay(day) { l -> l.copy(act = l.act + a) } }
            snack.undoable(ctx, "${a.name} · ${fmt(a.kcal)} kcal burned")
        }
        onClose()
    }

    if (recent.isNotEmpty()) {
        Text("Recent", style = MaterialTheme.typography.labelLarge)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            recent.forEach { a ->
                AssistChip(
                    onClick = { save(a.copy(id = newId(), t = System.currentTimeMillis(), src = "again")) },
                    label = { Text(a.name + if (a.min > 0) " · ${a.min} min" else " · ${fmt(a.kcal)} kcal") },
                    trailingIcon = { Icon(Icons.Filled.Add, contentDescription = "Log again", modifier = Modifier.size(18.dp)) },
                )
            }
        }
    }
    OutlinedTextField(
        value = describe, onValueChange = { describe = it.take(400) },
        label = { Text("Describe it (optional)") },
        placeholder = { Text("e.g. 45 min gym: bench 3×10 at 20 kg, squats 4×8") },
        minLines = 2, modifier = Modifier.fillMaxWidth(),
    )
    OutlinedButton(
        enabled = describe.isNotBlank() && !busy,
        onClick = {
            error = null
            busy = true
            local.launch {
                try {
                    val r = Gemini.ask(d, Prompts.workout(d, describe))
                    val t = r.optString("type").lowercase()
                    if (t !in WORKOUT_TYPES) {
                        error = r.optString("note").ifBlank { "That didn't look like a workout." }
                    } else {
                        type = t
                        r.optInt("minutes", 0).takeIf { it > 0 }?.let { minutes = it.toString() }
                        intensity = Prompts.intensityOf(r.optString("intensity"))
                        name = r.optString("title")
                        r.optInt("kcal", 0).takeIf { it > 0 }?.let { kcal = it.toString() }
                        ex.clear()
                        r.optJSONArray("exercises")?.let { arr ->
                            for (i in 0 until minOf(arr.length(), 20)) {
                                val o = arr.optJSONObject(i) ?: continue
                                val n = o.optString("name")
                                if (n.isNotBlank()) ex += ExRow(n, o.optInt("sets", 0).takeIf { it > 0 }?.toString() ?: "", o.optInt("reps", 0).takeIf { it > 0 }?.toString() ?: "", if (o.isNull("kg")) "" else o.optDouble("kg", 0.0).takeIf { it > 0 }?.toString() ?: "")
                            }
                        }
                    }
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
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Icon(Icons.Filled.AutoAwesome, contentDescription = null)
        Text("  Fill in with Gemini")
    }
    Text("Type", style = MaterialTheme.typography.labelLarge)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        WORKOUT_TYPES.forEach { (k, t) -> FilterChip(selected = type == k, onClick = { type = k; if (k == "gym" && ex.isEmpty()) ex += ExRow() }, label = { Text(t.name) }) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(minutes, { minutes = digits(it, 3) }, label = { Text("Minutes") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.width(110.dp))
        SingleChoiceSegmentedButtonRow(Modifier.weight(1f)) {
            val ins = listOf("easy", "mod", "hard")
            ins.forEachIndexed { i, k ->
                SegmentedButton(selected = intensity == k, onClick = { intensity = k }, shape = SegmentedButtonDefaults.itemShape(i, ins.size)) { Text(if (k == "mod") "Mod" else INTENSITY_NAMES.getValue(k)) }
            }
        }
    }
    OutlinedTextField(name, { name = it.take(40) }, label = { Text("Name (optional)") }, placeholder = { Text(if (type == "gym") "Leg day" else WORKOUT_TYPES.getValue(type).name) }, singleLine = true, modifier = Modifier.fillMaxWidth())
    if (ex.isNotEmpty()) Text("Exercises", style = MaterialTheme.typography.labelLarge)
    ex.forEachIndexed { i, row ->
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(row.n, { ex[i] = row.copy(n = it.take(40)) }, label = { Text("Exercise") }, singleLine = true, modifier = Modifier.weight(2.2f))
            OutlinedTextField(row.sets, { ex[i] = row.copy(sets = digits(it, 2)) }, label = { Text("Sets") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
            OutlinedTextField(row.reps, { ex[i] = row.copy(reps = digits(it, 3)) }, label = { Text("Reps") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
            OutlinedTextField(row.kg, { ex[i] = row.copy(kg = decimal(it, 5)) }, label = { Text("kg") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
            IconButton(onClick = { ex.removeAt(i) }, colors = IconButtonDefaults.iconButtonColors()) { Icon(Icons.Filled.Close, contentDescription = "Remove exercise ${i + 1}") }
        }
    }
    OutlinedButton(onClick = { ex += ExRow() }, modifier = Modifier.fillMaxWidth()) { Text("Add exercise") }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("kcal burned", fontWeight = FontWeight.SemiBold)
            Text(
                if (kcal.isNotBlank()) "Your number, or Gemini's" else if ((minutes.toIntOrNull() ?: 0) > 0) "Estimate from your weight, type and intensity" else "Add minutes for an estimate",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedTextField(kcal, { kcal = digits(it, 4) }, placeholder = { Text(if (auto > 0) "$auto" else "") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.width(120.dp))
    }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    Spacer(Modifier.height(4.dp))
    Button(
        onClick = {
            val min = minutes.toIntOrNull() ?: 0
            val list = ex.filter { it.n.isNotBlank() }.map { ExLog(it.n.trim(), it.sets.toIntOrNull(), it.reps.toIntOrNull(), it.kg.toDoubleOrNull()) }
            if (min == 0 && list.isEmpty()) {
                error = "Add the minutes or an exercise."
            } else {
                save(Activity(newId(), type, name.trim().ifEmpty { WORKOUT_TYPES.getValue(type).name }, min, intensity, kcal.toIntOrNull() ?: auto, System.currentTimeMillis(), list, if (kcal.isNotBlank()) "own" else "manual"))
            }
        },
        modifier = Modifier.fillMaxWidth().height(52.dp),
    ) { Text("Log workout") }
}
