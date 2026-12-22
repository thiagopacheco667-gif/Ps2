package com.armsx2.ui.settings

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import com.armsx2.ui.nexus.ajFocusRing
import com.armsx2.ui.nexus.ajBleed
import com.armsx2.ui.nexus.ajRowLine
import com.armsx2.ui.nexus.ajSwitchSemantics
import com.armsx2.ui.nexus.Aj
import androidx.compose.ui.draw.drawBehind
import com.armsx2.ui.nexus.AjCard
import com.armsx2.ui.nexus.AjLabel
import com.armsx2.ui.nexus.AjSwitch
import com.armsx2.ui.nexus.LocalAjInCard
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

/**
 * Shared widget primitives for the in-game settings tabs. Style matches
 * InGameOverlay's MenuRow — left-anchored alpha aura on the row bg,
 * white text, transparent borders. Each row is 24dp tall to keep the
 * tab content fitting in the same 75% screen height the Playing-Now
 * tab uses.
 *
 * A row that edits a [com.armsx2.config.Settings] field names it with `field`, the key
 * Settings.toJson uses. That is what tints the row (see [OverrideMarks]): green where the game
 * database sets it for the game, soft red where it is not at a default. Each also gets a small marker,
 * a diamond for the database and a circle for the player, so it does not rest on colour alone. A row with no
 * `field` (an app preference, a preset, a picker over several fields) is never tinted.
 */


val LocalSettingsScrollState = staticCompositionLocalOf<ScrollState?> { null }

/** The resolved CollapsibleSection titles a settings-search jump must open — the destination's
 * section chain from the search index. Set only while search is resolving a jump, empty the rest
 * of the time. Knowing the chain up front is what lets a collapsed section open for the jump
 * without ever composing its rows to discover where the target lives. */
internal val LocalSettingsSearchOpenSections = staticCompositionLocalOf<Set<String>> { emptySet() }

/** The exclusive input layer the surrounding content belongs to — null on a base screen, a
 *  modal's key inside PadModal's host, which is the only thing that ever provides it.
 *
 *  Ambient rather than a parameter on [controllerFocusable] because every shared widget has to
 *  layer correctly the moment it is placed inside a modal, and a per-widget argument is a rule
 *  forty call sites have to remember. Position in the tree is the one spelling of "which layer
 *  am I in" that cannot be got wrong. */
internal val LocalNavLayer = staticCompositionLocalOf<String?> { null }

@Composable
fun settingsScrollState(): ScrollState = LocalSettingsScrollState.current ?: remember { ScrollState(0) }

/** The blue the tabs write in: the settings' own, and in the in-game menu the one it had. */
@Composable
internal fun settingsBlue(): Color = if (LocalClassicSettingsStyle.current) com.armsx2.ui.Colors.pasx2_blue else Aj.Blue

/** The note under a tab's own button row: grey and regular like every description, not bold blue (owner's video, 22/12). */
@Composable
internal fun SettingsNote(text: String) {
    if (LocalClassicSettingsStyle.current) Text(text, color = com.armsx2.ui.Colors.pasx2_blue, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    else Text(text, color = Aj.Muted, fontFamily = Aj.Font, fontSize = 13.sp, lineHeight = 18.sp)
}

/** A tab's opening line, inside the page's card. */
@Composable
internal fun Modifier.settingsIntroPad(): Modifier =
    if (LocalClassicSettingsStyle.current) padding(bottom = 8.dp) else padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp)

/** A tab's own button row keeps the other rows' distance from the card's edges. */
@Composable
internal fun Modifier.settingsRowPad(): Modifier =
    if (LocalClassicSettingsStyle.current) padding(horizontal = 6.dp, vertical = 5.dp) else padding(horizontal = 16.dp, vertical = 12.dp)

/** Horizontal background gradient that matches the divider direction. */
@Composable
internal fun rowAura() = Brush.horizontalGradient(
    listOf(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.055f), Color.Transparent),
)

internal object SettingsControllerNav {
    private data class Item(
        val id: String,
        val onConfirm: (() -> Unit)?,
        val onLeft: (() -> Unit)?,
        val onRight: (() -> Unit)?,
        val layer: String? = null,
    )

    /** One entry per modal currently claiming input. [restoreId] is the selection that was
     *  live when it opened, so closing it can put the user back where they were. */
    private class Layer(val key: String, val restoreId: String?)

    // Exclusive input layers. Only items registered with the TOP layer participate in nav, so
    // a modal's selection cannot "escape" into the screen still composed behind its scrim.
    //
    // A stack rather than the single slot this started as, for two reasons. Modals nest (the
    // library's exit confirm is raised from inside the overflow panel), and the save-the-
    // previous-value/restore-on-close idiom that a single slot forces is wrong whenever two
    // sibling subtrees dispose in the order Compose happens to pick: the survivor is left
    // holding a layer that is no longer active, so it looks fine and answers nothing.
    //
    // Written only via pushLayer/popLayer: by PadModal, and by the in-game menu's Friends panel.
    // Everything else reads.
    private val layers = mutableStateListOf<Layer>()

    /** The layer that currently owns input; null when the base screen does. */
    val activeLayer: String? get() = layers.lastOrNull()?.key

    // An UNREGISTERED id is in no layer at all. Spelling that out matters: the map
    // lookup yields null for both "not registered" and "registered at the base
    // layer", so the old one-line form answered TRUE for an unknown id whenever no
    // layer was active — which is exactly the case the callers below have to
    // distinguish.
    private fun inActiveLayer(id: String): Boolean {
        val item = registry[id] ?: return false
        return item.layer == activeLayer
    }

    /** Claim [key] as the exclusive input layer and park the outside selection — that row is
     *  un-navigable now, and a ring left lit on it reads as stuck. */
    fun pushLayer(key: String) {
        layers.add(Layer(key, selectedId.value))
        selectedId.value = null
        selectedIndex.intValue = -1
        scrollVelocity.floatValue = 0f
    }

    /** Release [key]. Removed BY KEY, never "drop the top" — see the note on [layers].
     *  Restores the selection the layer interrupted, so closing a row's info panel returns
     *  you to that row rather than to the top of the pane, which reads as a scroll bug and is
     *  really a nav bug. */
    fun popLayer(key: String) {
        val index = layers.indexOfLast { it.key == key }
        if (index < 0) return
        val gone = layers.removeAt(index)
        if (lateFocus?.layer == key) lateFocus = null
        // Only the layer that was actually on top hands the selection back; a layer buried
        // under a still-open modal must not disturb what that modal has focused.
        if (index != layers.size) return
        selectedId.value = gone.restoreId?.takeIf { inActiveLayer(it) }
        selectedIndex.intValue = orderedIds().indexOf(selectedId.value)
        scrollVelocity.floatValue = 0f
    }

    // Persistent registry keyed by row id. Each row UPSERTS its latest closures
    // on every composition (via SideEffect in controllerFocusable) and removes
    // itself on dispose. This is the fix for adjust skipping / getting stuck:
    // the old begin/register/end list assumed every row re-registers on every
    // recomposition, but when you change ONE value only that row recomposes —
    // RootTabs (which calls begin/end) does not — so the list kept a STALE
    // closure capturing the old index, and the next press either no-op'd
    // ("stuck") or double-stepped ("skip"). A registry keyed by id always holds
    // the freshest closure regardless of which rows recomposed.
    private val registry = LinkedHashMap<String, Item>()
    // On-screen position (y, x) per id, fed by controllerFocusable's
    // onGloballyPositioned. Nav order follows this (top→bottom, left→right) so it
    // matches what the user sees even when a section appears later than others
    // (e.g. the memcard "New Card" form, which registers after the card list but
    // is drawn above it).
    private val positions = HashMap<String, Pair<Float, Float>>()
    // Measured width per id, for telling which column a control sits in (see [columnScreens]).
    private val widths = HashMap<String, Float>()
    private val selectedId = mutableStateOf<String?>(null)

    /** How many screens laid out in side-by-side columns are up (the texture and patch managers),
     *  counted through [ColumnControllerNav]. While any is up and no modal owns input, Up/Down stay
     *  in the selection's column and Left/Right reach the next column even where nothing sits level
     *  with the selection. A count, so two such screens overlapping in a transition cannot switch
     *  it off for each other. */
    internal var columnScreens = 0
    val selectedIndex = mutableIntStateOf(-1)
    val scrollVelocity = mutableFloatStateOf(0f)

    /** The id of the currently highlighted control (null if none). Screens read
     *  this to react to WHICH control is focused — e.g. the settings hub snaps its
     *  scroll to the very top when a category chip regains focus. */
    fun currentSelectedId(): String? = selectedId.value

    fun setPosition(id: String, x: Float, y: Float, width: Float = 0f) {
        positions[id] = y to x
        widths[id] = width
    }

    private fun orderedIds(): List<String> {
        // Sort by measured y (then x). Items that haven't reported a position YET — an
        // off-screen row before its first layout, or a freshly-shown one — INHERIT the
        // previous registered item's y instead of sinking to Float.MAX_VALUE at the bottom.
        // Registration order (LinkedHashMap) mirrors visual order, so an unmeasured row stays
        // navigable in place. Without this, Down from a measured row skipped every unmeasured
        // neighbour and jumped to the next measured item (e.g. past a long driver list to the
        // next dropdown header). A stable insertion-order tiebreak keeps same-y rows in order.
        var lastY = 0f
        val effY = HashMap<String, Float>(registry.size)
        val idx = HashMap<String, Int>(registry.size)
        var i = 0
        val layerIds = registry.keys.filter { inActiveLayer(it) }
        for (id in layerIds) {
            positions[id]?.first?.let { lastY = it }
            effY[id] = lastY
            idx[id] = i++
        }
        return layerIds.sortedWith(
            compareBy(
                { effY[it] ?: 0f },
                { positions[it]?.second ?: 0f },
                { idx[it] ?: 0 },
            ),
        )
    }

    fun register(
        id: String,
        onConfirm: (() -> Unit)? = null,
        onLeft: (() -> Unit)? = null,
        onRight: (() -> Unit)? = null,
        layer: String? = null,
    ) {
        // Upsert — replacing an existing key keeps its insertion order (stable
        // visual order) while refreshing the closures to the current value.
        registry[id] = Item(id, onConfirm, onLeft, onRight, layer)
        if (selectedId.value == id)
            selectedIndex.intValue = orderedIds().indexOf(id)
        lateFocus?.let { late ->
            when {
                // The pad has moved since, or another modal is on top: that selection stands.
                late.layer != activeLayer || selectedId.value != late.fallback -> lateFocus = null
                id == late.id && layer == late.layer -> {
                    lateFocus = null
                    selectById(id)
                }
            }
        }
    }

    /** A modal's initial focus that had not registered yet when the modal opened, because the
     *  content it belongs to comes a moment later (the Icon Museum's panel, once its icons have
     *  loaded). The modal opens on [fallback] meanwhile, and [id] takes over when it registers,
     *  as long as the selection is still on [fallback]. */
    private class LateFocus(val layer: String?, val id: String, val fallback: String?)
    private var lateFocus: LateFocus? = null

    /** For PadModal: [id], the focus [layer] asked for on open, is not there yet. Select it when
     *  it registers, unless the pad has moved by then. A null [layer] is the base screen's (the
     *  in-game menu reopening on the control it was left on). */
    fun focusWhenRegistered(layer: String?, id: String) {
        lateFocus = LateFocus(layer, id, selectedId.value)
    }

    fun unregister(id: String) {
        registry.remove(id)
        positions.remove(id)
        widths.remove(id)
        // Handing the selection to the first control scrolls the page there. With the pad driving
        // that keeps it somewhere reachable; under touch it only flung the page to the top when a
        // tapped row went away, so the selection is dropped instead.
        if (selectedId.value == id)
            selectedId.value = if (com.armsx2.ui.common.PadInput.active.value) orderedIds().firstOrNull() else null
        selectedIndex.intValue = orderedIds().indexOf(selectedId.value)
    }

    fun clearSelection() {
        selectedId.value = null
        selectedIndex.intValue = -1
        scrollVelocity.floatValue = 0f
    }

    /** Highlight + scroll to the row or section header whose id derives from [label] — used by
     *  settings search after its jump has opened the destination's sections. Sliders append a
     *  composition hash, so those are matched by prefix. Returns true only after the destination
     *  control is visibly composed and registered. */
    fun selectByLabel(label: String): Boolean {
        val ids = orderedIds()
        val id = ids.firstOrNull { settingsRowMatchesLabel(it, label) }
            ?: ids.firstOrNull { settingsSectionMatchesLabel(it, label) }
            ?: return false
        selectedId.value = id
        selectedIndex.intValue = ids.indexOf(id)
        return true
    }

    /** Focus a specific control by id. Returns false when it hasn't registered yet, so a caller
     *  that composes its controls in the same frame can retry.
     *
     *  Exists for modal layers (see ConfirmOverlay): the home screen decides whether the D-pad
     *  belongs to this registry or to the cover grid by asking [hasSelection], so a modal that
     *  merely claims [activeLayer] without also taking a selection would lose its first press to
     *  the grid behind the scrim. */
    fun selectById(id: String): Boolean {
        val ids = orderedIds()
        val index = ids.indexOf(id)
        if (index < 0) return false
        selectedId.value = id
        selectedIndex.intValue = index
        return true
    }

    /** Highlight the first item of the active layer, silently. The fallback a modal takes when
     *  it names no initial focus, or names one that never registered — so a modal can only be
     *  left with nothing selected if it contains nothing focusable at all. Silent because this
     *  fires as the modal appears, and a nav click there sounds like a press the user didn't
     *  make. */
    fun selectFirstInLayer(sfx: Boolean = false): Boolean = selectEdgeOfLayer(first = true, sfx = sfx)

    /** True when a registered item in the active layer is currently highlighted —
     *  i.e. the registry "lane" owns D-pad focus (used by the home screen to split
     *  input between the cover grid and the toolbar/recents lane). */
    fun hasSelection(): Boolean =
        selectedId.value?.let { registry.containsKey(it) && inActiveLayer(it) } == true

    /** Highlight the first (or last) item of the ACTIVE LAYER in visual order. Used when a
     *  direction arrives with nothing selected yet — travelling down or right lands on the
     *  first item, up or left on the last, which is what makes the very first press after a
     *  surface appears feel like it entered from the edge you pushed from. */
    private fun selectEdgeOfLayer(first: Boolean, sfx: Boolean = true): Boolean {
        val ids = orderedIds()
        if (ids.isEmpty()) return false
        val next = if (first) 0 else ids.lastIndex
        val changed = selectedId.value != ids[next]
        selectedId.value = ids[next]
        selectedIndex.intValue = next
        if (changed && sfx) com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.NAV)
        return true
    }

    /** 2D spatial navigation over the captured on-screen positions: move to the nearest
     *  focusable in the (dx, dy) direction. Rows of side-by-side controls need this — a flat
     *  1D step makes a two-button row feel stuck on its first button, because every direction
     *  just walks the list. Vertical steps exactly one row and then lands on the item in that
     *  row nearest the current x; horizontal takes the nearest item in that direction on
     *  (roughly) the same row. Confined to the active layer. positions[id] = (y, x). */
    fun moveSpatial(dx: Int, dy: Int): Boolean {
        if (dx == 0 && dy == 0) return false
        val curId = selectedId.value
        val cur = curId?.let { positions[it] }
        if (cur == null) return selectEdgeOfLayer(first = dx > 0 || dy > 0)
        val cy = cur.first
        val cx = cur.second
        val rowTol = 28f // px; items within this |dy| count as the same visual row

        // Candidates come from orderedIds(), NOT from the raw positions map. Two things
        // ride on that. It confines the move to the ACTIVE LAYER — this function used to
        // scan every measured item on screen, so a modal's selection could step straight
        // out through its own scrim onto a row behind it, defeating the one mechanism
        // built to prevent that. And it makes the scan deterministic: positions is a
        // HashMap, so the old iteration order was arbitrary, and any tie between two
        // equally-good candidates was settled differently from run to run.
        val all = orderedIds().mapNotNull { id ->
            if (id == curId) null else positions[id]?.let { id to it }
        }
        val columns = columnScreens > 0 && activeLayer == null
        // In a column layout, Up/Down look in the selection's own column first: the controls whose
        // width overlaps its width. Only when that column has nothing more that way do they look
        // everywhere, as before, so a column's end is never a dead end.
        val curWidth = curId?.let { widths[it] } ?: 0f
        val inColumn = { id: String, p: Pair<Float, Float> ->
            val w = widths[id] ?: 0f
            p.second < cx + curWidth && cx < p.second + w
        }
        val target = (if (columns && dy != 0) spatialTarget(dx, dy, cy, cx, rowTol, all.filter { (id, p) -> inColumn(id, p) }) else null)
            ?: spatialTarget(dx, dy, cy, cx, rowTol, all)
            // Left/Right with nothing level with the selection: in a column layout, the nearest
            // control that way, the closest in height first.
            ?: if (columns && dx != 0) {
                all.filter { (_, p) -> if (dx > 0) p.second - cx > 1f else p.second - cx < -1f }
                    .minByOrNull { (_, p) -> abs(p.first - cy) + abs(p.second - cx) * 0.25f }?.first
            } else null

        if (target == null) return false
        selectedId.value = target
        selectedIndex.intValue = orderedIds().indexOf(target)
        com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.NAV)
        return true
    }

    /** The control a move lands on among [candidates] (id to (y, x)), or null: the rules
     *  [moveSpatial] describes. */
    private fun spatialTarget(
        dx: Int,
        dy: Int,
        cy: Float,
        cx: Float,
        rowTol: Float,
        candidates: List<Pair<String, Pair<Float, Float>>>,
    ): String? {
        return if (dy != 0) {
            // Vertical: step exactly ONE row in the travel direction, then land on the
            // item in that row whose x is closest to the current x. Row-based (not a
            // per-item distance score) so Up and Down are symmetric and can never skip
            // a row or pick a far diagonal item — the old score could make Up land
            // nowhere useful on the card grid.
            var rowY: Float? = null
            for ((_, p) in candidates) {
                val py = p.first
                if (dy < 0 && py >= cy - rowTol) continue   // need a row strictly above
                if (dy > 0 && py <= cy + rowTol) continue   // need a row strictly below
                rowY = when {
                    rowY == null -> py
                    dy < 0 -> if (py > rowY) py else rowY  // up: highest row still above
                    else -> if (py < rowY) py else rowY    // down: lowest row still below
                }
            }
            val ry = rowY
            if (ry == null) null else {
                var bestId: String? = null
                var bestDx = Float.MAX_VALUE
                for ((id, p) in candidates) {
                    if (abs(p.first - ry) > rowTol) continue
                    val d = abs(p.second - cx)
                    if (d < bestDx) { bestDx = d; bestId = id }
                }
                bestId
            }
        } else {
            // Horizontal: nearest focusable in the dx direction on (roughly) the same row.
            var bestId: String? = null
            var bestScore = Float.MAX_VALUE
            for ((id, p) in candidates) {
                val ddx = p.second - cx
                val ddy = p.first - cy
                val inDir = if (dx > 0) ddx > 1f && abs(ddy) < rowTol
                            else ddx < -1f && abs(ddy) < rowTol
                if (!inDir) continue
                val score = abs(ddx) + abs(ddy) * 4f
                if (score < bestScore) { bestScore = score; bestId = id }
            }
            bestId
        }
    }

    fun adjust(delta: Int): Boolean {
        if (delta == 0) return false
        val item = selectedItem() ?: return false
        val action = if (delta < 0) item.onLeft else item.onRight
        action ?: return false
        action.invoke()
        return true
    }

    fun confirm(): Boolean {
        val item = selectedItem() ?: return false
        val before = com.armsx2.MenuSfx.lastPlayedAt()
        item.onConfirm?.invoke() ?: return false
        // If the invoked action was SILENT (didn't already toggle/navigate/etc.), add a generic
        // select blip. This covers custom controls — RetroAchievements, memory-card, texture-pack,
        // BIOS-location, patches/cheats — that route through the nav registry but aren't one of the
        // self-sounding standard widgets. Anything that made its own sound is left alone (no double).
        if (com.armsx2.MenuSfx.lastPlayedAt() == before) com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SELECT)
        return true
    }

    fun setScrollVelocity(velocity: Float): Boolean {
        scrollVelocity.floatValue = if (abs(velocity) > 0.08f) velocity.coerceIn(-1f, 1f) else 0f
        return true
    }

    /** Whether this control draws the focus ring. Layer-gated, so a row on a screen sitting
     *  behind a modal goes dark for as long as the modal owns input instead of leaving a
     *  second ring lit on top of the modal's own — two rings on screen at once, with only
     *  one of them answering the pad, is the exact symptom this whole mechanism exists to
     *  prevent. */
    fun isSelected(id: String): Boolean = selectedId.value == id && inActiveLayer(id)

    /** The item a value-adjust or an activation should act on. Falls back to the first item
     *  of the active layer when the selection is missing or belongs to a suspended layer —
     *  the fallback is what stops a stale selection from firing a control the user can no
     *  longer see, which is how Left/Right and A used to reach through a scrim. */
    private fun selectedItem(): Item? {
        val ids = orderedIds()
        if (ids.isEmpty()) return null
        val id = selectedId.value
        if (id == null || !inActiveLayer(id)) {
            val first = ids.first()
            selectedId.value = first
            selectedIndex.intValue = 0
            return registry[first]
        }
        return registry[id]
    }
}

@Composable
internal fun ControllerAutoScroll(scroll: ScrollState) {
    val density = LocalDensity.current
    // Keeping the selected row on-screen is handled per-row by bringIntoView()
    // in controllerFocusable, which uses the ACTUAL measured layout. The old
    // estimate here (selectedIndex * fixed 44dp row height) over/under-scrolled
    // because rows with descriptions are taller, so it "fought" the selection.
    // This loop only drives the optional right-stick free scroll.
    LaunchedEffect(scroll) {
        var lastFrame = withFrameNanos { it }
        while (true) {
            val frame = withFrameNanos { it }
            val dt = ((frame - lastFrame).coerceAtMost(50_000_000L)).toFloat() / 1_000_000_000f
            lastFrame = frame
            val velocity = SettingsControllerNav.scrollVelocity.floatValue
            if (abs(velocity) > 0.08f && scroll.maxValue > 0) {
                val pxPerSecond = with(density) { 1500.dp.toPx() }
                scroll.scrollBy(velocity * pxPerSecond * dt)
            }
        }
    }
}

/** Marks the calling screen as laid out in side-by-side columns for the controller, for as long as
 *  it is composed (see [SettingsControllerNav.columnScreens]). */
@Composable
internal fun ColumnControllerNav() {
    DisposableEffect(Unit) {
        SettingsControllerNav.columnScreens++
        onDispose { SettingsControllerNav.columnScreens-- }
    }
}

/** The registry ids used by the shared settings rows. Slider ids may carry an additional
 * composition suffix, but other prefixes must match the whole label. */
internal fun settingsRowMatchesLabel(id: String, label: String): Boolean =
    id == "toggle:$label" || id == "segmented:$label" ||
        id == "segmented-grid:$label" || id == "slider:$label" ||
        id.startsWith("slider:$label:")

internal fun settingsSectionMatchesLabel(id: String, label: String): Boolean = id == "section.$label"

internal fun Modifier.controllerFocusable(
    controllerId: String? = null,
    shape: RoundedCornerShape = RoundedCornerShape(6.dp),
    onConfirm: (() -> Unit)? = null,
    onLeft: (() -> Unit)? = null,
    onRight: (() -> Unit)? = null,
    // False for a stop that should not draw the selection ring, such as the paragraphs of an
    // opened release on the news board, where the card itself carries it
    ring: Boolean = true,
): Modifier = composed {
    // Which layer this control belongs to is decided by WHERE IT SITS, not by an argument the
    // call site has to remember to pass. That is what lets an unmodified ToggleRow or slider be
    // dropped inside a modal and layer correctly with no plumbing at all.
    val navLayer = LocalNavLayer.current
    val inCard = com.armsx2.ui.nexus.LocalAjInCard.current
    var focused by remember { mutableStateOf(false) }
    val bringIntoView = remember { BringIntoViewRequester() }
    if (controllerId != null) {
        // Upsert the latest closures after every (re)composition so adjust /
        // confirm always run against the CURRENT value (SideEffect runs on each
        // successful recomposition, including the partial ones where only this
        // row re-runs). Remove on dispose so other tabs don't inherit the row.
        SideEffect {
            SettingsControllerNav.register(
                id = controllerId,
                onConfirm = onConfirm,
                onLeft = onLeft,
                onRight = onRight,
                layer = navLayer,
            )
        }
        DisposableEffect(controllerId) {
            onDispose { SettingsControllerNav.unregister(controllerId) }
        }
    }
    val selected = controllerId != null && SettingsControllerNav.isSelected(controllerId)
    if (controllerId != null) {
        // Scroll the selected row just into view using its real measured bounds.
        LaunchedEffect(selected) {
            if (selected) runCatching { bringIntoView.bringIntoView() }
        }
    }
    this
        .bringIntoViewRequester(bringIntoView)
        .then(
            if (controllerId != null)
                Modifier.onGloballyPositioned {
                    val p = it.positionInRoot()
                    SettingsControllerNav.setPosition(controllerId, p.x, p.y, it.size.width.toFloat())
                }
            else Modifier,
        )
        .onFocusChanged { focused = it.isFocused }
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (event.key.nativeKeyCode) {
                AndroidKeyEvent.KEYCODE_DPAD_CENTER,
                AndroidKeyEvent.KEYCODE_ENTER,
                AndroidKeyEvent.KEYCODE_NUMPAD_ENTER -> {
                    onConfirm?.invoke()
                    onConfirm != null
                }
                // Left/Right adjust the value in place (stepper −/+, dropdown
                // prev/next) when this row has an adjust handler. Consumed
                // only when a handler exists, so plain nav rows still let Left/Right
                // move focus. This is what makes sliders/steppers adjustable with a
                // controller when the row is driven by Compose focus, rather than by
                // the registry's own adjust() path, which the router calls upstream.
                AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                    onLeft?.invoke()
                    onLeft != null
                }
                AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                    onRight?.invoke()
                    onRight != null
                }
                else -> false
            }
        }
        .then(
            // Only while the pad drives the UI: Compose focus lands on controls by itself (the
            // first focusable one when the game surface lets go), and under touch a ring there is
            // a selection nobody made.
            // Nexus2 (owner, 19/12, Configurações item 10): the approved ring, #8CC0FF 2 px, 3 px away from the
            // control (inside it when the row sits in a card, which clips). Drawn, not a border, so nothing moves.
            if (LocalClassicSettingsStyle.current) {
                // The in-game menu's ring as it was before PR #144: solid inner + translucent outer border.
                if (ring && (focused || selected) && com.armsx2.ui.common.PadInput.active.value) {
                    Modifier.border(3.dp, Color(0xFF3DA5FF).copy(alpha = 0.30f), shape).border(1.5.dp, Color(0xFF3DA5FF), shape)
                } else Modifier
            } else {
                Modifier.ajFocusRing(ring && (focused || selected) && com.armsx2.ui.common.PadInput.active.value, shape, inside = inCard)
            }
        )
        .focusable()
}

/** Nexus2 (the approved editor's Configurações, 20/12): rows in a card draw their own hairline, so a divider there draws
 *  nothing. Outside a card (the in-game menu's lists) it is the same hairline, inset 16 dp each side. */
@Composable
fun SettingsDivider() {
    if (LocalClassicSettingsStyle.current) { LegacySettingsDivider(); return }
    if (LocalAjInCard.current) return
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(Aj.Line))
}

/** "Mais opções": the closed sections of a tab under one label and in one card, each a row that opens in place
 *  (the editor's last card of Gráficos). */
internal val LocalAjMoreGroup = androidx.compose.runtime.staticCompositionLocalOf { false }

@Composable
fun AjMoreGroup(title: String, content: @Composable () -> Unit) {
    AjLabel(title, start = 10.dp)
    AjCard {
        androidx.compose.runtime.CompositionLocalProvider(LocalAjMoreGroup provides true) { content() }
    }
}

/**
 * A settings section, as the approved editor draws it (owner 19/12, app 20/12):
 *  - one the tab opens by default ([initiallyExpanded]) is a label with its rows in a glass card ("Exibição e
 *    resolução"); it no longer folds, like the editor's;
 *  - one closed by default is a row with a chevron that opens its rows in place, in its own card, or inside the
 *    "Mais opções" card of [AjMoreGroup].
 * Closed content is not composed, so its rows also leave the pad's registry. A settings-search jump opens the section
 * before it selects a row (rememberSaveable keeps a rotation from closing it again).
 */
@Composable
fun CollapsibleSection(
    title: String,
    initiallyExpanded: Boolean = false,
    content: @Composable () -> Unit,
) {
    if (LocalClassicSettingsStyle.current) { LegacyCollapsibleSection(title, initiallyExpanded, content); return }
    var expanded by androidx.compose.runtime.saveable.rememberSaveable(title) {
        mutableStateOf(initiallyExpanded)
    }
    if (!expanded && title in LocalSettingsSearchOpenSections.current) {
        SideEffect { expanded = true }
    }
    val inMore = LocalAjMoreGroup.current
    if (initiallyExpanded && !inMore) {
        // Registered so a search for the section's name still lands on it.
        AjLabel(title, Modifier.controllerFocusable("section.$title", ring = false), start = 10.dp)
        AjCard { content() }
        return
    }
    val toggle = {
        expanded = !expanded
        com.armsx2.MenuSfx.play(
            if (expanded) com.armsx2.MenuSfx.Event.TOGGLE_ON else com.armsx2.MenuSfx.Event.TOGGLE_OFF
        )
    }
    val turn by androidx.compose.animation.core.animateFloatAsState(if (expanded) 90f else 0f, androidx.compose.animation.core.tween(200), label = "section-chevron")
    val state = if (expanded) str("nexus.a11y.open") else str("nexus.a11y.closed")
    val body: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (LocalAjInCard.current) Modifier.ajRowLine() else Modifier)
                .controllerFocusable("section.$title", RoundedCornerShape(14.dp), onConfirm = toggle)
                .semantics { stateDescription = state }
                .clickable(onClick = toggle)
                .defaultMinSize(minHeight = 64.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, color = Aj.Text, fontFamily = Aj.Font, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            androidx.compose.material3.Icon(
                androidx.compose.ui.res.painterResource(com.armsx2.R.drawable.ic_aj_chev),
                contentDescription = null,
                tint = Aj.Muted,
                modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = turn },
            )
        }
        if (expanded) content()
    }
    if (inMore) body() else {
        Spacer(Modifier.height(10.dp))
        AjCard { body() }
    }
}

@Composable
fun HelpText(text: String, modifier: Modifier = Modifier) {
    if (LocalClassicSettingsStyle.current) { LegacyHelpText(text, modifier); return }
    Text(
        text = text,
        color = Aj.Muted,
        fontFamily = Aj.Font,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

/** Toggle row (`.dS-row` with `.dS-sw`): the title, up to two lines of description, and the editor's switch at the end.
 *  Tapping anywhere flips it via [onChange]; TalkBack reads it as a switch with its state (owner 19/12, item 7). */
@Composable
fun ToggleRow(
    label: String,
    value: Boolean,
    description: String? = null,
    field: String? = null,
    // The controller focus id; pass one where the same label repeats on a screen.
    focusId: String = label,
    onChange: (Boolean) -> Unit,
) {
    if (LocalClassicSettingsStyle.current) { LegacyToggleRow(label = label, value = value, description = description, field = field, focusId = focusId, onChange = onChange); return }
    val tint = rowTint(field)
    // Menu SFX: a distinct on/off blip on every flip. Touch, the switch, and the controller's A
    // all route through this, so one wrapper covers every input path.
    val emit: (Boolean) -> Unit = {
        com.armsx2.MenuSfx.play(if (it) com.armsx2.MenuSfx.Event.TOGGLE_ON else com.armsx2.MenuSfx.Event.TOGGLE_OFF)
        onChange(it)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .ajRowBase(tint)
            .controllerFocusable(
                controllerId = "toggle:$focusId",
                shape = RoundedCornerShape(14.dp),
                // Only A flips it, so Left/Right can move focus past the switch without toggling it.
                onConfirm = { emit(!value) },
            )
            .ajSwitchSemantics(label, value, str("nexus.a11y.on"), str("nexus.a11y.off"))
            .clickable { emit(!value) }
            .defaultMinSize(minHeight = 64.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            RowTitle(label, field, tint)
            if (description != null) RowDescription(description)
        }
        Spacer(Modifier.width(12.dp))
        AjSwitch(value)
    }
}

/** What every settings row shares: the hairline on its top edge inside a card, and the tint of a value this game
 *  changes (the marks still mean what they did). */
@Composable
private fun Modifier.ajRowBase(tint: RowTint): Modifier =
    this.ajBleed().then(if (LocalAjInCard.current) Modifier.ajRowLine() else Modifier)
        // A changed value: the menu's lit capsule, inset in the card, in the mark's colour.
        .then(if (tint.mark == OverrideMark.None) Modifier else Modifier.drawBehind {
            val x = 6.dp.toPx(); val y = 5.dp.toPx(); val w = 1.dp.toPx(); val r = androidx.compose.ui.geometry.CornerRadius(17.dp.toPx())
            val sz = androidx.compose.ui.geometry.Size(size.width - 2f * x, size.height - 2f * y)
            drawRoundRect(tint.color.copy(alpha = 0.15f), Offset(x, y), sz, r)
            drawRoundRect(tint.color.copy(alpha = 0.40f), Offset(x + w / 2f, y + w / 2f), androidx.compose.ui.geometry.Size(sz.width - w, sz.height - w), r, style = androidx.compose.ui.graphics.drawscope.Stroke(w))
        })

@Composable
private fun RowTitle(label: String, field: String?, tint: RowTint, trailing: @Composable () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Aj.Text, fontFamily = Aj.Font, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium,
            // The mark's dot sits inside its capsule, before the name.
            modifier = Modifier.weight(1f).then(if (tint.mark == OverrideMark.None) Modifier else Modifier.padding(start = 14.dp)).overrideMarker(tint, 20.sp))
        RevertToGlobalButton(field)
        trailing()
    }
}

@Composable
private fun RowDescription(text: String) {
    Text(
        text,
        color = Aj.Muted,
        fontFamily = Aj.Font,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        maxLines = 2, // Nexus2 (owner 19/12, item 6): two lines, no ⓘ beside the title
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 2.dp),
    )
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
fun IntSliderRow(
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
    if (LocalClassicSettingsStyle.current) { LegacyIntSliderRow(label = label, value = value, min = min, max = max, description = description, valueFormatter = valueFormatter, onReset = onReset, field = field, onChange = onChange); return }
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .ajRowBase(tint)
            .controllerFocusable(
                controllerId = sliderId,
                shape = RoundedCornerShape(14.dp),
                onConfirm = onResetSfx,
                onLeft = { onChangeSfx((value - 1).coerceAtLeast(min)) },
                onRight = { onChangeSfx((value + 1).coerceAtMost(max)) },
            )
            .defaultMinSize(minHeight = 64.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        RowTitle(label, field, tint) {
            Text(valueFormatter(value), color = Aj.Soft, fontFamily = Aj.Font, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (onReset != null) {
                Spacer(Modifier.width(10.dp))
                // Its own control rather than a registry row: the controller reaches this through the slider's
                // confirm, so a second focus stop per modified parameter would only pad the D-pad walk.
                Text(
                    str("action.reset"),
                    color = Aj.Blue,
                    fontFamily = Aj.Font,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(Aj.Blue.copy(alpha = 0.14f))
                        .clickable(onClick = onResetSfx ?: onReset).padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }
        if (description != null) RowDescription(description)
        Spacer(Modifier.height(6.dp))
        DiscreteSlider(
            value = value,
            min = min,
            max = max,
            onChange = onChangeSfx,
        )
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
    // Nexus2 (owner 19/12): controls in the interface blue, the game's colour only on its identity.
    val activeColor = Aj.Blue
    val inactiveTrackColor = Color.White.copy(alpha = 0.12f)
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

/** Segmented chooser row (the editor's "Resolução interna": title, description, then the options in an inner
 *  segmented track, `.dS-segi`). Few short options share the width; more or longer ones scroll sideways. */
@Composable
fun SegmentedRow(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    description: String? = null,
    field: String? = null,
    onChange: (Int) -> Unit,
) {
    if (LocalClassicSettingsStyle.current) { LegacySegmentedRow(label = label, options = options, selectedIndex = selectedIndex, description = description, field = field, onChange = onChange); return }
    val tint = rowTint(field)
    // Menu SFX: a select blip when the chosen option changes — covers the tap and the
    // controller's confirm/left/right, which all route through onChange.
    val emit: (Int) -> Unit = { com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SELECT); onChange(it) }
    Column(
        Modifier
            .fillMaxWidth()
            .ajRowBase(tint)
            .controllerFocusable(
                controllerId = "segmented:$label",
                shape = RoundedCornerShape(14.dp),
                onConfirm = {
                    if (options.isNotEmpty())
                        emit((selectedIndex + 1).floorMod(options.size))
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
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        RowTitle(label, field, tint)
        if (description != null) RowDescription(description)
        Spacer(Modifier.height(10.dp))
        AjOptionTrack(options, selectedIndex, emit)
    }
}

/** The inner segmented track: rgba(10,20,48,.6), radius 12, 3 px inside; parts 40 px tall, radius 12; the chosen one light
 *  glass with a blue edge. */
@Composable
internal fun AjOptionTrack(options: List<String>, selectedIndex: Int, onPick: (Int) -> Unit) {
    val share = options.size <= 5 && options.sumOf { it.length } <= 30
    val track = RoundedCornerShape(24.dp)
    val part = RoundedCornerShape(22.dp)
    @Composable
    fun Part(idx: Int, option: String, m: Modifier) {
        val on = idx == selectedIndex
        Box(
            m.defaultMinSize(minHeight = 40.dp)
                .clip(part)
                .then(if (on) Modifier.background(Aj.SegOn) else Modifier)
                .then(if (on) Modifier.border(1.dp, Aj.SegOnEdge, part) else Modifier)
                .semantics { selected = on; role = Role.RadioButton }
                .clickable { onPick(idx) }
                .padding(horizontal = if (share) 4.dp else 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(option, color = if (on) Aj.Text else Aj.Muted, fontFamily = Aj.Font, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    Row(
        Modifier.fillMaxWidth().clip(track).background(Aj.SegTrack)
            .then(if (share) Modifier else Modifier.horizontalScroll(rememberScrollState()))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { idx, option -> Part(idx, option, if (share) Modifier.weight(1f) else Modifier) }
    }
}

/** Multi-row variant for longer option lists, as the editor's "Perfil rápido" grid (`.dS-grid`): three columns of
 *  44 px buttons, radius 12, the chosen one filled #8CC0FF with dark text. */
@Composable
fun SegmentedGridRow(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    columns: Int = 3,
    description: String? = null,
    field: String? = null,
    onChange: (Int) -> Unit,
) {
    if (LocalClassicSettingsStyle.current) { LegacySegmentedGridRow(label = label, options = options, selectedIndex = selectedIndex, columns = columns, description = description, field = field, onChange = onChange); return }
    val tint = rowTint(field)
    Column(
        Modifier
            .fillMaxWidth()
            .ajRowBase(tint)
            .controllerFocusable(
                controllerId = "segmented-grid:$label",
                shape = RoundedCornerShape(14.dp),
                onConfirm = {
                    if (options.isNotEmpty())
                        onChange((selectedIndex + 1).floorMod(options.size))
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
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        if (label.isNotEmpty()) RowTitle(label, field, tint)
        if (description != null) RowDescription(description)
        if (label.isNotEmpty() || description != null) Spacer(Modifier.height(10.dp))
        AjChoiceGrid(options, selectedIndex, columns, onChange)
    }
}

/** The editor's choice grid: [columns] equal buttons per line, 6 px apart. */
@Composable
internal fun AjChoiceGrid(options: List<String>, selectedIndex: Int, columns: Int = 3, onPick: (Int) -> Unit) {
    // Long words get two columns, so none breaks in the middle ("Compatibilidad/e", owner's video 22/12). Not a long list.
    val visibleColumns = columns.coerceIn(1, 3).let { if (it == 3 && options.size <= 6 && options.any { o -> o.split(' ').any { w -> w.length > 12 } }) 2 else it }
    val shape = RoundedCornerShape(22.dp)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.chunked(visibleColumns).forEachIndexed { rowIndex, rowOptions ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                rowOptions.forEachIndexed { colIndex, option ->
                    val idx = rowIndex * visibleColumns + colIndex
                    val on = idx == selectedIndex
                    Box(
                        Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 44.dp)
                            .clip(shape)
                            .background(Aj.GridOff)
                            .then(if (on) Modifier.background(Aj.SegOn).border(1.dp, Aj.SegOnEdge, shape) else Modifier.border(1.dp, Color.White.copy(alpha = 0.10f), shape))
                            .semantics { selected = on; role = Role.RadioButton }
                            .clickable { onPick(idx) }
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            option,
                            color = if (on) Aj.Text else Aj.Muted,
                            fontFamily = Aj.Font,
                            fontSize = 14.sp,
                            lineHeight = 17.sp,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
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

private fun Int.floorMod(modulus: Int): Int =
    if (modulus <= 0) 0 else ((this % modulus) + modulus) % modulus

@Composable
internal fun InfoHint(title: String, message: String) {
    var open by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .padding(start = 8.dp)
            .size(22.dp)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clickable { open = true },
        contentAlignment = Alignment.Center,
    ) {
        Text("i", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
    if (open) {
        androidx.compose.runtime.DisposableEffect(Unit) {
            com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.POPUP_OPEN)
            onDispose { com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.POPUP_CLOSE) }
        }
        // The shared acknowledgement panel: same card, same scrolling body, so a setting
        // description behaves exactly like an error notice and neither can drift from the other.
        com.armsx2.ui.common.NotifyOverlay(
            title = title,
            message = message,
            onDismiss = { open = false },
            buttonLabel = str("action.close"),
            idPrefix = "info:$title",
        )
    }
}

/** A scroll indicator drawn down the right edge of a vertically-scrolled
 *  container, inside a DEDICATED right gutter so the rows never sit under it.
 *
 *  Layout (Approach C): the modifier reserves a fixed [gutter] column on the
 *  right via `.padding(end = gutter)` and draws the thumb INTO that gutter with
 *  a small [edgeInset] off the very edge, so:
 *    - sliders / rows are inset by [gutter] and can no longer be caught while
 *      you drag the scrollbar (the user's "too close" / "I still hit sliders"
 *      complaint), and
 *    - the bar reads as a proper, wider, grabbable indicator rather than a hair
 *      pinned to the pixel edge.
 *
 *  Modifier ORDER matters and is the whole trick:
 *    this.drawWithContent{…}.padding(end = gutter)
 *  drawWithContent is the OUTER node, so its `size.width` is the FULL width and
 *  it can paint the thumb in the gutter. padding is the INNER node, so it insets
 *  the scrollable content (the Column's rows) by [gutter], leaving that column
 *  empty for the bar. Because this whole modifier is applied AFTER
 *  `.verticalScroll(state)`, the gutter/inset belongs to the fixed viewport and
 *  does not scroll away.
 *
 *  Visible only when there IS content to scroll. The thumb's height reflects how
 *  much of the content fits on screen; its position reflects scroll progress.
 *  Non-interactive (indicator only) so it can never fight verticalScroll's own
 *  pointer handling — apply it right after `.verticalScroll(state)`. */
fun Modifier.verticalScrollbar(
    state: ScrollState,
    width: Dp = 4.dp,
    gutter: Dp = 6.dp,
    edgeInset: Dp = 1.dp,
    color: Color = Color(0x99718097),
    minThumb: Dp = 28.dp,
): Modifier = this
    .drawWithContent {
        drawContent()
        val max = state.maxValue
        if (max <= 0) return@drawWithContent // fits on screen -> no bar
        val viewport = size.height
        val content = viewport + max // total scrollable content height
        val w = width.toPx()
        val inset = edgeInset.toPx()
        val thumb = (viewport * viewport / content).coerceAtLeast(minThumb.toPx())
        val track = (viewport - thumb).coerceAtLeast(0f)
        val y = (state.value.toFloat() / max) * track
        // size.width is the FULL width here (drawWithContent is the outer node),
        // so the bar sits in the reserved gutter, inset from the very edge.
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width - w - inset, y),
            size = Size(w, thumb),
            cornerRadius = CornerRadius(w / 2f, w / 2f),
        )
    }
    // Reserve the gutter: this padding is the INNER node, so it insets the
    // scrollable rows (not the bar) and keeps them out from under the indicator.
    .padding(end = gutter)


/**
 * Nexus2: per-game inheritance. Provided by the settings screen in a game's scope: the fields this
 * game overrides (everything else is inherited from Global) and how to drop one override.
 */
internal class GameOverrideScope(val overridden: Set<String>, val revert: (String) -> Unit)

internal val LocalGameOverrideScope = androidx.compose.runtime.staticCompositionLocalOf<GameOverrideScope?> { null }

/** "↺ Global" next to a row's label when this game overrides it; tapping drops the override so
 *  the row inherits the global value again. Nothing in global scope or for inherited rows. */
@Composable
internal fun RevertToGlobalButton(field: String?) {
    val scope = LocalGameOverrideScope.current ?: return
    if (field == null || field !in scope.overridden) return
    val label = com.armsx2.i18n.str("nexus.settings.revertGlobal")
    androidx.compose.material3.Text(
        "↺ " + label,
        color = MaterialTheme.colorScheme.primary,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        modifier = Modifier
            .padding(start = 6.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
            .clickable { scope.revert(field) }
            .padding(horizontal = 10.dp, vertical = 6.dp),
    )
}
