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
        val old = b ?: empty(like)
        val new = a ?: empty(like)
        val cur = n ?: empty(like)
        if (old != null && new != null && cur != null) out[k] = revert(old, new, cur, k)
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
