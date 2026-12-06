# MyLiberty Portal — Official UI & Layout Guide

**Status:** Approved Visual & Layout Baseline  
**Brand Palette:** Liberty Navy Blue (`#12355B`) & Dark White / Pearl Silver (`#DCE2EA`)  
**Typography:** Bundled **Plus Jakarta Sans** (headings, hero banners, KPIs, buttons) + **Inter** (schedules, tables, body copy) — 100% offline, \$0 cost  
**Appearance:** Crisp Light Mode, glare-free Dark Mode, or System Auto (1-tap toggle in Top Bar & Login header, persisted on device)  
**Device Support:** Portrait for Android phones · Adaptive Tablet Navigation Rail + Centered Content + Landscape Split-Screen Kiosk (`>= 600dp` wide)

---

## 1. Brand Color System

We intentionally disable Android's wallpaper-based dynamic colors so **MyLiberty Portal always looks unmistakably like MyLiberty** on every phone and Front Office tablet.

| Role | Light Mode | Dark Mode | Where It Is Used |
| :--- | :--- | :--- | :--- |
| **Primary (Liberty Navy)** | `#12355B` | `#9EC5FE` | Primary buttons, active navigation tabs/rail, hero banners, Digital ID & Login headers |
| **Brand Accent (Dark White)** | `#DCE2EA` / `#475569` | `#D8DFE8` | Header badges, circular seal trims, lanyard divider strips, secondary containers & pills |
| **Background Canvas** | `#F4F6FA` | `#0E141B` | Main screen background (soft, glare-free) |
| **Card Surface** | `#FFFFFF` | `#161F2A` | Schedule cards, attendance rows, directory cards, Kiosk panels (with crisp subtle borders) |
| **Success (Present / On-Time)** | `#1E8E5A` | `#57D19A` | Checked-in badges, verified Kiosk scan banner |
| **Warning (Late / Pending)** | `#D97706` | `#FBBF24` | Late badges, caution banners |
| **Error (Absent / Missing Out)** | `#C62828` | `#F87171` | Missing Clock-Out alerts, revoked badges, self-approval blocks |

---

## 2. Global App Shell & Spacing

- **Outer Screen Padding:** `16dp` on phones, `20dp` on tablets.
- **Card Corners:** `18dp` for standard cards & tiles, `22dp–24dp` for hero banners, Login header & Digital ID card.
- **Vertical Rhythm:** `12dp–14dp` gap between cards; clear bold `Plus Jakarta Sans` headings above each group.
- **Top App Bar & Dismissible Banners:** Shows **MyLiberty Portal**, combined **Roles · Branch** subtitle, 1-tap **Light / Dark / Auto** theme toggle, **Refresh (↻)** button (when synced live with Firebase), and **Sign Out**, with a dismissible (`✕`) top status banner and Android Back-button navigation returning cleanly from Instructor AI Helper or secondary tabs to Home.
- **Single Unified Multi-Role Home Dashboard + Notice Board:** No role switcher required — the Hero Banner displays all of a user's roles as clean pills over subtle geometric Dark White accents, icon-led **Quick Action Tiles** give 1-tap access to Digital ID, Kiosk, and Timetable, the **Notice Board** highlights pinned announcements with a bold left accent strip (with **+ Post Notice** & **Remove** controls strictly for **Owner** and **Front Office**), and modular cards (Instructor AI Helper, My Children/Parent Excuse, Metric KPIs, 6-Branch Rollout Pills) automatically appear for every capability the user holds.
- **Clean Dropdown Forms (Across All Screens):** Uses a shared Material 3 `LibertyDropdown` (`ExposedDropdownMenuBox`) across `Manage`, `Instructor AI Helper`, and `Attendance`.
- **Class-by-Class Roll Call (`Timetable` Tab):** Automatically highlights **today's day in Gorontalo WITA time** (`Mon`–`Sat`, defaulting Sunday to `Mon`) with **color-coded left division accent strips** (Liberty Navy for English Course, Slate/Dark White for Kids Division), schedule/room icons, and friendly icon empty states; Instructors & Operational staff tap any scheduled class card to open inline Classroom Roll Call.
- **Clean Section Tabs (`Attendance` & `Manage`):**
  - `Attendance` uses a role-aware Material 3 segmented tab strip (**`Summary` · `Students` · `Staff` · `Excuses`**) so Payroll KPIs, Student Attendance, Staff Timecards, Parent Excuse Notes, and Audit Logs stay focused without endless scrolling.
  - `Manage` (Owner & Operational Admin only) uses a matching Material 3 segmented tab strip (**`People` · `Guardians` · `Timetables`**) with icons and consistent `18dp` Liberty Navy & Dark White bordered cards.
- **Instructor AI Helper (1-Tap Copy & Share):** Features the Liberty Navy & Dark White Hero Banner, clean `18dp` bordered cards, and 1-tap **Copy** (with instant `"Copied!"` confirmation) and **Share** buttons on every AI lesson warmup or attendance recap.
- **Navigation (Phone Bottom Bar vs. Tablet Side Rail):**
  - Regular users (12 roles): **4 clean destinations** — `Home` · `Timetable` · `ID / Kiosk` · `Attendance`.
  - **Owner & Operational Admin only:** **5 destinations** — adds `Manage`.
  - **Digital ID & Kiosk Mode:** Digital ID displays the official circular **MyLiberty Seal** framed in a Dark White ring (matching printed lanyards 1-to-1) and includes an *"Are you sure?"* confirmation dialog before revoking a badge. Kiosk Mode hides Top Bar and Navigation, keeps the tablet/phone screen awake (`keepScreenOn = true` while locked), uses a device-persisted **4-digit Staff PIN**, plays **Success / Duplicate / Error scan chimes**, and auto-clears the scan verification card after 4 seconds.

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
- **`LibertyEmptyStateCard`** — Centered icon + friendly message card for open schedule days or empty queues.
- **`LibertyDropdown`** — Shared Material 3 read-only dropdown field (`ExposedDropdownMenuBox`).
- **`LibertyStatusBadge`** — Color-coded rounded pill (`Present`, `Late`, `Absent`, `Excused`, `Missing Out`, `V1 Pilot Live`, `Pinned`).
- **`LibertyMetricCard`** — Bordered 2-column summary tile with bold figure, optional icon, and caption.
- **`ConnectivityBanner`** — Live network status strip warning staff whenever Wi-Fi/internet drops.
- **Official App Icon, Splash Screen, Login Header & Digital ID Seal** — Uses the official MyLiberty graduate-and-book mark for launcher icons and the official circular **MY LIBERTY International English School** seal with Dark White rim across Splash, Login, in-app Digital ID, and exported `720×1120 px` Printable Lanyard Badge PNGs.
