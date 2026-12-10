package com.armsx2.ui.nexus

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.armsx2.GameInfo
import com.armsx2.R
import com.armsx2.i18n.str
import com.armsx2.ui.common.GameCoverArt
import com.armsx2.ui.common.padFocusRing

/**
 * Nexus2 shared building blocks. One look across Home, Games, Saves and Settings: rows split by
 * hairline dividers rather than nested cards, section titles in sentence case, one violet primary
 * action per screen. Colours come only from the active theme (Nexus2 palette by default); the two
 * semantic colours below are for state, never decoration.
 */
object NexusColors {
    /** Success/OK, kept muted so it reads as state, not as a brand colour. */
    val Ok = Color(0xFF5BD69B)
    val Warn = Color(0xFFFFB454)
}

/** "Recent games" + optional trailing action ("See library →"). */
@Composable
fun NexusSectionHeader(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 28.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = colors.onBackground, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) {
            val shape = RoundedCornerShape(6.dp)
            Text(
                "$action  →",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.primary,
                modifier = Modifier.padFocusRing(shape).clip(shape).clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
fun NexusDivider(modifier: Modifier = Modifier, inset: Dp = 20.dp) {
    Box(
        modifier.fillMaxWidth().padding(horizontal = inset).height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    )
}

/** One line of information or navigation: label (+ optional description) and a value or chevron.
 *  Clickable only when [onClick] is set; then it gets the controller focus ring. */
@Composable
fun NexusRow(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    value: String? = null,
    valueColor: Color? = null,
    @DrawableRes icon: Int? = null,
    chevron: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(6.dp)
    Row(
        modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.padFocusRing(shape).clip(shape).clickable(onClick = onClick) else Modifier)
            .heightIn(min = 52.dp)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (icon != null) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(6.dp)).background(colors.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(icon), contentDescription = null, tint = colors.onPrimaryContainer, modifier = Modifier.size(22.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
            if (description != null) {
                Spacer(Modifier.height(2.dp))
                Text(description, fontSize = 13.sp, lineHeight = 18.sp, color = colors.onSurfaceVariant)
            }
        }
        if (value != null) {
            Text(
                value,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = valueColor ?: colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (chevron) {
            Icon(painterResource(R.drawable.ic_nx_chevron), contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

/** Small label pill: region, format, "Last game". [accent] tints it for a state. */
@Composable
fun NexusChip(text: String, accent: Color? = null) {
    val colors = MaterialTheme.colorScheme
    Text(
        text,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = accent ?: colors.onSurface,
        maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(8.dp))
            .background(accent?.copy(alpha = 0.14f) ?: colors.surfaceVariant)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

/** The one big violet action of a screen. Presses scale down a touch (button feedback). */
@Composable
fun NexusPrimaryButton(
    label: String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = R.drawable.ic_nx_play,
    height: Dp = 56.dp,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(6.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, tween(120), label = "press")
    val indication = androidx.compose.foundation.LocalIndication.current
    Row(
        modifier.fillMaxWidth().height(height)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .padFocusRing(shape).clip(shape).background(colors.primary)
            .clickable(interactionSource = interaction, indication = indication, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(label, fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, color = colors.onPrimary)
    }
}

/** Secondary action: same shape, quiet surface. */
@Composable
fun NexusSecondaryButton(label: String, modifier: Modifier = Modifier, @DrawableRes icon: Int? = null, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(6.dp)
    Row(
        modifier.height(48.dp).padFocusRing(shape).clip(shape).background(colors.surfaceVariant)
            .clickable(onClick = onClick).padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
    }
}

/** Round icon button for headers (search, settings, back, favourite). */
@Composable
fun NexusIconButton(@DrawableRes icon: Int, description: String, tint: Color? = null, translucent: Boolean = false, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier.size(48.dp).padFocusRing(shape).clip(shape)
            .background(if (translucent) colors.background.copy(alpha = 0.6f) else colors.surface)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = description, tint = tint ?: colors.onSurface, modifier = Modifier.size(22.dp))
    }
}

/**
 * Cinematic backdrop for a game. The library only has box art (portrait), so the "key art" is the
 * game's own cover, enlarged and blurred, fading into the screen background; the sharp cover is
 * drawn on top by the caller. Blur needs Android 12+; older systems get the dimmed cover instead.
 */
@Composable
fun NexusGameBackdrop(game: GameInfo, modifier: Modifier = Modifier, art: Boolean = true, content: @Composable BoxScope.() -> Unit = {}) {
    val bg = MaterialTheme.colorScheme.background
    Box(modifier.clip(RoundedCornerShape(0.dp))) {
        // matchParentSize: the layers take the size the content gives the Box (it sits in scrolling
        // columns, where fillMaxSize would ask for infinite height).
        if (art) GameCoverArt(
            game,
            Modifier.matchParentSize()
                .graphicsLayer { scaleX = 1.35f; scaleY = 1.35f; alpha = if (Build.VERSION.SDK_INT >= 31) 0.85f else 0.45f }
                .then(if (Build.VERSION.SDK_INT >= 31) Modifier.blur(28.dp) else Modifier),
        )
        if (art) Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(0f to bg.copy(alpha = 0.35f), 0.55f to bg.copy(alpha = 0.55f), 1f to bg),
            ),
        )
        content()
    }
}

/** GameDB compatibility (0..5 after the app's shift) to a short label key, or null when unknown. */
fun compatLabelKey(compat: Int): String? = when (compat) {
    1 -> "nexus.compat.intro"
    2 -> "nexus.compat.menus"
    3 -> "nexus.compat.ingame"
    4 -> "nexus.compat.playable"
    5 -> "nexus.compat.perfect"
    else -> null
}

/** Compatibility as a chip, coloured only at the two ends of the scale. */
@Composable
fun NexusCompatChip(compat: Int) {
    val key = compatLabelKey(compat) ?: return
    val accent = when {
        compat >= 4 -> NexusColors.Ok
        compat <= 2 -> NexusColors.Warn
        else -> null
    }
    NexusChip(str(key), accent)
}

/** Nexus2 "PS2 clássico": the night-blue ground of the game page, shared by the main screens. */
val Ps2NightBrush = androidx.compose.ui.graphics.Brush.verticalGradient(
    listOf(Color(0xFF0A1F47), Color(0xFF050E24), Color(0xFF02060F)),
)

/**
 * Nexus2 switch for the app's settings — the same pill as the in-game menu's: the knob slides over
 * with a soft spring, the track takes the screen's accent (a game's genre colour on its own page).
 */
@Composable
fun NexusPillSwitch(checked: Boolean, enabled: Boolean = true) {
    val accent = MaterialTheme.colorScheme.primary
    val track by androidx.compose.animation.animateColorAsState(
        if (checked) accent.copy(alpha = if (enabled) 0.92f else 0.4f) else Color.White.copy(alpha = 0.08f),
        androidx.compose.animation.core.tween(180), label = "nx-pill-track",
    )
    val knob by androidx.compose.animation.animateColorAsState(
        if (checked) Color(0xFF050B1C) else Color(0xFFA9BBDA).copy(alpha = if (enabled) 1f else 0.5f),
        androidx.compose.animation.core.tween(180), label = "nx-pill-knob",
    )
    val x by androidx.compose.animation.core.animateDpAsState(
        if (checked) 20.dp else 2.dp,
        androidx.compose.animation.core.spring(dampingRatio = 0.72f, stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow),
        label = "nx-pill-x",
    )
    Box(
        Modifier.size(width = 42.dp, height = 24.dp).clip(androidx.compose.foundation.shape.CircleShape).background(track)
            .border(1.dp, if (checked) Color.Transparent else Color.White.copy(alpha = 0.20f), androidx.compose.foundation.shape.CircleShape),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.offset(x = x).size(20.dp).clip(androidx.compose.foundation.shape.CircleShape).background(knob))
    }
}

/** Frosted-glass card used by the redesigned settings pages. */
fun Modifier.nexusGlassCard(shape: RoundedCornerShape = RoundedCornerShape(22.dp)): Modifier =
    this.clip(shape)
        .background(Brush.verticalGradient(listOf(Color(0xFF16284D).copy(alpha = 0.55f), Color(0xFF0E1C3A).copy(alpha = 0.35f))))
        .border(1.dp, Color.White.copy(alpha = 0.12f), shape)

/**
 * Nexus2: a cover that floats a little above the page, like a game box on a table. The one place that
 * draws the large cover on Home and on the game's page; the caller sets the size and the aspect ratio.
 *
 * - Two shadows under it: a wide, soft, dark one (how high it floats; it falls mostly below, as under a
 *   light from above) and a short one hugging the edges (the box's volume). Drawn with the Canvas's own
 *   blur rather than Modifier.shadow, whose platform cap (about 19% opaque) all but vanishes on the
 *   navy page. The drawing is recorded once; nothing animates and nothing runs after it.
 * - A thin rim of blue light on the edges, brighter at the top-left. It outlines the art even when the
 *   art's own edge is dark (the black PlayStation 2 header) against the blurred, similar-coloured page.
 * - The art itself is untouched: no overlay, no filter, its proportions kept.
 *
 * Android 8 has no hardware blur for this, so there it keeps the platform shadow.
 */
@Composable
fun NexusCoverCard(game: GameInfo, modifier: Modifier = Modifier, radius: Dp = 14.dp, elevation: Dp = 18.dp) {
    val shape = RoundedCornerShape(radius)
    val lift = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        Modifier.drawBehind { drawCoverShadows(radius.toPx(), elevation.toPx()) }
    } else {
        Modifier.shadow(elevation, shape, clip = false)
    }
    Box(
        modifier
            .then(lift)
            .clip(shape)
            .border(1.dp, CoverRim, shape),
    ) {
        GameCoverArt(game, Modifier.fillMaxSize(), whole = true)
    }
}

/** Light catching the cover's edge: pale blue at the top-left, almost gone in the middle, soft blue at the bottom-right. */
private val CoverRim = Brush.linearGradient(
    0f to Color(0xFFB4D2FF).copy(alpha = 0.70f),
    0.45f to Color(0xFF7FB3FF).copy(alpha = 0.08f),
    1f to Color(0xFF7FB3FF).copy(alpha = 0.30f),
)

private fun DrawScope.drawCoverShadows(corner: Float, elevation: Float) {
    val w = size.width
    val h = size.height
    drawIntoCanvas { canvas ->
        val c = canvas.nativeCanvas
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        // 1) The wide shadow: navy-black (the page's own darkest tone, not grey), pushed down, a touch
        //    smaller than the cover so only its soft halo shows around the sides.
        paint.color = Color(0xFF01050F).copy(alpha = 0.72f).toArgb()
        paint.maskFilter = android.graphics.BlurMaskFilter(elevation * 1.15f, android.graphics.BlurMaskFilter.Blur.NORMAL)
        val inset = elevation * 0.12f
        val drop = elevation * 0.55f
        c.drawRoundRect(inset, inset + drop, w - inset, h - inset + drop, corner, corner, paint)
        // 2) The contact shadow: short and close, so the edge has volume.
        paint.color = Color.Black.copy(alpha = 0.60f).toArgb()
        paint.maskFilter = android.graphics.BlurMaskFilter(elevation * 0.22f, android.graphics.BlurMaskFilter.Blur.NORMAL)
        val drop2 = elevation * 0.10f
        c.drawRoundRect(0f, drop2, w, h + drop2, corner, corner, paint)
    }
}
