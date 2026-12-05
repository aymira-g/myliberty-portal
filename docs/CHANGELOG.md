# MyLiberty Portal — Development Changelog

A plain-language record of every milestone built, verified, and pushed to `https://github.com/aymira-g/myliberty-portal`.

---

## 2026-12-05 — Kota Gorontalo V1 Pilot Foundation & Hardening

- **Initial Android App Scaffold (`1f77f16`):**
  - Created native Kotlin + Jetpack Compose (Material 3) project with all 6 Gorontalo branches, 4 divisions, 14 roles (multi-role switcher), `Warrior → Epic` levels, Course/Kids age groups, real scannable Badge QR codes (ZXing), Kota Gorontalo Kiosk Mode (2-minute duplicate scan guard + 3-second visual verification), Timetables, Attendance, Missing Clock-Out flagging, and Append-Only Audit Log.
  - Created `Open_MyLiberty_Phone.bat` for 1-click virtual Android phone launching on Windows.
- **Live Camera QR Scanner (`671da84`):**
  - Added free on-device **CameraX + Google ML Kit Barcode Scanning** inside Kiosk Mode with a **Front / Back camera switcher** for Front Office tablets and handheld phones.
- **Firebase Free Spark Plan Connection (`203eaf0`):**
  - Created free Firebase project `myliberty-portal-gtlo` (Jakarta `asia-southeast2`), registered Android app `com.myliberty.portal`, wired `google-services.json`, connected Firebase Auth + Cloud Firestore (`FieldValue.serverTimestamp()`), and deployed live `firestore.rules`.
- **Real Google Workspace Sign-In (`fb7f4e7`):**
  - Registered Android debug SHA-1 fingerprint on Firebase, refreshed OAuth client config, and wired Android's native **Credential Manager** Google Sign-In popup into the Login screen.
- **Auto-Install Virtual Phone Launcher (`fd66e97`):**
  - Updated `Open_MyLiberty_Phone.bat` to boot cleanly with compatible graphics and automatically install the newest `app-debug.apk` on every launch.
- **In-App Admin Management Screen (`79235fa`):**
  - Added the **Manage** tab (strictly restricted to **Owner** and **Operational Admin**) to add people with auto-generated Badge QR codes, verify Parent–Child guardian links, and add timetable classes — enforced in both UI and live `firestore.rules`.
- **Instructor AI Helper — Gemini (`3d3127e`):**
  - Added **Firebase AI Logic** (`gemini-2.5-flash`, \$0 free Gemini Developer API tier) for 5-minute class warmups (`Warrior → Epic` & Kids Division), attendance recaps, and instructor Q&A.
- **Firebase App Check (`f59a215`):**
  - Added **Play Integrity** (release builds) + **Debug Provider** (emulator/test builds) in `MyLibertyApp.kt` to protect Firestore and Gemini quotas.
- **Security & Governance Hardening (`b7274a9`):**
  - Adopted key audit lessons from the SPA blueprint (without any main/satellite branch terms): province-wide **Instructor Leader** academic read scope, **Maker-Checker (no self-approval)** on missing Clock-Out fixes, verified `kioskDeviceId`, server-authoritative timestamps (`request.time`), and deterministic daily timecard IDs (`{staffUid}_{YYYY-MM-DD}`).
- **Project Documentation Baseline (`ef40461`):**
  - Added `README.md`, `docs/BLUEPRINT.md`, `docs/ARCHITECTURE.md`, and `docs/CHANGELOG.md` as the permanent project baseline and development record.
- **Mandatory Documentation Sync Rule (`df3248a`):**
  - Made it an explicit, mandatory working rule in `AGENTS.md`, `README.md`, and `docs/BLUEPRINT.md` that every future change must update all affected docs (`README.md`, `docs/BLUEPRINT.md`, `docs/ARCHITECTURE.md`, and `docs/CHANGELOG.md`) in the same commit.
- **Two-Way Live Firestore Sync + 1-Tap Kota Gorontalo Cloud Setup (`f2aea3e`):**
  - Added role- and branch-scoped live Firestore reads (`fetchLiveSnapshot`) in `FirebasePortalSync.kt` with automatic pull on Firebase sign-in and a 1-tap Top Bar **Refresh** button (read-efficient for the free Spark Plan).
  - Added **1-Tap Kota Gorontalo Cloud Setup** inside the `Manage` tab (Owner & Operational Admin only) to register the approved `kiosk_kota_gorontalo_fo` device in `/kioskDevices`, seed all 6 equal Gorontalo branches (Owner), and seed starter Kota Gorontalo timetables with Audit Log tracking.
  - Updated `README.md`, `docs/ARCHITECTURE.md`, and `docs/CHANGELOG.md` per `AGENTS.md`.
- **Official Brand Theme & Adaptive Layout System (`docs/UI_LAYOUT.md`):**
  - Locked in **Liberty Navy Blue (`#12355B`) & Warm Gold (`#D99B26`)** brand theme (clean Light Mode first + automatic Dark Mode) in `Color.kt` and `Theme.kt`.
  - Created shared layout components (`LibertyHeroBanner`, `LibertyMetricCard`, `LibertyStatusBadge`) in `ui/components/LibertyComponents.kt`.
  - Upgraded `HomeScreen` and `IdAndKioskScreen` with branded Navy & Gold ID cards and **adaptive Tablet Landscape Split-Screen Kiosk Mode** (`>= 600dp` wide: Camera on Left, Verification & Controls on Right).
  - Synced `AGENTS.md`, `README.md`, `docs/ARCHITECTURE.md`, `docs/UI_LAYOUT.md`, and `docs/CHANGELOG.md`.
- **5-Gate Automated Regression & Drift Audit System:**
  - Removed 6 unused starter template files left over from initial project creation (`Navigation.kt`, `NavigationKeys.kt`, `DataRepository.kt`, `ui/main/*`).
  - Added automated Kotlin governance & regression unit tests (`PortalGovernanceAuditTest.kt`) verifying equal 6 branches, Owner/Operational Admin directory authority, province-wide Instructor Leader scope, Maker-Checker no self-approval, 2-minute duplicate scan guard, deterministic daily timecard IDs, and revoked badge rejection.
  - Added `scripts/run-audit.ps1`, 1-click `Run_MyLiberty_Audit.bat`, and `docs/AUDIT_GUIDE.md`; synced `README.md` and `docs/CHANGELOG.md`.
- **Kiosk 4-Digit PIN Lock + Auto-Clear Confirmation Banner:**
  - Added configurable 4-digit Staff Exit PIN (default `2026`) before locking into Kiosk Mode, blocked Android Back gesture/button via `BackHandler`, and added a masked PIN unlock dialog in `IdAndKioskScreen.kt` + `PortalViewModel.kt`.
  - Added 4-second auto-clear timer on the Kiosk visual verification card so the counter tablet resets automatically for the next visitor.
  - Added PIN validation unit test in `PortalGovernanceAuditTest.kt` and synced `README.md`, `docs/BLUEPRINT.md`, `docs/UI_LAYOUT.md`, and `docs/CHANGELOG.md`.
- **Printable Physical ID Badge Generator (`BadgeCardExporter.kt`):**
  - Added on-device `720×1120 px` Liberty Navy & Warm Gold lanyard badge PNG renderer (`BadgeCardExporter.kt`) using ZXing QR bitmaps and Android `FileProvider` (`res/xml/file_paths.xml`) for 1-tap printing/sharing at \$0 cost.
  - Wired **"Share / Print Lanyard Badge PNG"** button into every person row in `Manage → People` (strictly Owner & Operational Admin).
  - Added filename safety unit test in `PortalGovernanceAuditTest.kt` and synced `README.md`, `docs/BLUEPRINT.md`, `docs/ARCHITECTURE.md`, `docs/UI_LAYOUT.md`, and `docs/CHANGELOG.md`.
- **Critical Firebase Sync Fixes + Upgraded 6-Gate Automated Audit:**
  - Fixed 1-Tap Kota Gorontalo Cloud Setup branch payload (`displayName`, `isPilot`, `active`, `updatedAt`) to match `isValidBranch()` in `firestore.rules`.
  - Fixed Kiosk scan syncing via `KioskScanOutcome` so ONLY the scanned student or employee record is uploaded, and employee Clock-Out uses `.update()` (`isStaffUpdate = true`).
  - Fixed attendance status edits via `updateStudentAttendanceStatus()` (preserving immutable `recordedAt`) and surfaced explicit `"Cloud save failed"` banners whenever Firebase rejects any write (zero silent failures).
  - Separated Quick Pilot Preview behind `BuildConfig.DEBUG`, flagged unprovisioned Firebase accounts clearly (`profilePendingAdminSetup`), and clarified 4-digit Kiosk PIN as a screen-level exit guard.
  - Upgraded `scripts/run-audit.ps1` and `docs/AUDIT_GUIDE.md` to **6 Gates** (adding Gate 6: Firestore Write-Contract & Release Safety Check) + expanded `PortalGovernanceAuditTest.kt` for `KioskScanOutcome`.
- **Centralized WITA Clock (`WitaClock.kt`) + Live Offline Connectivity Banner:**
  - Created `core/WitaClock.kt` locked to Gorontalo time (`Asia/Makassar` / WITA) and replaced all device-local `LocalDate.now()`, `LocalTime.now()`, and `SimpleDateFormat` calls across `PortalModels.kt`, `PortalRepository.kt`, and `FirebasePortalSync.kt`.
  - Added `ConnectivityBanner.kt` (`ConnectivityManager` + `ACCESS_NETWORK_STATE`) rendered across Login, main tabs, and Kiosk Mode so staff are warned immediately whenever Wi-Fi/internet drops.
  - Added cross-timezone WITA unit test (Jakarta WIB & UTC vs. Gorontalo WITA) in `PortalGovernanceAuditTest.kt`, added a `WitaClock` enforcement check to Gate 6 of `scripts/run-audit.ps1`, and synced `docs/ARCHITECTURE.md`, `docs/UI_LAYOUT.md`, `docs/AUDIT_GUIDE.md`, and `docs/CHANGELOG.md`.
- **Gate 7: Real Local Firestore Rules Emulator Tests (`rules-tests/`):**
  - Added `rules-tests/firestore.rules.test.mjs` running 8 real allow/deny assertions against `firestore.rules` on a free local Firebase Firestore Emulator (branch schema, strict Owner/Operational Admin directory authority, cross-branch isolation, province-wide Instructor Leader read, verified `kioskDeviceId` + daily timecard ID + server time, Maker-Checker no self-approval, immutable `recordedAt`, and strictly append-only `/auditLogs`).
  - Integrated into `scripts/run-audit.ps1` as **Gate 7** and synced `README.md`, `docs/AUDIT_GUIDE.md`, and `docs/CHANGELOG.md`.
- **Parent Digital Excuse Notes + CSV Spreadsheet Export:**
  - Added `ExcuseRequest` model, Parent excuse note submission (verified linked parents only), and Owner/Operational Admin approval queue with **Maker-Checker (no self-approval)** and Audit Log tracking in `AttendanceScreen.kt`, `PortalViewModel.kt`, `PortalRepository.kt`, `FirebasePortalSync.kt`, and `/excuseRequests` in `firestore.rules`.
  - Added on-device formula-safe CSV exporter (`export/AttendanceCsvExporter.kt`) for Student Attendance and Staff Timecards shared via Android `FileProvider` (`res/xml/file_paths.xml`).
  - Added unit tests in `PortalGovernanceAuditTest.kt` + Emulator Test #9 in `rules-tests/firestore.rules.test.mjs` and synced `README.md`, `docs/BLUEPRINT.md`, `docs/ARCHITECTURE.md`, `docs/AUDIT_GUIDE.md`, and `docs/CHANGELOG.md`.
