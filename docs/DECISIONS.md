# Architecture Decision Records — CampusTrack

This file records important decisions so future coding sessions do not silently change the product direction.

## ADR-001 — Personal tracker, not official attendance integration

**Status:** Accepted

CampusTrack is a personal app. The initial release will not connect to or modify the college's manual attendance process.

**Reason:** The app should provide useful personal records without impersonating institutional attendance or bypassing college controls.

## ADR-002 — Campus presence and academic attendance are separate

**Status:** Accepted

Geofence entry/exit events create campus-session records only. Subject attendance is entered or corrected by the user.

**Reason:** Being on campus does not establish that a student attended a particular class.

## ADR-003 — Java and XML

**Status:** Accepted

Use Java for application code and XML for layouts.

**Reason:** This is the selected development environment and user preference.

## ADR-004 — MVVM

**Status:** Accepted

Use MVVM with repositories and a domain layer where appropriate.

**Reason:** It separates UI state from data and business rules and supports incremental development.

## ADR-005 — Room and offline-first storage

**Status:** Accepted

Use Room for structured records and keep the first release functional without an account or backend.

**Reason:** Campus sessions and personal attendance should remain available offline and on the user's device.

## ADR-006 — Geofencing instead of continuous GPS polling

**Status:** Accepted

Use Android Geofencing API for campus boundary transitions. Use Fused Location Provider for explicit location selection or verification where appropriate.

**Reason:** Geofencing is generally more battery-conscious than continuous background location polling. It is still best-effort and may be delayed or missed.

## ADR-007 — Honest uncertainty

**Status:** Accepted

The app must represent uncertain location state and incomplete sessions explicitly. It must not invent entry, exit, or duration data.

**Reason:** Trustworthy records are more valuable than a falsely complete attendance history.

## ADR-008 — Theme modes

**Status:** Accepted

Support Light, Dark, and Follow System theme choices.

**Reason:** The user requested both light and dark appearance; system-following is also a useful standard option.

## ADR-009 — No backend in initial release

**Status:** Accepted

Do not add a server, cloud sync, or user authentication to the first release.

**Reason:** A local-first personal tracker can be built and tested with less complexity. Revisit only if the user requests backup or multi-device sync.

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
