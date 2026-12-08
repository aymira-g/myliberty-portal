package com.myliberty.portal.data

import com.myliberty.portal.model.AcademicLevel
import com.myliberty.portal.model.AgeGroup
import com.myliberty.portal.model.ApplicationStatus
import com.myliberty.portal.model.AttendanceStatus
import com.myliberty.portal.model.AuditLogEntry
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.BranchAnnouncement
import com.myliberty.portal.model.BranchEvent
import com.myliberty.portal.model.BranchEventAudience
import com.myliberty.portal.model.BranchEventType
import com.myliberty.portal.model.CashCloseStatus
import com.myliberty.portal.model.CheckInScope
import com.myliberty.portal.model.ClassBatchStatus
import com.myliberty.portal.model.DailyCashClose
import com.myliberty.portal.model.Division
import com.myliberty.portal.model.ExcuseRequest
import com.myliberty.portal.model.ExcuseStatus
import com.myliberty.portal.model.MaterialAudience
import com.myliberty.portal.model.MaterialType
import com.myliberty.portal.model.PaymentMethod
import com.myliberty.portal.model.PaymentPlan
import com.myliberty.portal.model.PortalUser
import com.myliberty.portal.model.RoleAssignment
import com.myliberty.portal.model.StaffLeaveDayPortion
import com.myliberty.portal.model.StaffLeaveRequest
import com.myliberty.portal.model.StaffLeaveStatus
import com.myliberty.portal.model.StaffLeaveType
import com.myliberty.portal.model.StaffTask
import com.myliberty.portal.model.StaffTaskAssigneeType
import com.myliberty.portal.model.StaffTaskPriority
import com.myliberty.portal.model.StaffTaskType
import com.myliberty.portal.model.StaffTimeLog
import com.myliberty.portal.model.StudentApplication
import com.myliberty.portal.model.StudentAttendanceRecord
import com.myliberty.portal.model.StudentProgressReport
import com.myliberty.portal.model.TeachingMaterial
import com.myliberty.portal.model.TimetableEntry
import com.myliberty.portal.model.TuitionPayment
import com.myliberty.portal.model.TuitionStatus
import com.myliberty.portal.model.UserRole

/**
 * Kota Gorontalo V1 pilot preview seed data (extracted from PortalRepository for cleanliness).
 */
internal object PilotSeedData {

    fun users(): MutableList<PortalUser> = mutableListOf(
        PortalUser(
            uid = "usr_rina",
            displayName = "Rina Suleman",
            email = "rina@myliberty.sch.id",
            badgeToken = "MLB-7K9P-2X4Q",
            assignments = listOf(
                RoleAssignment(UserRole.INSTRUCTOR, Branch.KOTA_GORONTALO, Division.ENGLISH_COURSE),
                RoleAssignment(UserRole.OPERATIONAL_LEADER, Branch.KOTA_GORONTALO, Division.ENGLISH_COURSE),
                RoleAssignment(UserRole.PARENT, Branch.KOTA_GORONTALO, Division.KIDS_DIVISION)
            ),
            linkedStudentIds = listOf("stu_aisyah")
        ),
        PortalUser(
            uid = "usr_siti",
            displayName = "Siti Rahmawati",
            email = "siti.admin@myliberty.sch.id",
            badgeToken = "MLB-5C8D-1F4P",
            assignments = listOf(
                RoleAssignment(UserRole.OPERATIONAL_ADMIN, Branch.KOTA_GORONTALO, null)
            )
        ),
        PortalUser(
            uid = "usr_dedi",
            displayName = "Dedi Hamzah",
            email = "dedi.fo@myliberty.sch.id",
            badgeToken = "MLB-4M8R-9N1C",
            assignments = listOf(
                RoleAssignment(UserRole.FRONT_OFFICE, Branch.KOTA_GORONTALO, null)
            )
        ),
        PortalUser(
            uid = "usr_hendra",
            displayName = "Hendra Podungge",
            email = "owner@myliberty.sch.id",
            badgeToken = "MLB-1A2Z-8W5E",
            assignments = listOf(
                RoleAssignment(UserRole.OWNER, Branch.KOTA_GORONTALO, null)
            )
        ),
        PortalUser(
            uid = "usr_budi",
            displayName = "Budianto Latif",
            email = "budi@myliberty.sch.id",
            badgeToken = "MLB-6T3V-5B2H",
            assignments = listOf(
                RoleAssignment(UserRole.JANITOR, Branch.KOTA_GORONTALO, null)
            )
        ),
        PortalUser(
            uid = "stu_nadia",
            displayName = "Nadia Yunus",
            email = "nadia.student@myliberty.sch.id",
            badgeToken = "MLB-9Q4L-3D7K",
            assignments = listOf(
                RoleAssignment(UserRole.STUDENT, Branch.KOTA_GORONTALO, Division.ENGLISH_COURSE)
            ),
            studentDivision = Division.ENGLISH_COURSE,
            ageGroup = AgeGroup.SOPHOMORE,
            academicLevel = AcademicLevel.MASTER
        ),
        PortalUser(
            uid = "stu_aisyah",
            displayName = "Aisyah Suleman",
            email = "aisyah.kids@myliberty.sch.id",
            badgeToken = "MLB-2P6X-4J9M",
            assignments = listOf(
                RoleAssignment(UserRole.STUDENT, Branch.KOTA_GORONTALO, Division.KIDS_DIVISION)
            ),
            studentDivision = Division.KIDS_DIVISION,
            ageGroup = AgeGroup.KINDERGARTEN_A,
            academicLevel = null
        )
    )

    fun timetables(): MutableList<TimetableEntry> = mutableListOf(
        TimetableEntry(
            id = "tt_1",
            branch = Branch.KOTA_GORONTALO,
            division = Division.KIDS_DIVISION,
            className = "Kindergarten A — Morning Circle",
            room = "Kids Room 1",
            instructorName = "Ms. Siti Rahim",
            dayOfWeek = "Mon",
            startTime = "08:00",
            endTime = "10:30",
            ageGroup = AgeGroup.KINDERGARTEN_A,
            enrolledStudentIds = listOf("stu_aisyah"),
            maxCapacity = 12,
            minQuorum = 4,
            status = ClassBatchStatus.IN_PROGRESS
        ),
        TimetableEntry(
            id = "tt_2",
            branch = Branch.KOTA_GORONTALO,
            division = Division.ENGLISH_COURSE,
            className = "English Course — Master (Sophomore)",
            room = "Room 201",
            instructorName = "Rina Suleman",
            dayOfWeek = "Mon",
            startTime = "14:00",
            endTime = "15:30",
            ageGroup = AgeGroup.SOPHOMORE,
            academicLevel = AcademicLevel.MASTER,
            enrolledStudentIds = listOf("stu_nadia"),
            maxCapacity = 15,
            minQuorum = 4,
            status = ClassBatchStatus.IN_PROGRESS
        ),
        TimetableEntry(
            id = "tt_3",
            branch = Branch.KOTA_GORONTALO,
            division = Division.TOEFL,
            className = "TOEFL Preparation — Grand Master",
            room = "Lab B",
            instructorName = "Rina Suleman",
            dayOfWeek = "Tue",
            startTime = "16:00",
            endTime = "17:30",
            ageGroup = AgeGroup.GENERAL,
            academicLevel = AcademicLevel.GRAND_MASTER
        ),
        TimetableEntry(
            id = "tt_4",
            branch = Branch.KOTA_GORONTALO,
            division = Division.ENGLISH_COURSE,
            className = "English Course — Warrior (Freshman)",
            room = "Room 104",
            instructorName = "Rina Suleman",
            dayOfWeek = "Wed",
            startTime = "14:00",
            endTime = "15:30",
            ageGroup = AgeGroup.FRESHMAN,
            academicLevel = AcademicLevel.WARRIOR
        ),
        TimetableEntry(
            id = "tt_5",
            branch = Branch.KOTA_GORONTALO,
            division = Division.PROFESSIONAL_SCHOOL,
            className = "Business Communication",
            room = "Hall 2",
            instructorName = "Mr. Fajar Noho",
            dayOfWeek = "Thu",
            startTime = "18:30",
            endTime = "20:00",
            ageGroup = AgeGroup.GENERAL
        ),
        TimetableEntry(
            id = "tt_6",
            branch = Branch.KOTA_GORONTALO,
            division = Division.ENGLISH_COURSE,
            className = "English Course — Master Speaking Club",
            room = "Room 201",
            instructorName = "Rina Suleman",
            dayOfWeek = "Fri",
            startTime = "14:00",
            endTime = "15:30",
            ageGroup = AgeGroup.SOPHOMORE,
            academicLevel = AcademicLevel.MASTER
        )
    )

    fun studentAttendance(today: String): MutableList<StudentAttendanceRecord> = mutableListOf(
        StudentAttendanceRecord(
            id = "att_1",
            studentUid = "stu_nadia",
            studentName = "Nadia Yunus",
            branch = Branch.KOTA_GORONTALO,
            className = "English Course — Master (Sophomore)",
            date = today,
            timeLabel = "13:52 WITA",
            status = AttendanceStatus.PRESENT,
            scope = CheckInScope.BRANCH_ARRIVAL,
            recordedBy = "Kota Gorontalo Front Office Kiosk"
        ),
        StudentAttendanceRecord(
            id = "att_2",
            studentUid = "stu_aisyah",
            studentName = "Aisyah Suleman",
            branch = Branch.KOTA_GORONTALO,
            className = "Kindergarten A — Morning Circle",
            date = today,
            timeLabel = "07:54 WITA",
            status = AttendanceStatus.PRESENT,
            scope = CheckInScope.CLASSROOM,
            recordedBy = "Kota Gorontalo Kids Kiosk"
        )
    )

    fun staffTimeLogs(today: String, yesterday: String): MutableList<StaffTimeLog> = mutableListOf(
        StaffTimeLog(
            id = "usr_rina_$today",
            staffUid = "usr_rina",
            staffName = "Rina Suleman",
            roleLabel = "Instructor · Operational Leader",
            branch = Branch.KOTA_GORONTALO,
            date = today,
            clockInTime = "07:48 WITA",
            clockOutTime = null,
            kioskDeviceId = "kiosk_kota_gorontalo_fo"
        ),
        StaffTimeLog(
            id = "usr_budi_$yesterday",
            staffUid = "usr_budi",
            staffName = "Budianto Latif",
            roleLabel = "Janitor",
            branch = Branch.KOTA_GORONTALO,
            date = yesterday,
            clockInTime = "06:30 WITA",
            clockOutTime = null,
            kioskDeviceId = "kiosk_kota_gorontalo_fo",
            note = "Forgot to scan out at end of shift"
        )
    )

    fun auditLogs(today: String): MutableList<AuditLogEntry> = mutableListOf(
        AuditLogEntry(
            id = "aud_1",
            timestampLabel = "$today 07:40 WITA",
            actorName = "Dedi Hamzah (Front Office)",
            action = "Guardian Link Verified",
            detail = "Linked Parent Rina Suleman -> Student Aisyah Suleman (Kindergarten A)",
            reason = "Verified family ID at Kota Gorontalo Front Office"
        )
    )

    fun excuseRequests(today: String): MutableList<ExcuseRequest> = mutableListOf(
        ExcuseRequest(
            id = "exc_sample_1",
            studentUid = "stu_aisyah",
            studentName = "Aisyah Suleman",
            parentUid = "usr_rina",
            parentName = "Rina Suleman",
            branch = Branch.KOTA_GORONTALO,
            date = today,
            reason = "Clinic visit for mild fever (Kindergarten A)",
            status = ExcuseStatus.PENDING,
            createdAtLabel = "$today 07:30 WITA"
        )
    )

    fun announcements(today: String): MutableList<BranchAnnouncement> = mutableListOf(
        BranchAnnouncement(
            id = "ann_pilot_welcome",
            title = "Kota Gorontalo Pilot Live",
            body = "Please scan your MyLiberty QR badge at the Front Office Kiosk when arriving and clocking out.",
            branchId = Branch.KOTA_GORONTALO.id,
            pinned = true,
            authorUid = "usr_owner",
            authorName = "Kifry Hulalata (Owner)",
            createdAtLabel = "$today 07:00 WITA"
        )
    )

    fun studentApplications(today: String): MutableList<StudentApplication> = mutableListOf(
        StudentApplication(
            id = "app_sample_1",
            studentName = "Rizky Pratama",
            studentEmail = "rizky.pratama@example.com",
            parentName = "Ibu Dewi Pratama",
            parentPhone = "081244556677",
            branch = Branch.KOTA_GORONTALO,
            division = Division.ENGLISH_COURSE,
            ageGroup = AgeGroup.FRESHMAN,
            academicLevel = AcademicLevel.WARRIOR,
            paymentPlan = PaymentPlan.MONTHLY,
            notes = "Walk-in inquiry at Front Desk · interested in afternoon English class",
            status = ApplicationStatus.PENDING,
            submittedByUid = "usr_front_office",
            submittedByName = "Dedi Hamzah (Front Office)",
            createdAtLabel = "$today 09:15 WITA"
        )
    )

    fun tuitionPayments(today: String): MutableList<TuitionPayment> = mutableListOf(
        TuitionPayment(
            id = "pay_sample_1",
            receiptNumber = "MLB-RCP-${today.take(7).replace("-", "")}-0001",
            studentUid = "stu_nadia",
            studentName = "Nadia Yunus",
            branch = Branch.KOTA_GORONTALO,
            division = Division.ENGLISH_COURSE,
            periodLabel = today.take(7),
            paymentPlan = PaymentPlan.MONTHLY,
            method = PaymentMethod.QRIS,
            amountDueIdr = 350_000L,
            amountPaidIdr = 350_000L,
            status = TuitionStatus.PAID,
            parentPhone = "081244550011",
            note = "Monthly English Master tuition",
            recordedByUid = "usr_dedi",
            recordedByName = "Dedi Hamzah (Front Office)",
            createdAtLabel = "$today 08:30 WITA"
        ),
        TuitionPayment(
            id = "pay_sample_2",
            receiptNumber = "MLB-RCP-${today.take(7).replace("-", "")}-0002",
            studentUid = "stu_aisyah",
            studentName = "Aisyah Suleman",
            branch = Branch.KOTA_GORONTALO,
            division = Division.KIDS_DIVISION,
            periodLabel = today.take(7),
            paymentPlan = PaymentPlan.MONTHLY,
            method = PaymentMethod.CASH,
            amountDueIdr = 400_000L,
            amountPaidIdr = 200_000L,
            status = TuitionStatus.PARTIAL,
            parentPhone = "081244550022",
            note = "First installment at Front Desk",
            recordedByUid = "usr_dedi",
            recordedByName = "Dedi Hamzah (Front Office)",
            createdAtLabel = "$today 09:05 WITA"
        )
    )

    fun progressReports(today: String): MutableList<StudentProgressReport> = mutableListOf(
        StudentProgressReport(
            id = "prg_sample_1",
            studentUid = "stu_nadia",
            studentName = "Nadia Yunus",
            branch = Branch.KOTA_GORONTALO,
            division = Division.ENGLISH_COURSE,
            academicLevel = AcademicLevel.MASTER,
            termLabel = "Term 4 · ${today.take(7)}",
            speakingScore = 84,
            listeningScore = 82,
            readingScore = 88,
            writingScore = 79,
            overallScore = 83,
            promotionReady = true,
            teacherNote = "Confident speaker in group debates and ready for Grand Master placement.",
            instructorUid = "usr_rina",
            instructorName = "Rina Suleman",
            createdAtLabel = "$today 10:15 WITA"
        ),
        StudentProgressReport(
            id = "prg_sample_2",
            studentUid = "stu_aisyah",
            studentName = "Aisyah Suleman",
            branch = Branch.KOTA_GORONTALO,
            division = Division.KIDS_DIVISION,
            academicLevel = null,
            termLabel = "Term 4 · ${today.take(7)}",
            speakingScore = 62,
            listeningScore = 66,
            readingScore = 58,
            writingScore = 60,
            overallScore = 62,
            promotionReady = false,
            teacherNote = "Shy during phonics reading circle — recommend 10-minute home flashcard practice with parents.",
            instructorUid = "usr_rina",
            instructorName = "Rina Suleman",
            createdAtLabel = "$today 10:30 WITA"
        )
    )

    fun staffTasks(today: String): MutableList<StaffTask> = mutableListOf(
        StaffTask(
            id = "tsk_pilot_1",
            branch = null,
            title = "Verify all student QR badges before Monday classes",
            details = "Confirm every active student has a working lanyard QR badge and reissue any damaged cards.",
            taskType = StaffTaskType.DIRECTIVE,
            priority = StaffTaskPriority.URGENT,
            isPinned = true,
            assigneeType = StaffTaskAssigneeType.ALL_STAFF,
            assigneeValue = "all",
            assigneeName = "All 6 Branches Staff",
            dueDateWita = today,
            completed = false,
            createdByUid = "usr_owner",
            createdByName = "Kifry Hulalata (Owner)",
            createdAtLabel = "$today 08:00 WITA",
            createdAtMillis = System.currentTimeMillis() - 3_600_000L
        ),
        StaffTask(
            id = "tsk_pilot_2",
            branch = Branch.KOTA_GORONTALO,
            title = "Follow up with pending afternoon English inquiries",
            details = "Send placement schedule options via WhatsApp to new walk-in parents before 17:00 WITA.",
            taskType = StaffTaskType.TASK,
            priority = StaffTaskPriority.HIGH,
            isPinned = false,
            assigneeType = StaffTaskAssigneeType.ROLE,
            assigneeValue = UserRole.FRONT_OFFICE.id,
            assigneeName = UserRole.FRONT_OFFICE.displayName,
            dueDateWita = today,
            completed = false,
            createdByUid = "usr_rina",
            createdByName = "Rina Suleman",
            createdAtLabel = "$today 08:30 WITA",
            createdAtMillis = System.currentTimeMillis() - 1_800_000L
        ),
        StaffTask(
            id = "tsk_pilot_3",
            branch = Branch.KOTA_GORONTALO,
            title = "Prepare speaking warmup cards for Master class",
            details = "Use Instructor AI Helper if needed to print 5-minute debate prompts.",
            taskType = StaffTaskType.TASK,
            priority = StaffTaskPriority.NORMAL,
            isPinned = false,
            assigneeType = StaffTaskAssigneeType.INDIVIDUAL,
            assigneeValue = "usr_rina",
            assigneeName = "Rina Suleman",
            dueDateWita = null,
            completed = false,
            createdByUid = "usr_owner",
            createdByName = "Kifry Hulalata (Owner)",
            createdAtLabel = "$today 09:00 WITA",
            createdAtMillis = System.currentTimeMillis() - 900_000L
        )
    )

    fun staffLeaveRequests(today: String): MutableList<StaffLeaveRequest> = mutableListOf(
        StaffLeaveRequest(
            id = "lv_pilot_1",
            staffUid = "usr_front_office",
            staffName = "Dedi Hamzah",
            roleLabel = "Front Office",
            branch = Branch.KOTA_GORONTALO,
            leaveType = StaffLeaveType.IZIN,
            startDateWita = today,
            endDateWita = today,
            dayPortion = StaffLeaveDayPortion.HALF_DAY_PM,
            reason = "Family clinic appointment after midday desk handover.",
            status = StaffLeaveStatus.PENDING,
            createdAtLabel = "$today 08:15 WITA",
            createdAtMillis = System.currentTimeMillis() - 2_400_000L
        ),
        StaffLeaveRequest(
            id = "lv_pilot_2",
            staffUid = "usr_budi",
            staffName = "Budianto Latif",
            roleLabel = "Janitor",
            branch = Branch.KOTA_GORONTALO,
            leaveType = StaffLeaveType.SAKIT,
            startDateWita = today,
            endDateWita = today,
            dayPortion = StaffLeaveDayPortion.FULL_DAY,
            reason = "Fever rest (doctor note shared at Front Office).",
            status = StaffLeaveStatus.APPROVED,
            reviewedByUid = "usr_owner",
            reviewedByName = "Kifry Hulalata (Owner)",
            reviewNote = "Approved — get well soon.",
            createdAtLabel = "$today 07:10 WITA",
            createdAtMillis = System.currentTimeMillis() - 5_000_000L
        )
    )

    fun dailyCashCloses(yesterday: String): MutableList<DailyCashClose> = mutableListOf(
        DailyCashClose(
            id = "${Branch.KOTA_GORONTALO.id}_$yesterday",
            branch = Branch.KOTA_GORONTALO,
            dateWita = yesterday,
            expectedCashIdr = 750_000L,
            countedCashIdr = 750_000L,
            varianceIdr = 0L,
            cashReceiptCount = 2,
            hasDiscrepancy = false,
            note = "Drawer matched all cash receipts cleanly.",
            status = CashCloseStatus.VERIFIED,
            submittedByUid = "usr_front_office",
            submittedByName = "Dedi Hamzah",
            verifiedByUid = "usr_owner",
            verifiedByName = "Kifry Hulalata (Owner)",
            verifyNote = "Verified against daily tuition log.",
            createdAtLabel = "$yesterday 17:15 WITA"
        )
    )

    fun teachingMaterials(today: String): MutableList<TeachingMaterial> = mutableListOf(
        TeachingMaterial(
            id = "mat_pilot_1",
            title = "Warrior Speaking Unit 1 — Everyday Introductions",
            description = "Official Google Slides deck with conversation prompts and pronunciation guide.",
            url = "https://docs.google.com/presentation/d/myliberty-warrior-unit-1",
            materialType = MaterialType.SLIDES,
            division = Division.ENGLISH_COURSE,
            academicLevel = AcademicLevel.WARRIOR,
            branch = null,
            audience = MaterialAudience.STUDENTS_AND_PARENTS,
            createdByUid = "usr_owner",
            createdByName = "Kifry Hulalata (Owner)",
            createdAtLabel = "$today 08:00 WITA",
            createdAtMillis = System.currentTimeMillis() - 4_000_000L
        ),
        TeachingMaterial(
            id = "mat_pilot_2",
            title = "Master Debate Rubric & Teacher Answer Key",
            description = "Instructor-only grading rubric and sample model answers for Master classes.",
            url = "https://drive.google.com/file/d/myliberty-master-rubric",
            materialType = MaterialType.PDF_DOC,
            division = Division.ENGLISH_COURSE,
            academicLevel = AcademicLevel.MASTER,
            branch = null,
            audience = MaterialAudience.INSTRUCTORS_ONLY,
            createdByUid = "usr_rina",
            createdByName = "Rina Suleman",
            createdAtLabel = "$today 08:30 WITA",
            createdAtMillis = System.currentTimeMillis() - 2_000_000L
        ),
        TeachingMaterial(
            id = "mat_pilot_3",
            title = "Kids Phonics Song & Flashcard Practice",
            description = "5-minute home practice video parents can play with Kindergarten A & B learners.",
            url = "https://www.youtube.com/watch?v=myliberty-kids-phonics",
            materialType = MaterialType.VIDEO,
            division = Division.KIDS_DIVISION,
            academicLevel = null,
            branch = Branch.KOTA_GORONTALO,
            audience = MaterialAudience.STUDENTS_AND_PARENTS,
            createdByUid = "usr_rina",
            createdByName = "Rina Suleman",
            createdAtLabel = "$today 09:00 WITA",
            createdAtMillis = System.currentTimeMillis() - 1_000_000L
        )
    )

    fun branchEvents(today: String): MutableList<BranchEvent> = mutableListOf(
        BranchEvent(
            id = "evt_pilot_1",
            title = "Gorontalo English Placement Test Day",
            description = "Open walk-in speaking & reading placement test for new students across all 6 branches.",
            eventType = BranchEventType.PLACEMENT_TEST,
            branch = null,
            startDateWita = today,
            endDateWita = today,
            classesSuspended = false,
            audience = BranchEventAudience.ALL_USERS,
            createdByUid = "usr_owner",
            createdByName = "Kifry Hulalata (Owner)",
            createdAtLabel = "$today 07:30 WITA",
            createdAtMillis = System.currentTimeMillis() - 3_000_000L
        ),
        BranchEvent(
            id = "evt_pilot_2",
            title = "Monthly Branch Alignment Meeting",
            description = "Internal review of enrollment quorum, attendance punctuality, and term progress reports.",
            eventType = BranchEventType.MEETING,
            branch = Branch.KOTA_GORONTALO,
            startDateWita = today,
            endDateWita = today,
            classesSuspended = false,
            audience = BranchEventAudience.STAFF_ONLY,
            createdByUid = "usr_rina",
            createdByName = "Rina Suleman",
            createdAtLabel = "$today 08:10 WITA",
            createdAtMillis = System.currentTimeMillis() - 1_500_000L
        )
    )
}
