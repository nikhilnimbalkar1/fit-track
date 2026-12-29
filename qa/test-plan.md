# FitTrack 2.6 test plan

The app under test is the released build, `dist/FitTrack.apk` (2.6, versionCode 19), not a debug build: some bugs only exist in the shrunk release.
Write results to `qa/coverage.md` (one line per check: id, pass / fail / blocked, short note, screenshot name) and problems to `qa/findings.md`
(what happens, what should happen, exact steps, how often, screenshot, log lines). Screenshots go to `qa/shots/`, 540 px wide.
Take one screenshot of every screen in the light theme even when it passes, so that layout problems can be judged later.

## 0. The three problems Nikhil sees on their phone (do these first)

Their phone is a Samsung S22+, the app is installed by hand from the GitHub release, and it was updated through several versions.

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

1. Install the way Nikhil does: push the APK to `/sdcard/Download`, open it in the Files app and install it there (allow Files to install apps). Not with `adb install`.
2. Settings, Hard to ignore, App gate on, choose 2 apps (Chrome and one more). Tap Allow beside "Usage access" and beside "Display over other apps". Screenshot each page: is the switch usable? What does the system say?
3. If it is blocked: App info, the three dots, "Allow restricted settings". Then allow both, and go on. Then update the app the same way (Files app) and see whether the block comes back.
4. With both allowed and a workout planned today: open a chosen app from the launcher. Does the gate show? How long after the app opens? Screenshot. Check from Recents, from a notification, after unlocking into the app, after going app A, then app B, and from split screen.
5. "10 squats", "Wait 30 seconds" and "Start workout" on the gate, Back, Home, and opening the app again within and after the pass (10 min for a wait, 1 hour for squats).
6. When does the gate stay away with no explanation: rest day, workout already done, no apps chosen, only one of the two permissions, only one app chosen?
7. Does it survive: swiping FitTrack away in Recents, a reboot (without opening FitTrack), an update, 30 minutes in Doze (`dumpsys deviceidle force-idle`), battery saver, `am kill`, a crash?
8. For each failure keep `adb logcat -d | grep -iE "fittrack|BackgroundActivity|ActivityTaskManager|ForegroundService"` and `dumpsys activity services app.fittrack`.

The rest of the plan follows in the next push of this file.
