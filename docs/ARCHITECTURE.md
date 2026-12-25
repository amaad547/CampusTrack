# Architecture — CampusTrack

**Status:** Implemented (Room v3, Phases 0–8 + post-Phase-8 feature suite)  
**Developer:** Amaad Hussain  
**Language:** Java only (Java 11)  
**UI:** XML layouts with ViewBinding  
**Pattern:** MVVM with pure-Java domain engines  
**Persistence:** Room (`version = 3`, `exportSchema = true`, no destructive migrations)  
**Location:** Google Play services Location APIs (`21.4.0`)

## 1. Architecture principles

- Keep UI code separate from business logic and persistence.
- Keep campus presence separate from academic attendance (except opt-in per-subject `AUTO_GEOFENCE` verification per `ADR-010`).
- Treat geofence events as best-effort signals, not unquestionable proof.
- Make local persistence the source of truth.
- Keep the application 100% offline-first (no backend, no Firebase, no cloud storage).
- Request the minimum permissions needed, progressively and with rationale.
- Keep domain engines free of Android framework dependencies for fast JVM unit testing.

## 2. High-level architecture

```text
XML Views / Activities / Fragments (ViewBinding)
                    |
                ViewModels (LiveData)
                    |
         Pure-Java Domain Engines
                    |
        Repositories / BackupManager
          /                      \
      Room DB (v3)          Android services
     + SharedPreferences    - GeofencingClient
                            - FusedLocationProviderClient
                            - Notifications
                            - Storage Access Framework (SAF)
```

## 3. Actual package structure

```text
app/src/main/java/com/campustrack/app/
├── CampusTrackApplication.java
├── MainActivity.java
├── data/
│   ├── backup/
│   │   └── BackupManager.java
│   ├── local/
│   │   ├── AppDatabase.java
│   │   ├── RoomTypeConverters.java
│   │   ├── dao/
│   │   │   ├── CampusLocationDao.java
│   │   │   ├── CampusSessionDao.java
│   │   │   ├── SubjectDao.java
│   │   │   ├── TimetableDao.java
│   │   │   ├── SubjectAttendanceDao.java
│   │   │   └── UserProfileDao.java
│   │   └── entity/
│   │       ├── CampusLocationEntity.java
│   │       ├── CampusSessionEntity.java
│   │       ├── SubjectEntity.java
│   │       ├── TimetableEntryEntity.java
│   │       ├── SubjectAttendanceEntity.java
│   │       └── UserProfileEntity.java
│   ├── preferences/
│   │   ├── ThemePreferences.java
│   │   ├── GeofencePreferences.java
│   │   ├── NotificationPreferences.java
│   │   ├── BackupPreferences.java
│   │   └── AttendancePreferences.java
│   └── repository/
│       ├── CampusRepository.java
│       └── SubjectRepository.java
├── domain/
│   ├── model/
│   │   └── (Enums & immutable domain/UI models, e.g., EventSource, SessionStatus, AttendanceStatus)
│   └── usecase/
│       ├── AttendanceCalculator.java
│       ├── LocationValidator.java
│       ├── CampusSessionEngine.java
│       ├── AnalyticsCalculator.java
│       ├── AutoAttendanceEngine.java
│       ├── ProfileValidator.java
│       ├── SmartTimetableEngine.java
│       ├── AttendanceCalendarEngine.java
│       └── AttendancePredictorEngine.java
├── location/
│   ├── GeofenceManager.java
│   ├── GeofenceReceiver.java
│   ├── BootReceiver.java
│   ├── AutoAttendanceEvaluator.java
│   ├── AutoAttendanceCheckReceiver.java
│   ├── LocationValidator.java
│   └── LocationPermissionHelper.java
├── notification/
│   └── CampusNotificationHelper.java
└── ui/
    ├── common/
    │   ├── SplashActivity.java
    │   └── SamplePreviewData.java
    ├── profile/
    │   └── ProfileSetupActivity.java
    ├── dashboard/
    │   ├── HomeFragment.java
    │   └── DashboardViewModel.java
    ├── history/
    │   ├── HistoryFragment.java
    │   ├── HistoryViewModel.java
    │   └── CampusSessionAdapter.java
    ├── subjects/
    │   ├── SubjectsFragment.java
    │   ├── SubjectsViewModel.java
    │   ├── SubjectDetailActivity.java
    │   ├── AttendanceRecordAdapter.java
    │   └── TimetableEntryAdapter.java
    ├── timetable/
    │   └── TimetableActivity.java
    ├── calendar/
    │   └── AttendanceCalendarActivity.java
    ├── predictor/
    │   └── AttendancePredictorActivity.java
    ├── analytics/
    │   ├── AnalyticsFragment.java
    │   ├── AnalyticsViewModel.java
    │   └── MonthlyTrendBarView.java
    ├── campus/
    │   ├── CampusSetupActivity.java
    │   └── GeofencePreviewView.java
    └── settings/
        ├── SettingsFragment.java
        ├── ProfileSettingsFragment.java
        ├── AppearanceSettingsFragment.java
        ├── CampusTrackingSettingsFragment.java
        ├── NotificationsSettingsFragment.java
        ├── BackupRestoreSettingsFragment.java
        ├── DataManagementSettingsFragment.java
        └── AboutSettingsFragment.java
```

## 4. Database schema (Room v3)

Schema exports live in `app/schemas/com.campustrack.app.data.local.AppDatabase/{1,2,3}.json`. No destructive migrations are allowed.

### Entities
- **`CampusLocationEntity`:** `id`, `name`, `latitude`, `longitude`, `radiusMeters`, `createdAt`, `updatedAt`.
- **`CampusSessionEntity`:** `id`, `entryTimestamp`, `exitTimestamp` (nullable), `durationMillis` (nullable), `status`, `entrySource`, `exitSource`, `manuallyEdited`, `createdAt`, `updatedAt`.
- **`SubjectEntity`:** `id`, `name`, `code` (optional), `autoAttendanceEnabled` (added in v2, default `0`), `isArchived`, `createdAt`, `updatedAt`.
- **`TimetableEntryEntity`:** `id`, `subjectId` (FK), `dayOfWeek`, `startTime`, `endTime`, `periodLabel` / room (optional).
- **`SubjectAttendanceEntity`:** `id`, `subjectId` (FK), `timetableEntryId` (nullable), `classDate`, `periodSlot`, `status` (`PRESENT`, `ABSENT`, `CANCELLED`), `source` (`USER_ENTERED`, `AUTO_GEOFENCE`), `markedTimestamp`, `originalSource`, `correctionReason`, `notes`, `manuallyEdited`, `createdAt`, `updatedAt`. Unique index prevents duplicate class occurrences while allowing multiple periods per day.
- **`UserProfileEntity`:** Singleton row (`id = 1`, added in v3) storing `fullName`, `collegeName`, `courseBranch`, `currentSemester`, optional `studentId`, optional `email`.

### Migrations
- **`MIGRATION_1_2`:** Adds `subjects.auto_attendance_enabled` (default `0`) and audit columns (`marked_timestamp`, `original_source`, `correction_reason`) on `subject_attendance`.
- **`MIGRATION_2_3`:** Creates the `user_profile` table for first-time onboarding and profile management.

## 5. Offline Backup & Restore (`BackupManager`)

- Uses Android Storage Access Framework (`ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT`) with **no** broad storage permissions.
- Exports readable, versioned JSON (`CampusTrack_Backup_YYYY-MM-DD.json`) containing app/schema version, creation timestamp, SHA-256 checksum, student profile, subjects, timetable entries, attendance records (with audit fields), campus location, and safe user preferences.
- **Validation & Safety:**
  - `10 MB` `MAX_BACKUP_FILE_BYTES` cap in `readAllUtf8`.
  - Verifies checksum, version compatibility, required fields, enum/entity parsing, and duplicate IDs across all tables in `parseAndValidateJson` *before* showing the preview.
  - Restores inside an atomic Room transaction; never deletes existing data before validation and never triggers auto-attendance during restore.
- Discloses clearly in the UI that backup files are **unencrypted JSON**.

## 6. Navigation & Settings architecture

- **`SplashActivity`:** Launches first, displays full CampusTrack logo + `"Developed by Amaad Hussain"`, checks for `UserProfileEntity` (`id = 1`), and routes to `ProfileSetupActivity` (first run) or `MainActivity` (returning user).
- **`MainActivity`:** Hosts bottom navigation (`Home`, `History`, `Subjects`, `Analytics`, `Settings`) with fade transitions.
- **Dedicated Activities:** `CampusSetupActivity`, `SubjectDetailActivity`, `TimetableActivity`, `AttendanceCalendarActivity`, `AttendancePredictorActivity` — each with toolbar back navigation.
- **7-Category Settings:** `SettingsFragment` displays 7 clean category cards navigating to dedicated subpage fragments (`ProfileSettingsFragment`, `AppearanceSettingsFragment`, `CampusTrackingSettingsFragment`, `NotificationsSettingsFragment`, `BackupRestoreSettingsFragment`, `DataManagementSettingsFragment`, `AboutSettingsFragment`). Toolbar and system back buttons return cleanly to the Settings overview while keeping the Settings tab selected.

## 7. Geofence & Smart Auto-Attendance flow

```text
Android geofence transition / scheduled check
                 |
   GeofenceReceiver / AutoAttendanceCheckReceiver
                 |
  CampusSessionEngine (atomic Room transaction)
                 |
  AutoAttendanceEvaluator (if subject opt-in enabled)
    1. Time within scheduled class window
    2. Verified campus geofence presence
    3. Never overwrites manual corrections
                 |
       Room DB + Notifications + LiveData UI
```

## 8. Theme architecture (Refined neutral-first palette)

Centralized in `values/colors.xml`, `values-night/colors.xml`, `values/themes.xml`, `values-night/themes.xml`, and `values/styles.xml` (`ThemeOverlay.CampusTrack.AlertDialog`). Supports Light, Dark, and Follow System via `ThemePreferences`.

| Token role | Light Mode | Dark Mode |
|---|---|---|
| Main background | `#F7F9F7` | `#121713` |
| Card / surface background | `#FFFFFF` | `#1D2520` |
| Elevated surface | — | `#242E27` |
| Primary green accent | `#188348` | `#55B77B` |
| Secondary green surface | `#E8F4EB` | `#263B2D` |
| Primary text | `#202923` | `#EDF3EE` |
| Secondary text | `#68736B` | `#A7B2A9` |
| Divider / border | `#E5EAE6` | `#303B33` |

Semantic attendance indicators remain distinct in both themes: Green (`Present`), Red (`Absent`), Amber (`Pending / Needs Review`), and Neutral Grey (`No Record`).

## 9. Testing strategy

- **JVM Unit Tests (55/55 passing):** `AttendanceCalculatorTest`, `LocationValidatorTest`, `CampusSessionEngineTest`, `AnalyticsCalculatorTest`, `AutoAttendanceEngineTest`, `ProfileValidatorTest`, `SmartTimetableEngineTest`, `AttendanceCalendarEngineTest`, `BackupChecksumTest`, `AttendancePredictorEngineTest`, `ExampleUnitTest`.
- **Instrumented Tests (pending device/emulator run):** `AppDatabaseTest` covering Room persistence, foreign keys, and duplicate occurrence prevention.
- **Manual Real-Device QA (pending):** Geofence entry/exit, background location, reboot recovery, SAF backup/restore, Light/Dark visual audit, and battery optimization.
