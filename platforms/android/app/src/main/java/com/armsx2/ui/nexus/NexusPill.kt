package com.armsx2.ui.nexus

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.armsx2.R
import com.armsx2.ui.common.padFocusRing
import kotlinx.coroutines.delay

/**
 * Nexus2: the tone of a settings category. NOT a palette of its own: every tone is the live colour
 * scheme's `primary` nudged toward another token of that same scheme (`surface`, `onSurface`,
 * `secondary`, `onSurfaceVariant`), so a category is always a different INTENSITY of the screen's own
 * colour. That is what keeps it in step when the theme changes (all fifteen of them), and inside a
 * game's settings page, where `withGameAccent` swaps `primary` for the game's colour: the blends
 * follow it instead of fighting it.
 */
enum class NexusTone { Primary, Deep, Light, Cool, Muted, Soft }

@Composable
fun NexusTone.color(): Color {
    val c = MaterialTheme.colorScheme
    return when (this) {
        NexusTone.Primary -> c.primary
        NexusTone.Deep -> lerp(c.primary, c.surface, 0.30f)
        NexusTone.Light -> lerp(c.primary, c.onSurface, 0.30f)
        NexusTone.Cool -> lerp(c.primary, c.secondary, 0.65f)
        NexusTone.Muted -> lerp(c.primary, c.onSurfaceVariant, 0.55f)
        NexusTone.Soft -> lerp(c.secondary, c.onSurface, 0.20f)
    }
}

/**
 * Nexus2: a pill-shaped card for a settings category. A horizontal gradient of its [tone] (strong at
 * the icon, soft at the far end), a faint glow behind the icon, a thin edge lit the same way, and the
 * icon in a small translucent block. It eases in once (rise and fade, staggered by [enterDelayMs]),
 * eases to a new tone when the theme or the game changes it, and gives a short press (a small dip in
 * size and a brighter fill). Nothing here animates at rest. Takes the controller's focus ring like
 * [NexusRow], and no Modifier.shadow with a colour, which some GPU drivers draw as a black box.
 */
@Composable
fun NexusPillCard(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    @DrawableRes icon: Int? = null,
    tone: NexusTone = NexusTone.Primary,
    chevron: Boolean = true,
    enterDelayMs: Int = 0,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(40.dp)
    val base by animateColorAsState(tone.color(), tween(380), label = "pillTone")
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press = animateFloatAsState(if (pressed) 0.97f else 1f, spring(dampingRatio = 0.7f, stiffness = 600f), label = "pillPress")
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(enterDelayMs.toLong())
        shown = true
    }
    val enter = animateFloatAsState(if (shown) 1f else 0f, tween(420, easing = FastOutSlowInEasing), label = "pillEnter")
    val lift = if (pressed) 0.08f else 0f
    Row(
        modifier.fillMaxWidth()
            .graphicsLayer {
                val e = enter.value
                alpha = e
                translationY = (1f - e) * 18.dp.toPx()
                scaleX = press.value
                scaleY = press.value
            }
            .padFocusRing(shape)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(base.copy(alpha = 0.32f + lift), base.copy(alpha = 0.10f + lift))))
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(base.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(size.height * 0.8f, size.height * 0.5f),
                        radius = size.height * 1.6f,
                    ),
                )
            }
            .border(1.dp, Brush.horizontalGradient(listOf(base.copy(alpha = 0.45f), base.copy(alpha = 0.12f))), shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .heightIn(min = 68.dp)
            .padding(start = 16.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (icon != null) {
            val blockShape = RoundedCornerShape(14.dp)
            Box(
                Modifier.size(44.dp).clip(blockShape)
                    .background(base.copy(alpha = 0.22f))
                    .border(1.dp, base.copy(alpha = 0.30f), blockShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(icon), contentDescription = null, tint = lerp(base, colors.onSurface, 0.45f), modifier = Modifier.size(22.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
            if (description != null) {
                Spacer(Modifier.height(2.dp))
                Text(description, fontSize = 12.5.sp, lineHeight = 17.sp, color = colors.onSurfaceVariant)
            }
        }
        if (chevron) {
            Icon(painterResource(R.drawable.ic_nx_chevron), contentDescription = null, tint = lerp(base, colors.onSurface, 0.45f), modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * Nexus2: a pill-shaped tab. Unselected it is just a thin edge and quiet text. Selected, a main tab
 * ([compact] false) fills with its [tone] (a soft top light, text dark or light by the fill's own
 * luminance, so it reads in every theme) and a sub-tab ([compact] true) takes a tinted fill and a
 * tone-coloured edge: the second row never out-shouts the first. Fill, edge and text ease between
 * states, and so do tone changes, so moving from one group to the next fades instead of snapping. The
 * caller keeps what it already had around the tab (height, bring-into-view, the controller's
 * `controllerFocusable`), passed in [modifier].
 */
@Composable
fun NexusPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glyph: String? = null,
    tone: NexusTone = NexusTone.Primary,
    compact: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(50)
    val base by animateColorAsState(tone.color(), tween(380), label = "chipTone")
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press = animateFloatAsState(if (pressed) 0.95f else 1f, spring(dampingRatio = 0.7f, stiffness = 600f), label = "chipPress")
    val fillTop by animateColorAsState(
        when {
            !selected -> base.copy(alpha = 0f)
            compact -> base.copy(alpha = 0.30f)
            else -> lerp(base, Color.White, 0.14f)
        },
        tween(260), label = "chipFillTop",
    )
    val fillBottom by animateColorAsState(
        when {
            !selected -> base.copy(alpha = 0f)
            compact -> base.copy(alpha = 0.18f)
            else -> base.copy(alpha = 0.80f)
        },
        tween(260), label = "chipFillBottom",
    )
    val edge by animateColorAsState(
        if (selected) base.copy(alpha = 0.70f) else colors.onSurface.copy(alpha = 0.16f),
        tween(260), label = "chipEdge",
    )
    val onFill = if (lerp(base, Color.White, 0.07f).luminance() > 0.5f) Color(0xFF06101F) else Color.White
    val textColor by animateColorAsState(
        when {
            !selected -> colors.onSurfaceVariant
            compact -> colors.onSurface
            else -> onFill
        },
        tween(260), label = "chipText",
    )
    val gloss by animateFloatAsState(if (selected && !compact) 1f else 0f, tween(260), label = "chipGloss")
    Row(
        modifier
            .graphicsLayer {
                scaleX = press.value
                scaleY = press.value
            }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(fillTop, fillBottom)))
            .drawBehind {
                if (gloss > 0f) {
                    drawRect(
                        Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = 0.16f * gloss), Color.Transparent),
                            endY = size.height * 0.55f,
                        ),
                    )
                }
            }
            .border(1.dp, edge, shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Tab, onClick = onClick)
            .padding(horizontal = if (compact) 12.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (glyph != null) Text(glyph, fontSize = 13.sp, color = textColor)
        Text(label, maxLines = 1, style = MaterialTheme.typography.labelLarge, color = textColor)
    }
}
