package app.fittrack.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.fittrack.ai.AiError
import app.fittrack.ai.Gemini
import app.fittrack.ai.Prompts
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.Store
import app.fittrack.data.Tip
import app.fittrack.data.Tips
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun CoachScreen(d: AppData, openGoals: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var range by rememberSaveable { mutableStateOf("day") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val key = "$range:${Day.today()}"
    val tips = d.tips?.takeIf { it.key == key }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Coach", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf("day" to "Today", "week" to "This week").forEachIndexed { i, (k, label) ->
                SegmentedButton(selected = range == k, onClick = { range = k; error = null }, shape = SegmentedButtonDefaults.itemShape(i, 2)) { Text(label) }
            }
        }
        if (d.apiKey.isBlank()) {
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Coach tips, food photos and estimates use Gemini with your own API key.")
                    TextButton(onClick = openGoals) { Text("Add your key in Settings") }
                }
            }
        }
        if (tips != null) {
            Text(tips.headline, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
            tips.tips.forEachIndexed { i, t ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(32.dp).background(MaterialTheme.colorScheme.primary, CircleShape), contentAlignment = Alignment.Center) {
                            Text("${i + 1}", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(t.title, fontWeight = FontWeight.Bold)
                            Text(t.text)
                        }
                    }
                }
            }
            Text("From " + DateTimeFormatter.ofPattern("h:mm a").format(Instant.ofEpochMilli(tips.at).atZone(ZoneId.systemDefault())), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else if (!busy) {
            Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(56.dp))
                Text(if (range == "day") "Tips for the rest of today" else "Your week in review", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                Text("Based on your food, workouts and weight.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(
            enabled = !busy && d.apiKey.isNotBlank(),
            onClick = {
                busy = true
                error = null
                val week = range == "week"
                scope.launch {
                    try {
                        val r = Gemini.ask(d, Prompts.coach(d, week))
                        val arr = r.optJSONArray("tips")
                        val list = (0 until (arr?.length() ?: 0)).mapNotNull { arr?.optJSONObject(it) }.map { Tip(it.optString("title"), it.optString("text")) }.take(3)
                        if (list.isEmpty() && r.optString("headline").isBlank()) error = "No tips came back. Try again."
                        else Store.update(ctx) { it.copy(tips = Tips(key, r.optString("headline"), list, System.currentTimeMillis())) }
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
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            if (busy) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
                Text("  Thinking…")
            } else {
                Text(if (tips != null) "Refresh" else "Get insights")
            }
        }
    }
}
