# Scheduler Copilot Instructions

## Architecture

-   `scheduler.service.SchedulerSystem` is the hub shared by CLI (`scheduler.Main`) and JavaFX (`scheduler.ui.SchedulerApp` via `GuiLauncher`); add business logic here so both UIs stay consistent.
-   `SchedulerSystem` keeps in-memory `users/rooms/bookings/auditEntries` sourced from `scheduler.persistence.FileManager`; every mutation ends by calling the private `persist()` helper.
-   Notification hooks live inside `SchedulerSystem` and delegate to `scheduler.notification.NotificationService` (default channels: in-app queue + `EmailNotificationChannel` logger-backed stub).

## Persistence & Audit

-   `FileManager` writes to `data/scheduler.db` and on `persistAll` truncates then bulk-inserts the complete user/room/booking lists plus attendee rows; never hand it partial collections.
-   Audit entries go through `SchedulerSystem.recordAudit` → `FileManager.appendAuditEntry`; new rows land in memory at the front of `auditEntries` for UI consumption.
-   Passwords stay encapsulated on `scheduler.user.User`; `FileManager` accesses the private `password` via reflection, so renames must update both sides.
-   `SchedulerSystem.ensureDefaultAdmin()` seeds `admin/admin` whenever no admin exists—preserve it during user lifecycle changes.

## Booking & Scheduling Patterns

-   Use `scheduler.util.ConflictChecker.findConflicts` or the service wrappers before modifying time ranges; pass the existing booking ID when editing to skip self-conflicts.
-   `scheduler.model.Booking` locks `room/id` immutably and enforces `start.isBefore(end)`; adjust times via setters or reuse `createBookings` with `scheduler.model.TimeSlot` collections.
-   Recurrence helpers (`generateRecurringSlots`, `scheduler.model.RecurrencePattern`) assume chronologically ordered inputs and auto-cap indefinite ranges at 26 weeks (see CLI `collectRecurringSlots`).
-   `SchedulerSystem.listBookings` only returns all records for roles with `Role.canManageAllBookings()` or guests; others are filtered to the acting user.
-   `SchedulerSystem.summarizeRoomUsage` builds `scheduler.model.RoomUsageSnapshot` windows for analytics—reuse that pipeline when adding dashboard metrics.

## Bulk Import/Export

-   `SchedulerSystem.exportBookings` emits CSV/XLSX through `scheduler.service.bulk.BulkScheduleIO.write` with `yyyy-MM-dd HH:mm` timestamps.
-   `SchedulerSystem.importBookings` consumes CSV/XLSX via `BulkScheduleIO.read`, normalizes header variants, stages validated bookings, and reports issues through `BulkImportResult` (errors halt creation; warnings still persist). Always surface both lists to end users.

## Notifications & Attendance

-   Invitation, RSVP, update, cancellation, and reminder flows emit audit rows and call `NotificationService` methods—keep these in sync for any new booking states.
-   `NotificationService` aggregates recipients from booking owners + non-declined attendees unless explicit recipients are passed; inject a custom service in tests to capture outbound traffic.
-   `scheduler.notification.InAppNotificationChannel` stores the last N messages per user; `SchedulerSystem.clearNotifications` empties the acting user’s inbox.
-   `scheduler.service.testing.AttendeeFlowScenario` is an executable smoke test that spins up a temp DB and verifies invite/RVSP/reminder notifications: `java -cp "out;lib/sqlite-jdbc.jar" scheduler.service.testing.AttendeeFlowScenario`.

## Build & Run

-   Prefer the VS Code task **Compile Scheduler** (`scripts/compile-scheduler.ps1`); it discovers JavaFX under `$env:JAVAFX_HOME/lib`, `lib/javafx`, or `src/main/java/lib/javafx` and copies `src/main/resources` to `out/`.
-   Run the CLI with `java -cp "out;lib/sqlite-jdbc.jar" scheduler.Main`; launch the GUI by adding `--module-path <javafx-lib> --add-modules javafx.controls,javafx.fxml scheduler.ui.GuiLauncher`.
-   Remove `data/scheduler.db` to reset state; the next launch rebuilds tables and reseeds the default admin.
-   `scheduler.util.Logger` drives console output; tune verbosity via JVM property `-Dscheduler.logLevel=TRACE` or env `SCHEDULER_LOG_LEVEL`.

## Conventions

-   Extend `scheduler.Role` by updating the factory switches in both `SchedulerSystem.instantiateUser` and `FileManager.instantiateUser` mirrors.
-   Keep `serialVersionUID` values in `scheduler.model` and `scheduler.user` records untouched for serialization compatibility.
-   Follow the pattern of recording audit entries + notifications in every booking mutation to keep persistence, logs, and UI indicators aligned.
-   Prefer constructing `new FileManager(Path customDir)` over hardcoding alternate data paths when testing or scripting auxiliary tools.
