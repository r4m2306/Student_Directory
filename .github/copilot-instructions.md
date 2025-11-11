# Scheduler Copilot Instructions

## Architecture Snapshot

-   `scheduler.service.SchedulerSystem` is the shared facade for the legacy `scheduler.Main` launcher and the JavaFX app (`scheduler.ui.SchedulerApp`); it loads `users/rooms/bookings/auditEntries` through `scheduler.service.Database`, caches them in memory, ensures a default `admin/admin`, and every mutator ends by calling the private `persist()` helper.
-   Role checks flow through `requirePermission`, `requireBookingCreationPermission`, and `ensureBookingAccess`; extend workflows here so the permission matrix in `scheduler.Role` stays authoritative (guests are read-only, only admins manage users and rooms).
-   Prefer adding cross-cutting logic in `SchedulerSystem` before touching UI layers so both fronts stay aligned; its constructor accepts custom `Database` and `NotificationService` instances for tests or alternative storage.
-   CLI mode is effectively a splash: `scheduler.Main` prints branding and launches JavaFX, so treat the GUI as the primary client.

## Persistence & Data Model

-   `scheduler.service.Database` wraps SQLite at `data/scheduler.db`; `persistAll` truncates users, rooms, bookings, and attendees before bulk inserts, so always provide complete collections.
-   Passwords remain encapsulated on `scheduler.user.User`; `SchedulerSystem` and `Database` reuse a cached reflection `Field`, so rename or relocate that field only with coordinated updates.
-   `Booking` holds immutable room references and swaps attendee maps via `replaceAttendees`; prepare a full `Map<String, Attendance>` instead of mutating the view returned by getters.
-   `recordAudit` writes through `Database.appendAuditEntry` and unshifts the entry into `auditEntries`, keeping consumers on a newest-first stream.

## Booking & Attendance

-   Run `ensureNoConflict` before saving slot changes; it delegates to `scheduler.util.ConflictChecker` and accepts an exclude ID to avoid self-collisions during edits.
-   `generateRecurringSlots` demands non-empty `Set<DayOfWeek>` plus ordered dates and times, returning an immutable, chronologically sorted list.
-   `cancelBookings` yields a `BulkCancellationResult` that lists `NOT_FOUND` and `NOT_MANAGEABLE` booking IDs; surface those so callers can report partial failures.
-   Every mutation should pair an audit entry with the matching notification (`notifyBookingApproved`, `notifyBookingUpdated`, `notifyBookingCancelled`, etc.) to keep history, recipients, and persistence synchronized.

## Bulk IO & Analytics

-   `SchedulerSystem.exportBookings` and `importBookings` rely on `scheduler.service.bulk.BulkScheduleIO`, supporting CSV and XLSX with header synonyms (`ROOM/START/END/BOOKED_BY_HEADER_KEYS`) and `yyyy-MM-dd HH:mm` timestamps.
-   `BulkImportResult` separates fatal `errors` from recoverable `warnings`; propagate both to the UI so validation feedback is complete.
-   Dashboard tiles come from `SchedulerSystem.getDashboardMetrics` (upcoming capped at 5, pending approvals at 8) and `summarizeRoomUsage`, which yields `scheduler.model.RoomUsageSnapshot` slices for utilization charts.
-   Conflict suggestions stem from `SchedulerSystem.suggestAlternatives`, which scans other rooms and adjacent windows; prefer reusing it over ad hoc logic.

## Notifications & Logging

-   `NotificationService` fans out through configured `NotificationChannel`s; defaults include `InAppNotificationChannel` plus `EmailNotificationChannel` (console logger). Inject a custom service in tests to capture outbound traffic.
-   Recipient resolution adds the booking owner, non-declined attendees, and the actor unless an explicit set is supplied, so provide overrides when sending reminders to a subset.
-   Use `scheduler.util.Logger` for console output; set verbosity via `System.setProperty("scheduler.logLevel", ...)` or `SCHEDULER_LOG_LEVEL`.
-   `notifyBookingReminder` requires an explicit recipient set, while other notifications derive recipients automatically.

## Build, Run, Test

-   Use VS Code task **Compile Scheduler** (`scripts/compile-scheduler.ps1`) to build; it locates the JavaFX SDK (`$env:JAVAFX_HOME`, `lib/javafx`, or `src/main/java/lib/javafx`) and copies resources into `out/`.
-   Package with **Package JAR** (`scripts/package-jar.ps1`); both tasks expect `lib/sqlite-jdbc.jar` on the classpath.
-   Launch via `java --module-path <javafx-lib> --add-modules javafx.controls,javafx.fxml -cp "out;lib/sqlite-jdbc.jar" scheduler.ui.SchedulerApp` (use `;` between classpath entries on Windows).
-   Run the integration scenario `scheduler.service.testing.AttendeeFlowScenario` with `java -cp "out;lib/sqlite-jdbc.jar" scheduler.service.testing.AttendeeFlowScenario` to exercise invite, RSVP, and reminder flows.
