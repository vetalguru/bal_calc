package org.vetalguru.balcalc

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.runDesktopComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import org.vetalguru.balcalc.ui.PressureField
import org.vetalguru.balcalc.ui.PressureUnit
import org.vetalguru.balcalc.ui.StepperField
import org.vetalguru.balcalc.ui.StopwatchDialog

/** The arrows at the numbers changed at the range: a step each way, never past the field's limits. */
@OptIn(ExperimentalTestApi::class)
class SpinButtonsUiTest {
    private fun ComposeUiTest.press(tag: String) {
        onNodeWithTag(tag, useUnmergedTree = true).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.becomes(tag: String, value: String) = try {
        waitUntil(timeoutMillis = 10_000) { shown(tag) == value }
    } catch (e: Throwable) {
        throw AssertionError("$tag shows ${shown(tag)}, not $value", e)
    }

    /** From [start]: up to [up], back, and down to [down]; at [top] and [bottom] it stays (or goes round). */
    private fun ComposeUiTest.steps(
        tag: String, start: String, up: String, down: String,
        top: String, overTop: String = top, bottom: String, underBottom: String = bottom,
    ) {
        onNodeWithTag(tag).performScrollTo()
        type(tag, start)
        becomes(tag, start)
        press("${tag}Plus")
        becomes(tag, up)
        press("${tag}Minus")
        becomes(tag, start)
        press("${tag}Minus")
        becomes(tag, down)
        type(tag, top)
        press("${tag}Plus")
        becomes(tag, overTop)
        type(tag, bottom)
        press("${tag}Minus")
        becomes(tag, underBottom)
        type(tag, start)
        becomes(tag, start)
    }

    private fun ComposeUiTest.switch(text: String) {
        onNodeWithText(text).performScrollTo().performClick()
        waitForIdle()
    }

    @Test
    fun conditions() = runDesktopComposeUiTest(1100, 900) {
        startApp()
        onNodeWithTag("navConditions").performClick()
        waitUntil(timeoutMillis = 10_000) { exists("temperature") }
        steps("temperature", "15", "16", "14", top = "60", bottom = "-60")
        steps("altitude", "200", "210", "190", top = "6000", bottom = "-500")
        steps("pressure", "1000", "1001", "999", top = "1200", bottom = "300")
        steps("humidity", "50", "55", "45", top = "100", bottom = "0")
        steps("targetHeight", "50", "55", "45", top = "300", bottom = "1")

        onNodeWithTag("useDensityAltitude").performScrollTo().performClick()
        waitUntil(timeoutMillis = 10_000) { exists("densityAltitude") }
        steps("densityAltitude", "100", "110", "90", top = "8000", bottom = "-2000")

        switch("Powder temperature = air temperature")
        waitUntil(timeoutMillis = 10_000) { exists("powderTemperature") }
        steps("powderTemperature", "20", "21", "19", top = "80", bottom = "-60")

        onNodeWithTag("windZonesOn").performScrollTo().performClick()
        waitUntil(timeoutMillis = 10_000) { exists("zoneUntil0") }
        steps("zoneUntil0", "200", "210", "190", top = "3000", bottom = "10")
    }

    @Test
    fun coriolis() = runDesktopComposeUiTest(1100, 900) {
        startApp()
        onNodeWithTag("navConditions").performClick()
        waitUntil(timeoutMillis = 10_000) { exists("temperature") }
        switch("Account for Earth rotation")
        waitUntil(timeoutMillis = 10_000) { exists("latitude") }
        steps("latitude", "50", "51", "49", top = "90", bottom = "-90")
        if (!exists("azimuth")) switch("Known shot direction")
        waitUntil(timeoutMillis = 10_000) { exists("azimuth") }
        steps("azimuth", "90", "95", "85", top = "355", overTop = "0", bottom = "0", underBottom = "355")
    }

    @Test
    fun targetCard() = runDesktopComposeUiTest(412, 915) {
        startApp()
        onNodeWithTag("viewTargets").performClick()
        waitUntil(timeoutMillis = 10_000) { exists("editTargets") }
        onNodeWithTag("editTargets").performClick()
        waitUntil(timeoutMillis = 10_000) { exists("addTarget") }
        onNodeWithTag("addTarget").performClick()
        waitUntil(timeoutMillis = 10_000) { exists("targetRange0") }
        steps("targetRange0", "500", "510", "490", top = "3000", bottom = "10")
        steps("targetLook0", "5", "6", "4", top = "60", bottom = "-60")
        steps("targetWind0", "4", "5", "3", top = "40", bottom = "0")
    }

    @Test
    fun stopwatchDistance() = runDesktopComposeUiTest(800, 800) {
        setContent { StopwatchDialog(100.0, {}, {}) }
        press("stopwatchDistancePlus")
        becomes("stopwatchDistance", "11")
        repeat(2) { press("stopwatchDistanceMinus") }
        becomes("stopwatchDistance", "9")
        type("stopwatchDistance", "0")
        press("stopwatchDistanceMinus")
        becomes("stopwatchDistance", "0")
    }

    /** The step is in the unit shown. */
    @Test
    fun pressureInInchesOfMercury() = runDesktopComposeUiTest(400, 200) {
        var hpa by mutableDoubleStateOf(1013.25)
        val unit by mutableStateOf(PressureUnit.INHG)
        setContent { PressureField("P", hpa, { hpa = it }, unit, {}, tag = "p", steps = true) }
        becomes("p", "29.92")
        press("pPlus")
        becomes("p", "29.93")
        repeat(2) { press("pMinus") }
        becomes("p", "29.91")
    }

    /** A step while the cursor is in the field: from what is typed, and leaving the field keeps it. */
    @Test
    fun stepWhileTyping() = runDesktopComposeUiTest(400, 200) {
        var v by mutableDoubleStateOf(10.0)
        setContent { StepperField("V", v, { v = it }, tag = "v", from = 0.0, to = 30.0) }
        onNodeWithTag("v").performClick()
        onNodeWithTag("v").performTextReplacement("20")
        press("vPlus")
        becomes("v", "21")
        press("vPlus")
        becomes("v", "22")
        onNodeWithTag("v").performImeAction()
        waitForIdle()
        assertEquals(22.0, v)
        becomes("v", "22")
    }
}
