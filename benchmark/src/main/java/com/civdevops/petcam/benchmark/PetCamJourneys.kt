package com.civdevops.petcam.benchmark

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until

internal const val PACKAGE_NAME = "com.civdevops.petcam"
private const val TIMEOUT_MS = 10_000L

/** Grants runtime permissions so journeys reach the live camera, not the permission screen. */
internal fun MacrobenchmarkScope.grantPermissions() {
    device.executeShellCommand("pm grant $PACKAGE_NAME android.permission.CAMERA")
    device.executeShellCommand("pm grant $PACKAGE_NAME android.permission.RECORD_AUDIO")
}

/** Waits for the camera overlay: the shutter is labelled "Capture photo". */
internal fun MacrobenchmarkScope.waitForCamera() {
    device.wait(Until.hasObject(By.desc("Capture photo")), TIMEOUT_MS)
}

/** Camera -> gallery -> back: exercises Navigation 3, Coil and the MediaStore query. */
internal fun MacrobenchmarkScope.openGalleryAndReturn() {
    device.findObject(By.desc("Open gallery"))?.click() ?: return
    device.wait(Until.hasObject(By.text("Gallery")), TIMEOUT_MS)
    device.waitForIdle()
    device.pressBack()
    waitForCamera()
}
