package com.example.smartclick.app.features.cast

import org.junit.Assert.assertEquals
import org.junit.Test

class CastPermissionHelperTest {

    @Test
    fun `evaluate permission unrequested is DENIED across APIs`() {
        assertEquals(MediaPermissionState.DENIED, CastPermissionHelper.evaluate(34, emptyMap(), emptyMap(), false))
        assertEquals(MediaPermissionState.DENIED, CastPermissionHelper.evaluate(33, emptyMap(), emptyMap(), false))
        assertEquals(MediaPermissionState.DENIED, CastPermissionHelper.evaluate(32, emptyMap(), emptyMap(), false))
    }

    @Test
    fun `evaluate permission SDK 34 combinations`() {
        // FULL
        val fullGrants = mapOf(
            CastPermissionHelper.permissionReadMediaImages to true,
            CastPermissionHelper.permissionReadMediaVideo to true
        )
        assertEquals(MediaPermissionState.FULL, CastPermissionHelper.evaluate(34, fullGrants, emptyMap(), true))

        // PARTIAL
        val partialGrants = mapOf(
            CastPermissionHelper.permissionReadMediaImages to false,
            CastPermissionHelper.permissionReadMediaVideo to false,
            CastPermissionHelper.permissionReadMediaVisualUserSelected to true
        )
        assertEquals(MediaPermissionState.PARTIAL, CastPermissionHelper.evaluate(34, partialGrants, emptyMap(), true))

        // DENIED first time (rationale true)
        val deniedGrants = emptyMap<String, Boolean>()
        val rationaleTrue = mapOf(CastPermissionHelper.permissionReadMediaImages to true)
        assertEquals(MediaPermissionState.DENIED, CastPermissionHelper.evaluate(34, deniedGrants, rationaleTrue, true))

        // DENIED_PERMANENT (rationale false after request)
        val rationaleFalse = mapOf(CastPermissionHelper.permissionReadMediaImages to false)
        assertEquals(MediaPermissionState.DENIED_PERMANENT, CastPermissionHelper.evaluate(34, deniedGrants, rationaleFalse, true))
    }

    @Test
    fun `evaluate permission SDK 33 combinations`() {
        val fullGrants = mapOf(
            CastPermissionHelper.permissionReadMediaImages to true,
            CastPermissionHelper.permissionReadMediaVideo to true
        )
        assertEquals(MediaPermissionState.FULL, CastPermissionHelper.evaluate(33, fullGrants, emptyMap(), true))

        val deniedGrants = emptyMap<String, Boolean>()
        val rationaleTrue = mapOf(CastPermissionHelper.permissionReadMediaImages to true)
        assertEquals(MediaPermissionState.DENIED, CastPermissionHelper.evaluate(33, deniedGrants, rationaleTrue, true))

        val rationaleFalse = mapOf(CastPermissionHelper.permissionReadMediaImages to false)
        assertEquals(MediaPermissionState.DENIED_PERMANENT, CastPermissionHelper.evaluate(33, deniedGrants, rationaleFalse, true))
    }

    @Test
    fun `evaluate permission SDK 32 and below combinations`() {
        val fullGrants = mapOf(CastPermissionHelper.aospReadExternalStorage to true)
        assertEquals(MediaPermissionState.FULL, CastPermissionHelper.evaluate(32, fullGrants, emptyMap(), true))

        val deniedGrants = emptyMap<String, Boolean>()
        val rationaleTrue = mapOf(CastPermissionHelper.aospReadExternalStorage to true)
        assertEquals(MediaPermissionState.DENIED, CastPermissionHelper.evaluate(32, deniedGrants, rationaleTrue, true))

        val rationaleFalse = mapOf(CastPermissionHelper.aospReadExternalStorage to false)
        assertEquals(MediaPermissionState.DENIED_PERMANENT, CastPermissionHelper.evaluate(32, deniedGrants, rationaleFalse, true))
    }
}
