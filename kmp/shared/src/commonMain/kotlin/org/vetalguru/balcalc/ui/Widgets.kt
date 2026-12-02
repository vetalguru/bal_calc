package org.vetalguru.balcalc.ui

import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import org.jetbrains.compose.resources.vectorResource
import org.jetbrains.compose.resources.DrawableResource
import androidx.compose.foundation.layout.Arrangement
import kotlinx.coroutines.delay
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.unit.Dp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.vetalguru.balcalc.SignedNumberInput
import org.vetalguru.balcalc.fixed
import org.jetbrains.compose.resources.stringResource
import org.vetalguru.balcalc.res.Res
import org.vetalguru.balcalc.res.*

/** Text of a number with up to [decimals] digits, trailing zeros dropped. */
fun formatNumber(v: Double, decimals: Int): String {
    if (v.isNaN()) return ""
    val s = v.fixed(decimals)
    return if ('.' in s) s.trimEnd('0').trimEnd('.') else s
}

/** "1,5" and "1.5" both read as 1.5; anything else is null. */
fun parseNumber(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()

/**
 * Labelled number input with a unit. The value is committed (clamped to
 * [from]..[to]) when the field loses focus or the keyboard's Done is
 * pressed; garbage keeps the old value.
 */
@Composable
fun NumberField(
    label: String,
    value: Double,
    onEdited: (Double) -> Unit,
    modifier: Modifier = Modifier,
    unit: String = "",
    decimals: Int = 1,
    from: Double = -1e9,
    to: Double = 1e9,
    tag: String? = null,
    unitMenu: UnitMenu? = null,
    /** What the numbers mean, behind an ⓘ in the field (tap it), instead of a long label. */
    hint: String? = null,
    /** A drawing shown with [hint] (what cant looks like, ...). */
    hintPicture: (@Composable () -> Unit)? = null,
    /** After every commit (Done or focus lost), changed or not. */
    onCommitted: (() -> Unit)? = null,
    /**
     * Up/down halves at the field's right end (like a combo box's button): the value
     * one step up (+1) or down (−1) from the given one.
     */
    onSpin: ((from: Double, dir: Int) -> Double)? = null,
) {
    var text by remember { mutableStateOf(formatNumber(value, decimals)) }
    var focused by remember { mutableStateOf(false) }
    // Follow the model while not typing.
    LaunchedEffect(value, focused) {
        if (!focused) text = formatNumber(value, decimals)
    }
    fun commit() {
        val v = parseNumber(text)?.coerceIn(from, to)
        if (v == null) {
            text = formatNumber(value, decimals)
        } else {
            text = formatNumber(v, decimals)
            if (v != value) onEdited(v)
        }
        onCommitted?.invoke()
    }
    val focus = LocalFocusManager.current
    // A field that takes a negative number needs a minus key on a phone's keypad.
    val field = @Composable {
        OutlinedTextField(
            value = text,
            onValueChange = { t -> if (t.all { it.isDigit() || it == '.' || it == ',' || it == '-' }) text = t },
            label = { Text(label, maxLines = 1) },
            // The unit (a picker when it can change), then the ⓘ: in the suffix, not the
            // 48 dp icon slot, so a narrow field keeps room for the number.
            suffix = if (unit.isEmpty() && hint == null) null else ({
                Row(verticalAlignment = Alignment.CenterVertically) {
                    when {
                        unit.isEmpty() -> {}
                        unitMenu == null -> Text(unit)
                        else -> UnitPicker(unit, unitMenu, tag)
                    }
                    if (hint != null) {
                        Hint(hint, Modifier.padding(start = 4.dp).testTag("${tag}Info"), hintPicture) {
                            Icon(
                                vectorResource(Res.drawable.ic_info), stringResource(Res.string.more_info),
                                Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }),
            trailingIcon = onSpin?.let { spin ->
                {
                    SpinButtons(tag) { dir ->
                        // While typing, from what is typed; the text follows, or leaving the field would undo the step.
                        val v = spin((if (focused) parseNumber(text) else null)?.coerceIn(from, to) ?: value, dir)
                        if (focused) text = formatNumber(v, decimals)
                        if (v != value) onEdited(v)
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            modifier = modifier
                .onFocusChanged {
                    if (focused && !it.isFocused) commit()
                    focused = it.isFocused
                }
                .let { m -> if (tag != null) m.testTag(tag) else m },
        )
    }
    if (from < 0) SignedNumberInput(field) else field()
}

/**
 * A field's spin button: as tall as the box, split across into an up arrow
 * (a step up) and a down arrow (a step down). A press steps once; held, it keeps stepping.
 */
@Composable
private fun SpinButtons(tag: String?, onSpin: (Int) -> Unit) {
    val line = MaterialTheme.colorScheme.outline
    Row(Modifier.height(56.dp)) {
        VerticalDivider(color = line)
        Column(Modifier.width(36.dp).fillMaxHeight()) {
            SpinHalf(Res.drawable.ic_arrow_drop_up, stringResource(Res.string.step_up), +1, onSpin, Modifier.weight(1f).fillMaxWidth().testTag("${tag}Plus"))
            HorizontalDivider(color = line)
            SpinHalf(Res.drawable.ic_arrow_drop_down, stringResource(Res.string.step_down), -1, onSpin, Modifier.weight(1f).fillMaxWidth().testTag("${tag}Minus"))
        }
    }
}

@Composable
private fun SpinHalf(icon: DrawableResource, description: String, dir: Int, onSpin: (Int) -> Unit, modifier: Modifier) {
    val spin by rememberUpdatedState(onSpin)
    val scope = rememberCoroutineScope()
    Box(
        modifier.pointerInput(dir) {
            detectTapGestures(onPress = {
                spin(dir)
                // Held: after a pause, a step every 90 ms until released.
                val repeat = scope.launch {
                    delay(400)
                    while (true) {
                        spin(dir)
                        delay(90)
                    }
                }
                tryAwaitRelease()
                repeat.cancel()
            })
        },
        contentAlignment = Alignment.Center,
    ) {
        Icon(vectorResource(icon), description, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Nothing here yet: a large faint icon of what would be here, and what to do about it. */
@Composable
internal fun EmptyState(icon: DrawableResource, text: String?, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(16.dp).testTag("emptyState"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            vectorResource(icon), contentDescription = null, Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
        )
        if (text != null) {
            Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A button's icon, before its text: the text says what it does. */
@Composable
internal fun ButtonIcon(icon: DrawableResource, tint: Color = LocalContentColor.current) {
    Icon(vectorResource(icon), contentDescription = null, Modifier.size(ButtonDefaults.IconSize), tint = tint)
    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
}

/** A menu entry's icon: its text says what it does. */
@Composable
internal fun MenuIcon(icon: DrawableResource) = Icon(vectorResource(icon), contentDescription = null)

/** A button that is only an icon: [description] is what a screen reader says. */
@Composable
internal fun ActionIcon(
    icon: DrawableResource,
    description: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) = IconButton(onClick, modifier, enabled) { Icon(vectorResource(icon), description) }

/** Units a field can switch between: (key, label) pairs; [onPick] gets the key. */
class UnitMenu(val options: List<Pair<String, String>>, val onPick: (String) -> Unit)

/** A field's unit that opens the list of the others when tapped. */
@Composable
internal fun UnitPicker(unit: String, menu: UnitMenu, tag: String?) {
    var open by remember { mutableStateOf(false) }
    Box {
        Text(
            "$unit▾",
            style = MaterialTheme.typography.labelMedium,
            // The colour of the other units and labels: the ▾ alone says it opens a list
            // (an accent colour read as a warning next to the corrections).
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.clickable { open = true }.testTag("${tag}Unit"),
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            menu.options.forEach { (key, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        open = false
                        menu.onPick(key)
                    },
                    modifier = Modifier.testTag("${tag}Unit-$key"),
                )
            }
        }
    }
}

/** [content] that shows [hint] in a small bubble when tapped (or hovered with a mouse). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Hint(
    hint: String,
    modifier: Modifier = Modifier,
    picture: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    // Stays until a tap elsewhere: a sentence (or a picture) takes longer than a glance.
    val state = rememberTooltipState(isPersistent = true)
    val scope = rememberCoroutineScope()
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = {
            PlainTooltip {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    picture?.invoke()
                    Text(hint)
                }
            }
        },
        state = state,
        modifier = modifier,
    ) {
        Box(Modifier.clickable { scope.launch { state.show() } }) { content() }
    }
}

/**
 * A number field with a spin button at its right end: its arrows step by [step]
 * (held, they keep stepping); typing still works.
 */
@Composable
fun StepperField(
    label: String,
    value: Double,
    onEdited: (Double) -> Unit,
    modifier: Modifier = Modifier,
    unit: String = "",
    step: Double = 1.0,
    from: Double = -1e9,
    to: Double = 1e9,
    tag: String? = null,
    unitMenu: UnitMenu? = null,
    /** Narrower than the space there is; unspecified: all of it. */
    fieldMaxWidth: Dp = Dp.Unspecified,
    hint: String? = null,
    hintPicture: (@Composable () -> Unit)? = null,
    /** Steps go round (a direction: 345 + 15 = 0) instead of stopping at [to]. */
    wrap: Boolean = false,
    decimals: Int = 1,
) {
    // The cap first: a fill-the-row modifier after it fills only up to the cap.
    val field = if (fieldMaxWidth == Dp.Unspecified) modifier else Modifier.widthIn(max = fieldMaxWidth).then(modifier)
    NumberField(
        label, value, onEdited, field, unit, decimals, from, to, tag, unitMenu, hint, hintPicture,
        onSpin = { v, dir ->
            val next = v + dir * step
            if (wrap) (next % to + to) % to else next.coerceIn(from, to)
        },
    )
}

@Composable
fun SwitchRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().toggleable(checked, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Switch(checked = checked, onCheckedChange = null) // the whole row toggles
        Text(text, Modifier.weight(1f))
    }
}

/** A titled card of fields. */
@Composable
fun Section(
    title: String,
    modifier: Modifier = Modifier,
    icon: DrawableResource? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (title.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (icon != null) {
                    Icon(vectorResource(icon), contentDescription = null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                }
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            content()
        }
    }
}

/** A label over a value (solution details). */
@Composable
fun Detail(label: String, value: String, warn: Boolean = false, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 17.sp, color = if (warn) MaterialTheme.colorScheme.error else Color.Unspecified)
    }
}

/** Fields side by side on wide screens, one per row on phones. */
@Composable
fun Fields(wide: Boolean, vararg fields: @Composable (Modifier) -> Unit) {
    if (wide) {
        fields.toList().chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                pair.forEach { it(Modifier.weight(1f)) }
                if (pair.size == 1) Row(Modifier.weight(1f)) {}
            }
        }
    } else {
        fields.forEach { it(Modifier.fillMaxWidth()) }
    }
}

/** A labelled drop-down of [options] (value to text). */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun <T> ChoiceField(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    androidx.compose.material3.ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }, modifier = modifier) {
        OutlinedTextField(
            value = options.firstOrNull { it.first == selected }?.second ?: "",
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text(label, maxLines = 1) },
            trailingIcon = { androidx.compose.material3.ExposedDropdownMenuDefaults.TrailingIcon(expanded = open) },
            modifier = Modifier
                .menuAnchor(androidx.compose.material3.ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (value, text) ->
                androidx.compose.material3.DropdownMenuItem(text = { Text(text) }, onClick = {
                    open = false
                    onSelect(value)
                })
            }
        }
    }
}

/** A plain text input with a label. */
@Composable
fun TextInput(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tag: String? = null,
) {
    val focus = LocalFocusManager.current
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        modifier = modifier.fillMaxWidth().let { m -> if (tag != null) m.testTag(tag) else m },
    )
}

/** Cancel - title - Save, the top of an editor. */
@Composable
fun EditorBar(title: String, cancel: String, save: String, onCancel: () -> Unit, onSave: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.TextButton(onClick = onCancel) { Text(cancel) }
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        androidx.compose.material3.Button(onClick = onSave, modifier = Modifier.testTag("save")) { Text(save) }
    }
}
