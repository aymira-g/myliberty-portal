# MyLiberty Portal — Mandatory Working Rules

Any developer or AI assistant working in `e:\myliberty-portal` MUST follow these rules without exception:

1. **Plain Language Only:** The project owner has no coding background. Always explain changes, concepts, and instructions in simple, everyday English.
2. **\$0 Free-Tier Only:** Keep development and hosting at **\$0** on Firebase's free **Spark Plan** (no credit card / Blaze-only services unless explicitly approved by the owner).
3. **Equal Branches Naming:** All 6 Gorontalo branches are equal — **never** use "main branch" or "satellite branch" terminology.
4. **Strict Directory & Class Authority (HR vs. Student/Parent Split):**
   - `Owner` manages all `/users`, `/guardianLinks`, and `/timetables` across all 6 equal Gorontalo branches.
   - `Operational Admin` is strictly **HR (Staff & Instructors ONLY — zero Student/Parent access)**: may manage non-executive employee `/users` in their assigned branch(es) (never Executives, Students, or Parents) and is excluded from `/guardianLinks`, `/studentApplications`, `/excuseRequests`, `/attendanceRecords`, `/progressReports`, `/tuitionPayments`, `/dailyCashCloses`, and `STUDENT_ENROLLMENT_FREEZE`.
   - `Front Office` and `Division Manager` (branch-scoped) manage pure **Student & Parent `/users`** and **`/guardianLinks`** in their assigned branch(es) (never Employees or Executives). Student Intake approval (`PENDING -> APPROVED`) is strictly Maker-Checker: `Front Office` / `Division Marketing` submits → `Division Manager`, `Operational Leader`, or `Owner` approves. Parent Excuse Notes are reviewed by `Owner`, branch `Front Office`, branch `Division Manager`, or branch `Operational Leader` (No Self-Approval).
   - Class Batches & `/timetables` are strictly managed by `Owner`, branch-scoped `Front Office`, and branch-scoped `Operational Leader` (with a narrow substitute-only update path for province-wide `Instructor Leader`).
5. **Maker-Checker (No Self-Approval):** Never allow any user to edit or approve their own missed Clock-Out or timecard correction.
6. **Mandatory Documentation Sync:** Before finishing ANY change (new feature, bug fix, role/policy update, database/security rule change, or tooling update), you **MUST** update all affected documentation files in the same commit:
   - `README.md` — if features, setup steps, or commands changed.
   - `docs/BLUEPRINT.md` — if organization structure, roles, permissions, or policies changed.
   - `docs/ARCHITECTURE.md` — if screens, files, Firebase services, or security rules changed.
   - `docs/UI_LAYOUT.md` — if brand colors, layout structure, or shared UI components changed.
   - `docs/CHANGELOG.md` — **always** add an entry recording what was built or changed.
