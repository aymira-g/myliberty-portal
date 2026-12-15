# MyLiberty Portal — Architecture Overview (Plain English)

This document explains **how the software is built** to enforce everything in [`docs/BLUEPRINT.md`](./BLUEPRINT.md) while staying **100% free (\$0)** on Firebase's Spark Plan.

---

## 1. Big-Picture System Map

```mermaid
flowchart TD
    subgraph Android["MyLiberty Portal Android App (Kotlin + Jetpack Compose)"]
        APP["MyLibertyApp (Firebase + App Check Startup)"]
        UI["Screens: Login · Home · Timetable · ID/Kiosk · Attendance · Manage · Instructor AI"]
        VM["PortalViewModel (Single UI State)"]
        QR["QR Engine: ZXing (Badge Generator) + CameraX & ML Kit (Live Scanner)"]
        SYNC["FirebasePortalSync + GoogleSignInHelper + InstructorAiHelper"]
    end

    subgraph Firebase["Firebase Spark Free Plan (myliberty-portal-gtlo · Jakarta asia-southeast2)"]
        AUTH["Firebase Authentication (Email/Password + Google Workspace)"]
        FS["Cloud Firestore + Hardened firestore.rules"]
        AI["Firebase AI Logic (Gemini 2.5 Flash · Free Tier)"]
        AC["Firebase App Check (Play Integrity + Debug Provider)"]
    end

    APP --> AC
    UI --> VM --> SYNC
    UI --> QR
    SYNC <--> AUTH
    SYNC <--> FS
    SYNC <--> AI
```

---

## 2. Folder Structure Inside `app/src/main/kotlin/com/myliberty/portal/`

| Folder / File | What It Does (Plain English) |
| :--- | :--- |
| `MyLibertyApp.kt` | Starts Firebase and **App Check** (Play Integrity on real phones, Debug Provider on virtual phone). |
| `MainActivity.kt` | Entry point that launches the Jetpack Compose Material 3 app. |
| `model/PortalModels.kt` | Defines all 6 Gorontalo branches, 4 divisions, 14 roles, academic levels, age groups, timetables, attendance, timecards, and audit logs. |
| `core/WitaClock.kt` | Single authoritative Gorontalo clock (`Asia/Makassar` / WITA, UTC+8) so dates, times, and today's auto-selected Timetable day (`Mon`–`Sat`) stay accurate even on phones set to another timezone. |
| `auth/GoogleSignInHelper.kt` | Launches Android's native Sign-In with Google dialog (Credential Manager `GetSignInWithGoogleOption`) using your Firebase OAuth Web Client ID so users can pick or add a Google account on the spot, and clears saved credential state cleanly on sign-out. |
| `qr/QrCodeGenerator.kt` & `qr/BadgeCardExporter.kt` | Draws real scannable Badge QR images offline (ZXing) and renders print-ready `720×1120` Liberty Navy & Dark White lanyard badge PNGs shared via Android `FileProvider` (100% on-device, \$0 cost). |
| `export/AttendanceCsvExporter.kt`, `export/PayrollSummaryCalculator.kt`, `export/StaffPunctualityCalculator.kt`, `export/StorageHealthCalculator.kt`, `export/BatchOutreachFormatter.kt`, `export/RosterCsvImporter.kt`, `export/TuitionReceiptFormatter.kt`, `export/StudentProgressAnalyzer.kt`, `export/ExecutiveBranchMetricsCalculator.kt` & `export/ClassScheduleAnalyzer.kt` | Calculates Weekly/Monthly Staff Payroll Hours, **Staff Punctuality (`On Time` / `Late +Xm`)**, **Spark \$0 Storage Health & 1-Year Archive Counts**, **Open Batches Outreach promos**, Student Attendance Rates, automatic **At-Risk Student Alerts**, **Executive 6-Branch Performance Cockpit** metrics, and **Class Batch KPIs & Room/Instructor Schedule Conflict Detection** on-device (\$0), builds formula-injection-safe `.csv` spreadsheets, formats Indonesian Rupiah (`Rp`) WhatsApp tuition receipts and shareable Parent Progress Reports, and parses Excel/Sheets `.csv` rosters. |
| `qr/KioskQrCameraView.kt` | Live Kiosk camera scanner (CameraX + Google ML Kit) with Front/Back camera switcher. |
| `ai/InstructorAiHelper.kt` | Calls Gemini (`gemini-2.5-flash`) through Firebase AI Logic for class warmups & attendance recaps. |
| `data/PortalRepository.kt` & `data/PilotSeedData.kt` | Manages Kota Gorontalo pilot data (demo seed data cleanly separated in `PilotSeedData.kt`), 2-minute duplicate scan guard, Maker-Checker checks, Student Intake, and Audit Log recording. |
| `data/FirebasePortalSync.kt` & `data/OfflinePortalCache.kt` | Two-way live connector: handles Email/Password + Google logins, automatic session restoration on app reopen, free Firebase password reset emails, role/branch-scoped Firestore reads (`fetchLiveSnapshot`), 1-tap Kota Gorontalo cloud setup (`initializeKotaGorontaloCloud`), server-timestamped writes, plus local on-device caching of Timetables, Notice Board announcements, Branch Events & Holidays, Staff Tasks (staff-only privacy guarded), Kiosk PIN/sound, Light/Dark/Auto theme, and Parent-Only language preference at \$0 cost. |
| `ui/PortalViewModel.kt` & `ui/PortalViewModelOperations.kt` | Holds the live app state (`PortalUiState` with unified `PortalOverlay?` navigation) and coordinates all user actions cleanly (with operational/academic module actions modularized into `PortalViewModelOperations.kt`). |
| `ui/PortalApp.kt` | Main app shell with role-aware navigation (bottom bar on phones, side `NavigationRail` + centered content on wide tablets `>= 600dp`, `Manage` drawer item cleanly split into **Manage Directory** for Owner, **Manage Staff (HR)** for Operational Admin, and **Manage Students & Parents** for Front Office & Division Manager) and 1-tap Light/Dark/Auto theme switcher. |
| `ui/theme/*` & `ui/components/LibertyComponents.kt` | Official Liberty Navy Blue & Dark White Material 3 theme with bundled **Plus Jakarta Sans** & **Inter** fonts (`res/font/`), Light/Dark/Auto mode, and shared components (`LibertyHeroBanner`, `LibertyQuickActionTile`, `LibertyEmptyStateCard`, `LibertyMetricCard`, `LibertyStatusBadge`, `LibertyDropdown`). See [`docs/UI_LAYOUT.md`](./UI_LAYOUT.md). |
| `ui/screens/*` | All screens: `LoginScreen`, `HomeScreen` (with `ExecutiveBranchCockpit` for Owner/Director/Vice Director + active Staff Tasks preview), `TimetableScreen`, `IdAndKioskScreen` (adaptive Portrait + Landscape Tablet Split-Screen Kiosk), `AttendanceScreen`, `AdminManageScreen` (modularized into `ManagePeopleSection`, `ManageGuardiansSection`, `ManageTimetablesSection`, `StudentIntakeSection`), `ClassManagementScreen` (Class Batches, rosters, transfers & conflict radar), `OpenBatchesOutreachScreen` (Marketing & Front Office open-seat outreach + 1-tap WhatsApp promo), `BranchEventsScreen` (Holidays, Placement Tests, Workshops & Staff Meetings), `StaffTasksScreen` (Staff Tasks & Pinned Corkboard Directives), `StaffLeaveScreen` (Staff Leave with Maker-Checker No Self-Approval), `TuitionScreen` (with `DailyCashCloseSection` for Front Office end-of-day drawer checks), `TeachingMaterialsScreen` (\$0 HTTPS Lesson & Study Links), `StudentProgressScreen`, and `InstructorAiScreen`. |

---

## 3. Firebase Cloud Setup (`myliberty-portal-gtlo`)

- **Region:** `asia-southeast2` (Jakarta — closest to Gorontalo).
- **Plan:** **Spark (\$0/month)** — no Cloud Functions or paid Cloud Storage required in V1. *(Note: On Spark, exceeding a daily quota pauses that service until the next day; local timetable caching keeps daily reads very low.)*
- **Security Rules:** [`firestore.rules`](../firestore.rules) enforces:
  - **HR vs. Student/Parent Directory Split (`/users`, `/guardianLinks`, `/excuseRequests`, `/attendanceRecords`):** `owner` has full access across all 6 equal Gorontalo branches; `operational_admin` is strictly **HR (Staff & Instructors ONLY)** — may create/update ONLY non-executive employee `/users` in their assigned branch(es) and is denied all access to Student/Parent profiles, `/guardianLinks`, `/studentApplications`, `/excuseRequests`, `/attendanceRecords`, `/progressReports`, `/tuitionPayments`, `/dailyCashCloses`, and `STUDENT_ENROLLMENT_FREEZE`. Branch-scoped `front_office` and `division_manager` (plus `operational_leader` during atomic Student Intake approval) manage pure Student & Parent `/users` and `/guardianLinks` (never Employees or Executives). Safe **verified-email first-login profile claiming** (`claimedFromUid`) links pre-created `usr_*` profiles to real Firebase UIDs without escalation.
  - Class Batch Management (`/timetables`): full create/update/delete strictly restricted to `owner` (all 6 branches), branch-scoped `front_office`, and branch-scoped `operational_leader`; supports `enrolledStudentIds`, `maxCapacity`, `minQuorum`, `status`, optional `instructorUid`, and optional `substituteInstructorUid` / `substituteInstructorName`, blocks deleting any batch that still has enrolled students, and provides a narrow substitute-only update path for province-wide `instructor_leader` (`operational_admin` remains strictly denied).
  - Province-wide read on `/timetables` and `/attendanceRecords` for `instructor_leader`.
  - Maker-Checker no self-approval (`!isOwnOrClaimedUid(resource.data.staffUid)`) on `/staffTimeLogs` missed or past-day edits, with a narrow live same-day Kiosk Clock-Out allowance (`isLiveSelfKioskClockOut`) on active branch Kiosk tablets so reception staff can clock themselves out on shift end.
  - Deterministic daily timecard ID (`{staffUid}_{YYYY-MM-DD}`), server timestamps (`request.time`), and active `kioskDeviceId` verification against `/kioskDevices`.
  - Strictly append-only `/auditLogs` (updates and deletes always blocked) + root default-deny.
  - Branch Notice Board `/announcements`: create & delete strictly restricted to `owner` (any branch or `'all'`) and branch-scoped `front_office` (assigned branch only); updates disabled; read scoped to matching branch or `'all'`.
  - Student Intake `/studentApplications`: create allowed for `owner` and branch-scoped `front_office` / `division_marketing` (plus automated `scripts/FormSync.gs` Google Forms bridge via Service Account; `operational_admin` excluded) with strict email regex, length caps, and division-consistent `ageGroup`/`academicLevel`; **Approve (`PENDING → APPROVED`)** strictly restricted to `owner`, branch-scoped `division_manager`, and branch-scoped `operational_leader` (Maker-Checker — works across all 6 branches including 1-Division Manager + 1-Front Office teams) via a single atomic Firestore `WriteBatch` (student profile + optional parent profile & guardian link + optional division/age/level-matched class seat + application update, with `enrolledStudentUid` required and `APPROVED` records permanently locked); Archive (`PENDING → ARCHIVED`) and Restore (`ARCHIVED → PENDING`, clearing `archiveReason`) allowed for `owner`, `division_manager`, `operational_leader`, and `front_office` with immutable `branchId`.
  - Tuition Payments `/tuitionPayments`: **immutable receipts** (`allow update: if false`); create strictly restricted to `owner` (all 6 branches) and branch-scoped `front_office` (**`operational_admin` is explicitly excluded**), enforcing `amountDueIdr >= 1`, exact 3-way `PAID`/`PARTIAL`/`DUE` status math, and `isActiveStudentInBranch(studentUid, branchId)`; delete `owner`-only; read scoped to Executives, branch `front_office` (ordered newest-first via free `firestore.indexes.json` composite index), the student, and verified linked parents. Daily Cash Close (`/dailyCashCloses`) fetches all of today's live branch cash receipts directly from Firestore before submitting (no 150-receipt cap); branch `operational_leader`, branch `division_manager`, or `owner` (backup) verifies with Maker-Checker No Self-Approval while Executives retain province-wide read/notify visibility.
  - Academic Progress Reports `/progressReports`: **immutable term reports** (`allow update: if false`); create strictly restricted to `owner` (all 6 branches), `instructor_leader` (all 6 branches), and branch-scoped `instructor`; delete `owner`-only; read scoped to Executives, `instructor_leader`, branch `instructor` / `operational_leader` / `division_manager`, the student, and verified linked parents (`operational_admin` excluded).
  - Staff Tasks & Leader Directives `/staffTasks`: strictly **staff-only** (students & parents denied all access); Executives (`owner`, `director`, `vice_director`) can create/edit/pin/delete tasks for any branch or `'ALL'` (all 6 equal branches); Branch Task Leaders (`division_manager`, `operational_leader`, `operational_admin`, `instructor_leader`) manage tasks in their assigned branch(es); any authorized employee in scope can 1-tap complete or reopen a task (isolated update path enforcing `completedByUid == request.auth.uid`).
  - Staff Leave Requests `/staffLeaveRequests`: strictly **staff-only** (students & parents denied all access); any active employee can submit a `PENDING` request (`Sakit` / `Izin` / `Cuti` / `Dinas Luar`, Full/Half Day) and cancel it only while `PENDING`; Executives (all 6 branches) and Branch Leaders (assigned branches) can approve/reject `PENDING` requests with strict **Maker-Checker (No Self-Approval)** enforced in `firestore.rules`.
  - Front Office Daily Cash Close `/dailyCashCloses`: deterministic daily ID `{branchId}_{YYYY-MM-DD}`; strictly **Owner** (all 6 equal branches) and branch-scoped **Front Office** may create (**`operational_admin` explicitly excluded**); discrepancy requires an explanation note; Executives (`owner`, `director`, `vice_director`) may verify `SUBMITTED → VERIFIED` with strict **Maker-Checker (No Self-Approval)** enforced in `firestore.rules`.
  - Teaching Materials `/teachingMaterials`: immutable `$0` HTTPS-only links (`^https://.+`); `owner` & `instructor_leader` can publish for any branch or `'ALL'` and delete any; `instructor` publishes for assigned branch(es) and deletes own links; Students & Parents can read ONLY `STUDENTS_AND_PARENTS` links (never `INSTRUCTORS_ONLY`).
  - Branch Events & Holidays `/branchEvents`: immutable events; Executives manage any branch or `'ALL'`; `division_manager`, `operational_leader`, and `front_office` manage their assigned branch(es); Students & Parents can read ONLY `ALL_USERS` events (never `STAFF_ONLY` meetings).
