package org.vetalguru.balcalc

import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runDesktopComposeUiTest
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** Range by the sound of a hit: a time typed, several averaged, in yards, to the solution; the stopwatch; out of reach. */
@OptIn(ExperimentalTestApi::class)
class SoundRangeUiTest {
    private fun ComposeUiTest.shot(name: String) {
        val dir = System.getProperty("balcalc.screenshots") ?: return
        java.io.File(dir).mkdirs()
        javax.imageio.ImageIO.write(
            onAllNodes(androidx.compose.ui.test.isRoot()).onLast().captureToImage().toAwtImage(), "png", java.io.File(dir, "tools-$name.png"),
        )
    }

    private fun ComposeUiTest.openTool() {
        onNodeWithTag("navTools").performClick()
        waitUntil(timeoutMillis = 10_000) { exists("toolSound") }
        onNodeWithTag("toolSound").performClick()
        waitUntil(timeoutMillis = 10_000) { exists("soundDelay") }
    }

    private fun TestApp.targetRange() = call("state").jsonObject.getValue("conditions").jsonObject.getValue("targetRangeM").jsonPrimitive.double

    @Test
    fun aTimeGivesTheRange() = runDesktopComposeUiTest(412, 915) {
        val app = startApp()
        // The core's answer for 2 s is the reference (its arithmetic is tested in C++).
        val range = app.call("rangeFromSound", buildJsonObject { put("delayS", 2.0) }).jsonObject.getValue("rangeM").jsonPrimitive.double
        openTool()
        type("soundDelay", "2")
        waitUntil(timeoutMillis = 10_000) { shown("soundResult") == range.roundToInt().toString() }
        assertTrue(shown("soundParts").startsWith("Bullet "), shown("soundParts"))
        assertTrue(shown("soundErrorPerTenth").startsWith("±"), shown("soundErrorPerTenth"))

        // Three times, their mean 2 s: the same range.
        for (t in listOf("2.1", "1.9", "2")) {
            type("soundDelay", t)
            onNodeWithTag("soundAdd").performClick()
        }
        waitUntil(timeoutMillis = 10_000) { exists("soundTime2") && hasText("Mean of 3 times: 2 s") }
        assertEquals(range.roundToInt().toString(), shown("soundResult"))
        shot("sound")

        onNodeWithTag("soundResultUnit", useUnmergedTree = true).performClick()
        waitUntil(timeoutMillis = 10_000) { exists("soundResultUnit-yd") }
        onNodeWithTag("soundResultUnit-yd").performClick()
        waitUntil(timeoutMillis = 10_000) { shown("soundResult") == (range / 0.9144).roundToInt().toString() }

        onNodeWithTag("soundToSolution").performScrollTo().performClick()
        waitUntil(timeoutMillis = 10_000) { exists("elevation") && app.targetRange() == range.roundToInt().toDouble() }
    }

    @Test
    fun theStopwatchAndOutOfReach() = runDesktopComposeUiTest(412, 915) {
        startApp()
        openTool()
        // Shot, then the hit: the time is taken, as a chip and in the field.
        onNodeWithTag("soundTimer").performClick()
        waitUntil(timeoutMillis = 10_000) { hasText("Hit!") }
        onNodeWithTag("soundTimer").performClick()
        waitUntil(timeoutMillis = 10_000) { exists("soundTime0") && hasText("Shot!") }
        assertTrue(shown("soundTime0").startsWith(shown("soundDelay")), shown("soundTime0") + " / " + shown("soundDelay"))
        onNodeWithTag("soundTime0").performClick() // taken out: the field counts again
        waitUntil(timeoutMillis = 10_000) { !exists("soundTime0") }

        // Under what a hit 10 m away takes, and over what the bullet flies.
        type("soundDelay", "0.02")
        waitUntil(timeoutMillis = 10_000) { exists("soundError") && shown("soundError") == "Too short for a hit 10 m away or more." }
        type("soundDelay", "30")
        waitUntil(timeoutMillis = 10_000) { exists("soundError") && shown("soundError") == "Longer than the bullet flies." }
        assertEquals("—", shown("soundResult"))
    }
}
