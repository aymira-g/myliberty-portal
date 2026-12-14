package com.myliberty.portal.export

import com.myliberty.portal.model.PortalUser
import com.myliberty.portal.model.TuitionPayment
import com.myliberty.portal.model.TuitionStatus
import java.text.NumberFormat
import java.util.Locale

enum class StudentTuitionHealth(val label: String) {
    PAID("Paid"),
    PARTIAL("Partial"),
    DUE("Due"),
    NO_RECORD("No Record")
}

/**
 * Formats Indonesian Rupiah (IDR), official WhatsApp digital receipts,
 * and formula-safe Finance CSV exports completely on-device ($0 Spark Plan).
 */
object TuitionReceiptFormatter {

    fun formatIdr(amount: Long): String {
        val formatter = NumberFormat.getIntegerInstance(Locale.forLanguageTag("id-ID"))
        return "Rp ${formatter.format(amount)}"
    }

    fun normalizeWhatsAppNumber(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.startsWith("0") -> "62" + digits.drop(1)
            digits.startsWith("62") -> digits
            digits.startsWith("8") -> "62$digits"
            else -> digits
        }
    }

    fun buildWhatsAppReceiptMessage(payment: TuitionPayment): String {
        val remaining = (payment.amountDueIdr - payment.amountPaidIdr).coerceAtLeast(0L)
        val lines = buildList {
            add("*MY LIBERTY INTERNATIONAL ENGLISH SCHOOL*")
            add("*Official Payment Receipt*")
            add("---------------------------------------")
            add("*Receipt No:* ${payment.receiptNumber}")
            add("*Student Name:* ${payment.studentName}")
            add("*Branch:* ${payment.branch.displayName}")
            add("*Division:* ${payment.division.displayName}")
            add("*Payment Plan:* ${payment.paymentPlan.label}")
            add("*Billing Period:* ${payment.periodLabel}")
            add("*Payment Method:* ${payment.method.label}")
            add("*Amount Paid:* ${formatIdr(payment.amountPaidIdr)}")
            if (remaining > 0L) {
                add("*Remaining Balance:* ${formatIdr(remaining)}")
            }
            add("*Status:* ${payment.status.label}")
            add("*Date:* ${payment.createdAtLabel}")
            if (payment.note.isNotBlank()) {
                add("*Note:* ${payment.note}")
            }
            add("---------------------------------------")
            add("Thank you for your payment! This is an official electronic receipt issued by MY LIBERTY.")
        }
        return lines.joinToString("\n")
    }

    fun buildTuitionPaymentsCsv(payments: List<TuitionPayment>): String {
        val header = listOf(
            "Receipt No",
            "Date (WITA)",
            "Branch",
            "Student Name",
            "Division",
            "Period",
            "Payment Plan",
            "Method",
            "Amount Due (IDR)",
            "Amount Paid (IDR)",
            "Status",
            "Recorded By",
            "Note"
        ).joinToString(",") { AttendanceCsvExporter.escapeCsvCell(it) }

        val rows = payments.map { p ->
            listOf(
                p.receiptNumber,
                p.createdAtLabel,
                p.branch.displayName,
                p.studentName,
                p.division.displayName,
                p.periodLabel,
                p.paymentPlan.label,
                p.method.label,
                p.amountDueIdr.toString(),
                p.amountPaidIdr.toString(),
                p.status.label,
                p.recordedByName,
                p.note
            ).joinToString(",") { AttendanceCsvExporter.escapeCsvCell(it) }
        }
        return (listOf(header) + rows).joinToString("\n")
    }

    /**
     * Evaluates a student's latest tuition status across loaded receipts (supporting claimed UIDs).
     * Assumes [payments] is ordered newest-first as returned by Repository / Firestore sync.
     */
    fun evaluateStudentTuitionHealth(
        student: PortalUser,
        payments: List<TuitionPayment>
    ): StudentTuitionHealth {
        val latest = payments.firstOrNull { student.matchesUid(it.studentUid) }
            ?: return StudentTuitionHealth.NO_RECORD
        return when (latest.status) {
            TuitionStatus.PAID -> StudentTuitionHealth.PAID
            TuitionStatus.PARTIAL -> StudentTuitionHealth.PARTIAL
            TuitionStatus.DUE -> StudentTuitionHealth.DUE
        }
    }
}
