# Kota Gorontalo V1 Pilot — Real-Device Launch Checklist

Follow these 4 simple steps (takes ~5 minutes, **\$0 cost**) to go live with real phones and your Kota Gorontalo Front Office tablet on **`myliberty-portal-gtlo`**.

---

## Step 1 — Create Your First Owner Login in Firebase
1. Open **Firebase Authentication → Users**:
   https://console.firebase.google.com/project/myliberty-portal-gtlo/authentication/users
2. Click **Add user** → enter your Owner email and password → click **Add user**.
3. **Copy your `User UID`** from the table (you'll paste it in Step 2).

---

## Step 2 — Create Your First `owner` Profile in Firestore (1-Time Only)
Because `firestore.rules` strictly blocks anyone from granting themselves `owner`, you set up the very first Owner profile once in the Firebase Console:

1. Open **Firestore → Data**:
   https://console.firebase.google.com/project/myliberty-portal-gtlo/firestore/databases/-default-/data
2. Click **+ Start collection** → enter Collection ID: **`users`** → click **Next**.
3. Set **Document ID** = **your exact `User UID`** from Step 1.
4. Add these 6 fields:
   - `displayName` (`string`) → Your full name
   - `email` (`string`) → Your Owner email from Step 1
   - `roles` (`array` with 1 `string` item) → `owner`
   - `branchIds` (`array` with 1 `string` item) → `kota_gorontalo`
   - `badgeToken` (`string`) → `MLB-OWNR-0001`
   - `badgeActive` (`boolean`) → `true`
5. Click **Save**.

---

## Step 3 — Install the Signed Release App on Your Real Android Phone / Kiosk Tablet
1. Copy `E:\myliberty-portal\app\build\outputs\apk\release\app-release.apk` (clean signed release build — debug demo accounts automatically hidden!) to your Android phone or Kota Gorontalo Front Office tablet (via USB, WhatsApp, or Google Drive).
2. Tap `app-release.apk` on your phone to install *(tap Allow if Android asks about installing from File Manager/Chrome)*.

---

## Step 4 — Initialize Kota Gorontalo Cloud & Scan Your First Real Badge!
1. Open **MyLiberty Portal** on your phone and sign in with your Owner email & password (or **Continue with Google Workspace**).
2. Open the **Manage** tab at the bottom → tap **"Initialize Kota Gorontalo Cloud"**.
   - This automatically creates all **6 equal Gorontalo branches**, registers your approved Front Office Kiosk (`kiosk_kota_gorontalo_fo`), and seeds starter Kota Gorontalo timetables in Firestore!
3. Under **Manage → People**, add 1 test employee and 1 test student, then tap **"Share / Print Lanyard Badge PNG"** to view/print their QR badge.
4. Go to **ID / Kiosk** → set your 4-digit Staff Exit PIN → tap **"Lock & Launch Kota Gorontalo Kiosk"** → tap **Enable Camera Scanner** → point the camera at the badge QR!
5. Check **Firebase Firestore → Data** on your PC to watch live `attendanceRecords`, `staffTimeLogs`, and `auditLogs` appear in real time!

> [!TIP]
> **For your reception counter tablet:** Also enable Android's free built-in **App Pinning** (`Settings → Security → App pinning`) alongside our 4-digit Kiosk Exit PIN so visitors can't press the tablet's Home button.
