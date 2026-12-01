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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.vetalguru.balcalc.AppModel
import org.vetalguru.balcalc.Quantity
import org.vetalguru.balcalc.core.AirState
import org.vetalguru.balcalc.core.ApiException
import org.vetalguru.balcalc.coreText
import org.vetalguru.balcalc.res.Res
import org.vetalguru.balcalc.res.*

/** A unit's label by its converter key. */
private fun unitLabel(key: String): StringResource = when (key) {
    "mrad" -> Res.string.unit_mrad
    "moa" -> Res.string.unit_moa
    "iphy" -> Res.string.click_smoa
    "cm100m" -> Res.string.click_cm100m
    "m" -> Res.string.unit_m
    "cm" -> Res.string.unit_cm
    "mm" -> Res.string.unit_mm
    "yd" -> Res.string.unit_yd
    "ft" -> Res.string.unit_ft
    "in" -> Res.string.unit_in
    "mps" -> Res.string.unit_mps
    "fps" -> Res.string.unit_fps
    "kmh" -> Res.string.unit_kmh
    "mph" -> Res.string.unit_mph
    "g" -> Res.string.unit_g
    "gr" -> Res.string.unit_gr
    "kg" -> Res.string.unit_kg
    "j" -> Res.string.unit_j
    "ftlbf" -> Res.string.unit_ftlbf
    "hpa" -> Res.string.unit_hpa
    "mmhg" -> Res.string.unit_mmhg
    "inhg" -> Res.string.unit_inhg
    "psi" -> Res.string.unit_psi
    "c" -> Res.string.unit_c
    "f" -> Res.string.unit_f
    else -> Res.string.unit_k
}

private val Quantity.title: StringResource
    get() = when (this) {
        Quantity.ANGLE -> Res.string.conv_angle
        Quantity.LENGTH -> Res.string.conv_length
        Quantity.SPEED -> Res.string.conv_speed
        Quantity.MASS -> Res.string.conv_mass
        Quantity.ENERGY -> Res.string.conv_energy
        Quantity.PRESSURE -> Res.string.conv_pressure
        Quantity.TEMPERATURE -> Res.string.conv_temperature
    }

@Composable
private fun menuOf(keys: List<String>, onPick: (String) -> Unit) = UnitMenu(keys.map { it to stringResource(unitLabel(it)) }, onPick)

/** One value of a quantity in each of its units; the value has its +/- and its unit. */
@Composable
internal fun ConverterTool(onBack: () -> Unit) {
    var quantity by rememberSaveable { mutableStateOf(Quantity.ANGLE) }
    var value by rememberSaveable { mutableDoubleStateOf(1.0) }
    var unit by rememberSaveable { mutableStateOf(Quantity.ANGLE.units.first().key) }
    Column(Modifier.fillMaxSize()) {
        ToolsHeader(stringResource(Res.string.tool_converter), onBack = onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FlowRow(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (q in Quantity.entries) {
                    FilterChip(q == quantity, {
                        if (q != quantity) {
                            quantity = q
                            value = 1.0
                            unit = q.units.first().key
                        }
                    }, { Text(stringResource(q.title)) }, Modifier.testTag("quantity:${q.name.lowercase()}"))
                }
            }
            Section(stringResource(quantity.title)) {
                StepperField(
                    stringResource(Res.string.conv_value), value, { value = it }, Modifier.fillMaxWidth(), stringResource(unitLabel(unit)),
                    step = quantity.step, tag = "convValue", decimals = 4,
                    unitMenu = menuOf(quantity.units.map { it.key }) { nu -> value = quantity.convert(value, unit, nu); unit = nu },
                )
                for (u in quantity.units) {
                    if (u.key == unit) continue
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(unitLabel(u.key)), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        Text(
                            formatNumber(quantity.convert(value, unit, u.key), 4), style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.testTag("conv:${u.key}"),
                        )
                    }
                }
            }
        }
    }
}

/**
 * The air of given conditions (the conditions' by default): its density
 * altitude, density and speed of sound, as the core computes them.
 */
@Composable
internal fun AirTool(model: AppModel, onBack: () -> Unit) {
    val c = model.state.conditions
    var tempC by rememberSaveable { mutableDoubleStateOf(c.temperatureC) }
    var tempUnit by rememberSaveable { mutableStateOf("c") }
    var hpa by rememberSaveable { mutableDoubleStateOf(c.pressureHpa) }
    var pressureUnit by rememberSaveable { mutableStateOf(model.state.prefs.pressureUnit.ifEmpty { "hpa" }) }
    var humidity by rememberSaveable { mutableDoubleStateOf(c.humidityPct) }
    var altUnit by rememberSaveable { mutableStateOf("m") }
    var air by remember { mutableStateOf<AirState?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(tempC, hpa, humidity) {
        delay(150) // while the +/- is held
        try {
            air = model.truing.airState(tempC, hpa, humidity)
            error = null
        } catch (e: ApiException) {
            air = null
            error = e.message
        }
    }
    val t = Quantity.TEMPERATURE
    val p = Quantity.PRESSURE
    Column(Modifier.fillMaxSize()) {
        ToolsHeader(stringResource(Res.string.tool_air), onBack = onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Section(stringResource(Res.string.air_section)) {
                StepperField(
                    stringResource(Res.string.temperature), t.convert(tempC, "c", tempUnit), { tempC = t.convert(it, tempUnit, "c") },
                    Modifier.fillMaxWidth(), stringResource(unitLabel(tempUnit)), step = 1.0, tag = "airTemperature", decimals = 1,
                    unitMenu = menuOf(listOf("c", "f")) { tempUnit = it },
                )
                StepperField(
                    stringResource(Res.string.pressure_station), p.convert(hpa, "hpa", pressureUnit), { hpa = p.convert(it, pressureUnit, "hpa") },
                    Modifier.fillMaxWidth(), stringResource(unitLabel(pressureUnit)), step = if (pressureUnit == "inhg") 0.05 else 1.0,
                    tag = "airPressure", decimals = 2, unitMenu = menuOf(listOf("hpa", "mmhg", "inhg")) { pressureUnit = it },
                )
                StepperField(
                    stringResource(Res.string.humidity), humidity, { humidity = it }, Modifier.fillMaxWidth(), "%",
                    step = 5.0, from = 0.0, to = 100.0, tag = "airHumidity", decimals = 0,
                )
            }
            error?.let { Text(coreText(it), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp).testTag("airError")) }
            val a = air
            Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(Res.string.air_density_altitude), style = MaterialTheme.typography.labelLarge)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            a?.let { formatNumber(kotlin.math.round(Quantity.LENGTH.convert(it.densityAltitudeM, "m", altUnit)) + 0.0, 0) } ?: "—", // + 0.0: no "-0"
                            style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("airDensityAltitude"),
                        )
                        Spacer(Modifier.width(6.dp))
                        UnitPicker(stringResource(unitLabel(altUnit)), menuOf(listOf("m", "ft")) { altUnit = it }, "airDensityAltitude")
                    }
                    if (a != null) {
                        Text(stringResource(Res.string.air_density, formatNumber(a.densityKgM3, 3), formatNumber(a.densityPct, 1)),
                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("airDensity"))
                        Text(stringResource(Res.string.air_sound, formatNumber(a.speedOfSoundMps, 1), stringResource(Res.string.unit_mps)),
                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("airSound"))
                    }
                }
            }
        }
    }
}
