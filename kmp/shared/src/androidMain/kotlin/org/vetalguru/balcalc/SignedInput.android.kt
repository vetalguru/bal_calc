package org.vetalguru.balcalc

import android.text.InputType
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputMethodRequest

// Compose's KeyboardType has no "signed": the flag is added to what the field
// asks of the keyboard.
@OptIn(ExperimentalComposeUiApi::class)
@Composable
actual fun SignedNumberInput(content: @Composable () -> Unit) {
    InterceptPlatformTextInput(
        interceptor = { request, next ->
            next.startInputMethod(
                PlatformTextInputMethodRequest { info ->
                    request.createInputConnection(info).also {
                        if (info.inputType and InputType.TYPE_MASK_CLASS == InputType.TYPE_CLASS_NUMBER) {
                            info.inputType = info.inputType or InputType.TYPE_NUMBER_FLAG_SIGNED
                        }
                    }
                },
            )
        },
        content = content,
    )
}
