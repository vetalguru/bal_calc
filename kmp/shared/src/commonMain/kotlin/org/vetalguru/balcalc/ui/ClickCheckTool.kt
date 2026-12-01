package org.vetalguru.balcalc.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.round
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.vetalguru.balcalc.AppModel
import org.vetalguru.balcalc.LengthUnit
import org.vetalguru.balcalc.clickScale
import org.vetalguru.balcalc.core.RifleForm
import org.vetalguru.balcalc.coreText
import org.vetalguru.balcalc.loadOr
import org.vetalguru.balcalc.res.Res
import org.vetalguru.balcalc.res.*

/**
 * A turret's click checked on a tall target: the clicks dialled, the range
 * and how far apart the hits came give what a click really turns; applied,
 * the current rifle's scope keeps it and the solution counts by it.
 */
@Composable
internal fun ClickCheckTool(model: AppModel, onBack: () -> Unit) {
    val rifleId = model.state.currentRifleId
    var form by remember { mutableStateOf<RifleForm?>(null) }
    var revision by remember { mutableStateOf(0) }
    LaunchedEffect(rifleId, revision) { form = if (rifleId > 0) loadOr(null) { model.armory.rifleForm(rifleId) } else null }
    var windage by rememberSaveable { mutableStateOf(false) }
    var clicks by rememberSaveable { mutableDoubleStateOf(50.0) }
    var distanceM by rememberSaveable { mutableDoubleStateOf(100.0) }
    var distanceUnit by rememberSaveable { mutableStateOf(LengthUnit.M.key) }
    var shiftM by rememberSaveable { mutableDoubleStateOf(0.5) }
    var shiftUnit by rememberSaveable { mutableStateOf(LengthUnit.CM.key) }
    // null: not applied; "": applied; else the core's error.
    var applied by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val f = form
    Column(Modifier.fillMaxSize()) {
        ToolsHeader(stringResource(Res.string.tool_clicks), onBack = onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (f == null) {
                Text(stringResource(Res.string.choose_pair), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp).testTag("clicksNoRifle"))
                return@Column
            }
            val units = f.clickUnits
            val nominal = if (windage && f.clickValueHorizontal > 0) f.clickValueHorizontal else f.clickValue
            val unitText = clickUnitText(units)
            Section(stringResource(Res.string.tool_clicks), icon = Res.drawable.ic_scope) {
                Text(stringResource(Res.string.clicks_how), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!windage, { windage = false; applied = null }, { Text(stringResource(Res.string.clicks_elevation)) }, Modifier.testTag("turretElevation"))
                    FilterChip(windage, { windage = true; applied = null }, { Text(stringResource(Res.string.clicks_windage)) }, Modifier.testTag("turretWindage"))
                }
                Text(stringResource(Res.string.clicks_nominal, formatNumber(nominal, 4), unitText), modifier = Modifier.testTag("clicksNominal"))
                StepperField(
                    stringResource(Res.string.clicks_count), clicks, { clicks = it }, Modifier.fillMaxWidth(),
                    step = 1.0, from = 1.0, to = 1000.0, tag = "clicksCount", decimals = 0,
                )
                val du = LengthUnit.of(distanceUnit)
                StepperField(
                    stringResource(Res.string.clicks_distance), distanceM / du.metres, { distanceM = it * du.metres }, Modifier.fillMaxWidth(),
                    stringResource(if (du == LengthUnit.YD) Res.string.unit_yd else Res.string.unit_m), step = 5.0, from = 1.0, to = 1000.0 / du.metres,
                    tag = "clicksDistance", decimals = 0,
                    unitMenu = UnitMenu(listOf(LengthUnit.M.key to stringResource(Res.string.unit_m), LengthUnit.YD.key to stringResource(Res.string.unit_yd))) {
                        distanceUnit = it
                    },
                )
                val su = LengthUnit.of(shiftUnit)
                StepperField(
                    stringResource(Res.string.clicks_shift), shiftM / su.metres, { shiftM = it * su.metres }, Modifier.fillMaxWidth(),
                    stringResource(if (su == LengthUnit.IN) Res.string.unit_in else Res.string.unit_cm),
                    step = if (su == LengthUnit.IN) 0.25 else 0.5, from = 0.0, to = 1000.0, tag = "clicksShift", decimals = 2,
                    unitMenu = UnitMenu(listOf(LengthUnit.CM.key to stringResource(Res.string.unit_cm), LengthUnit.IN.key to stringResource(Res.string.unit_in))) {
                        shiftUnit = it
                    },
                )
            }
            val scale = clickScale(clicks, shiftM, distanceM, nominal * radPer(units))
            Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(Res.string.clicks_result), style = MaterialTheme.typography.labelLarge)
                    Text(
                        scale?.let { "${formatNumber(nominal * it, 4)} $unitText" } ?: "—",
                        style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("clicksResult"),
                    )
                    if (scale != null) {
                        val pct = round(abs(scale - 1) * 1000) / 10
                        Text(
                            when {
                                pct == 0.0 -> stringResource(Res.string.clicks_exact)
                                scale > 1 -> stringResource(Res.string.clicks_more, formatNumber(pct, 1))
                                else -> stringResource(Res.string.clicks_less, formatNumber(pct, 1))
                            },
                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("clicksVerdict"),
                        )
                    }
                    val now = if (windage) f.windageClickScale else f.elevationClickScale
                    if (now != 1.0) Text(stringResource(Res.string.clicks_now, formatNumber(now, 4)), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("clicksNow"))
                }
            }
            applied?.let {
                Text(if (it.isEmpty()) stringResource(Res.string.clicks_applied) else coreText(it), style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp).testTag("clicksApplied"))
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                fun save(value: Double) = scope.launch {
                    val edited = if (windage) f.copy(windageClickScale = value) else f.copy(elevationClickScale = value)
                    applied = model.armory.saveRifle(edited) ?: ""
                    revision++
                }
                val now = if (windage) f.windageClickScale else f.elevationClickScale
                if (now != 1.0) TextButton(onClick = { save(1.0) }, modifier = Modifier.testTag("clicksReset")) { Text(stringResource(Res.string.clicks_reset)) }
                Button(onClick = { scale?.let { save(round(it * 10000) / 10000) } }, enabled = scale != null, modifier = Modifier.testTag("clicksApply")) {
                    Text(stringResource(Res.string.clicks_apply))
                }
            }
        }
    }
}
