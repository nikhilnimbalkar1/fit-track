"""D: logging food by typing, from the list, saved meals, favourites, undo, older days, rotation, no key, no internet."""
import time
import lib, fix
from lib import *

T = "2027-01-04"


def day_food(day=T):
    return [(f["name"], f["kcal"], f["meal"]) for f in (data()["days"].get(day) or {}).get("food", [])]


def open_sheet():
    tab("Food"); top(); fab()


def sheet_field(v):
    fill(0, v); time.sleep(1.0); keyboard_away(); time.sleep(0.3)


def d1():
    fab(); shot("sheet"); dump("Log food")
    fill(0, "ro"); time.sleep(1); shot("search-ro"); dump("search 'ro'")
    fill(0, "paneer"); time.sleep(1); keyboard_away(); dump("search 'paneer'"); shot("search-paneer")
    f = next((t for t, c, b, n in items(PKG) if t.startswith("Paneer") and not t.endswith("?")), None)
    log("first suggestion", f)
    tap(f); time.sleep(0.8); shot("portion"); dump("portion")
    for _ in range(3): tap("More amount", quiet=True)
    shot("portion-more"); dump("portion, three times more")
    for _ in range(8): may_tap("Less amount", wait=1, quiet=True)
    shot("portion-least"); dump("portion, as little as possible")
    tap("Log it"); time.sleep(1.2); shot("logged-from-list")
    note("D1", len(day_food()) == 1, f"logged from the list: {day_food()}")


PHRASES = ["2 rotis, dal, a bowl of curd", "2 eggs and 1 banana", "1 1/2 cups rice", "mac and cheese", "0 roti", "1000 rotis", "biryani 2 plates", "a dozen eggs", "1 kg chicken", "2 idli sambar", "दो रोटी", "🍕", "water", "roti " * 80]


def d2():
    for i, p in enumerate(PHRASES):
        open_sheet() if i == 0 else None
        sheet_field(p)
        ws = [w for w in words() if w not in ("Log food", "Breakfast", "Lunch", "Snacks", "Dinner", "Camera", "Gallery", "Barcode")]
        log(f"'{p[:40]}' ->", " | ".join(ws)[:600])
        if may_tap("Add from the food list", exact=False, wait=1):
            time.sleep(0.8)
            if i in (0, 3, 5): shot(f"estimate-{i}")
            note("D2", None, f"'{p[:40]}' becomes: " + " | ".join(words())[:420])
            if not may_tap("Discard", wait=2, scroll=True): back(); open_sheet()
        else:
            note("D2", None, f"'{p[:40]}': not in the list, offers: " + " | ".join(w for w in ws if "Gemini" in w or "Not in" in w or "Log it" in w))


def d3():
    fab()
    for p in ("chai 80", "300", "300 kcal", "chai 80 kcal", "chai 0 kcal", "chai 99999 kcal", "chai, 80", "9999"):
        sheet_field(p)
        b = [w for w in words() if w in ("Log it",) or "Gemini" in w or "food list" in w]
        note("D3", None, f"'{p}': the button says {b}")
    sheet_field("chai 80 kcal"); tap("Log it", scroll=True); time.sleep(1)
    note("D3-log", [(f[0], f[1]) for f in day_food()] == [("chai", 80)], f"'chai 80 kcal' logged as {day_food()}")
    shot("quick-logged"); up(); shot("quick-logged-list")


def d4():
    fab(); sheet_field("2 rotis, dal, a bowl of curd"); tap("Add from the food list", exact=False); time.sleep(0.8)
    shot("estimate"); dump("estimate")
    fill(0, "480"); keyboard_away(); time.sleep(0.5); dump("rotis changed from 240 to 480 kcal")
    tap("2×"); time.sleep(0.4); dump("2×"); shot("estimate-2x")
    tap("½×"); time.sleep(0.4); dump("½×"); tap("1×"); time.sleep(0.3)
    fill(1, ""); keyboard_away(); time.sleep(0.4); dump("dal emptied"); shot("estimate-emptied")
    tap("Remove Dal tadka"); time.sleep(0.4); tap("Remove Curd"); time.sleep(0.4); dump("one left")
    tap("Add to favourites"); time.sleep(0.4); tap("Log it", scroll=True); time.sleep(1.2)
    d = data()
    note("D4", d["regulars"] and d["days"][T]["food"][0]["kcal"] == 480, f"logged {d['days'][T]['food']}; favourites {d['regulars']}")
    shot("after-estimate"); dump("Food after it")
    fab(); sheet_field("banana"); tap("Add from the food list", exact=False); time.sleep(0.8); tap("Remove Banana"); time.sleep(0.6); dump("last item removed")
    note("D4-last", see("What did you eat?") or see("Log food"), "removing the last item goes back to typing, text kept: " + str(texts()))


def d5():
    for hh, want in (("07", "Breakfast"), ("10", "?"), ("12", "Lunch"), ("16", "Snacks"), ("20", "Dinner"), ("23", "?"), ("01", "?")):
        set_date(f"{T} {hh}:10:00"); stop(); launch(2.5); tab("Food"); fab()
        chosen = [w for n in tree().iter("node") if n.get("package") == PKG and (n.get("checked") == "true" or n.get("selected") == "true") for w in [x.get("text") for x in n.iter("node") if x.get("text")] if w in ("Breakfast", "Lunch", "Snacks", "Dinner")]
        note("D5", want == "?" or want in chosen, f"at {hh}:10 the meal chosen is {chosen}")
        back()
    set_date(f"{T} 10:00:00"); stop(); launch(2.5); tab("Food")
    # From a meal's own plus, and on an older day.
    tap("Add to Dinner", scroll=True); time.sleep(1); sheet_field("Soup 120 kcal"); tap("Log it", scroll=True); time.sleep(1)
    note("D5-plus", day_food()[-1:] == [("Soup", 120, "dinner")], f"from Dinner's plus: {day_food()}")
    top(); tap("Yesterday"); time.sleep(0.6); shot("yesterday"); fab(); time.sleep(0.5); shot("sheet-yesterday"); dump("sheet for yesterday")
    sheet_field("Cake 300 kcal"); tap("Log it", scroll=True); time.sleep(1)
    note("D5-yesterday", len(day_food("2027-01-03")) >= 1, f"logged on yesterday: {day_food('2027-01-03')}")
    top(); tap("More water"); time.sleep(0.6)
    note("D12-water", (data()["days"].get("2027-01-03") or {}).get("water") == 1, f"a glass added on yesterday: {(data()['days'].get('2027-01-03') or {}).get('water')}")
    # Leave Food on yesterday, go to another tab and back; and look how far back the strip goes.
    tab("Today"); tab("Food"); dump("Food again after another tab")
    note("D12-tab", None, "Food left on Yesterday, then Today tab and back: " + " | ".join(w for w in words()[:22]))
    for _ in range(4): sh("input swipe 200 480 950 480 300"); time.sleep(0.4)
    shot("strip-oldest"); note("D12-oldest", None, "oldest day on the strip: " + " | ".join(words()[:8]))


def d6():
    fab(); sheet_field("grandma's special stew"); shot("unknown-food"); dump("unknown food")
    tap("Estimate with Gemini", exact=False); time.sleep(2.5); shot("no-key"); dump("no key")
    note("D6", see("key", exact=False), "no Gemini key: " + " | ".join(w for w in words() if "key" in w.lower() or "Gemini" in w or "AI" in w))
    tap("Say it"); time.sleep(2); shot("voice"); log("voice:", " | ".join(words(None))[:500]); 
    note("D10", None, "voice button: " + (" | ".join(w for w in words() if "oice" in w) or "opened " + sh("dumpsys activity activities | grep -m1 topResumedActivity").strip()[-60:]))
    back(); sh("am force-stop com.google.android.googlequicksearchbox; am force-stop com.google.android.tts")


def d7():
    d = fix.base(T); d["apiKey"] = "not-a-real-key"
    set_date(sh("date +%Y-%m-%d") + " 10:00:00")
    write_data(d); launch(3); tab("Food"); fab(); sheet_field("grandma's special stew")
    t0 = time.time(); tap("Estimate with Gemini", exact=False)
    for _ in range(60):
        time.sleep(0.5)
        if not see("Working", exact=False): break
    shot("wrong-key"); note("D7-wrong-key", None, f"wrong key, after {time.time() - t0:.0f} s: " + " | ".join(words())[-420:])
    sh("cmd connectivity airplane-mode enable"); time.sleep(4)
    t0 = time.time(); tap("Estimate with Gemini", exact=False, scroll=True)
    for _ in range(80):
        time.sleep(0.5)
        if not see("Working", exact=False): break
    shot("offline"); note("D7-offline", None, f"no internet, after {time.time() - t0:.0f} s: " + " | ".join(words())[-420:])
    tap("Barcode"); time.sleep(3); shot("barcode-offline"); note("D9", None, "Barcode without internet: " + " | ".join(words())[-300:])
    sh("cmd connectivity airplane-mode disable"); time.sleep(3)


def d11():
    fab(); sheet_field("2 rotis, dal, a bowl of curd and a long story about lunch"); shot("before-rotate")
    rotate(); shot("after-rotate"); dump("after turning the phone")
    note("D11", any("long story" in t for t in texts()), f"typed text after turning the phone: {texts()}; on screen: {' | '.join(words()[:10])}")
    rotate(False)
    dump("turned back")
    note("D11-back", any("long story" in t for t in texts()), f"after turning it back: {texts()}")
    if not see("What did you eat?"): fab()
    sheet_field("half a story"); kill(); launch(3); shot("sheet-after-kill")
    note("D11-kill", any("half a story" in t for t in texts()), f"system ended the app with the sheet open: {' | '.join(words()[:10])}")


def d13():
    tab("Food"); up(); up(); shot("meals"); dump("a day with meals")
    n = len(day_food())
    f = day_food()[0][0]
    tap(f, scroll=True); time.sleep(0.8); shot("food-details"); dump("details of a logged food")
    note("D13-edit", see("Save") and see("More of it"), "a logged food's page offers: " + " | ".join(words())[:300])
    tap("Log again", exact=False); time.sleep(1); note("D13-again", len(day_food()) == n + 1, f"Log again: {len(day_food())} entries, the new one {day_food()[-1]}")
    tap("Undo", wait=3); time.sleep(1); note("D13-undo", len(day_food()) == n, f"Undo: {len(day_food())} entries")
    tap(f, scroll=True); time.sleep(0.6); tap("Delete", exact=False); time.sleep(1); shot("deleted")
    note("D13-delete", len(day_food()) == n - 1, f"Delete: {len(day_food())} entries, Undo offered: {snack()}")
    may_tap("Undo", wait=3); time.sleep(1)
    tap(f, scroll=True); time.sleep(0.6); tap("Add to favourites", exact=False); time.sleep(1)
    note("D13-fav", any(r["name"] == f for r in data()["regulars"]), f"favourites: {[r['name'] for r in data()['regulars']]}")


def d14():
    tab("Food"); shot("favourites"); dump("favourites row")
    tap("My breakfast", exact=False, scroll=True); time.sleep(1.2)
    note("D14", None, f"a saved meal logs: {day_food()[-2:]}")
    top(); up(700); tap("Edit", scroll=True); time.sleep(0.5); shot("favourites-edit"); dump("edit favourites")
    tap("My breakfast", exact=False); time.sleep(1); note("D14-remove", not data()["meals"], f"removed in edit mode: {data()['meals']}")
    may_tap("Undo", wait=3); time.sleep(1); note("D14-undo", len(data()["meals"]) == 1, f"Undo brings it back: {[m['name'] for m in data()['meals']]}")
    may_tap("Done", wait=2)
    tap("Save Lunch as a meal", scroll=True); time.sleep(0.6); shot("save-meal"); dump("Save as a meal")
    fill(0, "Naashta"); keyboard_away(); tap("Save"); time.sleep(1)
    note("D14-save", any(m["name"] == "Naashta" for m in data()["meals"]), f"saved meals: {[(m['name'], len(m['parts'])) for m in data()['meals']]}")


def d16():
    fab(); sheet_field("Poha 300 kcal"); tap("Log it", scroll=True); time.sleep(0.5)
    top(); tap("More water"); time.sleep(0.4); tap("More water"); time.sleep(0.4)
    w1 = data()["days"][T]["water"]
    ok = may_tap("Undo", wait=2); time.sleep(1); shot("undo-took-water")
    day = data()["days"].get(T) or {}
    note("D16", day.get("water", 0) == w1, f"Poha logged, {w1} glasses added, then Undo on the food ({'pressed' if ok else 'gone already'}): food {len(day.get('food', []))}, water {day.get('water', 0)}")


def d15():
    d = fix.base(T)
    d["regulars"] = [{"id": i, "name": n, "kcal": k} for i, (n, k) in enumerate([("A very long name of a favourite food that never seems to end at all", 1234), ("Tea", 5), ("X", 99999), ("Idli", 58), ("Dosa", 170), ("Vada", 97)])]
    write_data(d); launch(2.5); tab("Food"); shot("favourites-long"); dump("long favourites")
    up(500); shot("favourites-long-2"); y = find("A very long name", exact=False)[0][1] + 20
    for _ in range(4):
        if see("X", exact=True): break
        swipe_left(y, 500)
    shot("favourites-swiped"); tap("X", exact=True); time.sleep(1); top(); shot("huge-kcal"); dump("99,999 kcal")


def parts():
    install("new", clean=True)
    set_date(T + " 13:00:00")
    b = lambda: fix.base(T)
    m = lambda: fix.month(T, with_today=True)
    for id, fn, st in (("D1", d1, b), ("D2", d2, b), ("D3", d3, b), ("D4", d4, b), ("D6", d6, b), ("D11", d11, b), ("D13", d13, m), ("D14", d14, m), ("D15", d15, None), ("D16", d16, b), ("D5", d5, b), ("D7", d7, None)):
        part(id, fn, start=st, tab_name="Food" if st else None)
        rotate(False)
