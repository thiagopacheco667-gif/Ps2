package com.armsx2.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.armsx2.R
import com.armsx2.i18n.str
import com.armsx2.ui.common.rememberInitialFocusRequester
import com.armsx2.ui.nexus.NexusPrimaryButton
import com.armsx2.ui.nexus.NexusSecondaryButton

/** First-run presentation, shown once before the setup wizard. */
internal object NexusIntro {
    const val SeenKey = "nexus.introSeen"
}

/**
 * Nexus2 first-run presentation: product name, tagline, what it is built on (ARMSX2, from PCSX2),
 * the independence notice and the way to licenses and credits. Then the existing setup wizard.
 *
 * Motion: one entrance (blocks fade and rise in turn, under a second), then still. The progress is
 * read only in graphicsLayer, so the entrance redraws without recomposing; nothing loops.
 */
@Composable
internal fun NexusIntroScreen(onStart: () -> Unit, onLicenses: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(950, easing = FastOutSlowInEasing)) }
    val rise = with(LocalDensity.current) { 18.dp.toPx() }
    val first = rememberInitialFocusRequester()

    // Block i appears over its own slice of the entrance.
    fun Modifier.enter(i: Int): Modifier = graphicsLayer {
        val a = ((progress.value - i * 0.12f) / 0.45f).coerceIn(0f, 1f)
        alpha = a
        translationY = (1f - a) * rise
    }

    Box(
        Modifier.fillMaxSize().background(colors.background)
            // A single, static violet light from the top; no animation behind the content.
            .background(
                Brush.radialGradient(
                    0f to colors.primary.copy(alpha = 0.22f),
                    0.55f to colors.primary.copy(alpha = 0.05f),
                    1f to colors.background.copy(alpha = 0f),
                    center = androidx.compose.ui.geometry.Offset(0f, 0f),
                    radius = 1400f,
                ),
            ),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            val landscape = maxWidth > maxHeight && maxWidth >= 600.dp

            val brand: @Composable ColumnScope.() -> Unit = {
                Image(
                    painterResource(R.drawable.nexus_logo),
                    contentDescription = null,
                    modifier = Modifier.enter(0).size(if (landscape) 84.dp else 76.dp).clip(RoundedCornerShape(22.dp)),
                )
                Spacer(Modifier.height(22.dp))
                Text(
                    "NEXUS2",
                    modifier = Modifier.enter(1),
                    style = MaterialTheme.typography.displayLarge,
                    fontSize = if (landscape) 48.sp else 42.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 6.sp,
                    color = colors.onBackground,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    str("nexus.intro.tagline"),
                    modifier = Modifier.enter(1),
                    fontSize = 17.sp,
                    lineHeight = 24.sp,
                    color = colors.onSurfaceVariant,
                )
                Spacer(Modifier.height(18.dp))
                Box(Modifier.enter(2).width(36.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(colors.primary))
            }

            val details: @Composable ColumnScope.() -> Unit = {
                Text(
                    str("nexus.intro.tech"),
                    modifier = Modifier.enter(3),
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    color = colors.onSurface,
                )
                Spacer(Modifier.height(18.dp))
                Column(
                    Modifier.enter(4).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.surface)
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                ) {
                    CreditLine(str("nexus.intro.credit.engine"), "ARMSX2")
                    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.outlineVariant.copy(alpha = 0.5f)))
                    CreditLine(str("nexus.intro.credit.origin"), "PCSX2")
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    str("nexus.intro.independent"),
                    modifier = Modifier.enter(5),
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = colors.onSurfaceVariant,
                )
                Spacer(Modifier.height(24.dp))
                Column(Modifier.enter(6).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    NexusPrimaryButton(
                        str("nexus.intro.start"),
                        Modifier.focusRequester(first),
                        icon = R.drawable.ic_nx_chevron,
                        onClick = onStart,
                    )
                    NexusSecondaryButton(
                        str("nexus.about.licenses"),
                        Modifier.fillMaxWidth(),
                        icon = R.drawable.ic_nx_info,
                        onClick = onLicenses,
                    )
                }
            }

            if (landscape) {
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 40.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(48.dp),
                ) {
                    Column(Modifier.weight(1f), content = brand)
                    Column(
                        Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
                        content = details,
                    )
                }
            } else {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(Modifier.widthIn(max = 520.dp).fillMaxWidth()) {
                        Spacer(Modifier.height(24.dp))
                        brand()
                        Spacer(Modifier.height(26.dp))
                        details()
                    }
                }
            }
        }
    }
}

@Composable
private fun CreditLine(label: String, value: String) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 14.sp, color = colors.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
    }
}
