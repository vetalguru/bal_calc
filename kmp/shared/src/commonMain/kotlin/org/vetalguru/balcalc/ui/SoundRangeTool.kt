package org.vetalguru.balcalc.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.time.TimeSource
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource
import org.vetalguru.balcalc.AppModel
import org.vetalguru.balcalc.LengthUnit
import org.vetalguru.balcalc.core.ApiException
import org.vetalguru.balcalc.core.SoundRange
import org.vetalguru.balcalc.coreText
import org.vetalguru.balcalc.res.Res
import org.vetalguru.balcalc.res.*

/**
 * The range by the sound of a hit on steel: a tap at the shot and one at
 * the clang (or the time typed); the bullet's flight and the sound's way
 * back add up to it. Times can be taken more than once: their mean counts.
 */
@Composable
internal fun SoundRangeTool(model: AppModel, onBack: () -> Unit, onSolve: () -> Unit) {
    var delayS by rememberSaveable { mutableDoubleStateOf(2.0) }
    val times = remember { mutableStateListOf<Double>() }
    var start by remember { mutableStateOf<TimeSource.Monotonic.ValueTimeMark?>(null) }
    var rangeUnit by rememberSaveable { mutableStateOf(LengthUnit.M.key) }
    var result by remember { mutableStateOf<SoundRange?>(null) }
    val used = if (times.isEmpty()) delayS else times.average()
    LaunchedEffect(used, model.state.currentProfileId) {
        delay(150) // while the +/- is held
        result = try {
            model.truing.rangeFromSound(used)
        } catch (e: ApiException) {
            SoundRange(error = e.message.orEmpty())
        }
    }
    val sec = stringResource(Res.string.unit_s)
    Column(Modifier.fillMaxSize()) {
        ToolsHeader(stringResource(Res.string.tool_sound), onBack = onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Section(stringResource(Res.string.sound_timing), icon = Res.drawable.ic_timer) {
                Text(stringResource(Res.string.sound_how), color = MaterialTheme.colorScheme.onSurfaceVariant)
                val running = start != null
                Button(
                    onClick = {
                        val mark = start
                        if (mark == null) {
                            start = TimeSource.Monotonic.markNow()
                        } else {
                            val s = mark.elapsedNow().inWholeMilliseconds / 1000.0
                            start = null
                            delayS = s
                            times += s
                        }
                    },
                    colors = if (running) ButtonDefaults.buttonColors(MaterialTheme.colorScheme.tertiary) else ButtonDefaults.buttonColors(),
                    modifier = Modifier.fillMaxWidth().height(72.dp).testTag("soundTimer"),
                ) {
                    Text(
                        stringResource(if (running) Res.string.sound_hit else Res.string.sound_shot),
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StepperField(
                        stringResource(Res.string.sound_delay), delayS, { delayS = it }, Modifier.weight(1f), sec,
                        step = 0.05, from = 0.0, to = 30.0, tag = "soundDelay", decimals = 2,
                    )
                    OutlinedButton(onClick = { if (delayS > 0) times += delayS }, modifier = Modifier.testTag("soundAdd")) {
                        Icon(vectorResource(Res.drawable.ic_add), stringResource(Res.string.sound_add))
                    }
                }
                if (times.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        times.forEachIndexed { i, t ->
                            InputChip(
                                false, { times.removeAt(i) }, { Text("${formatNumber(t, 2)} $sec") },
                                trailingIcon = { Icon(vectorResource(Res.drawable.ic_close), stringResource(Res.string.delete), Modifier.size(16.dp)) },
                                modifier = Modifier.testTag("soundTime$i"),
                            )
                        }
                    }
                }
            }
            val r = result
            val u = LengthUnit.of(rangeUnit)
            val unitText = stringResource(if (u == LengthUnit.YD) Res.string.unit_yd else Res.string.unit_m)
            if (r != null && !r.ok) {
                Text(coreText(r.error), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp).testTag("soundError"))
            }
            Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(Res.string.ranging_range_result), style = MaterialTheme.typography.labelLarge)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (r?.ok == true) formatNumber((r.rangeM / u.metres).roundToInt().toDouble(), 0) else "—",
                            style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("soundResult"),
                        )
                        Spacer(Modifier.width(6.dp))
                        UnitPicker(
                            unitText,
                            UnitMenu(listOf(LengthUnit.M.key to stringResource(Res.string.unit_m), LengthUnit.YD.key to stringResource(Res.string.unit_yd))) {
                                rangeUnit = it
                            },
                            "soundResult",
                        )
                    }
                    if (r?.ok == true) {
                        if (times.size > 1) Text(stringResource(Res.string.sound_mean, times.size, formatNumber(used, 2), sec), style = MaterialTheme.typography.bodySmall)
                        Text(stringResource(Res.string.sound_parts, formatNumber(r.flightS, 2), formatNumber(r.soundS, 2), sec), style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.testTag("soundParts"))
                        Text(stringResource(Res.string.sound_error, formatNumber((r.metresPerTenth / u.metres).roundToInt().toDouble(), 0), unitText, sec),
                            style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("soundErrorPerTenth"))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.End) {
                Button(
                    onClick = {
                        val m = r?.takeIf { it.ok }?.rangeM ?: return@Button
                        model.updateConditions { it.copy(targetRangeM = m.roundToInt().toDouble().coerceIn(10.0, 3000.0)) }
                        onSolve()
                    },
                    enabled = r?.ok == true, modifier = Modifier.testTag("soundToSolution"),
                ) {
                    Icon(vectorResource(Res.drawable.ic_my_location), null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(Res.string.ranging_to_solution))
                }
            }
        }
    }
}
