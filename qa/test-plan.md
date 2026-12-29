# FitTrack 2.6 test plan

The app under test is the released build, `dist/FitTrack.apk` (2.6, versionCode 19), not a debug build: some bugs only exist in the shrunk release.
Write results to `qa/coverage.md` (one line per check: id, pass / fail / blocked, short note, screenshot name) and problems to `qa/findings.md`
(what happens, what should happen, exact steps, how often, screenshot, log lines). Screenshots go to `qa/shots/`, 540 px wide.
Take one screenshot of every screen in the light theme even when it passes, so that layout problems can be judged later.

## 0. The three problems seen on the owner's phone (do these first)

The phone is a recent Samsung, the app is installed by hand from the GitHub release, and it was updated through several versions.

### P2. The Food widget turns into the "Next exercise" widget

Cause expected from the released file: the shrinker merged the three widget classes into one, and Glance finds widgets by class name, so
`WorkoutWidget().updateAll()` draws the workout widget into every FitTrack widget.

1. Fresh install of 2.6, finish the guided setup.
2. On the home screen place all three widgets: "Next exercise", "Food and water", "Water". Screenshot: all three right.
3. Open the app and add a glass of water on Today. Go home, wait 5 s, screenshot. Expected bug: "Food and water" and "Water" now show the next exercise.
4. Tap + on the Water widget if it is still there, log food in the app, tick a set, and screenshot the home screen after each.
5. `adb shell am force-stop app.fittrack`, open the app, change something, screenshot.
6. Wait for (or force) the half-hour update and see whether the widgets come back, and whether the next change breaks them again:
   `adb shell am broadcast -a android.appwidget.action.APPWIDGET_UPDATE -n app.fittrack/.widget.FoodWidgetReceiver --eia appWidgetIds <id>` as root
   (ids: `adb shell dumpsys appwidget`).
7. Update path: install 2.5.2 (`git show 5adf1f1:dist/FitTrack.apk`), set up, place the three widgets, log something, screenshot;
   then `adb install -r` 2.6 and repeat. Do the same from 2.4 (`git show 78e6863:dist/FitTrack.apk`) if there is time.
8. What each widget opens when tapped after it has changed.

### P3. Food and Workout don't open on today

Cause expected: the Food tab keeps the literal date in saved state, so the next day it opens on yesterday. Workout reads today's date only when the screen is drawn.

Turn off automatic time first (`settings put global auto_time 0`, `auto_time_zone 0`), set the zone to Asia/Kolkata, and as root set the date with `date`.

1. Day 1, 20:00: open the app, open Food (it says Today), log one food, press Home.
2. Day 2, 08:00: open the app from its icon. Which day does Food show? Which day does Workout show? Which tab opens?
3. Same again, but between the two days run `adb shell am kill app.fittrack` (the system removing the app from memory), then open it from the icon and from Recents.
4. Same again, but swipe the app away in Recents before day 2.
5. Leave the app open on Food, then on Workout, then on Today, across midnight (set 23:59:30, wait 60 s). What does each show? Then log a food without touching the day: which day gets it?
6. In Food pick an older day, press Home, come back after 1 minute, after 3 hours, and the next day.
7. Same as 1 to 3 while a workout is half done on day 1: does day 2 show yesterday's ticked sets as today's?

### P1. The app gate ("Display over other apps") doesn't work

First suspicion: since Android 13 the system blocks this permission for apps that weren't installed by a store ("Restricted setting"), and from Android 15 this also covers
"Display over other apps" and "Usage access" for an app installed from a downloaded file. FitTrack doesn't say so, and its Allow button just opens a page with a greyed-out switch.

1. Install the way the owner does: push the APK to `/sdcard/Download`, open it in the Files app and install it there (allow Files to install apps). Not with `adb install`.
2. Settings, Hard to ignore, App gate on, choose 2 apps (Chrome and one more). Tap Allow beside "Usage access" and beside "Display over other apps". Screenshot each page: is the switch usable? What does the system say?
3. If it is blocked: App info, the three dots, "Allow restricted settings". Then allow both, and go on. Then update the app the same way (Files app) and see whether the block comes back.
4. With both allowed and a workout planned today: open a chosen app from the launcher. Does the gate show? How long after the app opens? Screenshot. Check from Recents, from a notification, after unlocking into the app, after going app A, then app B, and from split screen.
5. "10 squats", "Wait 30 seconds" and "Start workout" on the gate, Back, Home, and opening the app again within and after the pass (10 min for a wait, 1 hour for squats).
6. When does the gate stay away with no explanation: rest day, workout already done, no apps chosen, only one of the two permissions, only one app chosen?
7. Does it survive: swiping FitTrack away in Recents, a reboot (without opening FitTrack), an update, 30 minutes in Doze (`dumpsys deviceidle force-idle`), battery saver, `am kill`, a crash?
8. For each failure keep `adb logcat -d | grep -iE "fittrack|BackgroundActivity|ActivityTaskManager|ForegroundService"` and `dumpsys activity services app.fittrack`.

## How to run it

- Always name the emulator: `adb -s emulator-5554 …`. Never touch a phone that is plugged in.
- Fast set-ups: the app keeps everything in `/data/data/app.fittrack/files/fittrack.json`. As root, force-stop the app, write the file, give it the
  app's owner (`stat -c %U:%G` on the files folder, `chown`, `restorecon`), and start the app. Do the first pass of every feature by hand, though,
  and only use written data to reach a state quickly (months of history, day 80 of the program).
- After each block look at `adb logcat -d *:E | grep -i fittrack` and at Settings, About, App exits. Any crash is a finding, whatever caused it.
- "Try" lines below are doubts from reading the code. Confirm or clear each one, and say which.

## A. Install, update, first start

- A1 Fresh install, first start time (cold, `am start -W`), icon, name, splash, no permission asked before it is needed.
- A2 Update over 2.3, 2.4, 2.5.2 with data in each: nothing lost, no second setup, widgets and reminders still work. Try: which version does About show? (the code says 2.5.2)
- A3 Swipe away, reopen; force-stop, reopen; reboot, reopen.
- A4 Uninstall and reinstall: everything gone, no leftover.

## B. Guided setup

- B1 All 7 steps with normal answers; Back at each step keeps what was typed; rotate at each step.
- B2 Next stays off for: no name, spaces only as a name, no sex, height 99 / 251, weight 24 / 351, "1.2.3", a comma as decimal.
- B3 Age 5, 12, 100 and empty. Try: a refused age is dropped without a word.
- B4 A goal above the present weight. Try: the target still cuts calories, and Progress says "Goal reached, 100%".
- B5 Reminders switched on in step 4: is the notification permission really asked for at the end? Try: the question may never come, because the screen closes first.
- B6 Each training choice: ready-made for Dumbbells, Bodyweight, Core; "I'll build my own"; fewer or more days than the plan has; "Every day instead"; no day chosen.
- B7 Settings, Guided setup with data in the app: is there any way out without finishing? "Keep my data" (weight typed when there is already a weigh-in today: is it used?), "Start fresh", Cancel.
- B8 Kill the app half way through setup, and reopen.

## C. Today

- C1 Greeting and date by hour (05, 11, 12, 17, 21, 00, 03), first name only, a very long name.
- C2 Calories card: eaten, burned, target, over target, macros; tap opens Food.
- C3 Log food, Activity, Weigh in buttons. Try: "Weigh in" only opens Progress, the field isn't in view or focused.
- C4 Workout card: workout due, half done, done, second workout, rest day, no workouts, deload week.
- C5 Water: add to the goal and past it (12 dashes at most); goal 1 and 20.
- C6 Weight tile with 0, 1, 2 and many weigh-ins.
- C7 Steps card: off, asking, refused, refused for good (does "Allow" do anything?), on.
- C8 Coach card, Last 7 days (bars, over target, dots), Weekly report.

## D. Food

- D1 Log from the food list: search with 1, 2 and more letters, tap a suggestion, change the portion (halves; grams and ml), log.
- D2 Type a meal: "2 rotis, dal, a bowl of curd", "2 eggs and 1 banana", "1 1/2 cups rice", "1,5 roti", "half dosa", "mac and cheese", "150 g paneer", "250ml milk",
  "0 roti", "1000 rotis", "-2 eggs", Hindi script, emoji, 400 letters, "roti roti". Is the amount right, and is anything dropped without a word?
- D3 Straight calories: "chai 80", "300", "300 kcal", "chai 0", "chai 99999".
- D4 The estimate page: change kcal, empty it, remove items to the last one, ½× to 2×, Add to favourites, Discard, Log it. Do protein, carbs and fat follow the kcal?
- D5 Meal chosen by the hour, and changed by hand; adding from a meal's + ; adding to an older day.
- D6 Without a Gemini key: Estimate with Gemini, Camera, Gallery, side photo. Is the message clear and does it lead to the key?
- D7 With a wrong key and with no internet: message, time to fail, "tap to stop".
- D8 Camera: take, retake, cancel, permission. Gallery: pick, cancel, a huge photo, a PNG, a HEIC. Try with "Don't keep activities" on: does the photo come back, or has the sheet gone?
- D9 Barcode: with and without Google Play services; found, not found, no internet, a product without calories.
- D10 Voice button with no speech app.
- D11 Rotate with the sheet open and text typed. Try: the sheet closes and the text is lost.
- D12 Day strip: 14 days, an older day, logging there, water there. Can anything older be reached?
- D13 A logged food: details, Log again, Delete, Undo, favourite on and off. Is there any way to correct one (kcal, portion, meal)?
- D14 Save a meal, log it, edit mode, remove it, Undo; two meals with one name; Settings, Food and water shows the same.
- D15 Favourites row: order, edit mode, a very long name.
- D16 Undo after something else happened: add a food, then water, then tap Undo on the food. Try: Undo also takes back the water.

## E. Workout

- E1 Ring view, a whole workout: warm-up, each set, rest, superset, timed move, finisher, finish. Note every number shown, and check it against the plan.
- E2 List view: the same workout; switching between Ring and List in the middle of a set, a rest and a finisher.
- E3 kg and reps: steppers to 0 and to the top, hold, fast taps; last time's numbers; the smallest jump 0.5, 1, 2, 2.5.
- E4 Log set tapped twice quickly. Try: two sets logged.
- E5 Untick, edit and delete a done set; tick sets out of order; tick a set in the list while another is being timed.
- E6 Set types W, D, F: badge, weight, what counts in Progress; add a set, remove a set, 20 sets, 1 set.
- E7 Timed moves: get ready, countdown, Done early, let it run out, leave the app during it, screen off during it. Try: the edit dialog says "Reps" and stops at 99; the summary says "30 reps" for 30 s.
- E8 Rest: runs out in the app, on another tab, with the screen off, with the app closed; +30 s; Skip; the rest after the last set; two rests one after the other; the notification and its buttons.
- E9 Skip, unskip, swap, put back, how to, remove (today or for good?), move, "Ready for 14 kg" Use it / Not yet.
- E10 Finish with everything done, with sets missing, with nothing done; "Save to …?" with some changes off; Only today; dismissing that sheet; Undo after finishing.
- E11 After finishing: Done card, next workout, "Do another workout", finishing two in a day; Rest day, "Train anyway".
- E12 Half done, then the next day. Try: yesterday's ticks are still there and the length becomes 180 minutes. A 3-minute workout is saved as 10.
- E13 Change today's workout half way, and go back to the first.
- E14 History: open an old session, its sets, delete it, Undo; after the workout was renamed, deleted or replaced by another plan. Try: old sessions take the new workout's name.
- E15 Sounds, ticking, Keep screen on, Time each set: each switch on and off, during a set and a rest; phone on silent; music playing.

## F. Plan, ready-made plans, library

- F1 Set days / Every day; give a day to another workout; clear a day; all seven days; no days at all (what do Today and Workout say?).
- F2 New workout: empty, no name, 30 letters, emoji, a ready-made one; 27 workouts. Try: crash after the 26th.
- F3 Editor: rename, delete, Undo; add, remove and move exercises; superset of 2, 3 and 4, unlink; warm-up on, off, add own, amount, order; finisher.
- F4 One exercise's sets: add, remove, type, kg, reps from and to (from above to), Seconds, Each side, Same for all sets, rest 0 to 600.
- F5 Add an exercise from the library with Reps "", "abc", "0", "12–8", "99999999999999", and kg "99999". Try: 11 or more digits crash the app, and again on every start.
- F6 Ready-made plans: each one opens, can be used, Undo brings everything back; the days are kept; a half-done workout at that moment.
- F7 Do this workout today; on a rest day; when another is half done.
- F8 Library: search ("curl", "xyz", "é", 40 letters), gear, muscle, no result, open 10 exercises (picture moves, muscles, steps), scroll to the end without stutter.
- F9 12-week program: on, off, week 1, 4 (deload), 12, 13; Start again at week 1. Try: in a deload week a 1-set exercise gets 2 sets.

## G. Activity

- G1 Each kind, minutes 5 to 600, effort, own kcal (empty, 0, 9999), name; Yesterday and the day before; Again; details; Log again; Delete; Undo.
- G2 Gym with exercises: add, remove, empty rows; rotate. Try: the rows are lost.
- G3 "Calories burned in workouts": Don't add, Add half, Add all, and what the target becomes on Today, Food, the widget and the report.

## H. Progress and report

- H1 Body: 0, 1, 2 and 200 weigh-ins; log 82, 82,5, 20, 400, "."; twice on one day; delete, Undo; Show all. Is there a way to add one for another day?
- H2 Weight up, weight down, goal reached, goal above the start.
- H3 Strength: muscles map, each lift, best set, bodyweight lifts, timed lifts, time under work. Try: a 1-rep max of 0 kg.
- H4 Food: averages against a hand count of the test data.
- H5 Weekly report on a Monday morning with one day logged. Try: it scolds about "1 of 7 days" and "0 workouts" when the week has just begun. Past weeks, a week with no data, next weeks blocked.
- H6 Check every number in the report by hand for one written week.

## I. Profile, goals, coach

- I1 Every field, wrong values. Try: height 1000, age 10 or own target 500 are dropped, yet it says "Saved".
- I2 Leave without saving; rotate with changes. Try: everything typed is lost.
- I3 Streak with rest days between workouts. Try: a 3-day plan can never show more than 1 day.
- I4 Coach without a key, with a wrong key, offline. Try: asking for This week throws away Today's tips.

## J. Settings

- J1 Appearance: system, light, dark, pure black; every screen once in dark.
- J2 Notifications: each switch, each time, over midnight; permission refused twice, then "Allow notifications". Try: the button does nothing any more; coming back from Android's settings the page still says off.
- J3 Workouts, Food and water: each row; dish widths 5, 99, empty.
- J4 Backup: choose a folder, Back up now, the next day by itself, folder deleted, Turn off, Change folder, 14 days of files (which are removed?), own files in the same folder.
- J5 Export, change data, restore: everything back? Reminders, steps, gate and lock screen after a restore?
- J6 Restore a wrong file: a photo, an empty file, `{}`, `[]`, another app's JSON, half a backup, a backup of 2.3. Try: `{}` is accepted and wipes everything, with no Undo.
- J7 AI page without a key, with a wrong one: Save, Test, Speed, show and hide.
- J8 About (version, links), App exits (after a forced crash: `am crash app.fittrack`), Copy details.

## K. Reminders and notifications

- K1 Each reminder at its time (set the clock a minute before), its text, what a tap opens. Try: Water opens Log food.
- K2 Not sent when already done: lunch logged, workout done, rest day, weighed today, water goal reached.
- K3 After a reboot, after a time change, after a zone change, after an update, in Doze, with the app force-stopped.
- K4 Rest over: on time with the screen off? Two at once? Cancelled when skipped?

## L. Lock screen status

- L1 On with and without a photo; the card's numbers after food, water, a set, midnight; off again: what stays on the lock screen?
- L2 A huge photo, a deleted photo, rotate, dark mode. Is the home wallpaper left alone?
- L3 With a wallpaper that can't be set (work profile, `cmd user` restriction): crash?

## M. Widgets

- M1 Each one at every size (smallest, wide, tall), light and dark, font 200 %.
- M2 Every button: + water, Log food, camera, Done set, skip, open. Twice quickly.
- M3 Do they follow the app at once, at midnight, when a rest ends, after a restore, after a reboot?
- M4 Two of the same widget; remove one.
- M5 Text style: the owner doesn't want facts joined with a middle dot ("Today · …").

## N. Steps

- N1 On an emulator steps can be sent (`adb emu sensor` or the extended controls). On, refuse, reboot, midnight, a counter that goes back to 0, 0 steps, goal reached, adding to calories.

## O. The whole app under stress

- O1 Rotate every screen, sheet and dialog. Anything typed must stay.
- O2 "Don't keep activities" and `am kill` on every screen with something typed.
- O3 Font 200 %, largest display size, 360×640 screen, 1080×2340, a tablet, split screen, a folded and unfolded size. Cut-off text, buttons out of reach.
- O4 Dark, pure black, Arabic (right to left), Hindi, a language with other digits.
- O5 Airplane mode through a whole day of use.
- O6 Date set back a week, forward a year, zone Kolkata to New York and back: which day do entries land on?
- O7 Damaged data: half a file, an empty file, a file with one wrong value. Try: everything is silently gone and then overwritten.
- O8 A year of data: start time, scrolling, time for one tap on water, size of the file, memory.
- O9 Monkey: `adb shell monkey -p app.fittrack --pct-syskeys 0 -s 7 --throttle 80 20000`, five seeds. Crashes and "not responding" are findings.
- O10 TalkBack names: every button has one that makes sense (uiautomator dump: clickable nodes with no text and no description), touch areas of 48 dp.
- O11 Back from everywhere: sheet, dialog, page, drawer, keyboard, tab, app. Predictive back gesture.
- O12 Storage full when saving. Battery saver. Data saver.
