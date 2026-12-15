import { readFileSync } from 'node:fs';
import { resolve, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import test, { before, after, beforeEach } from 'node:test';
import {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} from '@firebase/rules-unit-testing';
import {
  doc,
  getDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  serverTimestamp,
} from 'firebase/firestore';

const __dirname = dirname(fileURLToPath(import.meta.url));
const rulesPath = resolve(__dirname, '..', 'firestore.rules');

let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: 'myliberty-portal-gtlo',
    firestore: {
      host: '127.0.0.1',
      port: 8088,
      rules: readFileSync(rulesPath, 'utf8'),
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  await testEnv.clearFirestore();
  // Seed test users, approved Kiosk device, and cross-branch timetable bypassing rules
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'users', 'uid_owner'), {
      displayName: 'Hendra Podungge',
      email: 'owner@myliberty.sch.id',
      roles: ['owner'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-1A2Z-8W5E',
      badgeActive: true,
    });
    await setDoc(doc(db, 'users', 'uid_ops_kota'), {
      displayName: 'Siti Rahmawati',
      email: 'siti.admin@myliberty.sch.id',
      roles: ['operational_admin'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-5C8D-1F4P',
      badgeActive: true,
    });
    await setDoc(doc(db, 'users', 'uid_fo_kota'), {
      displayName: 'Dedi Hamzah',
      email: 'dedi.fo@myliberty.sch.id',
      roles: ['front_office'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-4M8R-9N1C',
      badgeActive: true,
    });
    await setDoc(doc(db, 'users', 'uid_instr_leader'), {
      displayName: 'Lead Instructor',
      email: 'lead@myliberty.sch.id',
      roles: ['instructor_leader'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-8L2K-9P1Q',
      badgeActive: true,
    });
    await setDoc(doc(db, 'users', 'uid_instr_kota'), {
      displayName: 'Rina Suleman',
      email: 'rina@myliberty.sch.id',
      roles: ['instructor'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-7K9P-2X4Q',
      badgeActive: true,
    });
    await setDoc(doc(db, 'users', 'uid_budi'), {
      displayName: 'Budianto Latif',
      email: 'budi@myliberty.sch.id',
      roles: ['janitor'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-6T3V-5B2H',
      badgeActive: true,
    });
    await setDoc(doc(db, 'kioskDevices', 'kiosk_kota_gorontalo_fo'), {
      branchId: 'kota_gorontalo',
      label: 'Kota Gorontalo Front Office Kiosk',
      active: true,
      registeredByUid: 'uid_owner',
    });
    await setDoc(doc(db, 'timetables', 'tt_boalemo_1'), {
      branchId: 'kab_boalemo',
      divisionId: 'english_course',
      className: 'Boalemo Warrior A',
      room: 'Room 1',
      instructorName: 'Mr. Arif',
      dayOfWeek: 'Mon',
      startTime: '14:00',
      endTime: '15:30',
    });
  });
});

test('1. /branches allows valid Owner setup and rejects unrecognized fields', async () => {
  const ownerDb = testEnv.authenticatedContext('uid_owner').firestore();
  await assertSucceeds(
    setDoc(doc(ownerDb, 'branches', 'kota_gorontalo'), {
      displayName: 'Kota Gorontalo',
      isPilot: true,
      active: true,
      updatedAt: serverTimestamp(),
    }),
  );
  await assertFails(
    setDoc(doc(ownerDb, 'branches', 'kab_boalemo'), {
      name: 'Kabupaten Boalemo',
      timezone: 'Asia/Makassar',
    }),
  );
});

test('2. Strict HR vs Student/Parent directory & /guardianLinks split', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'users', 'uid_div_mgr_kota'), {
      displayName: 'Div Manager Kota',
      email: 'divmgr@myliberty.sch.id',
      roles: ['division_manager'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-8D7M-6G5R',
      badgeActive: true,
    });
    await setDoc(doc(db, 'users', 'uid_op_leader_kota'), {
      displayName: 'Op Leader Kota',
      email: 'opleader@myliberty.sch.id',
      roles: ['operational_leader'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-9O1P-3L4K',
      badgeActive: true,
    });
  });

  const opsDb = testEnv.authenticatedContext('uid_ops_kota').firestore();
  const foDb = testEnv.authenticatedContext('uid_fo_kota').firestore();
  const divMgrDb = testEnv.authenticatedContext('uid_div_mgr_kota').firestore();
  const opLeaderDb = testEnv.authenticatedContext('uid_op_leader_kota').firestore();

  // Operational Admin (HR) CAN create and update a non-executive employee in own branch
  await assertSucceeds(
    setDoc(doc(opsDb, 'users', 'uid_new_staff'), {
      displayName: 'New Instructor',
      email: 'new.instr@myliberty.sch.id',
      roles: ['instructor'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-5555-1111',
      badgeActive: true,
    }),
  );
  await assertSucceeds(
    updateDoc(doc(opsDb, 'users', 'uid_new_staff'), {
      displayName: 'New Instructor Updated',
    }),
  );

  // Operational Admin CANNOT create a student, parent, or executive
  await assertFails(
    setDoc(doc(opsDb, 'users', 'uid_ops_stu_bad'), {
      displayName: 'Blocked Student',
      email: 'ops.stu@myliberty.sch.id',
      roles: ['student'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-9999-1111',
      badgeActive: true,
    }),
  );
  await assertFails(
    setDoc(doc(opsDb, 'users', 'uid_ops_par_bad'), {
      displayName: 'Blocked Parent',
      email: 'ops.par@myliberty.sch.id',
      roles: ['parent'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-9999-2222',
      badgeActive: true,
    }),
  );
  await assertFails(
    setDoc(doc(opsDb, 'users', 'uid_bad_exec'), {
      displayName: 'Fake Owner',
      email: 'fake@myliberty.sch.id',
      roles: ['owner'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-8888-2222',
      badgeActive: true,
    }),
  );

  // Front Office, Division Manager, and Operational Leader CAN create/update pure student & parent profiles in own branch
  await assertSucceeds(
    setDoc(doc(foDb, 'users', 'uid_new_stu'), {
      displayName: 'New Student',
      email: 'student@myliberty.sch.id',
      roles: ['student'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-7777-3333',
      badgeActive: true,
      studentDivision: 'english_course',
      ageGroup: 'freshman',
      academicLevel: 'warrior',
    }),
  );
  await assertSucceeds(
    setDoc(doc(divMgrDb, 'users', 'uid_new_par'), {
      displayName: 'New Parent',
      email: 'parent@myliberty.sch.id',
      roles: ['parent'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-7777-4444',
      badgeActive: true,
      linkedStudentIds: ['uid_new_stu'],
    }),
  );
  await assertSucceeds(
    updateDoc(doc(opLeaderDb, 'users', 'uid_new_stu'), {
      academicLevel: 'elite',
    }),
  );

  // Operational Admin CANNOT update an existing student profile
  await assertFails(
    updateDoc(doc(opsDb, 'users', 'uid_new_stu'), {
      displayName: 'Ops Tampered Student',
    }),
  );

  // Front Office & Division Manager CANNOT create/update staff or executive profiles
  await assertFails(
    setDoc(doc(foDb, 'users', 'uid_fo_staff_bad'), {
      displayName: 'FO Created Staff',
      email: 'fo.staff@myliberty.sch.id',
      roles: ['instructor'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-7777-5555',
      badgeActive: true,
    }),
  );
  await assertFails(
    updateDoc(doc(divMgrDb, 'users', 'uid_budi'), {
      displayName: 'DivMgr Tampered Staff',
    }),
  );
  await assertFails(
    updateDoc(doc(foDb, 'users', 'uid_new_stu'), {
      roles: ['student', 'instructor'],
    }),
  );

  // /guardianLinks: Front Office & Division Manager CAN manage; Operational Admin is DENIED create/read/update/delete
  await assertFails(
    setDoc(doc(opsDb, 'guardianLinks', 'gl_ops_bad'), {
      parentUid: 'uid_new_par',
      studentUid: 'uid_new_stu',
      branchId: 'kota_gorontalo',
      verifiedByUid: 'uid_ops_kota',
      createdAt: serverTimestamp(),
    }),
  );
  await assertSucceeds(
    setDoc(doc(foDb, 'guardianLinks', 'gl_fo_ok'), {
      parentUid: 'uid_new_par',
      studentUid: 'uid_new_stu',
      branchId: 'kota_gorontalo',
      verifiedByUid: 'uid_fo_kota',
      createdAt: serverTimestamp(),
    }),
  );
  await assertFails(getDoc(doc(opsDb, 'guardianLinks', 'gl_fo_ok')));
  await assertFails(deleteDoc(doc(opsDb, 'guardianLinks', 'gl_fo_ok')));
  await assertSucceeds(deleteDoc(doc(divMgrDb, 'guardianLinks', 'gl_fo_ok')));
});

test('3. Branch isolation: Kota Gorontalo Operational Admin cannot write Kab. Boalemo timetable', async () => {
  const opsDb = testEnv.authenticatedContext('uid_ops_kota').firestore();
  await assertFails(
    setDoc(doc(opsDb, 'timetables', 'tt_cross_branch'), {
      branchId: 'kab_boalemo',
      divisionId: 'english_course',
      className: 'Unauthorized Cross Branch',
      room: 'Room 9',
      instructorName: 'Nobody',
      dayOfWeek: 'Tue',
      startTime: '14:00',
      endTime: '15:30',
    }),
  );
});

test('4. Province-wide Instructor Leader can read Boalemo timetable; regular Instructor cannot', async () => {
  const leaderDb = testEnv.authenticatedContext('uid_instr_leader').firestore();
  const instrDb = testEnv.authenticatedContext('uid_instr_kota').firestore();

  await assertSucceeds(getDoc(doc(leaderDb, 'timetables', 'tt_boalemo_1')));
  await assertFails(getDoc(doc(instrDb, 'timetables', 'tt_boalemo_1')));
});

test('5. /staffTimeLogs enforces deterministic daily ID, server clockInAt, and active kioskDeviceId', async () => {
  const opsDb = testEnv.authenticatedContext('uid_ops_kota').firestore();

  // Valid kiosk Clock-In succeeds
  await assertSucceeds(
    setDoc(doc(opsDb, 'staffTimeLogs', 'uid_budi_2026-12-05'), {
      staffUid: 'uid_budi',
      staffName: 'Budianto Latif',
      branchId: 'kota_gorontalo',
      date: '2026-12-05',
      clockInTime: '07:45 WITA',
      clockInAt: serverTimestamp(),
      kioskDeviceId: 'kiosk_kota_gorontalo_fo',
      recordedByUid: 'uid_ops_kota',
      updatedAt: serverTimestamp(),
    }),
  );

  // Random non-deterministic doc ID fails
  await assertFails(
    setDoc(doc(opsDb, 'staffTimeLogs', 'random_doc_id'), {
      staffUid: 'uid_budi',
      branchId: 'kota_gorontalo',
      date: '2026-12-05',
      clockInAt: serverTimestamp(),
      kioskDeviceId: 'kiosk_kota_gorontalo_fo',
      recordedByUid: 'uid_ops_kota',
    }),
  );

  // Unregistered kioskDeviceId fails
  await assertFails(
    setDoc(doc(opsDb, 'staffTimeLogs', 'uid_budi_2026-12-06'), {
      staffUid: 'uid_budi',
      branchId: 'kota_gorontalo',
      date: '2026-12-06',
      clockInAt: serverTimestamp(),
      kioskDeviceId: 'fake_kiosk_999',
      recordedByUid: 'uid_ops_kota',
    }),
  );
});

test('6. Maker-Checker: Operational Admin cannot self-approve own timecard, CAN fix another staff member', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'staffTimeLogs', 'uid_ops_kota_2026-12-04'), {
      staffUid: 'uid_ops_kota',
      branchId: 'kota_gorontalo',
      date: '2026-12-04',
      clockInAt: serverTimestamp(),
      kioskDeviceId: 'kiosk_kota_gorontalo_fo',
    });
    await setDoc(doc(db, 'staffTimeLogs', 'uid_budi_2026-12-04'), {
      staffUid: 'uid_budi',
      branchId: 'kota_gorontalo',
      date: '2026-12-04',
      clockInAt: serverTimestamp(),
      kioskDeviceId: 'kiosk_kota_gorontalo_fo',
    });
  });

  const opsDb = testEnv.authenticatedContext('uid_ops_kota').firestore();
  // Self-approval MUST fail
  await assertFails(
    updateDoc(doc(opsDb, 'staffTimeLogs', 'uid_ops_kota_2026-12-04'), {
      clockOutTime: '17:00 WITA',
      clockOutAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    }),
  );
  // Fixing another employee's missed Clock-Out MUST succeed
  await assertSucceeds(
    updateDoc(doc(opsDb, 'staffTimeLogs', 'uid_budi_2026-12-04'), {
      clockOutTime: '17:00 WITA',
      clockOutAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    }),
  );
});

test('7. /attendanceRecords & /progressReports exclude Operational Admin and enforce immutable recordedAt', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'attendanceRecords', 'att_1'), {
      studentUid: 'stu_nadia',
      studentName: 'Nadia Yunus',
      branchId: 'kota_gorontalo',
      className: 'English Master',
      date: '2026-12-05',
      status: 'PRESENT',
      scope: 'CLASSROOM',
      recordedByUid: 'uid_instr_kota',
      recordedAt: serverTimestamp(),
    });
    await setDoc(doc(db, 'progressReports', 'rep_1'), {
      studentUid: 'stu_nadia',
      studentName: 'Nadia Yunus',
      branchId: 'kota_gorontalo',
      divisionId: 'english_course',
      academicLevel: 'master',
      termLabel: 'Term 1',
      speakingScore: 80,
      listeningScore: 82,
      readingScore: 84,
      writingScore: 78,
      overallScore: 81,
      promotionReady: true,
      instructorUid: 'uid_instr_kota',
      instructorName: 'Rina Suleman',
      createdAt: serverTimestamp(),
    });
  });

  const instrDb = testEnv.authenticatedContext('uid_instr_kota').firestore();
  const opsDb = testEnv.authenticatedContext('uid_ops_kota').firestore();

  // Updating ONLY status succeeds for Instructor
  await assertSucceeds(
    updateDoc(doc(instrDb, 'attendanceRecords', 'att_1'), {
      status: 'LATE',
      recordedByUid: 'uid_instr_kota',
    }),
  );
  // Overwriting immutable recordedAt fails
  await assertFails(
    updateDoc(doc(instrDb, 'attendanceRecords', 'att_1'), {
      status: 'ABSENT',
      recordedAt: serverTimestamp(),
    }),
  );

  // Operational Admin (HR only) is DENIED reading/creating/updating student attendance & reading progressReports
  await assertFails(getDoc(doc(opsDb, 'attendanceRecords', 'att_1')));
  await assertFails(
    updateDoc(doc(opsDb, 'attendanceRecords', 'att_1'), {
      status: 'PRESENT',
      recordedByUid: 'uid_ops_kota',
    }),
  );
  await assertFails(
    setDoc(doc(opsDb, 'attendanceRecords', 'att_ops_bad'), {
      studentUid: 'stu_nadia',
      studentName: 'Nadia Yunus',
      branchId: 'kota_gorontalo',
      className: 'English Master',
      date: '2026-12-06',
      status: 'PRESENT',
      scope: 'BRANCH_ARRIVAL',
      recordedByUid: 'uid_ops_kota',
      recordedAt: serverTimestamp(),
    }),
  );
  await assertSucceeds(getDoc(doc(instrDb, 'progressReports', 'rep_1')));
  await assertFails(getDoc(doc(opsDb, 'progressReports', 'rep_1')));
});

test('8. /auditLogs is strictly append-only (create allowed, update & delete always denied even for Owner)', async () => {
  const ownerDb = testEnv.authenticatedContext('uid_owner').firestore();
  const logRef = doc(ownerDb, 'auditLogs', 'aud_test_1');

  await assertSucceeds(
    setDoc(logRef, {
      actorUid: 'uid_owner',
      actorName: 'Hendra Podungge',
      branchId: 'kota_gorontalo',
      action: 'Test Action',
      detail: 'Created audit entry',
      reason: 'Emulator rule verification',
      timestamp: serverTimestamp(),
    }),
  );

  await assertFails(updateDoc(logRef, { detail: 'Tampered' }));
  await assertFails(deleteDoc(logRef));
});

test('9. /excuseRequests & /studentApplications: Maker-Checker no self-approval, DivMgr/OpLeader approve, OpAdmin denied', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'users', 'uid_parent_fo'), {
      displayName: 'Parent Front Office',
      email: 'parent.fo@myliberty.sch.id',
      roles: ['parent', 'front_office'],
      branchIds: ['kota_gorontalo'],
      linkedStudentIds: ['stu_aisyah'],
      badgeToken: 'MLB-3P4A-5N6M',
      badgeActive: true,
      claimedFromUid: 'usr_parent_claim1',
    });
    await setDoc(doc(db, 'users', 'uid_div_mgr_kota'), {
      displayName: 'Div Manager Kota',
      email: 'divmgr@myliberty.sch.id',
      roles: ['division_manager'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-8D7M-6G5R',
      badgeActive: true,
    });
    await setDoc(doc(db, 'users', 'uid_op_leader_kota'), {
      displayName: 'Op Leader Kota',
      email: 'opleader@myliberty.sch.id',
      roles: ['operational_leader'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-9O1P-3L4K',
      badgeActive: true,
    });
    // Pre-claim excuse seeded with parentUid == claimedFromUid to verify No Self-Approval across claimedFromUid
    await setDoc(doc(db, 'excuseRequests', 'exc_claimed'), {
      studentUid: 'stu_aisyah',
      studentName: 'Aisyah Suleman',
      parentUid: 'usr_parent_claim1',
      parentName: 'Parent Front Office',
      branchId: 'kota_gorontalo',
      date: '2026-12-06',
      reason: 'Dental checkup',
      status: 'PENDING',
      createdAt: serverTimestamp(),
    });
  });

  const parentFoDb = testEnv.authenticatedContext('uid_parent_fo').firestore();
  const unlinkedDb = testEnv.authenticatedContext('uid_budi').firestore();
  const opsDb = testEnv.authenticatedContext('uid_ops_kota').firestore();
  const foDb = testEnv.authenticatedContext('uid_fo_kota').firestore();
  const divMgrDb = testEnv.authenticatedContext('uid_div_mgr_kota').firestore();
  const opLeaderDb = testEnv.authenticatedContext('uid_op_leader_kota').firestore();

  // Linked parent CAN submit PENDING excuse note
  await assertSucceeds(
    setDoc(doc(parentFoDb, 'excuseRequests', 'exc_1'), {
      studentUid: 'stu_aisyah',
      studentName: 'Aisyah Suleman',
      parentUid: 'uid_parent_fo',
      parentName: 'Parent Front Office',
      branchId: 'kota_gorontalo',
      date: '2026-12-05',
      reason: 'Clinic visit',
      status: 'PENDING',
      createdAt: serverTimestamp(),
    }),
  );

  // Unlinked user CANNOT submit excuse note for Aisyah
  await assertFails(
    setDoc(doc(unlinkedDb, 'excuseRequests', 'exc_bad'), {
      studentUid: 'stu_aisyah',
      parentUid: 'uid_budi',
      branchId: 'kota_gorontalo',
      date: '2026-12-05',
      reason: 'Fake',
      status: 'PENDING',
      createdAt: serverTimestamp(),
    }),
  );

  // Parent who is also Front Office CANNOT self-approve own child's excuse (direct uid OR claimedFromUid)
  await assertFails(
    updateDoc(doc(parentFoDb, 'excuseRequests', 'exc_1'), {
      status: 'APPROVED',
      reviewedByUid: 'uid_parent_fo',
      reviewedByName: 'Parent Front Office',
      reviewedAt: serverTimestamp(),
    }),
  );
  await assertFails(
    updateDoc(doc(parentFoDb, 'excuseRequests', 'exc_claimed'), {
      status: 'APPROVED',
      reviewedByUid: 'uid_parent_fo',
      reviewedByName: 'Parent Front Office',
      reviewedAt: serverTimestamp(),
    }),
  );

  // Operational Admin (HR only) is DENIED reading and approving /excuseRequests
  await assertFails(getDoc(doc(opsDb, 'excuseRequests', 'exc_1')));
  await assertFails(
    updateDoc(doc(opsDb, 'excuseRequests', 'exc_1'), {
      status: 'APPROVED',
      reviewedByUid: 'uid_ops_kota',
      reviewedByName: 'Siti Rahmawati',
      reviewedAt: serverTimestamp(),
    }),
  );

  // Independent branch Division Manager & Operational Leader CAN review excuses
  await assertSucceeds(
    updateDoc(doc(divMgrDb, 'excuseRequests', 'exc_1'), {
      status: 'APPROVED',
      reviewedByUid: 'uid_div_mgr_kota',
      reviewedByName: 'Div Manager Kota',
      reviewedAt: serverTimestamp(),
    }),
  );
  await assertSucceeds(
    updateDoc(doc(opLeaderDb, 'excuseRequests', 'exc_claimed'), {
      status: 'APPROVED',
      reviewedByUid: 'uid_op_leader_kota',
      reviewedByName: 'Op Leader Kota',
      reviewedAt: serverTimestamp(),
    }),
  );

  // --- /studentApplications HR vs Student/Parent Split ---
  const makeApp = (submittedByUid, submittedByName) => ({
    studentName: 'Bunga Lestari',
    studentEmail: 'bunga@example.com',
    parentName: 'Ibu Bunga',
    parentPhone: '08123456789',
    branchId: 'kota_gorontalo',
    divisionId: 'english_course',
    ageGroup: 'freshman',
    academicLevel: 'warrior',
    paymentPlan: 'MONTHLY',
    status: 'PENDING',
    submittedByUid,
    submittedByName,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });

  // Operational Admin CANNOT create /studentApplications
  await assertFails(
    setDoc(doc(opsDb, 'studentApplications', 'app_ops_bad'), makeApp('uid_ops_kota', 'Siti Rahmawati')),
  );

  // Front Office CAN create PENDING application; Operational Admin CANNOT read or approve it
  await assertSucceeds(
    setDoc(doc(foDb, 'studentApplications', 'app_1'), makeApp('uid_fo_kota', 'Dedi Hamzah')),
  );
  await assertFails(getDoc(doc(opsDb, 'studentApplications', 'app_1')));
  await assertFails(
    updateDoc(doc(opsDb, 'studentApplications', 'app_1'), {
      status: 'APPROVED',
      enrolledStudentUid: 'usr_stu_bunga',
      reviewedByUid: 'uid_ops_kota',
      updatedAt: serverTimestamp(),
    }),
  );

  // Front Office CANNOT approve (PENDING -> APPROVED), CAN archive & restore
  await assertFails(
    updateDoc(doc(foDb, 'studentApplications', 'app_1'), {
      status: 'APPROVED',
      enrolledStudentUid: 'usr_stu_bunga',
      reviewedByUid: 'uid_fo_kota',
      updatedAt: serverTimestamp(),
    }),
  );
  await assertSucceeds(
    updateDoc(doc(foDb, 'studentApplications', 'app_1'), {
      status: 'ARCHIVED',
      archiveReason: 'Waiting parent confirmation',
      updatedAt: serverTimestamp(),
    }),
  );
  await assertSucceeds(
    updateDoc(doc(foDb, 'studentApplications', 'app_1'), {
      status: 'PENDING',
      archiveReason: null,
      updatedAt: serverTimestamp(),
    }),
  );

  // Division Manager CAN approve Student Intake (PENDING -> APPROVED)
  await assertSucceeds(
    updateDoc(doc(divMgrDb, 'studentApplications', 'app_1'), {
      status: 'APPROVED',
      enrolledStudentUid: 'usr_stu_bunga',
      reviewedByUid: 'uid_div_mgr_kota',
      reviewedByName: 'Div Manager Kota',
      updatedAt: serverTimestamp(),
    }),
  );
});

test('10. /announcements allows ONLY Owner (any/all) & branch-scoped Front Office; blocks Operational Admin & updates', async () => {
  const ownerDb = testEnv.authenticatedContext('uid_owner').firestore();
  const foDb = testEnv.authenticatedContext('uid_fo_kota').firestore();
  const opsDb = testEnv.authenticatedContext('uid_ops_kota').firestore();
  const staffDb = testEnv.authenticatedContext('uid_budi').firestore();

  // Owner CAN post province-wide ("all") notice
  await assertSucceeds(
    setDoc(doc(ownerDb, 'announcements', 'ann_all'), {
      title: 'Holiday Notice',
      body: 'All 6 Gorontalo branches closed next Monday.',
      branchId: 'all',
      pinned: true,
      authorUid: 'uid_owner',
      authorName: 'Hendra Podungge',
      createdAt: serverTimestamp(),
    }),
  );

  // Front Office CAN post to own branch (kota_gorontalo)
  await assertSucceeds(
    setDoc(doc(foDb, 'announcements', 'ann_kota'), {
      title: 'Front Desk Reminder',
      body: 'Please bring your lanyard badge.',
      branchId: 'kota_gorontalo',
      pinned: false,
      authorUid: 'uid_fo_kota',
      authorName: 'Dedi Hamzah',
      createdAt: serverTimestamp(),
    }),
  );

  // Front Office CANNOT post province-wide ("all") or to another branch
  await assertFails(
    setDoc(doc(foDb, 'announcements', 'ann_fo_all_bad'), {
      title: 'Unauthorized All',
      body: 'Should fail',
      branchId: 'all',
      authorUid: 'uid_fo_kota',
      authorName: 'Dedi Hamzah',
      createdAt: serverTimestamp(),
    }),
  );
  await assertFails(
    setDoc(doc(foDb, 'announcements', 'ann_fo_other_bad'), {
      title: 'Unauthorized Branch',
      body: 'Should fail',
      branchId: 'kab_boalemo',
      authorUid: 'uid_fo_kota',
      authorName: 'Dedi Hamzah',
      createdAt: serverTimestamp(),
    }),
  );

  // Operational Admin CANNOT post announcements (strictly Owner & Front Office)
  await assertFails(
    setDoc(doc(opsDb, 'announcements', 'ann_ops_bad'), {
      title: 'Ops Notice',
      body: 'Should fail',
      branchId: 'kota_gorontalo',
      authorUid: 'uid_ops_kota',
      authorName: 'Siti Rahmawati',
      createdAt: serverTimestamp(),
    }),
  );

  // Branch staff CAN read both "all" and own branch notices, CANNOT update
  await assertSucceeds(getDoc(doc(staffDb, 'announcements', 'ann_all')));
  await assertSucceeds(getDoc(doc(staffDb, 'announcements', 'ann_kota')));
  await assertFails(updateDoc(doc(ownerDb, 'announcements', 'ann_all'), { title: 'Edited' }));

  // Front Office CANNOT delete Owner's "all" notice, CAN delete own branch notice
  await assertFails(deleteDoc(doc(foDb, 'announcements', 'ann_all')));
  await assertSucceeds(deleteDoc(doc(foDb, 'announcements', 'ann_kota')));
  await assertSucceeds(deleteDoc(doc(ownerDb, 'announcements', 'ann_all')));
});

test('11. Linked Parent can read their verified child profile card, blocked from reading unrelated students', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'users', 'uid_parent_only'), {
      displayName: 'Ibu Aisyah',
      email: 'ibu.aisyah@example.com',
      roles: ['parent'],
      branchIds: ['kota_gorontalo'],
      linkedStudentIds: ['uid_child_aisyah'],
      badgeToken: 'MLB-1111-2222',
      badgeActive: true,
    });
    await setDoc(doc(db, 'users', 'uid_child_aisyah'), {
      displayName: 'Aisyah Suleman',
      email: 'aisyah@example.com',
      roles: ['student'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-3333-4444',
      badgeActive: true,
      studentDivision: 'kids_division',
      ageGroup: 'kindergarten_a',
    });
    await setDoc(doc(db, 'users', 'uid_other_student'), {
      displayName: 'Other Student',
      email: 'other@example.com',
      roles: ['student'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-5555-6666',
      badgeActive: true,
    });
  });

  const parentDb = testEnv.authenticatedContext('uid_parent_only').firestore();
  await assertSucceeds(getDoc(doc(parentDb, 'users', 'uid_child_aisyah')));
  await assertFails(getDoc(doc(parentDb, 'users', 'uid_other_student')));
});

test('12. Verified-email first-login claiming links admin pre-created usr_* profile without privilege escalation', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'users', 'usr_pre12345'), {
      displayName: 'Nadia Yunus',
      email: 'nadia.yunus@gmail.com',
      roles: ['student'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-NAD1-8899',
      badgeActive: true,
      studentDivision: 'english_course',
      ageGroup: 'freshman',
      academicLevel: 'warrior',
    });
    await setDoc(doc(db, 'users', 'usr_inactive99'), {
      displayName: 'Deactivated User',
      email: 'inactive@gmail.com',
      roles: ['student'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-DEAD-0000',
      badgeActive: false,
    });
  });

  // Unverified email CANNOT claim
  const unverifiedDb = testEnv
    .authenticatedContext('fb_nadia_unverified', {
      email: 'nadia.yunus@gmail.com',
      email_verified: false,
    })
    .firestore();
  await assertFails(getDoc(doc(unverifiedDb, 'users', 'usr_pre12345')));
  await assertFails(
    setDoc(doc(unverifiedDb, 'users', 'fb_nadia_unverified'), {
      displayName: 'Nadia Yunus',
      email: 'nadia.yunus@gmail.com',
      roles: ['student'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-NAD1-8899',
      badgeActive: true,
      studentDivision: 'english_course',
      ageGroup: 'freshman',
      academicLevel: 'warrior',
      claimedFromUid: 'usr_pre12345',
    }),
  );

  // Verified email user CANNOT tamper/escalate roles during claim
  const verifiedNadiaDb = testEnv
    .authenticatedContext('fb_nadia_real', {
      email: 'nadia.yunus@gmail.com',
      email_verified: true,
    })
    .firestore();
  await assertSucceeds(getDoc(doc(verifiedNadiaDb, 'users', 'usr_pre12345')));
  await assertFails(
    setDoc(doc(verifiedNadiaDb, 'users', 'fb_nadia_real'), {
      displayName: 'Nadia Yunus',
      email: 'nadia.yunus@gmail.com',
      roles: ['owner'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-NAD1-8899',
      badgeActive: true,
      studentDivision: 'english_course',
      ageGroup: 'freshman',
      academicLevel: 'warrior',
      claimedFromUid: 'usr_pre12345',
    }),
  );

  // Exact verbatim claim succeeds and allows cleaning up the old usr_* placeholder
  await assertSucceeds(
    setDoc(doc(verifiedNadiaDb, 'users', 'fb_nadia_real'), {
      displayName: 'Nadia Yunus',
      email: 'nadia.yunus@gmail.com',
      roles: ['student'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-NAD1-8899',
      badgeActive: true,
      studentDivision: 'english_course',
      ageGroup: 'freshman',
      academicLevel: 'warrior',
      claimedFromUid: 'usr_pre12345',
    }),
  );
  await assertSucceeds(deleteDoc(doc(verifiedNadiaDb, 'users', 'usr_pre12345')));

  // Verified email CANNOT claim an inactive/revoked profile
  const inactiveUserDb = testEnv
    .authenticatedContext('fb_inactive_real', {
      email: 'inactive@gmail.com',
      email_verified: true,
    })
    .firestore();
  await assertFails(
    setDoc(doc(inactiveUserDb, 'users', 'fb_inactive_real'), {
      displayName: 'Deactivated User',
      email: 'inactive@gmail.com',
      roles: ['student'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-DEAD-0000',
      badgeActive: false,
      claimedFromUid: 'usr_inactive99',
    }),
  );
});

test('13. /timetables Class Batch writes allow ONLY Owner, branch Front Office, and branch Operational Leader, and block deleting non-empty batches', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'users', 'uid_opslead_kota'), {
      displayName: 'Ops Lead Kota',
      email: 'opslead@myliberty.sch.id',
      roles: ['operational_leader'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-OPSL-1111',
      badgeActive: true,
    });
  });

  const opsLeadDb = testEnv.authenticatedContext('uid_opslead_kota').firestore();
  const batchRef = doc(opsLeadDb, 'timetables', 'tt_opslead_batch');

  // Operational Leader CAN create own-branch Class Batch with enrolledStudentIds
  await assertSucceeds(
    setDoc(batchRef, {
      branchId: 'kota_gorontalo',
      divisionId: 'english_course',
      className: 'Ops Lead Managed Batch',
      room: 'Room 202',
      instructorName: 'Rina Suleman',
      dayOfWeek: 'Thu',
      startTime: '14:00',
      endTime: '15:30',
      enrolledStudentIds: ['uid_stu_1'],
      maxCapacity: 15,
      minQuorum: 4,
      status: 'OPEN',
    }),
  );

  // Operational Leader CANNOT create a Class Batch in another Gorontalo branch
  await assertFails(
    setDoc(doc(opsLeadDb, 'timetables', 'tt_opslead_boalemo'), {
      branchId: 'kab_boalemo',
      divisionId: 'english_course',
      className: 'Cross-Branch Batch',
      room: 'Room 1',
      instructorName: 'Rina Suleman',
      dayOfWeek: 'Thu',
      startTime: '14:00',
      endTime: '15:30',
      maxCapacity: 15,
      minQuorum: 4,
      status: 'OPEN',
    }),
  );

  // Deleting a non-empty batch MUST be blocked; clearing enrolledStudentIds allows deletion
  await assertFails(deleteDoc(batchRef));
  await assertSucceeds(updateDoc(batchRef, { enrolledStudentIds: [] }));
  await assertSucceeds(deleteDoc(batchRef));
});

test('14. /staffTimeLogs allows live same-day self Kiosk Clock-Out while Maker-Checker still blocks past-day self-edits', async () => {
  const todayWita = new Date(Date.now() + 8 * 3600 * 1000).toISOString().slice(0, 10);
  const yesterdayWita = new Date(Date.now() + 8 * 3600 * 1000 - 24 * 3600 * 1000).toISOString().slice(0, 10);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'staffTimeLogs', `uid_fo_kota_${todayWita}`), {
      staffUid: 'uid_fo_kota',
      staffName: 'Front Office Kota',
      branchId: 'kota_gorontalo',
      date: todayWita,
      clockInTime: '08:00 WITA',
      clockOutTime: null,
      clockInAt: serverTimestamp(),
      kioskDeviceId: 'kiosk_kota_gorontalo_fo',
      recordedByUid: 'uid_fo_kota',
      updatedAt: serverTimestamp(),
    });
    await setDoc(doc(db, 'staffTimeLogs', `uid_fo_kota_${yesterdayWita}`), {
      staffUid: 'uid_fo_kota',
      staffName: 'Front Office Kota',
      branchId: 'kota_gorontalo',
      date: yesterdayWita,
      clockInTime: '08:00 WITA',
      clockOutTime: null,
      clockInAt: serverTimestamp(),
      kioskDeviceId: 'kiosk_kota_gorontalo_fo',
      recordedByUid: 'uid_fo_kota',
      updatedAt: serverTimestamp(),
    });
  });

  const foDb = testEnv.authenticatedContext('uid_fo_kota').firestore();

  // Live same-day self Kiosk Clock-Out on an active branch Kiosk succeeds
  await assertSucceeds(
    updateDoc(doc(foDb, 'staffTimeLogs', `uid_fo_kota_${todayWita}`), {
      clockOutTime: '17:00 WITA',
      clockOutAt: serverTimestamp(),
      kioskDeviceId: 'kiosk_kota_gorontalo_fo',
      updatedAt: serverTimestamp(),
    }),
  );

  // Past-day self Clock-Out edit MUST still be blocked by Maker-Checker
  await assertFails(
    updateDoc(doc(foDb, 'staffTimeLogs', `uid_fo_kota_${yesterdayWita}`), {
      clockOutTime: '17:00 WITA',
      clockOutAt: serverTimestamp(),
      kioskDeviceId: 'kiosk_kota_gorontalo_fo',
      updatedAt: serverTimestamp(),
    }),
  );
});

test('15. Staff Tasks & Leader Directives (/staffTasks): role & branch scoping + staff-only access', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'users', 'uid_op_leader_kota'), {
      displayName: 'Op Leader Kota',
      email: 'opleader@myliberty.sch.id',
      roles: ['operational_leader'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-9O1P-3L4K',
      badgeActive: true,
    });
    await setDoc(doc(db, 'users', 'uid_student_kota'), {
      displayName: 'Nadia Yunus',
      email: 'nadia@student.myliberty.sch.id',
      roles: ['student'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-2S3T-4U5V',
      badgeActive: true,
    });
    await setDoc(doc(db, 'users', 'uid_inactive_staff'), {
      displayName: 'Inactive Staff',
      email: 'inactive.staff@myliberty.sch.id',
      roles: ['front_office'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-0I1N-2A3C',
      badgeActive: false,
    });
    await setDoc(doc(db, 'users', 'uid_boalemo_staff'), {
      displayName: 'Boalemo Staff',
      email: 'boalemo.staff@myliberty.sch.id',
      roles: ['front_office'],
      branchIds: ['kab_boalemo'],
      badgeToken: 'MLB-4B5O-6A7L',
      badgeActive: true,
    });
  });

  const ownerDb = testEnv.authenticatedContext('uid_owner').firestore();
  const opLeaderDb = testEnv.authenticatedContext('uid_op_leader_kota').firestore();
  const foDb = testEnv.authenticatedContext('uid_fo_kota').firestore();
  const instrDb = testEnv.authenticatedContext('uid_instr_kota').firestore();
  const budiDb = testEnv.authenticatedContext('uid_budi').firestore();
  const studentDb = testEnv.authenticatedContext('uid_student_kota').firestore();

  const nowMs = Date.now();
  const baseTask = (id, branchId, createdByUid, createdByName) => ({
    id,
    branchId,
    title: 'Prepare placement desk',
    details: 'Have badges and schedule ready',
    taskType: 'DIRECTIVE',
    priority: 'HIGH',
    isPinned: false,
    assigneeType: 'ALL_STAFF',
    assigneeValue: 'all',
    assigneeName: 'All Staff',
    dueDateWita: '2026-12-10',
    completed: false,
    completedByUid: null,
    completedByName: null,
    completedAtMillis: null,
    createdByUid,
    createdByName,
    createdAtMillis: nowMs,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });

  // Owner CAN create an ALL-6-branches directive
  await assertSucceeds(
    setDoc(doc(ownerDb, 'staffTasks', 'tsk_all_1'), baseTask('tsk_all_1', 'ALL', 'uid_owner', 'Owner')),
  );

  // Operational Leader CANNOT create an ALL-branches directive
  await assertFails(
    setDoc(doc(opLeaderDb, 'staffTasks', 'tsk_illegal_all'), baseTask('tsk_illegal_all', 'ALL', 'uid_op_leader_kota', 'Op Leader')),
  );

  // Operational Leader CAN create a task in their assigned branch (kota_gorontalo)
  await assertSucceeds(
    setDoc(doc(opLeaderDb, 'staffTasks', 'tsk_kota_1'), baseTask('tsk_kota_1', 'kota_gorontalo', 'uid_op_leader_kota', 'Op Leader')),
  );

  // Front Office CANNOT create a staff task
  await assertFails(
    setDoc(doc(foDb, 'staffTasks', 'tsk_fo_illegal'), baseTask('tsk_fo_illegal', 'kota_gorontalo', 'uid_fo_kota', 'Front Office')),
  );

  // Front Office CAN read and 1-tap complete a branch task
  await assertSucceeds(getDoc(doc(foDb, 'staffTasks', 'tsk_kota_1')));
  await assertSucceeds(
    updateDoc(doc(foDb, 'staffTasks', 'tsk_kota_1'), {
      completed: true,
      completedByUid: 'uid_fo_kota',
      completedByName: 'Front Office Kota',
      completedAtMillis: nowMs + 1000,
      updatedAt: serverTimestamp(),
    }),
  );

  // Front Office CANNOT delete a task or edit its title
  await assertFails(
    updateDoc(doc(foDb, 'staffTasks', 'tsk_kota_1'), {
      title: 'Tampered title',
      updatedAt: serverTimestamp(),
    }),
  );
  await assertFails(deleteDoc(doc(foDb, 'staffTasks', 'tsk_kota_1')));

  // Student CANNOT read or write /staffTasks
  await assertFails(getDoc(doc(studentDb, 'staffTasks', 'tsk_kota_1')));
  await assertFails(getDoc(doc(studentDb, 'staffTasks', 'tsk_all_1')));

  // Operational Leader CAN delete their branch task
  await assertSucceeds(deleteDoc(doc(opLeaderDb, 'staffTasks', 'tsk_kota_1')));

  // --- Hardened INDIVIDUAL assignee validation & downward delegation ---
  const makeIndiv = (id, branchId, targetUid, targetName, createdByUid, createdByName) => ({
    ...baseTask(id, branchId, createdByUid, createdByName),
    assigneeType: 'INDIVIDUAL',
    assigneeValue: targetUid,
    assigneeName: targetName,
  });

  // Operational Leader CAN assign INDIVIDUAL task to active employee in own branch
  await assertSucceeds(
    setDoc(
      doc(opLeaderDb, 'staffTasks', 'tsk_indiv_fo'),
      makeIndiv('tsk_indiv_fo', 'kota_gorontalo', 'uid_fo_kota', 'Dedi Hamzah', 'uid_op_leader_kota', 'Op Leader'),
    ),
  );

  // Operational Leader CANNOT assign INDIVIDUAL task to student, inactive staff, cross-branch staff, ghost UID, or Executive
  await assertFails(
    setDoc(
      doc(opLeaderDb, 'staffTasks', 'tsk_indiv_stu'),
      makeIndiv('tsk_indiv_stu', 'kota_gorontalo', 'uid_student_kota', 'Nadia Yunus', 'uid_op_leader_kota', 'Op Leader'),
    ),
  );
  await assertFails(
    setDoc(
      doc(opLeaderDb, 'staffTasks', 'tsk_indiv_inactive'),
      makeIndiv('tsk_indiv_inactive', 'kota_gorontalo', 'uid_inactive_staff', 'Inactive Staff', 'uid_op_leader_kota', 'Op Leader'),
    ),
  );
  await assertFails(
    setDoc(
      doc(opLeaderDb, 'staffTasks', 'tsk_indiv_other_branch'),
      makeIndiv('tsk_indiv_other_branch', 'kota_gorontalo', 'uid_boalemo_staff', 'Boalemo Staff', 'uid_op_leader_kota', 'Op Leader'),
    ),
  );
  await assertFails(
    setDoc(
      doc(opLeaderDb, 'staffTasks', 'tsk_indiv_ghost'),
      makeIndiv('tsk_indiv_ghost', 'kota_gorontalo', 'uid_does_not_exist', 'Ghost', 'uid_op_leader_kota', 'Op Leader'),
    ),
  );
  await assertFails(
    setDoc(
      doc(opLeaderDb, 'staffTasks', 'tsk_indiv_upward'),
      makeIndiv('tsk_indiv_upward', 'kota_gorontalo', 'uid_owner', 'Hendra Podungge', 'uid_op_leader_kota', 'Op Leader'),
    ),
  );

  // Operational Leader CANNOT bypass downward delegation by reassigning an existing task to an Executive
  await assertFails(
    updateDoc(doc(opLeaderDb, 'staffTasks', 'tsk_indiv_fo'), {
      assigneeValue: 'uid_owner',
      assigneeName: 'Hendra Podungge',
      updatedAt: serverTimestamp(),
    }),
  );

  // Owner CAN assign INDIVIDUAL task to an Executive even for a branch not in target branchIds
  await assertSucceeds(
    setDoc(
      doc(ownerDb, 'staffTasks', 'tsk_exec_to_exec'),
      makeIndiv('tsk_exec_to_exec', 'kab_boalemo', 'uid_owner', 'Hendra Podungge', 'uid_owner', 'Owner'),
    ),
  );

  // --- Option A: Assigned Staff + Leaders Task Completion ---
  // Unassigned colleague (uid_budi, janitor in same branch) CANNOT complete uid_fo_kota's INDIVIDUAL task
  await assertFails(
    updateDoc(doc(budiDb, 'staffTasks', 'tsk_indiv_fo'), {
      completed: true,
      completedByUid: 'uid_budi',
      completedByName: 'Budianto Latif',
      completedAtMillis: nowMs + 2000,
      updatedAt: serverTimestamp(),
    }),
  );

  // Assigned individual (uid_fo_kota) CAN complete their INDIVIDUAL task
  await assertSucceeds(
    updateDoc(doc(foDb, 'staffTasks', 'tsk_indiv_fo'), {
      completed: true,
      completedByUid: 'uid_fo_kota',
      completedByName: 'Dedi Hamzah',
      completedAtMillis: nowMs + 2000,
      updatedAt: serverTimestamp(),
    }),
  );

  // Branch task leader (uid_op_leader_kota) CAN reopen the branch task
  await assertSucceeds(
    updateDoc(doc(opLeaderDb, 'staffTasks', 'tsk_indiv_fo'), {
      completed: false,
      completedByUid: null,
      completedByName: null,
      completedAtMillis: null,
      updatedAt: serverTimestamp(),
    }),
  );

  // ROLE-assigned task ('instructor'): Front Office CANNOT complete, Instructor CAN complete
  await assertSucceeds(
    setDoc(doc(opLeaderDb, 'staffTasks', 'tsk_role_instr'), {
      ...baseTask('tsk_role_instr', 'kota_gorontalo', 'uid_op_leader_kota', 'Op Leader'),
      assigneeType: 'ROLE',
      assigneeValue: 'instructor',
      assigneeName: 'Instructor',
    }),
  );
  await assertFails(
    updateDoc(doc(foDb, 'staffTasks', 'tsk_role_instr'), {
      completed: true,
      completedByUid: 'uid_fo_kota',
      completedByName: 'Dedi Hamzah',
      completedAtMillis: nowMs + 3000,
      updatedAt: serverTimestamp(),
    }),
  );
  await assertSucceeds(
    updateDoc(doc(instrDb, 'staffTasks', 'tsk_role_instr'), {
      completed: true,
      completedByUid: 'uid_instr_kota',
      completedByName: 'Rina Suleman',
      completedAtMillis: nowMs + 3000,
      updatedAt: serverTimestamp(),
    }),
  );
});

test('16. Staff Leave Requests (/staffLeaveRequests): Maker-Checker no self-approval & staff-only access', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'users', 'uid_op_leader_kota'), {
      displayName: 'Op Leader Kota',
      email: 'opleader@myliberty.sch.id',
      roles: ['operational_leader'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-9O1P-3L4K',
      badgeActive: true,
    });
    await setDoc(doc(db, 'users', 'uid_student_kota'), {
      displayName: 'Nadia Yunus',
      email: 'nadia@student.myliberty.sch.id',
      roles: ['student'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-2S3T-4U5V',
      badgeActive: true,
    });
  });

  const ownerDb = testEnv.authenticatedContext('uid_owner').firestore();
  const opLeaderDb = testEnv.authenticatedContext('uid_op_leader_kota').firestore();
  const foDb = testEnv.authenticatedContext('uid_fo_kota').firestore();
  const studentDb = testEnv.authenticatedContext('uid_student_kota').firestore();

  const nowMs = Date.now();
  const makeLeave = (id, staffUid, staffName, roleLabel) => ({
    id,
    staffUid,
    staffName,
    roleLabel,
    branchId: 'kota_gorontalo',
    leaveType: 'IZIN',
    startDateWita: '2026-12-10',
    endDateWita: '2026-12-10',
    dayPortion: 'HALF_DAY_PM',
    reason: 'Family clinic appointment',
    status: 'PENDING',
    reviewedByUid: null,
    reviewedByName: null,
    reviewNote: '',
    createdAtMillis: nowMs,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });

  // Student CANNOT create staff leave
  await assertFails(
    setDoc(doc(studentDb, 'staffLeaveRequests', 'lv_stu_1'), makeLeave('lv_stu_1', 'uid_student_kota', 'Nadia', 'Student')),
  );

  // Operational Leader submits own leave -> CANNOT self-approve (Maker-Checker!)
  await assertSucceeds(
    setDoc(doc(opLeaderDb, 'staffLeaveRequests', 'lv_ol_1'), makeLeave('lv_ol_1', 'uid_op_leader_kota', 'Op Leader Kota', 'Operational Leader')),
  );
  await assertFails(
    updateDoc(doc(opLeaderDb, 'staffLeaveRequests', 'lv_ol_1'), {
      status: 'APPROVED',
      reviewedByUid: 'uid_op_leader_kota',
      reviewedByName: 'Op Leader Kota',
      reviewNote: 'Self-approve attempt',
      updatedAt: serverTimestamp(),
    }),
  );

  // Owner (different person) CAN approve Operational Leader's leave
  await assertSucceeds(
    updateDoc(doc(ownerDb, 'staffLeaveRequests', 'lv_ol_1'), {
      status: 'APPROVED',
      reviewedByUid: 'uid_owner',
      reviewedByName: 'Hendra Podungge',
      reviewNote: 'Approved',
      updatedAt: serverTimestamp(),
    }),
  );

  // Operational Leader CANNOT cancel an already-APPROVED leave
  await assertFails(deleteDoc(doc(opLeaderDb, 'staffLeaveRequests', 'lv_ol_1')));

  // Front Office submits own leave -> Student CANNOT read it -> Front Office CAN cancel while PENDING
  await assertSucceeds(
    setDoc(doc(foDb, 'staffLeaveRequests', 'lv_fo_1'), makeLeave('lv_fo_1', 'uid_fo_kota', 'Dedi Hamzah', 'Front Office')),
  );
  await assertFails(getDoc(doc(studentDb, 'staffLeaveRequests', 'lv_fo_1')));
  await assertSucceeds(deleteDoc(doc(foDb, 'staffLeaveRequests', 'lv_fo_1')));
});

test('17. Daily Cash Close (/dailyCashCloses): strict Finance RBAC (Op Admin excluded), Op Leader/Div Mgr/Owner verify & Maker-Checker', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'users', 'uid_op_leader_kota'), {
      displayName: 'Op Leader Kota',
      email: 'opleader@myliberty.sch.id',
      roles: ['operational_leader'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-9O1P-3L4K',
      badgeActive: true,
    });
    await setDoc(doc(db, 'users', 'uid_div_mgr_kota'), {
      displayName: 'Div Manager Kota',
      email: 'divmgr@myliberty.sch.id',
      roles: ['division_manager'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-8D7M-6G5R',
      badgeActive: true,
    });
    await setDoc(doc(db, 'users', 'uid_director'), {
      displayName: 'Branch Director',
      email: 'director@myliberty.sch.id',
      roles: ['director'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-7D6I-5R4C',
      badgeActive: true,
    });
  });

  const ownerDb = testEnv.authenticatedContext('uid_owner').firestore();
  const opsDb = testEnv.authenticatedContext('uid_ops_kota').firestore();
  const foDb = testEnv.authenticatedContext('uid_fo_kota').firestore();
  const opLeaderDb = testEnv.authenticatedContext('uid_op_leader_kota').firestore();
  const divMgrDb = testEnv.authenticatedContext('uid_div_mgr_kota').firestore();
  const directorDb = testEnv.authenticatedContext('uid_director').firestore();

  const makeClose = (branchId, dateWita, submittedByUid, submittedByName, expected, counted, note) => ({
    id: `${branchId}_${dateWita}`,
    branchId,
    dateWita,
    expectedCashIdr: expected,
    countedCashIdr: counted,
    varianceIdr: counted - expected,
    cashReceiptCount: 2,
    hasDiscrepancy: counted !== expected,
    note,
    status: 'SUBMITTED',
    submittedByUid,
    submittedByName,
    verifiedByUid: null,
    verifiedByName: null,
    verifyNote: '',
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });

  // Operational Admin is EXPLICITLY EXCLUDED from creating Daily Cash Close
  await assertFails(
    setDoc(
      doc(opsDb, 'dailyCashCloses', 'kota_gorontalo_2026-12-10'),
      makeClose('kota_gorontalo', '2026-12-10', 'uid_ops_kota', 'Siti Rahmawati', 500000, 500000, 'Matched'),
    ),
  );

  // Front Office CANNOT submit a discrepancy without an explanation note
  await assertFails(
    setDoc(
      doc(foDb, 'dailyCashCloses', 'kota_gorontalo_2026-12-10'),
      makeClose('kota_gorontalo', '2026-12-10', 'uid_fo_kota', 'Dedi Hamzah', 500000, 480000, ''),
    ),
  );

  // Front Office CAN submit branch close with note
  await assertSucceeds(
    setDoc(
      doc(foDb, 'dailyCashCloses', 'kota_gorontalo_2026-12-10'),
      makeClose('kota_gorontalo', '2026-12-10', 'uid_fo_kota', 'Dedi Hamzah', 500000, 480000, 'Petty cash receipt attached'),
    ),
  );

  // Operational Admin CANNOT read or verify Daily Cash Close
  await assertFails(getDoc(doc(opsDb, 'dailyCashCloses', 'kota_gorontalo_2026-12-10')));
  await assertFails(
    updateDoc(doc(opsDb, 'dailyCashCloses', 'kota_gorontalo_2026-12-10'), {
      status: 'VERIFIED',
      verifiedByUid: 'uid_ops_kota',
      verifiedByName: 'Siti Rahmawati',
      verifyNote: 'Ops admin attempt',
      updatedAt: serverTimestamp(),
    }),
  );

  // Director CAN read for province-wide visibility, but CANNOT verify
  await assertSucceeds(getDoc(doc(directorDb, 'dailyCashCloses', 'kota_gorontalo_2026-12-10')));
  await assertFails(
    updateDoc(doc(directorDb, 'dailyCashCloses', 'kota_gorontalo_2026-12-10'), {
      status: 'VERIFIED',
      verifiedByUid: 'uid_director',
      verifiedByName: 'Branch Director',
      verifyNote: 'Director attempt',
      updatedAt: serverTimestamp(),
    }),
  );

  // Front Office CANNOT self-verify
  await assertFails(
    updateDoc(doc(foDb, 'dailyCashCloses', 'kota_gorontalo_2026-12-10'), {
      status: 'VERIFIED',
      verifiedByUid: 'uid_fo_kota',
      verifiedByName: 'Dedi Hamzah',
      verifyNote: 'Self verify',
      updatedAt: serverTimestamp(),
    }),
  );

  // Operational Leader (branch Checker) CAN read and verify
  await assertSucceeds(getDoc(doc(opLeaderDb, 'dailyCashCloses', 'kota_gorontalo_2026-12-10')));
  await assertSucceeds(
    updateDoc(doc(opLeaderDb, 'dailyCashCloses', 'kota_gorontalo_2026-12-10'), {
      status: 'VERIFIED',
      verifiedByUid: 'uid_op_leader_kota',
      verifiedByName: 'Op Leader Kota',
      verifyNote: 'Verified by Op Leader',
      updatedAt: serverTimestamp(),
    }),
  );

  // Division Manager (branch Checker) CAN verify another branch close
  await assertSucceeds(
    setDoc(
      doc(foDb, 'dailyCashCloses', 'kota_gorontalo_2026-12-11'),
      makeClose('kota_gorontalo', '2026-12-11', 'uid_fo_kota', 'Dedi Hamzah', 400000, 400000, 'Matched'),
    ),
  );
  await assertSucceeds(
    updateDoc(doc(divMgrDb, 'dailyCashCloses', 'kota_gorontalo_2026-12-11'), {
      status: 'VERIFIED',
      verifiedByUid: 'uid_div_mgr_kota',
      verifiedByName: 'Div Manager Kota',
      verifyNote: 'Verified by Div Manager',
      updatedAt: serverTimestamp(),
    }),
  );

  // Owner (backup Checker, different person) CAN verify Front Office close
  await assertSucceeds(
    setDoc(
      doc(foDb, 'dailyCashCloses', 'kota_gorontalo_2026-12-12'),
      makeClose('kota_gorontalo', '2026-12-12', 'uid_fo_kota', 'Dedi Hamzah', 350000, 350000, 'Matched'),
    ),
  );
  await assertSucceeds(
    updateDoc(doc(ownerDb, 'dailyCashCloses', 'kota_gorontalo_2026-12-12'), {
      status: 'VERIFIED',
      verifiedByUid: 'uid_owner',
      verifiedByName: 'Hendra Podungge',
      verifyNote: 'Owner backup verify',
      updatedAt: serverTimestamp(),
    }),
  );

  // Owner submits own close -> CANNOT self-verify (Maker-Checker!)
  await assertSucceeds(
    setDoc(
      doc(ownerDb, 'dailyCashCloses', 'kab_boalemo_2026-12-10'),
      makeClose('kab_boalemo', '2026-12-10', 'uid_owner', 'Hendra Podungge', 300000, 300000, 'Matched'),
    ),
  );
  await assertFails(
    updateDoc(doc(ownerDb, 'dailyCashCloses', 'kab_boalemo_2026-12-10'), {
      status: 'VERIFIED',
      verifiedByUid: 'uid_owner',
      verifiedByName: 'Hendra Podungge',
      verifyNote: 'Self verify attempt',
      updatedAt: serverTimestamp(),
    }),
  );
});

test('18. Teaching Materials (/teachingMaterials): HTTPS links, audience privacy & academic write roles', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'users', 'uid_student_kota'), {
      displayName: 'Nadia Yunus',
      email: 'nadia@student.myliberty.sch.id',
      roles: ['student'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-2S3T-4U5V',
      badgeActive: true,
    });
  });

  const ownerDb = testEnv.authenticatedContext('uid_owner').firestore();
  const instrLeaderDb = testEnv.authenticatedContext('uid_instr_leader').firestore();
  const instrDb = testEnv.authenticatedContext('uid_instr_kota').firestore();
  const foDb = testEnv.authenticatedContext('uid_fo_kota').firestore();
  const studentDb = testEnv.authenticatedContext('uid_student_kota').firestore();

  const nowMs = Date.now();
  const makeMat = (id, branchId, audience, url, createdByUid, createdByName) => ({
    id,
    title: 'Warrior Unit 1 Slides',
    description: 'Lesson deck',
    url,
    materialType: 'SLIDES',
    divisionId: 'english_course',
    academicLevel: 'warrior',
    branchId,
    audience,
    createdByUid,
    createdByName,
    createdAtMillis: nowMs,
    createdAt: serverTimestamp(),
  });

  // Instructor Leader CAN publish ALL-6-branches study link for Students & Parents
  await assertSucceeds(
    setDoc(
      doc(instrLeaderDb, 'teachingMaterials', 'mat_all_pub'),
      makeMat('mat_all_pub', 'ALL', 'STUDENTS_AND_PARENTS', 'https://docs.google.com/presentation/d/abc', 'uid_instr_leader', 'Lead Instructor'),
    ),
  );

  // Non-HTTPS URL MUST be denied
  await assertFails(
    setDoc(
      doc(ownerDb, 'teachingMaterials', 'mat_bad_url'),
      makeMat('mat_bad_url', 'ALL', 'STUDENTS_AND_PARENTS', 'http://example.com/bad', 'uid_owner', 'Owner'),
    ),
  );

  // Front Office CANNOT create teaching materials
  await assertFails(
    setDoc(
      doc(foDb, 'teachingMaterials', 'mat_fo'),
      makeMat('mat_fo', 'kota_gorontalo', 'STUDENTS_AND_PARENTS', 'https://drive.google.com/file/d/1', 'uid_fo_kota', 'Front Office'),
    ),
  );

  // Regular Instructor CANNOT publish ALL-branches, CAN publish branch INSTRUCTORS_ONLY
  await assertFails(
    setDoc(
      doc(instrDb, 'teachingMaterials', 'mat_instr_all'),
      makeMat('mat_instr_all', 'ALL', 'INSTRUCTORS_ONLY', 'https://drive.google.com/file/d/2', 'uid_instr_kota', 'Rina Suleman'),
    ),
  );
  await assertSucceeds(
    setDoc(
      doc(instrDb, 'teachingMaterials', 'mat_instr_key'),
      makeMat('mat_instr_key', 'kota_gorontalo', 'INSTRUCTORS_ONLY', 'https://drive.google.com/file/d/3', 'uid_instr_kota', 'Rina Suleman'),
    ),
  );

  // Student CAN read STUDENTS_AND_PARENTS material, DENIED INSTRUCTORS_ONLY material
  await assertSucceeds(getDoc(doc(studentDb, 'teachingMaterials', 'mat_all_pub')));
  await assertFails(getDoc(doc(studentDb, 'teachingMaterials', 'mat_instr_key')));

  // Instructor CAN delete own material, DENIED deleting Instructor Leader's material
  await assertSucceeds(deleteDoc(doc(instrDb, 'teachingMaterials', 'mat_instr_key')));
  await assertFails(deleteDoc(doc(instrDb, 'teachingMaterials', 'mat_all_pub')));
});

test('19. Branch Events & Holidays (/branchEvents): role/branch scoping & STAFF_ONLY audience privacy', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'users', 'uid_student_kota'), {
      displayName: 'Nadia Yunus',
      email: 'nadia@student.myliberty.sch.id',
      roles: ['student'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-2S3T-4U5V',
      badgeActive: true,
    });
  });

  const ownerDb = testEnv.authenticatedContext('uid_owner').firestore();
  const foDb = testEnv.authenticatedContext('uid_fo_kota').firestore();
  const opsDb = testEnv.authenticatedContext('uid_ops_kota').firestore();
  const studentDb = testEnv.authenticatedContext('uid_student_kota').firestore();

  const nowMs = Date.now();
  const makeEvt = (id, branchId, audience, createdByUid, createdByName) => ({
    id,
    title: 'Branch Event',
    description: 'Details',
    eventType: audience === 'STAFF_ONLY' ? 'MEETING' : 'HOLIDAY',
    branchId,
    startDateWita: '2026-12-25',
    endDateWita: '2026-12-25',
    classesSuspended: audience === 'ALL_USERS',
    audience,
    createdByUid,
    createdByName,
    createdAtMillis: nowMs,
    createdAt: serverTimestamp(),
  });

  // Owner CAN create ALL-6-branches Holiday
  await assertSucceeds(
    setDoc(doc(ownerDb, 'branchEvents', 'evt_all_hol'), makeEvt('evt_all_hol', 'ALL', 'ALL_USERS', 'uid_owner', 'Owner')),
  );

  // Operational Admin CANNOT create branch events
  await assertFails(
    setDoc(doc(opsDb, 'branchEvents', 'evt_ops_bad'), makeEvt('evt_ops_bad', 'kota_gorontalo', 'STAFF_ONLY', 'uid_ops_kota', 'Op Admin')),
  );

  // Front Office CANNOT create ALL-branches event, CAN create own-branch STAFF_ONLY meeting
  await assertFails(
    setDoc(doc(foDb, 'branchEvents', 'evt_fo_all'), makeEvt('evt_fo_all', 'ALL', 'ALL_USERS', 'uid_fo_kota', 'Front Office')),
  );
  await assertSucceeds(
    setDoc(doc(foDb, 'branchEvents', 'evt_fo_mtg'), makeEvt('evt_fo_mtg', 'kota_gorontalo', 'STAFF_ONLY', 'uid_fo_kota', 'Front Office')),
  );

  // Student CAN read ALL_USERS holiday, DENIED STAFF_ONLY meeting
  await assertSucceeds(getDoc(doc(studentDb, 'branchEvents', 'evt_all_hol')));
  await assertFails(getDoc(doc(studentDb, 'branchEvents', 'evt_fo_mtg')));

  // Front Office CAN delete own branch event, DENIED deleting Owner's ALL event
  await assertSucceeds(deleteDoc(doc(foDb, 'branchEvents', 'evt_fo_mtg')));
  await assertFails(deleteDoc(doc(foDb, 'branchEvents', 'evt_all_hol')));
});

test('20. Substitute Instructor (/timetables): Instructor Leader narrow sub-only update, Op Admin blocked', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'timetables', 'tt_sub_test'), {
      branchId: 'kab_boalemo',
      divisionId: 'english_course',
      className: 'Boalemo Warrior Batch',
      room: 'Room 101',
      instructorName: 'Rina Suleman',
      dayOfWeek: 'Mon',
      startTime: '09:00',
      endTime: '10:30',
      enrolledStudentIds: [],
      maxCapacity: 12,
      minQuorum: 4,
      status: 'OPEN',
    });
  });

  const instrLeaderDb = testEnv.authenticatedContext('uid_instr_leader').firestore();
  const opsDb = testEnv.authenticatedContext('uid_ops_kota').firestore();

  // Instructor Leader CAN assign & clear substitute across all 6 equal Gorontalo branches
  await assertSucceeds(
    updateDoc(doc(instrLeaderDb, 'timetables', 'tt_sub_test'), {
      substituteInstructorUid: 'uid_instr_kota',
      substituteInstructorName: 'Rina Suleman (Sub)',
    }),
  );
  await assertSucceeds(
    updateDoc(doc(instrLeaderDb, 'timetables', 'tt_sub_test'), {
      substituteInstructorUid: null,
      substituteInstructorName: null,
    }),
  );

  // Instructor Leader CANNOT edit room/capacity or delete the batch
  await assertFails(
    updateDoc(doc(instrLeaderDb, 'timetables', 'tt_sub_test'), {
      room: 'Room 999',
    }),
  );
  await assertFails(deleteDoc(doc(instrLeaderDb, 'timetables', 'tt_sub_test')));

  // Operational Admin CANNOT assign substitute
  await assertFails(
    updateDoc(doc(opsDb, 'timetables', 'tt_sub_test'), {
      substituteInstructorUid: 'uid_instr_kota',
      substituteInstructorName: 'Rina Suleman (Sub)',
    }),
  );
});

test('21. /appConfig/governancePolicy: active Owner-only read/write, strict schema, blocks other docIds & delete', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'users', 'uid_inactive_owner'), {
      displayName: 'Former Owner',
      email: 'former.owner@myliberty.sch.id',
      roles: ['owner'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-DEAD-9999',
      badgeActive: false,
    });
  });

  const ownerDb = testEnv.authenticatedContext('uid_owner').firestore();
  const inactiveOwnerDb = testEnv.authenticatedContext('uid_inactive_owner').firestore();
  const foDb = testEnv.authenticatedContext('uid_fo_kota').firestore();
  const opsDb = testEnv.authenticatedContext('uid_ops_kota').firestore();
  const instrDb = testEnv.authenticatedContext('uid_instr_kota').firestore();

  const validPayload = {
    schemaVersion: 1,
    updatedAt: serverTimestamp(),
    updatedByUid: 'uid_owner',
    updatedByEmail: 'owner@myliberty.sch.id',
    governanceDefaults: {
      makerCanWithdrawWhilePending: true,
    },
    workflows: [
      { id: 'TUITION_VOID_OR_REFUND', title: 'Tuition Receipt Void', separationRequired: true },
    ],
    companyPolicies: [
      { id: 'POL_1', title: 'Equal Branches Policy' },
    ],
    connections: [],
    stickyNotes: [],
  };

  const policyRef = doc(ownerDb, 'appConfig', 'governancePolicy');

  // Active Owner CAN create, read, and update /appConfig/governancePolicy with valid payload
  await assertSucceeds(setDoc(policyRef, validPayload));
  await assertSucceeds(getDoc(policyRef));
  await assertSucceeds(
    updateDoc(policyRef, {
      workflows: [
        { id: 'TUITION_VOID_OR_REFUND', title: 'Tuition Receipt Void', separationRequired: true },
        { id: 'STAFF_LEAVE', title: 'Staff Leave Request', separationRequired: true },
      ],
      updatedAt: serverTimestamp(),
    }),
  );

  // Non-Owners (Front Office, Operational Admin, Instructor) and deactivated Owner are DENIED read & write
  await assertFails(getDoc(doc(foDb, 'appConfig', 'governancePolicy')));
  await assertFails(getDoc(doc(opsDb, 'appConfig', 'governancePolicy')));
  await assertFails(getDoc(doc(instrDb, 'appConfig', 'governancePolicy')));
  await assertFails(getDoc(doc(inactiveOwnerDb, 'appConfig', 'governancePolicy')));

  await assertFails(
    setDoc(doc(foDb, 'appConfig', 'governancePolicy'), {
      workflows: [],
      updatedByUid: 'uid_fo_kota',
      updatedAt: serverTimestamp(),
    }),
  );
  await assertFails(
    setDoc(doc(opsDb, 'appConfig', 'governancePolicy'), {
      workflows: [],
      updatedByUid: 'uid_ops_kota',
      updatedAt: serverTimestamp(),
    }),
  );
  await assertFails(
    setDoc(doc(instrDb, 'appConfig', 'governancePolicy'), {
      workflows: [],
      updatedByUid: 'uid_instr_kota',
      updatedAt: serverTimestamp(),
    }),
  );
  await assertFails(
    setDoc(doc(inactiveOwnerDb, 'appConfig', 'governancePolicy'), {
      workflows: [],
      updatedByUid: 'uid_inactive_owner',
      updatedAt: serverTimestamp(),
    }),
  );

  // Owner is DENIED writing unknown docId (/appConfig/other)
  await assertFails(setDoc(doc(ownerDb, 'appConfig', 'other'), validPayload));

  // Owner is DENIED deleting /appConfig/governancePolicy
  await assertFails(deleteDoc(policyRef));

  // Owner is DENIED schema pollution or spoofed updatedByUid
  await assertFails(
    setDoc(policyRef, {
      ...validPayload,
      unexpectedField: 'malicious',
    }),
  );
  await assertFails(
    setDoc(policyRef, {
      ...validPayload,
      updatedByUid: 'uid_fo_kota',
    }),
  );
});

test('22. /approvalRequests (Phase 1 Maker-Checker Inbox): Maker create, Checker approve/reject, No Self-Approval, Maker withdraw, Parent read & delete denied', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'users', 'uid_op_leader_kota'), {
      displayName: 'Op Leader Kota',
      email: 'opleader@myliberty.sch.id',
      roles: ['operational_leader'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-9O1P-3L4K',
      badgeActive: true,
    });
    await setDoc(doc(db, 'users', 'uid_div_mgr_kota'), {
      displayName: 'Div Manager Kota',
      email: 'divmgr@myliberty.sch.id',
      roles: ['division_manager'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-8D7M-6G5R',
      badgeActive: true,
    });
    await setDoc(doc(db, 'users', 'uid_director'), {
      displayName: 'Director',
      email: 'director@myliberty.sch.id',
      roles: ['director'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-7D6I-5R4C',
      badgeActive: true,
    });
    await setDoc(doc(db, 'users', 'uid_vice_director'), {
      displayName: 'Vice Director',
      email: 'vicedir@myliberty.sch.id',
      roles: ['vice_director'],
      branchIds: ['kota_gorontalo'],
      badgeToken: 'MLB-6V5D-4I3R',
      badgeActive: true,
    });
    await setDoc(doc(db, 'users', 'uid_parent_aisyah'), {
      displayName: 'Ibu Aisyah',
      email: 'ibu.aisyah@example.com',
      roles: ['parent'],
      branchIds: ['kota_gorontalo'],
      linkedStudentIds: ['uid_child_aisyah'],
      badgeToken: 'MLB-1P2A-3R4E',
      badgeActive: true,
    });
    await setDoc(doc(db, 'users', 'uid_parent_other'), {
      displayName: 'Bapak Other',
      email: 'bapak.other@example.com',
      roles: ['parent'],
      branchIds: ['kota_gorontalo'],
      linkedStudentIds: ['uid_other_child'],
      badgeToken: 'MLB-5P6A-7R8E',
      badgeActive: true,
    });
  });

  const ownerDb = testEnv.authenticatedContext('uid_owner').firestore();
  const foDb = testEnv.authenticatedContext('uid_fo_kota').firestore();
  const opsDb = testEnv.authenticatedContext('uid_ops_kota').firestore();
  const opLeaderDb = testEnv.authenticatedContext('uid_op_leader_kota').firestore();
  const divMgrDb = testEnv.authenticatedContext('uid_div_mgr_kota').firestore();
  const directorDb = testEnv.authenticatedContext('uid_director').firestore();
  const viceDirDb = testEnv.authenticatedContext('uid_vice_director').firestore();
  const parentAisyahDb = testEnv.authenticatedContext('uid_parent_aisyah').firestore();
  const parentOtherDb = testEnv.authenticatedContext('uid_parent_other').firestore();

  const makeReq = (overrides) => ({
    type: 'TUITION_RECEIPT_VOID',
    branchId: 'kota_gorontalo',
    status: 'PENDING',
    makerUid: 'uid_fo_kota',
    makerName: 'Dedi Hamzah',
    makerRoleLabel: 'Front Office',
    targetEntityId: 'pay_001',
    targetLabel: 'Receipt MLB-RCP-202612-001 (Aisyah)',
    studentUid: 'uid_child_aisyah',
    amountIdr: 250000,
    reason: 'Duplicate cash receipt entry',
    notifyRoles: ['owner', 'director', 'parent'],
    createdAt: serverTimestamp(),
    ...overrides,
  });

  // Wrong Maker role (Operational Admin) CANNOT create TUITION_RECEIPT_VOID
  await assertFails(
    setDoc(
      doc(opsDb, 'approvalRequests', 'req_bad_maker'),
      makeReq({ makerUid: 'uid_ops_kota', makerName: 'Siti Rahmawati', makerRoleLabel: 'Operational Admin' }),
    ),
  );

  // Non-activation type CANNOT be created as LOGGED
  await assertFails(
    setDoc(doc(foDb, 'approvalRequests', 'req_bad_logged'), makeReq({ status: 'LOGGED' })),
  );

  // Front Office CAN create PENDING TUITION_RECEIPT_VOID
  await assertSucceeds(
    setDoc(doc(foDb, 'approvalRequests', 'req_void_1'), makeReq({})),
  );

  // Parent CANNOT read while PENDING
  await assertFails(getDoc(doc(parentAisyahDb, 'approvalRequests', 'req_void_1')));

  // Maker (Front Office) CANNOT self-approve
  await assertFails(
    updateDoc(doc(foDb, 'approvalRequests', 'req_void_1'), {
      status: 'APPROVED',
      checkerUid: 'uid_fo_kota',
      checkerName: 'Dedi Hamzah',
      decisionNote: 'Self approve',
      decidedAt: serverTimestamp(),
    }),
  );

  // Director is NOT a Checker for TUITION_RECEIPT_VOID (must be Op Leader, Div Manager, or Owner)
  await assertFails(
    updateDoc(doc(directorDb, 'approvalRequests', 'req_void_1'), {
      status: 'APPROVED',
      checkerUid: 'uid_director',
      checkerName: 'Director',
      decisionNote: 'Director attempt',
      decidedAt: serverTimestamp(),
    }),
  );

  // Operational Leader (branch Checker) CAN approve TUITION_RECEIPT_VOID
  await assertSucceeds(
    updateDoc(doc(opLeaderDb, 'approvalRequests', 'req_void_1'), {
      status: 'APPROVED',
      checkerUid: 'uid_op_leader_kota',
      checkerName: 'Op Leader Kota',
      decisionNote: 'Verified duplicate receipt',
      decidedAt: serverTimestamp(),
    }),
  );

  // Once APPROVED, permanently locked (cannot be updated again)
  await assertFails(
    updateDoc(doc(ownerDb, 'approvalRequests', 'req_void_1'), {
      status: 'REJECTED',
      checkerUid: 'uid_owner',
      checkerName: 'Hendra Podungge',
      decisionNote: 'Attempted overwrite',
      decidedAt: serverTimestamp(),
    }),
  );

  // Parent of Aisyah CAN read APPROVED TUITION_RECEIPT_VOID for own child; other parent is DENIED
  await assertSucceeds(getDoc(doc(parentAisyahDb, 'approvalRequests', 'req_void_1')));
  await assertFails(getDoc(doc(parentOtherDb, 'approvalRequests', 'req_void_1')));

  // Front Office creates TUITION_REFUND -> Vice Director CANNOT reject without note, CAN reject with note
  await assertSucceeds(
    setDoc(
      doc(foDb, 'approvalRequests', 'req_refund_1'),
      makeReq({ type: 'TUITION_REFUND', targetLabel: 'Refund Aisyah Term 1' }),
    ),
  );
  await assertFails(
    updateDoc(doc(viceDirDb, 'approvalRequests', 'req_refund_1'), {
      status: 'REJECTED',
      checkerUid: 'uid_vice_director',
      checkerName: 'Vice Director',
      decisionNote: '',
      decidedAt: serverTimestamp(),
    }),
  );
  await assertSucceeds(
    updateDoc(doc(viceDirDb, 'approvalRequests', 'req_refund_1'), {
      status: 'REJECTED',
      checkerUid: 'uid_vice_director',
      checkerName: 'Vice Director',
      decisionNote: 'Bank transfer proof missing',
      decidedAt: serverTimestamp(),
    }),
  );

  // Strict No Self-Approval even for Owner: Owner submits TUITION_SPECIAL_DISCOUNT -> CANNOT self-approve, Director CAN approve
  await assertSucceeds(
    setDoc(
      doc(ownerDb, 'approvalRequests', 'req_disc_1'),
      makeReq({
        type: 'TUITION_SPECIAL_DISCOUNT',
        makerUid: 'uid_owner',
        makerName: 'Hendra Podungge',
        makerRoleLabel: 'Owner',
        targetLabel: 'Sibling Scholarship 20%',
      }),
    ),
  );
  await assertFails(
    updateDoc(doc(ownerDb, 'approvalRequests', 'req_disc_1'), {
      status: 'APPROVED',
      checkerUid: 'uid_owner',
      checkerName: 'Hendra Podungge',
      decisionNote: 'Self approve attempt',
      decidedAt: serverTimestamp(),
    }),
  );
  await assertSucceeds(
    updateDoc(doc(directorDb, 'approvalRequests', 'req_disc_1'), {
      status: 'APPROVED',
      checkerUid: 'uid_director',
      checkerName: 'Director',
      decisionNote: 'Approved scholarship',
      decidedAt: serverTimestamp(),
    }),
  );

  // Maker CAN withdraw own PENDING request (STUDENT_ENROLLMENT_FREEZE)
  await assertSucceeds(
    setDoc(
      doc(foDb, 'approvalRequests', 'req_freeze_1'),
      makeReq({ type: 'STUDENT_ENROLLMENT_FREEZE', targetLabel: 'Freeze Aisyah 1 month' }),
    ),
  );
  await assertSucceeds(
    updateDoc(doc(foDb, 'approvalRequests', 'req_freeze_1'), {
      status: 'WITHDRAWN',
      decidedAt: serverTimestamp(),
    }),
  );

  // STUDENT_ENROLLMENT_FREEZE Checker: Operational Admin is DENIED; Division Manager & Operational Leader CAN approve
  await assertSucceeds(
    setDoc(
      doc(foDb, 'approvalRequests', 'req_freeze_2'),
      makeReq({ type: 'STUDENT_ENROLLMENT_FREEZE', targetLabel: 'Freeze Aisyah 2 weeks' }),
    ),
  );
  await assertFails(
    updateDoc(doc(opsDb, 'approvalRequests', 'req_freeze_2'), {
      status: 'APPROVED',
      checkerUid: 'uid_ops_kota',
      checkerName: 'Siti Rahmawati',
      decisionNote: 'Op admin freeze attempt',
      decidedAt: serverTimestamp(),
    }),
  );
  await assertSucceeds(
    updateDoc(doc(divMgrDb, 'approvalRequests', 'req_freeze_2'), {
      status: 'APPROVED',
      checkerUid: 'uid_div_mgr_kota',
      checkerName: 'Div Manager Kota',
      decisionNote: 'Approved freeze by Division Manager',
      decidedAt: serverTimestamp(),
    }),
  );
  await assertSucceeds(
    setDoc(
      doc(foDb, 'approvalRequests', 'req_freeze_3'),
      makeReq({ type: 'STUDENT_ENROLLMENT_FREEZE', targetLabel: 'Freeze Aisyah 3 weeks' }),
    ),
  );
  await assertSucceeds(
    updateDoc(doc(opLeaderDb, 'approvalRequests', 'req_freeze_3'), {
      status: 'APPROVED',
      checkerUid: 'uid_op_leader_kota',
      checkerName: 'Op Leader Kota',
      decisionNote: 'Approved freeze by Operational Leader',
      decidedAt: serverTimestamp(),
    }),
  );

  // Operational Admin CAN create PENDING STAFF_ACCOUNT_DEACTIVATION & LOGGED NEW_STAFF_ACCOUNT_ACTIVATION; Parent DENIED reading
  await assertSucceeds(
    setDoc(
      doc(opsDb, 'approvalRequests', 'req_staff_deact_1'),
      makeReq({
        type: 'STAFF_ACCOUNT_DEACTIVATION',
        status: 'PENDING',
        makerUid: 'uid_ops_kota',
        makerName: 'Siti Rahmawati',
        makerRoleLabel: 'Operational Admin',
        targetLabel: 'Deactivate Former Staff',
        studentUid: null,
        amountIdr: null,
        reason: 'Staff resigned end of term',
      }),
    ),
  );
  await assertSucceeds(
    setDoc(
      doc(opsDb, 'approvalRequests', 'req_staff_act_1'),
      makeReq({
        type: 'NEW_STAFF_ACCOUNT_ACTIVATION',
        status: 'LOGGED',
        makerUid: 'uid_ops_kota',
        makerName: 'Siti Rahmawati',
        makerRoleLabel: 'Operational Admin',
        targetLabel: 'New Instructor Account',
        studentUid: null,
        amountIdr: null,
        reason: 'Onboarded new Kota Gorontalo instructor',
      }),
    ),
  );
  await assertFails(getDoc(doc(parentAisyahDb, 'approvalRequests', 'req_staff_act_1')));

  // Delete is strictly denied even for Owner
  await assertFails(deleteDoc(doc(ownerDb, 'approvalRequests', 'req_void_1')));
});
