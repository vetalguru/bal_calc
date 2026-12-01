package org.vetalguru.balcalc

import androidx.compose.runtime.Composable

/**
 * Text fields in [content] get a keyboard with a minus key. A decimal keypad
 * on Android has none unless asked (Samsung's, others), so a temperature of
 * −8 could not be typed. Elsewhere [content] as is.
 */
@Composable
expect fun SignedNumberInput(content: @Composable () -> Unit)
