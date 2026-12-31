package app.fittrack.ui

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.fittrack.anim.LIT
import app.fittrack.data.Day
import app.fittrack.data.MUSCLE_PARTS
import app.fittrack.data.WorkoutState
import app.fittrack.data.muscleLevel
import app.fittrack.data.muscleSets
import app.fittrack.data.weekStart
import kotlin.math.roundToInt

/** The shade of a part: the base body colour, then the lit orange in three strengths. */
private fun shade(level: Int, base: Color): Color = when (level) {
    0 -> base
    1 -> LIT.copy(alpha = 0.38f)
    2 -> LIT.copy(alpha = 0.68f)
    else -> LIT
}

/** "Muscles": this week's (or last week's) sets per muscle, on a front and back body map, with the numbers. */
@Composable
fun MusclesCard(w: WorkoutState, today: String) {
    val c = MaterialTheme.colorScheme
    var last by rememberSaveable { mutableStateOf(false) }
    // Read from the file the first time: without the list, no exercise says which muscles it works.
    val exercises = rememberExercises().orEmpty()
    val from = Day.add(weekStart(today), if (last) -7 else 0)
    val to = if (last) Day.add(from, 6) else today
    val sets = remember(w.sessions, exercises, from, to) { muscleSets(w, exercises, from, to) }
    FitCard {
        // With large text the weeks take a row of their own.
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
            Text("Muscles", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !last, onClick = { last = false }, label = { Text("This week") }, modifier = Modifier.heightIn(min = 40.dp))
                FilterChip(selected = last, onClick = { last = true }, label = { Text("Last week") }, modifier = Modifier.heightIn(min = 40.dp))
            }
        }
        MuscleMap(sets, Modifier.fillMaxWidth().padding(top = 12.dp))
        Legend(Modifier.padding(top = 8.dp))
        // Every part with its sets, most first; untrained ones last and faint, so gaps show.
        val rows = MUSCLE_PARTS.entries.sortedByDescending { sets[it.key] ?: 0.0 }
        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            rows.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    pair.forEach { (k, name) ->
                        val n = sets[k] ?: 0.0
                        Row(Modifier.weight(1f).heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(shade(muscleLevel(n), c.onSurface.copy(alpha = 0.12f).compositeOver(c.surfaceContainer))))
                            Fit(name, MaterialTheme.typography.bodyMedium, Modifier.weight(1f).padding(horizontal = 8.dp), if (n < 0.5) c.onSurfaceVariant else c.onSurface)
                            Text(setsText(n), style = MaterialTheme.typography.titleSmall, color = if (n < 0.5) c.onSurfaceVariant else c.onSurface)
                        }
                    }
                    if (pair.size == 1) Box(Modifier.weight(1f))
                }
            }
        }
    }
}

/** Whole sets, with a half shown when helper muscles made one. */
private fun setsText(n: Double): String = if (n % 1.0 == 0.0) "${n.toInt()}" else if ((n * 2) % 1.0 == 0.0) "${n.toInt()}½" else "${n.roundToInt()}"

@Composable
private fun Legend(modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Text("Sets", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
        listOf(1 to "1–5", 2 to "6–11", 3 to "12+").forEach { (lvl, label) ->
            Box(Modifier.padding(start = 12.dp).size(12.dp).clip(RoundedCornerShape(3.dp)).background(shade(lvl, c.surfaceContainerHighest)))
            Text(label, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
        }
    }
}

/** A front and a back view of a body, each part shaded by how many sets it got. */
@Composable
fun MuscleMap(sets: Map<String, Double>, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    // Opaque, so where the body's shapes overlap it stays one even tone.
    val base = c.onSurface.copy(alpha = 0.12f).compositeOver(c.surfaceContainer)
    val gap = c.surfaceContainer
    val worked = MUSCLE_PARTS.filter { (sets[it.key] ?: 0.0) >= 0.5 }.values
    Row(
        modifier.semantics { contentDescription = if (worked.isEmpty()) "No muscles worked yet" else "Worked: " + worked.joinToString(", ") },
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        listOf(true, false).forEach { front ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.size(110.dp, 220.dp)) { body(front, sets, base, gap) }
                Text(if (front) "Front" else "Back", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
            }
        }
    }
}

/** Draws one view in a 100 × 200 box: the body, then each part over it in its shade. */
private fun DrawScope.body(front: Boolean, sets: Map<String, Double>, base: Color, gap: Color) {
    val s = size.height / 200f
    val ox = (size.width - 100f * s) / 2f
    fun p(x: Float, y: Float) = Offset(ox + x * s, y * s)
    fun col(part: String) = shade(muscleLevel(sets[part] ?: 0.0), base)
    fun limb(a: Offset, b: Offset, w: Float, color: Color) = drawLine(color, a, b, strokeWidth = w * s, cap = StrokeCap.Round)
    fun both(f: (Float) -> Unit) { f(1f); f(-1f) }
    fun mx(x: Float, side: Float) = 50f + (x - 50f) * side
    fun rect(x0: Float, y0: Float, x1: Float, y1: Float, r: Float, color: Color) =
        drawRoundRect(color, p(x0, y0), Size((x1 - x0) * s, (y1 - y0) * s), CornerRadius(r * s))
    fun oval(cx: Float, cy: Float, rx: Float, ry: Float, color: Color) = drawOval(color, p(cx - rx, cy - ry), Size(2 * rx * s, 2 * ry * s))
    fun poly(pts: List<Pair<Float, Float>>, color: Color) {
        val path = Path().apply { pts.forEachIndexed { i, (x, y) -> val o = p(x, y); if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }; close() }
        drawPath(path, color)
        drawPath(path, color, style = Stroke(width = 3f * s, join = StrokeJoin.Round))
    }

    // The body.
    drawCircle(base, 10.5f * s, p(50f, 15f))
    limb(p(50f, 24f), p(50f, 32f), 9f, base)
    // Shoulders wider than the waist, then the hips.
    poly(listOf(31f to 33f, 69f to 33f, 64f to 92f, 36f to 92f), base)
    poly(listOf(36f to 88f, 64f to 88f, 66f to 110f, 34f to 110f), base)
    both { d ->
        oval(mx(29f, d), 40f, 9f, 8.5f, base)
        limb(p(mx(25f, d), 46f), p(mx(21f, d), 76f), 11f, base)
        limb(p(mx(20f, d), 80f), p(mx(17f, d), 106f), 9f, base)
        drawCircle(base, 5f * s, p(mx(16f, d), 112f))
        limb(p(mx(43f, d), 108f), p(mx(41f, d), 148f), 16f, base)
        limb(p(mx(41f, d), 154f), p(mx(41f, d), 188f), 11f, base)
        oval(mx(39f, d), 193f, 6f, 3f, base)
    }

    // The parts.
    both { d -> oval(mx(29f, d), 40f, 8f, 7.5f, col("front_delt")) }
    both { d -> limb(p(mx(20f, d), 82f), p(mx(17.5f, d), 104f), 7f, col("forearms")) }
    if (front) {
        both { d -> rect(if (d > 0) 33f else 51f, 36f, if (d > 0) 49f else 67f, 56f, 7f, col("chest")) }
        rect(39f, 59f, 61f, 95f, 6f, col("abs"))
        listOf(68f, 77f, 86f).forEach { y -> drawLine(gap, p(39f, y), p(61f, y), strokeWidth = 1.5f * s) }
        drawLine(gap, p(50f, 59f), p(50f, 95f), strokeWidth = 1.5f * s)
        both { d -> limb(p(mx(25f, d), 48f), p(mx(22f, d), 72f), 8f, col("biceps")) }
        both { d -> limb(p(mx(43f, d), 110f), p(mx(41.5f, d), 146f), 12.5f, col("quads")) }
    } else {
        both { d -> poly(listOf(34f to 44f, 48f to 52f, 48f to 86f, 38f to 78f, 33f to 60f).map { (x, y) -> mx(x, d) to y }, col("lats")) }
        poly(listOf(50f to 27f, 37f to 38f, 50f to 58f, 63f to 38f), col("traps"))
        rect(41f, 82f, 59f, 97f, 5f, col("lower_back"))
        both { d -> limb(p(mx(25f, d), 48f), p(mx(22f, d), 72f), 8f, col("triceps")) }
        both { d -> oval(mx(43.5f, d), 104f, 8.5f, 8f, col("glutes")) }
        both { d -> limb(p(mx(43f, d), 115f), p(mx(41.5f, d), 146f), 12.5f, col("hamstrings")) }
        both { d -> limb(p(mx(41f, d), 157f), p(mx(41f, d), 177f), 10f, col("calves")) }
    }
}
