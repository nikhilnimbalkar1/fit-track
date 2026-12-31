package app.fittrack.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/*
 * Undo takes back one change and nothing that came after it. A change is two versions of the data, before and after:
 * where the data is still as the change left it, the old value returns; what was changed again since stays as it is now.
 */

/** [now] without [c], and with everything that was changed after it. */
internal fun undone(c: Change, now: AppData): AppData {
    if (now == c.after) return c.before
    val after = c.after.workout.plans
    // The first change to the built-in workouts also made them the person's own. They stay that when they were changed again since.
    val before = if (c.before.workout.plans == null && after != null && now.workout.plans != after) c.before.copy(workout = materialize(c.before.workout)) else c.before
    fun tree(d: AppData) = STORE_JSON.encodeToJsonElement(AppData.serializer(), d)
    val x = STORE_JSON.decodeFromJsonElement(AppData.serializer(), revert(tree(before), tree(c.after), tree(now)))
    return fitted(x, before.workout, c.after.workout, now.workout)
}

/** [x] with the parts that depend on each other taken back together: supersets, workouts under way and finished ones. */
private fun fitted(x: AppData, before: WorkoutState, after: WorkoutState, now: WorkoutState): AppData {
    val plans = x.workout.plans?.map { p -> p.copy(lifts = tidyGroups(p.lifts)) }
    val progress = (now.progress.keys + before.progress.keys).mapNotNull { l ->
        val p = undone(before.progress[l], after.progress[l], now.progress[l]) ?: return@mapNotNull null
        // An exercise that goes with the change keeps the sets done of it since.
        val left = planOf(x.workout, l)?.lifts.orEmpty().map { it.id }
        val gone = planOf(now, l)?.lifts.orEmpty().filter { it.id !in left && (p.sets[it.id] ?: 0) > 0 }
        l to if (gone.isEmpty()) p else p.copy(names = p.names + gone.associate { it.id to it.name })
    }.toMap()
    val was = now.sessions.associateBy { it.t }
    return x.workout.sessions.filter { it != was[it.t] }.fold(x.copy(workout = x.workout.copy(plans = plans, progress = progress))) { d, s -> matched(d, s) }
}

/** A workout under way without one change to it. How many sets of an exercise are done, which ones and what was lifted go together, and so do its sets for the day. */
private fun undone(before: Progress?, after: Progress?, now: Progress?): Progress? {
    if (before == after) return now
    if (now == after) return before
    // It was finished since, so there's nothing left to change.
    if (now == null) return null
    val b = before ?: Progress()
    val a = after ?: Progress()
    fun from(part: (Progress) -> Any?): Progress = if (part(now) == part(a)) b else now
    fun marks(f: (Progress) -> Set<String>): Set<String> = f(now) - (f(a) - f(b)) + (f(b) - f(a))
    fun <T> each(f: (Progress) -> Map<String, T>, part: (Progress, String) -> Any?): Map<String, T> =
        (f(b).keys + f(now).keys).mapNotNull { id -> f(from { part(it, id) })[id]?.let { id to it } }.toMap()
    val done = { p: Progress, id: String -> listOf(p.sets[id], p.logs[id], p.at[id]) }
    val rows = { p: Progress, id: String -> listOf(p.rows[id], p.extra[id]) }
    val chosen = from { it.focus to it.focusSet }
    // When it began and how long it took so far stay.
    return now.copy(
        warm = marks { it.warm }, skipped = marks { it.skipped }, rounds = from { it.rounds }.rounds, fin = from { it.fin }.fin,
        sets = each({ it.sets }, done), logs = each({ it.logs }, done), at = each({ it.at }, done), rows = each({ it.rows }, rows), extra = each({ it.extra }, rows),
        names = each({ it.names }) { p, id -> p.names[id] }, focus = chosen.focus, focusSet = chosen.focusSet, hold = from { it.hold }.hold,
    )
}

/** [now] with the change from [before] to [after] taken back. [name] is the field it's about. */
fun revert(before: JsonElement, after: JsonElement, now: JsonElement, name: String = ""): JsonElement = when {
    before == after -> now
    now == after -> before
    before is JsonObject && after is JsonObject && now is JsonObject -> revertObject(before, after, now)
    before is JsonArray && after is JsonArray && now is JsonArray -> revertList(before, after, now)
    name == "water" -> revertCount(before, after, now)
    else -> now
}

/** Glasses added since stay added. */
private fun revertCount(before: JsonElement, after: JsonElement, now: JsonElement): JsonElement {
    val (b, a, n) = listOf(before, after, now).map { (it as? JsonPrimitive)?.intOrNull ?: return now }
    return JsonPrimitive((n - (a - b)).coerceAtLeast(0))
}

private fun revertObject(before: JsonObject, after: JsonObject, now: JsonObject): JsonObject {
    val out = LinkedHashMap<String, JsonElement>(now)
    for (k in before.keys + after.keys) {
        val b = before[k]
        val a = after[k]
        val n = now[k]
        if (b == a) continue
        if (n == a) {
            if (b == null) out.remove(k) else out[k] = b
            continue
        }
        // A day or a workout that wasn't there counts as an empty one, so only the change's own part of it goes.
        val like = b ?: a ?: n
        val none = empty(like)
        val x = revert(b ?: none ?: continue, a ?: none ?: continue, n ?: none ?: continue, k)
        // What isn't there now and gets nothing back stays away: no sets isn't the same as an empty list of them.
        if (n == null && x == none) out.remove(k) else out[k] = x
    }
    return JsonObject(out)
}

private fun empty(like: JsonElement?): JsonElement? = when (like) {
    is JsonObject -> JsonObject(emptyMap())
    is JsonArray -> JsonArray(emptyList())
    else -> null
}

/** Lists of things that can be told apart are taken back one by one; any other list only as a whole. */
private fun revertList(before: JsonArray, after: JsonArray, now: JsonArray): JsonArray {
    val key = keyOf(before, after, now) ?: return now
    val b = before.associateBy(key)
    val a = after.associateBy(key)
    val n = now.associateBy(key)
    val kept = LinkedHashMap<String, JsonElement>()
    for ((k, x) in n) {
        val old = b[k]
        val new = a[k]
        if (new == null) kept[k] = x
        else if (old != null) kept[k] = revert(old, new, x)
    }
    // What the change took out comes back, unless it has been put back since.
    val back = b.keys.filter { it !in a && it !in n }
    back.forEach { kept[it] = b.getValue(it) }

    val was = b.keys.filter { it in a }
    val then = a.keys.filter { it in b }
    val moved = was != then && n.keys.filter { it in b && it in a } == then.filter { it in n }
    val order = if (moved) b.keys.filter { it in kept }.toMutableList() else n.keys.filter { it in kept }.toMutableList()
    if (moved) place(order, n.keys.filter { it in kept && it !in b }, n.keys.toList())
    else place(order, back, b.keys.toList())
    return JsonArray(order.map { kept.getValue(it) })
}

/** Puts each of [items] into [order] right after the one it follows in [like]. */
private fun place(order: MutableList<String>, items: List<String>, like: List<String>) {
    for (k in items) {
        val i = like.indexOf(k)
        val prev = (i - 1 downTo 0).firstOrNull { like[it] in order }
        val next = (i + 1 until like.size).firstOrNull { like[it] in order }
        order.add(
            when {
                prev != null -> order.indexOf(like[prev]) + 1
                next != null -> order.indexOf(like[next])
                else -> order.size
            },
            k,
        )
    }
}

/** What tells the entries of these lists apart: their id, time or day, or a name on its own; null when nothing does. */
private fun keyOf(vararg lists: JsonArray): ((JsonElement) -> String)? {
    fun unique(key: (JsonElement) -> String) = lists.all { l -> l.map(key).let { it.toSet().size == it.size } }
    val all = lists.flatMap { it }
    if (all.all { it is JsonPrimitive && it.isString }) {
        val self = { x: JsonElement -> (x as JsonPrimitive).content }
        return self.takeIf { unique(it) }
    }
    for (f in listOf("id", "t", "day")) {
        if (!all.all { (it as? JsonObject)?.get(f).let { v -> v is JsonPrimitive && v !is JsonNull } }) continue
        val by = { x: JsonElement -> ((x as JsonObject).getValue(f) as JsonPrimitive).content }
        if (unique(by)) return by
    }
    return null
}
