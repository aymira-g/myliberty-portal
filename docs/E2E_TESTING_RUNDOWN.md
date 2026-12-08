# MyLiberty Portal — Step-by-Step End-to-End Testing Rundown (Local Sandbox)

Use this checklist to test **every single feature and security rule** in MyLiberty Portal from start to finish — **100% safely on your PC** without touching your real live Firebase database (`myliberty-portal-gtlo`).

> [!TIP]
> **Want to run all 5 flows automatically?** Double-click **`Run_MyLiberty_Audit.bat`** in `e:\myliberty-portal`! It runs all 8 automated gates (including Gate 8: the full 5-Flow Local Auth + Firestore Sandbox Suite) and prints a PASS/FAIL summary — zero manual tapping needed.

Estimated time (manual UI walkthrough): **15–20 minutes**.

---

## Step 0: Start Your Local Sandbox (2 Minutes)

- [ ] **1.** In `e:\myliberty-portal`, double-click **`Start_Local_Sandbox.bat`**.
- [ ] **2.** Wait ~5 seconds until you see **`LOCAL SANDBOX READY!`** in the black window and your browser opens **`http://localhost:4000`**.
  - *Tip:* Click **Firestore** inside `http://localhost:4000` so you can watch every test user, scan, notice, and audit log appear live as you test!
- [ ] **3.** Open **`app-debug.apk`** on your Virtual Phone (double-click **`Open_MyLiberty_Phone.bat`**) OR install `app\build\outputs\apk\debug\app-debug.apk` on your real Android phone (connected to the same Wi-Fi).
- [ ] **4.** On the Login screen, scroll to **Local PC Sandbox (Safe E2E Testing)**:
  - On the **Virtual Phone**, leave **`10.0.2.2`** and tap **Connect to Local PC Sandbox**.
  - On a **Real Phone**, type your PC's Wi-Fi IP (shown inside the `Start_Local_Sandbox.bat` window) and tap **Connect to Local PC Sandbox**.
- [ ] **5.** Confirm the card turns green/tinted and says **`✓ Connected to Local PC Sandbox`**.

---

## Flow 1: Owner — Notice Board, People, CSV Import & Timetables (5 Minutes)

Tap **Sign In as Sandbox Owner** (`owner@sandbox.myliberty.local`).

### A. Home & Branch Notice Board
- [ ] Confirm the **Liberty Navy Hero Banner** shows `ALL 6 GORONTALO BRANCHES` and your `Owner` role pill.
- [ ] Under **Notice Board**, confirm you see *"Local Sandbox Active (Live DB Untouched)"*.
- [ ] Tap **+ Post Notice**:
  - Target Branch dropdown → pick **`All 6 Gorontalo Branches`**.
  - Title: `Exam Week Starts Monday` · Message: `Please arrive 15 minutes early.` · Check **Pin this notice to the top**.
  - Tap **Post Notice** → confirm it appears pinned at the top of the Notice Board AND appears inside `/announcements` in `http://localhost:4000`.

### B. Manage → People (Add, Search, Promote, Edit, Deactivate, Badge Print)
- [ ] Open the **Manage** tab (5th tab — only Owner & Operational Admin have this tab!).
- [ ] **Add a New Student:** Fill Name (`Budi Santoso`), Email (`budi.student@sandbox.local`), Role (`Student`), Branch (`Kota Gorontalo`), Division (`English Course`), Age Group (`Freshman`), Academic Level (`Warrior`), and tap **Create Profile & Generate QR Badge**.
  - Confirm the new profile appears in the Directory with an auto-generated `MLB-XXXX-XXXX` badge code.
- [ ] **Search:** Type `Budi` in the search box → confirm only Budi appears, then clear the search box.
- [ ] **Promote Level:** Tap **Promote Level: Warrior → Elite** on Budi → confirm his level changes to `Elite`.
- [ ] **Print Badge:** Tap **Print Badge** on Budi → confirm Android's Share/Print sheet opens with his Liberty Navy & Dark White lanyard badge PNG stamped with your official circular **MyLiberty Seal**.
- [ ] **Edit Profile:** Tap **Edit Profile** on Budi → change his name to `Budi Santoso Jr.` → tap **Save Changes** → confirm the card updates immediately.
- [ ] **Deactivate & Reactivate:** Tap **Deactivate** on Budi → confirm the popup warns that his QR badge will stop working while preserving history → tap **Deactivate** → confirm the red **`Inactive`** badge appears → tap **Reactivate** to restore him.

### C. Manage → Guardians (Verify & Unlink) + Bulk Roster CSV Import
- [ ] Open **Manage → Guardians** → verify you see the **Verified Parent–Child Links** list and can safely **Unlink** (with confirmation popup) or re-link a Parent and Student.
- [ ] Back in **Manage → People**, tap **Sample CSV** → confirm the share sheet opens with `myliberty_roster_template_*.csv`.
- [ ] *(Optional)* Save that CSV to your phone, tap **Import CSV File**, select it, and confirm the **Preview Roster Import** dialog shows the valid rows and lets you import them with 1 tap.

### D. Manage → Timetables (Add, Edit, Remove — Mon–Sat)
- [ ] Tap the **Timetables** chip at the top of `Manage`.
- [ ] Add a Saturday test class (`English Elite Sat Test`, `Sat`, `09:00`–`10:30`, `Room 105`) → confirm it appears in **Scheduled Classes** below AND under the **`Sat`** tab on `Timetable`.
- [ ] Tap **Edit Class** on it → change Room to `Room 201` → **Save Changes**.
- [ ] Tap **Remove** on it → confirm the popup and verify it is removed cleanly.

- [ ] Tap **Sign Out** in the top-right corner.

---

## Flow 2: Front Office — Branch Notice Board & Live Kiosk Scanning (4 Minutes)

Tap **Sign In as Sandbox Front Office** (`frontoffice@sandbox.myliberty.local`).

### A. Strict Notice Board Scope Check
- [ ] Confirm you **do NOT** have the `Manage` tab (only 4 bottom tabs: `Home`, `Timetable`, `ID / Kiosk`, `Attendance`).
- [ ] On **Home → Notice Board**, tap **+ Post Notice**:
  - Confirm **Target Branch** ONLY shows **`Kota Gorontalo`** (Front Office cannot post to "All 6 Gorontalo Branches"!).
  - Post a notice (`Front Desk Open at 07:30`) → confirm it appears and shows a **Remove** button.
  - Confirm Owner's `"All 6 Gorontalo Branches"` notice does **NOT** show a **Remove** button for Front Office!

### B. Kiosk Mode — Employee Clock-In/Out & Student Arrival
- [ ] Tap **Open Kiosk** from Home (or go to **ID / Kiosk** tab and tap **Enter Kiosk Mode**).
- [ ] Confirm the Top Bar and Bottom Navigation disappear.
- [ ] **Employee Clock-In & Audio Chime:** Set Employee Scan Mode to **`Clock In`**, enter or scan **`MLB-SBOX-INST`** (Sandbox Instructor) → confirm you hear the crisp **success chime** (and can toggle **Sound On / Muted** in the header) and see *"Employee Clock In Recorded"*.
- [ ] **2-Minute Duplicate Guard:** Immediately scan **`MLB-SBOX-INST`** a second time → confirm it says **"Already Recorded — Duplicate scan within 2 minutes was safely ignored"**.
- [ ] **Student Arrival:** Enter or scan **`MLB-SBOX-STU1`** (Sandbox Student) → confirm the green banner shows *"Student Check-In Recorded"*.
- [ ] **4-Digit Saved Staff Exit PIN:** Press the Android Back button or tap **Unlock / Exit** → try a wrong PIN (`0000`) → confirm Kiosk stays locked → enter **`2026`** (or your custom saved PIN) → confirm Kiosk unlocks cleanly!

- [ ] Tap **Sign Out**.

---

## Flow 3: Instructor + Operational Leader + Parent — Unified Multi-Role Flow (4 Minutes)

Tap **Sign In as Sandbox Instructor & Parent** (`instructor@sandbox.myliberty.local`).

- [ ] **Unified Home Dashboard:** Confirm ALL 3 roles (`Instructor`, `Operational Leader`, `Parent`) are active at once with **zero role switcher**:
  - You see **Open Kiosk**, **Instructor AI Helper (Gemini)**, AND **My Children (Parent View)** showing `Sandbox Student (Master)`!
- [ ] **Class-by-Class Classroom Roll Call:**
  - Open **Timetable** tab → select **`Mon`** → tap **`English Course — Master (Sophomore)`**.
  - Confirm `Sandbox Student (Master)` appears in the roster AND shows the clue **`✓ Scanned at Front Office Kiosk`** from Flow 2!
  - Tap **`Mark All Unmarked as Present`** (or tap **`Present`**) → confirm the tally updates to `1 Present` and saves to Firebase.
- [ ] **Parent Digital Excuse Note + Maker-Checker Self-Approval Block:**
  - Open **Attendance** tab → under **Submit Absence / Excuse Note (Parent)**, confirm the **Student / Child** dropdown shows `Sandbox Student (Master)`.
  - Type reason `Dentist appointment` → tap **Send Excuse Note for Admin Approval**.
  - Confirm the excuse note appears in the queue!
  - *(Notice: Because this account is NOT Owner/Op Admin, they cannot approve their own excuse note.)*

- [ ] Tap **Sign Out**.

---

## Flow 4: Operational Admin — Excuse Approval, Payroll Summary & Permission Guards (3 Minutes)

Tap **Sign In as Sandbox Op Admin** (`admin@sandbox.myliberty.local`).

- [ ] **Notice Board Restriction:** On **Home**, confirm Operational Admin does **NOT** see **+ Post Notice** (strictly Owner & Front Office only!).
- [ ] **Approve Parent Excuse Note & Custom Clock-Out Fix:** Open **Attendance** tab → approve the pending `Dentist appointment` note, and if a missed Clock-Out is listed, tap **Fix Clock-Out...** to test entering a custom time (`15:30`), previewing the calculated Payroll shift hours, and entering a reason for the **Append-Only Audit Log**.
- [ ] **Weekly / Monthly Payroll & Attendance Summary:**
  - At the top of **Attendance**, test switching the **Report Period** dropdown (`Today`, `This Week (Mon–Sun)`, `This Month`).
  - Confirm the 2×2 metric cards (**Staff Hours**, **Missing Clock-Outs**, **Student Rate**, **Absent / Excused**) update instantly.
  - Tap **Export This Month Payroll Summary CSV** → confirm Android's Share sheet opens with the `.csv` report.
- [ ] **Executive Protection Guard:** Open **Manage → People** → confirm `Sandbox Owner` does **NOT** show `Edit Profile` or `Deactivate` buttons (Operational Admin cannot touch Executives!).

- [ ] Tap **Sign Out**.

---

## Flow 5: Student — Read-Only View & Offline Cache Check (2 Minutes)

Tap **Sign In as Sandbox Student (Master)** (`student@sandbox.myliberty.local`).

- [ ] Confirm **Home** shows the student's division/age/level (`English Course · Sophomore · Level: Master`) and the **Notice Board** (read-only).
- [ ] Open **ID / Kiosk** → confirm their personal scannable QR badge (`MLB-SBOX-STU1`) is displayed clearly (no Kiosk Mode button).
- [ ] Open **Timetable** → confirm you see the green/navy caption **`Offline copy saved on this phone · ... WITA`** and tapping a class does **NOT** open Instructor Roll Call.
- [ ] **Offline Test:** Turn on **Airplane Mode** (or disable Wi-Fi) on your phone → confirm the orange/red **Offline Banner** appears at the top AND you can still browse **Timetable** and **Home Notice Board** without any errors!
- [ ] Turn Wi-Fi back on.

---

## Step 6: Finish & Clean Up

- [ ] Close the **`Start_Local_Sandbox.bat`** window on your PC.
- [ ] All fake sandbox users, scans, notices, and audit logs disappear automatically — your real **`myliberty-portal-gtlo`** database remains **100% clean and untouched**.

---

## Pre-Launch Review: Automated vs. Manual Sign-Off

Use this summary to see at a glance what is **already verified automatically on your PC** and the **5 quick physical-phone checks** that still need a manual tap before launching to real staff.

### Already Covered Automatically (`Run_MyLiberty_Audit.bat` — All 8 Gates)
- [x] **All 5 Role Flows End-to-End** (Owner, Front Office, Instructor + Leader + Parent, Operational Admin, Student) against real local Auth & Firestore Emulators.
- [x] **All Live Firestore Security Rules (20 Emulator Tests + 5 Full-Stack E2E Flows):** `/branches`, `/users` (including verified-email auto-claiming), `/guardianLinks`, `/timetables` (Class Batches strictly Owner, Front Office & Operational Leader with non-empty delete guard + narrow substitute-only update for Instructor Leader), `/kioskDevices`, `/attendanceRecords`, `/staffTimeLogs` (same-day live self Kiosk Clock-Out + Maker-Checker past-day block), `/auditLogs`, `/excuseRequests`, `/announcements`, `/studentApplications`, `/tuitionPayments` (Owner & Front Office only — Op Admin excluded), `/progressReports`, `/staffTasks` (staff-only directives & 1-tap completion), `/staffLeaveRequests` (Maker-Checker no self-approval), `/dailyCashCloses` (strict Finance RBAC, Op Admin excluded, Executive Maker-Checker verify), `/teachingMaterials` (`$0` HTTPS links with `Instructors Only` privacy), and `/branchEvents` (Holidays, Placement Tests & `STAFF_ONLY` meetings).
- [x] **Strict Governance & Anti-Tampering** (Maker-Checker no self-approval on timecards, excuses, staff leave & daily cash closes, Executive protection, Notice Board strictly Owner & branch-scoped Front Office, Append-Only Audit Log).
- [x] **Business Logic & Calculations** (Weekly/Monthly Payroll Hours & Student Attendance Rate math, 2-minute duplicate scan guard, WITA Gorontalo timezone lock, CSV formula-injection safety, Bulk CSV Roster Import duplicate/governance checks, Offline Timetable & Notice Cache round-trip).
- [x] **Release Safety** (Equal-branch naming guard, \$0 Spark Plan guard, `BuildConfig.DEBUG`-only demo/sandbox isolation, zero git-tracked signing keys).

### Still Needs Manual Real-Phone Check (3 Minutes Before Going Live)
- [ ] **1. Physical Camera QR Scanning:** Test rear & front camera focus on a real printed/screen QR badge in Kiosk Mode (plus landscape split-screen if using a Front Office tablet).
- [ ] **2. Real Google Workspace Sign-In Popup:** Tap **"Continue with Google Workspace"** on a real phone with Google Play Services to confirm the Google account picker signs in cleanly.
- [ ] **3. Live Instructor AI Helper (Gemini):** Tap **"Generate Warmup"** once on a real phone to confirm Gemini responds cleanly with Firebase App Check active *(does not write to your database)*.
- [ ] **4. Android Share / Print Sheets (PNG Badge, WhatsApp Receipt, Progress Report & CSV):** Tap **Print Badge**, **Send Receipt via WhatsApp**, **Share Report**, and **Export Payroll Summary CSV** once to visually inspect the **SPA Royal Blue (`#1A3A8F`)** lanyard badge PNG and confirm WhatsApp/Share sheets open cleanly.
- [ ] **5. Visual Polish, Pull-to-Refresh, Class Batches & Auto-Session Restore:** Confirm the **SPA Royal Blue (`#1A3A8F`)** splash & theme, **Home 2-column Workspace Grid** (`Class Batches`, `Student Intake`, `Tuition`, `Progress & Alerts`, `Instructor AI`), **Executive 6-Branch Cockpit** (Owner only), **swipe-down Pull-to-Refresh**, **Bright QR Scan**, and **Auto-Session Restore** all feel crisp and smooth on your actual phone.

---

## Ready for Production?

Once every checkbox above passes to your satisfaction:
1. Run **`Run_MyLiberty_Audit.bat`** and verify **`8 PASSED / 0 FAILED`** (which now automatically runs all 7 governance/rules gates PLUS the 5-Flow End-to-End Sandbox Suite!).
2. Share **`app\build\outputs\apk\release\app-release.apk`** (signed production build — zero debug/sandbox menus, strictly HTTPS, Play Integrity App Check active) with your Kota Gorontalo team!
