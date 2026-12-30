package app.fittrack.ui

import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Pool
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.SportsTennis
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.fittrack.data.Activity
import app.fittrack.data.INTENSITY_NAMES
import app.fittrack.data.WORKOUT_TYPES
import app.fittrack.data.fmt
import app.fittrack.data.kg1
import app.fittrack.data.setsText

fun activityIcon(type: String): ImageVector = when (type) {
    "walk" -> Icons.AutoMirrored.Filled.DirectionsWalk
    "run" -> Icons.AutoMirrored.Filled.DirectionsRun
    "cycle" -> Icons.AutoMirrored.Filled.DirectionsBike
    "swim" -> Icons.Filled.Pool
    "yoga" -> Icons.Filled.SelfImprovement
    "sport" -> Icons.Filled.SportsTennis
    "gym" -> Icons.Filled.FitnessCenter
    else -> Icons.Filled.LocalFireDepartment
}

/** A day's walks, runs and other activities, each opening its details, and a last row to log another. */
@Composable
fun ActivityCard(acts: List<Activity>, onOpen: (Activity) -> Unit, onAdd: () -> Unit) {
    Group {
        acts.sortedBy { it.t }.forEach { a ->
            row { shape ->
                ListRow(
                    shape, a.name,
                    if (a.min > 0) "${a.min} min" else null,
                    icon = activityIcon(a.type),
                    iconTint = MaterialTheme.colorScheme.onTertiaryContainer, iconBg = MaterialTheme.colorScheme.tertiaryContainer,
                    onClick = { onOpen(a) },
                    trailing = { Text("${fmt(a.kcal)} kcal", style = MaterialTheme.typography.titleMedium, maxLines = 1) },
                )
            }
        }
        row { shape ->
            ListRow(
                shape, "Log activity", null, icon = Icons.Filled.Add,
                iconTint = MaterialTheme.colorScheme.onPrimary, iconBg = MaterialTheme.colorScheme.primary, onClick = onAdd,
            )
        }
    }
}

/** What an activity was, with Log again and Delete. */
@Composable
fun ActivityDialog(a: Activity, onDismiss: () -> Unit, onAgain: () -> Unit, onDelete: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(a.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${fmt(a.kcal)} kcal burned", style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp, lineHeight = 32.sp), fontWeight = FontWeight.Bold)
                Stats(listOfNotNull(if (a.min > 0) "${a.min}" to "min" else null, INTENSITY_NAMES[a.intensity]?.let { it to "effort" }, timeOf(a.t).ifEmpty { null }?.let { it to "time" }))
                a.ex.forEach { x ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(x.n, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Facts(if (x.sets != null && x.reps != null) "${x.sets} × ${x.reps}" else x.sets?.let { setsText(it) } ?: "–", x.kg?.let { "${kg1(it)} kg" })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onAgain) { Text("Log again") } },
        dismissButton = { TextButton(onClick = onDelete) { Text("Delete") } },
    )
}
