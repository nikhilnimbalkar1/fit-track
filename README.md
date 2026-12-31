# FitTrack

A personal Android app for a dumbbell-and-bench workout plan and a calorie tracker, with home-screen widgets. Everything is stored on the phone; nothing is sent anywhere except photos or text you explicitly ask Gemini to estimate (with your own API key) and barcodes looked up on Open Food Facts.

## Download

**[Download the newest APK](https://github.com/nikhilnimbalkar1/fit-track/raw/main/dist/FitTrack.apk)** (`dist/FitTrack.apk`, with its notes in `dist/notes.md`). It installs over the last version and keeps your data.

Every push to main runs the CI (Actions tab, **CI**): all the tests, a release build and lint. When the push brings a new version, the CI also publishes it on the [Releases](https://github.com/nikhilnimbalkar1/fit-track/releases) page once the tests pass, and the newest release is always at [releases/latest/download/FitTrack.apk](https://github.com/nikhilnimbalkar1/fit-track/releases/latest/download/FitTrack.apk).

## Layout

Four tabs, as in current Android fitness apps:
- **Today**: a home screen of cards: calories left, quick actions (log food, activity, weigh in), today's workout with the next move, water, steps, weight trend, the coach's tip and the last 7 days.
- **Workout**, **Food** and **Progress**: each opens with a header band in its own colour. Food's band holds a date strip to move between days; Progress is split into Body, Strength and Food.
- Food and training stay apart: the Food tab only logs food; walks, runs and other activities have their own **Log activity** page (from Today's Activity button or the Workout tab): pick what you did from a grid, set the minutes and effort with buttons, see the calories as you go, or log a recent one again in one tap.

Every tab opens on today: when it's tapped, from a widget, after a quarter of an hour away, and as the clock passes midnight. An older day stays chosen only while you look at it, and going back from a page lands where you were.

A **side menu** (☰ at the top left of every tab, or swipe in from the left edge) holds everything that isn't a tab: Profile, Plan, Coach, Weekly report, Exercise library, Settings, Backup and restore, and About. **Profile** shows your stats, body and goals, and personal bests. **Settings** is split into sections (Appearance, Notifications, Hard to ignore, Workouts, Food and water, Backup and restore, AI assistant, About), each on its own page.

The look is "Paper": a warm off-white page, Newsreader serif titles and Instrument Sans for everything else (both SIL Open Font License, see `licenses/`). Each part of the app has its own colour (Today clay, Workout sage, Food saffron, Progress lavender), used for its tab header and for its cards wherever they appear, in light and dark.

## What it does

**Guided setup**: on first launch (and from Settings → Guided setup) a short walkthrough sets your profile and goal, picks a training plan (by what you can train with: dumbbells, bodyweight or core) and training days, reminders, colours and sounds, and the optional Gemini key. If there's data already, it offers to start fresh (deletes everything) or keep it. It can be left at any step, goes on where it was if the app closes, and can restore a backup instead.

**Workouts**
- **Ready-made plans** (Plan → Ready-made plans, or in the setup), each with its workouts and suggested training days:
  - Dumbbells and a bench: Classic A/B, Beginner (2 days), Full body A/B/C (3 days), Upper/Lower (4 days), Push/Pull/Legs (3 days, or ×2 over 6 days), One muscle group a day (Chest, Back, Shoulders, Arms, Legs), and Paired supersets (chest & back, shoulders & arms, legs & core).
  - Bodyweight, no equipment: Bodyweight full body A/B, Bodyweight upper / lower / core, and HIIT circuits (rounds of 40-second moves).
  - Core: Core strength, with front (planks, dead bugs), sides (side planks, twists, oblique crunches) and abs (crunches, leg raises, V-ups) workouts.
  - Every dumbbell workout ends with a two-move core superset. Any single workout can also be added to your own plan from New workout.
- **A pause between exercises**: when an exercise (or a whole superset, or the warm-up) is done, Up next says so and shows what's next with a Start button, or "Rest first". Nothing starts on its own. The widget does the same.
- **Bodyweight-friendly**: moves with no weight hide the kg stepper, and timed moves (planks, HIIT) count seconds in fives.
- **Countdown for timed moves**: "Start 30 s" gives 5 seconds to get into position (3-2-1 beeps), then counts down with a progress bar and logs the set by itself at zero, with an alert if the screen is off. "Done early" logs the time you managed.
- **Your own workouts**: start from the built-in A and B (warm-up, supersets/tri-sets, 8-minute finisher), then rename them, add new ones, add, remove, reorder or swap exercises, and set sets, reps and rest for each. Warm-up and finisher are per workout.
- **Plan**: a week row (Mon to Sun) shows each day's workout; tap a day to give it a workout or make it a rest day. Every workout, your own or ready-made, has M T W T F S S toggles on its card and at the top of its editor. "Every day" instead runs the workouts in turn with no rest days.
- **Workout editor**: days, then exercises with a Superset link between every two (tap to join, Unlink to split; three or more make a tri-set or giant set), the warm-up, and the finisher, named by its moves: thrusters, push-ups and mountain climbers; dumbbell swings, lunges and push-ups; or plank, mountain climbers and bicycle crunches.
- **Taking turns**: with days set, the workouts of a day take turns, so Classic A/B on Monday, Wednesday and Friday goes A, B, A and then B, A, B.
- **Any workout, any day**: tap Change to do another workout today, even on a rest day or after finishing one; the plan carries on the next day.
- **Changes for today**: swapping or removing an exercise during a workout changes only today's; finishing asks which of them to keep in the plan.
- **Finished workouts**: all of them by month, each with its sets to correct, add or delete, and today's can be gone on with. One left open is saved to its own day by itself.
- **Any exercise, any order**: each exercise is a short row with a play button; tap it to do that exercise now. Tap the row for its sets, weight, swap, skip and edit options.
- **Ring or list**: a switch under the workout's name shows today as the set ring or as a list. The list has one exercise open with a row for every set; the set to do now is a box with kg, reps and Done. Any set can be ticked, unticked or changed in any order, with last time's set beside it, and the rest counts down in a bar at the bottom.
- **Set types and targets**: tap a set's badge to make it a warm-up, a drop set or a set to failure. In the plan each set can have its own kg and reps. Warm-ups don't count towards muscles or heavier-weight suggestions, and a drop set follows without a rest.
- **Save what changed**: finishing a workout done differently asks which new weights, sets and exercises to keep in it, or none ("Only today"). The widget's Finish doesn't ask and leaves the plan's weights and sets alone.
- **One more set**: add or remove a set of any exercise for today, without changing the plan.
- **Supersets**: done back to back, one set of each in turn, with the rest after the round.
- **Warm-up per workout**: each workout has its own warm-up moves (pick from animated moves or type your own, set the amount, reorder), or none.
- **One clock at a time**: starting a set or a countdown ends any rest that's still counting down.
- **Sounds**: clicks, a soft tick each second while a timer runs, 3-2-1 beeps and a chime per set. A speaker button in Up next mutes them; Settings has separate switches for sounds and ticking.
- The warm-up folds into one card once done; every row's thumbnail plays its animation. The finisher (timer, rounds) runs in the Up next card.
- **Set ring**: Up next shows the lift's sets as a ring of arcs around its animation (done, now, still to do), with the set number and the set to beat beside it. During a rest the clock sits beside the ring and a thin inner ring empties as it counts down (+30 s keeps it in step); a timed move fills the current arc as it runs, after an inner get-ready ring; the set stopwatch shows beside the ring too.
- Log reps and kg for every set. The next set is prefilled from your last set, or from the same set last time.
- **Set timer**: start a stopwatch for each set; set times feed "average set time" per lift and "time under work" per workout in Progress.
- **Big controls**: 56 dp steppers and 64 dp buttons in the "Up next" card, made to hit mid-set. The next step's button stays on the screen without scrolling. Hold + or − to go faster, or tap the number to type it.
- **Screen stays on** while a set, rest or finisher timer runs, and sleeps again when it ends (can be switched off).
- **Heavier-weight suggestions**: hit the top of the rep range on every set and the lift shows "Ready for 13 kg".
- **Personal bests** (estimated one-rep max, Epley) and a strength chart per lift.
- **12-week program**: Foundation (weeks 1–3), deload (4), Build with an extra set on the main lifts (5–7), deload (8), Strength with 6–8 reps (9–11), deload (12), then it repeats. It can be switched off.
- **Rest and finisher timers that ring with the screen off** (exact alarms plus a countdown notification).
- **Exercise library**: 887 exercises from free-exercise-db, filtered by your gear and muscle group. You can swap a plan lift for another exercise.
- **Animations for every exercise**: all 887 library exercises have a shaped figure (a head in profile, arms and legs with their muscle bellies, shoes, lit softly from the top left) on hex dumbbells, padded benches and the rest of their equipment. They're built from 178 movement patterns (squats, hinges, presses, rows, pulldowns, curls, core, Olympic lifts, cardio, stretches, foam rolling) and 163 equipment variants (dumbbell, barbell, EZ bar, kettlebell, cable or band to its anchor, machine, medicine ball, plate, ab wheel, stone). Each rep has a real rhythm: quick on the lift and about twice as slow on the way down (the engine works out which way lifts from how the load rises, or for a cable, from moving away from its pulley), with a pause at each end. The working muscles glow in their own shape, brightest while they push; the helping muscles glow faintly.

**Food**
- An offline food list of 385 Indian and everyday foods with portions, regional dishes included (neer dosa, sol kadhi, zunka, bombil fry, Kerala parotta, machher jhol, thalis). "2 rotis, dal and a bowl of curd" is read locally, with no AI needed.
- A logged food can be put right: its amount, calories, name and meal. The calendar opens any day.
- Voice input, barcode scanning (Google code scanner + Open Food Facts), saved meals, and Favourites: only foods you star.
- Gemini photo and text estimates for anything else, using your own key. Speed setting: Fast (default) asks the model to think as little as possible (thinkingLevel minimal, or a budget of 0 on Gemini 2.5; it steps down automatically if a model refuses), Fastest tries the Lite model first, Thorough leaves thinking alone. Photos go up at 1024 px. A photo can have a second one from the side, so the height of the food shows, and the widths of your own plate, thali and bowl (Settings → Food and water) go along as the scale. When Google answers 503 (overloaded) or 429 (out of quota), the app retries with growing waits, then tries a backup model, then other Flash models the key can use (found with models.list).
- Water tracker.

**Progress**
- Trend weight (an exponential moving average that smooths out water swings) with kg per week. Weigh-ins can be logged for any day, corrected and deleted, and the goal can be to lose or to gain.
- **Muscle map**: front and back figures shaded by how many sets each muscle got this week or last (secondary muscles count half), with the set counts beside them.
- **Steps**: the phone's own step counter (no Google Fit needed), checked every 15 minutes in the background. A Today card shows steps against your goal, Progress shows the last 7 days, and steps over 5,000 a day can be added to calories burned (Settings → Workouts → Steps).
- A weekly report with food, training, new bests, body trend and two plain tips for next week.

**Hard to ignore** (Settings → Hard to ignore; both off until you switch them on)
- **App gate**: choose apps, and until today's workout is done, opening one shows FitTrack first. Start the workout, do 10 squats (counted by the motion sensors, opens every chosen app for an hour) or wait 30 seconds (opens that app for 10 minutes). Rest days and finished days have no gate. It needs Usage access and Display over other apps, and shows a silent notification while it's on. Android 15 and newer lock those two for an app installed from a downloaded file; the page then walks through unlocking them, and Today says so when the gate stops working.
- **Lock screen status**: a card on your lock screen wallpaper with today's workout, calories left and streak, over a photo you choose. It's redrawn when something changes and just after midnight.

**Everywhere**
- The Paper look in light, dark or pure black. The widgets follow it.
- **Home-screen widgets**: *Food and water* shows calories left in a saffron tile, where Log food opens the camera and a tap anywhere else opens Log food, and water in a glass that fills as you drink, with + and − right on the widget. It fits 4×1 to 4×4; at 4×4 it adds today's meals, each with Add if nothing's logged yet. *Water* is the glass on its own, and *Next exercise* runs the workout, with the exercise's picture, its set and weight, and Done and Skip.
- Reminders: meals, workout, water, Monday weigh-in, Sunday report. Each one stays quiet if you've already done the thing, and goes away once you do it.
- **Undo** takes back only its own change, whatever was logged since.
- Daily automatic backup to a folder you pick (keeps its own last 14 and leaves other files alone), plus manual export and restore. Only a FitTrack backup can be restored, and the last restore can be undone. Backups never include the API key.
- The data file has a spare copy. A damaged file is kept aside, and a full phone says so instead of losing what you logged.

## Build

Requirements: JDK 17+ and the Android SDK (platform 35, build-tools 35).

```
./gradlew assembleRelease      # app/build/outputs/apk/release/app-release.apk
tools/release.sh app/build/outputs/apk/release/app-release.apk notes.md   # the build and notes into dist/ for download
./gradlew testDebugUnitTest    # all tests, including screen renders into app/build/shots
```

To sign a release that installs over an existing copy, put the original `fittrack.jks` in `app/` and its password in `~/.gradle/gradle.properties` as `fittrack.keyPassword=…` (or the `FITTRACK_KEY_PASSWORD` environment variable). Neither is in git. Without them, the release is signed with the debug key, which can't update an app signed with the original key.

## Data and tools

- `app/src/main/assets/exercises.json`: built by `tools/build_exercises.py` from [free-exercise-db](https://github.com/yuhonas/free-exercise-db) (public domain). Text only, no images.
- `app/src/main/assets/foods.json`: written by `tools/foods.py`, which checks every food's calories against 4·protein + 4·carbs + 9·fat.
- `app/src/main/res/raw/*.wav`: the UI sounds, written by `tools/sounds.py`.
- `app/src/main/assets/anims.json`: motions from `tools/anims.py` and `tools/moves.py`; `tools/library.py` matches every exercise to a motion and its equipment and writes `anims.json` and the `a` field of `exercises.json`. `tools/solid.py` is the reference renderer (`tools/review.py` draws every exercise for checking); `tools/export_geometry.py` writes the joints the unit tests compare against.
- Barcode data comes from [Open Food Facts](https://world.openfoodfacts.org) (Open Database License).

## Tests

- `ScreensTest` draws every screen, sheet and dialog with sample data into `app/build/shots`, writes each screen's text next to it, and fails if any text joins facts with " · " or runs to a sentence of explanation (only the how-to steps, coach and report tips and a plan's exercise lists may be long).
- `FlowsTest`, `FoodFlowsTest`, `WorkoutFlowsTest`, `ProgressFlowsTest` and `SettingsFlowsTest` tap through the main flows on real screens with the real store: finishing an exercise pauses until the next is started, a timed move logs itself when its countdown ends, a ready-made plan replaces the workouts, days are picked for your own workout, supersets are joined and split, a finisher is chosen, sets are ticked out of order in the list and the changes saved on finishing, and sets get their own targets.
- `GateTest` checks when the gate shows, its passes, squat counting on made-up sensor readings (and that walking and shaking don't count) and what the lock screen says. `NudgeTest` runs them with Android's own services and taps through the gate.
- `WidgetsTest` draws the home-screen widgets in every size and text size and fails if anything is cut off. `RemindersTest` checks the reminders as they show on the phone, and `StoreTest` a full phone, a damaged file and Undo.
- `qa/ci` goes through the release build on real Android emulators: the gate over other apps, the widgets on a home screen, reminders at their minute, midnight, updates from older versions, turning, a full phone and random taps. The scripts starting with `t_` try every feature, those with `n_` what 2.7 fixed. Start "QA on an emulator" by hand, or push a changed `qa/ci/jobs.json` to a `claude/` branch; `python3 qa/fetch.py RUN` unpacks the results and screenshots.
- The other tests cover the plan and program logic, food parsing, reports, Gemini retries and the animation geometry.

## Code map

- `data/`: models, the JSON store with its spare copy and undo, the workout plan and program, food search and parsing, reports.
- `anim/`: the animation engine (two-bone IK, pose blending) and its Compose view.
- `system/`: notifications, timers, reminders, auto backup, barcode lookup, the app gate, the squat sensor and the lock screen.
- `ui/`: Compose screens. `widget/`: Glance widgets.
