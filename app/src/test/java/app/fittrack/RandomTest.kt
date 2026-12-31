package app.fittrack

import app.fittrack.data.*
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.random.Random

/**
 * Weeks of use in a random order: training, editing plans, finishing, correcting, deleting, food, water, weigh-ins, Undo,
 * and days passing with a workout open. Whatever the order, every screen can be drawn, the data survives saving, and a
 * finished workout and its calories stay a pair.
 */
class RandomTest {
    private val start = LocalDateTime.parse("2026-12-28T07:30").atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private class Run(val seed: Int, start: Long) {
        val r = Random(seed)
        var now = start
        var d = AppData(setupDone = true, version = DATA_VERSION, profile = Profile(name = "Test", sex = "m", age = 30))
        val changes = ArrayDeque<Change>()
        val said = ArrayDeque<String>()
        /** Workouts whose plan was edited by hand since they were begun. */
        val edited = mutableSetOf<String>()
        val today get() = Day.of(now)
        val w get() = d.workout

        fun say(s: String) { said += "${Day.of(now)} ${(now / 60000) % 1440}: $s"; if (said.size > 25) said.removeFirst() }

        fun change(name: String, f: (AppData) -> AppData) {
            val before = d
            d = f(d)
            say(name)
            if (before != d) { changes += Change(before, d); if (changes.size > 6) changes.removeFirst() }
        }

        fun work(name: String, f: (WorkoutState) -> WorkoutState) = change(name) { it.copy(workout = f(it.workout)) }
    }

    private fun Run.wait() {
        val was = today
        now += when (r.nextInt(100)) {
            in 0..69 -> r.nextLong(300, 180_000)
            in 70..89 -> r.nextLong(180_000, 1_800_000)
            in 90..95 -> r.nextLong(1_800_000, 6 * 3_600_000)
            in 96..98 -> r.nextLong(6 * 3_600_000, 30 * 3_600_000L)
            else -> r.nextLong(1, 6) * 86_400_000L
        }
        if (today != was || r.nextInt(8) == 0) { d = rollOver(d, today, now); say("rollOver") }
    }

    private fun Run.log() = SetLog(r.nextInt(1, 20), roundKg(r.nextInt(0, 12) * 2.5), if (r.nextBoolean()) r.nextInt(10, 90) else null)

    private fun brief(lifts: List<Lift>?) = lifts.orEmpty().joinToString { "${it.id} ${it.sets} ${it.reps} ${it.kg} ${it.group} ${it.rows}" }

    private fun Run.train() {
        val l = todayLetter(w, today)
        if (l == null) {
            if (letters(w).isNotEmpty()) letters(w).random(r).let { x -> work("pick $x") { pickWorkout(it, x, today) } }
            return
        }
        val lifts = liftsOf(w, l, today)
        val lift = lifts.randomOrNull(r)
        val t = today
        when (r.nextInt(26)) {
            0, 1, 2, 3, 4, 5 -> work("tick $l") { tick(it, l, t, if (r.nextBoolean()) log() else null, now) }
            6 -> work("skip") { skip(it, l, t, now) }
            7 -> work("startSet") { startSet(it, now) }
            8 -> work("timed") { startTimedSet(it, 30, now) }
            9 -> if (progressOf(w, l).hold != null) work("resume") { resume(it, l, t) }
            10 -> warmOf(w, l).randomOrNull(r)?.let { m -> work("warm ${m.id}") { toggleWarm(it, l, m.id, t) } }
            11 -> if (lift != null) work("skip ${lift.id}") { toggleSkip(it, l, lift.id, t) }
            12 -> if (lift != null) work("now ${lift.id}") { focusOn(it, l, lift.id, t) }
            13 -> if (lift != null) r.nextInt(1, lift.sets + 1).let { k -> work("tick ${lift.id} $k") { if (setIsDone(progressOf(it, l), lift.id, k)) untickSet(it, l, lift, k, t) else tickSet(it, l, lift.id, k, t, log(), now) } }
            14 -> if (lift != null) r.nextInt(1, lift.sets + 1).let { k -> work("type ${lift.id} $k") { setTypeToday(it, l, lift.id, k, SetType.entries.random(r), t) } }
            15 -> if (lift != null) work("more sets ${lift.id}") { addSetToday(it, l, lift.id, t) }
            16 -> if (lift != null) r.nextInt(1, lift.sets + 1).let { k -> work("drop ${lift.id} $k") { removeSetToday(it, l, lift.id, k, t) } }
            17 -> work("add") { addCustom(forToday(it, l, t), l, "Extra ${r.nextInt(4)}", r.nextInt(1, 5), "8–12", r.nextInt(0, 10) * 2.0) }
            18 -> if (lift != null) work("remove ${lift.id}") { removeCustom(forToday(it, l, t), l, lift.id) }
            19 -> if (lift != null && BASE.values.any { x -> x.any { it.id == baseIdOf(lift.id) } }) work("swap ${lift.id}") { swapLift(forToday(it, l, t), lift.id, listOf(null, Swap("Other move", "Other_Move", null), Swap("Third move", null, null)).random(r)) }
            20 -> work("rounds") { setRounds(it, l, r.nextInt(0, 9), t) }
            21 -> if (finisherOf(w, l) != null) work("finisher") { setFinisherDone(it, l, r.nextBoolean(), t) }
            22 -> if (lift != null) work("kg ${lift.id}") { setKg(it, lift.id, r.nextInt(0, 40) * 1.25) }
            else -> if (anyDone(progressOf(w, l)) || nextUp(w, l, t) == Next.Done) {
                val some = r.nextInt(3)
                val keep = planChanges(w, l, t).map { it.key }.filter { some == 1 || some == 2 && r.nextBoolean() }.toSet()
                val p = progressOf(w, l)
                val done = p.sets.filterKeys { id -> id in p.names || lifts.any { it.id == id } }.values.sum()
                change("finish $l keeping $keep") { finishKeeping(it, l, t, keep, now) }
                assertEquals("every set done is in the finished workout", done, w.sessions.first { it.t == now }.sets)
                if (keep.isEmpty() && l !in edited && p.base != null) assertEquals("only for today, so the plan is as it was", brief(p.base), brief(planOf(w, l)!!.lifts))
            }
        }
    }

    private fun Run.planning() {
        val l = letters(w).randomOrNull(r)
        val lift = l?.let { planOf(w, it)!!.lifts.randomOrNull(r) }
        when (r.nextInt(24)) {
            0 -> work("new workout") { addPlan(it, listOf("Push", "Legs", "").random(r)).first }
            1 -> work("template") { addTemplate(it, TEMPLATES.random(r).key).first }
            2 -> if (l != null && r.nextInt(3) == 0) work("delete $l") { deletePlan(it, l) }
            3 -> if (l != null) work("rename $l") { renamePlan(it, l, listOf("Push", "Heavy", "Workout A").random(r)) }
            4 -> if (r.nextInt(3) == 0) PROGRAMS.random(r).let { p -> work("program ${p.key}") { applyProgram(it, p.key, if (r.nextInt(3) == 0) null else p.days) } }
            5 -> r.nextInt(1, 8).let { dow -> work("day $dow $l") { setDay(it, dow, if (r.nextInt(3) == 0) null else l) } }
            6 -> r.nextInt(1, 8).let { dow -> work("train $dow") { toggleTraining(it, dow) } }
            7 -> work("turns") { setTurns(it, r.nextBoolean()) }
            8 -> work("schedule") { it.copy(scheduleOn = r.nextBoolean()) }
            9 -> if (l != null && lift != null) work("move ${lift.id}") { moveLift(it, l, lift.id, if (r.nextBoolean()) 1 else -1) }
            10 -> if (l != null && lift != null) work("link ${lift.id}") { linkNext(it, l, lift.id) }
            11 -> if (l != null && lift != null) work("split ${lift.id}") { splitAfter(it, l, lift.id) }
            12 -> if (l != null && lift != null) work("unlink ${lift.id}") { unlink(it, l, lift.id) }
            13 -> if (l != null && lift != null) work("sets ${lift.id}") { editLift(it, l, lift.id, r.nextInt(1, 7), listOf("8–12", "30–45 s", "10 / side").random(r), r.nextInt(0, 180)) }
            14 -> if (l != null && lift != null) work("rows ${lift.id}") { editRows(it, l, lift.id, List(r.nextInt(1, 6)) { SetSpec(SetType.entries.random(r), if (r.nextInt(3) == 0) "5" else null, if (r.nextInt(3) == 0) 12.5 else null) }) }
            15 -> if (l != null && lift != null) work("gone ${lift.id}") { removeCustom(it, l, lift.id) }
            16 -> if (l != null) work("added") { addCustom(it, l, "Own ${r.nextInt(4)}", 3, "10", 5.0) }
            17 -> if (l != null) work("warm") { addWarm(it, l, WARM_MOVES.random(r)) }
            18 -> if (l != null) warmOf(w, l).randomOrNull(r)?.let { m -> work("no ${m.id}") { removeWarm(it, l, m.id) } }
            19 -> if (l != null) work("finisher") { setPlanFinisher(it, l, (FINISHERS.keys + "none").random(r)) }
            20 -> if (l != null) work("warm-up") { setPlanWarmup(it, l, r.nextBoolean()) }
            21 -> work("program weeks") { it.copy(programOn = !it.programOn, programStart = it.programStart ?: today) }
            22 -> w.suggest.keys.randomOrNull(r)?.let { id -> work("suggestion") { if (r.nextBoolean()) applySuggestion(it, id) else dismissSuggestion(it, id) } }
            else -> if (l != null) work("pick $l") { pickWorkout(it, l, today) }
        }
    }

    private fun Run.rest() {
        val s = w.sessions.takeLast(5).randomOrNull(r)
        val day = Day.add(today, -r.nextLong(0, 4))
        when (r.nextInt(14)) {
            0 -> if (s != null) change("delete workout ${s.day} ${s.letter}") { deleteSession(it, s.t, today) }
            1 -> if (s != null) change("minutes ${s.day}") { editSession(it, s.t) { x -> x.copy(minutes = r.nextInt(-5, 700)) } }
            2 -> if (s != null && s.lifts.isNotEmpty()) r.nextInt(s.lifts.size).let { i -> change("set gone ${s.day}") { editSession(it, s.t) { x -> x.copy(lifts = x.lifts.mapIndexed { n, l -> if (n == i) l.copy(sets = l.sets.drop(1)) else l }) } } }
            3, 4 -> if (s != null && canReopen(w, s, today)) change("reopen ${s.day} ${s.letter}") { reopenSession(it, s.t, today, now) }
            5 -> change("eat") { it.withDay(day) { l -> l.copy(food = l.food + Food(newId(), "Food ${r.nextInt(9)}", r.nextInt(0, 900), meal = MEALS.random(r), t = now)) } }
            6 -> dayLog(d, day).food.randomOrNull(r)?.let { f -> change("food changed") { it.withDay(day) { l -> l.copy(food = l.food.map { x -> if (x.id == f.id) withKcal(timesFood(x, 1.5), r.nextInt(0, 900)) else x }) } } }
            7 -> dayLog(d, day).food.randomOrNull(r)?.let { f -> change("food gone") { it.withDay(day) { l -> l.copy(food = l.food.filter { x -> x.id != f.id }) } } }
            8 -> change("water") { addWater(it, day, r.nextInt(-3, 4)) }
            9 -> change("weigh") { it.copy(weights = (it.weights.filter { x -> x.day != day } + Weigh(day, r.nextInt(500, 1200) / 10.0)).sortedBy { x -> x.day }) }
            10 -> change("profile") { it.copy(profile = it.profile.copy(goalKg = r.nextInt(50, 110).toDouble(), rate = PACES.random(r), ownKcal = if (r.nextInt(3) == 0) 2200 else null)) }
            11 -> change("Done on the widget") { doneOnWidget(it, today, now) }
            12 -> change("Skip on the widget") { skipOnWidget(it, today, now) }
            else -> changes.randomOrNull(r)?.let { c -> d = undone(c, d); changes -= c; say("undo of an earlier change") }
        }
    }

    private val PACES = listOf(0.25, 0.5, 0.75, 1.0)

    /** Everything the screens, the widgets, the lock screen and the reminders work out. */
    private fun Run.look() {
        val t = today
        workoutCard(d, t, now); lockStatus(d, t); plan(d); goalShare(d); goalLeft(d); gateNeeded(d, t); nextLine(w, t); streak(w, t)
        nextDayCheck(w, LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(now), ZoneId.systemDefault()))
        nextWeek(d, weekReport(d, weekStart(t), t)); bests(w.sessions); loggedLifts(w.sessions).forEach { strengthSeries(w.sessions, it.first) }
        for (i in 0L..13L) letterOn(w, Day.add(t, i), t)
        for (l in letters(w)) {
            nextUp(w, l, t); nextLift(w, l, t); planChanges(w, l, t); setsLeft(w, l, t); liftLogs(w, l, t)
            for (x in liftsOf(w, l, t)) for (k in 1..x.sets) { targetLine(x, k, w.step); setBadge(x, k); setTitle(x, k); defaultSet(w, l, x, k); previousSet(w, x, k) }
        }
        w.sessions.forEach { sessionName(w, it); canReopen(w, it, t) }
    }

    private fun nextWeek(d: AppData, r: WeekReport) = app.fittrack.ui.nextWeekTips(r) + reportLine(r) + d.version

    private fun Run.check() {
        val text = STORE_JSON.encodeToString(AppData.serializer(), d)
        assertEquals("saved and read back", d, STORE_JSON.decodeFromString(AppData.serializer(), text))
        val ts = w.sessions.map { it.t }
        assertEquals("each finished workout once", ts.size, ts.toSet().size)
        val acts = d.days.flatMap { (day, l) -> l.act.filter { it.src == "workout" }.map { day to it.t } }
        assertEquals("a finished workout and its calories are a pair", w.sessions.map { it.day to it.t }.toSet(), acts.toSet())
        assertEquals("one entry of calories each", w.sessions.size, acts.size)
        for (s in w.sessions) {
            assertTrue("minutes ${s.minutes}", s.minutes in 1..600)
            assertEquals("sets of ${s.day}", s.lifts.sumOf { it.sets.size }, s.sets)
        }
        for (p in plansOf(w)) {
            assertEquals("each exercise once in ${p.id}", p.lifts.size, p.lifts.map { it.id }.toSet().size)
            assertTrue("no superset of one in ${p.id}: " + p.lifts.map { it.id to it.group }, blocks(p.lifts).all { it.size > 1 || it.first().group == null })
            assertTrue("sets in ${p.id}", p.lifts.all { it.sets in 1..20 && it.reps.isNotBlank() })
        }
        assertEquals("each workout once", letters(w).size, letters(w).toSet().size)
        for (i in 0L..7L) letterOn(w, Day.add(today, i), today)?.let { assertTrue("day $i has $it", it in letters(w)) }
        for ((l, p) in w.progress) {
            for ((id, n) in p.sets) {
                assertEquals("done sets of $id", n, doneRows(p, id).size)
                assertTrue("logs of $id", p.logs[id].orEmpty().size <= n)
            }
            if (l in letters(w)) for (x in liftsOf(w, l, today)) assertTrue("${setsDone(p, x)} of ${x.sets} sets of ${x.id}", setsDone(p, x) <= x.sets)
        }
        // Ticking on always gets to the end.
        todayLetter(w, today)?.let { l ->
            var x = w
            var n = 0
            while (nextUp(x, l, today) != Next.Done) { x = tick(x, l, today, now = now); assertTrue("the workout never ends: ${nextUp(x, l, today)}", ++n < 400) }
        }
    }

    private fun run(seed: Int, steps: Int) {
        val x = Run(seed, start)
        Day.now = { x.now }
        repeat(steps) { i ->
            try {
                x.wait()
                val before = x.w
                val training = todayLetter(before, x.today)
                when (x.r.nextInt(10)) {
                    in 0..5 -> x.train()
                    6 -> { x.planning(); x.edited += letters(x.w).filter { planOf(x.w, it) != planOf(before, it) } }
                    else -> x.rest()
                }
                x.edited += letters(x.w).filter { it != training && planOf(x.w, it) != planOf(before, it) }
                val begun = x.w.progress.filter { (l, p) -> p.base != null && before.progress[l]?.base == null }.keys
                if (x.said.lastOrNull()?.endsWith("undo of an earlier change") == true) x.edited += x.w.progress.keys else x.edited -= begun
                x.look()
                x.check()
            } catch (e: Throwable) {
                throw AssertionError("seed $seed, step $i: $e\n" + x.said.joinToString("\n"), e)
            }
        }
    }

    @After
    fun realClock() { Day.now = { System.currentTimeMillis() } }

    @Test
    fun anyOrderWorks() {
        val from = System.getProperty("seed")?.toInt() ?: 1
        val n = System.getProperty("runs")?.toInt() ?: 60
        for (seed in from until from + n) run(seed, 150)
    }
}
