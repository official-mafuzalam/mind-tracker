# Mind Tracker: Project Context & Developer Reference

**Mind Tracker** (`com.octosync.mindtracker`) is a private, offline-first daily mood journal by OctoSync Software.
v2.0 is a full rebuild of the UI layer in Kotlin + Jetpack Compose, prepared for a worldwide Play Store launch.

---

## 1. Specifications

| Attribute | Value |
| :--- | :--- |
| Version | `2.0.0` (versionCode `6`) |
| Language | Kotlin 2.2 (JVM target 11), core library desugaring for `java.time` |
| Min / Target / Compile SDK | 24 / 36 / 36 |
| Build | Gradle 9.0, AGP 8.10.1, KSP, version catalog `gradle/libs.versions.toml` |
| UI | Jetpack Compose + Material 3, single activity, Navigation Compose |
| Data | Room (schema v1, unchanged from 1.x), DataStore Preferences |
| Background | WorkManager (daily reminder), Glance (home screen widget) |
| Monetization | Free + Ads: Google Mobile Ads + UMP consent; banners on Insights and Journal only |
| Languages | en, bn, hi, es, pt (BR), in (Indonesian), ar (RTL). Non-English strings are **drafts and need native review** |

## 2. Architecture

```
com.octosync.mindtracker/
  MindTrackerApp.kt        Application + AppContainer (manual DI); applies theme, schedules reminder
  MainActivity.kt          Single activity (AppCompatActivity: needed for BiometricPrompt + per-app locales)
  MainViewModel.kt         Splash/onboarding decision, widget deep-link mood, lock state
  AppLockManager.kt        Locks on cold start and after >30 s in background (ProcessLifecycleOwner)
  MoodReminderWorker.kt    Daily reminder (class name kept from v1 — already-enqueued work resolves)
  MoodWidget.kt            Glance widget receiver (class name kept from v1 — placed widgets survive)
  data/      MoodEntity, MoodDao (Flow/suspend), AppDatabase (+ legacy SharedPreferences import),
             MoodRepository (writes refresh the widget), SettingsRepository (DataStore, migrates v1 prefs)
  domain/    Mood + Influence enums, Tags, DateKeys (Locale.US), InsightsCalculator (pure, unit-tested)
  notifications/ReminderScheduler   Re-enqueues only when the time changes
  widget/    MoodGlanceWidget (one-tap mood buttons → deep link into Today)
  ads/       AdsManager (UMP → MobileAds init, PG rating cap), AdBanner composable
  ui/        theme/, components/ (MoodPicker, CheckInForm, charts, calendar), navigation/,
             today/, insights/, journal/, settings/, onboarding/, lock/
```

### Compatibility rules (do not break existing users)
- `MoodEntity` columns, order and nullability must stay identical. Room identity hash: `966e610e84b68f70135bea5a2c61cccc`.
  Any schema change → bump the DB version and add a `Migration`. Schemas are exported to `app/schemas/`.
- Stored mood keys stay `Happy / Neutral / Sad / Angry / Tired` (displayed as Good / Okay / Low / Anxious / Tired).
- Date keys are `yyyy_MM_dd`, always formatted with `Locale.US` (`DateKeys`).
- Keep the class names `MoodWidget` and `MoodReminderWorker`, and the unique work name `DailyMoodReminder`.
- One check-in per day: saving today always updates the existing row. v1 duplicates are tolerated (latest per day wins).

### Product rules
- The note field is **not** encrypted. Never claim "encrypted" in UI or store copy until real E2E sync exists.
- No ads on onboarding, check-in, lock or settings, and no interstitials. Consent (UMP) before any ad request.
- The shared summary contains moods only, never notes or tags.
- Keep the "Need help now?" crisis link and the medical disclaimer in Settings.

## 3. Build, test, release

```bash
./gradlew app:assembleDebug          # debug build (AdMob test IDs)
./gradlew app:testDebugUnitTest      # unit tests (InsightsCalculatorTest)
./gradlew app:lintDebug              # must stay at 0 errors
./gradlew app:bundleRelease          # Play Store bundle (R8 + resource shrinking)
```

Release secrets come from `~/.gradle/gradle.properties` or environment variables (never commit them):
`MINDTRACKER_ADMOB_APP_ID`, `MINDTRACKER_ADMOB_BANNER_ID`, `MINDTRACKER_KEYSTORE_FILE`,
`MINDTRACKER_KEYSTORE_PASSWORD`, `MINDTRACKER_KEY_ALIAS`, `MINDTRACKER_KEY_PASSWORD`.
Without them, release builds fall back to AdMob **test** IDs (Gradle prints a warning) and are unsigned.

## 4. Before publishing
- Native-speaker review of every `values-*/strings.xml`.
- Confirm `Links.PRIVACY_POLICY` (ui/AppUtils.kt) points to the live policy page.
- AdMob console: block sensitive ad categories; fill in the Play Data Safety form (ads, local-only journal).
- Play Console: health-app declaration, 13+ content rating, localized store listing and screenshots.
- Optional: add a monochrome layer to the adaptive launcher icon (Android 13 themed icons).
