# Scheduler Project Instructions

## Project Overview

-   **Type**: Java Desktop Application (JavaFX)
-   **Language**: Java 21
-   **Database**: SQLite (`scheduler.db` in root)
-   **Build System**: Custom PowerShell scripts (No Maven/Gradle)
-   **Architecture**: MVC (Model-View-Controller) + DAO (Data Access Object)

## Core Architecture

-   **Entry Point**: `src/main/java/scheduler/app/App.java` - Initializes DB and loads main view.
-   **Data Access**: `src/main/java/scheduler/dao/` - Direct JDBC implementation.
-   **Business Logic**: `src/main/java/scheduler/service/` - Contains validation and complex logic.
-   **Database**: `src/main/java/scheduler/db/DatabaseManager.java` - Handles schema creation and data seeding.
-   **Views**: FXML files in `src/main/resources/view/`.
-   **Controllers**: `src/main/java/scheduler/controller/` - Handle UI logic and bridge View-Service-DAO.

## Build & Run Workflow

**DO NOT** use `mvn` or `gradle`. Use the provided PowerShell scripts in `scripts/`.

-   **Compile**: `scripts/compile-scheduler.ps1`
    -   Compiles `.java` files to `out/`.
    -   Copies resources.
    -   Auto-detects JavaFX in `JAVAFX_HOME`, `lib/javafx`, or `src/main/java/lib/javafx`.
-   **Run**: `scripts/run-scheduler.ps1`
    -   Runs `scheduler.app.App`.
    -   Sets up module path for JavaFX.

## Key Conventions

### Data Representation

-   **Time**: Stored as **minutes from midnight** (integer). E.g., 09:00 = 540.
-   **Days**: Integers **1 (Monday) to 7 (Sunday)**.
-   **Colors**: Hex strings (e.g., "#3498db").

### Data Persistence & Seeding

-   **Runtime DB**: SQLite (`scheduler.db`). Created automatically if missing.
-   **Seed Data**: `src/main/resources/data/default.json`.
-   **JSON Parsing**: Uses custom `scheduler.config.DefaultDataProvider.SimpleJsonParser`. **Do not** introduce Jackson or Gson dependencies.

### JavaFX Patterns

-   **Navigation**: Use `App.setRoot("ViewName")` to switch scenes.
-   **Resource Loading**: `App.class.getResource(...)` relative to `src/main/resources`.
-   **Controller Initialization**: Use `@FXML public void initialize()` for setup.
-   **Event Handling**: Prefer method references or lambdas in `initialize()` over FXML `onAction` attributes for complex logic.

### Database & DAO

-   **Connection**: `jdbc:sqlite:scheduler.db`.
-   **Pattern**: DAOs handle all SQL. Services use DAOs. Controllers use Services (for logic) or DAOs (for simple reads).
-   **Seeding**: `DatabaseManager.initialize()` checks for DB existence and seeds if missing.

## Common Tasks

-   **Adding a View**:
    1.  Create `ViewName.fxml` in `src/main/resources/view/`.
    2.  Create `ViewNameController.java` in `src/main/java/scheduler/controller/`.
    3.  Link in FXML: `fx:controller="scheduler.controller.ViewNameController"`.
-   **Adding a Model**:
    1.  Create POJO in `src/main/java/scheduler/model/`.
    2.  Create DAO in `src/main/java/scheduler/dao/`.
    3.  Update `DatabaseManager.createTables()` and `seedData()`.
    4.  Update `DefaultDataProvider` and `default.json` if seeding is needed.
-   **Scheduling Logic**:
    -   See `SchedulerController.java` for drag-and-drop implementation.
    -   See `ScheduleService.java` for conflict detection (`validatePlacement`).

## Troubleshooting

-   **"Module not found"**: Check `scripts/env.ps1` logic. Ensure `JAVAFX_HOME` is set or `lib/javafx` exists.
-   **Database Errors**: Delete `scheduler.db` to trigger a fresh re-initialization and seeding.
-   **JSON Errors**: Check `default.json` syntax. The custom parser is strict.
