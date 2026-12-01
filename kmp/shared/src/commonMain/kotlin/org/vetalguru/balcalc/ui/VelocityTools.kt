package org.vetalguru.balcalc.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource
import org.vetalguru.balcalc.AppModel
import org.vetalguru.balcalc.ChronographStats
import org.vetalguru.balcalc.LengthUnit
import org.vetalguru.balcalc.SpeedUnit
import org.vetalguru.balcalc.coreText
import org.vetalguru.balcalc.core.ApiException
import org.vetalguru.balcalc.core.MvCalc
import org.vetalguru.balcalc.mradPer
import org.vetalguru.balcalc.res.Res
import org.vetalguru.balcalc.res.*

@Composable
private fun speedMenu(onPick: (SpeedUnit) -> Unit) = UnitMenu(
    listOf(SpeedUnit.MPS.key to stringResource(Res.string.unit_mps), SpeedUnit.FPS.key to stringResource(Res.string.unit_fps)),
) { onPick(SpeedUnit.of(it)) }

@Composable
private fun SpeedUnit.label() = stringResource(if (this == SpeedUnit.FPS) Res.string.unit_fps else Res.string.unit_mps)

/** The big number of a tool's result with its unit menu, and lines under it. */
@Composable
private fun ResultCard(title: String, value: String, unit: String, menu: UnitMenu, tag: String, lines: @Composable () -> Unit = {}) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(value, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, modifier = Modifier.testTag(tag))
                Spacer(Modifier.width(6.dp))
                UnitPicker(unit, menu, tag)
            }
            lines()
        }
    }
}

/**
 * The muzzle velocity from a hit: the range and the elevation that hit
 * give the velocity with which the app's solution has it; applied, it is a
 * velocity-only truing of the pair.
 */
@Composable
internal fun VelocityFromHitTool(model: AppModel, onBack: () -> Unit) {
    var rangeM by rememberSaveable { mutableDoubleStateOf(model.state.conditions.targetRangeM) }
    var rangeUnit by rememberSaveable { mutableStateOf(LengthUnit.M.key) }
    var elevation by rememberSaveable { mutableDoubleStateOf(if (model.state.moa) 10.0 else 3.0) }
    var elevationUnit by rememberSaveable { mutableStateOf(model.state.angleUnit) }
    var speedUnit by rememberSaveable { mutableStateOf(SpeedUnit.MPS.key) }
    var result by remember { mutableStateOf<MvCalc?>(null) }
    // null: not applied; "": applied; else the core's error.
    var applied by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val angleUnits = listOf("mrad" to stringResource(Res.string.unit_mrad), "moa" to stringResource(Res.string.unit_moa))
    // The core takes the elevation in the app's unit.
    val inAppUnit = elevation * mradPer(elevationUnit) / mradPer(model.state.angleUnit)
    LaunchedEffect(rangeM, inAppUnit, model.state.currentProfileId, model.truing.revision) {
        delay(150) // while the +/- is held
        result = try {
            model.truing.mvFromHit(rangeM, inAppUnit)
        } catch (e: ApiException) {
            MvCalc(error = e.message.orEmpty())
        }
    }
    Column(Modifier.fillMaxSize()) {
        ToolsHeader(stringResource(Res.string.tool_velocity), onBack = onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Section(stringResource(Res.string.velocity_hit), icon = Res.drawable.ic_adjust) {
                Text(stringResource(Res.string.velocity_hit_note), color = MaterialTheme.colorScheme.onSurfaceVariant)
                val u = LengthUnit.of(rangeUnit)
                StepperField(
                    stringResource(Res.string.ranging_distance), rangeM / u.metres, { rangeM = it * u.metres }, Modifier.fillMaxWidth(),
                    stringResource(if (u == LengthUnit.YD) Res.string.unit_yd else Res.string.unit_m), step = 10.0, from = 10.0,
                    to = 3000.0 / u.metres, tag = "velocityRange", decimals = 0,
                    unitMenu = UnitMenu(listOf(LengthUnit.M.key to stringResource(Res.string.unit_m), LengthUnit.YD.key to stringResource(Res.string.unit_yd))) {
                        rangeUnit = it
                    },
                )
                StepperField(
                    stringResource(Res.string.velocity_elevation), elevation, { elevation = it }, Modifier.fillMaxWidth(),
                    angleUnits.first { it.first == elevationUnit }.second, step = if (elevationUnit == "moa") 0.25 else 0.1,
                    from = -50.0, to = 200.0, tag = "velocityElevation", decimals = 2,
                    unitMenu = UnitMenu(angleUnits) { nu -> elevation = elevation * mradPer(elevationUnit) / mradPer(nu); elevationUnit = nu },
                )
            }
            val r = result
            val su = SpeedUnit.of(speedUnit)
            if (r != null && !r.ok) {
                Text(coreText(r.error), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp).testTag("velocityError"))
            }
            ResultCard(
                stringResource(Res.string.velocity_result), if (r?.ok == true) formatNumber(r.mvMps / su.mps, 0) else "—",
                su.label(), speedMenu { speedUnit = it.key }, "velocityResult",
            ) {
                if (r?.ok == true) {
                    Text(stringResource(Res.string.velocity_now, formatNumber(r.mvNowMps / su.mps, 0), su.label()), style = MaterialTheme.typography.bodySmall)
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                applied?.let {
                    Text(if (it.isEmpty()) stringResource(Res.string.velocity_applied) else coreText(it), style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f).testTag("velocityApplied"))
                }
                Button(
                    onClick = {
                        val scale = r?.velocityScale ?: return@Button
                        scope.launch { applied = model.truing.applyVelocityScale(scale) ?: "" }
                    },
                    enabled = r?.ok == true, modifier = Modifier.testTag("velocityApply"),
                ) { Text(stringResource(Res.string.velocity_apply)) }
            }
        }
    }
}

/**
 * A string of chronograph velocities: the mean, SD and ES; "To the
 * cartridge" writes them (the mean at the powder temperature now).
 */
@Composable
internal fun ChronographTool(model: AppModel, onBack: () -> Unit) {
    val shots = remember { mutableStateListOf<Double>() }
    var entry by rememberSaveable { mutableDoubleStateOf(800.0) }
    var speedUnit by rememberSaveable { mutableStateOf(SpeedUnit.MPS.key) }
    // null: not saved; "": saved; else the core's error.
    var saved by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val su = SpeedUnit.of(speedUnit)
    val stats = ChronographStats.of(shots)
    Column(Modifier.fillMaxSize()) {
        ToolsHeader(stringResource(Res.string.tool_chrono), onBack = onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Section(stringResource(Res.string.chrono_shots), icon = Res.drawable.ic_speed) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StepperField(
                        stringResource(Res.string.chrono_velocity), entry / su.mps, { entry = it * su.mps }, Modifier.weight(1f),
                        su.label(), step = 1.0, from = 0.0, to = 2000.0 / su.mps, tag = "chronoEntry", decimals = 1,
                        unitMenu = speedMenu { speedUnit = it.key },
                    )
                    OutlinedButton(onClick = { if (entry > 0) shots += entry }, modifier = Modifier.testTag("chronoAdd")) {
                        Icon(vectorResource(Res.drawable.ic_add), stringResource(Res.string.chrono_add))
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    shots.forEachIndexed { i, v ->
                        InputChip(
                            false, { shots.removeAt(i) }, { Text(formatNumber(v / su.mps, 1)) },
                            trailingIcon = { Icon(vectorResource(Res.drawable.ic_close), stringResource(Res.string.delete), Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("chronoShot$i"),
                        )
                    }
                }
            }
            ResultCard(
                stringResource(Res.string.chrono_mean), stats?.let { formatNumber(it.mean / su.mps, 1) } ?: "—",
                su.label(), speedMenu { speedUnit = it.key }, "chronoMean",
            ) {
                if (stats != null) {
                    Text(
                        stringResource(Res.string.chrono_spread, stats.count, formatNumber(stats.sd / su.mps, 1), formatNumber(stats.es / su.mps, 1), su.label()),
                        style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("chronoSpread"),
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                saved?.let {
                    Text(if (it.isEmpty()) stringResource(Res.string.chrono_saved) else coreText(it), style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f).testTag("chronoSaved"))
                }
                Button(
                    onClick = {
                        val s = stats ?: return@Button
                        val id = model.state.currentCartridgeId
                        val c = model.state.conditions
                        scope.launch {
                            saved = if (id <= 0) "Choose a rifle and a cartridge." else model.armory.saveCartridge(
                                model.armory.cartridgeForm(id).copy(
                                    muzzleVelocity = s.mean,
                                    powderReferenceC = if (c.powderFollowsAir) c.temperatureC else c.powderC,
                                    velocitySd = s.sd,
                                    velocityEs = s.es,
                                ),
                            ) ?: ""
                        }
                    },
                    enabled = stats != null && stats.count >= 2, modifier = Modifier.testTag("chronoToCartridge"),
                ) { Text(stringResource(Res.string.chrono_to_cartridge)) }
            }
        }
    }
}
