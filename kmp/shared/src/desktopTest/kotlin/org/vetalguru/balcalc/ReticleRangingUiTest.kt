package org.vetalguru.balcalc

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The reticle tool: a preset size, the reading in either unit, the result in either unit, to the solution; the size mode. */
@OptIn(ExperimentalTestApi::class)
class ReticleRangingUiTest {
    private fun TestApp.targetRange() = call("state").jsonObject.getValue("conditions").jsonObject.getValue("targetRangeM").jsonPrimitive.double

    /** Picks the unit [key] in the unit menu of the field (or result) tagged [tag]. */
    private fun ComposeUiTest.unit(tag: String, key: String) {
        onNodeWithTag("${tag}Unit", useUnmergedTree = true).performClick()
        waitUntil(timeoutMillis = 10_000) { exists("${tag}Unit-$key") }
        onNodeWithTag("${tag}Unit-$key").performClick()
        waitForIdle()
    }

    /** The window as screenshots/ranging-<name>.png (with -Dbalcalc.screenshots). */
    private fun ComposeUiTest.shot(name: String) {
        val dir = System.getProperty("balcalc.screenshots") ?: return
        java.io.File(dir).mkdirs()
        javax.imageio.ImageIO.write(
            onAllNodes(androidx.compose.ui.test.isRoot()).onLast().captureToImage().toAwtImage(), "png", java.io.File(dir, "ranging-$name.png"),
        )
    }

    private fun ComposeUiTest.openTool(tag: String) {
        onNodeWithTag("navTools").performClick()
        waitUntil(timeoutMillis = 10_000) { exists(tag) }
        onNodeWithTag(tag).performClick()
        waitUntil(timeoutMillis = 10_000) { exists("rangingReading") }
    }

    @Test
    fun rangeFromAPresetToTheSolution() = runDesktopComposeUiTest(412, 915) {
        val app = startApp()
        openTool("toolRanging")
        onNodeWithTag("preset:chest").performClick()
        assertEquals("0.5", shown("rangingSize"))
        type("rangingReading", "0.8")
        if (!exists("rangingMag")) waitUntil(timeoutMillis = 10_000) { shown("rangingResult") == "625" } // a first-plane reticle

        // The size in inches, the reading in MOA: the same range.
        unit("rangingSize", "in")
        assertEquals("20", shown("rangingSize")) // 0.5 m = 19.7 in
        assertTrue(exists("preset:chest"))
        unit("rangingReading", "moa")
        assertEquals("2.75", shown("rangingReading")) // 0.8 mrad
        assertEquals("625", shown("rangingResult"))
        // In yards.
        unit("rangingResult", "yd")
        assertEquals("684", shown("rangingResult"))
        shot("range")

        onNodeWithTag("rangingToSolution").performClick()
        waitUntil(timeoutMillis = 10_000) { exists("elevation") && app.targetRange() == 625.0 }
    }

    @Test
    fun sizeFromTheRange() = runDesktopComposeUiTest(412, 915) {
        startApp()
        openTool("toolSizing")
        assertFalse(exists("rangingToSolution")) // nothing to aim at
        type("rangingRange", "1000")
        type("rangingReading", "0.5")
        waitUntil(timeoutMillis = 10_000) { shown("rangingResult") == "0.5" }
        unit("rangingResult", "cm")
        assertEquals("50", shown("rangingResult"))
        shot("size")
        // Back to the range mode from the chips.
        onNodeWithTag("modeRange").performClick()
        waitUntil(timeoutMillis = 10_000) { exists("rangingSize") && exists("rangingToSolution") }
    }
}
