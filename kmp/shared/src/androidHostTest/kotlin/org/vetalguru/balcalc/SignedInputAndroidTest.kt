package org.vetalguru.balcalc

import android.os.Looper
import android.text.InputType
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.vetalguru.balcalc.ui.NumberField

@RunWith(RobolectricTestRunner::class)
class SignedInputAndroidTest {
    /** A focused number field from [from]; what it asks of the keyboard and its connection to it. */
    private fun focusedField(from: Double, edited: MutableList<Double>): Pair<EditorInfo, InputConnection> {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            val focus = remember { FocusRequester() }
            NumberField("Temperature", 15.0, { edited += it }, Modifier.focusRequester(focus), from = from, to = 60.0)
            LaunchedEffect(Unit) { focus.requestFocus() }
        }
        shadowOf(Looper.getMainLooper()).idle()
        // Compose's own view (inside the ComposeView): the one the keyboard talks to.
        val view = (activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ViewGroup).getChildAt(0)
        view.requestFocus()
        shadowOf(Looper.getMainLooper()).idle()
        val info = EditorInfo()
        val connection = assertNotNull(view.onCreateInputConnection(info), "the keyboard is connected")
        return info to connection
    }

    private val EditorInfo.signed get() = inputType and InputType.TYPE_NUMBER_FLAG_SIGNED != 0

    /** A field that takes −8 °C asks for a keypad with a minus key, and −8 typed on it is kept. */
    @Test
    fun negativeRangeGetsAMinusKey() {
        val edited = mutableListOf<Double>()
        val (info, connection) = focusedField(from = -60.0, edited)
        assertEquals(InputType.TYPE_CLASS_NUMBER, info.inputType and InputType.TYPE_MASK_CLASS)
        assertTrue(info.inputType and InputType.TYPE_NUMBER_FLAG_DECIMAL != 0, "still a decimal keypad")
        assertTrue(info.signed, "with a minus key")

        connection.deleteSurroundingText(10, 10)
        connection.commitText("-8", 1)
        connection.performEditorAction(EditorInfo.IME_ACTION_DONE)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(listOf(-8.0), edited)
    }

    /** A field that never goes below zero keeps the plain decimal keypad. */
    @Test
    fun nonNegativeRangeKeepsThePlainKeypad() {
        val (info, _) = focusedField(from = 0.0, mutableListOf())
        assertEquals(InputType.TYPE_CLASS_NUMBER, info.inputType and InputType.TYPE_MASK_CLASS)
        assertTrue(!info.signed, "no minus key where it can't be used")
    }
}
