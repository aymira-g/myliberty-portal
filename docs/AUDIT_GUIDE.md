# MyLiberty Portal — Automated Audit & Regression Guide

This guide explains how to check **MyLiberty Portal** for hidden bugs, broken rules, or architectural drift in **1 click** (completely free, \$0).

---

## How to Run the Audit Anytime
1. Open **File Explorer** to `E:\myliberty-portal`.
2. Double-click **`Run_MyLiberty_Audit.bat`**.
3. Wait ~45 seconds — you will see a simple green **`[PASS]`** or red **`[FAIL]`** scorecard across all **7 Health Gates**.

*(Tip: Run this before every major new feature or before rolling out an updated APK to Kota Gorontalo phones/tablets!)*

---

## What the 7 Automated Gates Check

| Gate | What It Verifies (Plain English) |
| :--- | :--- |
| **Gate 1 — Documentation Sync** | Confirms `AGENTS.md`, `README.md`, `docs/BLUEPRINT.md`, `docs/ARCHITECTURE.md`, `docs/UI_LAYOUT.md`, `docs/AUDIT_GUIDE.md`, and `docs/CHANGELOG.md` are all present and up to date. |
| **Gate 2 — Equal Branches & \$0 Spark Guard** | Scans Kotlin code to confirm zero `"main branch"` / `"satellite branch"` wording and confirms no paid Blaze-only Firebase libraries (`firebase-storage`, `firebase-functions`) were accidentally added. |
| **Gate 3 — Architectural Drift Check** | Ensures old unused starter template files aren't creeping back into the project. |
| **Gate 4 — Firestore Security Rules Check** | Runs Firebase's official dry-run validator on `firestore.rules` to prove there are zero rule syntax or compilation errors. |
| **Gate 5 — Business-Logic Regression Tests** | Runs `PortalGovernanceAuditTest.kt` to automatically prove: (1) all 6 Gorontalo branches are equal, (2) only `Owner` & `Operational Admin` can manage the directory, (3) `Instructor Leader` has province-wide academic scope, (4) **Maker-Checker blocks self-approval** on missing Clock-Outs, (5) 2-minute duplicate Kiosk scans are ignored and Kiosk scans emit ONLY the exact scanned person's record (with `isStaffUpdate == true` on Clock-Out), (6) daily timecards prevent duplicate open shifts, and (7) revoked lost badges are rejected at the Kiosk. |
| **Gate 6 — Firestore Write-Contract, WITA Clock & Release Safety** | Checks that app write payloads match `firestore.rules` (e.g., `/branches` uses `displayName`, attendance edits use `.update()` so immutable `recordedAt` isn't overwritten), verifies cloud write errors are surfaced to the user, confirms zero unguarded device-timezone `LocalDate.now()` / `LocalTime.now()` calls (everything uses `WitaClock`), and confirms Quick Pilot Preview is hidden in release builds (`BuildConfig.DEBUG` only). |
| **Gate 7 — Real Local Firestore Rules Emulator Tests** | Spins up a free local Firebase Firestore Emulator (`rules-tests/firestore.rules.test.mjs`) and executes **9 real allow/deny tests** against `firestore.rules`: `/branches` schema validation, Owner vs. Operational Admin vs. Front Office directory authority, cross-branch isolation, province-wide Instructor Leader read scope, verified `kioskDeviceId` + deterministic daily ID + server timestamp on `/staffTimeLogs`, Maker-Checker no self-approval on timecards, immutable `recordedAt` on `/attendanceRecords` updates, strictly append-only `/auditLogs`, and `/excuseRequests` linked-parent create + Maker-Checker review. |
