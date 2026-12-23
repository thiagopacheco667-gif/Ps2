package com.armsx2.ui.settingshub

import com.armsx2.ui.nexus.ajBackground
import com.armsx2.ui.nexus.ajNight
import com.armsx2.ui.nexus.ajType
import androidx.compose.foundation.background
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
import androidx.lifecycle.viewmodel.compose.viewModel
import com.armsx2.R
import com.armsx2.i18n.str
import com.armsx2.navigation.AppRoute
import com.armsx2.navigation.SettingsCategory
import com.armsx2.navigation.UiNavigator
import com.armsx2.ui.common.rememberInitialFocusRequester
import com.armsx2.ui.nexus.Aj
import com.armsx2.ui.nexus.AjCard
import com.armsx2.ui.nexus.AjIconButton
import com.armsx2.ui.nexus.AjLabel
import com.armsx2.ui.nexus.AjPill
import com.armsx2.ui.nexus.AjRow
import com.armsx2.ui.nexus.AjText
import com.armsx2.ui.nexus.NexusIconButton

/**
 * Nexus2 "Ajustes", as the approved editor draws it (owner, 19/12; app 20/12): the graphics profile first, then the game's
 * sections (Gráficos, Emulação, Áudio, Controles) and the device's (Sistema e arquivos, Desempenho, Sobre), each a row in
 * a glass card with a drawn icon and up to two lines of description. Desempenho gathers what was split in two
 * (on-screen numbers, live diagnostics and the device test); Sistema e arquivos holds the App and Network pages and the
 * file managers.
 */
@Composable
fun SettingsHomeScreen(viewModel: SettingsViewModel = viewModel()) {
    // Global values, for the profile's pill.
    LaunchedEffect(Unit) { viewModel.load(SettingsCategory.Graphics, null) }
    val firstFocus = rememberInitialFocusRequester()
    Box(Modifier.fillMaxSize().ajBackground().windowInsetsPadding(WindowInsets.statusBars), contentAlignment = Alignment.TopCenter) {
        SettingsHomeContent(
            profile = str(com.armsx2.ui.settings.currentProfileKey(viewModel.settings.value)),
            firstFocus = Modifier.focusRequester(firstFocus),
        )
    }
}

/** The list itself, without the status bar (the editor × app test draws it under the editor's 34 px bar). */
@Composable
internal fun SettingsHomeContent(profile: String, firstFocus: Modifier = Modifier) {
    fun openGroup(g: SettingsGroup) =
        UiNavigator.openFrom(AppRoute.Settings(category = g.categories.first { it != SettingsCategory.Info }, group = g.name))
    AjText {
        Column(Modifier.fillMaxSize().widthIn(max = 840.dp).verticalScroll(rememberScrollState()).padding(bottom = 110.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 16.dp, top = 18.dp), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text("NEXUS 2", fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        letterSpacing = 3.sp, color = Aj.Blue, lineHeight = 16.sp)
                    Text(str("nexus.nav.settings"), fontSize = 30.sp, fontWeight = FontWeight.Light, lineHeight = 34.5.sp, letterSpacing = 0.3.sp, color = Aj.Text)
                }
                AjIconButton(R.drawable.ic_aj_search, str("nexus.settings.searchAll")) {
                    // Settings search lives on the settings page; open it there.
                    UiNavigator.openFrom(AppRoute.Settings(SettingsCategory.Graphics))
                    SettingsSearchLauncher.pending = true
                }
            }
            Spacer(Modifier.size(18.dp))
            AjCard(Modifier.padding(horizontal = 12.dp)) {
                AjRow(str("nexus.settings.profile"), firstFocus, description = str("nexus.settings.profile.rowDesc"), icon = R.drawable.ic_aj_prof,
                    chevron = true, onClick = { UiNavigator.openFrom(AppRoute.Profile) }) { AjPill(profile) }
            }
            AjLabel(str("nexus.settings.section.game"))
            AjCard(Modifier.padding(horizontal = 12.dp)) {
                AjRow(str("nexus.settings.group.graphics"), description = str("nexus.settings.graphics.desc"), icon = R.drawable.ic_aj_gfx,
                    chevron = true, onClick = { openGroup(SettingsGroup.Graphics) })
                AjRow(str("nexus.settings.group.emulation"), description = str("nexus.settings.emulation.desc"), icon = R.drawable.ic_aj_emu,
                    chevron = true, onClick = { openGroup(SettingsGroup.Emulation) })
                AjRow(str("nexus.settings.group.audio"), description = str("nexus.settings.audio.desc"), icon = R.drawable.ic_aj_audio,
                    chevron = true, onClick = { openGroup(SettingsGroup.Audio) })
                AjRow(str("nexus.settings.group.controls"), description = str("nexus.settings.controls.desc"), icon = R.drawable.ic_aj_pad,
                    chevron = true, onClick = { openGroup(SettingsGroup.Controls) })
            }
            AjLabel(str("nexus.settings.section.device"))
            AjCard(Modifier.padding(horizontal = 12.dp)) {
                AjRow(str("nexus.settings.group.systemFiles"), description = str("nexus.settings.systemFiles.desc"), icon = R.drawable.ic_aj_sys,
                    chevron = true, onClick = { openGroup(SettingsGroup.System) })
                AjRow(str("nexus.settings.group.performance"), description = str("nexus.settings.performance.desc"), icon = R.drawable.ic_aj_perf,
                    chevron = true, onClick = { openGroup(SettingsGroup.Diagnostics) })
                AjRow(str("nexus.ach.options.title"), description = str("nexus.ach.options.row"), icon = R.drawable.ic_aj_trophy,
                    chevron = true, onClick = { UiNavigator.openFrom(AppRoute.AchievementsOptions) })
                AjRow(str("nexus.about.title"), description = str("nexus.about.row.desc"), icon = R.drawable.ic_aj_about,
                    chevron = true, onClick = { UiNavigator.openFrom(AppRoute.About) })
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
    val colors = MaterialTheme.colorScheme.ajNight() // Nexus2 (owner 20/12): the same colours as the other Ajustes pages
    LaunchedEffect(Unit) { viewModel.load(SettingsCategory.Graphics, null) }
    MaterialTheme(colorScheme = colors, typography = MaterialTheme.typography.ajType()) { AjText {
    Box(Modifier.fillMaxSize().ajBackground().windowInsetsPadding(WindowInsets.statusBars), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.fillMaxSize().widthIn(max = 840.dp).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                NexusIconButton(R.drawable.ic_nx_back, str("nexus.common.back"), onClick = onBack)
                Spacer(Modifier.size(14.dp))
                Text(str("nexus.settings.profile"), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
            }
            Text(str("nexus.settings.profile.intro"), fontSize = 14.sp, lineHeight = 20.sp, color = colors.onSurfaceVariant)
            Spacer(Modifier.size(12.dp))
            com.armsx2.ui.nexus.AjCard { com.armsx2.ui.settings.QuickProfilesSection(viewModel.settings.value) { com.armsx2.ui.InGameOverlay.saveSettings(it) } }
        }
    }
    } }
}
