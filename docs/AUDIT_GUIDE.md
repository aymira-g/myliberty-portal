# MyLiberty Portal — Automated Audit & Regression Guide

This guide explains how to check **MyLiberty Portal** for hidden bugs, broken rules, or architectural drift in **1 click** (completely free, \$0).

---

## How to Run the Audit Anytime
1. Open **File Explorer** to `E:\myliberty-portal`.
2. Double-click **`Run_MyLiberty_Audit.bat`**.
3. Wait ~60 seconds — you will see a simple green **`[PASS]`** or red **`[FAIL]`** scorecard across all **8 Health & E2E Gates**.

*(Tip: Run this before every major new feature or before rolling out an updated APK to Kota Gorontalo phones/tablets!)*

---

## What the 8 Automated Gates Check

| Gate | What It Verifies (Plain English) |
| :--- | :--- |
| **Gate 1 — Documentation Sync** | Confirms all 11 baseline docs (`AGENTS.md`, `README.md`, `docs/BLUEPRINT.md`, `docs/ARCHITECTURE.md`, `docs/UI_LAYOUT.md`, `docs/AUDIT_GUIDE.md`, `docs/PILOT_LAUNCH_CHECKLIST.md`, `docs/E2E_TESTING_RUNDOWN.md`, `docs/GOOGLE_FORM_BRIDGE.md`, `docs/maker-checker-schema.json`, and `docs/CHANGELOG.md`) are present and non-empty. |
| **Gate 2 — Equal Branches & \$0 Spark Guard** | Scans Kotlin code to confirm zero `"main branch"` / `"satellite branch"` wording and confirms no paid Blaze-only Firebase libraries (`firebase-storage`, `firebase-functions`) were accidentally added. |
| **Gate 3 — Architectural Drift Check** | Ensures old unused starter template files aren't creeping back into the project. |
| **Gate 4 — Firestore Security Rules Check** | Runs Firebase's official dry-run validator on `firestore.rules` to prove there are **0 compilation errors and 0 `[W]` warnings**. |
| **Gate 5 — Business-Logic Regression Tests** | Runs all **46** automated checks in `PortalGovernanceAuditTest.kt` covering: equal 6 branches, strict directory & class batch authority, province-wide Instructor Leader scope, **Maker-Checker no self-approval** (timecards, excuses, staff leave, daily cash close), 2-minute duplicate Kiosk scan guard, revoked badges, WITA clock & strict calendar date validation, CSV/Tuition/Progress/Punctuality/Outreach/Storage calculators, substitute instructor coverage, Timetable batch-roster & holiday suspension roll-call guards, and `$0` offline caching (full Timetables, Notices, Events & Holidays, Staff Tasks with shared-tablet privacy). |
| **Gate 6 — Firestore Write-Contract, WITA Clock & Release Safety** | Checks that app write payloads match `firestore.rules` (e.g., `/branches` uses `displayName`, attendance edits use `.update()` so immutable `recordedAt` isn't overwritten), verifies cloud write errors are surfaced to the user, confirms zero unguarded device-timezone `LocalDate.now()` / `LocalTime.now()` calls (everything uses `WitaClock`), and confirms Quick Pilot Preview is hidden in release builds (`BuildConfig.DEBUG` only). |
| **Gate 7 — Real Local Firestore Rules Emulator Tests** | Spins up a free local Firebase Firestore Emulator (`rules-tests/firestore.rules.test.mjs`) and executes **20 real allow/deny tests** against `firestore.rules`: `/branches` schema validation, Owner vs. Operational Admin vs. Front Office directory authority, cross-branch isolation, province-wide Instructor Leader read scope, verified `kioskDeviceId` + deterministic daily ID + server timestamp on `/staffTimeLogs`, live same-day self Kiosk Clock-Out vs. Maker-Checker past-day block, immutable `recordedAt` on `/attendanceRecords` updates, strictly append-only `/auditLogs`, `/excuseRequests` linked-parent create + Maker-Checker review, `/announcements` strictly Owner & branch Front Office, linked parent child-profile read, verified-email first-login profile claiming without escalation, `/timetables` Class Batch writes strictly for Owner, branch Front Office, and branch Operational Leader (blocking non-empty batch deletion) + narrow substitute-only update for `instructor_leader`, `/staffTasks` staff-only directives & 1-tap completion, `/staffLeaveRequests` Maker-Checker no self-approval, `/dailyCashCloses` strict Finance RBAC (Op Admin excluded) & Executive Maker-Checker verify, `/teachingMaterials` HTTPS-only links with `Instructors Only` privacy, and `/branchEvents` role/branch scoping with `STAFF_ONLY` privacy. |
| **Gate 8 — Automated 5-Flow End-to-End Sandbox Suite** | Spins up BOTH the local Firebase Auth Emulator (`9099`) and Firestore Emulator (`8088`), seeds all 5 sandbox accounts, and executes all 5 full-stack role flows (`rules-tests/e2e.sandbox.test.mjs`: Owner, Front Office, Instructor + Operational Leader + Parent, Operational Admin, Student) end-to-end — including Notice Board, Kiosk Clock-In/Arrival, Classroom Roll Call, Excuse Notes, Custom Missing Clock-Out + Maker-Checker, Guardian Link/Unlink, Saturday Timetables, Class Batches (`/timetables` Front Office & Operational Leader allowed, Op Admin blocked, non-empty delete blocked), Student Intake (`/studentApplications`), Tuition Payments (`/tuitionPayments` Op Admin blocked), Academic Progress Reports (`/progressReports`), **Staff Tasks & Directives (`/staffTasks`)**, **Staff Leave (`/staffLeaveRequests` Maker-Checker)**, **Daily Cash Close (`/dailyCashCloses` Op Admin blocked)**, **Teaching Materials (`/teachingMaterials` audience privacy)**, **Branch Events & Holidays (`/branchEvents` `STAFF_ONLY` privacy)**, Forgot Password, and Append-Only Audit Log — while your live database stays 100% untouched. |
