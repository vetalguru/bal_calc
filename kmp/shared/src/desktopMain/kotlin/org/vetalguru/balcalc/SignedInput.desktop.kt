package org.vetalguru.balcalc

import androidx.compose.runtime.Composable

// A desktop keyboard has its minus key.
@Composable
actual fun SignedNumberInput(content: @Composable () -> Unit) = content()
