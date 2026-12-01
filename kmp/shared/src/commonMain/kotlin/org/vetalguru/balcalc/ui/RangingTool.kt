package org.vetalguru.balcalc.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource
import org.vetalguru.balcalc.AppModel
import org.vetalguru.balcalc.LengthUnit
import org.vetalguru.balcalc.RangingPresets
import org.vetalguru.balcalc.mradPer
import org.vetalguru.balcalc.rangeFromReticle
import org.vetalguru.balcalc.res.Res
import org.vetalguru.balcalc.res.*
import org.vetalguru.balcalc.reticleScale
import org.vetalguru.balcalc.sizeFromReticle

/** A length's step on the +/- buttons and its decimals, by unit. */
private fun LengthUnit.step(range: Boolean): Pair<Double, Int> = when {
    range -> 10.0 to 0
    this == LengthUnit.M || this == LengthUnit.YD -> 0.05 to 2
    this == LengthUnit.CM -> 5.0 to 0
    else -> 1.0 to 0
}

private val LengthUnit.label: StringResource
    get() = when (this) {
        LengthUnit.M -> Res.string.unit_m
        LengthUnit.CM -> Res.string.unit_cm
        LengthUnit.YD -> Res.string.unit_yd
        LengthUnit.IN -> Res.string.unit_in
    }

@Composable
private fun lengthMenu(units: List<LengthUnit>, onPick: (LengthUnit) -> Unit) =
    UnitMenu(units.map { it.key to stringResource(it.label) }) { onPick(LengthUnit.of(it)) }

@Composable
private fun presetName(key: String) = stringResource(
    when (key) {
        "person" -> Res.string.ranging_person
        "chest" -> Res.string.ranging_chest
        "head" -> Res.string.ranging_head
        "a4" -> Res.string.ranging_a4
        else -> Res.string.ranging_ipsc
    },
)

/**
 * Range from the reticle (a thing of known size, how much of the reticle
 * it takes) or, with [sizing], its size from the range. Every number has
 * its +/- and its units; a second-plane reticle counts the magnification.
 */
@Composable
internal fun RangingTool(model: AppModel, sizing: Boolean, onSizing: (Boolean) -> Unit, onBack: () -> Unit, onSolve: () -> Unit) {
    val sol = model.solution
    val sfp = sol.focalPlane == "sfp" && sol.magnification > 0
    var sizeM by rememberSaveable { mutableDoubleStateOf(0.5) }
    var sizeUnit by rememberSaveable { mutableStateOf(LengthUnit.M.key) }
    var rangeM by rememberSaveable { mutableDoubleStateOf(model.state.conditions.targetRangeM) }
    var rangeUnit by rememberSaveable { mutableStateOf(LengthUnit.M.key) }
    var reading by rememberSaveable { mutableDoubleStateOf(1.0) }
    var readingUnit by rememberSaveable { mutableStateOf(model.state.angleUnit) }
    var mag by rememberSaveable { mutableDoubleStateOf(sol.magnification) }
    var resultUnit by rememberSaveable { mutableStateOf(LengthUnit.M.key) }
    val scale = reticleScale(sol.focalPlane, sol.subtensionScale, sol.magnification, mag)
    val angleUnits = listOf("mrad" to stringResource(Res.string.unit_mrad), "moa" to stringResource(Res.string.unit_moa))
    val angleLabel = angleUnits.first { it.first == readingUnit }.second

    Column(Modifier.fillMaxSize()) {
        ToolsHeader(stringResource(if (sizing) Res.string.tool_sizing else Res.string.tool_ranging), onBack = onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!sizing, { onSizing(false) }, { Text(stringResource(Res.string.ranging_mode_range)) }, Modifier.testTag("modeRange"))
                FilterChip(sizing, { onSizing(true) }, { Text(stringResource(Res.string.ranging_mode_size)) }, Modifier.testTag("modeSize"))
            }
            if (!sizing) {
                Section(stringResource(Res.string.ranging_target), icon = Res.drawable.ic_adjust) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for ((key, m) in RangingPresets) {
                            FilterChip(kotlin.math.abs(sizeM - m) < 1e-9, { sizeM = m }, { Text(presetName(key)) }, Modifier.testTag("preset:$key"))
                        }
                    }
                    val u = LengthUnit.of(sizeUnit)
                    val (step, decimals) = u.step(range = false)
                    StepperField(
                        stringResource(Res.string.ranging_size), sizeM / u.metres, { sizeM = it * u.metres }, Modifier.fillMaxWidth(),
                        stringResource(u.label), step = step, from = 0.0, to = 1000.0 / u.metres, tag = "rangingSize", decimals = decimals,
                        unitMenu = lengthMenu(LengthUnit.entries) { sizeUnit = it.key },
                    )
                }
            } else {
                Section(stringResource(Res.string.ranging_distance), icon = Res.drawable.ic_straighten) {
                    val u = LengthUnit.of(rangeUnit)
                    StepperField(
                        stringResource(Res.string.ranging_distance), rangeM / u.metres, { rangeM = it * u.metres }, Modifier.fillMaxWidth(),
                        stringResource(u.label), step = 10.0, from = 0.0, to = 5000.0 / u.metres, tag = "rangingRange", decimals = 0,
                        unitMenu = lengthMenu(listOf(LengthUnit.M, LengthUnit.YD)) { rangeUnit = it.key },
                    )
                }
            }
            Section(stringResource(Res.string.ranging_in_reticle), icon = Res.drawable.ic_scope) {
                StepperField(
                    stringResource(Res.string.ranging_reads), reading, { reading = it }, Modifier.fillMaxWidth(), angleLabel,
                    step = if (readingUnit == "moa") 0.25 else 0.1, from = 0.0, to = 100.0, tag = "rangingReading", decimals = 2,
                    unitMenu = UnitMenu(angleUnits) { u -> reading = reading * mradPer(readingUnit) / mradPer(u); readingUnit = u },
                )
                if (sfp) {
                    StepperField(
                        stringResource(Res.string.ranging_magnification), mag, { mag = it }, Modifier.fillMaxWidth(), "×",
                        step = 1.0, from = sol.minMagnification.takeIf { it > 0 } ?: 1.0,
                        to = sol.maxMagnification.takeIf { it > 0 } ?: 100.0, tag = "rangingMag", decimals = 1,
                        hint = stringResource(Res.string.ranging_sfp_hint),
                    )
                }
            }
            val u = LengthUnit.of(resultUnit)
            val result = if (sizing) sizeFromReticle(rangeM, reading, readingUnit, scale) else rangeFromReticle(sizeM, reading, readingUnit, scale)
            val units = if (sizing) LengthUnit.entries else listOf(LengthUnit.M, LengthUnit.YD)
            Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(if (sizing) Res.string.ranging_size_result else Res.string.ranging_range_result), style = MaterialTheme.typography.labelLarge)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val decimals = if (sizing) u.step(range = false).second.coerceAtLeast(1) else 0
                        Text(
                            result?.let { formatNumber(it / u.metres, decimals) } ?: "—",
                            style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("rangingResult"),
                        )
                        Spacer(Modifier.width(6.dp))
                        UnitPicker(stringResource(u.label), lengthMenu(units) { resultUnit = it.key }, "rangingResult")
                    }
                    if (sfp && scale != 1.0) {
                        Text(stringResource(Res.string.ranging_sfp_note, formatNumber(scale, 2)), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (!sizing) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.End) {
                    Button(
                        onClick = {
                            val r = result ?: return@Button
                            model.updateConditions { it.copy(targetRangeM = r.roundToInt().toDouble().coerceIn(10.0, 3000.0)) }
                            onSolve()
                        },
                        enabled = result != null, modifier = Modifier.testTag("rangingToSolution"),
                    ) {
                        Icon(vectorResource(Res.drawable.ic_my_location), null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(Res.string.ranging_to_solution))
                    }
                }
            }
        }
    }
}
