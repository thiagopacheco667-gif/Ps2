package com.armsx2.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.armsx2.i18n.str
import kotlin.math.abs
import kotlin.math.roundToInt
import android.view.KeyEvent as AndroidKeyEvent
import androidx.core.content.edit

// Nexus2 (owner 20/12, after PR #144): the in-game menu goes back to the layout it had before the editor's Configurações
// were brought to the app. These are the settings rows exactly as they were then (copied from SettingsWidgets.kt before
// #144), drawn whenever [LocalClassicSettingsStyle] is true; the in-game menu sets it. The Ajustes outside the game keep
// the new rows. Remove this file once the owner picks the menu's new layout.

/** True inside the in-game menu: the settings rows draw as they did before PR #144. */
val LocalClassicSettingsStyle = staticCompositionLocalOf { false }

private val focusBlue = Color(0xFF3DA5FF)

/** Thin horizontal divider with left-anchored fade. Mirrors InGameOverlay's
 *  MenuDivider so settings rows tie visually into the existing overlay. */
@Composable
internal fun LegacySettingsDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(
                Brush.horizontalGradient(
                    listOf(MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), Color.Transparent)
                )
            ),
    )
}

/** Collapsible settings section: a tappable header (▸ collapsed / ▾ expanded) that
 *  shows or hides its content. Controller-focusable so a gamepad can open it. Shared
 *  by the Fixes / Pad / Performance / Renderer tabs to de-bloat long settings lists.
 *  [initiallyExpanded] lets a tab open its most-used section by default.
 *
 *  This is the de-bloating that the settings screens were built around, and it had stopped
 *  happening: the header rendered as plain text and `content()` was called unconditionally, with
 *  `initiallyExpanded` marked UNUSED_PARAMETER. Every tab was therefore one flat list of every
 *  option it owns — the reason the settings became unusable in landscape. Restoring it shortens
 *  Pad / Renderer / Performance / Advanced all at once.
 *
 *  State is [rememberSaveable] so a rotation does not re-collapse what the user just opened —
 *  landscape being exactly where the long lists hurt most. */
@Composable
internal fun LegacyCollapsibleSection(
    title: String,
    initiallyExpanded: Boolean = false,
    content: @Composable () -> Unit,
) {
    var expanded by androidx.compose.runtime.saveable.rememberSaveable(title) {
        mutableStateOf(initiallyExpanded)
    }
    if (!expanded && title in LocalSettingsSearchOpenSections.current) {
        // A settings-search jump targets a row (or this header) behind a collapsed section. Open
        // it before the jump selects its destination — the chain names every section to open, so
        // this needs no look at the rows this section would show.
        SideEffect { expanded = true }
    }
    val toggle = {
        expanded = !expanded
        com.armsx2.MenuSfx.play(
            if (expanded) com.armsx2.MenuSfx.Event.TOGGLE_ON else com.armsx2.MenuSfx.Event.TOGGLE_OFF
        )
    }
    Spacer(Modifier.height(10.dp))
    // Nexus2 redesign: a glass header with a chevron that turns as the section opens.
    val headShape = RoundedCornerShape(16.dp)
    val turn by androidx.compose.animation.core.animateFloatAsState(if (expanded) 90f else 0f, androidx.compose.animation.core.tween(200), label = "section-chevron")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(headShape)
            .background(Color.White.copy(alpha = 0.035f))
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.16f), headShape)
            .controllerFocusable("section.$title", headShape, onConfirm = toggle)
            .clickable(onClick = toggle)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        androidx.compose.material3.Icon(
            androidx.compose.ui.res.painterResource(com.armsx2.R.drawable.ic_nx_chevron),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(15.dp).graphicsLayer { rotationZ = turn },
        )
    }
    // Collapsed content is not composed at all, so its rows also drop out of the controller-focus
    // registry — a pad cannot land on a setting the user cannot see. A search jump opens the
    // section (above) before it selects anything, so the destination is always a visible row.
    if (expanded) content()
}

@Composable
internal fun LegacyHelpText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        modifier = modifier.padding(horizontal = 8.dp, vertical = 8.dp),
    )
}

/** Toggle row — label on left, status text on right. Tapping anywhere
 *  on the row flips the value via [onChange]. */
@Composable
internal fun LegacyToggleRow(
    label: String,
    value: Boolean,
    description: String? = null,
    field: String? = null,
    // The controller focus id; pass one where the same label repeats on a screen.
    focusId: String = label,
    onChange: (Boolean) -> Unit,
) {
    val tint = rowTint(field)
    // Menu SFX: a distinct on/off blip on every flip. Touch, the switch, and the controller's A
    // all route through this, so one wrapper covers every input path.
    val emit: (Boolean) -> Unit = {
        com.armsx2.MenuSfx.play(if (it) com.armsx2.MenuSfx.Event.TOGGLE_ON else com.armsx2.MenuSfx.Event.TOGGLE_OFF)
        onChange(it)
    }
    Surface(
        onClick = { emit(!value) },
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .controllerFocusable(
                controllerId = "toggle:$focusId",
                // Only A flips it, so Left/Right can move focus past the switch without toggling it.
                onConfirm = { emit(!value) },
            ),
        shape = RoundedCornerShape(16.dp),
        color = tint.container,
        border = androidx.compose.foundation.BorderStroke(1.dp, tint.border),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = if (description == null) 64.dp else 78.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(label, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f).overrideMarker(tint, 21.sp))
                    RevertToGlobalButton(field)
                    if (description != null) InfoHint(label, description)
                }
                if (description != null) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        description,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        maxLines = 1, // Nexus2: one line; the full text is in the ⓘ next to the title
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            com.armsx2.ui.nexus.NexusPillSwitch(value)
        }
    }
}

/** Integer slider row — label + current value on top line, custom slim
 *  slider below. Replaces Material3's chunky default with a Canvas-drawn
 *  slider that matches the overlay's thin-line aesthetic: 3dp track,
 *  tick dots at each discrete step, 5dp thumb with a soft halo. Drag
 *  and tap-to-position both update the value.
 *
 *  [onReset], when non-null, puts a Reset chip on the row and wires the controller's
 *  confirm button to it. Pass null when the value already IS the default — "is there
 *  something to reset" is the caller's question to answer, and it's the same question as
 *  "should the chip show", so the nullability carries both rather than making callers keep
 *  a separate flag in sync. Confirm is otherwise dead on a slider row (left/right do the
 *  adjusting), so this costs the controller no extra focus stops. */
@Composable
internal fun LegacyIntSliderRow(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    description: String? = null,
    valueFormatter: (Int) -> String = { it.toString() },
    onReset: (() -> Unit)? = null,
    field: String? = null,
    onChange: (Int) -> Unit,
) {
    val tint = rowTint(field)
    // Include the call-site composite-key hash so two sliders that happen to share a
    // label (e.g. the OSD-scale and border-scale rows both labelled "UI Size") get
    // DISTINCT registry ids — otherwise one overwrites the other and the controller
    // skips right over it.
    val sliderId = "slider:$label:${androidx.compose.runtime.currentCompositeKeyHash}"
    // Menu SFX: a soft tick as the value changes (throttled in MenuSfx so a touch drag ticks
    // instead of buzzing) and the reset blip on Reset. Both cover touch and controller — the
    // DiscreteSlider drag / reset chip and the controller's left/right/confirm route through here.
    val onChangeSfx: (Int) -> Unit = { com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SLIDER); onChange(it) }
    val onResetSfx: (() -> Unit)? = onReset?.let { r -> { com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.RESET); r() } }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .controllerFocusable(
                controllerId = sliderId,
                onConfirm = onResetSfx,
                onLeft = { onChangeSfx((value - 1).coerceAtLeast(min)) },
                onRight = { onChangeSfx((value + 1).coerceAtMost(max)) },
            ),
        shape = RoundedCornerShape(16.dp),
        color = tint.container,
        border = androidx.compose.foundation.BorderStroke(1.dp, tint.border),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = if (description == null) 76.dp else 94.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(label, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f).overrideMarker(tint, 21.sp))
                        RevertToGlobalButton(field)
                        if (description != null) InfoHint(label, description)
                    }
                    if (description != null) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            description,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 14.sp,
                            lineHeight = 19.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    valueFormatter(value),
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (onReset != null) {
                    Spacer(Modifier.width(10.dp))
                    // Its own Surface rather than a registry row: the controller reaches
                    // this through the slider's confirm, so a second focus stop per
                    // modified parameter would only pad the D-pad walk.
                    Surface(
                        onClick = onResetSfx ?: onReset,
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                    ) {
                        Text(
                            str("action.reset"),
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            DiscreteSlider(
                value = value,
                min = min,
                max = max,
                onChange = onChangeSfx,
            )
        }
    }
}

/** Custom slim discrete slider. Canvas-drawn so we don't have to fight
 *  Material's default touch target / thumb sizing. The thumb sits at the
 *  current step, tick dots mark every step in the range, and the active
 *  track fills from min to the current value in PS2 blue. */
@Composable
private fun DiscreteSlider(
    value: Int,
    min: Int,
    max: Int,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val steps = (max - min).coerceAtLeast(1)
    val frac = ((value - min).toFloat() / steps.toFloat()).coerceIn(0f, 1f)
    // pointerInput is keyed only on (min, max), so its gesture coroutine captures
    // the onChange lambda from first composition and never restarts. That stale
    // lambda also captures a stale Settings snapshot, so editing one slider after
    // another reverted the first (the EE Cycle Rate/Skip bug). Route every gesture
    // through the always-current lambda instead.
    val latestOnChange by rememberUpdatedState(onChange)
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val inactiveTickColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
    val thumbHighlight = MaterialTheme.colorScheme.onPrimary

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(min, max) {
                // -- Approach C: axis-arbitrated gesture, built from first principles on
                // awaitPointerEvent so the parent verticalScroll and this slider never
                // both act on the same drag.
                //
                // The slider lives inside a Column with Modifier.verticalScroll. That
                // scroll container installs its OWN pointer handler that, once it detects
                // vertical touch-slop, starts consuming the drag (marking each change as
                // consumed) to move the list. Our handler must therefore:
                //   1. Never mutate the value on a bare touch-down (the OLD bug: down
                //      immediately jogged the slider even when the user meant to scroll).
                //   2. Wait past touch-slop and decide by DOMINANT AXIS:
                //        - vertical wins  -> do nothing, leave the change UNconsumed so
                //          the parent verticalScroll takes over and scrolls the list.
                //        - horizontal wins -> claim the pointer (consume) and drive the
                //          value, following the finger live until lift.
                //   3. Stay ONE awaitEachGesture so tap + drag share the same pointer and
                //      a drag doesn't stall after its first jump (the OTHER old bug).
                //   4. Route every value write through latestOnChange (never the captured
                //      onChange), so editing this slider can't revert a sibling.
                val edgePx = 6.dp.toPx()
                fun frac(x: Float): Float {
                    val usable = (size.width - edgePx * 2).coerceAtLeast(1f)
                    return ((x - edgePx) / usable).coerceIn(0f, 1f)
                }
                fun commit(x: Float) {
                    latestOnChange(min + (frac(x) * steps).roundToInt())
                }
                val slop = viewConfiguration.touchSlop

                awaitEachGesture {
                    // awaitFirstDown(requireUnconsumed = false): suspends until the first
                    // pointer presses inside our bounds, returning that PointerInputChange.
                    // We do NOT consume it and we do NOT touch the value yet — a touch-down
                    // that turns into a vertical scroll must leave the slider untouched.
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val pointerId: PointerId = down.id
                    var totalDx = 0f
                    var totalDy = 0f
                    var mode = 0 // 0 = undecided, 1 = horizontal (ours), 2 = vertical (parent's)

                    // Accumulate motion until we cross touch-slop, then lock the axis.
                    // Pass ordering is the whole reason this works: the slider is a
                    // DESCENDANT of the verticalScroll node, and on PointerEventPass.Main
                    // events dispatch child -> ancestor. So on Main WE (the child) see each
                    // move BEFORE verticalScroll does. If we lock horizontal and consume,
                    // the parent never gets an unconsumed move and cannot scroll. If we lock
                    // vertical and DON'T consume, verticalScroll — running right after us on
                    // the same Main event — receives the unconsumed move and scrolls. The
                    // isConsumed early-out below is a belt-and-suspenders guard for the rare
                    // case some other node consumed first; it is not the primary mechanism.
                    while (mode == 0) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (!change.pressed) break // lifted before slop -> treat as tap below

                        // If an ancestor already consumed this change (e.g. the parent's
                        // vertical-scroll handler locked the drag), concede: vertical wins,
                        // stop arbitrating, and never write the value.
                        if (change.isConsumed) { mode = 2; break }

                        val d = change.positionChange() // per-event delta in local px
                        totalDx += d.x
                        totalDy += d.y
                        if (abs(totalDx) >= slop || abs(totalDy) >= slop) {
                            // Dominant-axis decision at the moment slop is first crossed.
                            mode = if (abs(totalDx) >= abs(totalDy)) 1 else 2
                        }
                    }

                    when (mode) {
                        1 -> {
                            // Horizontal drag is ours. Seed the value from the current finger
                            // position, then follow it live. Consume each change so the parent
                            // verticalScroll can't also steal this gesture.
                            var pos = down.position.x + totalDx
                            commit(pos)
                            var active = true
                            while (active) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val change = event.changes.firstOrNull { it.id == pointerId }
                                if (change == null || !change.pressed) { active = false }
                                else {
                                    pos = change.position.x
                                    commit(pos)
                                    change.consume() // claim it; blocks parent scroll
                                }
                            }
                        }
                        2 -> {
                            // Vertical won (or the parent already claimed it). Do nothing:
                            // leave every change UNconsumed so Modifier.verticalScroll drives
                            // the list. The slider value is never modified.
                        }
                        else -> {
                            // mode == 0: the arbitration loop exited via the !change.pressed
                            // break (the pointer lifted) before either axis crossed slop. That
                            // is exactly a clean tap. Because total motion stayed under
                            // touch-slop it cannot have been the start of a scroll, so it is
                            // safe to set the value to the tapped position (spec nice-to-have).
                            if (abs(totalDx) < slop && abs(totalDy) < slop) {
                                commit(down.position.x + totalDx)
                            }
                        }
                    }
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val edgePx = 6.dp.toPx()
            val usable = (size.width - edgePx * 2).coerceAtLeast(1f)
            val centerY = size.height / 2f
            val trackThickness = 4.dp.toPx()
            val trackY = centerY - trackThickness / 2f

            // Inactive track (full width between edge insets).
            drawRoundRect(
                color = inactiveTrackColor,
                topLeft = Offset(edgePx, trackY),
                size = Size(usable, trackThickness),
                cornerRadius = CornerRadius(trackThickness / 2f),
            )
            // Active fill (min → current value).
            drawRoundRect(
                color = activeColor,
                topLeft = Offset(edgePx, trackY),
                size = Size(usable * frac, trackThickness),
                cornerRadius = CornerRadius(trackThickness / 2f),
            )

            // Tick dots — only when the step count is small enough to read.
            // Cycle Rate is -3..3 (7 steps), Cycle Skip is 0..3 (4 steps),
            // both well within range. For wider sliders the ticks would
            // crowd, so we skip them.
            if (steps in 2..12) {
                val tickRadius = 2.dp.toPx()
                for (i in 0..steps) {
                    val tickFrac = i.toFloat() / steps
                    val tickX = edgePx + usable * tickFrac
                    val onActive = tickFrac <= frac
                    drawCircle(
                        color = if (onActive) activeColor else inactiveTickColor,
                        radius = tickRadius,
                        center = Offset(tickX, centerY),
                    )
                }
            }

            // Thumb: outer halo + solid body + inner highlight pip. The
            // halo softens the dot against the dim backdrop without making
            // the thumb feel as heavy as Material's default 20dp circle.
            val thumbX = edgePx + usable * frac
            drawCircle(
                color = activeColor.copy(alpha = 0.25f),
                radius = 11.dp.toPx(),
                center = Offset(thumbX, centerY),
            )
            drawCircle(
                color = activeColor,
                radius = 8.dp.toPx(),
                center = Offset(thumbX, centerY),
            )
            drawCircle(
                color = thumbHighlight,
                radius = 2.5.dp.toPx(),
                center = Offset(thumbX, centerY),
            )
        }
    }
}

/** Segmented chooser row — label on left, horizontal chip strip on right.
 *  Each option is a tappable chip; selected chip highlights in PS2 blue.
 *  Suitable for short option lists (3–6) — for longer lists prefer a
 *  dropdown widget (TODO when needed). */
@Composable
internal fun LegacySegmentedRow(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    description: String? = null,
    field: String? = null,
    onChange: (Int) -> Unit,
) {
    val tint = rowTint(field)
    // Menu SFX: a select blip when the chosen option changes — covers the chip tap and the
    // controller's confirm/left/right, which all route through onChange.
    val emit: (Int) -> Unit = { com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SELECT); onChange(it) }
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(tint.container)
            .border(1.dp, tint.border, RoundedCornerShape(16.dp))
            .controllerFocusable(
                controllerId = "segmented:$label",
                onConfirm = {
                    if (options.isNotEmpty())
                        emit((selectedIndex + 1).legacyFloorMod(options.size))
                },
                onLeft = {
                    if (options.isNotEmpty())
                        emit((selectedIndex - 1).coerceAtLeast(0))
                },
                onRight = {
                    if (options.isNotEmpty())
                        emit((selectedIndex + 1).coerceAtMost(options.lastIndex))
                },
            )
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f).overrideMarker(tint, 21.sp))
                RevertToGlobalButton(field)
                if (description != null) InfoHint(label, description)
            }
            if (description != null) {
                Spacer(Modifier.height(3.dp))
                Text(
                    description,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    maxLines = 1, // Nexus2: one line; the full text is in the ⓘ next to the title
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                options.forEachIndexed { idx, option ->
                    val on = idx == selectedIndex
                    // Nexus2 redesign: capsules — the active one in the screen's accent glass.
                    val pill = RoundedCornerShape(50)
                    Box(
                        Modifier
                            .defaultMinSize(minHeight = 38.dp)
                            .clip(pill)
                            .background(if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent)
                            .border(
                                1.dp,
                                if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.12f),
                                pill,
                            )
                            .clickable { emit(idx) }
                            .padding(horizontal = 15.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            option,
                            color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 14.sp,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
    }
}

/** Multi-row variant for longer option lists. Keeps deinterlacing / hardware
 *  download choices readable inside the compact in-game overlay instead of
 *  letting a long chip strip run off-screen. */
@Composable
internal fun LegacySegmentedGridRow(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    columns: Int = 3,
    description: String? = null,
    field: String? = null,
    onChange: (Int) -> Unit,
) {
    val tint = rowTint(field)
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(tint.container)
            .border(1.dp, tint.border, RoundedCornerShape(16.dp))
            .controllerFocusable(
                controllerId = "segmented-grid:$label",
                onConfirm = {
                    if (options.isNotEmpty())
                        onChange((selectedIndex + 1).legacyFloorMod(options.size))
                },
                onLeft = {
                    if (options.isNotEmpty())
                        onChange((selectedIndex - 1).coerceAtLeast(0))
                },
                onRight = {
                    if (options.isNotEmpty())
                        onChange((selectedIndex + 1).coerceAtMost(options.lastIndex))
                },
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f).overrideMarker(tint, 21.sp))
                RevertToGlobalButton(field)
                if (description != null) InfoHint(label, description)
            }
            if (description != null) {
                Spacer(Modifier.height(3.dp))
                Text(
                    description,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    maxLines = 1, // Nexus2: one line; the full text is in the ⓘ next to the title
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(10.dp))
            val visibleColumns = columns.coerceIn(1, 3)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.chunked(visibleColumns).forEachIndexed { rowIndex, rowOptions ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        rowOptions.forEachIndexed { colIndex, option ->
                            val idx = rowIndex * visibleColumns + colIndex
                            val on = idx == selectedIndex
                            Box(
                                Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 50.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                                    .border(
                                        1.dp,
                                        if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                                        RoundedCornerShape(6.dp),
                                    )
                                    .clickable { onChange(idx) }
                                    .padding(horizontal = 7.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    option,
                                    color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 14.sp,
                                    lineHeight = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                        repeat(visibleColumns - rowOptions.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

private fun Int.legacyFloorMod(modulus: Int): Int =
    if (modulus <= 0) 0 else ((this % modulus) + modulus) % modulus
