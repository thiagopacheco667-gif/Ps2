package com.armsx2.ui.nexus

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Nexus2: the look of the approved editor's Configurações (owner, 19/12 "Faça as alterações e monte no editor"; app,
 * 20/12, fourth stage): the Ajustes list, its pages and the in-game menu share these colours, rows and controls, taken
 * from the editor's own stylesheet (the .dS- and .iD- classes of its Ajustes script, tools/nexus_visual_compare).
 * Sizes are the editor's CSS pixels as dp (its phone is 443 px wide, the app's reference phone 443 dp).
 */
object Aj {
    // Nexus2 (owner 22/12, "mais parecido com as configurações de dentro do jogo"): the in-game menu's night blue and
    // glass, with the interface blue where the menu wears the game's colour. It replaces the neutral graphite of 20/12.
    val Text = Color(0xFFEAF2FF)
    val Muted = Color(0xFFA9BBDA)
    val Soft = Color(0xFFC8DCFF)
    val Blue = Color(0xFF8CC0FF)
    val Ink = Color(0xFF050B1C)
    val Danger = Color(0xFFFF6B7A)
    val DangerText = Color(0xFFFF8A95)

    /** Hairline between rows. */
    val Line = Color(0xFF7FB3FF).copy(alpha = 0.16f)
    val CardBorder = Color(0xFF7FB3FF).copy(alpha = 0.18f)
    val ButtonBorder = Color.White.copy(alpha = 0.14f)
    /** The dark wells options sit in. */
    val SegTrack = Color(0xFF050B1C).copy(alpha = 0.55f)
    val GridOff = Color(0xFF0A1530).copy(alpha = 0.60f)
    /** The chosen option's edge, and the outline of quiet buttons. */
    val SegOnEdge = Blue.copy(alpha = 0.42f)
    val Chip = Blue.copy(alpha = 0.16f)
    val ChipText = Blue
    /** Section labels, as the menu's. */
    val Label = Color(0xFF8FB6F0)

    val ButtonFill = Brush.verticalGradient(listOf(Color(0xFF263E70).copy(alpha = 0.65f), Color(0xFF101E3E).copy(alpha = 0.65f)))
    val CardFill = Brush.verticalGradient(listOf(Color(0xFF223A6C).copy(alpha = 0.62f), Color(0xFF0E1C3C).copy(alpha = 0.62f)))
    val IconTile = Brush.verticalGradient(listOf(Blue.copy(alpha = 0.22f), Blue.copy(alpha = 0.08f)))
    /** The chosen option: the menu's lit capsule. */
    val SegOn = Brush.verticalGradient(listOf(Blue.copy(alpha = 0.26f), Blue.copy(alpha = 0.13f)))
    val BlueFill = Brush.verticalGradient(listOf(Color(0xFFA6D0FF), Color(0xFF7FB3FF)))

    val Font = com.armsx2.ui.theme.NexusInter
}

/** The page background: night blue with a soft light from the top left. */
fun Modifier.ajBackground(): Modifier = drawBehind {
    drawRect(Brush.verticalGradient(0f to Color(0xFF0A1530), 0.6f to Color(0xFF050B1C)))
    drawRect(Brush.radialGradient(listOf(Color(0xFF3C78E6).copy(alpha = 0.30f), Color.Transparent), center = Offset(size.width * 0.2f, 0f), radius = 380.dp.toPx()))
    drawRect(Brush.radialGradient(listOf(Color(0xFF325ABE).copy(alpha = 0.16f), Color.Transparent), center = Offset(size.width, size.height * 0.42f), radius = 340.dp.toPx()))
}

/** A thin light along the top edge of a glass piece. */
private fun Modifier.ajSheen(radius: Dp, alpha: Float = 0.10f): Modifier = drawWithContent {
    drawContent()
    val r = radius.toPx().coerceAtMost(size.height / 2f)
    drawRect(Color.White.copy(alpha = alpha), Offset(r, 1.dp.toPx()), Size((size.width - 2f * r).coerceAtLeast(0f), 1.dp.toPx()))
}

/** The Material colours of the Ajustes pages in the same night blue, for the parts they draw with the theme. */
fun androidx.compose.material3.ColorScheme.ajNight(): androidx.compose.material3.ColorScheme = copy(
    primary = Aj.Blue,
    onPrimary = Aj.Ink,
    primaryContainer = Color(0xFF1F3762),
    onPrimaryContainer = Aj.Text,
    secondary = Aj.Blue,
    onSecondary = Aj.Ink,
    secondaryContainer = Color(0xFF1F3762),
    onSecondaryContainer = Aj.Text,
    background = Color(0xFF050B1C),
    onBackground = Aj.Text,
    surface = Color(0xFF0C1730),
    onSurface = Aj.Text,
    surfaceVariant = Color(0xFF16264A),
    onSurfaceVariant = Aj.Muted,
    outline = Color(0xFF4A6694),
    outlineVariant = Color(0xFF263B63),
)

/** The theme's type in Inter, as the in-game menu has it: without it the titles took the phone's own font. */
fun androidx.compose.material3.Typography.ajType(): androidx.compose.material3.Typography {
    val f = Aj.Font
    return copy(
        displayLarge = displayLarge.copy(fontFamily = f), displayMedium = displayMedium.copy(fontFamily = f), displaySmall = displaySmall.copy(fontFamily = f),
        headlineLarge = headlineLarge.copy(fontFamily = f), headlineMedium = headlineMedium.copy(fontFamily = f), headlineSmall = headlineSmall.copy(fontFamily = f),
        titleLarge = titleLarge.copy(fontFamily = f), titleMedium = titleMedium.copy(fontFamily = f), titleSmall = titleSmall.copy(fontFamily = f),
        bodyLarge = bodyLarge.copy(fontFamily = f), bodyMedium = bodyMedium.copy(fontFamily = f), bodySmall = bodySmall.copy(fontFamily = f),
        labelLarge = labelLarge.copy(fontFamily = f), labelMedium = labelMedium.copy(fontFamily = f), labelSmall = labelSmall.copy(fontFamily = f),
    )
}

/** Inside an [AjCard]: rows draw their hairline (the editor's `.dS-row + .dS-row::before`). */
val LocalAjInCard = staticCompositionLocalOf { false }

/** Padding of the card a row sits in (the in-game menu's cards keep their other content inset); rows reach the card's
 *  edges through [ajBleed]. */
val LocalAjCardInset = staticCompositionLocalOf { 0.dp }

/** Lets a row span its card edge to edge when the card pads its content by [LocalAjCardInset]. */
@Composable
fun Modifier.ajBleed(): Modifier {
    val edge = LocalAjCardInset.current
    if (edge == 0.dp) return this
    return this.layout { measurable, constraints ->
        val e = edge.roundToPx()
        val p = measurable.measure(constraints.copy(minWidth = (constraints.minWidth + e * 2).coerceAtMost(constraints.maxWidth + e * 2), maxWidth = constraints.maxWidth + e * 2))
        layout(constraints.maxWidth, p.height) { p.placeRelative(-e, 0) }
    }
}

/** The interface face of the settings (Inter, as in the in-game menu) at its own line heights, for a screen of the Configurações. */
@Composable
fun AjText(content: @Composable () -> Unit) {
    val style = LocalTextStyle.current.copy(fontFamily = Aj.Font, lineHeight = TextUnit.Unspecified, letterSpacing = 0.sp, color = Aj.Text)
    CompositionLocalProvider(LocalTextStyle provides style, LocalContentColor provides Aj.Text) { content() }
}

/**
 * The approved focus ring (owner, 19/12, item 10): #8CC0FF, 2 px, 3 px away from the control. Drawn outside the bounds, so
 * nothing moves when it appears.
 */
fun Modifier.ajFocusRing(on: Boolean, shape: RoundedCornerShape = RoundedCornerShape(14.dp), inside: Boolean = false): Modifier =
    if (!on) this else drawWithContent {
        drawContent()
        val gap = 3.dp.toPx()
        val w = 2.dp.toPx()
        // Inside a card (which clips) the ring sits 3 px within the row instead.
        val grow = if (inside) -(gap + w / 2f) else gap + w / 2f
        val r = (shape.topStart.toPx(size, this) + grow).coerceAtLeast(if (inside) 10.dp.toPx() else 0f)
        drawRoundRect(
            Aj.Blue,
            topLeft = Offset(-grow, -grow),
            size = Size(size.width + grow * 2, size.height + grow * 2),
            cornerRadius = CornerRadius(r, r),
            style = Stroke(w),
        )
    }

/**
 * A group of rows in the editor's glass card (`.dS-card`: radius 20, the night-glass gradient, a 1 px blue edge). The rows
 * inside draw a hairline on their top edge; the card hides the first one by drawing its content 1 px higher.
 */
@Composable
fun AjCard(modifier: Modifier = Modifier, radius: Dp = 22.dp, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(radius)
    Column(
        modifier.fillMaxWidth().clip(shape).background(Aj.CardFill).border(1.dp, Aj.CardBorder, shape).ajSheen(radius),
    ) {
        CompositionLocalProvider(LocalAjInCard provides true) {
            Column(
                Modifier.fillMaxWidth().layout { m, c ->
                    val line = 1.dp.roundToPx()
                    val p = m.measure(c)
                    layout(p.width, (p.height - line).coerceAtLeast(0)) { p.place(0, -line) }
                },
                content = content,
            )
        }
    }
}

/** The hairline a row draws on its top edge inside a card, from [start] to 16 dp before the right edge. */
fun Modifier.ajRowLine(start: Dp = 16.dp, end: Dp = 16.dp, color: Color = Aj.Line): Modifier = drawBehind {
    val h = 1.dp.toPx()
    drawRect(color, topLeft = Offset(start.toPx(), 0f), size = Size((size.width - start.toPx() - end.toPx()).coerceAtLeast(0f), h))
}

/** Section label above a card (`.dS-lab`: 13 px, medium, #8A9BBD, 22 px in, 22 px above, 8 px below). */
@Composable
fun AjLabel(text: String, modifier: Modifier = Modifier, start: Dp = 22.dp, top: Dp = 22.dp) {
    Text(
        text.uppercase(),
        modifier.fillMaxWidth().padding(start = start, end = 22.dp, top = top, bottom = 10.dp),
        fontFamily = Aj.Font, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Aj.Label, letterSpacing = 2.6.sp,
    )
}

/** 48 × 48 icon button of the bars (`.dS-ib`: radius 14, rgba(18,30,62,.7), edge rgba(140,192,255,.18)). */
@Composable
fun AjIconButton(@DrawableRes icon: Int, description: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier.size(48.dp).padFocusRingAj(shape).clip(shape).background(Aj.ButtonFill).border(1.dp, Aj.ButtonBorder, shape)
            .semantics { contentDescription = description; role = Role.Button }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = Aj.Text, modifier = Modifier.size(22.dp))
    }
}

/** The Compose-focus version of the ring, for controls outside the settings' own pad registry. */
private fun Modifier.padFocusRingAj(shape: RoundedCornerShape): Modifier = composed {
    var focused by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    this.onFocusChanged { focused = it.isFocused || it.hasFocus }.ajFocusRing(focused && com.armsx2.ui.common.PadInput.active.value, shape)
}

/** The editor's switch (`.dS-sw`): 48 × 28 track with a 1.5 px blue edge; on, filled #8CC0FF with a dark knob. */
@Composable
fun AjSwitch(on: Boolean, modifier: Modifier = Modifier) {
    val track by animateColorAsState(if (on) Aj.Blue else Color.Transparent, tween(200), label = "aj-sw-track")
    val knob by animateColorAsState(if (on) Aj.Ink else Aj.Muted, tween(200), label = "aj-sw-knob")
    val x by animateDpAsState(if (on) 20.dp else 0.dp, tween(220), label = "aj-sw-x")
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier.size(48.dp, 28.dp).clip(shape).background(Aj.GridOff).background(track)
            .border(1.5.dp, if (on) Aj.Blue else Aj.Blue.copy(alpha = 0.6f), shape),
    ) {
        Box(Modifier.offset(x = 3.dp + x, y = 3.dp).size(19.dp).clip(RoundedCornerShape(50)).background(knob))
    }
}

/** Accessibility for a row that flips: a switch with its state, read by TalkBack (owner, 19/12, item 7). */
fun Modifier.ajSwitchSemantics(label: String, on: Boolean, onText: String, offText: String): Modifier = semantics(mergeDescendants = true) {
    role = Role.Switch
    contentDescription = label
    stateDescription = if (on) onText else offText
}

/**
 * A list row (`.dS-row`): optional icon tile (40 × 40, radius 12), the title (16 px medium) and up to two lines of
 * description (13 px, #8A9BBD), then whatever [trailing] puts at the end and a chevron when [chevron]. 64 px tall at least.
 */
@Composable
fun AjRow(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    @DrawableRes icon: Int? = null,
    chevron: Boolean = false,
    minHeight: Dp = 64.dp,
    onClick: (() -> Unit)? = null,
    descriptionLines: Int = 2,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val inCard = LocalAjInCard.current
    Row(
        modifier.fillMaxWidth()
            .then(if (inCard) Modifier.ajRowLine(start = if (icon != null) 70.dp else 16.dp) else Modifier)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .defaultMinSize(minHeight = minHeight)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(Aj.IconTile).border(1.dp, Aj.Blue.copy(alpha = 0.26f), RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) {
                Icon(painterResource(icon), contentDescription = null, tint = Aj.Blue, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontFamily = Aj.Font, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, color = Aj.Text)
            if (description != null) {
                Text(
                    description, Modifier.padding(top = 2.dp), fontFamily = Aj.Font, fontSize = 13.sp, lineHeight = 18.sp, color = Aj.Muted,
                    maxLines = descriptionLines, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing()
        if (chevron) {
            Spacer(Modifier.width(14.dp))
            Icon(painterResource(com.armsx2.R.drawable.ic_aj_chev), contentDescription = null, tint = Aj.Muted, modifier = Modifier.size(20.dp))
        }
    }
}

/** The pill at the end of a row: 13 px semibold, neutral in the graphite palette (owner 20/12, "Grafite neutro"). */
@Composable
fun AjPill(text: String) {
    Text(
        text,
        Modifier.padding(start = 10.dp).clip(RoundedCornerShape(50)).background(Aj.Chip).border(1.dp, Aj.SegOnEdge, RoundedCornerShape(50)).padding(horizontal = 11.dp, vertical = 5.dp),
        fontFamily = Aj.Font, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Aj.ChipText, maxLines = 1,
    )
}

/** A small chip (`.dS-gc`): 12 px semibold, the accent tint, or the neutral blue when [accent] is null. */
@Composable
fun AjChip(text: String, accent: Color? = null) {
    Text(
        text,
        Modifier.clip(RoundedCornerShape(50)).background(accent?.copy(alpha = 0.16f) ?: Aj.Chip)
            .padding(horizontal = 10.dp, vertical = 3.dp),
        fontFamily = Aj.Font, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = accent ?: Aj.ChipText, maxLines = 1,
    )
}

/**
 * The segmented bar (`.dS-seg`): equal parts in a track (radius 16, 4 px inside), each at least 44 px tall. The chosen one
 * is light glass, or filled with [accent] and dark text (`.dS-sgb.acc.on`: the game's colour, 6:1 or more on every genre).
 */
@Composable
fun AjSegmented(
    options: List<String>,
    selected: Int,
    modifier: Modifier = Modifier,
    icons: List<Int?> = emptyList(),
    accent: Color? = null,
    inner: Boolean = false,
    focusId: ((Int) -> Modifier)? = null,
    onSelect: (Int) -> Unit,
) {
    val track = RoundedCornerShape(28.dp)
    val part = RoundedCornerShape(24.dp)
    Row(
        modifier.fillMaxWidth().clip(track).background(Aj.SegTrack)
            .then(if (inner) Modifier else Modifier.border(1.dp, Aj.Line, track))
            .padding(if (inner) 3.dp else 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            val fill = when {
                on && accent != null -> androidx.compose.ui.graphics.SolidColor(accent)
                on -> Aj.SegOn
                else -> androidx.compose.ui.graphics.SolidColor(Color.Transparent)
            }
            Row(
                Modifier.weight(1f).heightIn(min = if (inner) 40.dp else 44.dp)
                    .then(focusId?.invoke(i) ?: Modifier)
                    .clip(part).background(fill)
                    .then(if (on && accent == null) Modifier.border(1.dp, Aj.SegOnEdge, part) else Modifier)
                    .semantics { role = Role.Tab }
                    .clickable { if (!on) onSelect(i) },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                icons.getOrNull(i)?.let {
                    Icon(painterResource(it), contentDescription = null, tint = if (on) (if (accent != null) Aj.Ink else Aj.Blue) else Aj.Muted, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(7.dp))
                }
                Text(
                    label, fontFamily = Aj.Font, fontSize = if (inner) 13.sp else 14.sp,
                    fontWeight = if (on && accent != null) FontWeight.SemiBold else FontWeight.Medium,
                    color = when {
                        on && accent != null -> Aj.Ink
                        on -> Aj.Text
                        else -> Aj.Muted
                    },
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** An outlined button (`.dS-ob`): 48 px, radius 14, edge rgba(140,192,255,.35), 14 px medium #C8DCFF. */
@Composable
fun AjOutlineButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier.fillMaxWidth().heightIn(min = 48.dp).clip(shape).border(1.dp, Aj.SegOnEdge, shape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontFamily = Aj.Font, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Aj.Soft)
    }
}

/** The one action of a card: a filled blue capsule, 46 dp tall. */
@Composable
fun AjPrimaryButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier.heightIn(min = 46.dp).padFocusRingAj(shape).clip(shape).background(Aj.BlueFill).semantics { role = Role.Button }
            .clickable(onClick = onClick).padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontFamily = Aj.Font, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Aj.Ink, maxLines = 1)
    }
}
