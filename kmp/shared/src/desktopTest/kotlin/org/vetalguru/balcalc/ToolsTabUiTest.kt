package org.vetalguru.balcalc

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runDesktopComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put

/** The Tools tab: its list, the settings behind the gear, and the tools it opens. */
@OptIn(ExperimentalTestApi::class)
class ToolsTabUiTest {
    /** The window as screenshots/tools-<name>.png (with -Dbalcalc.screenshots). */
    private fun ComposeUiTest.shot(name: String) {
        val dir = System.getProperty("balcalc.screenshots") ?: return
        java.io.File(dir).mkdirs()
        javax.imageio.ImageIO.write(
            onAllNodes(androidx.compose.ui.test.isRoot()).onLast().captureToImage().toAwtImage(), "png", java.io.File(dir, "tools-$name.png"),
        )
    }

    private fun ComposeUiTest.openTools() {
        onNodeWithTag("navTools").performClick()
        waitUntil(timeoutMillis = 10_000) { exists("toolGroup") }
    }

    /** The tools by kind; the gear opens the settings and Back comes back to the list; the tab remembers its page. */
    @Test
    fun listAndSettings() = runDesktopComposeUiTest(412, 915) {
        startApp()
        openTools()
        for (tag in listOf("toolGroup", "toolStopwatch", "toolBc", "toolSight")) assertTrue(exists(tag), tag)
        assertTrue(hasText("Tools"))
        shot("list")

        onNodeWithTag("toolsSettings").performClick()
        waitUntil(timeoutMillis = 10_000) { exists("unit:mrad") }
        assertTrue(hasText("Settings"))
        shot("settings")
        // Away and back: still the settings.
        onNodeWithTag("navSolution").performClick()
        waitUntil(timeoutMillis = 10_000) { exists("elevation") }
        onNodeWithTag("navTools").performClick()
        waitUntil(timeoutMillis = 10_000) { exists("unit:mrad") }
        onNodeWithTag("toolsBack").performClick()
        waitUntil(timeoutMillis = 10_000) { exists("toolGroup") && !exists("unit:mrad") }
    }

    /** The group from a photo opens as its own page; its Back returns to the list. */
    @Test
    fun groupOpensAndComesBack() = runDesktopComposeUiTest(412, 915) {
        startApp()
        openTools()
        onNodeWithTag("toolGroup").performScrollTo().performClick()
        waitUntil(timeoutMillis = 10_000) { exists("groupPhoto") }
        onNodeWithText("Back").performClick()
        waitUntil(timeoutMillis = 10_000) { exists("toolGroup") }
    }

    /** The BC calculator and the stopwatch open as dialogs over the list. */
    @Test
    fun bcAndStopwatchOpen() = runDesktopComposeUiTest(412, 915) {
        startApp()
        openTools()
        onNodeWithTag("toolBc").performScrollTo().performClick()
        waitUntil(timeoutMillis = 10_000) { exists("bcCalculate") }
        onNodeWithText("Cancel").performClick()
        waitUntil(timeoutMillis = 10_000) { !exists("bcCalculate") }

        onNodeWithTag("toolStopwatch").performScrollTo().performClick()
        waitUntil(timeoutMillis = 10_000) { exists("stopwatchToggle") }
        onNodeWithText("Cancel").performClick()
        waitUntil(timeoutMillis = 10_000) { !exists("stopwatchToggle") }
    }

    /** The sight height from a caliper goes into the current rifle. */
    @Test
    fun sightHeightIntoTheCurrentRifle() = runDesktopComposeUiTest(412, 915) {
        val app = startApp()
        openTools()
        onNodeWithTag("toolSight").performScrollTo().performClick()
        waitUntil(timeoutMillis = 10_000) { exists("calcBolt") }
        type("calcBolt", "18")
        type("calcTopToTop", "48")
        type("calcTube", "34")
        waitUntil(timeoutMillis = 10_000) { exists("calcResult") }
        onNodeWithTag("calcUse").performClick()
        val rifle = app.call("state").jsonObject.getValue("currentRifleId").jsonPrimitive.long
        fun sightCm() = app.call("rifleForm", buildJsonObject { put("id", rifle) }).jsonObject.getValue("sightHeightCm").jsonPrimitive.double
        waitUntil(timeoutMillis = 10_000) { sightCm() == 4.0 } // 9 + 48 - 17 = 40 mm
        assertEquals(4.0, sightCm())
    }
}
