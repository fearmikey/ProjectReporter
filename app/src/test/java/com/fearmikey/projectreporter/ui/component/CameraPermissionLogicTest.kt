package com.fearmikey.projectreporter.ui.component

import com.fearmikey.projectreporter.data.repository.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Test

class CameraPermissionLogicTest {

    @Test
    fun tapOpensCameraOnlyWhenGranted() {
        assertEquals(CameraTapAction.OPEN_CAMERA, CameraPermissionLogic.onTap(granted = true))
        assertEquals(CameraTapAction.REQUEST_PERMISSION, CameraPermissionLogic.onTap(granted = false))
    }

    @Test
    fun denialWithoutRationaleMeansOnlyAppSettingsCanHelp() {
        assertEquals(CameraDenial.CAN_ASK_AGAIN, CameraPermissionLogic.afterDenial(shouldShowRationale = true))
        assertEquals(CameraDenial.BLOCKED, CameraPermissionLogic.afterDenial(shouldShowRationale = false))
    }

    @Test
    fun themeDefaultsToSystemButKeepsAStoredChoice() {
        assertEquals(AppTheme.SYSTEM, AppTheme.fromStored(null))
        assertEquals(AppTheme.SYSTEM, AppTheme.fromStored("PURPLE"))
        assertEquals(AppTheme.DARK, AppTheme.fromStored("DARK"))
        assertEquals(AppTheme.LIGHT, AppTheme.fromStored("LIGHT"))
    }
}
