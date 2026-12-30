"""New version: every tab opens on today. Overnight in memory, after a restart, across midnight, a day picked and left. And the home of the numbers: streak, report, muscles, goals, words."""
import re, time
import lib, fix
from lib import *
from t_today import food_day, where, gone

SUN, MON = "2027-01-10", "2027-01-11"
AWAY = 15 * 60 + 20


def chosen():
    """The day that's chosen in Food's strip."""
    return food_day()


def onday(day, tag):
    """What each tab shows, on [day], a Monday or so; opened from the icon."""
    out = {}
    shot(tag)
    t = which_tab()
    return t


def overnight():
    """Each tab left open on Sunday evening and opened from its icon on Monday morning."""
    for name in ("Workout", "Food", "Today", "Progress"):
        set_date(SUN + " 20:00:00"); write_data(fix.base(SUN)); launch(3, fresh=True); tab(name); time.sleep(0.6); home(); set_date(MON + " 08:00:00"); launch(3); t = which_tab(); shot(f"mon-{name}")
        tab("Food"); fd = chosen(); tab("Workout"); wk = " | ".join(words()[:14]); tab("Today"); td = " | ".join(words()[:10])
        note(f"N3-night-{name}", "11" in fd and "Rest day" not in wk and "MON" in td.upper(), f"{name} left open on Sunday, opened on Monday at 08:00: Food is on {fd!r}; Workout {wk[:140]}; Today {td[:120]}")
    # Food first thing: the breakfast goes to Monday.
    set_date(SUN + " 20:00:00"); write_data(fix.base(SUN)); launch(3, fresh=True); tab("Food"); home(); set_date(MON + " 08:00:00"); launch(3); shot("food-first"); fd = chosen(); tab("Food") if which_tab() != "Food" else None; tap("Log food"); time.sleep(1); fill(0, "Poha 300 kcal"); keyboard_away(); tap("Log it", scroll=True); time.sleep(1.2)
    note("N3-breakfast", [f["name"] for f in (data()["days"].get(MON) or {}).get("food", [])] == ["Poha"], f"Food left open on Sunday, breakfast logged on Monday (strip on {fd!r}): {[(k, [x['name'] for x in v['food']]) for k, v in data()['days'].items()]}")


def picked():
    """An older day looked at stays only while it's looked at."""
    set_date(MON + " 10:00:00"); write_data(fix.month(MON, 14)); launch(3, fresh=True); tab("Food"); tap("Yesterday", exact=False); time.sleep(0.6); a = chosen(); shot("yesterday")
    home(); time.sleep(3); launch(2); b = chosen(); tab("Today"); tab("Food"); c = chosen(); tap("Yesterday", exact=False); home(); time.sleep(AWAY); launch(3); d = chosen(); shot("away-for-a-while")
    note("N3-picked", "11" not in a and a == b and "11" in c and "11" in d, f"Yesterday picked: {a!r}; back after 3 s: {b!r}; after another tab: {c!r}; away for {AWAY // 60} minutes: {d!r}")


def midnight():
    """Open on the screen while Sunday becomes Monday."""
    for name in ("Workout", "Food", "Today"):
        set_date(SUN + " 23:59:20"); write_data(fix.base(SUN)); launch(3, fresh=True); tab(name); a = " | ".join(words()[:12]); time.sleep(62); shot(f"midnight-{name}"); w = " | ".join(words()[:14]); f = chosen() if name == "Food" else ""; log(sh("date"))
        ok = {"Workout": "Rest day" not in w, "Food": "11" in f, "Today": "MON" in w.upper()}[name]; note(f"N3-midnight-{name}", ok, f"{name} open on the screen from 23:59: before {a[:110]}; after {f} {w[:150]}")
    killed()


def killed():
    """Android ends the process overnight; the page is opened again from its icon and from Recents."""
    for how in ("icon", "recents"):
        set_date(SUN + " 20:00:00"); write_data(fix.base(SUN)); launch(3, fresh=True); tab("Food"); tap("Yesterday", exact=False); home(); kill(); set_date(MON + " 08:00:00")
        if how == "icon": launch(3)
        else: sh("input keyevent KEYCODE_APP_SWITCH"); time.sleep(2); click(540, 1100); time.sleep(3)
        shot(f"killed-{how}"); t = which_tab(); tab("Food"); f = chosen(); note(f"N3-killed-{how}", "11" in f, f"process ended overnight on Food with an older day picked, opened from {how}: tab {t}, Food on {f!r}")


def muscles():
    """The muscle map right after a start; the streak; the report's counts and its Monday."""
    d = fix.month(MON, 21); d["days"][MON] = {"food": [{"id": 5, "name": "Poha", "kcal": 270, "p": 6, "c": 45, "f": 8, "meal": "breakfast", "t": fix.ms(MON, 9), "src": "list"}], "act": [], "water": 1}
    write_data(d); set_date(MON + " 10:00:00"); launch(3, fresh=True); tab("Progress"); tap("Strength"); time.sleep(1); shot("strength"); may_tap("Last week", scroll=True, wait=3); time.sleep(1); shot("muscles"); ws = words(); n = [w for w in ws if re.fullmatch(r"\d+", w)]; note("N17", any(int(x) > 0 for x in n), f"muscles of last week right after a start: {' | '.join(ws)[-330:]}")
    menu("Profile"); time.sleep(1.2); shot("profile"); ws = " | ".join(words()); m = re.search(r"(\d+)[ -|]*day", ws); note("N18", not re.search(r"\b0 \| ?days?\b|\b0 days\b", ws), f"three weeks with every planned workout done, on Monday morning: {ws[:260]}")
    back(); time.sleep(0.6); menu("Weekly report"); time.sleep(1.2); shot("report-monday"); ws = " | ".join(words()); note("N26", "1/1 | logged" in ws and "For next week" not in ws, f"the report on Monday morning, after breakfast: {ws[:420]}")
    may_tap("Previous week", wait=2); time.sleep(0.8); shot("report-last-week"); ws = " | ".join(words()); note("N22", "3 | workouts" in ws, f"last week, with three workouts and two walks: {ws[:420]}"); note("N46", see("Previous week") and see("Next week"), f"the arrows are read out as Previous week {see('Previous week')} and Next week {see('Next week')}")


def gaining():
    d = fix.base(MON); d["weights"] = [{"day": MON, "kg": 60.0}]; d["profile"].update(startKg=58.0, goalKg=70.0); write_data(d); launch(3, fresh=True); tab("Progress"); shot("gaining"); ws = " | ".join(words()); note("N24", "Goal reached" not in ws and "gain" in ws, f"weight 60, goal 70: Progress says {ws[:300]}")
    tab("Today"); shot("gaining-today"); log(" | ".join(words())[:300])


WORDS = {"mac and cheese": ("Fish",), "water": ("atermelon",), "1000 rotis": None, "1 1/2 cups rice": (), "a dozen eggs": (), "1 kg chicken": (), "2 rotis, dal": (), "biryani 2 plates": (), "0 roti": None}  # None: asked about, not taken from the list


def food_words():
    for i, (p, bad) in enumerate(WORDS.items()):
        launch(1.5, fresh=True); tab("Food"); tap("Log food"); time.sleep(1); fill(0, p); keyboard_away(); time.sleep(1); ws = " | ".join(words())
        r = may_tap("Add from the food list", exact=False, wait=1); time.sleep(0.8); ws = " | ".join(w for w in words() if w not in ("Log food", "Camera", "Gallery", "Barcode", "Breakfast", "Lunch", "Snacks", "Dinner")); shot(f"words-{i}")
        note("N20", not r if bad is None else r and not any(b in ws for b in bad), f"'{p}' {'becomes' if r else 'is not in the list'}: {ws[:260]}")


def weigh():
    """Weigh in opens the weight, wherever Progress was left; a day before; a weight that can't be right."""
    tab("Progress"); tap("Strength"); time.sleep(0.6); tab("Today"); top(); tap("Weigh in", scroll=True); time.sleep(1.2); shot("weigh-in"); note("N27", bool(fields()), f"Weigh in with Progress left on Strength: {' | '.join(words())[:200]}")
    fill(0, "400"); keyboard_away(); tap("Log"); time.sleep(0.8); shot("weight-400"); note("N44", see("25 to 350 kg"), f"400 kg: {' | '.join(words())[:260]}; saved {data()['weights'][-1]}")
    fill(0, "80.6"); keyboard_away(); top(); time.sleep(0.5); tap("Choose the day"); time.sleep(1); shot("weigh-day"); dump("the calendar for a weigh-in"); tap("January 9, 2027", exact=False); time.sleep(0.5); tap("Choose"); time.sleep(0.8); shot("weigh-day-chosen"); tap("Log"); time.sleep(1.2); w = {x["day"]: x["kg"] for x in data()["weights"]}
    note("N43", w.get("2027-01-09") == 80.6 and MON not in w, f"80.6 kg logged for Saturday the 9th: {dict(list(w.items())[-3:])}"); shot("weigh-day-logged"); up(900); time.sleep(0.6); shot("weigh-ins"); may_tap("Show all", wait=2, scroll=True); time.sleep(1); shot("all-weigh-ins"); dump("all weigh-ins")


def parts():
    install("new", clean=True); set_date(MON + " 10:00:00")
    for id, fn, st in (("N3a", overnight, None), ("N3b", picked, None), ("N3c", midnight, None), ("N17", muscles, None), ("N24", gaining, None), ("N20", food_words, lambda: fix.base(MON)), ("N27", weigh, lambda: fix.month(MON, 21))):
        part(id, fn, start=st)
