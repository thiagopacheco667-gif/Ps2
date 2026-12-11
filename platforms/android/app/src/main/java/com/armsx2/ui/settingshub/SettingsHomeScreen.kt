package com.armsx2.ui.settingshub

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.armsx2.ui.nexus.nexusGlassCard
import androidx.lifecycle.viewmodel.compose.viewModel
import com.armsx2.R
import com.armsx2.i18n.str
import com.armsx2.navigation.AppRoute
import com.armsx2.navigation.SettingsCategory
import com.armsx2.navigation.UiNavigator
import com.armsx2.ui.common.rememberInitialFocusRequester
import com.armsx2.ui.nexus.NexusDivider
import com.armsx2.ui.nexus.NexusIconButton
import com.armsx2.ui.nexus.NexusPillCard
import com.armsx2.ui.nexus.NexusRow
import com.armsx2.ui.nexus.NexusTone
import com.armsx2.ui.nexus.NexusSectionHeader

/**
 * Nexus2 "Ajustes": one line per category, each opening its own page. The pages are the existing
 * settings tabs, grouped ([SettingsGroup]); System and Performance & diagnostics also reach the
 * file managers and the live diagnostics. The current profile sits at the bottom.
 */
@Composable
fun SettingsHomeScreen(viewModel: SettingsViewModel = viewModel()) {
    val colors = MaterialTheme.colorScheme
    // Global values, for the "current profile" line.
    LaunchedEffect(Unit) { viewModel.load(SettingsCategory.Graphics, null) }
    val firstFocus = rememberInitialFocusRequester()
    fun openGroup(g: SettingsGroup) =
        UiNavigator.openFrom(AppRoute.Settings(category = g.categories.first { it != SettingsCategory.Info }, group = g.name))

    Box(Modifier.fillMaxSize().background(com.armsx2.ui.nexus.Ps2NightBrush).windowInsetsPadding(WindowInsets.statusBars), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.fillMaxSize().widthIn(max = 840.dp).verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("NEXUS2", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 3.sp, color = colors.primary)
                    Text(str("nexus.nav.settings"), fontSize = 28.sp, fontWeight = FontWeight.Light, letterSpacing = 1.sp, color = colors.onBackground)
                }
                NexusIconButton(R.drawable.ic_nx_search, str("action.search")) {
                    // Settings search lives on the settings page; open it there.
                    UiNavigator.openFrom(AppRoute.Settings(SettingsCategory.Graphics))
                    SettingsSearchLauncher.pending = true
                }
            }
            Spacer(Modifier.size(14.dp))
            // Nexus2: one pill card per category, each in its own tone of the live theme (see NexusPillCard),
            // rising in one after the other.
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NexusPillCard(str("nexus.settings.group.graphics"), Modifier.focusRequester(firstFocus), description = str("nexus.settings.graphics.desc"),
                    icon = R.drawable.ic_nx_texture, tone = SettingsGroup.Graphics.tone(), enterDelayMs = 0,
                    onClick = { openGroup(SettingsGroup.Graphics) })
                NexusPillCard(str("nexus.settings.group.emulation"), description = str("nexus.settings.emulation.desc"),
                    icon = R.drawable.ic_nx_pulse, tone = SettingsGroup.Emulation.tone(), enterDelayMs = 45,
                    onClick = { openGroup(SettingsGroup.Emulation) })
                NexusPillCard(str("nexus.settings.group.audio"), description = str("nexus.settings.audio.desc"),
                    icon = R.drawable.ic_nx_audio, tone = SettingsGroup.Audio.tone(), enterDelayMs = 90,
                    onClick = { openGroup(SettingsGroup.Audio) })
                NexusPillCard(str("nexus.settings.group.controls"), description = str("nexus.settings.controls.desc"),
                    icon = R.drawable.ic_nx_pad, tone = SettingsGroup.Controls.tone(), enterDelayMs = 135,
                    onClick = { openGroup(SettingsGroup.Controls) })
                NexusPillCard(str("nexus.settings.group.system"), description = str("nexus.settings.system.desc"),
                    icon = R.drawable.ic_nx_folder, tone = SettingsGroup.System.tone(), enterDelayMs = 180,
                    onClick = { UiNavigator.openFrom(AppRoute.Tools) })
                NexusPillCard(str("nexus.settings.group.diagnostics"), description = str("nexus.settings.diagnostics.desc"),
                    icon = R.drawable.ic_nx_gauge, tone = SettingsGroup.Diagnostics.tone(), enterDelayMs = 225,
                    onClick = { UiNavigator.openFrom(AppRoute.Diagnostics) })
                NexusPillCard("Nexus Performance", description = str("bench.entry.desc"),
                    icon = R.drawable.ic_nx_rocket, tone = NexusTone.Primary, enterDelayMs = 270,
                    onClick = { UiNavigator.openFrom(AppRoute.NexusPerformance) })
                NexusPillCard(str("nexus.about.title"), description = str("nexus.about.row.desc"),
                    icon = R.drawable.ic_nx_pulse, tone = NexusTone.Muted, enterDelayMs = 315,
                    onClick = { UiNavigator.openFrom(AppRoute.About) })
            }

            NexusSectionHeader(str("nexus.settings.profile"))
            val profile = str(com.armsx2.ui.settings.currentProfileKey(viewModel.settings.value))
            Column(Modifier.padding(horizontal = 16.dp)) {
                NexusPillCard(str("nexus.settings.profile.current"), description = profile,
                    icon = R.drawable.ic_nx_rocket, tone = NexusTone.Primary, enterDelayMs = 360,
                    onClick = { UiNavigator.openFrom(AppRoute.Profile) })
            }
        }
    }
}

/** Lets the Ajustes page ask the settings screen to open its search once it is up. */
internal object SettingsSearchLauncher {
    @Volatile var pending: Boolean = false
}

/** Nexus2: the global one-tap profile page (Compatibility / Balanced / Performance / Custom),
 *  plus the sharp-image and motion-blur switches. Written to the global settings. */
@Composable
fun ProfileScreen(onBack: () -> Unit, viewModel: SettingsViewModel = viewModel()) {
    val colors = MaterialTheme.colorScheme
    LaunchedEffect(Unit) { viewModel.load(SettingsCategory.Graphics, null) }
    Box(Modifier.fillMaxSize().background(com.armsx2.ui.nexus.Ps2NightBrush).windowInsetsPadding(WindowInsets.statusBars), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.fillMaxSize().widthIn(max = 840.dp).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                NexusIconButton(R.drawable.ic_nx_back, str("nexus.common.back"), onClick = onBack)
                Spacer(Modifier.size(14.dp))
                Text(str("nexus.settings.profile"), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
            }
            Text(str("nexus.settings.profile.intro"), fontSize = 14.sp, lineHeight = 20.sp, color = colors.onSurfaceVariant)
            Spacer(Modifier.size(12.dp))
            com.armsx2.ui.settings.QuickProfilesSection(viewModel.settings.value) { com.armsx2.ui.InGameOverlay.saveSettings(it) }
        }
    }
}
