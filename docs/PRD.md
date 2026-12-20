# Product Requirements Document — CampusTrack

**Status:** Initial draft  
**Product:** CampusTrack  
**Platform:** Android  
**Primary user:** One student using their own phone  
**Product type:** Personal campus-presence and attendance tracker

## 1. Problem

Students may want a reliable personal record of when they arrive at and leave campus, alongside a separate record of attendance for individual subjects. Maintaining these records manually can be inconvenient.

CampusTrack aims to reduce the effort of recording campus arrival and departure while keeping academic attendance transparent and editable by the user.

## 2. Goals

1. Detect likely campus entry and exit using a user-configured geofence.
2. Record campus sessions with timestamps and calculated duration.
3. Maintain subject-wise attendance records.
4. Calculate overall and subject-wise attendance percentages.
5. Show how many future classes are needed to reach a target percentage.
6. Provide a polished interface with light and dark themes.
7. Work offline for the initial release.

## 3. Non-goals

- Replacing the college's official attendance system.
- Bypassing biometric, QR, teacher, or institutional attendance controls.
- Proving presence inside a classroom.
- Automatically marking all lectures attended merely because the device is on campus.
- Tracking the user continuously or collecting location when tracking is disabled.
- Cloud accounts, social features, or multi-user administration in the initial release.

## 4. Core concepts

### 4.1 Campus location

A user-configured place represented by a name, latitude, longitude, and geofence radius. The user must be able to review and edit this configuration.

### 4.2 Campus session

A best-effort interval with an entry event and, where detected, an exit event.

Suggested statuses:
- `ACTIVE`: an entry has been recorded and no exit has been recorded.
- `COMPLETED`: entry and exit have been recorded.
- `INCOMPLETE`: the session could not be reliably closed.
- `NEEDS_REVIEW`: event or location evidence is ambiguous.

Do not invent an exit time when an exit event is missed. Allow the user to review and correct an incomplete session.

### 4.3 Subject attendance

An academic attendance record associated with a subject and a scheduled class occurrence. The user can mark Present, Absent, or Cancelled where appropriate. Campus geofence events must not create Present records automatically.

## 5. Functional requirements

### FR-01 — Dashboard

Display:
- Current campus status: Inside, Outside, or Unknown.
- Today's campus session information.
- Entry and exit time, when available.
- Campus duration, clearly labelled as an estimate if a session is incomplete.
- Overall subject attendance percentage.
- Recent activity and useful empty states.

### FR-02 — Campus configuration

Allow the user to:
- Set or edit college name.
- Select current location or enter coordinates.
- Set a configurable radius.
- View the saved location and radius on a map or location preview.
- Enable or disable geofence monitoring.
- Test location availability and permission status.

Require confirmation before replacing a saved campus location.

### FR-03 — Geofence monitoring

Use Android's Geofencing API for entry and exit transitions. Use the Fused Location Provider for an explicit setup/verification flow where appropriate.

Requirements:
- Register a geofence only after user consent and required permissions.
- Handle permission denial, approximate location, location services disabled, and background restrictions.
- Avoid duplicate events and duplicate active sessions.
- Handle delayed, missing, or out-of-order events safely.
- Re-register geofences after reboot or app update when appropriate and permitted.
- Make tracking state visible to the user.
- Never claim geofence detection is perfectly precise or instantaneous.

### FR-04 — Campus session management

On a valid entry event:
- Check for an existing active session.
- Avoid creating duplicate active sessions.
- Record the event timestamp and available event metadata.
- Mark ambiguous events for review instead of silently treating them as certain.

On a valid exit event:
- Close the matching active session if one exists.
- Calculate duration from recorded timestamps.
- If no matching session exists, record a reviewable event rather than creating a misleading duration.

Allow the user to edit or delete a session. Preserve an indication that a record was manually edited.

### FR-05 — Subjects and timetable

Allow the user to:
- Add, edit, archive, and delete subjects.
- Store subject name and optional subject code.
- Configure weekly timetable entries and class periods.
- View upcoming and past scheduled classes.

### FR-06 — Attendance records

Allow the user to mark a scheduled subject class:
- Present
- Absent
- Cancelled

Requirements:
- Prevent accidental duplicate records for the same class occurrence.
- Support multiple periods of the same subject on one day when configured.
- Allow correction with clear confirmation.
- Store record source, such as `USER_ENTERED` or a future authorized import.
- Do not infer classroom attendance from campus location.

### FR-07 — Attendance calculations

For a subject:
`attendance percentage = present classes / (present classes + absent classes) * 100`

Cancelled classes are excluded from the denominator.

For a target percentage `T` expressed as a decimal, present count `P`, and counted classes `N`, the minimum number of consecutive additional present classes needed is:

`max(0, ceil((T * N - P) / (1 - T)))`

Handle edge cases such as a target of 100%, no counted classes, and already meeting the target. Explain assumptions in the UI.

### FR-08 — History

Provide:
- Calendar or date-based campus-session history.
- Subject attendance history.
- Filters by subject and date range.
- Clear distinction between campus sessions and academic attendance.

### FR-09 — Analytics

Show:
- Overall attendance percentage.
- Subject-wise percentages.
- Present, absent, and cancelled totals.
- Monthly trends where enough data exists.
- Classes needed to reach a configurable target, defaulting to 75%.

### FR-10 — Notifications

Optional notifications for:
- Campus entry detected.
- Campus exit detected.
- Session needs review.
- Tracking disabled because a required permission or system setting changed.

Notifications must be configurable and must not expose unnecessary sensitive location details on the lock screen.

### FR-11 — Theme

Support:
- Light
- Dark
- Follow system

Persist the user's selection.

### FR-12 — Data controls

Provide options to:
- Export records in a documented format in a future phase.
- Delete campus history.
- Delete subject and attendance data.
- Disable all location monitoring.

## 6. Non-functional requirements

- Java only; no Kotlin application source.
- XML layouts.
- MVVM with clear separation of UI, domain, and data layers.
- Room for structured local data.
- Offline-first operation.
- Accessible text sizes, contrast, and touch targets.
- No secrets or API keys committed to source control.
- Handle process death and app restarts.
- Avoid unnecessary battery use.
- Use current stable compatible dependencies, with versions pinned through the project's dependency management.
- Include database migrations when schema changes after release.

## 7. Privacy and user trust

- Explain location permission use before requesting it.
- Request permissions progressively and only when needed.
- Background location must be requested only if the chosen geofence implementation genuinely requires it, with a clear explanation.
- Do not collect or transmit location to a server in the initial version.
- Do not store a continuous location trail.
- Keep tracking visibly controllable.
- Provide a clear way to pause or disable tracking.
- Do not treat uncertain GPS evidence as confirmed presence.

## 8. Acceptance criteria for initial release

1. App launches and navigates without crashes.
2. Light, dark, and system theme modes work.
3. User can configure and edit a campus geofence.
4. App handles location permission denial gracefully.
5. Entry/exit events can create and close campus sessions without duplicates in tested scenarios.
6. Missing or ambiguous events are marked for review.
7. Campus sessions persist across app restarts.
8. User can create subjects and record class attendance manually.
9. Attendance calculations are correct and tested.
10. Campus presence is never silently converted into subject attendance.
11. User can disable tracking and delete local records.
12. Real-device testing documents known geofence limitations.

## 9. Future possibilities

Only consider after the initial release is stable:
- Timetable reminders.
- CSV export/import.
- Optional encrypted backup.
- Authorized integration with a college system, if the institution provides an approved API.
