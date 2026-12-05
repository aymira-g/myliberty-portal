package com.myliberty.portal.qr

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

/**
 * Generates a real, scannable QR code completely offline & free using ZXing.
 * Used for both the in-app Digital ID backup and the Printable Physical ID Badge exporter.
 */
object QrCodeGenerator {
    fun generateBadgeBitmap(badgeToken: String, sizePx: Int = 512): Bitmap {
        val hints = mapOf(
            EncodeHintType.MARGIN to 1
        )
        val bitMatrix = QRCodeWriter().encode(
            badgeToken,
            BarcodeFormat.QR_CODE,
            sizePx,
            sizePx,
            hints
        )
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        for (x in 0 until sizePx) {
            for (y in 0 until sizePx) {
                bitmap.setPixel(x, y, if (bitMatrix[x, y]) Color.BLACK else Color.WHITE)
            }
        }
        return bitmap
    }

    fun generateBadgeQr(badgeToken: String, sizePx: Int = 512): ImageBitmap {
        return generateBadgeBitmap(badgeToken, sizePx).asImageBitmap()
    }
}
