package com.myliberty.portal.qr

import android.media.AudioManager
import android.media.ToneGenerator

/**
 * Built-in Android tone feedback for Front Office Kiosk scanning ($0, zero audio asset files).
 * Safely wrapped in runCatching so muted or audio-restricted devices never crash.
 */
object KioskFeedbackTone {

    fun playSuccess() {
        playTone(ToneGenerator.TONE_PROP_ACK, 150)
    }

    fun playDuplicate() {
        playTone(ToneGenerator.TONE_PROP_BEEP, 90)
    }

    fun playError() {
        playTone(ToneGenerator.TONE_PROP_NACK, 260)
    }

    private fun playTone(toneType: Int, durationMs: Int) {
        runCatching {
            val generator = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90)
            generator.startTone(toneType, durationMs)
            // Release safely after tone completes via lightweight daemon thread
            Thread {
                runCatching {
                    Thread.sleep(durationMs + 80L)
                    generator.release()
                }
            }.apply { isDaemon = true }.start()
        }
    }
}
