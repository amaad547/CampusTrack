# AI Coding Agent Rules — CampusTrack

These instructions apply to every AI coding session in this repository.

## 1. Project identity

- Name: CampusTrack
- Package: `com.campustrack.app`
- Platform: Android
- Language: Java only
- UI: XML
- Architecture: MVVM
- Database: Room
- Location: Google Play services Location APIs
- Initial release: Offline-first

## 2. Mandatory rules

1. Do not write Kotlin source code.
2. Do not migrate the project to Compose.
3. Do not introduce a backend unless explicitly approved.
4. Do not implement multiple development phases in one task.
5. Inspect existing code before modifying it.
6. Preserve working features.
7. Avoid unnecessary dependencies.
8. Use compatible stable dependency versions and document version choices.
9. Do not hardcode colors, dimensions, strings, or user-specific campus coordinates in layouts or business logic.
10. Keep UI, domain logic, persistence, and platform integrations separate.
11. Use background work and receivers according to Android platform constraints.
12. Never claim a feature or test works without evidence.
13. Never invent test output, build output, API behavior, or files.
14. Do not remove user data or use destructive database migrations.
15. Never commit secrets, signing keys, or private credentials.

## 3. Product integrity rules

- Campus geofence presence is not proof of classroom attendance.
- Never automatically mark every subject Present because the user entered campus.
- Do not integrate with or manipulate a college attendance system without an authorized API and explicit approval.
- Do not fake GPS coordinates or simulate presence in production.
- Do not fabricate missing exit events or session durations.
- Use Unknown or Needs Review when location evidence is uncertain.
- Clearly distinguish automatic campus events from user-entered academic attendance.

## 4. Location and privacy rules

- Explain why location is needed before requesting permission.
- Request permissions progressively.
- Request background location only if necessary for the selected implementation.
- Respect Android version-specific permission requirements.
- Do not continuously poll GPS when geofencing is sufficient.
- Do not collect a continuous location trail.
- Keep location/session data local in the initial version.
- Provide a visible tracking on/off control.
- Handle permission revocation and location services being disabled.
- Do not promise exact or instant geofence detection.
- Keep notification content privacy-conscious.

## 5. Code quality

- Use descriptive class and method names.
- Keep methods focused.
- Avoid giant Activities or Fragments.
- Use repositories for data access.
- Use transactions for operations that must be atomic.
- Validate input and handle null values.
- Avoid blocking the main thread.
- Use lifecycle-aware observers.
- Add unit tests for calculation and state-transition logic.
- Add comments for non-obvious platform behavior, not every line.

## 6. UI quality

- Follow Material Design principles.
- Support Light, Dark, and System theme modes.
- Use resources for colors, strings, dimensions, and styles.
- Include loading, empty, error, and permission states.
- Support accessible contrast and touch targets.
- Avoid clutter, excessive gradients, and decorative elements that harm usability.

## 7. Required response after each task

Report:
- Summary of implementation.
- Files created.
- Files modified.
- Dependencies added or changed.
- Build command and actual result.
- Tests run and actual result.
- Manual tests still required.
- Known limitations and unresolved issues.
- Confirmation that unrelated working code was preserved.

Stop after the requested task and wait for approval.
