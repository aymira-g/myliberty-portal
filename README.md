# MyLiberty Portal (Android App)

**MyLiberty Portal** is the unified Android app for MyLiberty across all **6 Gorontalo branches** (`Asia/Makassar` / WITA), piloted first at **Kota Gorontalo**.

It is designed around two core principles:
1. **Plain Language First** — Every guide, screen, and doc is written in clear, everyday English.
2. **\$0 Free-Tier Build** — Built with 100% free Google tools (Kotlin, Jetpack Compose, CameraX, ML Kit, ZXing) and **Firebase Free Spark Plan** (`myliberty-portal-gtlo`, no credit card required).

---

## Quick Start (How to Run the App)

### On Your Windows PC (Virtual Android Phone)
1. Open **File Explorer** to `E:\myliberty-portal`.
2. Double-click **`Open_MyLiberty_Phone.bat`**.
3. Wait ~30–60 seconds — it boots the virtual phone, automatically installs the newest app build (`app-debug.apk`), and opens **MyLiberty Portal**.

### On Your Windows PC (1-Click Local Firebase Sandbox — Safe End-to-End Testing)
1. **Automated 1-Click 8-Gate Audit & E2E Test (~60 seconds):** Double-click **`Run_MyLiberty_Audit.bat`** — automatically checks all governance rules, 41 Kotlin unit tests, 19 live Firestore rules emulator tests, AND all 5 full-stack role flows (Owner, Front Office, Operational Leader, Instructor + Parent, Op Admin, Student — including Tasks, Staff Leave, Daily Cash Close, Teaching Materials, and Branch Events) against local Auth + Firestore Emulators without touching your live database!
2. **Interactive Sandbox Testing:** Double-click **`Start_Local_Sandbox.bat`** — starts the local Firebase Emulator on your PC, seeds 5 sandbox accounts (password `sandbox123`), and opens `http://localhost:4000`. Then open `app-debug.apk` (Virtual Phone or real phone on the same Wi-Fi) and tap **Connect to Local PC Sandbox** (`10.0.2.2` or your PC's Wi-Fi IP).
3. **Visual Maker-Checker Workflow Designer (Offline \$0):** Double-click **`maker-checker-designer.bat`** — opens an interactive visual flowchart & matrix board in your browser where you can drag workflow cards, edit Maker/Checker roles, connect arrows, add sticky notes, and save directly to `docs/maker-checker-schema.json`.

### On a Real Android Phone (Production Pilot APK)
1. Download the newest signed release APK from **[GitHub Releases (`v1.0.0-pilot`)](https://github.com/aymira-g/myliberty-portal/releases/latest)** (1-tap link you can share in your staff WhatsApp group!) — or copy `app\build\outputs\apk\release\app-release.apk` directly to your Android phone or Front Office Kiosk tablet.
2. Tap the file on your phone to install and open **MyLiberty Portal** (version shown at the bottom of the **`☰`** sidebar).
*(For local testing with Quick Pilot Preview accounts, use `app\build\outputs\apk\debug\app-debug.apk`.)*

---

## Key Features Built in V1 (Kota Gorontalo Pilot)
- **Email/Password + Google Workspace Sign-In with Automatic First-Login Profile Linking** (native Android Credential Manager + Firebase Auth — when a teacher, parent, or newly approved student signs in with a verified Google email for the first time, the app automatically links their admin-created profile, roles, QR badge, and history at \$0 cost).
- **Single Unified Multi-Role Dashboard + Branch Notice Board** — Employees with multiple roles (e.g., Instructor + Operational Leader + Parent) see all their tools (Kiosk, Instructor AI, My Children, Timecards) on **one unified Home screen** simultaneously — zero role switching required. Includes a **Notice Board** where strictly **Owner** (any branch or **All 6 Gorontalo Branches**) and **Front Office** (their assigned branch) can post, pin, and remove announcements.
- **Physical Badge QR + Printable Lanyard Card Exporter** — Every student and employee has an unguessable QR code (`MLB-XXXX-XXXX`) with lost-badge Revoke & Reissue, plus a 1-tap **"Share / Print Lanyard Badge PNG"** button (Owner & Operational Admin) that generates a crisp Liberty Navy & Dark White lanyard card ready to print or share.
- **Unified Branch Kiosk Mode (Screen-Level PIN Exit Guard)** — Live on-device camera QR scanner (Front & Back camera toggle) for Employee Clock-In/Out and Student Check-In, with a 4-digit Staff Exit PIN guard (pair with Android App Pinning on reception tablets), 2-minute duplicate scan protection, and a 4-second auto-clearing visual verification screen for Front Office.
- **Timetables, Class-by-Class Roll Call, Weekly/Monthly Payroll Summary, Staff Punctuality & CSV Export** — Tap any class in **Timetable** (Instructors/Ops) for 1-tap **Classroom Roll Call** with Front Office arrival & approved excuse clues, view **Today / This Week / This Month** Staff Hours, **Staff Punctuality (`On Time` / `Late +Xm` with 15-min pre-class Instructor cutoff & 08:00 WITA branch shift cutoff)**, Missing Clock-Outs, and Student Attendance Rates per branch (100% on-device, \$0 Spark Plan), **Maker-Checker (no self-approval)** on timecard fixes and parent excuse approvals, 1-tap **Payroll & Attendance CSV spreadsheet export**, and an **Append-Only Audit Log**.
- **In-App Admin Management (`Manage` Tab) & Student Intake Cockpit** — Strictly restricted to **Owner** and **Operational Admin** for directory writes (`People` · `Guardians` · `Timetables` · `Intake`), with a **Student Intake & Admissions** shortcut on **Home** for **Front Office** and **Division Marketing** to log walk-in inquiries, detect duplicates, send 1-tap WhatsApp messages, and hand off to Owner/Op Admin for 1-tap placement, QR badge generation, and parent linking. Includes **1-Tap Bulk Roster CSV Import**, live **Directory Search**, 1-tap **Student Level Promotion (`Warrior → Epic`)**, lost-badge **Reissue**, and **1-Tap Kota Gorontalo Cloud Setup**.
- **Tuition Payments, 1-Tap WhatsApp Digital Receipts & Daily Cash Close** — Strictly restricted to **Owner** (all 6 branches) and branch-scoped **Front Office** (`Operational Admin` is explicitly excluded) to record Cash, Bank Transfer, or QRIS tuition payments with `Paid` / `Partial` / `Due` Indonesian Rupiah (`Rp`) tracking, immutable receipts (`/tuitionPayments`), 1-tap **Send Receipt via WhatsApp** (or Share sheet), 1-tap **Finance CSV Export**, and an end-of-day **Daily Cash Close** drawer check (`/dailyCashCloses`) that auto-sums today's cash receipts, flags shortages/surpluses, and requires **Maker-Checker Executive verification**. Students and verified linked parents can view their own receipts.
- **Academic Progress Reports & "At-Risk" Student Alerts** — Instructors, Instructor Leaders, and Owner can log quick **Speaking / Listening / Reading / Writing** scores (0–100) + teacher notes (`/progressReports`), automatically flagging **"At-Risk" students** (low score `< 65%` or low attendance `< 75%` / 14+ days without check-in) for leaders, with 1-tap **Share Report** and instant visibility for Students and verified linked Parents.
- **Executive 6-Branch Performance Cockpit** — Strictly for **Owner**, **Director**, and **Vice Director** (`Operational Leader` is explicitly excluded) right on **Home**: displays a 5-second **Bottleneck Radar** (missing Clock-Outs, At-Risk students, pending Intake, partial/due Tuition, pending Excuses) with 1-tap jump chips plus side-by-side live health cards for all **6 equal Gorontalo branches** at \$0 cost.
- **Integrated Class Batch Management (`Class Batches` in `☰` Sidebar)** — Strictly managed by **Owner** (all 6 branches), branch-scoped **Front Office**, and branch-scoped **Operational Leader** directly on `/timetables`: tracks exact student rosters (`enrolledStudentIds`), **Max Capacity** & **Min Quorum** seat bars, 1-tap **Enroll / Remove / Transfer**, automatic on-device **Room & Instructor Conflict Detection**, and blocks deleting non-empty batches (while keeping `Warrior → Epic` levels strictly protected).
- **Staff Tasks & Leader Directives (`Tasks & Directives` in `☰` Sidebar)** — Staff-only operational checklist & pinned Corkboard directives (`/staffTasks`, students & parents excluded). Executives (`Owner`, `Director`, `Vice Director`) can issue province-wide (`All 6 Branches`) or branch directives; Branch Leaders (`Division Manager`, `Operational Leader`, `Operational Admin`, `Instructor Leader`) assign tasks to all branch staff, specific roles, or individual staff members with priorities (`Normal` / `High` / `Urgent`), due dates, and 1-tap staff completion with Audit Trail logging.
- **Staff Leave & Day-Off Requests (`Staff Leave` in `☰` Sidebar)** — Staff-only leave workflow (`/staffLeaveRequests`, students & parents excluded) supporting Indonesian categories (**Sakit**, **Izin**, **Cuti**, **Dinas Luar**), Full-Day or Half-Day (Morning/Afternoon) portions, and strict **Maker-Checker (No Self-Approval)** enforced in both UI and `firestore.rules`.
- **Teaching Materials & Study Links (`Teaching Materials` in `☰` Sidebar)** — Share official Google Drive, Slides, PDF, Worksheet, and YouTube HTTPS links (`/teachingMaterials`, 100% **\$0** — no paid storage needed) organized by Division and `Warrior → Epic` level, with **Instructors Only** privacy for answer keys and **Students & Parents** study links.
- **Open Batches & Marketing Outreach (`Open Batches` in `☰` Sidebar)** — 100% on-device (**\$0** extra reads) outreach board for Marketing, Front Office, Operational Leader, and Executives showing open seats in active Class Batches (prioritizing under-quorum classes) with 1-tap WhatsApp / social promo text sharing.
- **Branch Events & Holiday Calendar (`Events & Holidays` in `☰` Sidebar)** — Post holidays (with optional **No Classes** flag), placement tests, workshops, competitions, and `Staff Only` meetings (`/branchEvents`, **\$0** Spark Plan) across **All 6 Equal Gorontalo Branches** (`Owner`/Executives) or a specific branch (`Division Manager`, `Operational Leader`, `Front Office`), with strict `Staff Only` privacy enforced in `firestore.rules`.
- **Two-Way Live Firebase Sync + Offline Timetable & Notice Cache** — Automatically loads live directory, timetables, announcements, attendance, timecards, and audit logs from Firestore on sign-in, caches Timetables and the Notice Board locally on the phone (`OfflinePortalCache`) so students, parents, and staff can still check schedules and notices offline with zero extra reads, plus a 1-tap Top Bar **Refresh** button.
- **Instructor AI Helper (Gemini)** — Powered by Firebase AI Logic (`gemini-2.5-flash`, free tier) for 5-minute class warmups (`Warrior → Epic` & Kids Division) and attendance summaries.
- **Security Hardened** — Live `firestore.rules` + **Firebase App Check** (Play Integrity + Debug provider).

---

## Project Documentation (`docs/`)
- **[docs/BLUEPRINT.md](docs/BLUEPRINT.md)** — Authoritative MyLiberty organization baseline, roles, governance & attendance rules.
- **[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)** — Plain-language overview of how the Android app, Kiosk, Firebase, and security rules work together.
- **[docs/UI_LAYOUT.md](docs/UI_LAYOUT.md)** — Official Liberty Navy & Dark White brand theme, bundled typography, spacing, shared components, and Phone Portrait vs. Tablet Navigation Rail & Kiosk Split-Screen layout rules.
- **[docs/AUDIT_GUIDE.md](docs/AUDIT_GUIDE.md)** — How to run the 1-click **8-Gate Automated Audit** (`Run_MyLiberty_Audit.bat`) including live local Firestore Security Rules Emulator tests AND the 5-Flow End-to-End Auth + Firestore Sandbox Suite.
- **[docs/E2E_TESTING_RUNDOWN.md](docs/E2E_TESTING_RUNDOWN.md)** — Complete 15-minute plain-language checkbox walkthrough to test every role and feature end-to-end in the Local PC Sandbox without touching the live database.
- **[docs/GOOGLE_FORM_BRIDGE.md](docs/GOOGLE_FORM_BRIDGE.md)** — 3-minute plain-language guide to connect your existing Google Registration Form (`scripts/FormSync.gs`) straight into the Android app's **Intake → Pending** tab at \$0 cost.
- **[docs/PILOT_LAUNCH_CHECKLIST.md](docs/PILOT_LAUNCH_CHECKLIST.md)** — 5-minute plain-language checklist to launch the live Kota Gorontalo pilot on real Android phones & Front Office tablet.
- **[docs/CHANGELOG.md](docs/CHANGELOG.md)** — Proper chronological record of every development milestone.

> [!IMPORTANT]
> **Mandatory Documentation Sync Rule:** Whenever any feature, role, branch rule, database structure, or security rule is added or changed, **all relevant documentation files (`README.md`, `docs/BLUEPRINT.md`, `docs/ARCHITECTURE.md`, and `docs/CHANGELOG.md`) MUST be updated in the same commit** so the project baseline and development history never drift out of sync.
