# Food Diary

A private Android calorie tracker: a calendar-based food diary with photos, AI-estimated
calories and macros (OpenAI API), and motivational progress tracking.

All data stays on the phone. Nothing is uploaded except the photo and description sent to
OpenAI for estimation, and only when an API key is set.

## Features

- **Diary (calendar)**: Day / Week / Month / Year views; swipe between periods. Meals are the events.
  - Day view: a gradient hero card with activity rings (calories, protein, meals) and **daily quests**.
  - Backfill past days, or plan future meals ("Planned" meals aren't counted until marked eaten).
  - Days are colored: ⭐ on goal, under maintenance, over maintenance, very low.
  - **Snap a meal** opens the camera straight away; the pencil adds a meal without a photo.
- **Meal entry**: photo, description, weight in grams, date and time. **Estimate with AI** fills in name, kcal,
  protein, carbs and fat; or just save and a background job asks the AI when there's internet.
- **Gallery**: every food photo with kcal and macros printed on it.
- **Weight**: weigh-ins with a tap stepper, a goal weight with a progress ring, a journey chart
  (scale vs. what the calories predict vs. goal), a scale-vs-calories insight, and history with changes.
- **Trophies**: level and XP, fat burned, streaks, a 14-day deficit chart, and 23 badges with progress rings.
- **Game layer**: XP for logging, photos, quests, fully logged days, goal days, streaks and weigh-ins;
  levels with titles; a "+XP" pop-up; confetti when a level or badge is unlocked.
  All XP is *derived* from the diary (nothing stored), so editing a past day re-scores it fairly.
- **Notifications**: every ½ kg of fat burned, every kg down on the scale, goal weight reached, goal streaks,
  a morning summary of yesterday, an evening log reminder, and a weekly weigh-in nudge.
- **Backup / Restore** of meals, photos, weigh-ins and goal weight to a single `.zip` (Settings).

### Rules that keep it healthy

- 1 kg of fat = **7,700 kcal** (a constant, `KCAL_PER_KG`).
- Only *finished* days where every eaten meal has calories count toward progress, so a half-logged day
  never triggers a false celebration.
- A finished day under **1,200 kcal** (`MIN_HEALTHY_KCAL`) is shown as "Very low". It is never a goal day,
  earns no goal XP, and breaks streaks. The game rewards consistency, not starving.

## Setup on her phone (Samsung S22+)

1. Send her `releases/FoodDiary-<version>.apk` (WhatsApp as a *document*, Google Drive, or email).
2. She taps it. Android asks to allow installs from that app (WhatsApp, Files…): allow it.
3. Open the app, allow notifications.
4. **Settings → AI**: paste an OpenAI API key.
   - A ChatGPT Plus or Pro subscription does **not** include API access. Create a key at
     <https://platform.openai.com/api-keys> and add a few dollars of credit under Billing.
     A small vision model costs roughly a cent or less per photo.
5. **Settings → Goals**: set maintenance calories (there's a calculator) and the daily deficit goal.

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

### Changing the database

If you change `Meal` or `WeightEntry` (add a column etc.), bump the `version` in `AppDatabase` and add
a Room `Migration` (see `MIGRATION_1_2`, which added the weights table in 1.1.0). Never use `fallbackToDestructiveMigration()`: it would wipe her diary. Schemas are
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
  data/       Meal entity, Room DB, settings
  ai/         OpenAI client (Chat Completions with image input, JSON output)
  stats/      daily totals, deficit, streaks; Game.kt = XP, levels, quests, badges
  notify/     notifications + background workers (AI analysis, morning/evening)
  backup/     zip export/import
  ui/         UiKit (cards, rings, confetti...), diary (day/week/month/year), meal editor,
              gallery, weight, trophies, settings
```
