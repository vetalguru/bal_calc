package org.vetalguru.balcalc.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource
import org.vetalguru.balcalc.AppModel
import org.vetalguru.balcalc.BackHandler
import org.vetalguru.balcalc.res.Res
import org.vetalguru.balcalc.res.*

/** The open page of the Tools tab, so Back can close it first. */
class ToolsNav {
    internal var page by mutableStateOf(ToolsPage.List)
    /** The reticle tool's mode: the size from the range instead of the range from the size. */
    internal var sizing by mutableStateOf(false)
}

internal enum class ToolsPage { List, Settings, Group, Ranging, Velocity, Chronograph, Converter, Air, Sound, Clicks }

/**
 * The Tools tab: small calculations for the range and for getting ready,
 * by kind; the settings behind the gear in its header.
 */
@Composable
fun ToolsScreen(model: AppModel, nav: ToolsNav, onSolve: () -> Unit) {
    BackHandler(nav.page != ToolsPage.List) { nav.page = ToolsPage.List }
    when (nav.page) {
        ToolsPage.List -> ToolList(model, nav)
        ToolsPage.Settings -> Column(Modifier.fillMaxSize()) {
            ToolsHeader(stringResource(Res.string.nav_settings), onBack = { nav.page = ToolsPage.List })
            SettingsScreen(model)
        }
        ToolsPage.Group -> GroupScreen(model, onBack = { nav.page = ToolsPage.List })
        ToolsPage.Clicks -> ClickCheckTool(model, onBack = { nav.page = ToolsPage.List })
        ToolsPage.Sound -> SoundRangeTool(model, onBack = { nav.page = ToolsPage.List }, onSolve = onSolve)
        ToolsPage.Converter -> ConverterTool(onBack = { nav.page = ToolsPage.List })
        ToolsPage.Air -> AirTool(model, onBack = { nav.page = ToolsPage.List })
        ToolsPage.Velocity -> VelocityFromHitTool(model, onBack = { nav.page = ToolsPage.List })
        ToolsPage.Chronograph -> ChronographTool(model, onBack = { nav.page = ToolsPage.List })
        ToolsPage.Ranging -> RangingTool(model, nav.sizing, { nav.sizing = it }, onBack = { nav.page = ToolsPage.List }, onSolve = onSolve)
    }
}

@Composable
private fun ToolList(model: AppModel, nav: ToolsNav) {
    var dialog by remember { mutableStateOf<String?>(null) }
    val c = model.state.conditions
    Column(Modifier.fillMaxSize()) {
        ToolsHeader(stringResource(Res.string.nav_tools)) {
            IconButton(onClick = { nav.page = ToolsPage.Settings }, modifier = Modifier.testTag("toolsSettings")) {
                Icon(vectorResource(Res.drawable.ic_settings), stringResource(Res.string.nav_settings))
            }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Section(stringResource(Res.string.tools_range), icon = Res.drawable.ic_straighten) {
                ToolRow(Res.drawable.ic_straighten, stringResource(Res.string.tool_ranging), stringResource(Res.string.tool_ranging_note), "toolRanging") {
                    nav.sizing = false
                    nav.page = ToolsPage.Ranging
                }
                ToolRow(Res.drawable.ic_adjust, stringResource(Res.string.tool_sizing), stringResource(Res.string.tool_sizing_note), "toolSizing") {
                    nav.sizing = true
                    nav.page = ToolsPage.Ranging
                }
                ToolRow(Res.drawable.ic_timer, stringResource(Res.string.tool_sound), stringResource(Res.string.tool_sound_note), "toolSound") {
                    nav.page = ToolsPage.Sound
                }
            }
            Section(stringResource(Res.string.tools_at_range), icon = Res.drawable.ic_my_location) {
                ToolRow(Res.drawable.ic_image, stringResource(Res.string.group_title), stringResource(Res.string.tool_group_note), "toolGroup") {
                    nav.page = ToolsPage.Group
                }
                ToolRow(Res.drawable.ic_timer, stringResource(Res.string.target_speed), stringResource(Res.string.tool_stopwatch_note), "toolStopwatch") {
                    dialog = "stopwatch"
                }
            }
            Section(stringResource(Res.string.tools_bullet), icon = Res.drawable.ic_bullet) {
                ToolRow(Res.drawable.ic_speed, stringResource(Res.string.tool_velocity), stringResource(Res.string.tool_velocity_note), "toolVelocity") {
                    nav.page = ToolsPage.Velocity
                }
                ToolRow(Res.drawable.ic_scatter_plot, stringResource(Res.string.tool_chrono), stringResource(Res.string.tool_chrono_note), "toolChrono") {
                    nav.page = ToolsPage.Chronograph
                }
                ToolRow(Res.drawable.ic_calculate, stringResource(Res.string.bc_calc), stringResource(Res.string.tool_bc_note), "toolBc") {
                    dialog = "bc"
                }
            }
            Section(stringResource(Res.string.scope), icon = Res.drawable.ic_scope) {
                ToolRow(Res.drawable.ic_scope, stringResource(Res.string.tool_clicks), stringResource(Res.string.tool_clicks_note), "toolClicks") {
                    nav.page = ToolsPage.Clicks
                }
                ToolRow(Res.drawable.ic_straighten, stringResource(Res.string.calc_sight_title), stringResource(Res.string.tool_sight_note), "toolSight") {
                    dialog = "sight"
                }
            }
            Section(stringResource(Res.string.tools_air_units), icon = Res.drawable.ic_air) {
                ToolRow(Res.drawable.ic_landscape, stringResource(Res.string.tool_air), stringResource(Res.string.tool_air_note), "toolAir") {
                    nav.page = ToolsPage.Air
                }
                ToolRow(Res.drawable.ic_compare_arrows, stringResource(Res.string.tool_converter), stringResource(Res.string.tool_converter_note), "toolConverter") {
                    nav.page = ToolsPage.Converter
                }
            }
        }
    }
    when (dialog) {
        "bc" -> BcCalculatorDialog(model) { dialog = null }
        "stopwatch" -> StopwatchDialog(c.targetRangeM, onDismiss = { dialog = null }) { mps ->
            dialog = null
            model.updateConditions { it.copy(targetSpeedMps = mps) }
        }
        "sight" -> SightHeightCalculator(0.0, onUse = { cm ->
            dialog = null
            // Into the current rifle, as from its mount.
            val rifle = model.state.currentRifleId
            if (rifle > 0) model.act { model.armory.saveRifle(model.armory.rifleForm(rifle).copy(sightHeightCm = cm)) }
        }, onDismiss = { dialog = null })
    }
}

/** A page's title row: Back when it has one, the title, its actions at the end. */
@Composable
internal fun ToolsHeader(title: String, onBack: (() -> Unit)? = null, actions: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("toolsBack")) {
                Icon(vectorResource(Res.drawable.ic_arrow_back), stringResource(Res.string.back))
            }
        } else {
            Spacer(Modifier.width(12.dp))
        }
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        actions()
    }
}

/** A tool in the list: its icon, name and what it does; a tap opens it. */
@Composable
private fun ToolRow(icon: DrawableResource, title: String, note: String, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(vectorResource(icon), null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(vectorResource(Res.drawable.ic_chevron_right), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
