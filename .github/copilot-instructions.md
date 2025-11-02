# Scheduler Copilot Instructions

## System Overview

-   `scheduler.service.SchedulerSystem` is the shared backbone for CLI (`scheduler.Main`) and JavaFX (`scheduler.ui.SchedulerApp` via `GuiLauncher`). Put new business logic here so both fronts stay in sync.
-   `SchedulerSystem` caches `users/rooms/bookings` loaded from `FileManager`; mutations tweak the in-memory lists then call the private `persist()` helper to flush.
-   `SchedulerSystem.ensureDefaultAdmin()` seeds `admin/admin` if no admin exists—respect this when touching user lifecycle code.

## Persistence

-   `scheduler.persistence.FileManager` targets SQLite at `data/scheduler.db`, recreating `users/rooms/bookings` tables on every `persistAll` (it wipes tables then bulk-inserts). Always give it the full current lists.
-   `FileManager` constructs JDBC URLs lazily and throws a descriptive error if `sqlite-jdbc.jar` is missing; keep the jar under `lib/sqlite-jdbc.jar` or adjust the classpath.
-   Passwords stay encapsulated on `scheduler.user.User`; `FileManager` reaches the private `password` via reflection. Avoid renaming the field unless you update both extractor and model.

## Roles & Access

-   `scheduler.Role` exposes booleans that gate features. Use `SchedulerSystem.requirePermission`, `requireBookingCreationPermission`, and `ensureBookingAccess` instead of ad-hoc checks.
-   `SchedulerSystem.instantiateUser` and the mirror method in `FileManager` create concrete subclasses (`Admin`, `Scheduler`, `RegularUser`, `Guest`). Extend both switches if you add a role.
-   `SchedulerSystem.listBookings` returns all bookings only for roles with `canManageAllBookings()` or guests; others get per-user filtering.

## Booking Flow

-   Use `scheduler.util.ConflictChecker.findConflicts` (or the wrapper `SchedulerSystem.findConflicts`) before creating/updating bookings; pass the booking ID to exclude self-overlaps when editing.
-   `scheduler.model.Booking` enforces immutable `room/id` and `start.isBefore(end)`; setters only touch times. Reuse `SchedulerSystem.createBookings` and `generateRecurringSlots` when adding series logic.
-   Recurring slot helpers demand ordered input: `generateRecurringSlots` validates date ranges, day-of-week sets, and default-expands indefinite ranges to 26 weeks (see CLI `collectRecurringSlots`).

## UI Patterns

-   CLI prompts live in `scheduler.Main`; reuse `promptDateTime`, `promptTime`, etc., to keep validation consistent.
-   `SchedulerApp` builds `ObservableList`-backed tables; always call `refreshRooms/refreshBookings/refreshUsers` (on the FX thread) after service mutations so views update.
-   JavaFX assets under `src/main/resources/images` are referenced with `/images/...`; the compile script copies them into `out/`.

## Build & Run

-   Use the VS Code task **Compile Scheduler** (`scripts/compile-scheduler.ps1`). It locates JavaFX (`$env:JAVAFX_HOME/lib`, `lib/javafx`, or `src/main/java/lib/javafx`), compiles with `--add-modules javafx.controls,javafx.fxml`, and syncs resources.
-   Run the CLI with `java -cp "out;lib/sqlite-jdbc.jar" scheduler.Main`. Launch the GUI by adding `--module-path <javafx-lib> --add-modules javafx.controls,javafx.fxml scheduler.ui.GuiLauncher`.
-   Delete `data/scheduler.db` to wipe state; the next boot recreates tables and reseeds the default admin.

## Working Conventions

-   Follow the existing pattern: every mutating `SchedulerSystem` method calls `persist()` before returning. If you add new mutations, do the same or you will desync memory vs. DB.
-   Keep `serialVersionUID` constants in `scheduler.model` and `scheduler.user` classes untouched to preserve serialized compatibility.
-   When altering persistence locations, prefer instantiating `new FileManager(Path customDir)` rather than hardcoding paths elsewhere.
