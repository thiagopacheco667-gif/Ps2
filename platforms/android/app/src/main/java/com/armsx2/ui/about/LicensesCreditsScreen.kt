package com.armsx2.ui.about

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.armsx2.R
import com.armsx2.i18n.str
import com.armsx2.ui.common.padFocusRing
import com.armsx2.ui.common.rememberInitialFocusRequester
import com.armsx2.ui.nexus.NexusColors
import com.armsx2.ui.nexus.NexusDivider
import com.armsx2.ui.nexus.NexusIconButton
import com.armsx2.ui.nexus.NexusRow

internal const val ArmsRepositoryUrl = "https://github.com/ARMSX2/ARMSX2"
internal const val Pcsx2RepoUrl = "https://github.com/PCSX2/pcsx2"
internal const val NexusRepoUrl = "https://github.com/thiagopacheco667-gif/Ps2"

/**
 * Ajustes → Sobre o Nexus2 → Licenças e créditos. Also opened from the first-run presentation.
 *
 * Written to be read by anyone: a plain-language summary first, then where the app comes from
 * (PCSX2 → ARMSX2 → Nexus2, each opening its repository), what the GPL-3.0 allows, and only then
 * the full texts (the GPL with the original copyright notice, the third-party licenses) and the
 * media credits. Nothing here is new information: it is what the app already shipped, in order.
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

            // In a few words.
            Column(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(colors.surface).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(str("nexus.credits.summary.title"), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = colors.primary)
                Text(str("nexus.credits.summary.1"), fontSize = 15.sp, lineHeight = 21.sp, color = colors.onSurface)
                Text(str("nexus.credits.summary.2"), fontSize = 14.sp, lineHeight = 20.sp, color = colors.onSurfaceVariant)
            }

            // Where it comes from.
            SectionTitle(str("nexus.credits.origin.title"))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OriginTile("PCSX2", str("nexus.credits.origin.pcsx2"), highlight = false, focus = first) {
                    runCatching { uri.openUri(Pcsx2RepoUrl) }
                }
                Arrow()
                OriginTile("ARMSX2", str("nexus.credits.origin.armsx2"), highlight = false) {
                    runCatching { uri.openUri(ArmsRepositoryUrl) }
                }
                Arrow()
                OriginTile("Nexus2", str("nexus.credits.origin.nexus"), highlight = true) {
                    runCatching { uri.openUri(NexusRepoUrl) }
                }
            }
            Text(
                str("nexus.credits.origin.hint"),
                fontSize = 12.sp,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp),
            )

            // What the license allows.
            SectionTitle(str("nexus.credits.gpl.title"))
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Point("✓", NexusColors.Ok, str("nexus.credits.gpl.use"))
                Point("✓", NexusColors.Ok, str("nexus.credits.gpl.modify"))
                Point("✓", NexusColors.Ok, str("nexus.credits.gpl.source"))
                Point("!", NexusColors.Warn, str("nexus.credits.gpl.warranty"))
            }

            // The full texts.
            SectionTitle(str("nexus.credits.full"))
            NexusRow(
                str("nexus.credits.gpl.row"),
                description = ArmsCopyright,
                chevron = true,
                onClick = { showGpl = true },
            )
            NexusDivider()
            NexusRow(
                str("nexus.credits.oss.row"),
                description = str("nexus.credits.oss.desc"),
                chevron = true,
                onClick = { showOss = true },
            )

            SectionTitle(str("nexus.credits.media"))
            listOf("app.credits.music", "app.credits.museumMusic", "app.credits.texturesMusic", "app.credits.sfx").forEach { key ->
                Text(
                    str(key),
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }

            SectionTitle(str("nexus.credits.notice"))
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

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        fontSize = 17.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 10.dp),
    )
}

@Composable
private fun RowScope.OriginTile(name: String, role: String, highlight: Boolean, focus: FocusRequester? = null, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier.weight(1f)
            .then(if (focus != null) Modifier.focusRequester(focus) else Modifier)
            .padFocusRing(shape)
            .clip(shape)
            .background(if (highlight) colors.primaryContainer else colors.surface)
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (highlight) colors.onPrimaryContainer else colors.onSurface, maxLines = 1)
        Text(role, fontSize = 11.sp, lineHeight = 14.sp, color = if (highlight) colors.onPrimaryContainer else colors.onSurfaceVariant)
    }
}

@Composable
private fun Arrow() {
    Icon(
        painterResource(R.drawable.ic_nx_chevron),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(16.dp),
    )
}

@Composable
private fun Point(mark: String, color: Color, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(mark, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = color)
        Text(text, fontSize = 14.sp, lineHeight = 19.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}
