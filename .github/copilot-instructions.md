# Scheduler Copilot Instructions

## Architecture Snapshot

-   `scheduler.service.SchedulerSystem` is the shared façade for the CLI (`scheduler.Main`) and JavaFX UI (`scheduler.ui.SchedulerApp` via `GuiLauncher`); add or modify workflows here so both fronts stay in sync.
-   The service keeps in-memory `users/rooms/bookings/auditEntries` loaded from `scheduler.persistence.FileManager`, ensures a default `admin/admin`, and writes every mutation through the private `persist()` helper.
-   Permission gates (`requirePermission`, `requireBookingCreationPermission`, `ensureBookingAccess`) live inside `SchedulerSystem`; reuse them to enforce role rules captured in `scheduler.Role`.
-   Notification hooks route through `scheduler.notification.NotificationService` which defaults to an in-app channel plus `EmailNotificationChannel` (logs to the console).

## Persistence & Data Model

-   `scheduler.persistence.FileManager` uses SQLite at `data/scheduler.db`; `persistAll` truncates tables then bulk-inserts complete user/room/booking collections (attendees included), so never hand it partial lists.
-   User passwords stay encapsulated on `scheduler.user.User`; `FileManager` reaches them via reflection, so renaming the field requires updates in both `FileManager` and `SchedulerSystem`.
-   Bookings own immutable room/ID references; attendees are swapped with `Booking.replaceAttendees`, so prepare full maps instead of mutating the returned view.
-   Guard against removing the final admin — `countAdmins()` and `ensureDefaultAdmin()` enforce that invariant whenever user roles change.

## Booking & Attendance

-   Always run conflict checks with `scheduler.util.ConflictChecker.findConflict` (via `ensureNoConflict`) before saving changes; when editing, pass the existing booking ID to avoid self-conflicts.
-   Recurrence helpers (`generateRecurringSlots`, `scheduler.model.RecurrencePattern`) expect chronologically sorted seeds and clamp open-ended patterns at 26 weeks; use them instead of reimplementing loops.
-   Access control combines `requireBookingCreationPermission` and `ensureBookingAccess`; `cancelBookings` returns `BulkCancellationResult` with `NOT_FOUND` / `NOT_MANAGEABLE` flags for skipped IDs.
-   Mutations must call `recordAudit` and the corresponding `NotificationService.notify*` method so audit trails, notifications, and persistence stay aligned.

## Bulk IO & Analytics

-   `SchedulerSystem.exportBookings` / `importBookings` use `scheduler.service.bulk.BulkScheduleIO`; header synonyms are captured in `ROOM/START/END/BOOKED_BY_HEADER_KEYS`, and timestamps always use `yyyy-MM-dd HH:mm`.
-   `BulkImportResult` separates `errors` (abort persistence) from `warnings` (persist anyway); surface both to the caller so the UI can display validation feedback.
-   Utilization dashboards rely on `SchedulerSystem.summarizeRoomUsage` producing `scheduler.model.RoomUsageSnapshot` slices; reuse this pipeline when extending analytics.
-   `SchedulerSystem.getDashboardMetrics` limits upcoming items to 5 and pending approvals to 8 and counts booking creations via audit log rows — keep those numbers in mind when adding new metrics.

## Notifications & Audit

-   `NotificationService` aggregates recipients from the booking owner, non-declined attendees, and the actor unless an explicit set is provided; tests can inject a custom service to capture outbound traffic.
-   In-app notifications persist per user via `InAppNotificationChannel`; use `SchedulerSystem.clearNotifications` to empty an inbox after rendering.
-   `recordAudit` writes through `FileManager.appendAuditEntry` and unshifts the result into `auditEntries`, so consumers expect newest-first ordering.
-   Cancellation flows accept optional reasons (`notifyBookingCancelled`), and reminders (`notifyBookingReminder`) require an explicit recipient set; include them when building new flows.

## Build, Run, Test

-   Prefer the VS Code task **Compile Scheduler** (`scripts/compile-scheduler.ps1`); it discovers JavaFX in `$env:JAVAFX_HOME/lib`, `lib/javafx`, or `src/main/java/lib/javafx` and copies resources into `out/`.
-   Package binaries through **Package JAR** (`scripts/package-jar.ps1`); both tasks assume `lib/sqlite-jdbc.jar` is on the classpath.
-   Run the CLI with `java -cp "out;lib/sqlite-jdbc.jar" scheduler.Main`; the JavaFX UI adds `--module-path <javafx-lib> --add-modules javafx.controls,javafx.fxml`.
-   `scheduler.service.testing.AttendeeFlowScenario` spins up a temp database and exercises invite/RSVP/reminder lifecycles: `java -cp "out;lib/sqlite-jdbc.jar" scheduler.service.testing.AttendeeFlowScenario`.

## Conventions & Extension Points

-   When introducing a new role, update the switch expressions in `SchedulerSystem.instantiateUser` and `FileManager.instantiateUser`, and leave `serialVersionUID` constants untouched.
-   Prefer `new FileManager(Path customDir)` for alternate storage during tests or tooling instead of hardcoding paths; deleting `data/scheduler.db` resets the default state.
-   Leverage existing helpers such as `describeBooking`, conflict suggestions, or `findNextAvailableSlot` before introducing new scheduling logic so both frontends get consistent behavior.
