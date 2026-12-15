package com.civdevops.petcam.feature.camera

import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Test

class CameraControlSideTest {
    @Test
    fun rightHandedKeepsTheRailOnThePhysicalRight() {
        assertEquals(CameraControlSide.End, cameraControlSideFor(leftHanded = false, LayoutDirection.Ltr))
        assertEquals(CameraControlSide.Start, cameraControlSideFor(leftHanded = false, LayoutDirection.Rtl))
    }

    @Test
    fun leftHandedMovesTheRailToThePhysicalLeft() {
        assertEquals(CameraControlSide.Start, cameraControlSideFor(leftHanded = true, LayoutDirection.Ltr))
        assertEquals(CameraControlSide.End, cameraControlSideFor(leftHanded = true, LayoutDirection.Rtl))
    }
}
