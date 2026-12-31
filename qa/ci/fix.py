"""Data files to start a test from: the one the guided setup makes, and one with weeks of use behind it. Test data only."""
import copy, json, os
from datetime import date, datetime, timedelta, timezone

BASE = json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "base.json"), encoding="utf-8"))
IST = timezone(timedelta(hours=5, minutes=30))


def ms(day, hh=12, mm=0):
    return int(datetime.fromisoformat(day).replace(hour=hh, minute=mm, tzinfo=IST).timestamp() * 1000)


def add(day, n):
    return str(date.fromisoformat(day) + timedelta(days=n))


def base(today, **settings):
    d = copy.deepcopy(BASE)
    d["weights"] = [{"day": today, "kg": 82.0}]
    d["settings"].update(settings)
    return d


MENU = {
    "breakfast": [("Poha", 270, 6, 45, 8), ("Boiled egg", 144, 12, 1, 10), ("Masala dosa", 340, 8, 50, 12)],
    "lunch": [("Roti, Dal tadka, Curd", 510, 21, 72, 15), ("Rajma chawal", 480, 17, 80, 9), ("Grilled chicken breast", 330, 62, 0, 7)],
    "snack": [("Chai with sugar", 90, 2, 12, 3), ("Banana", 105, 1, 27, 0), ("Samosa", 260, 5, 30, 14)],
    "dinner": [("Paneer butter masala, Roti", 640, 26, 60, 32), ("Vegetable pulao", 420, 9, 70, 11), ("Egg curry, Steamed rice", 560, 24, 62, 23)],
}
HOURS = {"breakfast": 9, "lunch": 13, "snack": 17, "dinner": 20}


def month(today, n=35, food_every_day=True, with_today=False):
    """n days of food, water, weigh-ins, walks and workouts on Monday, Wednesday and Friday."""
    d = base(today)
    days, sessions, weights = {}, [], []
    id_ = 1_700_000_000_000_000
    plans = {p["id"]: p for p in d["workout"]["plans"]}
    count = {}
    for i in range(n, -1 if with_today else 0, -1):
        day = add(today, -i)
        dow = date.fromisoformat(day).isoweekday()
        k = n - i
        food = []
        if food_every_day or k % 5 != 4:
            for m, xs in MENU.items():
                nme, kc, p, c, f = xs[(k + len(m)) % 3]
                id_ += 1
                food.append({"id": id_, "name": nme, "kcal": kc + (k % 4) * 15, "p": p, "c": c, "f": f, "meal": m, "t": ms(day, HOURS[m], k % 50), "src": "list"})
        act = []
        if dow in (2, 6):
            id_ += 1
            act.append({"id": id_, "type": "walk", "name": "Walk", "min": 30 + (k % 3) * 10, "intensity": "mod", "kcal": 110 + (k % 3) * 35, "t": ms(day, 18)})
        L = {1: "A", 3: "B", 5: "A"}.get(dow)
        if L:
            count[L] = count.get(L, 0) + 1
            lifts, sets = [], 0
            for l in plans[L]["lifts"]:
                kg = l["kg"] + (count[L] // 3 if l["kg"] > 0 else 0)
                ls = [{"reps": 8 + (count[L] + j) % 3 if "s /" not in l["reps"] else 25, "kg": kg, "sec": 35 + j * 3} for j in range(l["sets"])]
                sets += len(ls)
                lifts.append({"id": l["id"], "name": l["name"], "sets": ls})
            sessions.append({"day": day, "letter": L, "minutes": 48 + k % 9, "sets": sets, "rounds": 3 + k % 3, "t": ms(day, 19), "lifts": lifts, "week": min(12, k // 7 + 1)})
            id_ += 1
            act.append({"id": id_, "type": "gym", "name": f"Workout {L}", "min": 48 + k % 9, "intensity": "mod", "kcal": 300 + k % 40, "t": ms(day, 19), "src": "workout",
                        "ex": [{"n": x["name"], "sets": len(x["sets"]), "reps": x["sets"][0]["reps"], "kg": x["sets"][0]["kg"]} for x in lifts]})
        if k % 2 == 0:
            weights.append({"day": day, "kg": round(82.0 - k * 0.07 + (0.4 if k % 4 == 0 else -0.3), 1)})
        days[day] = {"food": food, "act": act, "water": 4 + k % 6}
    d["days"], d["weights"] = days, weights
    d["workout"]["sessions"] = sessions
    d["workout"]["programStart"] = add(today, -n)
    if with_today and sessions and sessions[-1]["day"] == today:
        d["workout"].update(due=add(today, 1), letter="B" if sessions[-1]["letter"] == "A" else "A")  # what finishing a workout leaves behind
    d["regulars"] = [{"id": 11, "name": "Chai with sugar", "kcal": 90, "p": 2, "c": 12, "f": 3}, {"id": 12, "name": "Whey protein", "kcal": 120, "p": 24, "c": 3, "f": 2}]
    d["meals"] = [{"id": 21, "name": "My breakfast", "parts": [{"n": "Poha", "kcal": 270, "p": 6, "c": 45, "f": 8}, {"n": "Chai with sugar", "kcal": 90, "p": 2, "c": 12, "f": 3}]}]
    return d
