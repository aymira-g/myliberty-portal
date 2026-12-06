# Google Forms → MyLiberty Android App Auto-Intake Bridge (\$0 Free)

Connect your existing **Google Registration Form** (used on Instagram, WhatsApp, and QR posters) straight to your **MyLiberty Portal Android App**.

Whenever a parent or student submits the Google Form, their details appear **automatically** inside **`Student Intake & Admissions → Pending`** on the phone — with **1-tap WhatsApp** and **1-tap Approve & Enroll** ready to go.

---

## Step 1: Download Your Free Firebase Service Account Key (1 Minute)

1. Open [Firebase Console](https://console.firebase.google.com/project/myliberty-portal-gtlo/settings/serviceaccounts/adminsdk) (signed in as `hulalatakifry@gmail.com`).
2. Click **Generate new private key** → **Generate key**.
3. A `.json` file downloads to your PC. Open it with **Notepad**, select everything (`Ctrl+A`), and copy (`Ctrl+C`).
   *(Keep this file private on your PC — never share it publicly or upload it to GitHub.)*

---

## Step 2: Paste `FormSync.gs` into Google Apps Script (1 Minute)

1. Open your **Google Registration Form** (or its linked **Google Sheet**).
2. Click the **⋮ menu** (or **Extensions**) → **Apps Script**.
3. Delete any old script inside `Code.gs` / `FormSync.gs`, then copy-paste the entire contents of [`scripts/FormSync.gs`](../scripts/FormSync.gs) and click the **Save** icon (`Ctrl+S`).
4. Click **Project Settings** (the **gear icon ⚙️** on the left sidebar) → scroll down to **Script Properties** → click **Add script property**:
   - **Property:** `SERVICE_ACCOUNT_KEY`
   - **Value:** paste the entire `.json` key you copied in Step 1.
   - Click **Save script properties**.

---

## Step 3: Turn On Auto-Sync & Test It (1 Minute)

1. Go back to **Editor** (`< >` icon on the left).
2. In the top toolbar dropdown, choose **`testConnection`** and click **Run** (click **Allow** if Google asks for permission the first time).
3. You should see `SUCCESS! Created /studentApplications/app_gf_... on project myliberty-portal-gtlo` in the Execution Log, and **"Test Google Form Sync"** will appear in your Android app under **Intake → Pending**! *(You can tap **Archive** on that test card afterward.)*
4. Now turn on automatic syncing for real parents:
   - Click **Triggers** (the **clock icon ⏰** on the left sidebar) → **+ Add Trigger** (bottom right).
   - **Function to run:** `onFormSubmit`
   - **Event source:** `From form` *(or `From spreadsheet` if you opened Apps Script from Google Sheets)*
   - **Event type:** `On form submit`
   - Click **Save**.

---

## How to Verify Your Updated Branch Dropdown & Email Question

1. Open your **live Google Form link** and submit 1 fake test entry (pick any of the **6 equal Gorontalo branches** and type a test email).
2. Open **MyLiberty Portal** on your phone → tap **Refresh** (top right) → open **Student Intake & Admissions → Pending**.
3. Confirm the student's **name**, **email**, **branch**, **division**, and **WhatsApp number** show up cleanly — then tap **Archive** on the test entry. You're 100% live!
