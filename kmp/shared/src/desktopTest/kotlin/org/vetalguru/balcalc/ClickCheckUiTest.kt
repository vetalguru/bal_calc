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
import kotlin.math.abs
import kotlin.math.tan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import org.vetalguru.balcalc.ui.formatNumber
import org.vetalguru.balcalc.ui.radPer

/** The click check: a turret that turns 3 % more, applied to the scope and counted by the solution, then back as it says. */
@OptIn(ExperimentalTestApi::class)
class ClickCheckUiTest {
    private fun ComposeUiTest.shot(name: String) {
        val dir = System.getProperty("balcalc.screenshots") ?: return
        java.io.File(dir).mkdirs()
        javax.imageio.ImageIO.write(
            onAllNodes(androidx.compose.ui.test.isRoot()).onLast().captureToImage().toAwtImage(), "png", java.io.File(dir, "tools-$name.png"),
        )
    }

    private fun TestApp.rifle(): JsonObject {
        val id = call("state").jsonObject.getValue("currentRifleId").jsonPrimitive.long
        return call("rifleForm", buildJsonObject { put("id", id) }).jsonObject
    }

    @Test
    fun aTurretThatTurnsMore() = runDesktopComposeUiTest(412, 915) {
        val app = startApp()
        val f = app.rifle()
        val nominalRad = f.getValue("clickValue").jsonPrimitive.double * radPer(f.getValue("clickUnits").jsonPrimitive.content)

        onNodeWithTag("navTools").performClick()
        waitUntil(timeoutMillis = 10_000) { exists("toolClicks") }
        onNodeWithTag("toolClicks").performScrollTo().performClick()
        waitUntil(timeoutMillis = 10_000) { exists("clicksCount") }
        type("clicksCount", "50")
        type("clicksDistance", "100")
        val shiftCm = tan(50 * nominalRad * 1.03) * 100.0 * 100.0
        type("clicksShift", formatNumber(shiftCm, 2))
        waitUntil(timeoutMillis = 10_000) { shown("clicksVerdict").startsWith("It turns 3") }
        assertTrue(shown("clicksVerdict").endsWith("% more than it says"), shown("clicksVerdict"))
        shot("clicks")

        onNodeWithTag("clicksApply").performScrollTo().performClick()
        waitUntil(timeoutMillis = 10_000) { exists("clicksApplied") && exists("clicksNow") }
        val scale = app.rifle().getValue("elevationClickScale").jsonPrimitive.double
        assertEquals(1.03, scale, 0.002)
        assertEquals(1.0, app.rifle().getValue("windageClickScale").jsonPrimitive.double)
        // The solution counts by the checked click: its click is 3 % larger, its clicks the correction over it.
        val sol = app.call("solution").jsonObject
        val click = sol.getValue("clickElevation").jsonPrimitive.double
        assertEquals(f.getValue("clickValue").jsonPrimitive.double * scale, click, 1e-9)
        assertTrue(abs(sol.getValue("elevationClicks").jsonPrimitive.double - sol.getValue("elevation").jsonPrimitive.double / click) <= 0.5)

        onNodeWithTag("clicksReset").performScrollTo().performClick()
        waitUntil(timeoutMillis = 10_000) { app.rifle().getValue("elevationClickScale").jsonPrimitive.double == 1.0 }
        waitUntil(timeoutMillis = 10_000) { !exists("clicksNow") }
    }

    @Test
    fun withoutARifleSaysSo() = runDesktopComposeUiTest(412, 915) {
        startApp(sample = false)
        onNodeWithTag("navTools").performClick()
        waitUntil(timeoutMillis = 10_000) { exists("toolClicks") }
        onNodeWithTag("toolClicks").performScrollTo().performClick()
        waitUntil(timeoutMillis = 10_000) { exists("clicksNoRifle") }
    }
}
