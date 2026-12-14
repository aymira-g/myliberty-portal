/**
 * MyLiberty Portal — Google Forms -> Android App Auto-Intake Bridge ($0 Spark Plan)
 *
 * When a parent or student submits your Google Registration Form (from Instagram,
 * WhatsApp, or QR poster), this free Google Apps Script automatically writes a
 * PENDING application straight into Cloud Firestore `/studentApplications` on
 * `myliberty-portal-gtlo`, where it appears immediately in the Android app's
 * `Intake -> Pending` tab.
 *
 * SETUP (3 minutes — see docs/GOOGLE_FORM_BRIDGE.md):
 * 1. Open your Google Form (or linked Response Sheet) -> Extensions -> Apps Script.
 * 2. Paste this entire file and click Save.
 * 3. Go to Project Settings (gear icon) -> Script Properties -> Add:
 *    - `SERVICE_ACCOUNT_KEY` = paste the ENTIRE Firebase Service Account JSON file
 *      (downloaded from Firebase Console -> Project Settings -> Service accounts ->
 *      Generate new private key for `myliberty-portal-gtlo`).
 * 4. Add a Trigger (clock icon):
 *    - Function: `onFormSubmit`
 *    - Event source: `From form` (or `From spreadsheet`) -> Event type: `On form submit`.
 * 5. Select `testConnection` in the top dropdown and click Run to verify!
 */

const props = PropertiesService.getScriptProperties();

// ── FIELD MAPPING: matches your Google Form question titles (case-insensitive) ──
const FIELD_MAP = {
  branch: "PILIHAN CABANG",
  program: "PROGRAM",
  classType: "JENIS KELAS",
  studentName: "NAMA LENGKAP",
  studentEmail: "EMAIL",
  phone: "NOMOR HP PENDAFTAR",
  fatherName: "NAMA AYAH",
  fatherPhone: "NOMOR HP AYAH",
  motherName: "NAMA IBU",
  motherPhone: "NOMOR HP IBU",
  address: "ALAMAT LENGKAP",
  schoolOrJob: "NAMA SEKOLAH/UNIVERSITAS/PEKERJAAN",
  classOrSemester: "KELAS/SEMESTER/JABATAN",
  referralSource: "DARI MANAKAH ANDA MEMPEROLEH INFORMASI MENGENAI MYLIBERTY?",
};

function getFirebaseProjectId_() {
  let pid = props.getProperty("FIREBASE_PROJECT_ID");
  if (!pid) {
    const rawKey = props.getProperty("SERVICE_ACCOUNT_KEY") || "";
    if (rawKey.trim().startsWith("{")) {
      try {
        pid = JSON.parse(rawKey).project_id;
      } catch (_) {}
    }
  }
  return (pid || "myliberty-portal-gtlo").trim().replace(/^["']|["']$/g, "");
}

function getServiceAccountEmail_() {
  let email = props.getProperty("SERVICE_ACCOUNT_EMAIL");
  if (!email) {
    const rawKey = props.getProperty("SERVICE_ACCOUNT_KEY") || "";
    if (rawKey.trim().startsWith("{")) {
      try {
        email = JSON.parse(rawKey).client_email;
      } catch (_) {}
    }
  }
  if (!email) {
    throw new Error(
      "Missing SERVICE_ACCOUNT_EMAIL. Paste your full Firebase Service Account JSON into Script Property 'SERVICE_ACCOUNT_KEY'."
    );
  }
  return email.trim().replace(/^["']|["']$/g, "");
}

function getServiceAccountKey_() {
  let raw = props.getProperty("SERVICE_ACCOUNT_KEY");
  if (!raw || !raw.trim()) {
    throw new Error(
      "Missing SERVICE_ACCOUNT_KEY. Add it in Project Settings -> Script Properties."
    );
  }
  raw = raw.trim();
  if (raw.startsWith("{")) {
    try {
      const parsed = JSON.parse(raw);
      if (parsed.private_key) raw = parsed.private_key;
    } catch (_) {}
  }
  raw = raw.replace(/^["']|["']$/g, "").trim().replace(/\\n/g, "\n");
  if (!raw.includes("BEGIN PRIVATE KEY") && !raw.includes("BEGIN RSA PRIVATE KEY")) {
    throw new Error(
      "Invalid SERVICE_ACCOUNT_KEY. Paste the entire downloaded Firebase Service Account JSON file."
    );
  }
  return raw;
}

function base64UrlEncode_(input) {
  return Utilities.base64Encode(input)
    .replace(/\+/g, "-")
    .replace(/\//g, "_")
    .replace(/=+$/, "");
}

function getAccessToken_() {
  const header = { alg: "RS256", typ: "JWT" };
  const now = Math.floor(Date.now() / 1000);
  const claims = {
    iss: getServiceAccountEmail_(),
    scope: "https://www.googleapis.com/auth/datastore",
    aud: "https://oauth2.googleapis.com/token",
    exp: now + 3600,
    iat: now,
  };
  const toSign =
    base64UrlEncode_(JSON.stringify(header)) +
    "." +
    base64UrlEncode_(JSON.stringify(claims));
  const sig = Utilities.computeRsaSha256Signature(toSign, getServiceAccountKey_());
  const jwt = toSign + "." + base64UrlEncode_(sig);

  const res = UrlFetchApp.fetch("https://oauth2.googleapis.com/token", {
    method: "post",
    payload: {
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion: jwt,
    },
    muteHttpExceptions: true,
  });

  const data = JSON.parse(res.getContentText());
  if (!data.access_token) {
    throw new Error("Google OAuth failed: " + res.getContentText());
  }
  return data.access_token;
}

/**
 * Maps form branch text to one of the 6 equal Gorontalo branch IDs.
 * Order matters: checks `gorontalo utara` and `kabupaten gorontalo` before `kota gorontalo`.
 */
function normalizeBranchId_(rawBranch) {
  const b = String(rawBranch || "").toLowerCase().trim();
  if (b.includes("utara") || b.includes("gorut") || b.includes("kwandang")) {
    return "kab_gorontalo_utara";
  }
  if (b.includes("bone") || b.includes("bolango") || b.includes("suwawa")) {
    return "kab_bone_bolango";
  }
  if (b.includes("boalemo") || b.includes("tilamuta")) {
    return "kab_boalemo";
  }
  if (b.includes("pohuwato") || b.includes("marisa")) {
    return "kab_pohuwato";
  }
  if (b.includes("limboto") || b.includes("kabupaten gorontalo") || b.includes("kab. gorontalo") || b.includes("kab gorontalo")) {
    return "kab_gorontalo";
  }
  return "kota_gorontalo";
}

/**
 * Maps form program text to one of the 4 official MyLiberty division IDs.
 */
function normalizeDivisionId_(rawProgram) {
  const p = String(rawProgram || "").toLowerCase().trim();
  if (/\b(kindergarten|kids|paud|tk|nursery|preschool|playgroup)\b/i.test(p)) {
    return "kids_division";
  }
  if (/\b(toefl|ielts)\b/i.test(p)) {
    return "toefl";
  }
  if (/\b(professional|profesi|karyawan|corporate|business|hotel|hospitality)\b/i.test(p)) {
    return "professional_school";
  }
  return "english_course";
}

function buildFallbackEmail_(studentName) {
  const slug = String(studentName || "student")
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, ".")
    .replace(/^\.+|\.+$/g, "")
    .slice(0, 32) || "student";
  const rand = Math.floor(1000 + Math.random() * 9000);
  return `${slug}.${rand}@intake.myliberty.sch.id`;
}

function sanitizeEmail_(rawEmail, studentName) {
  const clean = String(rawEmail || "").trim().toLowerCase();
  if (/^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}$/.test(clean) && clean.length <= 254) {
    return clean;
  }
  return buildFallbackEmail_(studentName);
}

function extractFormAnswers_(e) {
  if (!e) return null;

  // Case 1: Google Sheets "On form submit" trigger
  if (e.namedValues && typeof e.namedValues === "object") {
    const map = {};
    for (const [k, v] of Object.entries(e.namedValues)) {
      const cleanKey = String(k || "").trim().toUpperCase();
      const val = Array.isArray(v) ? (v[0] || "") : (v || "");
      map[cleanKey] = String(val).trim();
    }
    return map;
  }

  // Case 2: Google Forms native "On form submit" trigger
  if (e.response && typeof e.response.getItemResponses === "function") {
    const map = {};
    const respondentEmail =
      typeof e.response.getRespondentEmail === "function"
        ? e.response.getRespondentEmail()
        : "";
    if (respondentEmail) {
      map["EMAIL"] = String(respondentEmail).trim();
    }
    const itemResponses = e.response.getItemResponses();
    for (const itemResponse of itemResponses) {
      const title = String(itemResponse.getItem().getTitle() || "").trim().toUpperCase();
      const resp = itemResponse.getResponse();
      const val = Array.isArray(resp) ? (resp[0] || "") : (resp || "");
      map[title] = String(val).trim();
    }
    return map;
  }

  return null;
}

function findAnswer_(answers, targetQuestion) {
  const target = String(targetQuestion || "").trim().toUpperCase();
  if (answers[target] !== undefined && answers[target] !== "") {
    return answers[target];
  }
  for (const [q, val] of Object.entries(answers)) {
    if ((q.includes(target) || target.includes(q)) && val !== "") {
      return val;
    }
  }
  return "";
}

function writeStudentApplicationToFirestore_(payload) {
  const projectId = getFirebaseProjectId_();
  const token = getAccessToken_();
  const nowIso = new Date().toISOString();
  const docId = "app_gf_" + Utilities.getUuid().replace(/-/g, "").slice(0, 12);

  const firestoreDoc = {
    fields: {
      studentName: { stringValue: String(payload.studentName).slice(0, 100) },
      studentEmail: { stringValue: String(payload.studentEmail).slice(0, 120) },
      parentName: { stringValue: String(payload.parentName || "").slice(0, 100) },
      parentPhone: { stringValue: String(payload.parentPhone || "").slice(0, 32) },
      branchId: { stringValue: payload.branchId },
      divisionId: { stringValue: payload.divisionId },
      ageGroup: { nullValue: null },
      academicLevel: { nullValue: null },
      paymentPlan: { stringValue: "MONTHLY" },
      notes: { stringValue: String(payload.notes || "").slice(0, 500) },
      status: { stringValue: "PENDING" },
      submittedByUid: { stringValue: "google_forms_sync" },
      submittedByName: { stringValue: "Google Forms Auto-Intake" },
      createdAt: { timestampValue: nowIso },
      updatedAt: { timestampValue: nowIso },
    },
  };

  const url =
    `https://firestore.googleapis.com/v1/projects/${projectId}/databases/(default)/documents/studentApplications?documentId=${docId}`;

  const res = UrlFetchApp.fetch(url, {
    method: "post",
    contentType: "application/json",
    headers: { Authorization: "Bearer " + token },
    payload: JSON.stringify(firestoreDoc),
    muteHttpExceptions: true,
  });

  const code = res.getResponseCode();
  if (code < 200 || code >= 300) {
    throw new Error(`Firestore write failed (HTTP ${code}): ${res.getContentText()}`);
  }
  return docId;
}

function onFormSubmit(e) {
  if (!e) {
    throw new Error(
      "Do not click Run on 'onFormSubmit' directly. Select 'testConnection' from the dropdown and click Run instead."
    );
  }

  const answers = extractFormAnswers_(e);
  if (!answers || Object.keys(answers).length === 0) {
    throw new Error("Could not read answers from form submission event.");
  }

  let studentName = findAnswer_(answers, FIELD_MAP.studentName);
  if (!studentName) {
    for (const [q, val] of Object.entries(answers)) {
      if (q.includes("NAMA") && !q.includes("AYAH") && !q.includes("IBU") && !q.includes("SEKOLAH") && val) {
        studentName = val;
        break;
      }
    }
  }
  if (!studentName) {
    throw new Error("Student name not found. Questions detected: " + Object.keys(answers).join(", "));
  }

  let rawEmail = findAnswer_(answers, FIELD_MAP.studentEmail);
  if (!rawEmail) {
    for (const [q, val] of Object.entries(answers)) {
      if ((q.includes("EMAIL") || q.includes("E-MAIL")) && val) {
        rawEmail = val;
        break;
      }
    }
  }
  const studentEmail = sanitizeEmail_(rawEmail, studentName);

  let rawBranch = findAnswer_(answers, FIELD_MAP.branch);
  if (!rawBranch) {
    for (const [q, val] of Object.entries(answers)) {
      if ((q.includes("CABANG") || q.includes("LOKASI") || q.includes("BRANCH")) && val) {
        rawBranch = val;
        break;
      }
    }
  }
  const rawProgram = findAnswer_(answers, FIELD_MAP.program);
  const classType = findAnswer_(answers, FIELD_MAP.classType);
  const fatherName = findAnswer_(answers, FIELD_MAP.fatherName);
  const motherName = findAnswer_(answers, FIELD_MAP.motherName);
  const parentName = motherName || fatherName || "";

  let parentPhone =
    findAnswer_(answers, FIELD_MAP.motherPhone) ||
    findAnswer_(answers, FIELD_MAP.fatherPhone) ||
    findAnswer_(answers, FIELD_MAP.phone) ||
    "";
  if (!parentPhone) {
    for (const [q, val] of Object.entries(answers)) {
      if ((q.includes("HP") || q.includes("TELEPON") || q.includes("WA") || q.includes("WHATSAPP")) && val) {
        parentPhone = val;
        break;
      }
    }
  }

  const noteParts = [];
  if (rawProgram) noteParts.push("Program: " + rawProgram);
  if (classType) noteParts.push("Class: " + classType);
  const school = findAnswer_(answers, FIELD_MAP.schoolOrJob);
  if (school) noteParts.push("School/Job: " + school);
  const grade = findAnswer_(answers, FIELD_MAP.classOrSemester);
  if (grade) noteParts.push("Grade: " + grade);
  const addr = findAnswer_(answers, FIELD_MAP.address);
  if (addr) noteParts.push("Address: " + addr);
  const ref = findAnswer_(answers, FIELD_MAP.referralSource);
  if (ref) noteParts.push("Source: " + ref);

  const docId = writeStudentApplicationToFirestore_({
    studentName: studentName,
    studentEmail: studentEmail,
    parentName: parentName,
    parentPhone: parentPhone,
    branchId: normalizeBranchId_(rawBranch),
    divisionId: normalizeDivisionId_(rawProgram),
    notes: noteParts.join(" · ") || "Submitted via Google Registration Form",
  });

  Logger.log("Synced Google Form intake to /studentApplications/" + docId + " (" + studentName + ")");
}

/**
 * Safe 1-click DRY-RUN connection test: verifies your Firebase Service Account
 * credentials & project ID WITHOUT writing any test records into production.
 */
function testConnection() {
  const token = getAccessToken_();
  const projectId = getFirebaseProjectId_();
  Logger.log("SUCCESS! Authenticated with Firebase project: " + projectId + " (token length " + token.length + ").");
  Logger.log("Dry-run complete — no production records were written. Run testSubmit() if you want to send a sample applicant.");
}

/**
 * Optional live pipeline test: writes 1 sample PENDING test entry to
 * `myliberty-portal-gtlo` so you can verify it appears in the Android app's
 * Intake -> Pending tab (safe to archive right after).
 */
function testSubmit() {
  const docId = writeStudentApplicationToFirestore_({
    studentName: "Test Google Form Sync",
    studentEmail: "test.sync@intake.myliberty.sch.id",
    parentName: "Test Parent",
    parentPhone: "081234567890",
    branchId: "kota_gorontalo",
    divisionId: "english_course",
    notes: "Connection test from Google Apps Script (safe to archive).",
  });
  Logger.log("SUCCESS! Created /studentApplications/" + docId + " on project " + getFirebaseProjectId_());
}
