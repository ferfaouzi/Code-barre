package com.smartscan.pro

import android.Manifest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.hasScrollAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Opens every screen from the home menu and uses the main controls: nothing may crash. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class UiSmokeTest {

    @get:Rule(order = 0)
    val camera: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.CAMERA)

    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<MainActivity>()

    @Before
    fun waitHome() {
        rule.waitUntilAtLeastOneExists(hasText("Create Barcode"), 10_000)
        Thread.sleep(1_500) // animated intro
        rule.waitForIdle()
    }

    private fun openTile(label: String) {
        rule.onNode(hasScrollAction()).performScrollToNode(hasText(label))
        rule.onAllNodesWithText(label).onFirst().performClick()
        rule.waitForIdle()
    }

    private fun back() {
        rule.onNodeWithContentDescription("Back").performClick()
        rule.waitUntilAtLeastOneExists(hasText("Create Barcode"), 5_000)
    }

    @Test
    fun barcodeGenerator() {
        openTile("Create Barcode")
        rule.waitUntilAtLeastOneExists(hasText("Export & share"), 5_000)
        rule.onNode(hasSetTextAction() and hasText("590123412345")).performTextReplacement("5901234123450")
        rule.waitUntilAtLeastOneExists(hasText("Automatically corrected:", substring = true), 5_000)
        back()
    }

    @Test
    fun qrGenerator() {
        openTile("Create QR Code")
        rule.onNodeWithText("Wi-Fi").performClick()
        rule.waitUntilAtLeastOneExists(hasText("Network name (SSID)"), 5_000)
        back()
    }

    @Test
    fun quickGenerator() {
        openTile("Quick Barcode Creation")
        rule.onNodeWithText("Code 39").performClick()
        rule.waitForIdle()
        back()
    }

    @Test
    fun moreFormatsAndSeries() {
        openTile("More Formats")
        rule.waitUntilAtLeastOneExists(hasText("GS1-128"), 5_000)
        back()
        openTile("Series Creation")
        rule.onNodeWithText("Numbered sequence").performClick()
        rule.onNode(hasText("Generate", substring = true) and hasClickAction()).performScrollTo().performClick()
        rule.waitUntilAtLeastOneExists(hasText("codes created", substring = true), 15_000)
        back()
    }

    @Test
    fun historyAndSettings() {
        openTile("History")
        rule.waitUntilAtLeastOneExists(hasText("All"), 5_000)
        back()
        openTile("Settings")
        rule.waitUntilAtLeastOneExists(hasText("Language"), 5_000)
        back()
    }

    @Test
    fun scannerOpensCamera() {
        rule.onNodeWithText("Scan Barcode").performClick()
        rule.waitUntilAtLeastOneExists(hasText("Point the camera at a QR code or barcode"), 10_000)
        Thread.sleep(2_000) // let CameraX bind and analyse a few frames
        rule.onNodeWithContentDescription("Batch scan").performClick()
        rule.waitForIdle()
        back()
    }
}
