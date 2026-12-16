package com.example.smartclick.app.features.cast

import org.junit.Assert.assertEquals
import org.junit.Test

class CastPermissionHelperTest {

    @Test
    fun `evaluate permission state for SDK 34 FULL`() {
        val grantResults = mapOf(
            CastPermissionHelper.permissionReadMediaImages to true,
            CastPermissionHelper.permissionReadMediaVideo to true,
            CastPermissionHelper.permissionReadMediaVisualUserSelected to false
        )
        val state = CastPermissionHelper.evaluate(34, grantResults, emptyMap())
        assertEquals(MediaPermissionState.FULL, state)
    }

    @Test
    fun `evaluate permission state for SDK 34 PARTIAL`() {
        val grantResults = mapOf(
            CastPermissionHelper.permissionReadMediaImages to false,
            CastPermissionHelper.permissionReadMediaVideo to false,
            CastPermissionHelper.permissionReadMediaVisualUserSelected to true
        )
        val state = CastPermissionHelper.evaluate(34, grantResults, emptyMap())
        assertEquals(MediaPermissionState.PARTIAL, state)
    }

    @Test
    fun `evaluate permission state for SDK 34 DENIED`() {
        val grantResults = mapOf(
            CastPermissionHelper.permissionReadMediaImages to false,
            CastPermissionHelper.permissionReadMediaVideo to false,
            CastPermissionHelper.permissionReadMediaVisualUserSelected to false
        )
        val rationale = mapOf(
            CastPermissionHelper.permissionReadMediaImages to true
        )
        val state = CastPermissionHelper.evaluate(34, grantResults, rationale)
        assertEquals(MediaPermissionState.DENIED, state)
    }

    @Test
    fun `evaluate permission state for SDK 34 DENIED_PERMANENT`() {
        val grantResults = mapOf(
            CastPermissionHelper.permissionReadMediaImages to false,
            CastPermissionHelper.permissionReadMediaVideo to false,
            CastPermissionHelper.permissionReadMediaVisualUserSelected to false
        )
        val state = CastPermissionHelper.evaluate(34, grantResults, emptyMap())
        assertEquals(MediaPermissionState.DENIED_PERMANENT, state)
    }

    @Test
    fun `evaluate permission state for legacy SDK 32 FULL and DENIED`() {
        val fullResults = mapOf(CastPermissionHelper.aospReadExternalStorage to true)
        assertEquals(MediaPermissionState.FULL, CastPermissionHelper.evaluate(32, fullResults, emptyMap()))

        val deniedResults = mapOf(CastPermissionHelper.aospReadExternalStorage to false)
        val rationale = mapOf(CastPermissionHelper.aospReadExternalStorage to false)
        assertEquals(MediaPermissionState.DENIED_PERMANENT, CastPermissionHelper.evaluate(32, deniedResults, rationale))
    }
}
