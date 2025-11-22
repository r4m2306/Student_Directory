# Scheduler Copilot Instructions

## Quick Orientation

-   `scheduler.service.SchedulerSystem` is the shared façade for `scheduler.Main` and `scheduler.ui.SchedulerApp`; it loads users/rooms/schedules/audit log into memory, ensures a default `admin/admin`, and accepts custom `Database`/`NotificationService` injections for tests.
-   CLI `scheduler.Main` just prints branding before launching JavaFX; treat `SchedulerApp` + `SchedulerMainView` as the primary client surface.
-   Role rules live in `scheduler.Role` and helpers (`requirePermission`, `requireBookingCreationPermission`, `ensureBookingAccess`); update them there so UI and service stay consistent.
-   `scheduler.util.Logger` gatekeeps console logging; set verbosity via `SCHEDULER_LOG_LEVEL` or the `scheduler.logLevel` system property.

## Core Services & Permissions

-   Every mutator in `SchedulerSystem` calls the private `persist()` (full rewrite via `Database.persistAll`), then records an audit entry and fires the matching notification to keep caches, DB, and UI watchers aligned.
-   `listSchedules` returns all bookings for admins/guests; other roles get owned bookings plus ones they attend (pulled into dashboards and reminders). Respect this when filtering server-side.
-   Invoke `ensureNoConflict` before saving or importing slots; it wraps `scheduler.util.ConflictChecker` with an optional `excludeId` to allow self-edits.
-   `cancelSchedules` (and other bulk actions) return `BulkCancellationResult` objects capturing `NOT_FOUND`/`NOT_MANAGEABLE` IDs—surface those partial failures in any UI or API responses.
-   `generateRecurringSlots` requires ordered dates/times and a non-empty `Set<DayOfWeek>`; it returns an immutable list already sorted chronologically for downstream dialogs.

## Persistence & Data Rules

-   `scheduler.service.Database` targets `data/scheduler.db`; `persistAll` truncates `users`, `rooms`, `schedules`, `schedule_attendees`, and `schedule_skipped_dates` before bulk inserts, so always pass complete collections.
-   Rooms embedded in `Schedule` are immutable value objects; update capacities/descriptions through `Room` mutators so existing schedules stay valid.
-   `Schedule.replaceAttendees`/`replaceSkippedDates` expect full maps/sets; never mutate the structures returned by getters.
-   Passwords are stored privately on `scheduler.user.User`; both `Database` and `SchedulerSystem` reuse a cached reflection `Field` (`USER_PASSWORD_FIELD`). Rename that field only with coordinated updates.
-   `recordAudit` writes via `Database.appendAuditEntry` and prepends the persisted entry to `auditEntries`, so consumers always see newest-first order.

## UI Patterns

-   `SchedulerApp` builds a single `SchedulerSystem` then swaps between login and dashboard scenes; centralize cross-cutting logic in the service so both the UI and tests observe the same behavior.
-   `SchedulerMainView` lazily constructs section panes (Overview, Rooms, Schedules, Timetable, Users, Notifications) and refreshes them inside `showSection`; extend those sections rather than scattering JavaFX code elsewhere.
-   `SectionContext` bundles `SchedulerSystem`, `Stage`, `User`, and a `SectionCoordinator` with callbacks (`setStatus`, `showError`, `onBookingsChanged`, etc.) so sections can trigger global refreshes safely.
-   Reuse `UIStyles` helpers (`createCard`, nav button styling, scroll wrappers) when adding panes to keep look-and-feel consistent.

## Notifications & Audit

-   `NotificationService.createDefault()` wires `InAppNotificationChannel` plus `EmailNotificationChannel` (console logger). Inject a custom service in tests to intercept outbound traffic.
-   Recipient resolution automatically includes the booking owner, non-declined attendees, and the actor unless you pass an explicit set (required for `notifyScheduleReminder`).
-   Tie every schedule/user mutation to both an audit entry and the matching notification (`notifyScheduleCreated/Updated/Cancelled`, invites, RSVP updates, reminders) so audit log, notifications, and dashboard metrics stay synchronized.
-   In-app notifications live entirely inside `InAppNotificationChannel`; `SchedulerSystem.clearNotifications` is what `SchedulerMainView` invokes for “Mark All Read”.

## Bulk IO & Analytics

-   `SchedulerSystem.exportSchedules`/`importSchedules` rely on `scheduler.service.bulk.BulkScheduleIO` with header synonyms (`ROOM`/`ROOMNAME`, `START`/`STARTTIME`, `END`, `BOOKEDBY`/`OWNER`) and `yyyy-MM-dd HH:mm` timestamps.
-   `BulkImportResult` separates blocking `errors` from recoverable `warnings`; surfaces both so users see defaults (e.g., booked-by falling back to the acting user).
-   Imports check conflicts against both persisted schedules and the staged batch before commit; keep that double-check if you introduce other bulk loaders.
-   `summarizeRoomUsage` builds `RoomUsageSnapshot`s (window minutes, occupied minutes, slices, overlap detection) consumed by the Timetable tab; reuse these snapshots for analytics or reporting.
-   `getDashboardMetrics` caps upcoming schedules at 5 and pending approvals at 8, aggregates utilization/room/user stats, and includes attendee pending counts for both owners and invitees.
-   `suggestAlternatives` surfaces alternate rooms and adjusted windows (earlier/later) for conflicts; reuse it rather than duplicating search logic in new flows.

## Build, Run, Test

-   Use VS Code task **Compile** (`scripts/compile-scheduler.ps1`) to build; it searches `$env:JAVAFX_HOME/lib`, `lib/javafx`, or `src/main/java/lib/javafx`, compiles to `out/`, and copies `src/main/resources`.
-   Package via **Package JAR** (`scripts/package-jar.ps1`); it recompiles, bundles dependencies under `build/lib`, emits `Scheduler-all.jar`, and generates `build/run-gui.bat` that wires the JavaFX module path.
-   Launch manually with `java --module-path <javafx-lib> --add-modules javafx.controls,javafx.fxml -cp "out;lib/sqlite-jdbc.jar" scheduler.ui.SchedulerApp`; `scheduler.Main` only prints branding before delegating.
-   For integration coverage, run `java -cp "out;lib/sqlite-jdbc.jar" scheduler.service.testing.AttendeeFlowScenario` to exercise invite → RSVP → reminder flows against the real `SchedulerSystem`.
