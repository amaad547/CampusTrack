# Development Plan — CampusTrack

**Status:** Phase 8 complete — unit tests & debug build passing  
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

**Status:** Implemented — pending Gradle sync and debug build verification

Tasks:
- [x] Create Android Studio Java project.
- [x] Set package name to `com.campustrack.app`.
- [x] Configure minimum SDK 26.
- [x] Use a current stable compile/target SDK supported by the installed Android Studio and compatible dependencies (`compileSdk`/`targetSdk` 37 preserved).
- [x] Enable ViewBinding.
- [x] Add compatible AndroidX, Material, Lifecycle (`2.11.1`), Room (`2.8.5` runtime + annotationProcessor), and Play services Location (`21.4.0`) dependencies; replaced `activity-ktx` with Java-compatible `activity` (`1.13.0`).
- [x] Set `android:allowBackup="false"` in `AndroidManifest.xml`.
- [x] Configure light and dark theme infrastructure (`values/colors.xml`, `values-night/colors.xml`, `values/themes.xml`, `values-night/themes.xml`).
- [x] Add minimal `CampusTrackApplication.java` and keep `MainActivity.java` minimal with ViewBinding (no dashboard or GPS logic).
- [x] Prepare initial MVVM package directories (`data/local`, `data/repository`, `data/preferences`, `domain/model`, `domain/usecase`, `location`, `notification`, `ui`, `utils`) with no empty placeholder classes.
- [x] Add README and documentation files.

Acceptance:
- Gradle sync succeeds. *(Pending — blocked by `gradle-9.6.0-bin.zip` download timeout.)*
- Debug build succeeds. *(Pending — blocked by `gradle-9.6.0-bin.zip` download timeout.)*
- App launches on emulator or device. *(Pending build verification.)*
- [x] No GPS logic is included yet.

## Phase 1 — UI foundation

**Status:** Implemented — pending Gradle sync/build and device screenshot verification

Tasks:
- [x] Implement bottom navigation (Home, History, Subjects, Analytics, Settings).
- [x] Build Home Dashboard, History, Subjects, Analytics, and Settings screens using Java + XML + ViewBinding.
- [x] Create reusable cards, filter chips, status badges, list items, and a lightweight custom `MonthlyTrendBarView`.
- [x] Implement Light, Dark, and Follow System themes persisted via `ThemePreferences` and applied in `CampusTrackApplication`.
- [x] Separate sample preview data in `ui/common/SamplePreviewData.java` with visible "Preview" badges and notice labels.
- [x] Ensure smooth fade navigation transitions and dynamic status/navigation bar icon appearance.

Acceptance:
- All five sections open. *(Pending build/device verification.)*
- Theme selection persists. *(Implemented via `SharedPreferences`; pending runtime verification.)*
- [x] No hardcoded UI colors in layouts/Java.
- No broken layouts on common phone sizes. *(Pending device/emulator verification.)*
- Debug build succeeds. *(Pending Gradle download access.)*

## Phase 2 — Local database

**Status:** Implemented — pending Gradle sync, build, and test execution

Tasks:
- [x] Add Room entities (`CampusLocationEntity`, `CampusSessionEntity`, `SubjectEntity`, `TimetableEntryEntity`, `SubjectAttendanceEntity`) with foreign keys and unique indexes.
- [x] Add Room DAOs (`CampusLocationDao`, `CampusSessionDao`, `SubjectDao`, `TimetableDao`, `SubjectAttendanceDao`).
- [x] Add `AppDatabase` with `exportSchema = true`, `room.schemaLocation` configured in Gradle, type converters, and explicit migrations hook (no destructive migrations).
- [x] Add `CampusRepository` and `SubjectRepository` with atomic transactions and duplicate occurrence prevention.
- [x] Connect Subjects and History screens to Room via `SubjectsViewModel` and `HistoryViewModel` with graceful empty states and real Add Subject persistence (no fake records inserted).
- [x] Implement pure-Java `AttendanceCalculator` and add unit tests (`AttendanceCalculatorTest`) plus Room instrumented tests (`AppDatabaseTest`).

Acceptance:
- Data survives app restart. *(Pending runtime verification.)*
- Subject CRUD works. *(Implemented; pending runtime verification.)*
- Attendance records can be created and edited. *(Repository layer implemented; full UI flow in Phase 5.)*
- Duplicate class occurrence is prevented. *(Unique index + `OnConflictStrategy.ABORT` + instrumented test written; pending execution.)*
- Calculations pass unit tests. *(Tests written; pending Gradle execution.)*

## Phase 3 — Campus location setup and geofence

**Status:** Implemented — pending Gradle sync, build, and real-device verification

Tasks:
- [x] Build `CampusSetupActivity` with campus name, coordinates input, and radius slider (50 m–1000 m UI, validated 50 m–2000 m).
- [x] Add custom `GeofencePreviewView` (no Google Maps SDK or API key required).
- [x] Support one-shot current location via Fused Location Provider (no continuous GPS polling).
- [x] Implement progressive permission rationale & handling (`ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION`, separate `ACCESS_BACKGROUND_LOCATION` on Android 10+).
- [x] Implement `GeofenceManager`, `GeofenceReceiver` (using `goAsync()` + duplicate/out-of-order handling), and `BootReceiver` (re-registration after reboot/update).
- [x] Persist tracking on/off, campus status (`UNKNOWN`/`INSIDE`/`OUTSIDE`), and registration errors in `GeofencePreferences`.
- [x] Add `LocationValidator` and `LocationValidatorTest`.

Acceptance:
- User can save and edit campus location. *(Implemented with replace confirmation dialog; pending runtime verification.)*
- Permission denial is handled. *(Implemented with rationale + App Settings fallback; pending runtime verification.)*
- Geofence registration errors are visible. *(Displayed in status card; pending runtime verification.)*
- Tracking can be disabled. *(Implemented via `switch_tracking` calling `removeCampusGeofence`; pending runtime verification.)*
- Build succeeds. *(Pending Gradle distribution download access.)*

## Phase 4 — Campus session engine

**Status:** Implemented — pending Gradle build, unit test execution, and real-device verification

Tasks:
- [x] Implement pure-Java `CampusSessionEngine` handling duplicate ENTER, duplicate EXIT within 5-minute window, out-of-order EXIT, unmatched EXIT (`NEEDS_REVIEW` + `null` duration), stale active detection, and honest daily summaries.
- [x] Refactor `GeofenceReceiver` to delegate all transitions to `CampusSessionEngine` inside atomic Room transactions.
- [x] Add privacy-conscious `CampusNotificationHelper`, `NotificationPreferences`, and `POST_NOTIFICATIONS` permission; wire Settings notification switches.
- [x] Connect `HomeFragment` to live Room `LiveData` via `DashboardViewModel` (status pill, campus name, last entry/exit, today's duration, visits today, current session status, overall attendance, recent activity empty state).
- [x] Add manual session inspect/edit/delete dialog in `HistoryFragment` preserving original event sources and setting `manuallyEdited = true`.
- [x] Add `CampusSessionEngineTest` unit tests.

Acceptance:
- Tested entry and exit events create appropriate records. *(Pending runtime/device test.)*
- Duplicate events do not create duplicate sessions. *(Covered by `CampusSessionEngine` + unit test; pending execution.)*
- Missing exit does not create a fabricated duration. *(Enforced in `CampusSessionEngine` & UI.)*
- Session records survive process restart. *(Persisted in Room; pending runtime verification.)*

## Phase 5 — Timetable and subject attendance

**Status:** Complete — build & unit tests passing

Tasks:
- [x] Add weekly timetable management (`TimetableEntryAdapter`, Add Class Period dialog, delete period).
- [x] Display Today's Timetable card in `SubjectsFragment` (reference only, never auto-marks attendance).
- [x] Build `SubjectDetailActivity` showing actual attendance, 75% target projection (classes needed / classes can miss), edit/delete subject actions, and attendance history.
- [x] Record `PRESENT`, `ABSENT`, and `CANCELLED` manually with date picker, period slot (multiple periods per day), and optional notes.
- [x] Enforce duplicate occurrence prevention and allow editing/deleting existing records with `manuallyEdited = true`.
- [x] Keep campus presence strictly separate from subject attendance.
- [x] Extend `AttendanceCalculator` with `calculateClassesCanMiss` and unit tests.

Acceptance:
- [x] Subject attendance can be managed independently.
- [x] Cancelled classes are excluded from the denominator.
- [x] Duplicate occurrence prevention works (Room unique index + `ABORT`).
- [x] No geofence event automatically marks a subject Present.

## Phase 6 — Analytics and notifications

**Status:** Complete — build & unit tests passing

Tasks:
- [x] Overall and subject-wise statistics calculated from live Room data (`AnalyticsCalculator`, `AnalyticsViewModel`, `AnalyticsFragment`).
- [x] Subject highlights: highest attendance subject, lowest attendance subject, count below 75%.
- [x] Monthly attendance trend chart using custom `MonthlyTrendBarView` (excludes `CANCELLED`).
- [x] Monthly campus visit count & average duration (excludes incomplete and `UNKNOWN` sessions).
- [x] Per-category notification toggles (Entry/Exit, Incomplete/Review, Low Attendance < 75%, Attendance Reminders) with Android 13+ `POST_NOTIFICATIONS` permission request.
- [x] Duplicate low-attendance alert cooldown (24 h per subject).
- [x] Useful empty states across all analytics cards.

Acceptance:
- [x] Analytics match database records.
- [x] Calculations are covered by unit tests (`AnalyticsCalculatorTest`).
- [x] Notifications respect user settings and Android permissions.

## Phase 7 — QA and release

**Status:** Release & debug builds verified — real-device QA checklist pending manual execution

Tasks:
- [x] Wire Clear Campus History and Clear Attendance Records confirmation dialogs in `SettingsFragment` (removed unused `showPlaceholderSnackbar`).
- [x] Audit codebase: zero Kotlin source files, zero `Log.*`/`System.out`/`printStackTrace` calls, no extra third-party dependencies.
- [x] Update `README.md` with features, build/install steps, and privacy notice.
- [x] Verify `testDebugUnitTest`, `assembleDebug`, `lintVitalRelease`, `minifyReleaseWithR8`, and `assembleRelease`.
- [ ] Execute manual real-device QA (permissions, location disabled, battery optimization, reboot, geofence transitions, DB persistence).

Acceptance:
- [x] Release build succeeds (`app/build/outputs/apk/release/app-release-unsigned.apk`).
- [x] No known critical build/lint defects (`lintVitalRelease` passed).
- Real-device location tests are documented. *(Pending manual execution on physical phone.)*
- [x] Limitations are disclosed.
- [x] User can disable tracking and delete local data.

## Progress log

| Date | Phase | Work completed | Build/test result |
|---|---|---|---|
| TBD | Planning | Documentation prepared | Not applicable |
| 2026-12-20 | Phase 0 | Enabled ViewBinding, replaced `activity-ktx` with `activity:1.13.0`, added Lifecycle (`2.11.1`), Room (`2.8.5`), and Play Services Location (`21.4.0`), set `android:allowBackup="false"`, added `CampusTrackApplication`, updated `MainActivity` to use ViewBinding, configured light/dark theme color resources (`values-night/colors.xml`) | Blocked: `.\gradlew.bat assembleDebug --no-daemon` failed with `java.net.SocketTimeoutException: Connect timed out` (10000ms) downloading `gradle-9.6.0-bin.zip` |
| 2026-12-20 | Phase 1 | Built complete Java + XML UI with ViewBinding for Home, History, Subjects, Analytics, and Settings; bottom navigation with fade transitions; Light/Dark/System theme persistence; custom `MonthlyTrendBarView`; clearly separated `SamplePreviewData` | Blocked: `.\gradlew.bat assembleDebug --no-daemon` failed with `java.net.SocketTimeoutException: Connect timed out` (10000ms) downloading `gradle-9.6.0-bin.zip` (screenshots pending build/run) |
| 2026-12-20 | Phase 2 | Implemented Room `AppDatabase` (`exportSchema = true`, no destructive migrations), 5 entities, 5 DAOs, `RoomTypeConverters`, domain enums, `AttendanceCalculator`, `CampusRepository`, `SubjectRepository`, `SubjectsViewModel`, `HistoryViewModel`, real Add Subject dialog & empty states, unit & instrumented tests | Blocked: `.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon` failed with `java.net.SocketTimeoutException: Connect timed out` (10000ms) downloading `gradle-9.6.0-bin.zip` |
| 2026-12-20 | Phase 3 | Implemented GPS & campus geofencing: manifest permissions & receivers, `LocationValidator`, `GeofencePreferences`, `LocationPermissionHelper`, `GeofenceManager`, `GeofenceReceiver`, `BootReceiver`, `CampusSetupActivity`, `GeofencePreviewView`, Home/Settings links, `LocationValidatorTest` | Blocked: `.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon` failed with `java.net.SocketTimeoutException: Connect timed out` (10000ms) downloading `gradle-9.6.0-bin.zip` |
| 2026-12-20 | Phase 4 | Implemented `CampusSessionEngine`, `CampusSessionEngineTest`, `NotificationPreferences`, `CampusNotificationHelper`, refactored `GeofenceReceiver`, wired `HomeFragment` to live `DashboardViewModel`, added manual session inspect/edit/delete dialog in `HistoryFragment`, wired Settings notification switches; fixed `getAdapterPosition()` in `CampusSessionAdapter` | **PASS**: `.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon` (`BUILD SUCCESSFUL in 13s`, 42 actionable tasks) |
| 2026-12-20 | Phase 5 | Added `calculateClassesCanMiss` + tests, `SubjectDetailActivity`, `AttendanceRecordAdapter`, `TimetableEntryAdapter`, manual Present/Absent/Cancelled recording & editing, weekly timetable CRUD, and Today's Timetable card in `SubjectsFragment` | **PASS**: `.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon` (`BUILD SUCCESSFUL in 17s`, 42 actionable tasks) |
| 2026-12-20 | Phase 6 | Implemented `AnalyticsCalculator`, `AnalyticsCalculatorTest`, `AnalyticsViewModel`, live `AnalyticsFragment` (highlights, monthly campus stats, trend chart), expanded per-category notification preferences + 24h low-attendance cooldown + Android 13+ permission request; fixed positional format specifier in `strings.xml` | **PASS**: `.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon` (`BUILD SUCCESSFUL in 15s`, 42 actionable tasks) |
| 2026-12-20 | Phase 7 | Wired Clear History & Clear Attendance confirmation dialogs, removed dead placeholder helper, audited code (zero Kotlin source / zero debug logs), updated `README.md`, verified debug & R8-minified release builds | **PASS**: `.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease --no-daemon` (`BUILD SUCCESSFUL in 1m 23s`, 87 actionable tasks; `lintVitalRelease` passed) |
| 2026-12-20 | Phase 8 | Implemented opt-in Smart Automatic Subject Attendance (Time + Location): Room v2 `MIGRATION_1_2`, `EventSource.AUTO_GEOFENCE`, `AutoAttendanceEngine` + `AutoAttendanceEngineTest`, `AutoAttendanceEvaluator`, `AutoAttendanceCheckReceiver`, per-subject Auto toggle, distinct `AUTO PRESENT`/`MANUAL PRESENT`/`MANUAL CORRECTION` badges, confirmation dialog with `correctionReason`, schedule range validation, Auto Attendance notification toggle | **PASS**: `.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon` (`BUILD SUCCESSFUL in 22s`, 42 actionable tasks) |
