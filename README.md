# Food Diary

A private Android calorie tracker: a calendar-based food diary with photos, AI-estimated
calories and macros (OpenAI API), and motivational progress tracking.

All data stays on the phone. Nothing is uploaded except the photo and description sent to
OpenAI for estimation, and only when an API key is set.

## Features

- **Calendar**: Day, Week, Month and Year views; swipe to move between periods. Meals are the events.
  - Backfill past days, or plan future meals ("Planned" meals aren't counted until marked eaten).
  - Days are colored: on goal, under maintenance, over maintenance.
- **Meal entry**: photo (camera or gallery), description, weight in grams, date and time.
  - **Estimate with AI** fills in name, kcal, protein, carbs and fat.
  - Or just save. If calories are empty, a background job asks the AI when there's internet.
- **Gallery**: every food photo with kcal and macros printed on it.
- **Progress**: fat burned (deficit ÷ 7,700 kcal per kg), streaks, badges, a 14-day deficit chart,
  and week, month and year summaries.
- **Notifications**: every ½ kg of fat burned, goal streaks (3, 7, 14, 21, 30 days and more), a morning
  summary of yesterday, and an evening reminder if nothing was logged.
- **Backup / Restore** to a single `.zip` file (Settings).

Only *finished* days where every eaten meal has calories count toward progress, so a
half-logged day never triggers a false celebration.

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

If you change `Meal` (add a column etc.), bump the `version` in `AppDatabase` and add a Room
`Migration`. Never use `fallbackToDestructiveMigration()`: it would wipe her diary. Schemas are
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

Stack: Kotlin, Jetpack Compose (Material 3, dynamic color), Room, WorkManager, OkHttp, Coil.

```
app/src/main/java/com/shmallo/fooddiary/
  data/       Meal entity, Room DB, settings
  ai/         OpenAI client (Chat Completions with image input, JSON output)
  stats/      daily totals, deficit, streaks, badges
  notify/     notifications + background workers (AI analysis, morning/evening)
  backup/     zip export/import
  ui/         calendar (day/week/month/year), meal editor, gallery, progress, settings
```
