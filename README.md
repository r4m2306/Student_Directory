# Jikan · School Scheduler

Student directory and weekly class scheduler. It started as a JavaFX desktop app and now also ships as a web app in [`web/`](web/) that is hosted on Vercel.

## Web version (`web/`)

Static HTML, CSS and JavaScript with no build step and no backend. Data is seeded from the original `default.json` and saved in the visitor's browser (localStorage), so every visitor gets their own private demo.

- Sign in with `admin` / `admin`, or use **Explore as read-only guest**
- Students, sections, courses, classrooms, users and roles (full CRUD, role-based access)
- Weekly timetable with the same conflict checks as the Java version: capacity, room type, room, section and instructor clashes
- Student CSV import and export, light and dark theme, responsive layout

Run locally: open `web/index.html`, or run `npx serve web`.

### Deploy to Vercel

1. Import the GitHub repo in Vercel.
2. Set **Root Directory** to `web`, **Framework Preset** to `Other`, and leave the build command empty.
3. Deploy, then add your domain or subdomain under Settings → Domains.

### Open the website when running the project

`scheduler.app.WebLauncher` opens the hosted site in the default browser. Set `SITE_URL` in that file to your Vercel URL. The VS Code **Run (opens website)** configuration uses it.

## Desktop version (JavaFX)

Requires Java 21 and the JavaFX SDK. Use the VS Code launch configuration **Run Desktop App (JavaFX)**, or `scripts/run-scheduler.ps1`.
