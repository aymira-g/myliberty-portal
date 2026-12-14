# MyLiberty Portal — Official UI & Layout Guide

**Status:** Approved Visual & Layout Baseline  
**Brand Palette:** MyLiberty SPA Royal Blue (`#1A3A8F`) & Soft Indigo / Crisp Slate (`#E0E7FF` / `#F8FAFC`)  
**Typography:** Bundled **Plus Jakarta Sans** (headings, hero banners, KPIs, buttons) + **Inter** (schedules, tables, body copy) — 100% offline, \$0 cost  
**Appearance:** Crisp Light Mode, glare-free Dark Mode, or System Auto (1-tap toggle in Top Bar & Login header, persisted on device)  
**Device Support:** Portrait for Android phones · Adaptive Tablet Navigation Rail + Centered Content + Landscape Split-Screen Kiosk (`>= 600dp` wide)

---

## 1. Brand Color System

We intentionally disable Android's wallpaper-based dynamic colors so **MyLiberty Portal always looks unmistakably like MyLiberty** (matching the official MyLiberty SPA palette) on every phone and Front Office tablet.

| Role | Light Mode | Dark Mode | Where It Is Used |
| :--- | :--- | :--- | :--- |
| **Primary (SPA Royal Blue)** | `#1A3A8F` | `#A5B4FC` | Primary buttons, active navigation tabs/rail, hero banners, Splash Screen, Digital ID & Login headers |
| **Brand Accent (Soft Indigo)** | `#E0E7FF` / `#475569` | `#E2E8F0` | Header badges, circular seal trims, lanyard divider strips, secondary containers & pills |
| **Background Canvas (Slate-50)** | `#F8FAFC` | `#0B1120` | Main screen background (soft, glare-free) |
| **Card Surface** | `#FFFFFF` | `#151E32` | Schedule cards, attendance rows, directory cards, Kiosk panels (with crisp subtle borders) |
| **Success (Emerald)** | `#059669` | `#34D399` | Checked-in badges, verified Kiosk scan banner, Promotion Ready bars |
| **Warning (Amber)** | `#D97706` | `#FBBF24` | Late badges, caution banners |
| **Error (Rose / Red)** | `#DC2626` | `#F87171` | Missing Clock-Out alerts, revoked badges, At-Risk alerts, self-approval blocks |

---

## 2. Global App Shell & Spacing

- **Outer Screen Padding:** `16dp` on phones, `20dp` on tablets.
- **Card Corners:** `18dp` for standard cards & tiles, `22dp–24dp` for hero banners, Login header & Digital ID card.
- **Vertical Rhythm:** `12dp–14dp` gap between cards; clear bold `Plus Jakarta Sans` headings above each group.
- **Top App Bar, Sync Feedback & Sign-Out Guard:** Shows **MyLiberty Portal**, single-line ellipsized **Roles · Branch** subtitle, 1-tap **Light / Dark / Auto** theme toggle, **Refresh (↻)** button with a slim live cloud sync progress bar underneath while syncing, and **Sign Out** with a confirmation dialog to prevent accidental logouts. Status banners expand/collapse smoothly and switching between tabs or full-screen shortcuts (`Tuition`, `Student Intake`, `Progress`, `Instructor AI`) uses crisp fade transitions.
- **Pop-Out Sidebar Navigation (`ModalNavigationDrawer`) & Clean `Overview` Dashboard:** All portal screens are organized into 4 clean, department-based sections inside a **SPA Royal Blue (`#1A3A8F`) Pop-Out Sidebar** opened via the top-left **`☰`** menu button: **`DAILY PORTAL`** (`Overview`, `Timetable`, `Events & Holidays`, `ID / Kiosk`, `Attendance`), **`ACADEMICS`** (`Class Batches`, `Progress & Alerts`, `Teaching Materials`, `Instructor AI`), **`OPERATIONS & FINANCE`** (`Student Intake`, `Open Batches`, `Tuition & Receipts`, `Tasks & Directives`, `Staff Leave`), and **`ADMINISTRATION`** (`Manage Directory` — Owner & Operational Admin only), with empty sections automatically hidden per role and a live alert dot on **`☰`**. Swipe gestures are automatically locked while Kiosk Mode is active. Removing the bottom navigation bar gives phones and tablets maximum vertical reading space, while the landing screen serves as a calm, scannable **Overview** (Hero Banner, Course Level Track, 2 primary daily actions, Today's Classes / Pending Intake / Attendance KPIs, Active Staff Tasks preview, Executive 6-Branch Cockpit, Notice Board, and My Children).
- **Clean Dropdown Forms (Across All Screens):** Uses a shared Material 3 `LibertyDropdown` (`ExposedDropdownMenuBox`) across `Timetable`, `Manage`, `Instructor AI Helper`, and `Attendance`.
- **Class-by-Class Roll Call (`Timetable` Tab):** Displays a dynamic branch title with a branch switcher for all-branch/multi-branch users (treating all 6 Gorontalo branches equally), uses sleek non-clipping **compact `Mon`–`Sat` day pills** with a dot marking **today in Gorontalo WITA time**, color-coded left division accent strips, and Android Back-button handling inside inline Classroom Roll Call.
- **Clean Section Tabs (`Attendance` & `Manage`):**
  - `Attendance` uses a role-aware Material 3 segmented tab strip (**`Summary` · `Students` · `Staff` · `Excuses`**) so Payroll KPIs, Student Attendance, Staff Timecards, Parent Excuse Notes, and Audit Logs stay focused without endless scrolling.
  - `Manage` (Owner & Operational Admin only) keeps the **6-Branch / Branch Cloud Setup** tucked in a clean tap-to-expand bar and uses a clean text-only 4-tab segmented strip (**`People` · `Guardians` · `Timetables` · `Intake`**) so labels never truncate on phones.
- **Unified Full-Screen Sub-Screens (`Tuition`, `Student Intake`, `Academic Progress`, `Instructor AI`):** Every Home shortcut uses the shared **`LibertySubScreenTopBar`** (`← Back to Home` on the top-left, optional primary action on the top-right), shared **`LibertySearchField`** (leading search icon + 1-tap `✕` clear), and theme-aware Dark Mode button contrast. `Academic Progress` pairs 2-column KPIs (`Reports` & `Promo Ready`) with a full-width `At-Risk Students` summary card so labels never wrap tightly on narrow phones.
- **Navigation (Phone Bottom Bar vs. Tablet Side Rail):**
  - Regular users (12 roles): **4 clean destinations** — `Home` · `Timetable` · `ID / Kiosk` · `Attendance`.
  - **Owner & Operational Admin only:** **5 destinations** — adds `Manage`.
- **Digital ID, QR Brightness Boost & Kiosk Mode:** Digital ID displays the official circular **MyLiberty Seal** framed in a Dark White ring (matching printed lanyards 1-to-1), automatically boosts screen brightness while displaying the QR code (with a 1-tap **`Bright QR Scan: ON / OFF`** toggle that restores prior brightness on exit), and includes an *"Are you sure?"* confirmation dialog before revoking a badge. Kiosk Mode hides Top Bar and Navigation, keeps the tablet/phone screen awake (`keepScreenOn = true` while locked), hides offline demo Quick Test Scan buttons during live Firebase sessions, uses a device-persisted **4-digit Staff PIN**, plays **Success / Duplicate / Error scan chimes**, and auto-clears the scan verification card after 4 seconds.
- **Clean Login Experience:** Features the official MyLiberty seal header across all 6 equal branches, email/password sign-in, a crisp `"or"` divider, and an icon-led **Continue with Google Workspace** button with full `48dp` touch targets.

---

## 3. Adaptive Layouts (Phone Portrait vs. Wide Tablets)

### Android Phones (`< 600dp` wide)
- Single vertical scrollable column with thumb-friendly bottom `NavigationBar`.
- Icon-led Quick Action tiles at the top of Home (**My Badge QR**, **Open Kiosk** / **Timetable**).
- Kiosk Mode stacks vertically: **Live Camera Scanner** → **Verification Banner** → **Clock-In/Out & Location Toggles** → **Manual Backup**.

### Wide Tablets & Foldables (`>= 600dp` wide)
- **Side Navigation Rail + Centered Content:** Outside Kiosk Mode, automatically switches the bottom bar to a left-side Material 3 **`NavigationRail`** and centers page content cleanly (`widthIn(max = 760.dp)`, `520.dp` on Login) so forms and lists never stretch awkwardly wall-to-wall.
- **Automatic Split-Screen Kiosk Layout:**
  - **Left Panel (50%):** Large **Live Camera QR Scanner** with Front/Back camera toggle and target frame.
  - **Right Panel (50%):** Prominent **Visual Verification Card** + **Employee Clock-In / Clock-Out** toggle + **Front Office / Classroom** toggle + manual fallback.

---

## 4. Reusable Components (`ui/components/LibertyComponents.kt`)

Every screen reuses these standard building blocks so the whole app stays visually consistent:
- **`LibertyHeroBanner`** — Liberty Navy gradient header with subtle geometric Dark White ring accents and Dark White pill badge.
- **`LibertyQuickActionTile`** — Icon-led 1-tap shortcut card used on Home.
- **`LibertyToolTile`** — Compact icon + badge Workspace grid card used for Home's 2-column feature shortcuts (`Intake`, `Tuition`, `Progress`, `Instructor AI`).
- **`LibertyEmptyStateCard`** — Centered icon + friendly message card for open schedule days or empty queues.
- **`LibertyDropdown`** — Shared Material 3 read-only dropdown field (`ExposedDropdownMenuBox`).
- **`LibertySubScreenTopBar`** — Unified `← Back to Home` header row shared across `Tuition`, `Student Intake`, `Academic Progress`, and `Instructor AI`.
- **`LibertySearchField`** — Shared search box with leading magnifying glass icon and 1-tap `✕` clear button (`Manage → People`, `Tuition`, `Academic Progress`).
- **`LibertyLevelTrack`** — Visual 5-step Course Academic Level progress bar (`Warrior → Elite → Master → Grand Master → Epic`) shown on Course students' Home dashboard.
- **Native Mobile Polish** — Material 3 **Pull-to-Refresh** across live Firebase screens (`PortalApp.kt`), live **Navigation Bar / Rail Badge Counters** on `Attendance` (missing Clock-Outs + pending excuses) and `Manage` (pending Student Intake), color-coded **4-Skill Progress Bars** on `StudentProgressScreen`, 1-tap **Directory Filter Chips & Initials Avatars** in `ManagePeopleSection`, and subtle **Haptic Feedback** on Kiosk scans, Roll Call taps, and tab switches.
- **`LibertyStatusBadge`** — Color-coded rounded pill (`Present`, `Late`, `Absent`, `Excused`, `Missing Out`, `V1 Pilot Live`, `Pinned`).
- **`LibertyMetricCard`** — Bordered 2-column summary tile with bold figure, optional icon, caption, and optional 1-tap `onClick` redirect (all `Overview` KPI cards redirect directly to their matching screen: `Timetable`, `Student Intake`, `Attendance`, or `Progress & Alerts`).
- **`ConnectivityBanner`** — Live network status strip warning staff whenever Wi-Fi/internet drops.
- **Navigation Shell (`PortalApp.kt`)** — Combines a thumb-friendly Material 3 **Bottom Navigation Bar** for the 4 core everyday tabs (**Overview**, **Timetable**, **ID / Kiosk**, **Attendance** with live alert badge — auto-hidden during Kiosk Mode and sub-screen overlays), a branded Royal Blue **Sidebar Navigation Drawer** for deeper workspace tools (**Approval Inbox**, **Tuition & Receipts**, **Class Batches**, **Tasks & Directives**, **Staff Leave**, **Manage Directory**), native **Pull-to-Refresh** (`PullToRefreshBox`) on live Firebase sessions, color-coded **Auto-Dismissing Status Banners** (4s fade for success; sticky red for errors), and an accurate **All 6 Branches** top-bar header for province-wide roles.
- **Official App Icon, Splash Screen, Loading Page Wallpaper, Login Header & Digital ID Seal** — Uses the official MyLiberty graduate-and-book mark for launcher icons, the branded academic-pattern MyLiberty wallpaper (`res/drawable-nodpi/myliberty_app_bg.jpg` with adaptive Light/Dark readability veil) exclusively on the **Loading / Session Restore page** (keeping all main app screens crisp on clean solid Light/Dark Material 3 backgrounds), and the official circular **MY LIBERTY International English School** seal with Dark White rim across Splash, Loading, Login, in-app Digital ID, and exported `720×1120 px` Printable Lanyard Badge PNGs.
