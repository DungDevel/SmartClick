package com.example.smartclick.app.tvconnection.adb

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PngValidatorTest {
    @Test fun acceptsPngWithSignatureAndIend() {
        val bytes = byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0, 0, 0, 0, 0x49, 0x45, 0x4e, 0x44, 0, 0, 0, 0)
        assertTrue(PngValidator.isValidPng(bytes))
    }

    @Test fun rejectsMissingSignatureOrIend() {
        assertFalse(PngValidator.isValidPng(byteArrayOf(1, 2, 3)))
        val bytes = byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0, 0, 0, 0, 0x49, 0x45, 0x4e, 0x44)
        assertFalse(PngValidator.isValidPng(bytes))
    }

    @Test fun rejectsTrailingBytesAfterIend() {
        val bytes = byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0, 0, 0, 0, 0x49, 0x45, 0x4e, 0x44, 0, 0, 0, 0, 1)
        assertFalse(PngValidator.isValidPng(bytes))
    }

    @Test fun rejectsChunkLengthThatRunsPastInput() {
        val bytes = byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0, 0, 0, 10, 0x49, 0x44, 0x41, 0x54)
        assertFalse(PngValidator.isValidPng(bytes))
    }
}
