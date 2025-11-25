# Scheduler Project Instructions

## Project Context

-   **Type**: Java Desktop Application (JavaFX 21)
-   **Language**: Java 21 (Modules enabled)
-   **Database**: SQLite (`scheduler.db` in root)
-   **Build System**: Custom PowerShell scripts (NO Maven/Gradle)
-   **Architecture**: MVC (Model-View-Controller) + DAO (Data Access Object)

## Critical Rules

1.  **NO External Dependencies**: Do not add libraries (Jackson, Gson, Lombok, etc.). Use standard Java 21 features.
2.  **JSON Parsing**: Use `scheduler.config.DefaultDataProvider.SimpleJsonParser` for all JSON operations.
3.  **Build System**: Always use `scripts/compile-scheduler.ps1` and `scripts/run-scheduler.ps1`. Do not attempt to use `mvn` or `gradle`.
4.  **JavaFX**: Use `App.setRoot("ViewName")` for navigation. FXML files reside in `src/main/resources/view/`.

## Architecture & Patterns

### Data Access (DAO Pattern)

-   **Location**: `src/main/java/scheduler/dao/`
-   **Implementation**: Direct JDBC with `PreparedStatement`.
-   **Connection**: `scheduler.db.DatabaseManager.connect()`
-   **Seeding**: `DatabaseManager.initialize()` checks for DB existence. If missing, it creates tables and seeds from `src/main/resources/data/default.json`.

### Business Logic (Service Layer)

-   **Location**: `src/main/java/scheduler/service/`
-   **Role**: Contains validation, complex logic, and transaction management.
-   **Example**: `ScheduleService.java` handles conflict detection (`validatePlacement`).

### User Interface (MVC)

-   **Views**: FXML files in `src/main/resources/view/`.
-   **Controllers**: `src/main/java/scheduler/controller/`.
-   **Initialization**: Use `@FXML public void initialize()` for setup.
-   **Event Handling**: Prefer method references in `initialize()` over FXML `onAction`.

## Data Conventions

-   **Time**: Stored as **minutes from midnight** (int). E.g., 09:00 = 540.
-   **Days**: Integers **1 (Monday) to 7 (Sunday)**.
-   **Colors**: Hex strings (e.g., "#3498db").
-   **Permissions**: Defined in `scheduler.service.Permissions` and seeded in `DatabaseManager`.

## Developer Workflows

### Build & Run

-   **Compile**: `powershell -File scripts/compile-scheduler.ps1`
    -   Compiles to `out/`, copies resources, detects JavaFX.
-   **Run**: `powershell -File scripts/run-scheduler.ps1`
    -   Runs `scheduler.app.App` with correct module path.

### Common Tasks

-   **Add New View**:
    1.  Create `ViewName.fxml` in `src/main/resources/view/`.
    2.  Create `ViewNameController.java` in `scheduler.controller`.
    3.  Link via `fx:controller`.
-   **Add New Entity**:
    1.  Create POJO in `scheduler.model`.
    2.  Create DAO in `scheduler.dao`.
    3.  Update `DatabaseManager.createTables()` and `seedData()`.

## Troubleshooting

-   **"Module not found"**: Check `scripts/env.ps1`. Ensure `JAVAFX_HOME` is set or `lib/javafx` exists.
-   **Database Issues**: Delete `scheduler.db` to force re-initialization and seeding.
-   **JSON Errors**: `default.json` syntax must be strict (parsed by `SimpleJsonParser`).
