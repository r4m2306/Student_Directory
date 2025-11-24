# Scheduler Project Instructions

## Project Overview

-   **Type**: Java Desktop Application
-   **Framework**: JavaFX (FXML-based)
-   **Language**: Java 21
-   **Database**: SQLite (`scheduler.db` in root)
-   **Build System**: Custom PowerShell scripts (No Maven/Gradle)

## Architecture

-   **Pattern**: MVC (Model-View-Controller) + DAO (Data Access Object)
-   **Entry Point**: `src/main/java/scheduler/app/App.java`
-   **Data Access**: `src/main/java/scheduler/dao/` (Direct JDBC usage)
-   **Database Init**: `src/main/java/scheduler/db/DatabaseManager.java` handles schema creation and seeding.
-   **Views**: FXML files in `src/main/resources/view/`.
-   **Controllers**: `src/main/java/scheduler/controller/`.

## Build & Run Workflow

**DO NOT** use `mvn` or `gradle`. Use the provided PowerShell scripts in `scripts/`.

-   **Compile**: `scripts/compile-scheduler.ps1`
    -   Compiles all `.java` files to `out/`.
    -   Copies resources to `out/`.
    -   Requires `JAVAFX_HOME` env var or local SDK in `lib/javafx`.
-   **Run**: `scripts/run-scheduler.ps1`
    -   Runs `scheduler.app.App`.
    -   Sets up module path for JavaFX.
    -   Includes JARs from `src/main/java/lib` (e.g., SQLite JDBC).

## Key Conventions

-   **Time Representation**: Time is stored as **minutes from midnight** (integer) in the database (e.g., 07:00 = 420).
-   **Day Representation**: Days are integers **1 (Monday) to 7 (Sunday)**.
-   **FXML Loading**: Use `App.setRoot("ViewName")` to switch scenes. Do not manually create `FXMLLoader` for scene switching unless necessary.
-   **Resource Loading**: `App.class.getResource(...)` is used. Paths are relative to `src/main/resources` (e.g., `/view/MainView.fxml`).

## Database

-   **Connection**: `jdbc:sqlite:scheduler.db`
-   **Schema**: Tables `classrooms`, `sections`, `schedules`.
-   **Initialization**: `DatabaseManager.initialize()` runs on app start.

## Dependencies

-   **JavaFX**: Managed manually via module path.
-   **SQLite JDBC**: Expected in `src/main/java/lib/`.

## Common Tasks

-   **Adding a View**:
    1. Create `ViewName.fxml` in `src/main/resources/view/`.
    2. Create `ViewNameController.java` in `src/main/java/scheduler/controller/`.
    3. Link controller in FXML: `fx:controller="scheduler.controller.ViewNameController"`.
-   **Adding a Model**:
    1. Create POJO in `src/main/java/scheduler/model/`.
    2. Create DAO in `src/main/java/scheduler/dao/`.
    3. Update `DatabaseManager.java` to create table.
