# MyLiberty Portal — 6 Equal Gorontalo Branches Rollout Plan

A plain-language playbook for rolling out **MyLiberty Portal** cleanly across all **6 equal Gorontalo branches** (`Asia/Makassar` / WITA) at **\$0 cost** on Firebase's free Spark Plan.

---

## 1. Branch Staffing Reality (All 6 Equal Branches)

All 6 Gorontalo branches are equal in the system — never "main" vs. "satellite":

| Branch (`branchId`) | Team Roster & Divisions |
| :--- | :--- |
| **Kota Gorontalo** (`kota_gorontalo`) | Full roster & all 4 divisions (`English Course`, `Kids Course & Kindergarten`, `TOEFL`, `Professional School`) — includes `Operational Leader`, `Operational Admin` (HR), `Division Manager`, `Front Office`, `Instructors`, `Marketing`, `Janitor`. |
| **Kabupaten Gorontalo** (`kab_gorontalo`) | Lean Course team: **1 Division Manager** + **1 Front Office** + **Multiple Instructors**. |
| **Kabupaten Bone Bolango** (`kab_bone_bolango`) | Lean Course team: **1 Division Manager** + **1 Front Office** + **Multiple Instructors**. |
| **Kabupaten Boalemo** (`kab_boalemo`) | Lean Course team: **1 Division Manager** + **1 Front Office** + **Multiple Instructors**. |
| **Kabupaten Pohuwato** (`kab_pohuwato`) | Lean Course team: **1 Division Manager** + **1 Front Office** + **Multiple Instructors**. |
| **Kabupaten Gorontalo Utara** (`kab_gorontalo_utara`) | Lean Course team: **1 Division Manager** + **1 Front Office** + **Multiple Instructors**. |

---

## 2. Clean Role Split Across Every Branch

To make every single branch self-sufficient while keeping **Maker-Checker (No Self-Approval)** airtight:

| Daily Task | Who Does It (Maker) | Who Approves / Checks It (Checker) | Notes |
| :--- | :--- | :--- | :--- |
| **Staff & Instructor Accounts (HR)** | `Owner` or `Operational Admin` (HR) | Executives (`Owner`, `Director`, `Vice Director`) for deactivation | `Operational Admin` is **strictly HR** (non-executive staff only — zero Student/Parent access). |
| **Student & Parent Profiles + Guardian Links + Badges** | `Owner`, branch `Front Office`, or branch `Division Manager` | Audit Trail logged automatically | Strictly Student & Parent accounts only (cannot edit/deactivate Staff or Executives). |
| **New Student Intake** | `Front Office` or `Division Marketing` (or Google Form) | Branch `Division Manager`, branch `Operational Leader`, or `Owner` | Atomic 1-tap enrollment creates Student + Parent + Guardian Link + QR Badge! |
| **Class Batches & Timetables** | `Owner`, branch `Front Office`, or branch `Operational Leader` | Conflict Radar checks rooms & teachers automatically | `Instructor Leader` can assign temporary substitutes across all 6 branches. |
| **Tuition Receipts & Daily Cash Close** | `Front Office` (or `Owner`) | Branch `Division Manager`, branch `Operational Leader`, or `Owner` (backup) | Executives (`Owner`, `Director`, `Vice Director`) receive province-wide visibility; HR `Operational Admin` excluded. |
| **Parent Absence Excuse Notes** | Verified linked `Parent / Guardian` | `Front Office`, `Division Manager`, `Operational Leader`, or `Owner` | Strict No Self-Approval if a staff member is also a parent. |
| **Student Enrollment Freeze** | `Front Office` (or `Owner`) | Branch `Division Manager`, branch `Operational Leader`, or `Owner` | Frees active class seat while preserving roster history. |
| **Staff Leave & Missed Clock-Outs** | Any Employee | Different branch leader (`Division Manager`, `Operational Leader`, `Operational Admin`, `Instructor Leader`) or Executive | Strict No Self-Approval enforced in app + `firestore.rules`. |

---

## 3. Recommended 3-Wave Rollout Schedule

### Wave 1 — Kota Gorontalo Full Pilot (2 Weeks)
1. **Fresh Clean Start (if needed before Wave 1):** If pilot test data is messy, Owner can cleanly wipe test documents in Firebase Console (`users`, `timetables`, `attendanceRecords`, `staffTimeLogs`, `studentApplications`, `tuitionPayments`, `dailyCashCloses`, `approvalRequests`, `excuseRequests`, `progressReports`, `staffTasks`, `staffLeaveRequests`, `auditLogs`), keep only the Owner account, and tap **Initialize All 6 Branches in Cloud** inside **Manage Directory**.
2. Share the signed production APK (`app-release.apk`) from GitHub Releases to Kota Gorontalo staff.
3. Import real Kota Gorontalo Staff (`Owner` / HR `Operational Admin` via CSV) and Students/Parents (`Front Office` / `Division Manager` via CSV or Intake).
4. Set up the reception Kiosk tablet (`kiosk_kota_gorontalo_fo`) with Android App Pinning + 4-digit Kiosk Exit PIN.
5. Run 1 full week of real Kiosk punches, Classroom Roll Call, Tuition Receipts + Daily Cash Close, and Approval Inbox.

### Wave 2 — First 2 Branches Outside Kota Gorontalo (Week 3)
*(Recommended: **Kabupaten Gorontalo** and **Kabupaten Bone Bolango** — closest for quick check-ins)*
1. Owner creates the branch's **1 Division Manager** + **1 Front Office** + **Instructors** in **Manage Directory** (selecting that branch) — or HR `Operational Admin` creates them if assigned to that branch.
2. Owner confirms `kiosk_{branch}_fo` is registered (already created automatically by **Initialize All 6 Branches in Cloud**!).
3. Branch `Front Office` uploads the branch's active Students & Parents via **Bulk Import Roster (.csv)** (only active divisions at that branch need classes; empty divisions simply stay clean and hidden from timetables).
4. Branch `Front Office` creates the branch's active Class Batches in **Class Batches** and links Parents in **Manage Students & Parents → Guardians**.
5. Branch `Division Manager` & `Front Office` do a 10-minute test:
   - Log 1 Student Intake (`Front Office`) → Approve (`Division Manager`).
   - Scan 1 Staff Clock-In & 1 Student Arrival on the branch tablet Kiosk.
   - Submit 1 Daily Cash Close (`Front Office`) → Verify (`Division Manager`).

### Wave 3 — Remaining 3 Branches (Week 4–5)
*(**Kabupaten Boalemo**, **Kabupaten Pohuwato**, and **Kabupaten Gorontalo Utara**)*
1. Repeat the exact same 5-step Wave 2 playbook for each branch.
2. Owner monitors all **6 equal Gorontalo branches** side by side from the **Executive 6-Branch Performance Cockpit** on **Overview**, watching the **Spark \$0 Storage Health & Data Hygiene** card weekly (free Spark limit stays comfortably below 5% even with all 6 branches active!).

---

## 4. Simple Rule If a Branch Needs a Reset

If a branch makes big setup mistakes during onboarding:
- Simply **delete the incorrect test records** and **re-import the clean CSV / re-enter the schedules** — no complicated database migration is needed.
- Always keep real **Tuition Receipts** (`/tuitionPayments`) and **Audit Logs** (`/auditLogs`) untouched once real student payments begin (use **Approval Inbox → Tuition Receipt Void** instead of deleting receipts!).
