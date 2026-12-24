# Food Diary

A private Android calorie tracker: a calendar-based food diary with photos, AI-estimated
calories and macros (OpenAI API), and motivational progress tracking.

All data stays on the phone. Nothing is uploaded except the photo and description sent to
OpenAI for estimation, and only when an API key is set.

## Features

Five tabs: **Gallery · Training · Calendar (home, the big middle button) · Weight · Progress**.

- **Calendar (home)**: Day / Week / Month / Year views; swipe between periods.
  - Day view: a gradient hero card with activity rings (calories, protein, meals), then the day as one
    **hour-by-hour timeline** of meals and workouts (with a "now" line on today).
  - **Meal** and **Training** buttons add to the selected day. Backfill past days or plan ahead
    ("Planned" meals aren't counted until marked eaten).
  - Days are colored: ⭐ on goal, under maintenance, over maintenance, very low; 💪 marks training days.
- **Meal entry**: photo, description, weight in grams, date and time. **Estimate with AI** fills in name, kcal,
  protein, carbs and fat; or just save and a background job asks the AI when there's internet.
  - **Nutrition follows the weight**: once a meal has a weight and calories, changing the grams rescales
    kcal and macros (hummus 200 g → 100 g halves everything). Typing a macro by hand makes that the new base.
  - **📋 Duplicate** (on any saved meal) opens a copy with the same description, nutrition and photo (one shared file),
    set to now: change the time, or turn on Planned for a future meal.
  - **⭐ Save to menu / 📋 From my menu**: save foods she eats often (with the meal's photo), then add one
    from a full-screen, searchable menu. Everything stays editable; if she already typed a weight, the item
    is scaled to it.
  - **➕ Ate something else with it?**: add another menu item, or describe the extra ("hot chocolate") and
    let AI estimate just that part or type its kcal. Calories, macros and grams add up.
  - **"Had this before?"**: while typing a new meal, matching menu items and past meals are suggested
    and fill everything in with one tap.
- **Gallery**: every food photo with kcal and macros printed on it; **Snap a meal** opens the camera.
- **Training**: workout type (chips or her own), date/time, duration, **calories burned from her watch**,
  optional photo, notes. The tab shows this week's burn, training days, totals and the workout list.
  Workout calories are added to that day's budget (Settings switch "Eat back workout calories", on by default).
- **Weight**: weigh-ins with a tap stepper, a goal weight with a progress ring, a journey chart
  (scale vs. what the calories predict vs. goal), a scale-vs-calories insight, and history with changes.
- **Progress**: fat burned, streaks, workouts, a 14-day deficit chart, week/month summaries and badges
  (confetti when one unlocks).
- **AI usage & cost** (Settings): this month's spend computed from the exact token counts OpenAI returns,
  cost per meal, last month and all-time, and a **monthly spending limit**: once reached, AI estimates
  pause until next month. Prices are built in per model (list prices, may change) and can be edited.
- **Notifications**: every ½ kg of fat burned, every kg down on the scale, goal weight reached, goal streaks,
  a morning summary of yesterday, an evening log reminder, and a weekly weigh-in nudge.
- **Backup / Restore** of meals, workouts, photos, weigh-ins, menu and goal weight to a single `.zip` (Settings).

### Rules that keep it healthy

- 1 kg of fat = **7,700 kcal** (a constant, `KCAL_PER_KG`).
- Only *finished* days where every eaten meal has calories count toward progress, so a half-logged day
  never triggers a false celebration.
- A finished day under **1,200 kcal** (`MIN_HEALTHY_KCAL`) is shown as "Very low". It is never a goal day
  and breaks streaks (judged on food eaten, regardless of workouts).
- With workouts counted, a day's budget = target + calories burned, and deficit = maintenance + burned − eaten.
  So maintenance should be her **non-exercise** level, or the workouts are counted twice. The game rewards consistency, not starving.

## Setup on her phone (Samsung S22+)

1. Send her `releases/FoodDiary-<version>.apk` (WhatsApp as a *document*, Google Drive, or email).
2. She taps it. Android asks to allow installs from that app (WhatsApp, Files…): allow it.
3. **Turn the permission back off**: Settings → Apps → (WhatsApp, Files, Chrome or whichever app she installed
   from) → *Install unknown apps* → off. She can switch it on again for a moment when installing an update.
4. Open the app, allow notifications.
5. **Settings → AI**: paste an OpenAI API key.
   - A ChatGPT Plus or Pro subscription does **not** include API access. Create a key at
     <https://platform.openai.com/api-keys> and add a few dollars of credit under Billing.
     A small vision model costs roughly a cent or less per photo. Set a monthly limit under
     **Settings → AI usage & cost**.
6. **Settings → Goals**: set maintenance calories (there's a calculator) and the daily deficit goal.

The API key is stored in its own file (`secrets.xml`) that is excluded from Android device backups,
so after moving to a new phone she pastes it again.

## Updating her app (keeps all her data)

```bash
# make changes, commit them, then:
./release.sh            # 1.0.0 -> 1.0.1, builds releases/FoodDiary-1.0.1.apk, commits + tags
git push --follow-tags
```

Send her the new APK and she taps it. Android installs it over the old one and **keeps her data**,
as long as:

- the **applicationId** stays `com.shmallo.fooddiary`
- it's signed with the **same release key**
- the **versionCode** goes up (release.sh does this)

Never tell her to uninstall first: uninstalling deletes the data.

### The signing key: back it up!

The release key lives outside the repo, in `~/FoodDiary-signing/` (`fooddiary-release.jks` +
`keystore.properties`), symlinked into the project as `keystore.properties`. It is git-ignored on
purpose. **If you lose it, you can never ship an update to her installed app again**; she would
have to back up, uninstall, install the new app, and restore. Copy that folder to a password
manager or a private cloud folder.

### Photos are shared

A duplicated meal, a menu item and a meal picked from the menu all point to the **same** photo file
(no copies). `Photos.release()` deletes a file only when no meal, workout or menu item uses it any more,
so never delete a photo file directly.

### Changing the database

If you change `Meal`, `WeightEntry` or `Training` (add a column etc.), bump the `version` in `AppDatabase` and add
a Room `Migration` (see `MIGRATION_1_2` for weights in 1.1.0, `MIGRATION_2_3` for trainings in 1.2.0, `MIGRATION_3_4` + `MIGRATION_4_5` for the menu and its photos in 1.3). Never use `fallbackToDestructiveMigration()`: it would wipe her diary. Schemas are
exported to `app/schemas/` so migrations can be tested.

## Development

Needs JDK 17 + Android SDK (installed via Homebrew: `openjdk@17`, `android-commandlinetools`).

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@17
export ANDROID_HOME=/opt/homebrew/share/android-commandlinetools

# start the QA emulator (Android 15, phone-sized)
$ANDROID_HOME/emulator/emulator -avd S22_test &

# build + install the debug app (separate app "com.shmallo.fooddiary.debug", can sit next to release)
./gradlew installDebug

# or install the exact release APK she gets
./gradlew assembleRelease && $ANDROID_HOME/platform-tools/adb install -r app/build/outputs/apk/release/app-release.apk
```

Stack: Kotlin, Jetpack Compose (Material 3, custom brand theme, Nunito font), Room, WorkManager, OkHttp, Coil.
The Nunito font is under the SIL Open Font License (`licenses/Nunito-OFL.txt`).

```
app/src/main/java/com/shmallo/fooddiary/
  data/       Meal, WeightEntry, Training entities, Room DB, settings
  ai/         OpenAI client (Chat Completions with image input, JSON output); AiUsage = cost + monthly limit
  stats/      daily totals, budget, deficit, streaks; Game.kt = badges, weight stats
  notify/     notifications + background workers (AI analysis, morning/evening)
  backup/     zip export/import
  ui/         UiKit (cards, rings, confetti...), calendar (day timeline/week/month/year), meal editor,
              gallery, training, weight, progress, settings
```
