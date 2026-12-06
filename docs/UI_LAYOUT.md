# MyLiberty Portal — Official UI & Layout Guide

**Status:** Approved Visual & Layout Baseline  
**Brand Palette:** Liberty Navy Blue (`#12355B`) & Warm Gold (`#D99B26`)  
**Appearance:** Clean, bright Light Mode first + automatic Dark Mode support  
**Device Support:** Portrait for Android phones · Adaptive Landscape Split-Screen for Kiosk tablets (`>= 600dp` wide)

---

## 1. Brand Color System

We intentionally disable Android's wallpaper-based dynamic colors so **MyLiberty Portal always looks unmistakably like MyLiberty** on every phone and Front Office tablet.

| Role | Light Mode | Dark Mode | Where It Is Used |
| :--- | :--- | :--- | :--- |
| **Primary (Liberty Navy)** | `#12355B` | `#9EC5FE` | Primary buttons, active navigation tabs, hero banners, Digital ID header |
| **Secondary (Warm Gold)** | `#D99B26` | `#F5C451` | Brand accent badges, level highlights (`Warrior → Epic`), AI Helper accent |
| **Background Canvas** | `#F6F8FB` | `#0E141B` | Main screen background (soft, glare-free) |
| **Card Surface** | `#FFFFFF` | `#161F2A` | Schedule cards, attendance rows, directory cards, Kiosk panels |
| **Success (Present / On-Time)** | `#1E8E5A` | `#57D19A` | Checked-in badges, verified Kiosk scan banner |
| **Warning (Late / Pending)** | `#D97706` | `#FBBF24` | Late badges, caution banners |
| **Error (Absent / Missing Out)** | `#C62828` | `#F87171` | Missing Clock-Out alerts, revoked badges, self-approval blocks |

---

## 2. Global App Shell & Spacing

- **Outer Screen Padding:** `16dp` on phones, `20dp` on tablets.
- **Card Corners:** `16dp` for standard cards, `20dp` for hero banners & the Digital ID card.
- **Vertical Rhythm:** `12dp–14dp` gap between cards; clear bold section titles above each group.
- **Top App Bar:** Shows **MyLiberty Portal**, combined **Roles · Branch** subtitle, **Refresh (↻)** button (when synced live with Firebase), and **Sign Out**.
- **Single Unified Multi-Role Home Dashboard + Notice Board:** No role switcher required — the Hero Banner displays all of a user's roles as clean pills, the **Notice Board** shows pinned and branch-specific announcements (with **+ Post Notice** & **Remove** controls strictly for **Owner** and **Front Office**), and modular cards (Operations/Kiosk, Instructor AI Helper, My Children/Parent Excuse, 6-Branch Overview) automatically appear for every capability the user holds.
- **Clean Dropdown Forms (Across All Screens):** Uses a shared Material 3 `LibertyDropdown` (`ExposedDropdownMenuBox`) across `Manage` (creating and editing People, Guardian Links, and Timetable classes — including **"All 6 Gorontalo Branches"** for Owner, Executives, and Instructor Leader — plus safe confirmation dialogs for Deactivating people and Removing classes), `Instructor AI Helper` (Division, Age Grouping, Academic Level), and `Attendance` (Weekly/Monthly Report Period, Branch Scope filter, and Parent child picker for excuse notes). Fast 1-tap switches are kept only where single-tap speed matters (Kiosk 2-option scan modes, camera flip, 5-day Timetable bar, and Classroom Roll Call `Present/Late/Absent/Excused` buttons).
- **Class-by-Class Roll Call (`Timetable` Tab):** Supports `Mon`–`Sat` schedules; Instructors & Operational staff tap any scheduled class card to open an inline Classroom Roll Call view showing active enrolled students, live Present/Late/Absent/Excused tally, a 1-tap **"Mark All Unmarked as Present"** button, Front Office arrival clues, approved parent excuse clues, and 1-tap status chips. Students and Parents see Timetable cleanly as read-only.
- **Bottom Navigation Bar:**
  - Regular users (12 roles): **4 clean tabs** — `Home` · `Timetable` · `ID / Kiosk` · `Attendance`.
  - **Owner & Operational Admin only:** **5 tabs** — adds `Manage` for directory, guardian links, timetables, and cloud setup.
  - **Kiosk Mode:** Hides both Top Bar and Bottom Navigation, uses a device-persisted **4-digit Staff PIN** as a screen-level exit guard (blocking Back/Exit inside the app; pair with Android App Pinning to lock the Home button), plays crisp **Success / Duplicate / Error scan chimes** (with a persisted **Sound On / Muted** toggle), and auto-clears the scan verification card after 4 seconds.

---

## 3. Adaptive Layouts (Phone Portrait vs. Kiosk Tablet Landscape)

### Android Phones (Portrait `< 600dp` wide)
- Single vertical scrollable column.
- Large thumb-friendly buttons at the top of each workflow (**My Badge QR**, **Open Kiosk**, **Instructor AI Helper**).
- Kiosk Mode stacks vertically: **Live Camera Scanner** → **3-Second Verification Banner** → **Clock-In/Out & Location Toggles** → **Manual Backup**.

### Branch Kiosk Tablets (Landscape `>= 600dp` wide)
- **Automatic Split-Screen Kiosk Layout:**
  - **Left Panel (50%):** Large **Live Camera QR Scanner** with Front/Back camera toggle and bright target frame.
  - **Right Panel (50%):** Prominent **3-Second Visual Verification Card** (Name, Role/Division, WITA time for Front Office glance check) + **Employee Clock-In / Clock-Out** toggle + **Front Office / Classroom** toggle + manual fallback.

---

## 4. Reusable Components (`ui/components/LibertyComponents.kt`)

Every new screen or feature should reuse these standard building blocks so the whole app stays visually consistent:
- **`LibertyHeroBanner`** — Navy branded header card with subtle gold accent tag.
- **`LibertyDropdown`** — Shared Material 3 read-only dropdown field (`ExposedDropdownMenuBox`) used across `Manage`, `Instructor AI Helper`, and Parent excuse forms so every selection picker looks and behaves identically.
- **`LibertyStatusBadge`** — Color-coded rounded pill (`Present`, `Late`, `Absent`, `Excused`, `Missing Out`, `Pilot Live`).
- **`LibertyMetricCard`** — Clean 2-column summary tile with big bold number and muted caption.
- **`ConnectivityBanner`** — Live network status strip (uses Android `ConnectivityManager`) that immediately warns staff across all screens (including Kiosk Mode) whenever Wi-Fi/internet drops so nobody assumes an offline scan reached Firebase.
- **Official App Icon, Splash Screen & Login Seal** — Uses the official MyLiberty graduate-and-book mark across all Android launcher icon densities (`mipmap-mdpi` .. `mipmap-xxxhdpi` + adaptive `mipmap-anydpi-v26`) and the official circular **MY LIBERTY International English School** seal (`drawable-nodpi/myliberty_seal.png` & `myliberty_seal_splash.png`) on the Liberty Navy Android 12+ Splash Screen (`androidx.core:core-splashscreen`) and Login header.
- **Printable Lanyard Badge PNG (`720×1120 px`)** — Vertical CR80-proportioned card exported from `Manage → People` with Liberty Navy header, official circular **MY LIBERTY International English School** seal with Warm Gold rim, Warm Gold accent strip, lanyard punch guide, role/division/level line, white QR card, and monospace badge code.
