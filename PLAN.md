# Bora pro Treino! plan

A gym logbook for Android: **simple, quick, out of the way**. Walk up to a machine,
see what you lifted last time, log today's sets in a tap or two, and watch the weight go up
over the weeks. The app also tells you **which routine is next** (A, B or C), whatever day
of the week it is. The phone goes back in your pocket in under 10 seconds.

Part of the same family as ChoreMe (Nos Corre!) and PodOuvir: the same look, the same way of
building (small Gradle modules with rules checked on every build, see `CLAUDE.md`; logic in
plain Kotlin with unit tests; every screen drawn from its state and screenshotted; GitHub
Actions publishing an installable APK) and the same in-app updates.

## The one rule: every interaction is quick

Everything below is judged against this. Between sets you have sweaty hands, a timer running
and no patience, so:

- **Logging a set that matches last time is one tap** ("Same again"). Changing the weight is
  one more tap on a big − / + stepper. No keyboard while training, ever.
- **No "Start workout" step.** The first set you log starts the day's session; it closes
  itself after 3 hours with nothing logged (or with "Done").
- **The app opens where you are**: on the machine you used last if you're mid-session,
  otherwise on the next routine.
- **Big targets, one hand**: steppers and the main button sit in the bottom half of the screen,
  at least 56 dp tall.
- **Nothing to fill in to get going**: a starter list of common machines, and a routine is
  optional. Typing (names, notes) only happens when setting things up, never mid-set.

## Decisions so far

| Topic | Decision |
|---|---|
| Platform | Android only: Kotlin + Jetpack Compose (Material 3). Minimum Android 8.0 (API 26) |
| Structure | **As modular as possible**: `:core:*` and `:feature:*` Gradle modules, rules in `CLAUDE.md`, checked on every build (same `module-rules` check as ChoreMe and PodOuvir) |
| Accounts and sync | **None.** Everything lives on the phone: no sign-in, no server, no Firebase. A backup file (export / import) moves your history to a new phone, and Android's own backup is on |
| Name and icon | The app is called **Bora pro Treino!** (repo and code: BoraTreino, `com.boratreino`). Icon: the guy with the dumbbell, the Salvador church and the palm tree (`docs/icon-original.png`). The icon is the only place with illustration and warm colours; the app itself stays plain |
| Tab names | **Today, Calendar, Progress, Routines** |
| Machines | Each machine (or exercise) has a name, a muscle group, a weight **step** (1, 2.5 or 5 kg) and an optional **setup note** ("seat 4, back pad 2") shown every time you open it. Weights are always **kg, as shown on the machine**. A starter list of ~30 common machines in groups (Legs, Chest, Back, Shoulders, Arms, Core) so nothing needs typing on day one. Bodyweight exercises (pull-ups, dips) log reps only, with optional added weight |
| Your gym first | The **Routines tab starts with the gym's inventory**: every machine and exercise your gym has, grouped by muscle group, with a short explanation ("Register here everything your gym has. Your routines (fichas) are built from this list"). Routines come below it. On a fresh install the starter list is open, so registering the gym is the first thing you do |
| Starter list | About 100 common machines and exercises (machines, barbell, dumbbell, cable, bodyweight) in groups, searchable (accents ignored), each with an English and a Portuguese name: a machine added while the app is in Baianês gets the Portuguese name ("Supino reto"). Tick several and add them in one tap ("Add 5 selected"). Names already added (in either language) are not offered again |
| Exercise library | **753 exercises** from the public-domain [free-exercise-db](https://github.com/yuhonas/free-exercise-db) (Unlicense), with Portuguese names, English instructions, and filters by muscle group, equipment and level. A machine added from the library remembers its entry and shows **How to do it** on its screen. No pictures are taken from it; the Everkinetic drawings stay as they are. After a training, the routine can be updated to match it in one tap (undo available) |
| Deleting a machine | A trash icon on each row of the gym list, and **Delete** in the machine editor. A machine **without logged sets** is deleted after a confirmation that names the routines it will leave; a machine **with logged sets** can't be deleted without losing history, so the dialog offers **Archive instead** (hidden from lists, history kept) |
| Changing a ficha during a training | Not a form, only questions at the moment it matters, never on the logging path: picking a machine that is **not in the active ficha** from "Add machine" asks "Add it to Treino B?" (**Add to ficha** / **Just today**); a ficha machine you haven't started has a close icon: "Skip it today" (this training only) or "Remove from Treino B" (edits the ficha). Both have Undo. Free trainings (no ficha) never ask |
| Logging a set | The machine screen shows **Last time: 3 × 10 at 40 kg** and today's sets so far. Below: weight stepper, reps stepper (both prefilled from last time) and one big button **Log set**. **Same again** logs last time's next set in one tap. A logged set can be fixed or removed by tapping it (undo snackbar for 5 s) |
| Session | Starts with the first set, ends after 3 h without a set or with **Done**. Done opens a training summary sheet ("6 machines · 18 sets · 3 records" and the numbers), with nothing to fill in. Its **Share** button makes a picture of the summary on the phone, and the picture goes only to the app the owner picks. Sessions can be edited from the Calendar |
| Routines | Optional, and **any number**: A / B / C, A / B, push / pull / legs, one full-body routine, or anything else. A routine is a named list of machines in order, each with a target (sets × rep range, e.g. 3 × 8–12) |
| Which routine is next | Two ways, picked per set of routines: **In turn** (the default, and the owner's case): the next one after the last you did. You pick the **training days** (the weekdays you train, in the Routines tab; none picked means every day) and routines rotate on those days only, so with A / B / C four days a week, A lands on a different weekday each week and the app keeps count for you. A missed routine stays next. On a rest day Today shows **"Next training: Thursday, Routine B"**. **On fixed weekdays**: Monday is A, Wednesday is B, and so on, for people whose routine is tied to the day; the rest-day line is the same. Both kinds can be mixed, and **a day can have several workouts**: planned ones first, then the rotation routine on a training day, then every fixed-weekday routine for that day (e.g. A, then the Farmer's walk routine on Saturday); none hides another, and only rotation routines move the turn on. Either way Today opens on the first one not done yet, and any other (or none) is one tap away. Today follows the day: it refreshes at midnight, so a routine picked the day before does not stick. Training a different routine than suggested moves the turn on from the one you actually did |
| Progression | **Double progression**, worked out in `:core:model`: once every target set reaches the top of the rep range (e.g. 3 × 12), the machine suggests **"Try 42.5 kg"** next time (one step up, reps back to the bottom). If you miss the bottom of the range twice in a row it suggests going back one step. A suggestion is only shown, never forced: the stepper starts on it and one tap goes back |
| Records | A new best (heaviest weight, or most reps at a weight) shows **"New record: 45 kg"** with a tick and a buzz, like ChoreMe's "Well done" |
| Calendar | Month view, one dot per training day, labelled with the routine's letter; tap a day for what you did there. Today has a ring. On top: **this week, 2 of 4** (weekly goal, set in Settings) and the streak of weeks that met the goal (weeks, not days, so rest days never break it). A day can be **planned ahead** with one or more routines (several per day allowed); planned routines come first that day and a planned rotation routine takes the rotation's place, while the day's other workouts still show |
| Reminders | Optional. On the weekdays and at the time you pick, a notification says what's next: **"Gym today? Next up: Routine B"**. Skipped on days you already trained. If the week is running behind your goal (two sessions left and two days to go), the last reminder of the week says so. Tapping it opens Today on that routine |
| Progress | Per machine: a simple line chart of the **top set weight** per session (3 months, 1 year, all), the record, and the last sessions as a list. A front page with the machines that went up the most this month. Charts drawn with Compose Canvas, no chart library |
| Rest timer | Optional, on by default: logging a set starts a rest countdown (default 90 s, options 30 to 180 s, per machine if set) shown on the machine screen and as a notification. It ends on time even with the screen off (an alarm-clock alarm wakes the phone) and buzzes when it's time. Tap to add 30 s or skip. Since Android 12 the alarm needs the **exact alarm** permission (`SCHEDULE_EXACT_ALARM`, off by default on Android 14+): without it the app falls back to an inexact alarm, and Settings > Training warns with a button to allow it (and when Android restricts the app in the background) |
| Cardio | **Later phase** (Phase 7). Cardio machines (treadmill, bike, elliptical, rower, stairs) log **time and/or calories**, as the machine's screen shows them, and optionally distance. Same quick logging: steppers prefilled from last time, one tap to log. Progress shows minutes and calories per week |
| Health Connect | **Yes, optional, later** (Phase 8). Google Fit's own APIs are being shut down; **Health Connect** is Google's replacement and what Fitbit, Samsung Health and Google's apps read from. Free, on the phone, no account. Each session is written as a strength-training exercise session with its exercises and reps; cardio adds calories and distance. Health Connect has no field for the kg of each set, so the weight history stays in the app. Write-only at first; reading (heart rate from a watch during the session) maybe later. Switched on in Settings, with Android's own permission screen. Needs Android 9 or newer, so on Android 8 the switch is hidden |
| Units | **kg** only |
| Settings | One **Settings** screen, in sections, as its own tab: weekly goal, reminders, rest timer, language, backup export / import, Health Connect, app updates |
| Look | **The Monolito design** (`:core:ui`, `Monolito` palette; owner's choice, December 2026): always dark (page #0E0F0C, cards #1A1C17), one yellow accent (#FEC204, the launcher icon's yellow; lime until December 2026) for the main button, selected things, the current item, progress and records, Ink text, big Space Grotesk numbers, Inter for text, few cards. The app always uses this look whatever the phone's dark mode says; the light Sunny look (warm page, yellow, Figtree) is retired. No dynamic colour. No mascot or playful copy inside the app: plain, calm and quick. Stage 1 is the theme and shared components; screen layouts follow in stages 2 and 3. |
| Routine colours | Routines are told apart by their **letter or short name** in a grey badge ("A", "B", "Push"), so the green stays the accent. The **Calendar** is the one place with a colour per routine, so its days read at a glance |
| Pictures | **No emoji.** Muscle groups and machines use line drawings from **Tabler Icons** (MIT); controls use Google's **Material Symbols** (Apache 2.0), copied as vector drawables into `:core:ui`, the same sets ChoreMe uses |
| Languages | **English** by default, with **Baianês** (Brazilian Portuguese with Bahia slang) as an option in Settings or Android's app language settings. Each module's `values-pt-rBR` is made from `translations/baianes.csv` by `translations/i18n.py`, as in ChoreMe |
| Screenshots | Every screen (light, dark, the largest text size, empty) is drawn from its state alone (`XxxContent`) and screenshotted with Roborazzi on each release (`screenshots.zip`) |
| Offline | Room database on the phone is the only source of truth. Works with no signal, which matters in basement gyms |
| Updates | Same as ChoreMe and PodOuvir: a release per CI build; the app checks the release page once a day and offers "Install" (`:core:update`, `:feature:update`) |
| Cost | **Everything free**: GitHub Actions and Releases, Health Connect. No paid service, no server of our own |

## What a training looks like

1. Thursday, 18:00: "Gym today? Next up: Routine B". Tap it.
2. **Today** shows "Routine B · 6 machines", the first one on top with its last result.
3. Tap **Leg press**: "seat 5" at the top, "Last time: 3 × 12 at 120 kg · Try 125 kg".
   The weight stepper already reads 125.
4. Do the set, tap **Log set** (one tap). Rest timer starts.
5. Next set: **Log set** again; if you got fewer reps, tap − on reps first (two taps).
6. Go back: Leg press is ticked, the next machine is highlighted.
7. Leave the gym. The session closes itself; the Calendar shows "B" on today, the week reads
   3 of 4, and next time the app suggests Routine C.

## Data on the phone

Room database, owned by `:core:database`. Plain-Kotlin models in `:core:model`.

```
machines        id, name, muscleGroup, kind (WEIGHT_REPS | BODYWEIGHT_REPS | CARDIO),
                step, setupNote, restSeconds (null = default), archived,
                libraryId (exercise library entry, null = hand-made)
routinePlans    id, scheduleMode (IN_TURN | WEEKDAYS), trainingDays (IN_TURN: the
                weekdays you train, empty = every day)         the set of routines in use
routines        id, planId, name, shortName, position, weekdays[] (WEEKDAYS mode only)
routineItems    routineId, machineId, position, targetSets, repsMin, repsMax
plannedWorkouts date, routineId                                 planned ahead, one row per date and routine
sessions        id, startedAt, endedAt (null = open), routineId (nullable), note,
                healthConnectId (null = not written)
sets            id, sessionId, machineId, position, weightKg, reps,
                seconds, calories, distanceM (cardio only), loggedAt
```

`CARDIO` and the cardio columns are in the schema from the start (empty until Phase 7), so
cardio needs no migration of existing data. The Room schema is at **version 13** (training days in v3, planned workouts in v4 and v5, the
library link in v6, then set types, body measurements and the strength-by-time/distance kinds up to
v13; each with its migration test). Machine kinds today: WEIGHT_REPS, BODYWEIGHT_REPS, CARDIO,
WEIGHT_TIME, WEIGHT_DISTANCE, TIME. Body measurements live in `body_measurements`; body weight
entries and the body profile live in `:core:settings`. The backup file is versioned (**format 12**);
older backups still import.

The rules for progression suggestions, records, session open/close, **which routine is
next**, reminder text and weekly streaks live in `core/model` (`ProgressionRules`,
`RecordRules`, `SessionRules`, `NextRoutineRules`, `ReminderRules`, `WeekGoalRules`) and are
unit tested on the plain JVM.

## Modules

```
app/                Activity, root screen, bottom navigation
core/model/         Plain Kotlin: machines, routines, sessions, sets and the rules above
core/database/      Room: tables, DAOs, migrations
core/data/          Repositories over the database, backup export / import (JSON), exercise library (bundled JSON)
core/settings/      This phone's choices (DataStore): weekly goal, reminders, rest timer, language
core/notify/        Rest timer notification and training-day reminders (WorkManager, AlarmManager)
core/health/        Health Connect: permission check, writing sessions
core/ui/            Theme (Monolito, always dark), Space Grotesk + Inter, steppers, machine row, small charts, shared strings, icons
core/update/        Updating the app itself from the release page (ported from PodOuvir)
feature/
  today/            Next routine, the machine screen with logging, training summary sheet
  calendar/         Month view, day detail, planned workouts, week goal and streak
  progress/         Per-machine charts, records, "most improved", Stats
  routines/         Machines and routines: add, edit, reorder, schedule mode and training days,
                    starter list, exercise library
  settings/         The Settings screen
  update/           "Bora pro Treino! 0.4 is available – Install" banner
build-logic/
  convention/       Shared Gradle setup for each kind of module
  rules/            The module structure check
translations/       baianes.csv and i18n.py (from ChoreMe)
```

## Phases

- [x] **Phase 0: Skeleton.** Modules above (empty where not needed yet; `:core:health` waits for Phase 8), convention plugins
      and the module-rules check copied from PodOuvir, ChoreMe's theme with Figtree,
      launcher icon from `docs/icon-original.png`, bottom navigation with
      Today / Calendar / Progress / Routines placeholders, GitHub Actions building the APK,
      running the tests and publishing a release, signing key secret.
- [x] **Phase 1: Log a set.** Starter machine list, add / edit / archive machines, the machine
      screen with "Last time", steppers, **Log set**, **Same again**, edit and undo a set.
      Sessions open and close on their own. Today lists the machines of the open session.
- [x] **Phase 2: Routines and progression.** Any number of routines with targets, "in turn"
      and "fixed weekdays" modes, next routine on Today (ticks as you go), double
      progression suggestions, records with a buzz.
- [x] **Phase 3: Calendar.** Month view with the routine letter on each training day, day
      detail (edit or delete a past session, log one you forgot), weekly goal and streak of
      weeks.
- [x] **Phase 4: Reminders and comfort.** Training-day reminders naming the next routine,
      behind-the-goal nudge, rest timer with notification, Settings screen, backup
      export / import.
- [x] **Phase 5: Progress.** Per-machine chart and history, records list, most improved
      this month.
- [x] **Phase 6: Updates and language.** Port `:core:update` and `:feature:update`; README
      with the fixed "latest APK" link; Baianês translation.
- [x] **Feedback round 1** (from the first gym use). The Routines tab leads with the gym's
      inventory and says so; delete a machine (or archive it when it has history); a starter list
      of about 100 machines and exercises in English and Portuguese with search and multi-select;
      the questions to update the ficha when a machine is added or skipped during a training; the
      new launcher icon (`docs/icon-original.png`).
- [x] **Exercise pictures.** Everkinetic illustrations (CC BY-SA 4.0) on matching starter
      machines, credited in Settings and the README (`docs/exercise-images/`).
- [x] **Phase 7: Cardio.** Cardio machines in the starter list, logging time and/or
      calories (and distance if wanted), weekly minutes and calories in Progress.
      No database migration: sets already had seconds, calories and distance.
- [x] **Phase 8: Health Connect.** `:core:health`, the Settings switch and permission,
      writing each finished session (and cardio calories and distance); sessions edited
      later are updated there too. There is no `healthConnectId` column: each session is written
      under a stable client record id (`boratreino-session-<id>`) with a content-hash version, so
      writing again replaces the record and deleted sessions are removed by id; the ids already
      sent are kept in `HealthSettings`. Needs the Play Console Health Connect declaration
      (`docs/PLAY_STORE_GUIDE.md`, step 4b) before rollout.
- [x] **Feedback round 2** (from recent gym use). Settings is its own tab; the rest timer has a big card
      on the machine screen, a global banner on every other screen and an optional beep; the
      ficha can be edited from Today (move up / down, remove) before or during a training;
      the Routines tab is split into **Routines | Gym**, routines are cards with a menu
      (edit, move, duplicate, delete) and the routine editor saves every change at once.
- [x] **Phase 9: Set types.** A set is Normal (default), Warm-up, Drop or Failure. Warm-up sets
      never count for records, progression, the top-weight chart, volume or "sets done" ticks.
      Logging stays as quick as today: no extra tap, the type only changes when you ask.
      Needs a Room migration (`workout_sets.type`, default NORMAL) with its test, and a
      backup format bump (old backups import as Normal). Controls (decided by the owner): a small
      **Warm-up** chip next to Log on the machine screen (off by default, so the normal path
      is unchanged), and tapping a logged set opens its edit sheet, which also changes the
      type (Normal, Warm-up, Drop, Failure).
- [x] **Phase 10: Warm-up calculator.** On a machine with a working weight, an optional
      suggestion of warm-up sets (for example 50 % x 8, 70 % x 5, 85 % x 3, rounded to the
      machine's step and never below the empty bar or stack). One tap logs them as warm-up
      sets; never forced, can be switched off in Settings. Rules in `:core:model`
      (`WarmupRules`), plain JVM tests. Needs Phase 9.
- [x] **Phase 11: Estimated 1RM.** Estimated one-rep max from each working set (Epley by
      default: weight x (1 + reps / 30); only sets of 1 to 12 reps, warm-ups excluded). Shown
      per machine as a chart metric next to Top weight, as a "best estimated 1RM" card and in
      the records list. No schema change. Rules in `:core:model` (`OneRepMaxRules`).
- [x] **Phase 12: Statistics.** (12a: `StatsRules` in `:core:model` and `StatsRepository` in `:core:data`; 12b: the Stats page in the Progress tab, a Machines | Stats switch, a period picker and eight cards) A Stats section in the Progress tab with a period picker (4
      weeks, 3 months, 1 year, all) beyond the single-machine chart. Charts in Compose Canvas,
      no chart library; every number computed in `:core:model` (`StatsRules`) and unit tested.
      First list (the owner will add more):
      volume per week and per muscle group; hard sets per muscle group per week (balance);
      days since each muscle group was trained; training frequency, best week and consistency
      against the weekly goal; strength trend (estimated 1RM change over 4 / 12 weeks) per
      machine and overall; records timeline and records per month; plateau detection (no
      progress for N sessions) tied to the progression suggestion; rep-range distribution;
      average session length and time between sets; cardio weekly minutes, calories,
      distance and pace; body weight against strength once a body weight log exists.
- [x] **Phase 13: Same as last time.** The owner's priority: it keeps the app
      usable on tired days. One tap on the Today card ("Same as last time") logs the whole
      routine exactly as the last session of that routine: every machine, the same number of
      sets, weights and reps (cardio: the same minutes, calories and distance). Machines without
      a last time are skipped; machines skipped last time stay skipped. It creates or fills the
      open session, shows one Undo snackbar for the whole thing, and everything can still be
      fixed afterwards (Today or Calendar). The same action is offered when logging a forgotten
      day from the Calendar. Today there is only **Same again** per machine and per set. Rules in
      `:core:model` (`RepeatSessionRules`, plain JVM tests); no schema change; a repeated
      session is written to Health Connect like any other. A second button applies the progression
      suggestions ("Same, with suggested weights"); both are on the Today routine card and in the
      Calendar's empty session editor.
- [x] **Phase 14: Daily energy (basal metabolism).** The owner wants to know how many calories to
      eat on each day. The app **does not track food or calories eaten** (another app does):
      it only shows an estimate of the day's need. Proposal:
      * Settings gets a **Your body** card: sex, birth year, height and weight (the weight
        later comes from the body weight log), a goal adjustment (maintain by default, or a
        small surplus or deficit in %), and either the computed basal metabolic rate or a value the owner types
        in ("I know my BMR", for example from a smart scale or watch).
      * Basal rate by Mifflin-St Jeor: 10 x kg + 6.25 x cm - 5 x age + 5 (men) or - 161 (women).
      * The day's need: basal rate x an everyday activity factor, plus an estimate of the
        training burn when the day has a session (cardio calories logged, otherwise a MET
        estimate from duration and body weight), plus the goal adjustment.
      * Shown as one quiet line on Today ("About 2,450 kcal today; rest day about 2,150") and in
        the Calendar day detail; it can be hidden in Settings. Never on the logging path.
      * Everything stays on the phone; it is an estimate, worded as one, and not medical advice.
      Rules in `:core:model` (`EnergyRules`), plain JVM tests. Needs the body weight log from
      the Extras (moved up).
- [x] **Phase 15: Training days for rotation.** In "in turn" mode the owner picks the weekdays
      they train (Routines tab). Routines rotate on those days only; a missed routine stays next.
      On a rest day the screen shows **"Next training: Thursday, Routine B"**, and fixed-weekday
      mode shows the same line. The days are stored in the plan (Room v3) and in the backup.
- [x] **Phases 16 and 16b: Plan ahead.** The Calendar takes one or more planned routines per
      day (several per day allowed); a planned routine beats the schedule for that date. Today
      follows the day: it refreshes at midnight, and a routine picked the day before does not
      stick. Room v4 and v5 (one row per date and routine), backup format 4.
- [x] **Phase 17: Exercise library.** 753 exercises from the public-domain free-exercise-db
      (Unlicense), with Portuguese names, English instructions and filters by muscle group,
      equipment and level. Library machines show **How to do it**. No pictures are copied. The
      routine can be updated after a training in one tap, with undo. Room v6 (`libraryId`),
      backup format 5. The source is credited in the README; LibreFit was evaluated
      (`docs/librefit-evaluation.md`) and nothing was copied from it.
- [x] **Phases 18 and 19: UX passes.** One chip style; a Today header with the date; the machine
      screen redesigned (fixed input panel, a table of sets with the previous values, big numbers,
      steppers that repeat when held, with haptics); Settings in sections; a training summary
      sheet after **Done**, with a share picture made on the phone; calendar routine colours and
      a ring on today; a "muscle groups this week" card in Stats.
- [x] **Rest timer ends on time.** With the screen off, the end is an alarm-clock alarm, so it
      is not held back by Doze. 30 s is one of the options (30 to 180 s).
      The end alert is its own loud notification channel (`rest_over`), the receiver stays open until
      the beep finished, the buzz uses alarm attributes, and Settings has a 15 s test plus a shortcut to
      the app's battery settings.
- [ ] **Extras (later).** Home-screen widget (opens the next routine), photo of a machine's
      setup, reading heart rate from Health Connect, Wear OS tile.

### Consolidation (after the app review, November 2026)

No new features until this list is done: consolidation, fixes and reorganisation only. Each step
follows the usual process (contract, agents per module, tests by a separate agent, translations,
CI green, screenshots looked at).

- [x] **C0: Statistics phase closed.** Trend per exercise, trends summary, weekly sets per
      muscle, training load, patterns, cardio efficiency, smoothed measurements, waist to hip
      ratio. CI green, screenshots checked.
- [x] **C1: Fewer CI rounds.** `tools/precheck/precheck.sh`: compiles and runs the
      `:core:model` tests without Gradle (`:core:data` needs Room and Android, so CI only)
      and a checker for the mistakes CI kept catching
      (non-existent test imports, JUnit `assertNotNull` used as a value, dots or slashes in test
      names, composables inside non-inline lambdas). Lessons section in CLAUDE.md.
- [x] **C2: No empty sessions.** Find what creates a session without sets and fix it (a session
      exists from its first set). Owner's decision: existing empty sessions are deleted once.
- [x] **C3: Honest statistics.** "Exploratory" label and a one-line "how to read" on patterns,
      training load and estimated 1RM; patterns need at least 5 sessions per bucket and a
      multiple-comparison correction, otherwise "no clear pattern"; training load renamed
      "recent vs usual load", monotony and strain removed; 10-20 sets shown as a general
      guideline, not a goal.
- [x] **C4: Loose ends.** The "Best -" seen in a detail screenshot; "machine" left in English texts.
- [x] **C5: Strength by distance or time.** Exercise kinds weight + distance, weight + time and
      time only (carries, plank, sled), with their steppers and progress metrics. Changing an
      exercise's kind keeps its history: owner's Farmer's Walk sets (1 rep each) become 30 s
      each with the same load. Owner's Back extension becomes weight + reps.
- [x] **C6: Evolução reorganised.** A mock-up with the owner's data is approved first. At the
      top at most three findings chosen by rules in `:core:model` (plateau, muscle with few
      sets, recent record, drop in frequency), each opening its detail; the rest in sections;
      technical cards in an "Analysis" level.
- [x] **C7: Play Store page.** New screenshots (8 per language) from the final screens and
      the listing texts revised; the owner uploads them in the Play Console.
- [x] **C8: shorter Evolução screens.** Analysis shows one section at a time (chips: Highlights,
      Strength, Muscles, Habit, Body; a finding opens its section); the Muscles card hides rows that
      would read 0.0 behind "Show all 14 muscles"; the exercise detail lists the last 5 sessions in
      one card with "Show all N sessions".
- [x] **C9: honest energy + history.** Training burn counts only the extra over the 1.2 x BMR day
      (strength MET 4 - 1; cardio minus resting kcal for its minutes). Evolução > Habit gets "Daily
      energy": 7- and 28-day averages, daily bars, the average burn of training days; each day uses the
      weight logged by then. CI also sends every green build to Google Play internal testing.
- [x] **C10: cardio in a routine is done with one entry.** Its stored sets target is ignored: Today marks
      it done, a cardio-only routine finishes by itself, the exercise screen shows no "Set 2 of 3" or target.
- [x] **C11: body map with five shades.** Sets a week: under 2, 2 to 3, 4 to 5, 6 to 9, 10 or more, from light to deep.
- [x] **C12: rest alarm rings with the screen off.** SCHEDULE_EXACT_ALARM, inexact fallback, Settings warns when exact alarms are off or the app is background-restricted.
- [x] **C13: Android Lint in CI.** Errors fail the build; the report is printed in the CI log.
- [x] **C14: device smoke tests.** A separate workflow runs the real app on an emulator: it opens, and the rest
      alarm rings with the app in the background and with the screen off.
- [x] **C15: BoraButton wraps its content.** Callers ask for full width; a button next to text leaves it room.
      Accessibility checks on one main screen per feature.
- [x] **C16: PLAN.md matches the app.** Data (Room v13, backup format 13), look (Monolito), rest timer permission.

### Features approved after the quality phase (December 2026)

- [x] **F1: log from the rest notification.** "Same again" on the rest notification logs the set without opening
      the app (owner approved; it removes taps from the logging path).
- [x] **F2: automatic backup.** A weekly backup file in a folder the owner picks; the backup also carries the body
      profile and the body weight log (today they live only in DataStore and are not in the backup).
- [x] **F3: fatigue alert.** A finding in Evolução when performance drops in several exercises in the same week.
- [x] **F4: body composition and protein.** Body fat and lean mass from neck, waist (and hips) and height (US Navy
      formula); a daily protein target from lean mass next to the energy estimate.
- [x] **F5: unlikely measurements.** Saving a measurement or weight far from the previous one asks to confirm.
- [x] **F6: training burn per day.** Tapping a day in Calendar shows that day's training calories, gross and
      above rest, split into strength and cardio, above the daily estimate.

### Performance and code organization (December 2026)

- [x] **P1: profile installer.** Installs the Compose libraries' baseline profiles, also for the GitHub APK.
- [x] **P2: no full-history scans when repeating a training.** One query finds the routine's previous session.
- [x] **P3: app baseline profile.** Test-only `:baselineprofile` module (the one module outside `:core`/`:feature`,
      owner's OK); a weekly workflow generates the profile on an emulator and commits it when it changed.
- [x] **O1: large screen files split.** Today, exercise, Calendar and Settings screens in files under ~400 lines.
- [x] **O2: detekt in CI.** detekt 2.0 on every module; findings already in the code are in a baseline.

### Monolito look (December 2026)

- [x] **M1: Monolito theme.** Always dark, yellow accent (#FEC204; first lime #D4FF3A), Space Grotesk numbers and headings, Inter text;
      components, window, system bars and widget follow it. The light Sunny look is retired.
- [x] **M2: screens in the Monolito language.** Today, exercise, Calendar, Progress, Routines, Settings, setup and
      the update banner: big numbers, dividers instead of cards, one accent action per screen.
- [x] **F2: routine sheet and one place for sets per muscle group.** Tapping a routine opens its sheet: Sheet tab
      (exercises, target, last sets, planned sets per group) and History tab (each finished session of it, records
      highlighted, tap opens the session). Progress: a "Sets per muscle group" card first in Overview (this week /
      4 weeks, 10 to 20 band); Analysis consolidated to Muscles, Strength, Habit, Body, Highlights without the
      duplicated cards (hard sets, muscle tiles, strength trend list, habit summary, session length).
- [x] **F3: Progress in four tabs, logging in front.** One level, period on every tab: Summary (a highlighted
      "Your body" card with + Weight / + Measurement, what matters now, frequency, habit, cardio, patterns,
      workload), Muscles (sets per group with days since, bars or map, weekly volume, balance), Strength (records,
      rising and stalled, all exercises, trend, rep ranges, estimates folded) and Body (weight card with Log
      weight, a tile per measurement with its own +, proportions, estimates folded). Weight logging moved here
      from Settings; calf added. Every log path runs the unlikely-value check. The Analysis level is gone.

## Settled questions

- **Language**: English by default, Baianês as an option.
- **Look**: Monolito, always dark (owner's choice, December 2026): yellow accent (the icon's), warnings orange, Space Grotesk + Inter, no in-app personality. (Earlier: ChoreMe's Soft cards and green, then the light Sunny look.)
- **Routines**: the owner trains A / B / C in turn, four days a week; "in turn" is the
  default, "fixed weekdays" is there for others.
- **Weights**: kg, as shown on the machines.
- **Cardio**: done (Phase 7), time and/or calories, distance if wanted.
- **Health Connect**: yes, optional, write-only, done (Phase 8).
- **Supersets**: not planned (owner's decision). Each machine is logged on its own.
- **Set types**: yes, kept simple: Normal by default, the others only when asked (Phase 9); controls decided: a Warm-up chip next to Log and the type in the set's edit sheet.
- **Same as last time**: yes, one tap for the whole routine (Phase 13), the owner's top priority.
- **Food and calories eaten**: not planned, another app does it. The app only estimates the day's energy need (Phase 14).
- **Warm-up calculator and estimated 1RM**: yes (Phases 10 and 11).
- **More statistics**: yes, beyond the progress plots (Phase 12); the owner keeps adding ideas to that list.
- **Training days**: the owner picks the weekdays they train; the rotation counts only those (Phase 15).
- **Exercise library**: names, instructions and filters from free-exercise-db (Unlicense); no pictures copied. LibreFit was evaluated and nothing was copied from it (`docs/librefit-evaluation.md`).

## Open questions

- Phase 12: the owner keeps adding statistics ideas to the list; the suggested list stands for now.
- Phase 14: which activity factor to use for an ordinary day (proposal: 1.2, sedentary, since the
  training burn is added separately), and whether the goal adjustment (surplus or deficit) is wanted.

Order: 13, 9, 11, 10, 12, 14, 15, 16, 17, 18 and 19 are all done.
