package com.armsx2.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.armsx2.GameInfo
import com.armsx2.data.library.GameLibraryRepository
import com.armsx2.runtime.MainActivityRuntime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import androidx.core.content.edit

enum class HomeSort { Title, RecentlyPlayed, Compatibility, PlayTime }

/** Library rail stops before the years (owner, 16/12): recently played and favourites. */
internal const val STOP_RECENT = -1
internal const val STOP_FAVORITES = -2

/** Showcase (Vitrine): the selected game presented large, its year/genre/region and the collection
 *  of covers below to pick from (owner's reference, 11/12). Grid, List and Shelf as before. */
enum class LibraryLayout { Showcase, Grid, List, Shelf }

/** Nexus2: the chip row above the library. */
enum class LibraryFilter { All, PS2, Favorites, Recent }

data class HomeUiState(
    val allGames: List<GameInfo> = emptyList(),
    val visibleGames: List<GameInfo> = emptyList(),
    val recentGames: List<GameInfo> = emptyList(),
    val query: String = "",
    val sort: HomeSort = HomeSort.Title,
    val layout: LibraryLayout = LibraryLayout.Grid,
    /** Category the LIST layout is filtered to, or null for everything. Only List uses it —
     *  Grid and Shelf show categories as their own sections instead, the way Recently Played
     *  works, so filtering the whole library there would hide the sections it is made of. */
    val categoryFilter: String? = null,
    /** Nexus2: library narrowed to favourites / to games imported more than once. */
    val favoritesOnly: Boolean = false,
    val filter: LibraryFilter = LibraryFilter.All,
    /** Nexus2: region chip (USA / Europe / Japan …) or null; regions come from the games present. */
    val regionFilter: String? = null,
    val regions: List<String> = emptyList(),
    val duplicatesOnly: Boolean = false,
    /** Nexus2: how many library entries share a serial with another entry. */
    val duplicateCount: Int = 0,
    val scanning: Boolean = false,
    val error: String? = null,
    val selectedIndex: Int = 0,
    /** Nexus2 library year rail (owner, 16/12): null = every year, 0 = "no year", else that year. */
    val yearFilter: Int? = null,
    val years: List<Int> = emptyList(),
    val hasNoYear: Boolean = false,
    /** How many games the rail's choice is taken from (the "9 of 48"). */
    val poolCount: Int = 0,
    /** Games per rail stop (year, 0 = no year, STOP_RECENT, STOP_FAVORITES). */
    val stopCounts: Map<Int, Int> = emptyMap(),
    val initialized: Boolean = false,
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = GameLibraryRepository(application)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var scanJob: Job? = null
    private var loaded = false
    private var pendingInitialScan = false
    private var directories: List<String> = emptyList()

    var state = androidx.compose.runtime.mutableStateOf(HomeUiState())
        private set

    fun load(romDirectories: List<String>, nativeReady: Boolean) {
        directories = romDirectories
        if (!loaded) {
            loaded = true
            val cached = repository.loadCached()
            // The Showcase is the default; it is also shown once to anyone who had another layout
            // saved, so the new view is seen — the layout button still cycles back.
            if (!MainActivityRuntime.prefs.getBoolean("library.showcaseIntroduced", false)) {
                MainActivityRuntime.prefs.edit {
                    putString(LayoutPreference, LibraryLayout.Showcase.name)
                    putBoolean("library.showcaseIntroduced", true)
                }
            }
            // Vitrine only (owner's choice, 11/12).
            val layout = LibraryLayout.Showcase
            pendingInitialScan = romDirectories.isNotEmpty() && cached.key != repository.cacheKey(romDirectories)
            state.value = buildState(
                base = state.value.copy(
                    allGames = cached.games,
                    layout = layout,
                    initialized = cached.games.isNotEmpty() || !pendingInitialScan,
                ),
            )
            // Library-wide RetroAchievements progress. Hooked here because this is where the game
            // list lives, and the sync needs paths to hash. No-op unless a web API key is set.
            if (nativeReady) com.armsx2.RaLibrary.onLibraryLoaded(state.value.allGames)
            learnDiscYears()
            if (nativeReady && pendingInitialScan) refresh()
        } else if (nativeReady && pendingInitialScan) {
            refresh()
        }
    }

    /** The last [com.armsx2.data.library.LibraryRefresh] request this library has scanned for. */
    private var handledRefreshRequest = 0

    /** Rescans [romDirectories] for a LibraryRefresh request not handled yet. A scan already
     *  running finishes first, so the files the request is about are in the result. */
    fun onRefreshRequested(request: Int, romDirectories: List<String>) {
        if (request <= handledRefreshRequest) return
        handledRefreshRequest = request
        // The request can be for a folder just added to the library (the arcade folder).
        directories = romDirectories
        val running = scanJob?.takeIf { it.isActive }
        if (running == null) {
            refresh()
            return
        }
        scope.launch {
            running.join()
            refresh()
        }
    }

    /** [chime]: the player asked for this refresh (toolbar), so its end gets the "loaded" sound. */
    fun refresh(chime: Boolean = false) {
        if (directories.isEmpty() || scanJob?.isActive == true) return
        scanJob = scope.launch {
            val initialScan = pendingInitialScan && state.value.allGames.isEmpty()
            state.value = state.value.copy(
                scanning = true,
                initialized = if (initialScan) false else state.value.initialized,
                error = null,
            )
            val result = runCatching { repository.scan(directories) }
            result.onSuccess { games ->
                pendingInitialScan = false
                state.value = buildState(
                    state.value.copy(allGames = games, scanning = false, initialized = true),
                )
                com.armsx2.RaLibrary.onLibraryLoaded(games)
                learnDiscYears()
                if (chime) com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.LOADED)
            }.onFailure { failure ->
                pendingInitialScan = false
                com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.WARN)
                state.value = state.value.copy(
                    scanning = false,
                    initialized = true,
                    error = failure.message ?: "Unable to scan the selected folders.",
                )
            }
        }
    }

    fun setQuery(value: String) {
        state.value = buildState(state.value.copy(query = value, selectedIndex = 0))
    }

    fun setSort(value: HomeSort) {
        state.value = buildState(state.value.copy(sort = value, selectedIndex = 0))
    }

    /** The library is the Vitrine only (owner's choice, 11/12): no layout switch any more. */
    fun toggleLayout() {
        if (state.value.layout == LibraryLayout.Showcase) return
        MainActivityRuntime.prefs.edit { putString(LayoutPreference, LibraryLayout.Showcase.name) }
        state.value = state.value.copy(layout = LibraryLayout.Showcase)
    }

    fun moveSelection(delta: Int) {
        val count = state.value.visibleGames.size
        if (count == 0) return
        state.value = state.value.copy(selectedIndex = (state.value.selectedIndex + delta).coerceIn(0, count - 1))
        pickedGame.value = selectedGame()
    }

    /** Nexus2: the game the player last selected in the library (pad or touch), for Home's
     *  "Identificação do jogo". Null until they pick one; Home then shows the last played. */
    val pickedGame = androidx.compose.runtime.mutableStateOf<GameInfo?>(null)

    fun setSelection(index: Int) {
        if (state.value.visibleGames.isEmpty()) return
        state.value = state.value.copy(selectedIndex = index.coerceIn(state.value.visibleGames.indices))
        pickedGame.value = selectedGame()
    }

    fun selectedGame(): GameInfo? = state.value.visibleGames.getOrNull(state.value.selectedIndex)

    /** List-layout category filter. Null shows everything. */
    fun setCategoryFilter(category: String?) {
        state.value = buildState(state.value.copy(categoryFilter = category, selectedIndex = 0))
    }

    fun launch(game: GameInfo) {
        repository.markPlayed(game)
        state.value = buildState(state.value)
        val launchPath = if (game.uri.scheme == "file") game.uri.path ?: game.uri.toString() else game.uri.toString()
        MainActivityRuntime.launchGame(launchPath, game)
    }

    /** Mark a game hidden (or un-hidden) and refresh the visible list. */
    fun setHidden(game: GameInfo, value: Boolean) {
        com.armsx2.HiddenGames.setHidden(game, value)
        state.value = buildState(state.value)
    }

    /** Toggle whether hidden games are shown (so they can be un-hidden). */
    /** Nexus2: the chip row (All / PS2 / Favourites / Recent). */
    fun setFilter(value: LibraryFilter) {
        state.value = buildState(state.value.copy(filter = value, regionFilter = null))
    }

    /** Nexus2: region chip; null clears it. Combines with "All" only. */
    fun setRegionFilter(value: String?) {
        state.value = buildState(state.value.copy(filter = LibraryFilter.All, regionFilter = value))
    }

    /** Games with no known year: read the disc's mastering year (plain .iso), then rebuild the rail. */
    private fun learnDiscYears() {
        val games = state.value.allGames
        scope.launch {
            val learnt = kotlinx.coroutines.withContext(Dispatchers.IO) {
                runCatching { com.armsx2.ui.nexus.GameGenre.learnDiscYears(getApplication<Application>(), games) }.getOrDefault(false)
            }
            if (learnt) state.value = buildState(state.value)
        }
    }

    /** Nexus2: the library's year rail; null = all years, 0 = games with no known year. */
    fun setYearFilter(value: Int?) {
        // The picked game stays picked when the new stop has it (design review, 16/12); else the first.
        val keep = state.value.visibleGames.getOrNull(state.value.selectedIndex)
        val next = buildState(state.value.copy(yearFilter = value, selectedIndex = 0))
        val at = keep?.let { k -> next.visibleGames.indexOfFirst { it.uri == k.uri } } ?: -1
        state.value = if (at > 0) next.copy(selectedIndex = at) else next
    }

    /** L1/R1 on the year rail: the previous/next stop (Todos, the years, Sem ano), clamped at the ends. */
    fun stepYear(delta: Int) {
        val s = state.value
        // No "Sem ano" stop (owner, 17/12): games without a year live under Todos.
        val stops = listOf<Int?>(STOP_RECENT, STOP_FAVORITES, null) + s.years
        val at = stops.indexOf(s.yearFilter).coerceAtLeast(0)
        val next = stops[(at + delta).coerceIn(0, stops.lastIndex)]
        if (next != s.yearFilter) setYearFilter(next)
    }

    /** Nexus2: the ⋮ menu's "Favourites only" toggle. */
    fun setFavoritesOnly(value: Boolean) {
        state.value = buildState(state.value.copy(favoritesOnly = value, duplicatesOnly = if (value) false else state.value.duplicatesOnly))
    }

    /** Nexus2: the ⋮ menu's "Duplicates only" toggle. */
    fun setDuplicatesOnly(value: Boolean) {
        state.value = buildState(state.value.copy(duplicatesOnly = value, favoritesOnly = if (value) false else state.value.favoritesOnly))
    }

    /** Nexus2: favourite added or removed (game menu); re-filters when "Favourites only" is on. */
    fun toggleFavorite(game: GameInfo) {
        com.armsx2.Favorites.toggle(game)
        state.value = buildState(state.value)
    }

    fun setShowHidden(value: Boolean) {
        com.armsx2.HiddenGames.setShowHidden(value)
        state.value = buildState(state.value)
    }

    /** The ⋮ menu's "Arcade games only" toggle. */
    fun setArcadeOnly(value: Boolean) {
        com.armsx2.ArcadeOnly.set(value)
        state.value = buildState(state.value.copy(selectedIndex = 0))
    }

    /** Drop one game from Recently Played (it returns when next launched). */
    fun removeFromRecent(game: GameInfo) {
        repository.removeFromRecent(game)
        state.value = buildState(state.value)
    }

    /** Empty Recently Played. Games return as they're launched again; the library is untouched. */
    fun clearRecent() {
        repository.clearRecent()
        state.value = buildState(state.value)
    }

    private fun buildState(base: HomeUiState): HomeUiState {
        // Arcade games only narrows Recently Played as well as the library.
        val recents = repository.recentGames(base.allGames.filter(com.armsx2.ArcadeOnly::shows))
        val recentOrder = recents.mapIndexed { index, game -> game.uri.toString() to index }.toMap()
        val forceEn = com.armsx2.EnglishTitles.enabled.value
        // A category filter narrows the pool before anything else. Cleared implicitly when the
        // category stops existing (renamed or deleted while selected) rather than leaving the
        // library stuck showing nothing with no obvious way back.
        val activeCategory = base.categoryFilter?.takeIf { it in com.armsx2.GameCategories.names() }
        val members = activeCategory?.let { com.armsx2.GameCategories.members(it) }
        val duplicateKeys = com.armsx2.Duplicates.keysOf(base.allGames)
        // Nexus2: region chips only for regions that actually exist in the library, most games first.
        val regions = base.allGames.mapNotNull { it.region }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.map { it.key }
        val activeRegion = base.regionFilter?.takeIf { it in regions }
        val pooled = base.allGames.filter { game ->
            val query = base.query.trim()
            (!base.favoritesOnly || com.armsx2.Favorites.isFavorite(game)) &&
            when (base.filter) {
                LibraryFilter.All -> true
                LibraryFilter.PS2 -> game.platform == com.armsx2.GamePlatform.PS2 && !com.armsx2.ArcadeOnly.isArcade(game)
                LibraryFilter.Favorites -> com.armsx2.Favorites.isFavorite(game)
                LibraryFilter.Recent -> recentOrder.containsKey(game.uri.toString())
            } &&
            (activeRegion == null || game.region == activeRegion) &&
            (!base.duplicatesOnly || game.uri.toString() in duplicateKeys) &&
            (members == null || game.settingsKey?.let { it in members } == true) &&
            com.armsx2.ArcadeOnly.shows(game) &&
            // Exclude games the user marked hidden (long-press → Hide), unless "Show hidden" is on.
            (com.armsx2.HiddenGames.showHidden.value || !com.armsx2.HiddenGames.isHidden(game)) &&
                (query.isBlank() ||
                    // Match BOTH names regardless of which is displayed: someone typing
                    // "Katakamuna" should find a game listed as 片神名, and vice versa.
                    game.title.contains(query, ignoreCase = true) ||
                    game.titleEn.contains(query, ignoreCase = true) ||
                    game.titleSort.contains(query, ignoreCase = true) ||
                    game.serial?.contains(query, ignoreCase = true) == true ||
                    game.extension.contains(query, ignoreCase = true))
        }
        // The year rail (owner, 16/12): the years the current pool has, and that pool narrowed to the chosen one.
        val app = getApplication<Application>()
        val yearOf = pooled.associateWith { com.armsx2.ui.nexus.GameGenre.yearOf(app, it.serial) }
        val years = yearOf.values.filterNotNull().distinct().sorted()
        val hasNoYear = yearOf.values.any { it == null }
        val activeYear = base.yearFilter?.takeIf { (it == 0 && hasNoYear) || it in years || it == STOP_RECENT || it == STOP_FAVORITES }
        val pool = pooled.size
        val stopCounts = HashMap<Int, Int>().apply {
            yearOf.values.forEach { y -> val k = y ?: 0; this[k] = (this[k] ?: 0) + 1 }
            put(STOP_RECENT, pooled.count { recentOrder.containsKey(it.uri.toString()) })
            put(STOP_FAVORITES, pooled.count { com.armsx2.Favorites.isFavorite(it) })
        }
        val filtered = when (activeYear) {
            null -> pooled
            STOP_RECENT -> pooled.filter { recentOrder.containsKey(it.uri.toString()) }
            STOP_FAVORITES -> pooled.filter { com.armsx2.Favorites.isFavorite(it) }
            else -> pooled.filter { (yearOf[it] ?: 0) == activeYear }
        }
        // sortKey(), not the displayed title: a Japanese title sorts by its kana reading
        // (GameDB name-sort), because sorting the kanji sorts by codepoint — which is the
        // "sort by name-sort" half of issue #338.
        val sorted = if (base.filter == LibraryFilter.Recent) {
            filtered.sortedBy { recentOrder[it.uri.toString()] ?: Int.MAX_VALUE }
        } else when (base.sort) {
            HomeSort.Title -> filtered.sortedBy { it.sortKey(forceEn).lowercase() }
            HomeSort.RecentlyPlayed -> filtered.sortedWith(
                compareBy<GameInfo> { recentOrder[it.uri.toString()] ?: Int.MAX_VALUE }
                    .thenBy { it.sortKey(forceEn).lowercase() },
            )
            HomeSort.PlayTime -> filtered.sortedWith(
                compareByDescending<GameInfo> { it.serial?.let { s -> com.armsx2.PlayTime.playedSeconds(s) } ?: 0L }
                    .thenBy { it.sortKey(forceEn).lowercase() },
            )
            HomeSort.Compatibility -> filtered.sortedWith(
                compareByDescending<GameInfo> { it.compatibility }
                    .thenBy { it.sortKey(forceEn).lowercase() },
            )
        }
        return base.copy(
            visibleGames = sorted,
            recentGames = recents,
            duplicateCount = duplicateKeys.size,
            regions = regions,
            regionFilter = activeRegion,
            yearFilter = activeYear,
            years = years,
            hasNoYear = hasNoYear,
            poolCount = pool,
            stopCounts = stopCounts,
            selectedIndex = base.selectedIndex.coerceIn(0, (sorted.size - 1).coerceAtLeast(0)),
        )
    }

    override fun onCleared() {
        scope.cancel()
        super.onCleared()
    }

    private companion object {
        // String-valued now (Grid/List/Shelf). New key so the old boolean pref is
        // ignored and everyone starts at Grid rather than mis-parsing "true"/"false".
        const val LayoutPreference = "library.layout.mode"
    }
}
