# Product Requirements Document — CampusTrack

**Status:** Implemented (Phases 0–8 + post-Phase-8 feature suite; real-device QA pending)  
**Product:** CampusTrack  
**Developer:** Amaad Hussain  
**Platform:** Android (Java + XML, offline-first)  
**Primary user:** One student using their own phone  
**Product type:** Personal campus-presence and attendance tracker

## 1. Problem

Students may want a reliable personal record of when they arrive at and leave campus, alongside a separate record of attendance for individual subjects, a weekly timetable, a monthly attendance calendar, and a way to predict upcoming attendance needs.

CampusTrack reduces the effort of tracking campus arrival, departure, and academic attendance while keeping all records local, transparent, and editable by the user.

## 2. Goals

1. Detect likely campus entry and exit using a user-configured geofence.
2. Record campus sessions with timestamps and calculated duration.
3. Maintain subject-wise attendance records, including opt-in per-subject Time + Location automatic verification (`ADR-010`).
4. Provide a weekly Smart Timetable, monthly Attendance Calendar, and Attendance Predictor with configurable target (default 75%, range 1%–100%).
5. Calculate overall and subject-wise attendance percentages and analytics from live Room records.
6. Provide a polished, accessible interface with neutral-first Light, Dark, and Follow System themes.
7. Support local, offline, versioned JSON Backup & Restore via Android SAF.
8. Work completely offline with no backend, Firebase, or user accounts.

## 3. Non-goals

- Replacing the college's official attendance system.
- Bypassing biometric, QR, teacher, or institutional attendance controls.
- Proving physical presence inside a classroom.
- Automatically marking every lecture attended without explicit per-subject opt-in and verified campus presence.
- Tracking the user continuously or collecting location when tracking is disabled.
- Cloud accounts, Firebase, social features, or multi-user administration.

## 4. Core concepts

### 4.1 Student profile & onboarding

A local singleton profile (`UserProfileEntity`, `id = 1`) collected once on first launch (`ProfileSetupActivity`):
- **Required:** Full Name, College Name, Course / Branch, Current Semester.
- **Optional:** Student ID / Roll Number, Email Address.
- Displayed and editable from **Settings → Student Profile**.
- Subtle `"Developed by Amaad Hussain"` credit on `SplashActivity` and full developer/version details in **Settings → About CampusTrack**.

### 4.2 Campus location

A user-configured place represented by a name, latitude, longitude, and geofence radius (50 m–1000 m UI, validated 50 m–2000 m).

### 4.3 Campus session

A best-effort interval with an entry event and, where detected, an exit event.

Statuses: `ACTIVE`, `COMPLETED`, `INCOMPLETE`, `NEEDS_REVIEW`. Missing exit events never generate fabricated durations.

### 4.4 Subject attendance

An academic attendance record associated with a subject, date, and class occurrence (`PRESENT`, `ABSENT`, `CANCELLED`). Supports:
- Manual entry and editing with confirmation and optional `correctionReason`.
- Optional per-subject `autoAttendanceEnabled` (default `false`): marks `PRESENT` only when **both** the current time is within a scheduled class window **and** campus geofence presence is verified.
- Clear visual distinction: `AUTO PRESENT`, `MANUAL PRESENT`, `MANUAL CORRECTION`, `ABSENT`, `CANCELLED`.
- Manual corrections always override and block subsequent automatic overwrites.

## 5. Functional requirements (Implementation status)

- **FR-01 — Home Dashboard (Implemented):** Live campus status (`On Campus` / `Off Campus` / `Unknown`), last entry/exit times, today's duration (marked `(est.)` while active), visit count, Today's Classes summary with current-class highlight and next-class countdown, overall attendance percentage, and recent activity.
- **FR-02 — Campus Configuration (Implemented):** Set/edit campus name, manual or one-shot Fused Location coordinates, radius slider, keyless `GeofencePreviewView`, tracking on/off toggle, replace confirmation dialog, and permission/error status.
- **FR-03 — Geofence Monitoring (Implemented):** Android Geofencing API, progressive foreground/background permissions, duplicate/out-of-order protection, `BootReceiver` reboot re-registration, visible tracking state.
- **FR-04 — Campus Session Management (Implemented):** `CampusSessionEngine` handles transitions atomically in Room; manual edit/delete preserves original sources and sets `manuallyEdited = true`.
- **FR-05 — Subjects & Smart Timetable (Implemented):** Subject CRUD, per-subject auto-attendance toggle, Monday–Sunday `TimetableActivity` with optional room numbers, multi-weekday creation, overlap/duplicate warnings, free periods, and back navigation.
- **FR-06 — Attendance Records (Implemented):** `PRESENT`, `ABSENT`, `CANCELLED` with duplicate occurrence prevention, multi-period support, audit fields (`markedTimestamp`, `originalSource`, `correctionReason`), and manual correction confirmation.
- **FR-07 — Attendance Calculations & Predictor (Implemented):**
  - `Attendance % = Present / (Present + Absent) × 100` (`CANCELLED`, pending, missing excluded).
  - Target `R` (configurable 1%–100%, default 75% via `AttendancePreferences`).
  - Required consecutive classes when below target: `CEIL((R × T - P) / (1 - R))` (with IEEE-754 `- 1e-9` boundary guard).
  - Max consecutive classes that can be missed when at/above target: `max(0, FLOOR(P / R - T))`.
  - Dedicated `AttendancePredictorActivity` covering both individual subjects and overall attendance.
- **FR-08 — History & Attendance Calendar (Implemented):** Filterable session history (`All`, `This Week`, `Needs Review`) plus dedicated monthly `AttendanceCalendarActivity` with subject filtering, semantic indicators (`Green` Present, `Red` Absent, `Grey` No Record, `Amber` Pending/Needs Review), detail panel, and back navigation.
- **FR-09 — Analytics (Implemented):** Overall and subject-wise totals, highest/lowest/below-target highlights, monthly campus visit count & average duration (excluding incomplete/`UNKNOWN`), and custom `MonthlyTrendBarView`.
- **FR-10 — Notifications (Implemented):** Per-category toggles (`Entry & Exit`, `Session Review`, `Low Attendance` with 24 h cooldown, `Attendance Reminders`, `Auto Attendance`), Android 13+ `POST_NOTIFICATIONS` permission flow, private lock-screen content.
- **FR-11 — Refined Themes (Implemented):** Neutral-first Light (`#F7F9F7`/`#FFFFFF`/`#188348`), Dark (`#121713`/`#1D2520`/`#55B77B`), and Follow System themes persisted via `ThemePreferences`.
- **FR-12 — Data Controls & Offline Backup/Restore (Implemented):**
  - Versioned local JSON Backup & Restore (`BackupManager`) via Android SAF with SHA-256 checksum, 10 MB size cap, pre-restore preview, duplicate ID checks, atomic Room transaction, and explicit unencrypted-JSON notice.
  - 7-category Settings overview separating `Student Profile`, `Appearance`, `Campus Tracking`, `Notifications`, `Backup & Restore`, `Data Management` (Clear Campus History / Clear Attendance Records), and `About CampusTrack`.

## 6. Non-functional requirements

- Java only; no Kotlin application source.
- XML layouts with ViewBinding.
- MVVM with pure-Java domain engines.
- Room (`version = 3`, explicit migrations, `exportSchema = true`).
- Offline-first; no backend, Firebase, or broad storage permissions.
- Accessible contrast, readable typography, and responsive layouts.
- No secrets or signing keystores committed to Git (`*.jks`, `*.keystore`, `/app/release/` ignored).

## 7. Privacy and user trust

- Explain location permission use before requesting it, progressively.
- Do not store a continuous location trail or continuously poll GPS.
- Keep all data strictly local (`android:allowBackup="false"`).
- Clearly disclose that backups are unencrypted JSON files saved only where the user chooses.
- Provide visible tracking on/off controls and separate data-clearing actions.

## 8. Acceptance criteria status

- [x] App builds cleanly in debug mode (`testDebugUnitTest assembleDebug` passed, **55/55 unit tests passing**).
- [x] Release build verified at Phase 7 (`app-release-unsigned.apk`); re-run pending after Phase 8+ additions.
- [x] Light, Dark, and Follow System themes implemented with refined neutral-first palettes.
- [x] All domain calculations, session transitions, auto-attendance rules, timetable logic, calendar logic, backup checksums, profile validation, and attendance predictions pass unit tests.
- [ ] Instrumented Room test (`AppDatabaseTest`) and full real-device QA (geofence entry/exit, reboot recovery, SAF backup/restore, visual audit) pending manual execution.
