# CampusTrack

CampusTrack is a personal, offline-first Android application for tracking estimated time spent on a college campus, managing weekly class timetables, maintaining subject-wise attendance records, predicting future attendance, and backing up data locally.

**Developer:** Amaad Hussain

## Product goal

Help a student understand their campus presence and academic attendance in one place. CampusTrack is a personal tracker; it does not connect to, impersonate, or modify a college's official attendance system.

## Core distinction

Campus presence is **not** proof of classroom attendance.

- **Campus session:** A best-effort record of entering and leaving a configured campus geofence.
- **Subject attendance:** An academic record entered or corrected manually by the user—or optionally marked automatically *per subject* only when **both** the current time falls within the subject's scheduled class window **and** the device is verified inside the configured campus geofence (`ADR-010`).
- Auto-attendance is **opt-in per subject** (disabled by default for migrated subjects), never overwrites manual corrections, and records clear source indicators (`AUTO PRESENT`, `MANUAL PRESENT`, `MANUAL CORRECTION`, `ABSENT`, `CANCELLED`).

## Key features

- **Splash Screen & Branding:** Official CampusTrack logo, adaptive/legacy launcher icons (symbol only), full logo splash screen with subtle `"Developed by Amaad Hussain"` credit, and restrained fresh-green accents over neutral Light/Dark surfaces.
- **First-Time Onboarding & Student Profile:** One-time profile setup (`Full Name`, `College Name`, `Course / Branch`, `Current Semester`, plus optional `Student ID / Roll Number` and `Email Address`) stored locally in Room (`UserProfileEntity`). View and edit anytime from Settings.
- **Home Dashboard:** Live campus status (`On Campus` / `Off Campus` / `Unknown`), last entry/exit times, today's duration (marked `(est.)` while active), visit count, Today's Classes summary with current-class highlight and next-class countdown, overall attendance percentage, and recent activity.
- **Campus Geofencing Setup:** Configure campus name, coordinates (manual or one-shot current location via Fused Location Provider), radius slider (50 m–1000 m), keyless custom `GeofencePreviewView`, progressive foreground/background permissions, reboot re-registration, and visible tracking on/off toggle.
- **Session History:** Filter by `All`, `This Week`, or `Needs Review`; inspect original event sources; manually edit entry/exit times, mark sessions `Incomplete` / `Needs Review` / `Completed`, or delete sessions.
- **Subjects & Smart Timetable:** Add, edit, and delete subjects; toggle per-subject automatic attendance; view actual attendance alongside target projections; record `PRESENT`, `ABSENT`, or `CANCELLED` with duplicate prevention and multi-period support; manage a Monday–Sunday weekly timetable (`TimetableActivity`) with room numbers, multi-weekday creation, overlap warnings, free periods, and back navigation.
- **Attendance Calendar:** Monthly visual calendar (`AttendanceCalendarActivity`) with previous/next month navigation, today highlight, semantic indicators (`Green` Present, `Red` Absent, `Grey` No Record, `Amber` Pending/Needs Review), subject filter (`All Subjects` or individual subject), date detail panel showing marking source/timestamp/corrections, and accurate monthly statistics.
- **Attendance Predictor:** Dedicated `AttendancePredictorActivity` calculating consecutive classes needed to reach a configurable target (default 75%, range 1%–100%) or maximum consecutive classes that can be missed while staying at/above target, for both individual subjects and overall attendance. Uses IEEE-754-safe ceiling math and excludes `CANCELLED`, pending, and missing records.
- **Analytics:** Live overall totals, subject highlights (highest, lowest, below target), monthly campus visit count and average duration (excluding incomplete/unknown sessions), and custom rounded monthly attendance trend bar chart (`MonthlyTrendBarView`).
- **Offline Backup & Restore:** Local, unencrypted, versioned JSON export/import via Android Storage Access Framework (`ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT`), protected by a SHA-256 checksum, 10 MB file-size cap, pre-restore preview, duplicate ID checks, safety validation, and atomic Room transactions (`BackupManager`).
- **7-Category Settings & Refined Themes:** Organized overview navigating to dedicated subpages (`Student Profile`, `Appearance`, `Campus Tracking`, `Notifications`, `Backup & Restore`, `Data Management`, `About CampusTrack`) with toolbar and system back navigation. Neutral-first Light (`#F7F9F7` / `#FFFFFF` / `#188348`), Dark (`#121713` / `#1D2520` / `#55B77B`), and Follow System themes.
- **Notifications:** Per-category toggles (`Entry & Exit Alerts`, `Session Review Alerts`, `Low Attendance Alerts` with 24 h cooldown, `Attendance Reminders`, `Auto Attendance Alerts`) with Android 13+ `POST_NOTIFICATIONS` permission flow.

## Technology

- Native Android (Java only, XML layouts, ViewBinding)
- Package: `com.campustrack.app`
- `minSdk 26`, `compileSdk 37`, `targetSdk 37`, Java 11, AGP `9.5.3`, Gradle `9.6.0`
- MVVM architecture with pure-Java domain engines:
  - `AttendanceCalculator`
  - `LocationValidator`
  - `CampusSessionEngine`
  - `AnalyticsCalculator`
  - `AutoAttendanceEngine`
  - `ProfileValidator`
  - `SmartTimetableEngine`
  - `AttendanceCalendarEngine`
  - `AttendancePredictorEngine`
- Room database (`version = 3`, `exportSchema = true`, explicit `MIGRATION_1_2` and `MIGRATION_2_3`, no destructive migrations)
- Google Play services Location API (`play-services-location 21.4.0`) — Fused Location Provider + Geofencing API
- Offline-first; no backend, no Firebase, no API keys, no analytics trackers

## Documentation

- [Product requirements](docs/PRD.md)
- [Architecture](docs/ARCHITECTURE.md)
- [Development plan](docs/DEVELOPMENT.md)
- [AI agent rules](docs/AI_AGENT_RULES.md)
- [Technical decisions](docs/DECISIONS.md)

## Build & Install

```powershell
# Run unit tests and build debug APK
.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon

# Build unsigned release APK
.\gradlew.bat assembleRelease --no-daemon
```

- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Release APK: `app/build/outputs/apk/release/app-release-unsigned.apk` *(sign with your own keystore before distributing; note that signing keystores and `/app/release/` are excluded from Git via `.gitignore`)*

Last verified command: `.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon` → `BUILD SUCCESSFUL in 10s` (55/55 unit tests passing). Release build was verified after Phase 7 and has not yet been re-run after Phase 8+ additions.

To install on an Android phone:
1. Enable **Developer options → USB debugging** (or transfer the APK file to the phone).
2. Run `adb install -r app/build/outputs/apk/debug/app-debug.apk`, or open the APK on the device and allow "Install unknown apps" for your file manager.
3. Open **CampusTrack**, complete the one-time student profile setup, review permission rationale dialogs if enabling geofencing, and configure your campus location.

## Privacy

- All student profile data, campus coordinates, session records, subjects, timetables, and attendance data are stored strictly locally on the device (`android:allowBackup="false"`).
- Backup files are exported locally as **unencrypted JSON** only when initiated by the user through Android's Storage Access Framework; no broad storage permissions are requested and nothing is uploaded.
- No continuous GPS polling or continuous location trail is collected.
- Notifications use private lock-screen visibility and do not expose coordinates.
- Users can disable geofence tracking and clear campus history or attendance data directly in **Settings → Data Management**.
