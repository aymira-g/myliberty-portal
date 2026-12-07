# MyLiberty Portal — Authoritative Baseline Blueprint (V1)

**Status:** Approved Baseline (Kota Gorontalo V1 Pilot)  
**Platform:** Native Android first (Firebase backend ready for a future free Web companion)  
**Budget Rule:** **\$0 Development & Free-Tier Setup** (Firebase Spark Plan — no credit card required)  
**Communication Rule:** Plain, everyday language (no unexplained coding jargon)  
**Documentation Sync Rule (Mandatory):** Every code, policy, role, or security change MUST update `README.md`, `docs/BLUEPRINT.md`, `docs/ARCHITECTURE.md`, and `docs/CHANGELOG.md` accordingly in the same commit.

---

## 1. Branches & Divisions (WITA / `Asia/Makassar`)

All **6 Gorontalo branches** are treated equally in the organization model (no "main" or "satellite" branch terminology):
1. `kota_gorontalo` — **Kota Gorontalo** *(V1 Pilot Branch)*
2. `kab_gorontalo` — **Kabupaten Gorontalo**
3. `kab_bone_bolango` — **Kabupaten Bone Bolango**
4. `kab_boalemo` — **Kabupaten Boalemo**
5. `kab_pohuwato` — **Kabupaten Pohuwato**
6. `kab_gorontalo_utara` — **Kabupaten Gorontalo Utara**

### 4 Divisions
1. `english_course` — **English Course** *(uses Academic Levels)*
2. `kids_division` — **Kids Course & Kindergarten (Kids Division)**
3. `toefl` — **TOEFL** *(uses Academic Levels)*
4. `professional_school` — **Professional School**

---

## 2. Student Taxonomy

- **Course Academic Levels** *(Course divisions only — promoted step-by-step by Owner or Operational Admin with Audit Log tracking)*:
  `Warrior` → `Elite` → `Master` → `Grand Master` → `Epic`
- **Age Groupings:**
  - **Course Division:** `Freshman` (1st–5th grade) · `Sophomore` (6th–9th grade) · `General` (10th grade+)
  - **Kids Division:** `Playgroup` (2–4 yo) · `Kindergarten A` (4–5 yo) · `Kindergarten B` (5–6 yo) · `Kids Course` (3–5 yo)

---

## 3. Roles, Multi-Role Support & Governance Rules

One person can hold **multiple roles** at the same time under a single login. Instead of forcing a role switcher or separate pages, the app presents a **single unified multi-role dashboard** that combines all capabilities across the user's assigned roles simultaneously (matching `firestore.rules`).

| Org Group | Roles | Key Authority & Scope |
| :--- | :--- | :--- |
| **Ownership** | `Owner` | All 6 branches, all 4 divisions, full directory management (`Manage` tab), executive oversight. |
| **Executives** | `Director`, `Vice Director` | All 6 branches visibility & oversight via the **Executive 6-Branch Performance Cockpit** on Home (strictly Owner, Director, Vice Director — `Operational Leader` excluded; separate from day-to-day directory edits). |
| **Operational** | `Division Manager`, `Operational Leader`, `Front Office`, `Operational Admin`, `Janitor` | Assigned branch(es)/division(s). **Only `Operational Admin` (and `Owner`) can manage `/users` and `/guardianLinks`** — and `Operational Admin` cannot grant executive roles or write outside their branch. **Only `Owner`, branch-scoped `Front Office`, and branch-scoped `Operational Leader` can manage Class Batches (`/timetables`)** (rosters, capacity, transfers). **Only `Owner` and branch-scoped `Front Office` can post Branch Notices (`/announcements`) and record Tuition Payments (`/tuitionPayments`)** (`Operational Admin` is explicitly excluded). |
| **Academics** | `Instructor Leader`, `Instructor` | `Instructor Leader` has **province-wide academic read & progress-report scope** across all 6 branches; `Instructor` is scoped to assigned branch(es). Both have classroom backup roll call, **Academic Progress Reports & At-Risk Alerts (`/progressReports`)**, and **Instructor AI Helper (Gemini)**. |
| **Marketing** | `Division Marketing`, `Social Media Marketing` | Digital Staff ID, Kiosk Clock-In/Out, shift schedule, personal timecard. |
| **Learners & Guardians** | `Student`, `Parent / Guardian` | Digital ID Badge, Timetable, Attendance history. Parents can only see children linked by `Owner` or `Operational Admin`. |

---

## 4. Attendance, Kiosk & Safety Policies

1. **Physical Badge QR + In-App Backup:**
   - Every employee and student has a unique random badge code (`MLB-XXXX-XXXX`) printed on their physical lanyard badge and mirrored in the app's **ID / Kiosk** tab. `Owner` and `Operational Admin` can export ready-to-print Liberty Navy & Gold lanyard badge PNGs directly from the `Manage` tab.
   - Because a printed QR is reusable, every Kiosk scan shows a **visual verification banner** (name, role/division, timestamp) for Front Office staff that **auto-clears after 4 seconds** so the next visitor sees a clean screen.
   - **4-Digit Screen-Level Exit PIN:** Leaving Kiosk Mode (or pressing Android Back) asks for a 4-digit Staff PIN as an in-app exit guard. For unattended counter tablets, pair it with Android's built-in **App Pinning** (`Settings → Security → App pinning`) to also lock the tablet's Home button.
   - Lost cards can be disabled immediately via **Revoke & Reissue Badge**.
2. **Real-World Attendance Rules:**
   - **2-Minute Duplicate Protection:** Accidental double-scans within 2 minutes are safely ignored.
   - **Front Office Arrival vs. Classroom Attendance:** Clearly tracked as separate scopes (`BRANCH_ARRIVAL` vs. `CLASSROOM`). Instructors can tap any scheduled class in **Timetable** to take **Class-by-Class Classroom Roll Call** (one deterministic record per student per class per day, showing Front Office arrival and approved excuse clues).
   - **One Timecard Per Employee Per Day:** Uses deterministic daily ID `{staffUid}_{YYYY-MM-DD}` to prevent duplicate open shifts.
   - **Missing Clock-Out (Spark-Safe):** Any past day's Clock-In with no Clock-Out is automatically flagged as **"Incomplete — Missing Clock-Out"** when viewed (no paid midnight server jobs needed).
   - **Maker-Checker (No Self-Approval):** Nobody — not even an Admin or Executive — can edit or approve their own missed Clock-Out or their own child's absence excuse note. Another authorized admin must verify and approve it.
   - **Parent Digital Excuse Notes:** Only verified linked parents can submit absence/sick notes for their children (`/excuseRequests`), reviewed by `Owner` or branch `Operational Admin` with full Audit Log tracking.
   - **CSV Spreadsheet Export:** Authorized staff can export Student Attendance and Staff Timecards to formula-safe `.csv` files directly on-device (\$0 cost) for Excel or Google Sheets.
3. **Child Safety, Audit Trail & Retention:**
   - **Admin-Only Guardian Linking:** Parents can never self-link to a child; only `Owner` or `Operational Admin` can verify and link them.
   - **Approved Kiosk Devices:** Every Kiosk punch references an active `kioskDeviceId` bound to that branch and enforced in `firestore.rules`.
   - **Append-Only Audit Log:** Every manual edit, missed-punch fix, guardian link, timetable addition, and badge reissue writes an uneditable log (`auditLogs`), retained for at least **2 years**. Daily attendance logs are kept for the active + prior academic year before Owner/Director can export and archive them.
