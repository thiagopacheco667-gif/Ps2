package com.armsx2.ui.about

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.armsx2.R
import com.armsx2.i18n.str
import com.armsx2.ui.common.rememberInitialFocusRequester
import com.armsx2.ui.nexus.NexusDivider
import com.armsx2.ui.nexus.NexusIconButton
import com.armsx2.ui.nexus.NexusRow
import com.armsx2.ui.nexus.NexusSectionHeader

internal const val ArmsRepositoryUrl = "https://github.com/ARMSX2/ARMSX2"
internal const val Pcsx2RepoUrl = "https://github.com/PCSX2/pcsx2"
internal const val NexusRepoUrl = "https://github.com/thiagopacheco667-gif/Ps2"

/**
 * Ajustes → Sobre o Nexus2 → Licenças e créditos. Also opened from the first-run presentation.
 *
 * Everything here is what the app already shipped (About's license cards and credit lines, the
 * GPL text and the third-party notices in assets/licenses); this page only gathers it in one place:
 * the projects Nexus2 is built on (with their repositories), the license and copyright notice that
 * cover the engine, the source of this build, the libraries' own licenses, and the media credits.
 */
@Composable
fun LicensesCreditsScreen(onBack: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val uri = LocalUriHandler.current
    var showGpl by remember { mutableStateOf(false) }
    var showOss by remember { mutableStateOf(false) }
    val first = rememberInitialFocusRequester()
    androidx.activity.compose.BackHandler(enabled = !showGpl && !showOss) { onBack() }

    Box(
        Modifier.fillMaxSize().background(colors.background).windowInsetsPadding(WindowInsets.statusBars),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.fillMaxSize().widthIn(max = 840.dp).verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                NexusIconButton(R.drawable.ic_nx_back, str("nexus.common.back"), onClick = onBack)
                Spacer(Modifier.size(14.dp))
                Text(str("nexus.about.licenses"), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
            }
            Text(
                str("nexus.credits.intro"),
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp),
            )

            NexusSectionHeader(str("nexus.credits.projects"))
            NexusRow(
                "ARMSX2",
                Modifier.focusRequester(first),
                description = str("nexus.credits.armsx2.desc"),
                value = "GPL-3.0",
                icon = R.drawable.ic_nx_disc,
                onClick = { runCatching { uri.openUri(ArmsRepositoryUrl) } },
            )
            NexusDivider(inset = 74.dp)
            NexusRow(
                "PCSX2",
                description = str("nexus.credits.pcsx2.desc"),
                value = "GPL-3.0",
                icon = R.drawable.ic_nx_disc,
                onClick = { runCatching { uri.openUri(Pcsx2RepoUrl) } },
            )
            NexusDivider(inset = 74.dp)
            NexusRow(
                str("nexus.about.source.title"),
                description = str("nexus.about.source.desc"),
                icon = R.drawable.ic_nx_folder,
                onClick = { runCatching { uri.openUri(NexusRepoUrl) } },
            )

            NexusSectionHeader(str("nexus.credits.licenses"))
            NexusRow(
                str("about.license.name"),
                description = ArmsCopyright + ". " + str("about.license.description"),
                icon = R.drawable.ic_nx_info,
                chevron = true,
                onClick = { showGpl = true },
            )
            NexusDivider(inset = 74.dp)
            NexusRow(
                str("about.oss.title"),
                description = str("about.oss.description"),
                icon = R.drawable.ic_nx_patch,
                chevron = true,
                onClick = { showOss = true },
            )

            NexusSectionHeader(str("nexus.credits.media"))
            listOf("app.credits.music", "app.credits.museumMusic", "app.credits.texturesMusic", "app.credits.sfx").forEach { key ->
                Text(
                    str(key),
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 5.dp),
                )
            }

            NexusSectionHeader(str("nexus.credits.notice"))
            Text(
                str("nexus.about.independent"),
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
    }
    if (showGpl) GplPanel(onClose = { showGpl = false })
    if (showOss) OpenSourceLicensesPanel(onClose = { showOss = false })
}
