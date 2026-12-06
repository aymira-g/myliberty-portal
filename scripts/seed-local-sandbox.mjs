// Seeds the 100% LOCAL Firebase Emulator Suite (127.0.0.1:9099 & 127.0.0.1:8088)
// NEVER touches the live production database (myliberty-portal-gtlo).

const PROJECT_ID = 'myliberty-portal-gtlo';
const AUTH_BASE = 'http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1';
const FS_BASE = `http://127.0.0.1:8088/v1/projects/${PROJECT_ID}/databases/(default)/documents`;

const ALL_BRANCHES = [
  { id: 'kota_gorontalo', displayName: 'Kota Gorontalo', isPilot: true },
  { id: 'kab_gorontalo', displayName: 'Kabupaten Gorontalo', isPilot: false },
  { id: 'kab_bone_bolango', displayName: 'Kabupaten Bone Bolango', isPilot: false },
  { id: 'kab_boalemo', displayName: 'Kabupaten Boalemo', isPilot: false },
  { id: 'kab_pohuwato', displayName: 'Kabupaten Pohuwato', isPilot: false },
  { id: 'kab_gorontalo_utara', displayName: 'Kabupaten Gorontalo Utara', isPilot: false },
];

function toFsValue(v) {
  if (v === null || v === undefined) return { nullValue: null };
  if (typeof v === 'boolean') return { booleanValue: v };
  if (typeof v === 'number') return { integerValue: String(v) };
  if (typeof v === 'string') return { stringValue: v };
  if (v instanceof Date) return { timestampValue: v.toISOString() };
  if (Array.isArray(v)) return { arrayValue: { values: v.map(toFsValue) } };
  if (typeof v === 'object') {
    const fields = {};
    for (const [k, val] of Object.entries(v)) fields[k] = toFsValue(val);
    return { mapValue: { fields } };
  }
  return { stringValue: String(v) };
}

async function putFsDoc(path, data) {
  const fields = {};
  for (const [k, val] of Object.entries(data)) {
    if (val !== undefined) fields[k] = toFsValue(val);
  }
  const res = await fetch(`${FS_BASE}/${path}`, {
    method: 'PATCH',
    headers: {
      'Content-Type': 'application/json',
      Authorization: 'Bearer owner',
    },
    body: JSON.stringify({ fields }),
  });
  if (!res.ok) {
    throw new Error(`Firestore seed failed for ${path}: ${res.status} ${await res.text()}`);
  }
}

async function createAuthUser(email, password, displayName) {
  const res = await fetch(`${AUTH_BASE}/accounts:signUp?key=fake-api-key`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email, password, displayName, returnSecureToken: true }),
  });
  const json = await res.json();
  if (json.localId) return json.localId;
  // If already exists, sign in to retrieve localId
  const signInRes = await fetch(`${AUTH_BASE}/accounts:signInWithPassword?key=fake-api-key`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email, password, returnSecureToken: true }),
  });
  const signInJson = await signInRes.json();
  if (!signInJson.localId) {
    throw new Error(`Auth seed failed for ${email}: ${JSON.stringify(signInJson)}`);
  }
  return signInJson.localId;
}

async function waitForEmulators() {
  for (let i = 0; i < 30; i++) {
    try {
      const r1 = await fetch('http://127.0.0.1:8088/');
      const r2 = await fetch('http://127.0.0.1:9099/');
      if (r1.ok || r1.status < 500) {
        if (r2.ok || r2.status < 500) return;
      }
    } catch (_) {
      // keep waiting
    }
    await new Promise((r) => setTimeout(r, 1000));
  }
  throw new Error('Local Firebase Emulators did not start on ports 8088/9099 within 30 seconds.');
}

async function main() {
  await waitForEmulators();
  console.log('Local Firebase Emulators detected! Seeding sandbox accounts & Kota Gorontalo data...');

  const now = new Date();

  // 1. Seed 6 Equal Gorontalo Branches
  for (const b of ALL_BRANCHES) {
    await putFsDoc(`branches/${b.id}`, {
      displayName: b.displayName,
      isPilot: b.isPilot,
      active: true,
      updatedAt: now,
    });
  }

  // 2. Create 5 Sandbox Auth Users (password: sandbox123)
  const ownerUid = await createAuthUser('owner@sandbox.myliberty.local', 'sandbox123', 'Sandbox Owner');
  const adminUid = await createAuthUser('admin@sandbox.myliberty.local', 'sandbox123', 'Sandbox Op Admin');
  const foUid = await createAuthUser('frontoffice@sandbox.myliberty.local', 'sandbox123', 'Sandbox Front Office');
  const instrUid = await createAuthUser('instructor@sandbox.myliberty.local', 'sandbox123', 'Sandbox Instructor & Parent');
  const studentUid = await createAuthUser('student@sandbox.myliberty.local', 'sandbox123', 'Sandbox Student (Master)');

  // 3. Seed Firestore /users profiles
  await putFsDoc(`users/${ownerUid}`, {
    displayName: 'Sandbox Owner',
    email: 'owner@sandbox.myliberty.local',
    roles: ['owner'],
    branchIds: ALL_BRANCHES.map((b) => b.id),
    badgeToken: 'MLB-SBOX-OWNR',
    badgeActive: true,
  });

  await putFsDoc(`users/${adminUid}`, {
    displayName: 'Sandbox Op Admin',
    email: 'admin@sandbox.myliberty.local',
    roles: ['operational_admin'],
    branchIds: ['kota_gorontalo'],
    badgeToken: 'MLB-SBOX-ADMN',
    badgeActive: true,
  });

  await putFsDoc(`users/${foUid}`, {
    displayName: 'Sandbox Front Office',
    email: 'frontoffice@sandbox.myliberty.local',
    roles: ['front_office'],
    branchIds: ['kota_gorontalo'],
    badgeToken: 'MLB-SBOX-FO01',
    badgeActive: true,
  });

  await putFsDoc(`users/${studentUid}`, {
    displayName: 'Sandbox Student (Master)',
    email: 'student@sandbox.myliberty.local',
    roles: ['student'],
    branchIds: ['kota_gorontalo'],
    badgeToken: 'MLB-SBOX-STU1',
    badgeActive: true,
    studentDivision: 'english_course',
    ageGroup: 'sophomore',
    academicLevel: 'master',
  });

  await putFsDoc(`users/${instrUid}`, {
    displayName: 'Sandbox Instructor & Parent',
    email: 'instructor@sandbox.myliberty.local',
    roles: ['instructor', 'operational_leader', 'parent'],
    branchIds: ['kota_gorontalo'],
    badgeToken: 'MLB-SBOX-INST',
    badgeActive: true,
    linkedStudentIds: [studentUid],
  });

  // 4. Register Approved Kota Gorontalo Front Office Kiosk
  await putFsDoc('kioskDevices/kiosk_kota_gorontalo_fo', {
    branchId: 'kota_gorontalo',
    label: 'Kota Gorontalo Front Office Kiosk (Sandbox)',
    active: true,
    registeredByUid: ownerUid,
  });

  // 5. Seed Starter Timetables
  await putFsDoc('timetables/tt_sbx_1', {
    branchId: 'kota_gorontalo',
    divisionId: 'english_course',
    className: 'English Course — Master (Sophomore)',
    room: 'Room 102',
    instructorName: 'Sandbox Instructor & Parent',
    dayOfWeek: 'Mon',
    startTime: '14:00',
    endTime: '15:30',
    ageGroup: 'sophomore',
    academicLevel: 'master',
  });

  await putFsDoc('timetables/tt_sbx_2', {
    branchId: 'kota_gorontalo',
    divisionId: 'kids_division',
    className: 'Kindergarten A — Morning Fun',
    room: 'Kids Room A',
    instructorName: 'Sandbox Instructor & Parent',
    dayOfWeek: 'Mon',
    startTime: '08:00',
    endTime: '10:30',
    ageGroup: 'kindergarten_a',
  });

  // 6. Seed Starter Notice Board Announcement
  await putFsDoc('announcements/ann_sbx_1', {
    title: 'Local Sandbox Active (Live DB Untouched)',
    body: 'You are testing against your local PC Firebase Emulator. Feel free to add people, scan badges, test roll call, and post notices safely!',
    branchId: 'all',
    pinned: true,
    authorUid: ownerUid,
    authorName: 'Sandbox Owner (Owner)',
    createdAt: now,
  });

  console.log('');
  console.log('===============================================================');
  console.log('  LOCAL SANDBOX READY! (Live database is 100% untouched)');
  console.log('  Browser Dashboard: http://localhost:4000');
  console.log('  Password for all 5 sandbox accounts: sandbox123');
  console.log('   - owner@sandbox.myliberty.local        (Owner)');
  console.log('   - admin@sandbox.myliberty.local        (Operational Admin)');
  console.log('   - frontoffice@sandbox.myliberty.local  (Front Office)');
  console.log('   - instructor@sandbox.myliberty.local   (Instructor + Parent)');
  console.log('   - student@sandbox.myliberty.local      (Student Master)');
  console.log('===============================================================');
}

main().catch((err) => {
  console.error('Sandbox seed error:', err);
  process.exit(1);
});
