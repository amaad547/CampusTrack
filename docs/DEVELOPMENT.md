# Development Plan — CampusTrack

**Status:** Phases 0–8 and post-Phase-8 feature enhancements complete — 55/55 unit tests & debug build passing  
**Developer:** Amaad Hussain  
**Rule:** Complete and verify one phase before beginning the next.

## Working agreement

For every phase, the AI coding agent must:
1. Inspect the current project before editing.
2. State the intended files and changes.
3. Implement only the requested phase.
4. Build the project.
5. Fix compilation errors caused by its changes.
6. Run relevant tests.
7. Summarize files changed, tests run, results, and known limitations.
8. Update this document accurately.
9. Stop and wait for approval before the next phase.

Never report a test as passed unless it was actually run.

## Phase 0 — Project initialization

**Status:** Complete — verified by subsequent builds

Tasks:
- [x] Create Android Studio Java project.
- [x] Set package name to `com.campustrack.app`.
- [x] Configure minimum SDK 26.
- [x] Use a current stable compile/target SDK supported by the installed Android Studio and compatible dependencies (`compileSdk`/`targetSdk` 37 preserved).
- [x] Enable ViewBinding.
- [x] Add compatible AndroidX, Material, Lifecycle (`2.11.1`), Room (`2.8.5` runtime + annotationProcessor), and Play services Location (`21.4.0`) dependencies; replaced `activity-ktx` with Java-compatible `activity` (`1.13.0`).
- [x] Set `android:allowBackup="false"` in `AndroidManifest.xml`.
- [x] Configure light and dark theme infrastructure (`values/colors.xml`, `values-night/colors.xml`, `values/themes.xml`, `values-night/themes.xml`).
- [x] Add minimal `CampusTrackApplication.java` and keep `MainActivity.java` minimal with ViewBinding.
- [x] Prepare initial MVVM package directories (`data/local`, `data/repository`, `data/preferences`, `domain/model`, `domain/usecase`, `location`, `notification`, `ui`, `utils`) with no empty placeholder classes.
- [x] Add README and documentation files.

Acceptance:
- [x] Gradle sync and debug build succeed (originally blocked by `gradle-9.6.0-bin.zip` download timeout; resolved once Gradle 9.6.0 was available).
- [x] No GPS logic was included in Phase 0.

## Phase 1 — UI foundation

**Status:** Complete — build verified (device screenshot review pending manual QA)

Tasks:
- [x] Implement bottom navigation (Home, History, Subjects, Analytics, Settings).
- [x] Build Home Dashboard, History, Subjects, Analytics, and Settings screens using Java + XML + ViewBinding.
- [x] Create reusable cards, filter chips, status badges, list items, and custom `MonthlyTrendBarView`.
- [x] Implement Light, Dark, and Follow System themes persisted via `ThemePreferences` and applied in `CampusTrackApplication`.
- [x] Separate sample preview data in `ui/common/SamplePreviewData.java` with visible preview notices.
- [x] Ensure smooth fade navigation transitions and dynamic status/navigation bar icon appearance.

Acceptance:
- [x] All five sections built and compiled cleanly.
- [x] Theme selection persists via `SharedPreferences`.
- [x] No hardcoded UI colors in layouts/Java (refined further in post-Phase-8 theme pass).
- [ ] Real-device screenshot inspection across screen sizes pending manual QA.

## Phase 2 — Local database

**Status:** Complete — build & unit tests passing (instrumented test execution pending device/emulator)

Tasks:
- [x] Add Room entities (`CampusLocationEntity`, `CampusSessionEntity`, `SubjectEntity`, `TimetableEntryEntity`, `SubjectAttendanceEntity`) with foreign keys and unique indexes.
- [x] Add Room DAOs (`CampusLocationDao`, `CampusSessionDao`, `SubjectDao`, `TimetableDao`, `SubjectAttendanceDao`).
- [x] Add `AppDatabase` with `exportSchema = true`, `room.schemaLocation` configured in Gradle, type converters, and explicit migrations (no destructive migrations).
- [x] Add `CampusRepository` and `SubjectRepository` with atomic transactions and duplicate occurrence prevention.
- [x] Connect Subjects and History screens to Room via `SubjectsViewModel` and `HistoryViewModel` with graceful empty states and real Add Subject persistence (no fake records inserted).
- [x] Implement pure-Java `AttendanceCalculator` and add unit tests (`AttendanceCalculatorTest`) plus Room instrumented tests (`AppDatabaseTest`).

Acceptance:
- [x] Calculations pass unit tests.
- [x] Duplicate class occurrence prevented by unique index + `OnConflictStrategy.ABORT`.
- [ ] `AppDatabaseTest` instrumented execution pending connected device/emulator.

## Phase 3 — Campus location setup and geofence

**Status:** Complete — build & unit tests passing (real-device geofence testing pending)

Tasks:
- [x] Build `CampusSetupActivity` with campus name, coordinates input, and radius slider (50 m–1000 m UI, validated 50 m–2000 m).
- [x] Add custom `GeofencePreviewView` (no Google Maps SDK or API key required).
- [x] Support one-shot current location via Fused Location Provider (no continuous GPS polling).
- [x] Implement progressive permission rationale & handling (`ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION`, separate `ACCESS_BACKGROUND_LOCATION` on Android 10+).
- [x] Implement `GeofenceManager`, `GeofenceReceiver` (using `goAsync()` + duplicate/out-of-order handling), and `BootReceiver` (re-registration after reboot/update).
- [x] Persist tracking on/off, campus status (`UNKNOWN`/`INSIDE`/`OUTSIDE`), and registration errors in `GeofencePreferences`.
- [x] Add `LocationValidator` and `LocationValidatorTest`.

Acceptance:
- [x] Build & `LocationValidatorTest` pass.
- [ ] Real-device permission, geofence registration, and reboot testing pending manual QA.

## Phase 4 — Campus session engine

**Status:** Complete — build & unit tests passing

Tasks:
- [x] Implement pure-Java `CampusSessionEngine` handling duplicate ENTER, duplicate EXIT within 5-minute window, out-of-order EXIT, unmatched EXIT (`NEEDS_REVIEW` + `null` duration), stale active detection, and honest daily summaries.
- [x] Refactor `GeofenceReceiver` to delegate all transitions to `CampusSessionEngine` inside atomic Room transactions.
- [x] Add privacy-conscious `CampusNotificationHelper`, `NotificationPreferences`, and `POST_NOTIFICATIONS` permission; wire Settings notification switches.
- [x] Connect `HomeFragment` to live Room `LiveData` via `DashboardViewModel`.
- [x] Add manual session inspect/edit/delete dialog in `HistoryFragment` preserving original event sources and setting `manuallyEdited = true`.
- [x] Add `CampusSessionEngineTest` unit tests.

## Phase 5 — Timetable and subject attendance

**Status:** Complete — build & unit tests passing

Tasks:
- [x] Add weekly timetable management (`TimetableEntryAdapter`, Add Class Period dialog, delete period).
- [x] Display Today's Timetable card in `SubjectsFragment` (reference only, never auto-marks attendance).
- [x] Build `SubjectDetailActivity` showing actual attendance, target projection (classes needed / classes can miss), edit/delete subject actions, and attendance history.
- [x] Record `PRESENT`, `ABSENT`, and `CANCELLED` manually with date picker, period slot (multiple periods per day), and optional notes.
- [x] Enforce duplicate occurrence prevention and allow editing/deleting existing records with `manuallyEdited = true`.
- [x] Keep campus presence strictly separate from subject attendance.
- [x] Extend `AttendanceCalculator` with `calculateClassesCanMiss` and unit tests.

## Phase 6 — Analytics and notifications

**Status:** Complete — build & unit tests passing

Tasks:
- [x] Overall and subject-wise statistics calculated from live Room data (`AnalyticsCalculator`, `AnalyticsViewModel`, `AnalyticsFragment`).
- [x] Subject highlights: highest attendance subject, lowest attendance subject, count below target.
- [x] Monthly attendance trend chart using custom `MonthlyTrendBarView` (excludes `CANCELLED`).
- [x] Monthly campus visit count & average duration (excludes incomplete and `UNKNOWN` sessions).
- [x] Per-category notification toggles with Android 13+ `POST_NOTIFICATIONS` permission request.
- [x] Duplicate low-attendance alert cooldown (24 h per subject).
- [x] Useful empty states across all analytics cards.

## Phase 7 — QA and release

**Status:** Release & debug builds verified at Phase 7 — real-device QA checklist pending manual execution

Tasks:
- [x] Wire Clear Campus History and Clear Attendance Records confirmation dialogs in `SettingsFragment`.
- [x] Audit codebase: zero Kotlin source files, zero `Log.*`/`System.out`/`printStackTrace` calls, no extra third-party dependencies.
- [x] Update `README.md` with features, build/install steps, and privacy notice.
- [x] Verify `testDebugUnitTest`, `assembleDebug`, `lintVitalRelease`, `minifyReleaseWithR8`, and `assembleRelease`.
- [ ] Re-run `assembleRelease` after Phase 8+ feature additions and execute manual real-device QA.

## Phase 8 — Smart automatic subject attendance (Time + Location)

**Status:** Complete — unit tests & debug build passing

Tasks:
- [x] Room `v1 → v2` migration (`MIGRATION_1_2`) adding `subjects.auto_attendance_enabled` (default `0`) and `subject_attendance` audit fields (`marked_timestamp`, `original_source`, `correction_reason`).
- [x] Implement `EventSource.AUTO_GEOFENCE`, `AutoAttendanceEngine` + `AutoAttendanceEngineTest`, `AutoAttendanceEvaluator`, and `AutoAttendanceCheckReceiver`.
- [x] Per-subject opt-in toggle; automatic attendance requires **both** active scheduled class window **and** verified campus geofence presence.
- [x] Distinct badges: `AUTO PRESENT`, `MANUAL PRESENT`, `MANUAL CORRECTION`, `ABSENT`, `CANCELLED`.
- [x] Confirmation dialog on manual correction preserving `original_source` and optional `correction_reason`; automatic checks never overwrite manual edits.
- [x] Auto Attendance notification toggle in Settings.

## Post-Phase-8 Enhancements

All implemented in Java + XML, reusing the existing MVVM + Room architecture:

### Logo Integration & Splash Screen (`680922a`)
- [x] Generated adaptive foreground/background and legacy launcher icons (symbol only, no text).
- [x] Added full-logo `SplashActivity` with subtle `"Developed by Amaad Hussain"` credit.

### First-Time Onboarding & Student Profile (`0b439c3`)
- [x] Room `v2 → v3` migration (`MIGRATION_2_3`) creating singleton `user_profile` table (`UserProfileEntity`, `UserProfileDao`, `id = 1`).
- [x] Added `ProfileValidator` + `ProfileValidatorTest`.
- [x] Added `ProfileSetupActivity` for one-time onboarding (required: Full Name, College Name, Course/Branch, Current Semester; optional: Student ID, Email).
- [x] Added profile viewing/editing and About section with `Developer: Amaad Hussain` and live app version.

### Smart Timetable (`3259dc0`)
- [x] Added `SmartTimetableEngine` + `SmartTimetableEngineTest` (current class detection, free periods, next-class countdown, overlap/duplicate validation).
- [x] Added dedicated Monday–Sunday `TimetableActivity` with optional room numbers, multi-weekday creation, edit/delete, and back navigation.
- [x] Added Today's Classes section on `HomeFragment`.

### Attendance Calendar (`3259dc0`)
- [x] Added `AttendanceCalendarEngine` + `AttendanceCalendarEngineTest` (monthly grid, semantic colors, subject filtering, date details, accurate monthly totals).
- [x] Added dedicated `AttendanceCalendarActivity` with month navigation, subject filter, detail panel, and back navigation.

### Offline Backup & Restore + Phase 2 Audit (`3259dc0`)
- [x] Implemented `BackupManager` + `BackupPreferences` + `BackupChecksumTest` using Android SAF (`ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT`).
- [x] Versioned JSON format (`CampusTrack_Backup_YYYY-MM-DD.json`) covering profile, subjects, timetables, attendance records (with audit fields), campus location, and settings.
- [x] SHA-256 checksum validation, preview before restore, confirmation dialog, and atomic Room transaction (no destructive recreation).
- [x] Phase 2 audit fixes: `10 MB` `MAX_BACKUP_FILE_BYTES` cap in `readAllUtf8`, full entity/enum parsing during `parseAndValidateJson` before preview, and duplicate ID checks across all tables.
- [x] Added `*.jks`, `*.keystore`, and `/app/release/` to `.gitignore`.

### 7-Category Settings Restructuring (`3259dc0`)
- [x] Replaced crowded single-scroll Settings screen with 7 category navigation cards: `Student Profile`, `Appearance`, `Campus Tracking`, `Notifications`, `Backup & Restore`, `Data Management`, `About CampusTrack`.
- [x] Added 7 dedicated subpage fragments with toolbar and system back navigation while keeping Settings selected in bottom navigation.

### Refined Neutral Light & Dark Themes (`3259dc0`)
- [x] Replaced excessive green surfaces with neutral-first palettes across all screens and dialogs (`#F7F9F7`/`#FFFFFF`/`#188348` Light; `#121713`/`#1D2520`/`#55B77B` Dark; `ThemeOverlay.CampusTrack.AlertDialog`).
- [x] Preserved green strictly for primary actions, selected navigation, active switches, progress indicators, and Present indicators.

### Attendance Predictor (`52d557e`)
- [x] Added `AttendancePreferences` (configurable target 1%–100%, default 75%).
- [x] Added `AttendancePredictorEngine` + `AttendancePredictorEngineTest` (individual subject and overall predictions, excluding `CANCELLED`/pending/missing).
- [x] Added `AttendancePredictorActivity` accessible from Analytics and Dashboard.
- [x] Fixed IEEE-754 overshoot in `AttendanceCalculator.calculateClassesNeeded` using `Math.ceil(raw - 1e-9)` (e.g., 80% target exact integer boundary).

## Progress log

| Date | Phase / Commit | Work completed | Build/test result |
|---|---|---|---|
| TBD | Planning | Documentation prepared | Not applicable |
| 2026-12-20 | Phase 0 | Enabled ViewBinding, replaced `activity-ktx` with `activity:1.13.0`, added Lifecycle (`2.11.1`), Room (`2.8.5`), Play Services Location (`21.4.0`), `android:allowBackup="false"`, `CampusTrackApplication`, minimal `MainActivity`, light/dark color resources | Initially blocked by `gradle-9.6.0-bin.zip` timeout; verified once Gradle 9.6.0 became available |
| 2026-12-20 | Phase 1 | Built Java + XML UI with ViewBinding for 5 tabs, bottom navigation, theme persistence, `MonthlyTrendBarView`, `SamplePreviewData` | Initially blocked by Gradle timeout; verified in later builds |
| 2026-12-20 | Phase 2 | Implemented Room `AppDatabase` (`v1`), 5 entities, 5 DAOs, `RoomTypeConverters`, `AttendanceCalculator`, repositories, ViewModels, unit & instrumented tests | Initially blocked by Gradle timeout; verified in later builds |
| 2026-12-20 | Phase 3 | Implemented GPS & geofencing: `LocationValidator`, `GeofencePreferences`, `LocationPermissionHelper`, `GeofenceManager`, `GeofenceReceiver`, `BootReceiver`, `CampusSetupActivity`, `GeofencePreviewView` | Initially blocked by Gradle timeout; verified in later builds |
| 2026-12-20 | Phase 4 | Implemented `CampusSessionEngine`, `CampusNotificationHelper`, `NotificationPreferences`, live `DashboardViewModel`, History edit/delete dialog; fixed `getAdapterPosition()` | **PASS**: `testDebugUnitTest assembleDebug` (`BUILD SUCCESSFUL in 13s`) |
| 2026-12-20 | Phase 5 | Added `calculateClassesCanMiss`, `SubjectDetailActivity`, manual Present/Absent/Cancelled + timetable CRUD | **PASS**: `testDebugUnitTest assembleDebug` (`BUILD SUCCESSFUL in 17s`) |
| 2026-12-20 | Phase 6 | Implemented `AnalyticsCalculator`, `AnalyticsViewModel`, live `AnalyticsFragment`, per-category notifications + 24 h cooldown; fixed positional string specifier | **PASS**: `testDebugUnitTest assembleDebug` (`BUILD SUCCESSFUL in 15s`) |
| 2026-12-20 | Phase 7 | Wired Clear History & Clear Attendance dialogs, code audit, `README.md`, R8 release build | **PASS**: `testDebugUnitTest assembleDebug assembleRelease` (`BUILD SUCCESSFUL in 1m 23s`; `lintVitalRelease` passed) |
| 2026-12-20 | Phase 8 (`2aae382`) | Opt-in Smart Automatic Subject Attendance (Room `v2` `MIGRATION_1_2`), `AutoAttendanceEngine`, evaluator, receiver, audit fields, manual override protection | **PASS**: `testDebugUnitTest assembleDebug` (`BUILD SUCCESSFUL in 22s`) |
| 2026-12-20 | Branding (`680922a`) | Integrated CampusTrack logo, adaptive/legacy launcher icons, full-logo `SplashActivity` | **PASS**: debug build verified |
| 2026-12-20 | Onboarding (`0b439c3`) | First-time `ProfileSetupActivity`, Room `v3` (`MIGRATION_2_3`), `UserProfileEntity`/`Dao`, `ProfileValidator`, About credits (`Amaad Hussain`) | **PASS**: debug build & unit tests verified |
| 2026-12-24 | Major Suite (`3259dc0`) | Smart Timetable, Attendance Calendar, Backup & Restore + Phase 2 audit fixes, 7-Category Settings restructuring, refined Light/Dark themes, `.gitignore` signing key protection | **PASS**: debug build & unit tests verified |
| 2026-12-24 | Predictor (`52d557e`) | Attendance Predictor (`AttendancePredictorEngine`, `AttendancePredictorActivity`, configurable 1%–100% target) & IEEE-754 `Math.ceil` fix | **PASS**: `.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon` (`BUILD SUCCESSFUL in 10s`, **55/55 unit tests passing**) |
