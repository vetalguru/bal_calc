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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The unit converter and the density altitude, with their units and +/-. */
@OptIn(ExperimentalTestApi::class)
class AirAndUnitsUiTest {
    private fun ComposeUiTest.shot(name: String) {
        val dir = System.getProperty("balcalc.screenshots") ?: return
        java.io.File(dir).mkdirs()
        javax.imageio.ImageIO.write(
            onAllNodes(androidx.compose.ui.test.isRoot()).onLast().captureToImage().toAwtImage(), "png", java.io.File(dir, "tools-$name.png"),
        )
    }

    private fun ComposeUiTest.openTool(tag: String, field: String) {
        onNodeWithTag("navTools").performClick()
        waitUntil(timeoutMillis = 10_000) { exists(tag) }
        onNodeWithTag(tag).performScrollTo().performClick()
        waitUntil(timeoutMillis = 10_000) { exists(field) }
    }

    private fun ComposeUiTest.unit(tag: String, key: String) {
        onNodeWithTag("${tag}Unit", useUnmergedTree = true).performClick()
        waitUntil(timeoutMillis = 10_000) { exists("${tag}Unit-$key") }
        onNodeWithTag("${tag}Unit-$key").performClick()
        waitForIdle()
    }

    @Test
    fun converterAnglesAndTemperatures() = runDesktopComposeUiTest(412, 915) {
        startApp()
        openTool("toolConverter", "convValue")
        assertEquals("1", shown("convValue")) // 1 MRAD
        assertEquals("3.4377", shown("conv:moa"))
        assertEquals("10", shown("conv:cm100m"))
        shot("converter")
        // The field in MOA: its value follows.
        unit("convValue", "moa")
        assertEquals("3.4377", shown("convValue"))
        assertEquals("1", shown("conv:mrad"))

        onNodeWithTag("quantity:temperature").performClick()
        waitUntil(timeoutMillis = 10_000) { exists("conv:f") }
        type("convValue", "100")
        waitUntil(timeoutMillis = 10_000) { shown("conv:f") == "212" }
        assertEquals("373.15", shown("conv:k"))
    }

    @Test
    fun densityAltitudeOfTheStandardAndOfAHotDay() = runDesktopComposeUiTest(412, 915) {
        startApp()
        openTool("toolAir", "airTemperature")
        type("airTemperature", "15")
        type("airPressure", "1013.25")
        type("airHumidity", "0")
        waitUntil(timeoutMillis = 10_000) { exists("airDensity") && shown("airDensity").startsWith("Air density 1.22") }
        // CIPM-2007 dry air at 15 °C and 1013.25 hPa: 1.2256 (ICAO rounds it to 1.225).
        assertEquals("Air density 1.226 kg/m³ (100 % of standard)", shown("airDensity"))
        assertEquals("0", shown("airDensityAltitude"))
        assertTrue(shown("airSound").startsWith("Speed of sound 340."), shown("airSound"))

        type("airTemperature", "35")
        type("airPressure", "900")
        type("airHumidity", "80")
        waitUntil(timeoutMillis = 10_000) { shown("airDensityAltitude").toDouble() > 2000 }
        val m = shown("airDensityAltitude").toDouble()
        shot("air")
        unit("airDensityAltitude", "ft")
        assertEquals(m / 0.3048, shown("airDensityAltitude").toDouble(), 2.0)
        // In Fahrenheit, the same air.
        unit("airTemperature", "f")
        assertEquals("95", shown("airTemperature"))
    }
}
