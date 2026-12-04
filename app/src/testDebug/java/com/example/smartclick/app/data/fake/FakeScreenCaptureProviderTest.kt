package com.example.smartclick.app.data.fake

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.util.zip.CRC32
import java.util.zip.InflaterInputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.example.smartclick.app.domain.connection.ScreenCaptureResult

class FakeScreenCaptureProviderTest {
    @Test
    fun `capture returns a valid PNG image`() = runBlocking {
        val provider = FakeScreenCaptureProvider()
        provider.setBlackImage(false)
        val result = provider.capture() as ScreenCaptureResult.Success
        assertEquals("image/png", result.mimeType)
        val png = decodePng(result.bytes)
        assertEquals(320, png.width)
        assertEquals(180, png.height)
        assertTrue(png.pixels.indices.any { png.pixels[it] != png.pixels.last() })
    }

    @Test
    fun `black mode creates an all black PNG`() = runBlocking {
        val provider = FakeScreenCaptureProvider()
        provider.setBlackImage(true)
        val result = provider.capture() as ScreenCaptureResult.Success
        val png = decodePng(result.bytes)
        assertEquals(320, png.width)
        assertEquals(180, png.height)
        assertTrue(png.pixels.all { it == 0.toByte() })
    }

    private data class DecodedPng(val width: Int, val height: Int, val pixels: ByteArray)

    private fun decodePng(bytes: ByteArray): DecodedPng {
        val input = DataInputStream(ByteArrayInputStream(bytes))
        val signature = ByteArray(8).also(input::readFully)
        assertTrue(signature.contentEquals(byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26, 10)))
        var width = 0
        var height = 0
        val imageData = ByteArrayOutputStream()
        var ended = false
        while (!ended) {
            val size = input.readInt()
            val type = ByteArray(4).also(input::readFully)
            val data = ByteArray(size).also(input::readFully)
            val expectedCrc = input.readInt().toLong() and 0xffffffffL
            val crc = CRC32().apply { update(type); update(data) }.value
            assertEquals(String(type, Charsets.US_ASCII), expectedCrc, crc)
            when (String(type, Charsets.US_ASCII)) {
                "IHDR" -> {
                    val header = DataInputStream(ByteArrayInputStream(data))
                    width = header.readInt()
                    height = header.readInt()
                    assertEquals(8, header.readUnsignedByte())
                    assertEquals(2, header.readUnsignedByte())
                }
                "IDAT" -> imageData.write(data)
                "IEND" -> ended = true
            }
        }
        val decoded = InflaterInputStream(ByteArrayInputStream(imageData.toByteArray())).use { it.readBytes() }
        val pixels = ByteArray(width * height * 3)
        for (y in 0 until height) {
            val rowStart = y * (width * 3 + 1)
            assertEquals(0, decoded[rowStart].toInt()) // filter None
            decoded.copyInto(pixels, y * width * 3, rowStart + 1, rowStart + width * 3 + 1)
        }
        return DecodedPng(width, height, pixels)
    }
}
