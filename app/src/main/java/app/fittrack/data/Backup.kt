package app.fittrack.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** A backup file that was read and holds FitTrack's data, with what's in it to show before it replaces anything. */
class Backup internal constructor(val data: AppData) {
    val foodDays: Int = data.days.values.count { it.food.isNotEmpty() }
    val workouts: Int = data.workout.sessions.size
    val weighIns: Int = data.weights.size

    /** The last day with anything logged; null for a backup from before the first entry. */
    val last: String? = (data.days.keys + data.weights.map { it.day } + data.workout.sessions.map { it.day }).maxOrNull()
}

/** Every field a FitTrack backup can have at its top level, with whether it's a list. Version 1.0 had the first six. */
private val PARTS = mapOf(
    "days" to false, "weights" to true, "regulars" to true, "profile" to false, "workout" to false, "tips" to false,
    "meals" to true, "settings" to false, "steps" to false,
)

/**
 * Reads a backup from any version. Null for anything else: another app's file, an empty one, or a damaged one.
 * A file is only taken when it has food days or workouts in the shape FitTrack writes them, so nothing else can replace the data.
 */
fun readBackup(text: String): Backup? = runCatching {
    val o = STORE_JSON.parseToJsonElement(text.trim().removePrefix("\uFEFF")).jsonObject
    if ("days" !in o && "workout" !in o) return null
    if (o["version"] == null) return null
    for ((name, list) in PARTS) when (val x = o[name]) {
        null -> {}
        is JsonArray -> if (!list) return null
        is JsonObject -> if (list) return null
        else -> if (name != "tips") return null
    }
    Backup(upgrade(STORE_JSON.decodeFromJsonElement(AppData.serializer(), o)))
}.getOrNull()

/** "45 days of food, 12 workouts and 20 weigh-ins, up to 28 Dec", or "Nothing logged yet". */
fun backupLine(b: Backup): String {
    fun count(n: Int, one: String, many: String) = if (n == 0) null else "$n ${if (n == 1) one else many}"
    val parts = listOfNotNull(count(b.foodDays, "day of food", "days of food"), count(b.workouts, "workout", "workouts"), count(b.weighIns, "weigh-in", "weigh-ins"))
    if (parts.isEmpty()) return "Nothing logged yet"
    val list = if (parts.size == 1) parts[0] else parts.dropLast(1).joinToString(", ") + " and " + parts.last()
    return list + (b.last?.let { ", up to " + Day.short(it) } ?: "")
}
