package com.armsx2.ui.settingshub

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.armsx2.R
import com.armsx2.i18n.str
import com.armsx2.navigation.AppRoute
import com.armsx2.navigation.SettingsCategory
import com.armsx2.navigation.UiNavigator
import com.armsx2.ui.common.padFocusRing

// A dark ground lit from the top by one colour (owner's reference, 11/12), in the Nexus2 blues.
private val Ground = Color(0xFF070A12)
private val Glow = Color(0xFF2D5BB8)
private val Card = Color(0xFF111827)
private val CardHi = Color(0xFF1A2540)
private val Ink = Color(0xFFEAF2FF)
private val Ink2 = Color(0xFF8C9AB5)
private val Accent = Color(0xFF7FB3FF)
private val Edge = Color.White.copy(alpha = 0.07f)

/**
 * Nexus2 "Ajustes", laid out like the owner's reference (a modern wallet-style home): a glow at the
 * top, a centred title between round buttons, the current profile as the big figure, a card of four
 * round shortcuts (the main setting groups), a banner you can swipe through (the tools), and a list
 * card for the rest. Every entry is the same destination as before, each shown once.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SettingsHomeLayout(profile: String, firstFocus: FocusRequester, openGroup: (SettingsGroup) -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Ground)
            .background(Brush.radialGradient(listOf(Glow.copy(alpha = 0.55f), Glow.copy(alpha = 0.12f), Color.Transparent), center = Offset(540f, -120f), radius = 1300f))
            .windowInsetsPadding(WindowInsets.statusBars),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier.fillMaxSize().widthIn(max = 720.dp).verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        ) {
            // ---- Header: round button, centred title, pill of buttons.
            Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundIcon(R.drawable.ic_nx_rocket, str("nexus.settings.profile")) { UiNavigator.openFrom(AppRoute.Profile) }
                Text(
                    str("nexus.nav.settings"), Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                    color = Ink, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Row(
                    Modifier.height(44.dp).clip(RoundedCornerShape(22.dp)).background(Color.White.copy(alpha = 0.06f)).border(1.dp, Edge, RoundedCornerShape(22.dp)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PillIcon(R.drawable.ic_nx_search, str("action.search")) {
                        UiNavigator.openFrom(AppRoute.Settings(SettingsCategory.Graphics))
                        SettingsSearchLauncher.pending = true
                    }
                    PillIcon(R.drawable.ic_nx_info, str("nexus.about.title")) { UiNavigator.openFrom(AppRoute.About) }
                }
            }

            // ---- The big figure: the profile the emulator runs with.
            Spacer(Modifier.height(26.dp))
            Text(str("nexus.settings.profile.current"), Modifier.fillMaxWidth(), fontSize = 13.sp, color = Ink2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text(
                profile, Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).padFocusRing(RoundedCornerShape(12.dp))
                    .clickable { UiNavigator.openFrom(AppRoute.Profile) },
                fontSize = 40.sp, fontWeight = FontWeight.SemiBold, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center, letterSpacing = (-1).sp,
            )
            Spacer(Modifier.height(24.dp))

            // ---- Device strip on top of the shortcuts card (the reference's "My card").
            val strip = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp).clip(strip)
                    .background(Brush.horizontalGradient(listOf(Glow.copy(alpha = 0.85f), CardHi)))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(str("nexus.settings.device"), fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Ink)
                Spacer(Modifier.width(10.dp))
                Text(android.os.Build.MODEL ?: "", Modifier.weight(1f), fontSize = 13.sp, color = Ink.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.verticalGradient(listOf(CardHi, Card)))
                    .border(1.dp, Edge, RoundedCornerShape(24.dp)).padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                Shortcut(R.drawable.ic_nx_texture, str("nexus.settings.group.graphics"), primary = true, modifier = Modifier.focusRequester(firstFocus)) { openGroup(SettingsGroup.Graphics) }
                Shortcut(R.drawable.ic_nx_pulse, str("nexus.settings.group.emulation")) { openGroup(SettingsGroup.Emulation) }
                Shortcut(R.drawable.ic_nx_audio, str("nexus.settings.group.audio")) { openGroup(SettingsGroup.Audio) }
                Shortcut(R.drawable.ic_nx_pad, str("nexus.settings.group.controls")) { openGroup(SettingsGroup.Controls) }
            }

            // ---- Banner: the tools, one page each, swiped sideways, with dots.
            Spacer(Modifier.height(16.dp))
            data class Page(val icon: Int, val title: String, val text: String, val go: () -> Unit)
            val pages = listOf(
                Page(R.drawable.ic_nx_rocket, "Nexus Performance", str("bench.entry.desc")) { UiNavigator.openFrom(AppRoute.NexusPerformance) },
                Page(R.drawable.ic_nx_gauge, str("nexus.settings.group.diagnostics"), str("nexus.settings.diagnostics.desc")) { UiNavigator.openFrom(AppRoute.Diagnostics) },
            )
            val pager = rememberPagerState { pages.size }
            HorizontalPager(pager, Modifier.fillMaxWidth(), pageSpacing = 10.dp) { i ->
                val pg = pages[i]
                val shape = RoundedCornerShape(24.dp)
                Row(
                    Modifier.fillMaxWidth().clip(shape)
                        .background(Brush.linearGradient(listOf(Glow.copy(alpha = 0.55f), CardHi, Card)))
                        .border(1.dp, Edge, shape).padFocusRing(shape).clickable(onClick = pg.go)
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.08f)), contentAlignment = Alignment.Center) {
                        Icon(painterResource(pg.icon), null, tint = Accent, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(pg.title, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Ink, maxLines = 1)
                        Text(pg.text, fontSize = 13.sp, color = Ink2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.Center) {
                repeat(pages.size) { k ->
                    val on = pager.currentPage == k
                    Box(Modifier.padding(horizontal = 3.dp).height(4.dp).width(if (on) 18.dp else 4.dp).clip(CircleShape).background(if (on) Ink else Ink2.copy(alpha = 0.5f)))
                }
            }

            // ---- The rest, as a list card.
            Spacer(Modifier.height(18.dp))
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Card).border(1.dp, Edge, RoundedCornerShape(24.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Text(str("nexus.settings.more"), Modifier.padding(start = 4.dp, bottom = 6.dp), fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Ink)
                ListRow(R.drawable.ic_nx_folder, str("nexus.settings.group.system"), str("nexus.settings.system.desc")) { UiNavigator.openFrom(AppRoute.Tools) }
                ListRow(R.drawable.ic_nx_rocket, str("nexus.settings.profile"), profile) { UiNavigator.openFrom(AppRoute.Profile) }
                ListRow(R.drawable.ic_nx_info, str("nexus.about.title"), str("nexus.about.row.desc")) { UiNavigator.openFrom(AppRoute.About) }
            }
        }
    }
}

@Composable
private fun RoundIcon(icon: Int, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.06f)).border(1.dp, Edge, CircleShape)
            .padFocusRing(CircleShape).clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(painterResource(icon), label, tint = Ink, modifier = Modifier.size(19.dp)) }
}

@Composable
private fun PillIcon(icon: Int, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).padFocusRing(CircleShape).clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(painterResource(icon), label, tint = Ink, modifier = Modifier.size(19.dp)) }
}

/** A round shortcut with its name under it; the first one is filled in the accent, as in the reference. */
@Composable
private fun Shortcut(icon: Int, label: String, primary: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).padFocusRing(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(58.dp).clip(CircleShape)
                .background(if (primary) Brush.verticalGradient(listOf(Accent, Color(0xFF4F86E0))) else Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.04f))))
                .border(1.dp, if (primary) Color.Transparent else Edge, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(painterResource(icon), null, tint = if (primary) Color(0xFF050B1C) else Ink, modifier = Modifier.size(22.dp)) }
        Spacer(Modifier.height(8.dp))
        Text(label, fontSize = 12.sp, color = if (primary) Ink else Ink2, fontWeight = if (primary) FontWeight.Medium else FontWeight.Normal, maxLines = 1)
    }
}

@Composable
private fun ListRow(icon: Int, title: String, subtitle: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).padFocusRing(shape).clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(Color.White.copy(alpha = 0.06f)), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), null, tint = Accent, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Ink, maxLines = 1)
            Text(subtitle, fontSize = 12.sp, color = Ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(painterResource(R.drawable.ic_nx_chevron), null, tint = Ink2, modifier = Modifier.size(14.dp))
    }
}
