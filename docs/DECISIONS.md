# Architecture Decision Records — CampusTrack

This file records important decisions so future coding sessions do not silently change the product direction.

## ADR-001 — Personal tracker, not official attendance integration

**Status:** Accepted

CampusTrack is a personal app. It will not connect to or modify the college's manual attendance process.

**Reason:** The app should provide useful personal records without impersonating institutional attendance or bypassing college controls.

## ADR-002 — Campus presence and academic attendance are separate

**Status:** Accepted (extended by `ADR-010` for opt-in per-subject verification)

Geofence entry/exit events create campus-session records only. Subject attendance is entered or corrected by the user by default.

**Reason:** Being on campus does not establish that a student attended a particular class.

## ADR-003 — Java and XML

**Status:** Accepted

Use Java for application code and XML for layouts.

**Reason:** This is the selected development environment and user preference.

## ADR-004 — MVVM

**Status:** Accepted

Use MVVM with repositories and pure-Java domain engines.

**Reason:** It separates UI state from data and business rules and supports fast JVM unit testing.

## ADR-005 — Room and offline-first storage

**Status:** Accepted

Use Room (`version = 3`, `exportSchema = true`, explicit migrations `MIGRATION_1_2` and `MIGRATION_2_3`) for structured records and keep the app functional without an account or backend.

**Reason:** Campus sessions, student profile, timetables, and personal attendance should remain available offline and on the user's device without destructive data loss.

## ADR-006 — Geofencing instead of continuous GPS polling

**Status:** Accepted

Use Android Geofencing API for campus boundary transitions. Use Fused Location Provider for explicit one-shot location selection or verification where appropriate.

**Reason:** Geofencing is generally more battery-conscious than continuous background location polling. It is still best-effort and may be delayed or missed.

## ADR-007 — Honest uncertainty

**Status:** Accepted

The app must represent uncertain location state and incomplete sessions explicitly. It must not invent entry, exit, duration, or attendance data.

**Reason:** Trustworthy records are more valuable than a falsely complete attendance history.

## ADR-008 — Theme modes

**Status:** Accepted

Support Light, Dark, and Follow System theme choices persisted via `ThemePreferences`.

**Reason:** Users need both light and dark appearance plus standard system-following behavior.

## ADR-009 — No backend in initial release

**Status:** Accepted

Do not add a server, Firebase, cloud sync, or user authentication.

**Reason:** A local-first personal tracker provides strong privacy and can be built and tested with lower complexity.

## ADR-010 — Opt-in smart automatic subject attendance (Time + Location)

**Status:** Accepted (Phase 8 enhancement, supersedes strict manual-only default in ADR-002 when enabled per subject)

Users may opt in per subject to mark attendance `PRESENT` automatically ONLY when both conditions are met:
1. Current time falls within the subject's scheduled class duration (`start <= now <= end`).
2. Location is verified inside the configured campus geofence.

**Safeguards:**
- Disabled by default (`auto_attendance_enabled = 0`) for migrated v1 subjects.
- Manual corrections always take priority and are never overwritten by automatic checks.
- Records preserve `marked_timestamp`, `original_source`, and optional `correction_reason`.
- UI clearly states this verifies campus geofence presence, not classroom presence.

## ADR-011 — Keyless custom `GeofencePreviewView` (No Google Maps SDK)

**Status:** Accepted

Render campus coordinates and geofence radius using a lightweight custom Android View (`GeofencePreviewView`) instead of integrating Google Maps SDK.

**Reason:** Avoids requiring Google Cloud API keys, billing setup, or large Play Services map dependencies while keeping campus setup completely functional offline.

## ADR-012 — Custom `MonthlyTrendBarView` (No third-party charting library)

**Status:** Accepted

Render monthly attendance trends with a lightweight custom `View` (`MonthlyTrendBarView`).

**Reason:** Prevents unnecessary third-party dependency bloat, matches CampusTrack's Light/Dark theme tokens directly, and keeps APK size small.

## ADR-013 — Offline unencrypted JSON Backup & Restore via Android SAF

**Status:** Accepted

Export and restore backups locally as versioned JSON (`CampusTrack_Backup_YYYY-MM-DD.json`) using Android Storage Access Framework (`ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT`) with:
- SHA-256 checksum validation.
- `10 MB` file-size cap (`MAX_BACKUP_FILE_BYTES`).
- Full pre-preview entity/enum parsing and duplicate ID checks.
- Atomic Room transaction restore (never deletes existing data before validation).
- Explicit UI privacy disclosure that backups are unencrypted JSON.

**Reason:** Enables safe, user-controlled, cross-device offline backup without broad storage permissions, cloud services, or hardcoded encryption keys.

## ADR-014 — Refined neutral-first Light & Dark theme palette

**Status:** Accepted

Use neutral off-white/charcoal surfaces (`#F7F9F7`/`#FFFFFF` in Light; `#121713`/`#1D2520`/`#242E27` in Dark) and restrict fresh green (`#188348` Light / `#55B77B` Dark) to meaningful accents: primary buttons, selected navigation, active switches, progress indicators, and `Present` indicators.

**Reason:** Excessive green surfaces overwhelmed readability and reduced visual hierarchy; neutral surfaces with controlled accents create a cleaner, more accessible interface.

## ADR-015 — `android:allowBackup="false"` and Git signing-key hygiene

**Status:** Accepted

Disable Android Auto Backup (`android:allowBackup="false"`) and exclude `*.jks`, `*.keystore`, and `/app/release/` in `.gitignore`.

**Reason:** Protects sensitive local campus location and attendance records from silent cloud backup and prevents accidental commits of release signing credentials or build artifacts.
