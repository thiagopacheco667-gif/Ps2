package com.armsx2.ui.about

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.armsx2.R
import com.armsx2.i18n.str
import com.armsx2.navigation.AppRoute
import com.armsx2.navigation.UiNavigator
import com.armsx2.ui.common.rememberInitialFocusRequester
import com.armsx2.ui.nexus.NexusDivider
import com.armsx2.ui.nexus.NexusIconButton
import com.armsx2.ui.nexus.NexusRow
import com.armsx2.ui.nexus.NexusSectionHeader

/**
 * Ajustes → Sobre o Nexus2. Nexus2 layout (header with back, rows split by hairlines) in place of
 * the inherited glass panels. Same information as before: what Nexus2 is and what it is built on,
 * this build's versions, the device's hardware, and the way to licenses, credits and source.
 */
@Composable
fun AboutScreen(onBack: () -> Unit, viewModel: AboutViewModel = viewModel()) {
    val state = viewModel.state.value
    val colors = MaterialTheme.colorScheme
    val uri = LocalUriHandler.current
    LaunchedEffect(Unit) { viewModel.load() }
    val first = rememberInitialFocusRequester()

    Box(
        Modifier.fillMaxSize().background(colors.background).windowInsetsPadding(WindowInsets.statusBars),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.fillMaxSize().widthIn(max = 840.dp).verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                NexusIconButton(R.drawable.ic_nx_back, str("nexus.common.back"), onClick = onBack)
                Spacer(Modifier.size(14.dp))
                Text(str("about.title"), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
            }

            // Identity.
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painterResource(R.drawable.nexus_logo),
                    contentDescription = null,
                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)),
                )
                Spacer(Modifier.size(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "NEXUS2",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 3.sp,
                        color = colors.onBackground,
                    )
                    Text(str("nexus.intro.tagline"), fontSize = 14.sp, color = colors.onSurfaceVariant)
                }
            }
            Text(
                str("nexus.about.body"),
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            NexusRow(str("nexus.about.engine"), value = "ARMSX2")
            NexusDivider()
            NexusRow(str("nexus.about.origin"), value = "PCSX2")

            NexusSectionHeader(str("nexus.credits.section"))
            NexusRow(
                str("nexus.about.licenses"),
                Modifier.focusRequester(first),
                description = str("nexus.credits.row.desc"),
                icon = R.drawable.ic_nx_info,
                chevron = true,
                onClick = { UiNavigator.openFrom(AppRoute.Licenses) },
            )
            NexusDivider(inset = 74.dp)
            NexusRow(
                str("nexus.about.source.title"),
                description = str("nexus.about.source.desc"),
                icon = R.drawable.ic_nx_folder,
                onClick = { runCatching { uri.openUri(NexusRepoUrl) } },
            )

            NexusSectionHeader(str("about.build.title"))
            InfoLine(str("about.appVersion"), state.appVersion)
            InfoLine(str("about.coreVersion"), state.coreVersion)

            NexusSectionHeader(str("about.hardware.title"))
            InfoLine(str("about.device"), state.device)
            InfoLine(str("about.androidVersion"), state.androidVersion)
            InfoLine(str("about.soc"), state.soc)
            InfoLine(str("about.gpu"), state.gpu)
            InfoLine(str("about.cpuCores"), state.cpu)
            InfoLine(str("about.memory"), state.memory)
            InfoLine(str("about.display"), state.display)
            InfoLine(str("about.architecture"), state.architecture)
            InfoLine(str("about.pageSize"), state.pageSize)

            Spacer(Modifier.height(16.dp))
            Text(
                str("nexus.about.independent"),
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
    }
}

/** Label on the left, value on the right; long values wrap under the label instead of clipping. */
@Composable
private fun InfoLine(label: String, value: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(label, fontSize = 14.sp, color = colors.onSurfaceVariant, modifier = Modifier.weight(0.42f))
        Text(
            value.ifBlank { str("bench.na") },
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = colors.onSurface,
            modifier = Modifier.weight(0.58f),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
