# CampusTrack

CampusTrack is a personal, offline-first Android application for tracking estimated time spent on a college campus and maintaining manually verified, subject-wise attendance records.

## Product goal

Help a student understand their campus presence and academic attendance in one place. CampusTrack is a personal tracker; it does not connect to, impersonate, or modify a college's official attendance system.

## Core distinction

Campus presence is **not** proof of classroom attendance.

- **Campus session:** A best-effort record of entering and leaving a configured campus geofence.
- **Subject attendance:** An academic record entered or corrected manually by the user.
- Campus geofence events **never** automatically mark any subject Present.

## Key features

- **Home Dashboard:** Live campus status (`On Campus` / `Off Campus` / `Unknown`), last entry/exit times, today's duration (marked `(est.)` while active), visit count, overall attendance percentage, and recent activity.
- **Campus Geofencing Setup:** Configure campus name, coordinates (manual or one-shot current location via Fused Location Provider), radius slider (50 m–1000 m), keyless coordinate/radius preview, progressive foreground/background permissions, reboot re-registration, and visible tracking on/off toggle.
- **Session History:** Filter by `All`, `This Week`, or `Needs Review`; inspect original event sources; manually edit entry/exit times, mark sessions `Incomplete` / `Needs Review` / `Completed`, or delete sessions.
- **Subjects & Timetable:** Add, edit, and delete subjects; view actual attendance alongside clearly labeled 75% target projections (classes needed or max classes that can be missed); record `PRESENT`, `ABSENT`, or `CANCELLED` with duplicate prevention and multi-period support; configure weekly timetable and view Today's Timetable.
- **Analytics:** Live overall totals, subject highlights (highest, lowest, below 75%), monthly campus visit count and average duration (excluding incomplete/unknown sessions), and custom rounded monthly attendance trend bar chart.
- **Notifications & Theme:** Per-category toggles (Entry/Exit, Incomplete/Review, Low Attendance < 75% with 24h cooldown, Attendance Reminders), Android 13+ notification permission flow, and Light / Dark / Follow System themes persisted locally.

## Technology

- Native Android (Java only, XML layouts, ViewBinding)
- `minSdk 26`, `compileSdk 37`, `targetSdk 37`
- MVVM architecture with pure-Java domain engines (`AttendanceCalculator`, `CampusSessionEngine`, `AnalyticsCalculator`, `LocationValidator`)
- Room database (`version = 1`, `exportSchema = true`, no destructive migrations)
- Google Play services Location API (Fused Location Provider + Geofencing API)
- Offline-first; no backend, no API keys, no analytics trackers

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
- Release APK: `app/build/outputs/apk/release/app-release-unsigned.apk` *(sign with your own keystore before distributing)*

To install on an Android phone:
1. Enable **Developer options → USB debugging** (or transfer the APK file to the phone).
2. Run `adb install -r app/build/outputs/apk/debug/app-debug.apk`, or open the APK on the device and allow "Install unknown apps" for your file manager.
3. Open **CampusTrack**, review the permission rationale dialogs if enabling geofencing, and configure your campus location.

## Privacy

- All campus coordinates, session records, subjects, and attendance data are stored strictly locally on the device (`android:allowBackup="false"`).
- No continuous GPS polling or continuous location trail is collected.
- Notifications use private lock-screen visibility and do not expose coordinates.
- Users can disable geofence tracking and clear campus history or attendance data directly in **Settings**.
