# Mind Tracker — Comprehensive Project Context & Developer Reference

Welcome to **Mind Tracker** (`com.octosync.mindtracker`). This document provides a complete, authoritative context overview of the codebase architecture, technology stack, data models, key workflows, build configurations, and development guidelines for AI assistants and human developers.

---

## 1. Project Specifications

| Attribute | Specification / Value |
| :--- | :--- |
| **Application Name** | Mind Tracker |
| **Package Name** | `com.octosync.mindtracker` |
| **Version Name** | `1.0.3` (Version Code: `4`) |
| **Primary Language** | Java 11 (Source & Target Compatibility) |
| **Min SDK** | API 24 (Android 7.0 Nougat) |
| **Target SDK** | API 36 (Android 16) |
| **Compile SDK** | API 36 (Android 16) |
| **Build System** | Gradle 9.0 (Gradle Wrapper) |
| **Android Gradle Plugin** | 8.10.1 |
| **Dependency Management** | Centralized Version Catalog ([libs.versions.toml](file:///home/mafuz/Development/Android/mind-tracker/gradle/libs.versions.toml)) |

---

## 2. Tech Stack & UI/UX Design System

- **UI Framework**: Native Android XML Views with Material Components 3 (`com.google.android.material:material:1.13.0`).
- **Design Aesthetic**: Premium Midnight Wellness Dark Theme inspired by top-tier mindfulness apps (`#0B0E14` app background, `#1C222E` card surfaces, `#2A3342` subtle borders, `#4EBA88` sage green accents, and `#8A7CDB` lavender highlights).
- **Navigation & Layouts**: `ViewPager` ([MainPagerAdapter.java](file:///home/mafuz/Development/Android/mind-tracker/app/src/main/java/com/octosync/mindtracker/MainPagerAdapter.java)), `TabLayout`, `CoordinatorLayout`, `NestedScrollView`, `ConstraintLayout`, `RecyclerView`, `ChipGroup` / `Chip`.
- **Data Visualization**: `MPAndroidChart` (`com.github.PhilJay:MPAndroidChart:v3.1.0`) for interactive `PieChart` (weekly distribution) and `BarChart` (monthly overview).
- **Architecture**: MVVM Architecture (`androidx.lifecycle:lifecycle-viewmodel` & `lifecycle-livedata`) with Repository pattern.
- **Data Persistence**: **Room Database** (`androidx.room:room-runtime:2.6.1`) with SQLite ORM entities (`MoodEntity`), DAOs (`MoodDao`), and automatic migration from legacy `SharedPreferences`.
- **Background Operations**: `androidx.work:work-runtime:2.10.0` (`WorkManager`) for customizable daily mood logging reminder notifications.
- **Biometric Security**: `androidx.biometric:biometric:1.1.0` (`BiometricPrompt`) for Fingerprint / Face Unlock / PIN App Lock.
- **Widgets**: Native Android App Widget ([MoodWidget.java](file:///home/mafuz/Development/Android/mind-tracker/app/src/main/java/com/octosync/mindtracker/MoodWidget.java)).

---

## 3. Directory & File Structure

```
mind-tracker/
├── app/
│   ├── build.gradle                                     # Module-level build script (SDKs, R8, resConfigs)
│   ├── proguard-rules.pro                               # R8/ProGuard rules (MPAndroidChart & AndroidX keeps)
│   └── src/
│       └── main/
│           ├── AndroidManifest.xml                      # App Manifest (Activities, Receivers, Permissions)
│           ├── java/com/octosync/mindtracker/
│           │   ├── MainActivity.java                    # Host Activity (Toolbar, ViewPager, Biometrics, Export, Settings)
│           │   ├── MainPagerAdapter.java                # ViewPager FragmentPagerAdapter (3 tabs)
│           │   ├── MoodFragment.java                    # Tab 1: Today's Check-in, Intensity Slider, Tags & Quotes
│           │   ├── InsightsFragment.java                # Tab 2: Streak calculation, total entries & correlation insights
│           │   ├── StatsFragment.java                   # Tab 3: Weekly PieChart & Monthly BarChart analytics
│           │   ├── MoodButton.java                      # Custom animated MaterialButton subclass for mood selection
│           │   ├── MoodReminderWorker.java              # WorkManager Worker for daily reminder notifications
│           │   ├── MoodWidget.java                      # AppWidgetProvider for home screen widget
│           │   ├── data/
│           │   │   ├── MoodEntity.java                  # Room Entity for mood records
│           │   │   ├── MoodDao.java                     # Room Data Access Object
│           │   │   ├── AppDatabase.java                 # Room Database instance & SharedPreferences migration
│           │   │   └── MoodRepository.java              # Data repository wrapping Room operations
│           │   └── viewmodel/
│           │       └── MoodViewModel.java               # AndroidViewModel exposing LiveData streams to UI
│           └── res/
│               ├── layout/
│               │   ├── activity_main.xml                # Main layout (CoordinatorLayout + AppBarLayout + ViewPager)
│               │   ├── fragment_mood.xml                # Redesigned Midnight Wellness Home Screen layout
│               │   ├── fragment_insights.xml            # Insights & history list layout
│               │   ├── fragment_stats.xml               # Analytics charts layout (PieChart + BarChart)
│               │   ├── item_mood_history.xml            # History RecyclerView list item
│               │   └── mood_widget.xml                  # App Widget layout
│               ├── values/                              # Colors, dimens, strings, themes
│               └── xml/                                 # Widget info, backup rules, data extraction rules
├── gradle/
│   └── libs.versions.toml                               # Dependency catalog
├── build.gradle                                         # Root Gradle build file
├── settings.gradle                                      # Gradle repositories & project settings
└── CONTEXT.md                                           # Primary AI context & project documentation
```

---

## 4. Key Components & Architecture

### A. Redesigned Home Page Check-In ([MoodFragment.java](file:///home/mafuz/Development/Android/mind-tracker/app/src/main/java/com/octosync/mindtracker/MoodFragment.java))
- **Design Aesthetic**: Midnight dark theme (`#0B0E14`), elevated surface cards (`#1C222E`), sage green highlights (`#4EBA88`), and lavender badges.
- **Core Elements**:
  - Greeting header with live date badge.
  - Mood Selector Card (5 expressive emotions: Good, Neutral, Low, Anxious, Tired).
  - Emotional Intensity Slider Card (Levels 1–10 with live badge).
  - Influencing Factors Tag Selector (`ChipGroup`).
  - Private End-to-End Encrypted Note field.
  - Save Check-in CTA button and micro-affirmation quote card.

### B. MVVM & Room Data Layer
- **[MoodEntity.java](file:///home/mafuz/Development/Android/mind-tracker/app/src/main/java/com/octosync/mindtracker/data/MoodEntity.java)**: SQLite table `mood_entries` storing `id`, `timestamp`, `dateKey`, `mood`, `intensity`, `tags`, and `note`.
- **[MoodDao.java](file:///home/mafuz/Development/Android/mind-tracker/app/src/main/java/com/octosync/mindtracker/data/MoodDao.java)**: Provides reactive `LiveData` queries and synchronous lookup methods.
- **[AppDatabase.java](file:///home/mafuz/Development/Android/mind-tracker/app/src/main/java/com/octosync/mindtracker/data/AppDatabase.java)**: Singleton Room database with automated one-time migration from legacy `SharedPreferences`.
- **[MoodRepository.java](file:///home/mafuz/Development/Android/mind-tracker/app/src/main/java/com/octosync/mindtracker/data/MoodRepository.java)**: Clean repository handling background executor threads for database mutations.
- **[MoodViewModel.java](file:///home/mafuz/Development/Android/mind-tracker/app/src/main/java/com/octosync/mindtracker/viewmodel/MoodViewModel.java)**: Lifecycle-aware ViewModel exposing observable `LiveData<List<MoodEntity>>` streams to fragments.

---

## 5. Development & AI Guidelines

### A. Java & Code Style
- Target Java 11 compatibility across all classes.
- Use explicit nullability annotations (`@NonNull`, `@Nullable`) on lifecycle methods and parameters.

### B. Build Optimization & Verification

Run these Gradle commands to verify edits and builds:

```bash
# Build Debug APK
./gradlew app:assembleDebug

# Run Unit Tests
./gradlew test
```
