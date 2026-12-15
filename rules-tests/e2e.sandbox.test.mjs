/**
 * Automated End-to-End (E2E) Sandbox Test Suite — MyLiberty Portal
 * Executes Flows 1 through 5 of docs/E2E_TESTING_RUNDOWN.md automatically
 * against REAL local Firebase Auth (9099) + Firestore (8088) Emulators + real firestore.rules.
 * Live production database (myliberty-portal-gtlo) is NEVER touched.
 */
import test, { before, after } from 'node:test';
import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import { resolve, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { initializeApp, deleteApp } from 'firebase/app';
import {
  getAuth,
  connectAuthEmulator,
  signInWithEmailAndPassword,
  sendPasswordResetEmail,
  signOut,
} from 'firebase/auth';
import {
  getFirestore,
  connectFirestoreEmulator,
  doc,
  getDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  serverTimestamp,
} from 'firebase/firestore';

const __dirname = dirname(fileURLToPath(import.meta.url));
const seedScriptPath = resolve(__dirname, '..', 'scripts', 'seed-local-sandbox.mjs');

const app = initializeApp({
  apiKey: 'fake-sandbox-api-key',
  authDomain: 'myliberty-portal-gtlo.firebaseapp.com',
  projectId: 'myliberty-portal-gtlo',
});
const auth = getAuth(app);
const db = getFirestore(app);
connectAuthEmulator(auth, 'http://127.0.0.1:9099', { disableWarnings: true });
connectFirestoreEmulator(db, '127.0.0.1', 8088);

const TODAY_YMD = new Date(Date.now() + 8 * 3600 * 1000).toISOString().slice(0, 10);
const YESTERDAY_YMD = new Date(Date.now() + 8 * 3600 * 1000 - 24 * 3600 * 1000).toISOString().slice(0, 10);

let ownerUid = '';
let adminUid = '';
let instrUid = '';
let studentUid = '';

async function expectDenied(promise, label) {
  let succeeded = false;
  try {
    await promise;
    succeeded = true;
  } catch (_) {
    // expected permission-denied
  }
  assert.equal(succeeded, false, `Expected Firestore rules to DENY: ${label}`);
}

async function loginAs(email) {
  const cred = await signInWithEmailAndPassword(auth, email, 'sandbox123');
  return cred.user.uid;
}

before(() => {
  // Seed the 5 sandbox accounts, 6 branches, Kiosk device, timetables & starter notice
  execFileSync(process.execPath, [seedScriptPath], { stdio: 'inherit' });
});

after(async () => {
  await signOut(auth).catch(() => {});
  await deleteApp(app).catch(() => {});
});

test('Flow 1 (Owner): Notice Board, Add/Promote/Edit/Deactivate Student, Guardian Link/Unlink & Sat Timetable', async () => {
  instrUid = await loginAs('instructor@sandbox.myliberty.local');
  adminUid = await loginAs('admin@sandbox.myliberty.local');
  studentUid = await loginAs('student@sandbox.myliberty.local');
  ownerUid = await loginAs('owner@sandbox.myliberty.local');

  // Verify Owner profile
  const ownerSnap = await getDoc(doc(db, 'users', ownerUid));
  assert.equal(ownerSnap.exists(), true);
  assert.equal(ownerSnap.data().roles.includes('owner'), true);

  // 1A. Post pinned "All 6 Gorontalo Branches" notice
  await setDoc(doc(db, 'announcements', 'ann_e2e_owner_all'), {
    title: 'Exam Week Starts Monday',
    body: 'Please arrive 15 minutes early.',
    branchId: 'all',
    pinned: true,
    authorUid: ownerUid,
    authorName: 'Sandbox Owner (Owner)',
    createdAt: serverTimestamp(),
  });
  const annSnap = await getDoc(doc(db, 'announcements', 'ann_e2e_owner_all'));
  assert.equal(annSnap.data().branchId, 'all');

  // 1B. Add Student -> Promote (Warrior -> Elite) -> Edit -> Deactivate -> Reactivate
  const budiRef = doc(db, 'users', 'stu_e2e_budi');
  await setDoc(budiRef, {
    displayName: 'Budi Santoso',
    email: 'budi.student@sandbox.local',
    roles: ['student'],
    branchIds: ['kota_gorontalo'],
    badgeToken: 'MLB-E2E1-BUDI',
    badgeActive: true,
    studentDivision: 'english_course',
    ageGroup: 'freshman',
    academicLevel: 'warrior',
  });
  await updateDoc(budiRef, { academicLevel: 'elite' });
  await updateDoc(budiRef, { displayName: 'Budi Santoso Jr.' });
  await updateDoc(budiRef, { badgeActive: false });
  assert.equal((await getDoc(budiRef)).data().badgeActive, false);
  await updateDoc(budiRef, { badgeActive: true });
  const budiFinal = (await getDoc(budiRef)).data();
  assert.equal(budiFinal.displayName, 'Budi Santoso Jr.');
  assert.equal(budiFinal.academicLevel, 'elite');
  assert.equal(budiFinal.badgeActive, true);

  // 1C. Verify & Unlink Parent–Child Guardian Link (/guardianLinks)
  const linkRef = doc(db, 'guardianLinks', `${instrUid}_stu_e2e_budi`);
  await setDoc(linkRef, {
    parentUid: instrUid,
    studentUid: 'stu_e2e_budi',
    branchId: 'kota_gorontalo',
    verifiedByUid: ownerUid,
    createdAt: serverTimestamp(),
  });
  assert.equal((await getDoc(linkRef)).exists(), true);
  await deleteDoc(linkRef);
  assert.equal((await getDoc(linkRef)).exists(), false);

  // 1D. Add Saturday (Sat) Timetable -> Edit Room -> Remove
  const ttRef = doc(db, 'timetables', 'tt_e2e_temp');
  await setDoc(ttRef, {
    branchId: 'kota_gorontalo',
    divisionId: 'english_course',
    className: 'English Elite Saturday Test',
    room: 'Room 105',
    instructorName: 'Sandbox Instructor & Parent',
    dayOfWeek: 'Sat',
    startTime: '09:00',
    endTime: '10:30',
    ageGroup: 'freshman',
    academicLevel: 'elite',
  });
  await updateDoc(ttRef, { room: 'Room 201' });
  assert.equal((await getDoc(ttRef)).data().room, 'Room 201');
  await deleteDoc(ttRef);
  assert.equal((await getDoc(ttRef)).exists(), false);

  // 1E. Staff Tasks & Teaching Materials: Owner creates ALL-6-branches directive & public study link
  const nowMs = Date.now();
  await setDoc(doc(db, 'staffTasks', 'tsk_e2e_owner_all'), {
    id: 'tsk_e2e_owner_all',
    branchId: 'ALL',
    title: 'Verify all branch QR badges',
    details: 'Province-wide pilot check',
    taskType: 'DIRECTIVE',
    priority: 'URGENT',
    isPinned: true,
    assigneeType: 'ALL_STAFF',
    assigneeValue: 'all',
    assigneeName: 'All 6 Branches Staff',
    dueDateWita: TODAY_YMD,
    completed: false,
    completedByUid: null,
    completedByName: null,
    completedAtMillis: null,
    createdByUid: ownerUid,
    createdByName: 'Sandbox Owner',
    createdAtMillis: nowMs,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  await setDoc(doc(db, 'teachingMaterials', 'mat_e2e_pub'), {
    id: 'mat_e2e_pub',
    title: 'Warrior Unit 1 Study Slides',
    description: 'Official student slides',
    url: 'https://docs.google.com/presentation/d/myliberty-e2e-pub',
    materialType: 'SLIDES',
    divisionId: 'english_course',
    academicLevel: 'warrior',
    branchId: 'ALL',
    audience: 'STUDENTS_AND_PARENTS',
    createdByUid: ownerUid,
    createdByName: 'Sandbox Owner',
    createdAtMillis: nowMs,
    createdAt: serverTimestamp(),
  });
  await setDoc(doc(db, 'branchEvents', 'evt_e2e_holiday'), {
    id: 'evt_e2e_holiday',
    title: 'Gorontalo Holiday',
    description: 'All 6 equal branches closed',
    eventType: 'HOLIDAY',
    branchId: 'ALL',
    startDateWita: TODAY_YMD,
    endDateWita: TODAY_YMD,
    classesSuspended: true,
    audience: 'ALL_USERS',
    createdByUid: ownerUid,
    createdByName: 'Sandbox Owner',
    createdAtMillis: nowMs,
    createdAt: serverTimestamp(),
  });
});

test('Flow 2 (Front Office): Branch Notice Scope + Kiosk Employee Clock-In & Student Arrival', async () => {
  const foUid = await loginAs('frontoffice@sandbox.myliberty.local');

  // 2A. Front Office CAN post to own branch (kota_gorontalo)
  await setDoc(doc(db, 'announcements', 'ann_e2e_fo_kota'), {
    title: 'Front Desk Open at 07:30',
    body: 'Scan your QR badge on arrival.',
    branchId: 'kota_gorontalo',
    pinned: false,
    authorUid: foUid,
    authorName: 'Sandbox Front Office',
    createdAt: serverTimestamp(),
  });

  // Front Office CANNOT post to "all" and CANNOT delete Owner's "all" notice
  await expectDenied(
    setDoc(doc(db, 'announcements', 'ann_e2e_fo_bad'), {
      title: 'Unauthorized Province Notice',
      body: 'Should be blocked',
      branchId: 'all',
      authorUid: foUid,
      authorName: 'Sandbox Front Office',
      createdAt: serverTimestamp(),
    }),
    'Front Office posting branchId=all',
  );
  await expectDenied(
    deleteDoc(doc(db, 'announcements', 'ann_e2e_owner_all')),
    'Front Office deleting Owner province-wide notice',
  );

  // 2B. Kiosk Employee Clock-In (deterministic daily ID + verified kioskDeviceId)
  await setDoc(doc(db, 'staffTimeLogs', `${instrUid}_${TODAY_YMD}`), {
    staffUid: instrUid,
    staffName: 'Sandbox Instructor & Parent',
    branchId: 'kota_gorontalo',
    date: TODAY_YMD,
    clockInTime: '07:55 WITA',
    clockOutTime: null,
    clockInAt: serverTimestamp(),
    kioskDeviceId: 'kiosk_kota_gorontalo_fo',
    recordedByUid: foUid,
    updatedAt: serverTimestamp(),
  });
  // Seed yesterday's missing Clock-Out logs for Instructor & Op Admin (to test custom Clock-Out & Maker-Checker in Flow 4)
  await setDoc(doc(db, 'staffTimeLogs', `${instrUid}_${YESTERDAY_YMD}`), {
    staffUid: instrUid,
    staffName: 'Sandbox Instructor & Parent',
    branchId: 'kota_gorontalo',
    date: YESTERDAY_YMD,
    clockInTime: '08:00 WITA',
    clockOutTime: null,
    clockInAt: serverTimestamp(),
    kioskDeviceId: 'kiosk_kota_gorontalo_fo',
    recordedByUid: foUid,
    updatedAt: serverTimestamp(),
  });
  await setDoc(doc(db, 'staffTimeLogs', `${adminUid}_${YESTERDAY_YMD}`), {
    staffUid: adminUid,
    staffName: 'Sandbox Op Admin',
    branchId: 'kota_gorontalo',
    date: YESTERDAY_YMD,
    clockInTime: '08:05 WITA',
    clockOutTime: null,
    clockInAt: serverTimestamp(),
    kioskDeviceId: 'kiosk_kota_gorontalo_fo',
    recordedByUid: foUid,
    updatedAt: serverTimestamp(),
  });

  // 2C. Kiosk Student Front Office Arrival
  await setDoc(doc(db, 'attendanceRecords', `arr_${studentUid}_${TODAY_YMD}`), {
    studentUid,
    studentName: 'Sandbox Student (Master)',
    branchId: 'kota_gorontalo',
    className: 'Branch Arrival',
    date: TODAY_YMD,
    status: 'PRESENT',
    scope: 'BRANCH_ARRIVAL',
    kioskDeviceId: 'kiosk_kota_gorontalo_fo',
    recordedByUid: foUid,
    recordedAt: serverTimestamp(),
  });

  // 2D. Student Intake: Front Office CAN log a PENDING inquiry, CANNOT approve it into APPROVED
  const intakeRef = doc(db, 'studentApplications', 'app_e2e_1');
  await setDoc(intakeRef, {
    studentName: 'Salsa Intake E2E',
    studentEmail: 'salsa.e2e@example.com',
    parentName: 'Ibu Salsa',
    parentPhone: '081234567890',
    branchId: 'kota_gorontalo',
    divisionId: 'english_course',
    ageGroup: 'freshman',
    academicLevel: 'warrior',
    paymentPlan: 'MONTHLY',
    notes: 'Walk-in at Kota Gorontalo desk',
    status: 'PENDING',
    submittedByUid: foUid,
    submittedByName: 'Sandbox Front Office',
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  await expectDenied(
    updateDoc(intakeRef, { status: 'APPROVED', updatedAt: serverTimestamp() }),
    'Front Office approving student application (Strict Directory Authority)',
  );

  // 2E. Tuition Payments: Front Office CAN record own-branch receipt, CANNOT update it (immutable)
  const payRef = doc(db, 'tuitionPayments', 'pay_e2e_1');
  await setDoc(payRef, {
    receiptNumber: 'MLB-202612-E2E1',
    studentUid,
    studentName: 'Sandbox Student (Master)',
    branchId: 'kota_gorontalo',
    divisionId: 'english_course',
    periodLabel: 'December 2026',
    paymentPlan: 'MONTHLY',
    method: 'QRIS',
    amountDueIdr: 350000,
    amountPaidIdr: 350000,
    status: 'PAID',
    parentPhone: '081234567890',
    note: 'Paid via Front Office QRIS',
    recordedByUid: foUid,
    recordedByName: 'Sandbox Front Office',
    createdAt: serverTimestamp(),
  });
  await expectDenied(
    updateDoc(payRef, { amountPaidIdr: 100000 }),
    'Front Office modifying immutable tuition receipt',
  );

  // 2F. Class Batch Management: Front Office CAN create/enroll in own-branch batch,
  // CANNOT delete while enrolledStudentIds is non-empty, CAN delete once empty
  const batchRef = doc(db, 'timetables', 'tt_e2e_fo_batch');
  await setDoc(batchRef, {
    branchId: 'kota_gorontalo',
    divisionId: 'english_course',
    className: 'Front Office Managed Batch',
    room: 'Room 109',
    instructorName: 'Sandbox Instructor & Parent',
    dayOfWeek: 'Fri',
    startTime: '14:00',
    endTime: '15:30',
    enrolledStudentIds: [studentUid],
    maxCapacity: 15,
    minQuorum: 4,
    status: 'OPEN',
  });
  await expectDenied(
    deleteDoc(batchRef),
    'Deleting class batch with active enrolled students',
  );
  await updateDoc(batchRef, { enrolledStudentIds: [] });
  await deleteDoc(batchRef);

  // 2G. Staff Tasks, Staff Leave & Daily Cash Close: Front Office completes task, submits leave, and closes drawer
  const nowMs = Date.now();
  await updateDoc(doc(db, 'staffTasks', 'tsk_e2e_owner_all'), {
    completed: true,
    completedByUid: foUid,
    completedByName: 'Sandbox Front Office',
    completedAtMillis: nowMs,
    updatedAt: serverTimestamp(),
  });
  await setDoc(doc(db, 'staffLeaveRequests', 'lv_e2e_fo_1'), {
    id: 'lv_e2e_fo_1',
    staffUid: foUid,
    staffName: 'Sandbox Front Office',
    roleLabel: 'Front Office',
    branchId: 'kota_gorontalo',
    leaveType: 'IZIN',
    startDateWita: TODAY_YMD,
    endDateWita: TODAY_YMD,
    dayPortion: 'HALF_DAY_PM',
    reason: 'Clinic follow-up',
    status: 'PENDING',
    reviewedByUid: null,
    reviewedByName: null,
    reviewNote: '',
    createdAtMillis: nowMs,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  await setDoc(doc(db, 'dailyCashCloses', `kota_gorontalo_${TODAY_YMD}`), {
    id: `kota_gorontalo_${TODAY_YMD}`,
    branchId: 'kota_gorontalo',
    dateWita: TODAY_YMD,
    expectedCashIdr: 500000,
    countedCashIdr: 500000,
    varianceIdr: 0,
    cashReceiptCount: 1,
    hasDiscrepancy: false,
    note: 'Matched drawer',
    status: 'SUBMITTED',
    submittedByUid: foUid,
    submittedByName: 'Sandbox Front Office',
    verifiedByUid: null,
    verifiedByName: null,
    verifyNote: '',
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  await setDoc(doc(db, 'branchEvents', 'evt_e2e_staff_mtg'), {
    id: 'evt_e2e_staff_mtg',
    title: 'Kota Gorontalo Staff Briefing',
    description: 'Internal front office sync',
    eventType: 'MEETING',
    branchId: 'kota_gorontalo',
    startDateWita: TODAY_YMD,
    endDateWita: TODAY_YMD,
    classesSuspended: false,
    audience: 'STAFF_ONLY',
    createdByUid: foUid,
    createdByName: 'Sandbox Front Office',
    createdAtMillis: nowMs,
    createdAt: serverTimestamp(),
  });
});

test('Flow 3 (Instructor + Parent): Classroom Roll Call + Parent Excuse Note + No Self-Approval', async () => {
  await loginAs('instructor@sandbox.myliberty.local');

  // 3A. Read Kota Gorontalo timetable & Front Office arrival record
  const ttSnap = await getDoc(doc(db, 'timetables', 'tt_sbx_1'));
  assert.equal(ttSnap.exists(), true);
  const arrSnap = await getDoc(doc(db, 'attendanceRecords', `arr_${studentUid}_${TODAY_YMD}`));
  assert.equal(arrSnap.exists(), true);

  // 3B. Class-by-Class Roll Call (deterministic daily ID) + status update preserving recordedAt
  const rollCallRef = doc(db, 'attendanceRecords', `cls_tt_sbx_1_${studentUid}_${TODAY_YMD}`);
  await setDoc(rollCallRef, {
    studentUid,
    studentName: 'Sandbox Student (Master)',
    branchId: 'kota_gorontalo',
    className: 'English Course — Master (Sophomore)',
    date: TODAY_YMD,
    status: 'PRESENT',
    scope: 'CLASSROOM',
    kioskDeviceId: null,
    recordedByUid: instrUid,
    recordedAt: serverTimestamp(),
  });
  await updateDoc(rollCallRef, { status: 'LATE', recordedByUid: instrUid });
  assert.equal((await getDoc(rollCallRef)).data().status, 'LATE');

  // 3C. Submit Parent Digital Excuse Note for linked child
  const excRef = doc(db, 'excuseRequests', 'exc_e2e_1');
  await setDoc(excRef, {
    studentUid,
    studentName: 'Sandbox Student (Master)',
    parentUid: instrUid,
    parentName: 'Sandbox Instructor & Parent',
    branchId: 'kota_gorontalo',
    date: TODAY_YMD,
    reason: 'Dentist appointment',
    status: 'PENDING',
    createdAt: serverTimestamp(),
  });

  // Parent CANNOT self-approve own child's excuse note
  await expectDenied(
    updateDoc(excRef, {
      status: 'APPROVED',
      reviewedByUid: instrUid,
      reviewedByName: 'Sandbox Instructor & Parent',
      reviewedAt: serverTimestamp(),
    }),
    'Parent self-approving own child excuse note',
  );

  // 3D. Academic Progress Report: Instructor CAN create own-branch report, CANNOT modify it (immutable)
  const progRef = doc(db, 'progressReports', 'prg_e2e_1');
  await setDoc(progRef, {
    studentUid,
    studentName: 'Sandbox Student (Master)',
    branchId: 'kota_gorontalo',
    divisionId: 'english_course',
    academicLevel: 'master',
    termLabel: 'Term 4 · 2026-12',
    speakingScore: 82,
    listeningScore: 80,
    readingScore: 85,
    writingScore: 77,
    overallScore: 81,
    promotionReady: true,
    teacherNote: 'Ready for Grand Master level!',
    instructorUid: instrUid,
    instructorName: 'Sandbox Instructor & Parent',
    createdAt: serverTimestamp(),
  });
  await expectDenied(
    updateDoc(progRef, { overallScore: 99 }),
    'Instructor modifying immutable progress report',
  );

  // 3E. Operational Leader (same sandbox user) CAN create & manage own-branch Class Batch
  const opsLeadBatchRef = doc(db, 'timetables', 'tt_e2e_opslead_batch');
  await setDoc(opsLeadBatchRef, {
    branchId: 'kota_gorontalo',
    divisionId: 'english_course',
    className: 'Operational Leader Managed Batch',
    room: 'Room 110',
    instructorName: 'Sandbox Instructor & Parent',
    dayOfWeek: 'Sat',
    startTime: '10:30',
    endTime: '12:00',
    enrolledStudentIds: [studentUid],
    maxCapacity: 12,
    minQuorum: 4,
    status: 'OPEN',
  });
  await updateDoc(opsLeadBatchRef, { enrolledStudentIds: [] });
  await deleteDoc(opsLeadBatchRef);

  // 3F. Staff Leave Maker-Checker (Op Leader approves Front Office's leave) + Instructors-Only Teaching Material
  await updateDoc(doc(db, 'staffLeaveRequests', 'lv_e2e_fo_1'), {
    status: 'APPROVED',
    reviewedByUid: instrUid,
    reviewedByName: 'Sandbox Instructor & Parent',
    reviewNote: 'Approved for afternoon shift cover',
    updatedAt: serverTimestamp(),
  });
  assert.equal((await getDoc(doc(db, 'staffLeaveRequests', 'lv_e2e_fo_1'))).data().status, 'APPROVED');

  await setDoc(doc(db, 'teachingMaterials', 'mat_e2e_priv'), {
    id: 'mat_e2e_priv',
    title: 'Master Answer Key (Staff Only)',
    description: 'Internal teacher rubric',
    url: 'https://drive.google.com/file/d/myliberty-e2e-priv',
    materialType: 'PDF_DOC',
    divisionId: 'english_course',
    academicLevel: 'master',
    branchId: 'kota_gorontalo',
    audience: 'INSTRUCTORS_ONLY',
    createdByUid: instrUid,
    createdByName: 'Sandbox Instructor & Parent',
    createdAtMillis: Date.now(),
    createdAt: serverTimestamp(),
  });
  // 3G. Operational Leader approves Student Intake Application (Maker-Checker: Front Office submitted -> Ops Leader approves)
  const intakeRef = doc(db, 'studentApplications', 'app_e2e_1');
  await updateDoc(intakeRef, {
    status: 'APPROVED',
    academicLevel: 'elite',
    paymentPlan: 'PER_TERM',
    enrolledStudentUid: 'usr_e2e_enrolled_1',
    reviewedByUid: instrUid,
    reviewedByName: 'Sandbox Instructor & Parent',
    updatedAt: serverTimestamp(),
  });
  assert.equal((await getDoc(intakeRef)).data().status, 'APPROVED');

  // 3H. Front Office approves Parent Excuse Note (Maker-Checker: Parent submitted -> Front Office approves)
  const foUidForExcuse = await loginAs('frontoffice@sandbox.myliberty.local');
  const excRefForFo = doc(db, 'excuseRequests', 'exc_e2e_1');
  await updateDoc(excRefForFo, {
    status: 'APPROVED',
    reviewedByUid: foUidForExcuse,
    reviewedByName: 'Sandbox Front Office',
    reviewedAt: serverTimestamp(),
  });
  assert.equal((await getDoc(excRefForFo)).data().status, 'APPROVED');
});

test('Flow 4 (Operational Admin — Pure HR): Staff-Only Directory, Custom Clock-Out + Maker-Checker, Audit Log & Student Blocks', async () => {
  const activeAdminUid = await loginAs('admin@sandbox.myliberty.local');

  // 4A. Operational Admin CANNOT post announcements (strictly Owner & Front Office)
  await expectDenied(
    setDoc(doc(db, 'announcements', 'ann_e2e_ops_bad'), {
      title: 'Ops Notice',
      body: 'Should be denied',
      branchId: 'kota_gorontalo',
      authorUid: activeAdminUid,
      authorName: 'Sandbox Op Admin',
      createdAt: serverTimestamp(),
    }),
    'Operational Admin posting announcement',
  );

  // 4A-2. Operational Admin CANNOT record tuition payments (strictly Owner & Front Office)
  await expectDenied(
    setDoc(doc(db, 'tuitionPayments', 'pay_e2e_ops_bad'), {
      receiptNumber: 'MLB-202612-OPS1',
      studentUid,
      studentName: 'Sandbox Student (Master)',
      branchId: 'kota_gorontalo',
      divisionId: 'english_course',
      periodLabel: 'December 2026',
      paymentPlan: 'MONTHLY',
      method: 'CASH',
      amountDueIdr: 350000,
      amountPaidIdr: 350000,
      status: 'PAID',
      recordedByUid: activeAdminUid,
      recordedByName: 'Sandbox Op Admin',
      createdAt: serverTimestamp(),
    }),
    'Operational Admin recording tuition payment',
  );

  // 4A-3. Operational Admin CANNOT create/manage Class Batches (strictly Owner, Front Office, Operational Leader)
  await expectDenied(
    setDoc(doc(db, 'timetables', 'tt_e2e_ops_bad'), {
      branchId: 'kota_gorontalo',
      divisionId: 'english_course',
      className: 'Blocked Ops Admin Batch',
      room: 'Room 101',
      instructorName: 'Sandbox Instructor & Parent',
      dayOfWeek: 'Fri',
      startTime: '16:00',
      endTime: '17:30',
      maxCapacity: 15,
      minQuorum: 4,
      status: 'OPEN',
    }),
    'Operational Admin creating class batch',
  );

  // 4B. Operational Admin CANNOT edit or deactivate Owner (Executive protection)
  await expectDenied(
    updateDoc(doc(db, 'users', ownerUid), { displayName: 'Tampered Owner' }),
    'Operational Admin editing Owner',
  );

  // 4C. Custom Missing Clock-Out Fix (15:30 WITA + reason) & Maker-Checker self-approval block
  await expectDenied(
    updateDoc(doc(db, 'staffTimeLogs', `${activeAdminUid}_${YESTERDAY_YMD}`), {
      clockOutTime: '17:00 WITA',
      clockOutAt: serverTimestamp(),
      note: 'Self-approval attempt',
      updatedAt: serverTimestamp(),
    }),
    'Operational Admin self-approving own missed Clock-Out',
  );
  const instrYesterdayRef = doc(db, 'staffTimeLogs', `${instrUid}_${YESTERDAY_YMD}`);
  await updateDoc(instrYesterdayRef, {
    clockOutTime: '15:30 WITA',
    clockOutAt: serverTimestamp(),
    note: 'Verified by Sandbox Op Admin: Left early for doctor visit',
    updatedAt: serverTimestamp(),
  });
  assert.equal((await getDoc(instrYesterdayRef)).data().clockOutTime, '15:30 WITA');

  // 4D. Pure HR Operational Admin is DENIED Student/Parent data, Excuses, Intake & Progress Reports,
  // CAN create/update non-executive Staff profiles, and CAN write Append-Only Audit Logs
  await expectDenied(
    getDoc(doc(db, 'excuseRequests', 'exc_e2e_1')),
    'Operational Admin (HR) reading Parent Excuse Note',
  );
  await expectDenied(
    getDoc(doc(db, 'studentApplications', 'app_e2e_1')),
    'Operational Admin (HR) reading Student Intake application',
  );
  await expectDenied(
    getDoc(doc(db, 'progressReports', 'prg_e2e_1')),
    'Operational Admin (HR) reading Student Progress Report',
  );
  await expectDenied(
    getDoc(doc(db, 'attendanceRecords', `arr_${studentUid}_${TODAY_YMD}`)),
    'Operational Admin (HR) reading Student Attendance',
  );
  await expectDenied(
    updateDoc(doc(db, 'users', 'stu_e2e_budi'), { displayName: 'HR Tampered Student' }),
    'Operational Admin (HR) editing Student profile',
  );
  const hrStaffRef = doc(db, 'users', 'usr_e2e_hr_staff');
  await setDoc(hrStaffRef, {
    displayName: 'E2E New Instructor',
    email: 'e2e.instructor@sandbox.local',
    roles: ['instructor'],
    branchIds: ['kota_gorontalo'],
    badgeToken: 'MLB-E2E4-STFF',
    badgeActive: true,
  });
  assert.equal((await getDoc(hrStaffRef)).exists(), true);

  const auditRef = doc(db, 'auditLogs', 'aud_e2e_1');
  await setDoc(auditRef, {
    actorUid: activeAdminUid,
    actorName: 'Sandbox Op Admin',
    branchId: 'kota_gorontalo',
    action: 'Missing Clock-Out Resolved',
    detail: 'Set Clock-Out to 15:30 WITA',
    reason: 'Left early for doctor visit',
    timestamp: serverTimestamp(),
  });
  // Audit Log is strictly append-only (update & delete must fail)
  await expectDenied(updateDoc(auditRef, { detail: 'Tampered' }), 'Updating audit log');
  await expectDenied(deleteDoc(auditRef), 'Deleting audit log');

  // 4E. Operational Admin is EXPLICITLY EXCLUDED from Daily Cash Close (/dailyCashCloses)
  await expectDenied(
    getDoc(doc(db, 'dailyCashCloses', `kota_gorontalo_${TODAY_YMD}`)),
    'Operational Admin reading Daily Cash Close',
  );
});

test('Flow 5 (Student): Read-Only Profile, Timetable, Notice Board, Forgot Password & Write Blocks', async () => {
  await loginAs('student@sandbox.myliberty.local');

  // 5A. Forgot Password email reset works against Auth Emulator
  await sendPasswordResetEmail(auth, 'student@sandbox.myliberty.local');

  // 5A. Student CAN read own profile, timetable, "all" notice, own branch notice, and own attendance
  assert.equal((await getDoc(doc(db, 'users', studentUid))).exists(), true);
  assert.equal((await getDoc(doc(db, 'timetables', 'tt_sbx_1'))).exists(), true);
  assert.equal((await getDoc(doc(db, 'announcements', 'ann_e2e_owner_all'))).exists(), true);
  assert.equal((await getDoc(doc(db, 'announcements', 'ann_e2e_fo_kota'))).exists(), true);
  assert.equal((await getDoc(doc(db, 'attendanceRecords', `cls_tt_sbx_1_${studentUid}_${TODAY_YMD}`))).exists(), true);
  assert.equal((await getDoc(doc(db, 'tuitionPayments', 'pay_e2e_1'))).exists(), true);
  assert.equal((await getDoc(doc(db, 'progressReports', 'prg_e2e_1'))).exists(), true);

  // 5B. Student CANNOT escalate own role, level, or badgeActive, and CANNOT post notices or edit/delete receipts
  await expectDenied(
    updateDoc(doc(db, 'users', studentUid), { roles: ['owner'] }),
    'Student self-escalating role',
  );
  await expectDenied(
    updateDoc(doc(db, 'users', studentUid), { academicLevel: 'epic' }),
    'Student self-promoting academic level',
  );
  await expectDenied(
    setDoc(doc(db, 'announcements', 'ann_e2e_stu_bad'), {
      title: 'Student Notice',
      body: 'Blocked',
      branchId: 'kota_gorontalo',
      authorUid: studentUid,
      authorName: 'Student',
      createdAt: serverTimestamp(),
    }),
    'Student posting announcement',
  );
  await expectDenied(
    deleteDoc(doc(db, 'tuitionPayments', 'pay_e2e_1')),
    'Student deleting tuition receipt',
  );
  await expectDenied(
    deleteDoc(doc(db, 'progressReports', 'prg_e2e_1')),
    'Student deleting progress report',
  );

  // 5C. Student CAN read STUDENTS_AND_PARENTS Teaching Materials, DENIED INSTRUCTORS_ONLY + Staff Tasks/Leave/Cash Close
  assert.equal((await getDoc(doc(db, 'teachingMaterials', 'mat_e2e_pub'))).exists(), true);
  await expectDenied(getDoc(doc(db, 'teachingMaterials', 'mat_e2e_priv')), 'Student reading Instructors-Only material');
  await expectDenied(getDoc(doc(db, 'staffTasks', 'tsk_e2e_owner_all')), 'Student reading Staff Tasks');
  await expectDenied(getDoc(doc(db, 'staffLeaveRequests', 'lv_e2e_fo_1')), 'Student reading Staff Leave');
  await expectDenied(getDoc(doc(db, 'dailyCashCloses', `kota_gorontalo_${TODAY_YMD}`)), 'Student reading Daily Cash Close');
  assert.equal((await getDoc(doc(db, 'branchEvents', 'evt_e2e_holiday'))).exists(), true);
  await expectDenied(getDoc(doc(db, 'branchEvents', 'evt_e2e_staff_mtg')), 'Student reading STAFF_ONLY branch event');
});
