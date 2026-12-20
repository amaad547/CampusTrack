# Architecture — CampusTrack

**Status:** Proposed architecture  
**Language:** Java  
**UI:** XML  
**Pattern:** MVVM  
**Persistence:** Room  
**Location:** Google Play services Location APIs

## 1. Architecture principles

- Keep UI code separate from business logic and persistence.
- Keep campus presence separate from academic attendance.
- Treat geofence events as best-effort signals, not unquestionable proof.
- Make local persistence the source of truth.
- Keep the first release offline-first.
- Request the minimum permissions needed.
- Make components testable and replaceable.

## 2. High-level architecture

```text
XML Views / Activities / Fragments
              |
         ViewModels
              |
       Use Cases / Domain
              |
          Repositories
          /         \
      Room DB     Android services
                   - GeofencingClient
                   - FusedLocationProviderClient
                   - Notifications
```

The UI observes state from ViewModels. ViewModels call use cases or repositories. Repositories coordinate Room and platform services.

## 3. Suggested package structure

```text
app/src/main/java/com/campustrack/app/
├── CampusTrackApplication.java
├── MainActivity.java
├── data/
│   ├── local/
│   │   ├── AppDatabase.java
│   │   ├── dao/
│   │   └── entity/
│   ├── mapper/
│   ├── repository/
│   └── preferences/
├── domain/
│   ├── model/
│   └── usecase/
├── location/
│   ├── GeofenceManager.java
│   ├── GeofenceReceiver.java
│   ├── LocationValidator.java
│   └── LocationPermissionHelper.java
├── notification/
├── ui/
│   ├── dashboard/
│   ├── attendance/
│   ├── subjects/
│   ├── analytics/
│   ├── campus/
│   ├── settings/
│   └── common/
└── utils/
```

This is a target structure. Create packages as each phase needs them; do not create dozens of empty classes.

## 4. Main components

### Application and navigation

- `CampusTrackApplication`: application-level initialization only.
- `MainActivity`: hosts top-level navigation and screen container.
- Navigation should preserve expected back-stack behavior.
- Avoid placing database, GPS, or attendance business logic in `MainActivity`.

### Data layer

Room entities represent persisted records. DAOs contain database queries. Repositories expose app-friendly operations and hide Room/platform implementation details.

Suggested DAOs:
- `CollegeLocationDao`
- `CampusSessionDao`
- `SubjectDao`
- `TimetableDao`
- `AttendanceRecordDao`

Use a Room database with explicit migrations after the first released schema. Do not use destructive migrations for real user data.

### Domain layer

Suggested use cases:
- `SaveCollegeLocationUseCase`
- `RegisterCampusGeofenceUseCase`
- `ProcessGeofenceEventUseCase`
- `StartCampusSessionUseCase`
- `CloseCampusSessionUseCase`
- `GetCampusStatusUseCase`
- `RecordSubjectAttendanceUseCase`
- `CalculateAttendancePercentageUseCase`
- `CalculateClassesNeededUseCase`

Keep calculation logic independent of Android framework classes so it can be unit tested.

### UI layer

Each feature should have:
- XML layout(s)
- Activity or Fragment as appropriate
- ViewModel
- UI state model where useful
- Adapter for RecyclerView lists where needed

Use observable state with AndroidX Lifecycle APIs, such as LiveData, if that best fits the Java implementation.

## 5. Data model proposal

These are conceptual fields; the agent may refine types and relationships before implementation.

### CollegeLocation

- `id`
- `name`
- `latitude`
- `longitude`
- `radiusMeters`
- `createdAt`
- `updatedAt`

Normally one active campus location is needed for the first release. Design the schema so multiple locations could be supported later without building that feature now.

### CampusSession

- `id`
- `entryTimestamp`
- `exitTimestamp` (nullable)
- `durationMillis` (nullable until closed)
- `status`
- `entrySource`
- `exitSource`
- `manuallyEdited`
- `createdAt`
- `updatedAt`

Do not store a continuous location history. Store only the minimum event metadata needed for troubleshooting and review.

### Subject

- `id`
- `name`
- `code` (optional)
- `isArchived`
- `createdAt`
- `updatedAt`

### TimetableEntry

- `id`
- `subjectId`
- `dayOfWeek`
- `startTime`
- `endTime`
- `periodLabel` (optional)

### AttendanceRecord

- `id`
- `subjectId`
- `timetableEntryId` (nullable if manually entered outside timetable)
- `classDate`
- `status` (`PRESENT`, `ABSENT`, `CANCELLED`)
- `source` (`USER_ENTERED`, future authorized source)
- `notes` (optional)
- `manuallyEdited`
- `createdAt`
- `updatedAt`

Use a uniqueness strategy that prevents duplicate records for a class occurrence while supporting multiple periods of one subject on the same date.

### App settings

Store small preferences separately from relational records, using SharedPreferences or another suitable Android preference mechanism. Avoid inventing a custom DataStore implementation in Java if it adds unnecessary complexity.

## 6. Geofence event flow

```text
Android geofence transition
          |
   GeofenceReceiver
          |
 Validate action and transition
          |
 Check duplicate / active session
          |
   Repository transaction
          |
       Room DB
          |
 Notification + updated UI state
```

Receiver responsibilities must remain short. Persist the event promptly and delegate heavier work safely. Do not perform long-running operations on the receiver's main thread.

Use a stable PendingIntent identity and explicit intent handling. Validate that the received event is not an error and that it matches the configured geofence.

## 7. Geofence reliability rules

- Android geofence transitions may be delayed.
- Indoor GPS and network conditions can be inaccurate.
- A transition event does not prove classroom presence.
- A device may miss an exit event.
- App force-stop behavior and OEM battery management may affect delivery.
- Background permission and notification behavior varies by Android version.

Therefore:
- Support `UNKNOWN` campus state.
- Support incomplete sessions.
- Never fabricate missing transitions.
- Provide manual correction with an audit indicator.
- Explain that campus tracking is an estimate.

## 8. Permissions

Request permissions in context.

Potential permissions, depending on implementation and Android version:
- `ACCESS_COARSE_LOCATION`
- `ACCESS_FINE_LOCATION`
- `ACCESS_BACKGROUND_LOCATION` only when required for background geofence operation and after a separate rationale flow.
- `POST_NOTIFICATIONS` on Android versions that require it.
- `RECEIVE_BOOT_COMPLETED` only if implementing justified geofence re-registration after reboot.

Do not assume that granting foreground location automatically grants background location. Follow the platform's current permission flow and Play policy requirements.

## 9. Theme architecture

Use theme resources rather than hardcoded colors.

- `values/colors.xml`
- `values/themes.xml`
- `values-night/colors.xml`
- `values-night/themes.xml`

Support Light, Dark, and System modes. Persist the user's choice and apply it consistently across activities and dialogs.

## 10. Error handling

Represent important states explicitly:
- Location permission missing.
- Background permission missing where required.
- Location services disabled.
- Geofence registration failed.
- Geofence event error.
- No configured campus.
- Campus state unknown.
- Session incomplete.
- Database operation failed.

Do not silently convert errors into successful attendance states.

## 11. Testing strategy

Unit tests:
- Attendance percentage calculations.
- Classes-needed calculations.
- Session state transitions.
- Duplicate event handling.
- Attendance record uniqueness.

Instrumented tests:
- Room persistence.
- Navigation.
- Theme switching.
- Permission-related UI states.

Real-device tests:
- Geofence entry and exit.
- App in foreground and background.
- Screen off.
- Reboot and app update behavior.
- Location services disabled.
- Approximate-only location.
- Battery optimization / OEM restrictions.

Document device model, Android version, permissions, test steps, and observed results.
