package org.vetalguru.balcalc

import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import org.vetalguru.balcalc.ui.formatNumber

/** Muzzle velocity from a hit (shown, applied to the pair) and the chronograph (stats, units, to the cartridge). */
@OptIn(ExperimentalTestApi::class)
class VelocityToolsUiTest {
    private fun ComposeUiTest.shot(name: String) {
        val dir = System.getProperty("balcalc.screenshots") ?: return
        java.io.File(dir).mkdirs()
        javax.imageio.ImageIO.write(
            onAllNodes(androidx.compose.ui.test.isRoot()).onLast().captureToImage().toAwtImage(), "png", java.io.File(dir, "velocity-$name.png"),
        )
    }

    private fun ComposeUiTest.openTool(tag: String, field: String) {
        onNodeWithTag("navTools").performClick()
        waitUntil(timeoutMillis = 10_000) { exists(tag) }
        onNodeWithTag(tag).performClick()
        waitUntil(timeoutMillis = 10_000) { exists(field) }
    }

    @Test
    fun velocityFromAHitShownAndApplied() = runDesktopComposeUiTest(412, 915) {
        val app = startApp()
        // An elevation at 600 m a little higher than the solution's: a velocity a few per cent lower
        // (the core's own answer is the reference; its fit is tested in C++).
        fun fit(e: Double) = app.call("mvFromHit", buildJsonObject { put("rangeM", 600.0); put("elevation", e) }).jsonObject
        val elevation = (10..120).map { it / 10.0 }.first { e ->
            fit(e).let { it.getValue("ok").jsonPrimitive.boolean && it.getValue("velocityScale").jsonPrimitive.double < 0.97 }
        }
        val mv = fit(elevation).getValue("mvMps").jsonPrimitive.double

        openTool("toolVelocity", "velocityRange")
        type("velocityRange", "600")
        type("velocityElevation", elevation.toString())
        waitUntil(timeoutMillis = 10_000) { shown("velocityResult") == formatNumber(mv, 0) }
        assertTrue(hasText("Now the solution takes", substring = true))
        shot("from-hit")

        onNodeWithTag("velocityApply").performClick()
        waitUntil(timeoutMillis = 10_000) { exists("velocityApplied") }
        assertEquals("Applied: the pair's velocity is trued.", shown("velocityApplied"))
        // Now the solution takes that velocity.
        waitUntil(timeoutMillis = 10_000) { hasText("Now the solution takes ${formatNumber(mv, 0)} m/s") }
    }

    @Test
    fun velocityWithoutAPairSaysSo() = runDesktopComposeUiTest(412, 915) {
        startApp(sample = false)
        openTool("toolVelocity", "velocityRange")
        waitUntil(timeoutMillis = 10_000) { exists("velocityError") }
        assertEquals("Choose a rifle and a cartridge.", shown("velocityError"))
        assertEquals("—", shown("velocityResult"))
    }

    @Test
    fun chronographStringToTheCartridge() = runDesktopComposeUiTest(412, 915) {
        val app = startApp()
        openTool("toolChrono", "chronoEntry")
        for (v in listOf("800", "810", "790")) {
            type("chronoEntry", v)
            onNodeWithTag("chronoAdd").performClick()
        }
        waitUntil(timeoutMillis = 10_000) { exists("chronoShot2") }
        assertEquals("800", shown("chronoMean"))
        assertEquals("3 shots · SD 10 · ES 20 m/s", shown("chronoSpread"))
        shot("chronograph")

        // In feet per second.
        onNodeWithTag("chronoMeanUnit", useUnmergedTree = true).performClick()
        waitUntil(timeoutMillis = 10_000) { exists("chronoMeanUnit-fps") }
        onNodeWithTag("chronoMeanUnit-fps").performClick()
        waitUntil(timeoutMillis = 10_000) { shown("chronoMean") == "2624.7" }

        // A shot taken out: 810 and 790 left.
        onNodeWithTag("chronoShot0").performClick()
        waitUntil(timeoutMillis = 10_000) { !exists("chronoShot2") }
        onNodeWithTag("chronoToCartridge").performClick()
        waitUntil(timeoutMillis = 10_000) { exists("chronoSaved") }
        val id = app.call("state").jsonObject.getValue("currentCartridgeId").jsonPrimitive.long
        val f = app.call("cartridgeForm", buildJsonObject { put("id", id) }).jsonObject
        assertEquals(800.0, f.getValue("muzzleVelocity").jsonPrimitive.double, 1e-6)
        assertEquals(14.142, f.getValue("velocitySd").jsonPrimitive.double, 1e-3)
        assertEquals(20.0, f.getValue("velocityEs").jsonPrimitive.double, 1e-6)
        assertEquals(15.0, f.getValue("powderReferenceC").jsonPrimitive.double, 1e-6) // today's air, the powder following it
    }
}
