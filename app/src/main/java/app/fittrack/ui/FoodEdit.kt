package app.fittrack.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.fittrack.data.Food
import app.fittrack.data.MEALS
import app.fittrack.data.MEAL_NAMES
import app.fittrack.data.dec2
import app.fittrack.data.fmt
import app.fittrack.data.timesFood
import app.fittrack.data.withKcal

/** One logged food: its name, amount, calories and meal can be put right, and it can be logged again or deleted. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodEditSheet(food: Food, favourite: Boolean, onDismiss: () -> Unit, onSave: (Food) -> Unit, onFavourite: () -> Unit, onAgain: () -> Unit, onDelete: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 32.dp)) {
            FoodEditContent(food, favourite, onSave, onFavourite, onAgain, onDelete)
        }
    }
}

@Composable
fun FoodEditContent(food: Food, favourite: Boolean, onSave: (Food) -> Unit, onFavourite: () -> Unit, onAgain: () -> Unit, onDelete: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(food.name) }
    var by by rememberSaveable { mutableStateOf(1.0) }
    var kcal by rememberSaveable { mutableStateOf("${food.kcal}") }
    var meal by rememberSaveable { mutableStateOf(food.meal) }
    val typed = kcal.toIntOrNull()
    val edited = timesFood(food, by).let { if (typed != null) withKcal(it, typed) else it }.copy(name = name.trim(), meal = meal)
    fun amount(x: Double) {
        by = x
        kcal = "${timesFood(food, x).kcal}"
    }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        OutlinedTextField(name, { name = it.take(80) }, label = { Text("Food") }, isError = name.isBlank(), maxLines = 2, modifier = Modifier.fillMaxWidth())
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                kcal, { kcal = digits(it, 5) }, singleLine = true, suffix = { Text("kcal") }, isError = typed == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.width(132.dp),
            )
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
                Stepper(if (by == 0.5) "½×" else "${dec2(by)}×", { amount(by - 0.5) }, { amount(by + 0.5) }, "of it", minusEnabled = by > 0.5)
            }
        }
        if (edited.p != null || edited.c != null || edited.f != null) {
            Stats(listOfNotNull(edited.p?.let { "$it g" to "protein" }, edited.c?.let { "$it g" to "carbs" }, edited.f?.let { "$it g" to "fat" }))
        }
        if (edited.items.size > 1 || edited.items.any { it.q.isNotEmpty() }) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            edited.items.forEach { i ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(i.n, style = MaterialTheme.typography.titleSmall)
                        if (i.q.isNotEmpty()) Text(i.q, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(fmt(i.kcal), style = MaterialTheme.typography.titleSmall)
                }
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MEALS.forEach { m -> FilterChip(selected = meal == m, onClick = { meal = m }, label = { Text(MEAL_NAMES.getValue(m)) }) }
        }
        BigButton("Save", { onSave(edited) }, icon = Icons.Filled.Check, enabled = edited != food && name.isNotBlank() && typed != null, height = 56.dp)
        Group {
            row { ListRow(it, if (favourite) "In favourites" else "Add to favourites", icon = if (favourite) Icons.Filled.Star else Icons.Filled.StarBorder, onClick = onFavourite, trailing = {}) }
            row { ListRow(it, "Log again", icon = Icons.Filled.Refresh, onClick = onAgain, trailing = {}) }
            row { ListRow(it, "Delete", icon = Icons.Filled.Delete, onClick = onDelete, trailing = {}) }
        }
    }
}
