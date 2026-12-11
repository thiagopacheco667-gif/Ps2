package com.armsx2.ui.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.armsx2.R
import com.armsx2.i18n.str
import com.armsx2.ui.common.padFocusRing
import com.armsx2.ui.theme.LibraryChromePreferences

/**
 * Nexus2 library header. Replaces the inherited single pill bar (menu button, title, clock/battery,
 * three round actions). Three tiers instead of one crowded line:
 *
 *  1. Identity: section title with the game count under it, and the side menu at the far right.
 *  2. Command bar: search (when enabled in Ajustes → App) joined to the view tools
 *     (refresh, layout, library options).
 *  3. Filters: drawn by [NexusLibraryFilters], below.
 *
 * Clock and battery are gone: Android's status bar already shows them.
 *
 * Controller: the four tools keep the library's Toolbar zone; [toolbarFocus] is the index the pad
 * is on (-1 = none). Their order here — refresh, layout, options, side menu — is the order
 * HomeScreen registers them in, so left/right on the pad walks them as they read on screen
 * (the side menu sits directly above the options button).
 */
@Composable
internal fun NexusLibraryHeader(
    title: String,
    subtitle: String,
    /** Showcase layout: one slim row of the same buttons at the top right, no title (owner's layout). */
    minimal: Boolean = false,
    scanning: Boolean,
    layout: LibraryLayout,
    toolbarFocus: Int,
    overflowOpen: Boolean,
    search: (@Composable RowScope.() -> Unit)?,
    onRefresh: () -> Unit,
    onToggleLayout: () -> Unit,
    onOverflow: () -> Unit,
    onOpenNavigation: () -> Unit,
    overflow: @Composable (anchor: Offset) -> Unit,
    bottomEdge: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val customBar = LibraryChromePreferences.barColor.value.takeIf { it != 0 }?.let { Color(it) }
    // The next layout, which is what the button switches to (Grid → List → Shelf → Grid).
    val layoutIcon = when (layout) {
        LibraryLayout.Showcase -> R.drawable.ic_nx_games
        LibraryLayout.Grid -> R.drawable.ic_nx_list
        LibraryLayout.List -> R.drawable.ic_nx_shelf
        LibraryLayout.Shelf -> R.drawable.ic_nx_card
    }
    val layoutLabel = str("nexus.lib.layout")

    val tools: @Composable RowScope.() -> Unit = {
        NexusToolButton(R.drawable.ic_nx_refresh, str("games.card.refresh"), toolbarFocus == 0, onRefresh)
        NexusToolButton(layoutIcon, layoutLabel, toolbarFocus == 1, onToggleLayout)
        var anchor by remember { mutableStateOf(Offset.Zero) }
        Box(
            Modifier.onGloballyPositioned {
                // Bottom-left of the button: the options panel hangs below it.
                val p = it.positionInRoot()
                anchor = Offset(p.x, p.y + it.size.height)
            },
        ) {
            NexusToolButton(R.drawable.ic_nx_more, str("games.toolbar.more"), overflowOpen || toolbarFocus == 2, onOverflow)
            overflow(anchor)
        }
    }

    if (bottomEdge) {
        // Bottom placement (Ajustes → App): one compact bar, same tools, same order.
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Row(
            Modifier.fillMaxWidth()
                .padding(bottom = navBottom + 8.dp, top = 4.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(customBar ?: colors.surface)
                .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HeaderTitleBlock(title, subtitle, scanning, compact = true, customBar = customBar, modifier = Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                tools()
                NexusToolButton(R.drawable.ic_nx_menu, str("games.overflow.openNavigation"), toolbarFocus == 3, onOpenNavigation)
            }
        }
        return
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val cutoutTop = WindowInsets.displayCutout.asPaddingValues().calculateTopPadding()
    if (minimal) {
        Row(
            Modifier.fillMaxWidth().padding(top = maxOf(statusTop, cutoutTop) + 6.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.height(44.dp).clip(RoundedCornerShape(22.dp))
                    .background((customBar ?: colors.surface).copy(alpha = 0.55f))
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tools()
                NexusToolButton(R.drawable.ic_nx_menu, str("games.overflow.openNavigation"), toolbarFocus == 3, onOpenNavigation)
            }
        }
        return
    }
    Column(
        Modifier.fillMaxWidth().padding(top = maxOf(statusTop, cutoutTop) + 12.dp, bottom = 2.dp),
    ) {
        // Tier 1: where you are and how much is here.
        Row(Modifier.fillMaxWidth().padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            HeaderTitleBlock(title, subtitle, scanning, compact = false, customBar = null, modifier = Modifier.weight(1f))
            NexusToolButton(R.drawable.ic_nx_menu, str("games.overflow.openNavigation"), toolbarFocus == 3, onOpenNavigation)
        }
        Spacer(Modifier.height(14.dp))
        // Tier 2: the command bar.
        Row(
            Modifier.fillMaxWidth().height(52.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (search != null) {
                Row(
                    Modifier.weight(1f).fillMaxHeight()
                        .clip(RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp, topEnd = 6.dp, bottomEnd = 6.dp))
                        .background(customBar ?: colors.surface),
                    verticalAlignment = Alignment.CenterVertically,
                    content = search,
                )
                Spacer(Modifier.width(3.dp))
            } else {
                Spacer(Modifier.weight(1f))
            }
            Row(
                Modifier.fillMaxHeight()
                    .clip(
                        if (search != null) RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 16.dp, bottomEnd = 16.dp)
                        else RoundedCornerShape(16.dp),
                    )
                    .background(customBar ?: colors.surface)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = tools,
            )
        }
    }
}

@Composable
private fun HeaderTitleBlock(
    title: String,
    subtitle: String,
    scanning: Boolean,
    compact: Boolean,
    customBar: Color?,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    // Readable text on a custom bar colour (black on light, white on dark).
    val onBar = customBar?.let {
        val lum = 0.299f * it.red + 0.587f * it.green + 0.114f * it.blue
        if (lum > 0.6f) Color(0xFF101317) else Color.White
    }
    Column(modifier) {
        Text(
            title,
            style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = onBar ?: colors.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle.isNotBlank()) {
            Row(Modifier.padding(top = if (compact) 0.dp else 2.dp), verticalAlignment = Alignment.CenterVertically) {
                if (scanning) {
                    CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 1.5.dp, color = colors.primary)
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    subtitle,
                    fontSize = 13.sp,
                    color = onBar?.copy(alpha = 0.75f) ?: colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Square-ish 44dp tool button. [focused] = the pad is on it (library Toolbar zone). */
@Composable
internal fun NexusToolButton(@DrawableRes icon: Int, description: String, focused: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier.size(44.dp)
            .semantics { contentDescription = description }
            .padFocusRing(shape)
            .clip(shape)
            .background(if (focused) colors.primary.copy(alpha = 0.22f) else Color.Transparent)
            .clickable { com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SELECT); onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            tint = if (focused) colors.primary else colors.onSurface,
            modifier = Modifier.size(21.dp),
        )
    }
}

/** The search segment of the command bar. Tapping opens the library keyboard, as before. */
@Composable
internal fun RowScope.NexusSearchSegment(value: String, placeholder: String, focused: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.weight(1f).fillMaxHeight()
            .background(if (focused) colors.primary.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.ic_nx_search),
            contentDescription = null,
            tint = if (focused || value.isNotEmpty()) colors.primary else colors.onSurfaceVariant,
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            value.ifEmpty { placeholder },
            fontSize = 15.sp,
            color = if (value.isEmpty()) colors.onSurfaceVariant else colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Stand-alone search bar, used when the header sits at the bottom (search stays at the top). */
@Composable
internal fun NexusSearchBar(value: String, placeholder: String, focused: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val customBar = LibraryChromePreferences.barColor.value.takeIf { it != 0 }?.let { Color(it) }
    Row(
        modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(16.dp)).background(customBar ?: colors.surface),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NexusSearchSegment(value, placeholder, focused, onClick)
    }
}

/**
 * Library filters as a tab strip: label + violet underline on the selected one, instead of the
 * inherited filled pills. Same filters and the same callbacks as before (All, Favourites, and one
 * per region when the library spans more than one).
 */
@Composable
internal fun NexusLibraryFilters(
    selected: LibraryFilter,
    region: String?,
    regions: List<String>,
    regionLabel: @Composable (String) -> String,
    onSelect: (LibraryFilter) -> Unit,
    onRegion: (String?) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    @Composable
    fun Tab(label: String, active: Boolean, onClick: () -> Unit) {
        val shape = RoundedCornerShape(10.dp)
        Column(
            Modifier.padFocusRing(shape).clip(shape)
                .clickable { if (!active) com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.TAB); onClick() }
                .padding(start = 10.dp, end = 10.dp, top = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                label,
                fontSize = 14.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                color = if (active) colors.onBackground else colors.onSurfaceVariant,
                maxLines = 1,
            )
            Spacer(Modifier.height(7.dp))
            Box(
                Modifier.height(3.dp).width(22.dp).clip(RoundedCornerShape(2.dp))
                    .background(if (active) colors.primary else Color.Transparent),
            )
        }
    }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Tab(str("nexus.lib.all"), region == null && selected != LibraryFilter.Favorites) { onSelect(LibraryFilter.All) }
        Tab(str("nexus.lib.favorites"), region == null && selected == LibraryFilter.Favorites) { onSelect(LibraryFilter.Favorites) }
        // Only when the library spans more than one region — a single tab would filter nothing.
        if (regions.size > 1) regions.forEach { r ->
            val label = (com.armsx2.regionFlagFor(r)?.let { "$it " } ?: "") + regionLabel(r)
            Tab(label, region == r) { onRegion(if (region == r) null else r) }
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.outlineVariant.copy(alpha = 0.45f)))
}
