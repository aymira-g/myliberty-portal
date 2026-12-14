package com.myliberty.portal.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import com.myliberty.portal.R
import com.myliberty.portal.model.TuitionPayment
import com.myliberty.portal.model.TuitionStatus
import java.io.File
import java.io.FileOutputStream

/**
 * Pure on-device ($0 Spark Plan) branded Official Digital Receipt PNG renderer.
 * Draws the official MyLiberty school logo, receipt number, itemized payment details,
 * and PAID/PARTIAL/DUE seal into `cacheDir/exports/` for 1-tap WhatsApp / Print sharing.
 */
object ReceiptCardImageExporter {

    fun renderReceiptPngUri(context: Context, payment: TuitionPayment): Result<Uri> = runCatching {
        val width = 1080
        val height = 1360
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val navy = Color.parseColor("#12355B")
        val gold = Color.parseColor("#D99B26")
        val slateText = Color.parseColor("#1E293B")
        val mutedText = Color.parseColor("#64748B")
        val dividerColor = Color.parseColor("#E2E8F0")
        val bgColor = Color.parseColor("#F8FAFC")

        // Background + outer white receipt card
        canvas.drawColor(bgColor)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dividerColor
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        val cardRect = RectF(44f, 44f, width - 44f, height - 44f)
        canvas.drawRoundRect(cardRect, 36f, 36f, cardPaint)
        canvas.drawRoundRect(cardRect, 36f, 36f, cardBorder)

        // Top Navy Header Bar
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = navy }
        val headerRect = RectF(44f, 44f, width - 44f, 260f)
        canvas.drawRoundRect(headerRect, 36f, 36f, headerPaint)
        canvas.drawRect(44f, 200f, width - 44f, 260f, headerPaint)

        // Gold accent stripe
        val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold }
        canvas.drawRect(44f, 260f, width - 44f, 272f, goldPaint)

        // School Logo
        runCatching {
            val logo = BitmapFactory.decodeResource(context.resources, R.drawable.school_logo)
            if (logo != null) {
                val logoBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
                canvas.drawRoundRect(RectF(86f, 84f, 214f, 212f), 22f, 22f, logoBg)
                val dest = RectF(94f, 92f, 206f, 204f)
                canvas.drawBitmap(logo, null, dest, Paint(Paint.FILTER_BITMAP_FLAG))
                logo.recycle()
            }
        }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        canvas.drawText("MY LIBERTY", 242f, 146f, titlePaint)
        canvas.drawText("International English School · Gorontalo", 242f, 188f, subTitlePaint)

        // Status Pill + Receipt Number row
        val (pillBgColor, pillFgColor) = when (payment.status) {
            TuitionStatus.PAID -> Color.parseColor("#D1FAE5") to Color.parseColor("#065F46")
            TuitionStatus.PARTIAL -> Color.parseColor("#FEF3C7") to Color.parseColor("#92400E")
            TuitionStatus.DUE -> Color.parseColor("#FFE4E6") to Color.parseColor("#9F1239")
        }
        val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pillBgColor }
        val pillText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pillFgColor
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val sealLabel = "OFFICIAL RECEIPT · ${payment.status.label.uppercase()}"
        val pillW = pillText.measureText(sealLabel) + 52f
        canvas.drawRoundRect(RectF(86f, 312f, 86f + pillW, 376f), 32f, 32f, pillBg)
        canvas.drawText(sealLabel, 112f, 354f, pillText)

        val receiptNoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedText
            textSize = 28f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.MONOSPACE
        }
        canvas.drawText(payment.receiptNumber, width - 86f, 354f, receiptNoPaint)

        // Itemized rows
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedText
            textSize = 30f
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateText
            textSize = 32f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dividerColor
            strokeWidth = 2f
        }

        val remaining = (payment.amountDueIdr - payment.amountPaidIdr).coerceAtLeast(0L)
        val rows = listOf(
            "Student Name" to payment.studentName,
            "Campus Branch" to payment.branch.displayName,
            "Division" to payment.division.displayName,
            "Payment Plan" to payment.paymentPlan.label,
            "Billing Period" to payment.periodLabel,
            "Payment Method" to payment.method.label,
            "Amount Due" to TuitionReceiptFormatter.formatIdr(payment.amountDueIdr),
            "Amount Paid" to TuitionReceiptFormatter.formatIdr(payment.amountPaidIdr),
            "Remaining Balance" to TuitionReceiptFormatter.formatIdr(remaining),
            "Recorded By" to payment.recordedByName,
            "Issued At" to payment.createdAtLabel
        )

        var y = 446f
        rows.forEachIndexed { idx, (k, v) ->
            canvas.drawText(k, 86f, y, labelPaint)
            val safeValue = if (v.length > 34) v.take(33) + "…" else v
            canvas.drawText(safeValue, width - 86f, y, valuePaint)
            if (idx < rows.lastIndex) {
                canvas.drawLine(86f, y + 22f, width - 86f, y + 22f, linePaint)
            }
            y += 66f
        }

        // Footer note
        if (payment.note.isNotBlank()) {
            val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedText
                textSize = 26f
            }
            val safeNote = "Note: ${payment.note}".take(72)
            canvas.drawText(safeNote, 86f, y + 20f, notePaint)
        }

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedText
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            "Thank you for trusting MyLiberty International English School.",
            width / 2f,
            height - 96f,
            footerPaint
        )

        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeFileId = payment.receiptNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val outFile = File(exportsDir, "receipt_$safeFileId.png")
        FileOutputStream(outFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        bmp.recycle()

        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }
}
