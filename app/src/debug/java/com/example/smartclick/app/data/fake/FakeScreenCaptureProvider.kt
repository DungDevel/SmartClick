package com.example.smartclick.app.data.fake

import com.example.smartclick.BuildConfig
import com.example.smartclick.app.domain.connection.DebugScreenCaptureOverride
import com.example.smartclick.app.domain.connection.ScreenCaptureProvider
import com.example.smartclick.app.domain.connection.ScreenCaptureResult
import com.example.smartclick.app.domain.connection.ScreenCaptureSupport
import java.io.ByteArrayOutputStream
import java.util.Date
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.zip.DeflaterOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeScreenCaptureProvider @Inject constructor() : ScreenCaptureProvider, DebugScreenCaptureOverride {
    @Volatile
    private var black = false

    override val enabled: Boolean get() = BuildConfig.DEBUG_FAKE_SCREENSHOT
    override val blackImage: Boolean get() = black
    override fun setBlackImage(enabled: Boolean) { black = enabled }
    override fun providerOrNull(): ScreenCaptureProvider? = if (enabled) this else null
    override fun support() = ScreenCaptureSupport.SUPPORTED

    override suspend fun capture(): ScreenCaptureResult = try {
        val timestamp = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        ScreenCaptureResult.Success(FakePng.create(blackImage, timestamp), "image/png")
    } catch (_: Exception) {
        ScreenCaptureResult.Failure(com.example.smartclick.app.domain.connection.ScreenCaptureFailure.ERROR)
    }
}

/** Tiny PNG encoder and 5x7 bitmap font, deliberately free of Android APIs for JVM tests. */
internal object FakePng {
    private const val WIDTH = 320
    private const val HEIGHT = 180
    private val digits = mapOf(
        '0' to listOf("11111", "10001", "10011", "10101", "11001", "10001", "11111"),
        '1' to listOf("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
        '2' to listOf("11110", "00001", "00001", "01110", "10000", "10000", "11111"),
        '3' to listOf("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
        '4' to listOf("10010", "10010", "10010", "11111", "00010", "00010", "00010"),
        '5' to listOf("11111", "10000", "10000", "11110", "00001", "00001", "11110"),
        '6' to listOf("01111", "10000", "10000", "11110", "10001", "10001", "01110"),
        '7' to listOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
        '8' to listOf("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
        '9' to listOf("01110", "10001", "10001", "01111", "00001", "00001", "11110"),
        ':' to listOf("00000", "00100", "00100", "00000", "00100", "00100", "00000"),
        '-' to listOf("00000", "00000", "00000", "11111", "00000", "00000", "00000")
    )

    fun create(black: Boolean, timestamp: String): ByteArray {
        val rows = ByteArrayOutputStream(HEIGHT * (WIDTH * 3 + 1))
        val timeText = timestamp.take(24)
        for (y in 0 until HEIGHT) {
            rows.write(0) // PNG filter: None
            for (x in 0 until WIDTH) {
                val onText = textPixel(x, y, timeText)
                if (black) {
                    rows.write(0); rows.write(0); rows.write(0)
                } else if (onText) {
                    rows.write(255); rows.write(255); rows.write(255)
                } else {
                    rows.write((x * 255 / (WIDTH - 1)))
                    rows.write((y * 255 / (HEIGHT - 1)))
                    rows.write(((x + y) * 255 / (WIDTH + HEIGHT - 2)))
                }
            }
        }
        val compressed = ByteArrayOutputStream().also { out -> DeflaterOutputStream(out).use { it.write(rows.toByteArray()) } }.toByteArray()
        return ByteArrayOutputStream().apply {
            write(byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26, 10))
            chunk("IHDR", byteArrayOf(0, 0, 1, 64, 0, 0, 0, (-76).toByte(), 8, 2, 0, 0, 0))
            chunk("IDAT", compressed)
            chunk("IEND", byteArrayOf())
        }.toByteArray()
    }

    private fun textPixel(x: Int, y: Int, text: String): Boolean {
        val scale = 2
        val charWidth = 6 * scale
        val startX = (WIDTH - text.length * charWidth) / 2
        val startY = (HEIGHT - 7 * scale) / 2
        val cx = (x - startX) / charWidth
        if (x < startX || cx !in text.indices || y !in startY until startY + 7 * scale) return false
        val glyph = digits[text[cx]] ?: return false
        val gx = ((x - startX) % charWidth) / scale
        val gy = (y - startY) / scale
        return gx < 5 && glyph[gy][gx] == '1'
    }

    private fun ByteArrayOutputStream.chunk(type: String, data: ByteArray) {
        write(intBytes(data.size))
        val typeBytes = type.toByteArray(Charsets.US_ASCII)
        write(typeBytes); write(data)
        val crc = java.util.zip.CRC32().apply { update(typeBytes); update(data) }.value
        write(intBytes(crc.toInt()))
    }

    private fun intBytes(value: Int) = byteArrayOf((value ushr 24).toByte(), (value ushr 16).toByte(), (value ushr 8).toByte(), value.toByte())
}
