package com.myliberty.portal.qr

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.myliberty.portal.R
import com.myliberty.portal.model.PortalUser
import java.io.File
import java.io.FileOutputStream

/**
 * Renders a crisp, print-ready Liberty Navy & Warm Gold lanyard ID badge PNG
 * completely on-device ($0 cost) and opens Android's Share / Print sheet.
 */
object BadgeCardExporter {

    private const val CARD_WIDTH = 720
    private const val CARD_HEIGHT = 1120

    fun buildSafeBadgeFilename(user: PortalUser): String {
        val cleanName = user.displayName
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { user.uid }
        return "myliberty_badge_${cleanName}.png"
    }

    fun renderPrintableBadgeBitmap(user: PortalUser, sealBitmap: Bitmap? = null): Bitmap {
        val bitmap = Bitmap.createBitmap(CARD_WIDTH, CARD_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val navy = Color.parseColor("#1A3A8F")
        val darkWhite = Color.parseColor("#E0E7FF")
        val lightBg = Color.parseColor("#F8FAFC")
        val darkText = Color.parseColor("#1E293B")
        val mutedText = Color.parseColor("#475569")

        // Background canvas
        canvas.drawColor(lightBg)

        // Outer card border
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        canvas.drawRoundRect(RectF(12f, 12f, CARD_WIDTH - 12f, CARD_HEIGHT - 12f), 36f, 36f, borderPaint)

        // Liberty Navy top header block
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = navy }
        canvas.drawRoundRect(RectF(12f, 12f, CARD_WIDTH - 12f, 290f), 36f, 36f, headerPaint)
        canvas.drawRect(12f, 220f, CARD_WIDTH - 12f, 290f, headerPaint)

        // Dark White accent strip
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = darkWhite }
        canvas.drawRect(12f, 290f, CARD_WIDTH - 12f, 304f, accentPaint)

        // Lanyard slot guide at top center
        val slotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = lightBg }
        canvas.drawRoundRect(RectF(300f, 36f, 420f, 54f), 10f, 10f, slotPaint)

        // Official circular MyLiberty school seal in header (with Dark White rim)
        val headerTextCenterX = if (sealBitmap != null) 416f else CARD_WIDTH / 2f
        if (sealBitmap != null) {
            val sealRect = RectF(48f, 82f, 168f, 202f)
            val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = darkWhite
                style = Paint.Style.STROKE
                strokeWidth = 5f
            }
            canvas.drawBitmap(sealBitmap, null, sealRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.drawOval(sealRect, rimPaint)
        }

        // Header Text
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkWhite
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("MYLIBERTY SCHOOL", headerTextCenterX, 118f, titlePaint)

        val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("OFFICIAL ID BADGE", headerTextCenterX, 156f, subHeaderPaint)

        val branchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D6E4F5")
            textSize = 22f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("${user.primaryBranch.displayName} Branch", headerTextCenterX, 198f, branchPaint)

        // Role pill inside header
        val roleLabel = user.assignments.joinToString(" · ") { it.role.displayName }.take(38)
        val rolePillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#244E7C")
        }
        canvas.drawRoundRect(RectF(90f, 220f, CARD_WIDTH - 90f, 268f), 24f, 24f, rolePillPaint)
        val roleTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(roleLabel, CARD_WIDTH / 2f, 252f, roleTextPaint)

        // Person Full Name
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkText
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(user.displayName.take(26), CARD_WIDTH / 2f, 382f, namePaint)

        // Division / Age Group / Academic Level line (for students) or Email (for staff)
        val detailLine = if (user.studentDivision != null) {
            buildString {
                append(user.studentDivision.displayName)
                user.ageGroup?.let { append(" · ${it.displayName}") }
                user.academicLevel?.let { append(" · ${it.displayName}") }
            }
        } else {
            user.email
        }
        val detailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(detailLine.take(44), CARD_WIDTH / 2f, 428f, detailPaint)

        // White QR Card Container
        val qrBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRoundRect(RectF(120f, 470f, CARD_WIDTH - 120f, 950f), 28f, 28f, qrBoxPaint)
        canvas.drawRoundRect(RectF(120f, 470f, CARD_WIDTH - 120f, 950f), 28f, 28f, borderPaint)

        // Real Scannable QR Bitmap
        val qrSize = 420
        val qrBitmap = QrCodeGenerator.generateBadgeBitmap(user.badgeToken, qrSize)
        canvas.drawBitmap(qrBitmap, (CARD_WIDTH - qrSize) / 2f, 500f, null)

        // Badge Token Code
        val tokenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkText
            textSize = 34f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(user.badgeToken, CARD_WIDTH / 2f, 1015f, tokenPaint)

        // Footer instruction
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedText
            textSize = 20f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Flash this QR at the Branch Kiosk for Check-In", CARD_WIDTH / 2f, 1066f, footerPaint)

        return bitmap
    }

    fun sharePrintableBadge(context: Context, user: PortalUser): Result<File> = runCatching {
        val badgesDir = File(context.cacheDir, "badges").apply { mkdirs() }
        val outFile = File(badgesDir, buildSafeBadgeFilename(user))
        val sealBitmap = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.myliberty_seal)
        }.getOrNull()
        val bitmap = renderPrintableBadgeBitmap(user, sealBitmap)
        FileOutputStream(outFile).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
        bitmap.recycle()
        sealBitmap?.recycle()

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "MyLiberty ID Badge - ${user.displayName}")
            putExtra(
                Intent.EXTRA_TEXT,
                "Printable MyLiberty ID Badge for ${user.displayName} (${user.badgeToken})."
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share or Print MyLiberty Badge").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        outFile
    }
}
