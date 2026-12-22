package com.armsx2

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.edit
import androidx.documentfile.provider.DocumentFile
import com.armsx2.runtime.MainActivityRuntime
import java.io.File
import kotlinx.coroutines.launch

/**
 * UI sound effects for the library/menu — the "console dashboard" blips (select, back, toggle…).
 *
 * Ships a bundled default set: short interface blips trimmed from obsydianx's "Interface SFX Pack
 * 1", released CC0 / public domain (https://obsydianx.itch.io/interface-sfx-pack-1). CC0 imposes no
 * attribution requirement, but we credit it in the About screen anyway.
 *
 * Each event can be OVERRIDDEN by importing a folder of named clips (see [Event.fileName]): a user
 * file wins over the built-in for that event, everything else keeps the default. Imported files are
 * copied into app-private storage (no persisted SAF grant needed) — nothing is redistributed, same
 * model as importing a texture pack, a skin, or a music track.
 *
 * Playback is a SoundPool for near-zero-latency, overlap-friendly one-shots, kept OFF the emulator's
 * Oboe/SPU2 path (its own USAGE_GAME attributes) so it never contends with SPU2 output (cf. the
 * LibraryMusic note on Android reclaiming Oboe, #333).
 */
object MenuSfx {
    private const val TAG = "MenuSfx"
    private const val EnabledKey = "ui.menuSfx"
    private const val VolumeKey = "ui.menuSfx.volume"
    /** Nexus2 (20/12): the volume since the editor's sounds came in. 100 = the editor's level (its volume at .8);
     *  the older clips play at 15 % of it, which is where the old default (15) had them. */
    private const val Volume2Key = "ui.menuSfx.volume2"
    /** The older clips' share of the volume, so that at the new default they sound as loud as before. */
    private const val OldClipShare = 0.15f
    private const val PackNameKey = "ui.menuSfx.packName"
    // Nexus2 (20/12): 100 % = the approved editor's level for its sounds; the older clips are scaled to
    // [OldClipShare] of it, so the old default (15 %) and the new one sound the same for them. A volume set
    // before this is carried over (×100/15, capped at 100).
    private const val DefaultVolumePercent = 100

    /** UI events a sound binds to. [fileName] is the base name to use when importing a custom pack
     *  (case- and extension-insensitive); [defaultRes] is the bundled fallback clip. */
    enum class Event(val fileName: String, val defaultRes: Int, val altRes: Int = 0) {
        NAV("nav", R.raw.sfx_nav_a, R.raw.sfx_nav_b), // alternates two soft ticks as the highlight moves
        CAROUSEL("carousel", R.raw.sfx_carousel), // Nexus2: a cover settles in the centre of the Home carousel (one clear tick, no alternation)
        SELECT("select", R.raw.sfx_click),       // confirm / launch a game: a short click
        SUBMENU("submenu", R.raw.sfx_submenu),   // open a settings menu / sub-screen
        MENU_OPEN("menu", R.raw.sfx_menu),       // open the in-game pause menu
        BACK("back", R.raw.sfx_back),
        TOGGLE_ON("toggle_on", R.raw.sfx_toggle_on),
        TOGGLE_OFF("toggle_off", R.raw.sfx_toggle_off),
        RESET("reset", R.raw.sfx_reset),
        SLIDER("slider", R.raw.sfx_nav_a, R.raw.sfx_nav_b), // shares the alternating nav ticks
        SLEEP("sleep", R.raw.sfx_sleep),         // DS-lid-style chime when the device sleeps
        WAKE("wake", R.raw.sfx_wake),            // chime when waking back to the app
        POPUP_OPEN("popup_open", R.raw.sfx_popup_open),   // a dialog/popup appears (hardcore confirm, info)
        POPUP_CLOSE("popup_close", R.raw.sfx_popup_close), // ...and dismisses
        PAGE("page", R.raw.sfx_click),           // the same click as Online Icons turns a page
        TAB("tab", R.raw.sfx_tab),               // Nexus2: switching a bar section, tab, filter or group
        BOOT("boot", R.raw.sfx_boot),            // Nexus2: once per app start, when the library is up
        LAUNCH("launch", R.raw.sfx_launch),      // Nexus2: a game is being started
        LOADED("loaded", R.raw.sfx_loaded),      // Nexus2: the library finished loading its games
        NOTIFY("notify", R.raw.sfx_notify),      // Nexus2: a notice for the player
        WARN("warn", R.raw.sfx_warn),            // Nexus2: a warning or an error
    }

    /** Nexus2: the startup sound, separately switchable (Ajustes › Áudio). */
    private const val BootKey = "ui.menuSfx.boot"
    val bootEnabled = mutableStateOf(true)
    private var bootPlayed = false
    private var bootPending = false

    fun setBoot(value: Boolean) {
        bootEnabled.value = value
        MainActivityRuntime.prefs.edit { putBoolean(BootKey, value) }
    }

    /** Once per process: the samples load asynchronously, so the first call may arrive before the
     *  startup clip is ready — then it plays as soon as it is (see the load listener). */
    fun playBoot() {
        if (bootPlayed || !enabled.value || !bootEnabled.value) return
        bootPlayed = true
        if (pool != null && sampleIds[Event.BOOT] != null && loadedIds.contains(sampleIds[Event.BOOT])) play(Event.BOOT)
        else bootPending = true
    }

    /** Settings preview: the editor's approved sounds once each, in a row, at the current volume. */
    fun preview(scope: kotlinx.coroutines.CoroutineScope) {
        if (!enabled.value) return
        scope.launch { NexusSons.preview() }
    }

    /** Sample ids that have finished decoding; SoundPool cannot play one before that. */
    private val loadedIds = java.util.Collections.synchronizedSet(HashSet<Int>())

    /** On by default — the bundled sounds give the launcher its "personality" out of the box. */
    val enabled = mutableStateOf(true)
    val volumePercent = mutableStateOf(DefaultVolumePercent)
    /** Name of an imported custom pack folder, or null when using the bundled defaults. */
    val packName = mutableStateOf<String?>(null)

    private fun gain(): Float = (volumePercent.value.coerceIn(0, 100)) / 100f

    /** The volume as a gain for the editor's sounds and the ambience (1 = the editor's level). */
    fun level(): Float = gain()

    /**
     * Nexus2 (20/12): the sounds approved in the editor (18/12, estilo Vidro, with the phone-speaker fix of 19/12),
     * rendered from the editor's own Web Audio code by tools/nexus_sons/render.js into res/raw/nx_*.ogg. They play
     * in the same pool, overlapping freely as in the editor (their reverb tails are part of the sound).
     */
    internal val vidroRes: Map<String, Int> = mapOf(
        "capas" to R.raw.nx_capas, "anos" to R.raw.nx_anos, "ordem" to R.raw.nx_ordem,
        "entrar" to R.raw.nx_entrar, "disco_solta" to R.raw.nx_disco_solta, "disco_encaixa" to R.raw.nx_disco_encaixa,
        "botao_down" to R.raw.nx_botao_down, "botao_up" to R.raw.nx_botao_up,
        "tampa_abre" to R.raw.nx_tampa_abre, "tampa_vai" to R.raw.nx_tampa_vai, "trava" to R.raw.nx_trava, "quique" to R.raw.nx_quique,
        "mc_sai" to R.raw.nx_mc_sai, "mc_entra" to R.raw.nx_mc_entra, "estojo" to R.raw.nx_estojo,
        "aviso" to R.raw.nx_aviso, "salvar" to R.raw.nx_salvar, "carregar" to R.raw.nx_carregar, "captura" to R.raw.nx_captura,
        "chave_on" to R.raw.nx_chave_on, "chave_off" to R.raw.nx_chave_off, "nao" to R.raw.nx_nao,
        "nav_01" to R.raw.nx_nav_01, "nav_02" to R.raw.nx_nav_02, "nav_03" to R.raw.nx_nav_03,
        "nav_10" to R.raw.nx_nav_10, "nav_12" to R.raw.nx_nav_12, "nav_13" to R.raw.nx_nav_13,
        "nav_20" to R.raw.nx_nav_20, "nav_21" to R.raw.nx_nav_21, "nav_23" to R.raw.nx_nav_23,
        "nav_30" to R.raw.nx_nav_30, "nav_31" to R.raw.nx_nav_31, "nav_32" to R.raw.nx_nav_32,
        "brilho_392" to R.raw.nx_brilho_392, "brilho_587" to R.raw.nx_brilho_587, "brilho_784" to R.raw.nx_brilho_784,
        "brilho_880" to R.raw.nx_brilho_880, "brilho_988" to R.raw.nx_brilho_988, "brilho_1109" to R.raw.nx_brilho_1109,
        "brilho_1175" to R.raw.nx_brilho_1175, "brilho_1319" to R.raw.nx_brilho_1319, "brilho_1480" to R.raw.nx_brilho_1480,
        "brilho_1760" to R.raw.nx_brilho_1760, "brilho_1976" to R.raw.nx_brilho_1976, "brilho_2217" to R.raw.nx_brilho_2217,
        "brilho_2637" to R.raw.nx_brilho_2637, "brilho_2960" to R.raw.nx_brilho_2960,
    )
    private val vidroIds = HashMap<String, Int>()

    /** Left/right gains of the editor's StereoPanner on a mono voice, relative to no panner: at exactly 0 the
     *  editor makes none (both sides full); any other pan is equal-power (cos/sin), as Web Audio does. */
    internal fun panGains(pan: Float): Pair<Float, Float> {
        if (pan == 0f) return 1f to 1f
        val x = ((pan.coerceIn(-1f, 1f) + 1f) / 2f) * (Math.PI.toFloat() / 2f)
        return kotlin.math.cos(x) to kotlin.math.sin(x)
    }

    /** Plays one of the editor's sounds ([vidroRes]) at [gain] × the volume, panned and at [rate] (pitch). */
    internal fun vidro(name: String, gain: Float = 1f, pan: Float = 0f, rate: Float = 1f): Boolean {
        if (!enabled.value) return false
        if (audioManager?.ringerMode?.let { it != android.media.AudioManager.RINGER_MODE_NORMAL } == true) return false
        val p = pool ?: return false
        val id = vidroIds[name] ?: return false
        val g = gain() * gain.coerceIn(0f, 1f)
        val (l, r) = panGains(pan)
        lastPlayedMs = SystemClock.uptimeMillis()
        return runCatching { p.play(id, (g * l).coerceIn(0f, 1f), (g * r).coerceIn(0f, 1f), 1, 0, rate.coerceIn(0.5f, 2f)) }.getOrDefault(0) != 0
    }

    private var pool: SoundPool? = null
    /** event -> loaded SoundPool sample id. */
    private val sampleIds = HashMap<Event, Int>()
    /** Second sample for events with an [Event.altRes] (NAV/SLIDER): [play] alternates between
     *  this and the primary so a fast walk/drag varies the tick instead of machine-gunning one. */
    private val altSampleIds = HashMap<Event, Int>()
    private var navAlt = false
    /** Per-event last-play time, to throttle rapid emitters (a slider drag fires onChange many
     *  times/second — without this it buzzes instead of ticking). */
    private val lastPlayMs = HashMap<Event, Long>()
    /** Uptime of the last sound that ACTUALLY played (post-throttle). Lets a generic dispatch like
     *  SettingsControllerNav.confirm() tell whether the action it invoked already made its own
     *  sound, so it only adds a select blip when the action was silent. */
    @Volatile private var lastPlayedMs = 0L
    fun lastPlayedAt(): Long = lastPlayedMs

    /** App-private dir any imported clips live in — copied here so playback needs no persisted SAF
     *  grant and survives the source moving. Stored extension-less; SoundPool sniffs the format. */
    private fun sfxDir(context: Context): File =
        File(context.filesDir, "menusfx").apply { mkdirs() }

    private fun clipFile(context: Context, event: Event): File = File(sfxDir(context), event.fileName)

    fun load(context: Context) {
        enabled.value = MainActivityRuntime.prefs.getBoolean(EnabledKey, true)
        val prefs = MainActivityRuntime.prefs
        volumePercent.value = when {
            prefs.contains(Volume2Key) -> prefs.getInt(Volume2Key, DefaultVolumePercent)
            prefs.contains(VolumeKey) -> (prefs.getInt(VolumeKey, 15) * 100 / 15).coerceIn(0, 100).also { v -> prefs.edit { putInt(Volume2Key, v) } }
            else -> DefaultVolumePercent
        }
        NexusAmbient.load()
        packName.value = MainActivityRuntime.prefs.getString(PackNameKey, null)
        bootEnabled.value = MainActivityRuntime.prefs.getBoolean(BootKey, true)
        if (enabled.value) rebuildPool(context)
    }

    fun set(context: Context, value: Boolean) {
        enabled.value = value
        MainActivityRuntime.prefs.edit { putBoolean(EnabledKey, value) }
        if (value) rebuildPool(context) else releasePool()
        NexusAmbient.refresh(context)
    }

    fun setVolume(percent: Int) {
        val p = percent.coerceIn(0, 100)
        volumePercent.value = p
        MainActivityRuntime.prefs.edit { putInt(Volume2Key, p) }
        NexusAmbient.applyVolume()
    }

    /** Which events are currently served by an imported custom clip (vs the bundled default) —
     *  drives the per-event status shown in settings. */
    fun customEvents(context: Context): Set<Event> =
        Event.entries.filter { clipFile(context, it).length() > 0L }.toSet()

    /**
     * Import a user-picked folder: copy every file whose base name matches an [Event] into
     * app-private storage (overriding that event's bundled default), then rebuild the SoundPool.
     * Returns how many clips were imported.
     */
    fun importFromTree(context: Context, treeUri: Uri): Int {
        val tree = DocumentFile.fromTreeUri(context, treeUri) ?: return 0
        var copied = 0
        val dir = sfxDir(context)
        tree.listFiles().forEach { doc ->
            val event = doc.name?.let(::eventForFilename) ?: return@forEach
            val ok = runCatching {
                context.contentResolver.openInputStream(doc.uri)?.use { ins ->
                    File(dir, event.fileName).outputStream().use { ins.copyTo(it) }
                } != null
            }.getOrDefault(false)
            if (ok) copied++
        }
        if (copied > 0) {
            val name = tree.name ?: "Sound pack"
            packName.value = name
            MainActivityRuntime.prefs.edit { putString(PackNameKey, name) }
            rebuildPool(context)
        }
        return copied
    }

    /** Drop the imported pack and go back to the bundled defaults. */
    fun clear(context: Context) {
        Event.entries.forEach { runCatching { clipFile(context, it).delete() } }
        packName.value = null
        MainActivityRuntime.prefs.edit { remove(PackNameKey) }
        if (enabled.value) rebuildPool(context) else releasePool()
    }

    /** Fire an event's sound, if enabled. Cheap no-op otherwise — safe to call from any UI
     *  callback. Throttled per event so a fast slider drag ticks rather than buzzes. */
    fun play(event: Event) {
        if (!enabled.value) return
        // Nexus2 (20/12): the editor's approved sounds take these events, unless an imported pack has its own
        // clip for one. The in-game menu stays silent: the owner turned its sound down (18/12).
        if (packName.value == null || customIds[event] != true) when (event) {
            Event.TOGGLE_ON -> { NexusSons.chave(true); return }
            Event.TOGGLE_OFF -> { NexusSons.chave(false); return }
            Event.NOTIFY -> { NexusSons.aviso(); return }
            Event.WARN -> { NexusSons.nao(); return }
            Event.CAROUSEL -> { NexusSons.capas(0f); return }
            Event.LAUNCH -> { NexusSons.jogoAbre(); return }
            Event.MENU_OPEN -> return
            else -> {}
        }
        // Interface sounds follow the phone: silent or vibrate mode means none.
        if (audioManager?.ringerMode?.let { it != android.media.AudioManager.RINGER_MODE_NORMAL } == true) return
        val p = pool ?: return
        val now = SystemClock.uptimeMillis()
        // NAV and SLIDER fire on every highlight move / value step — a longer floor keeps a fast
        // D-pad walk or drag ticking pleasantly instead of buzzing.
        // CAROUSEL: a floor a little longer than the others, so one swipe or one tap is one tick.
        val minGap = when (event) { Event.CAROUSEL -> 70L; Event.SLIDER, Event.NAV -> 45L; else -> 18L }
        if (now - (lastPlayMs[event] ?: 0L) < minGap) return
        // Alternate the two loaded ticks for events that have a second sample (NAV/SLIDER); flip
        // only when we actually play (post-throttle) so the alternation follows audible ticks.
        val id = if (altSampleIds.containsKey(event)) {
            navAlt = !navAlt
            (if (navAlt) altSampleIds[event] else sampleIds[event]) ?: return
        } else (sampleIds[event] ?: return)
        lastPlayMs[event] = now
        lastPlayedMs = now
        // Nexus2: the bundled clips were mastered at different loudness (the startup chime ~5 dB
        // over a click); each is trimmed to sit level with the rest. Imported clips play as given.
        val g = gain() * OldClipShare * (if (packName.value == null) trim[event] ?: 1f else 1f)
        // One sound does not run over the next: the previous interface sound fades out in ~80 ms
        // as the new one starts. Long ambient ones (startup, launch, menu, sleep/wake) are left to
        // ring; a highlight tick only cuts an earlier tick.
        val prev = lastStream
        val prevEv = lastEvent
        if (prev != 0 && prevEv != null && prevEv !in ringOn && (event !in ticks || prevEv in ticks)) fadeOut(p, prev, lastGain)
        val sid = runCatching { p.play(id, g, g, 1, 0, 1f) }.getOrDefault(0)
        if (sid != 0) { lastStream = sid; lastEvent = event; lastGain = g }
    }

    private var lastStream = 0
    private var lastEvent: Event? = null
    private var lastGain = 0f
    private val ringOn = setOf(Event.BOOT, Event.LAUNCH, Event.MENU_OPEN, Event.SLEEP, Event.WAKE)
    private val ticks = setOf(Event.NAV, Event.SLIDER, Event.CAROUSEL)
    private val fadeHandler = android.os.Handler(android.os.Looper.getMainLooper())

    /** Measured loudness of each bundled clip (EBU R128) brought to about -25 LUFS. */
    private val trim = mapOf(
        // The Nexus2 set (nav, click, back, submenu, tab, toggles, popups, notify, warn, launch,
        // loaded) is already mastered at that level; these are the older clips still in use.
        Event.BOOT to 0.58f, Event.MENU_OPEN to 0.78f, Event.WAKE to 0.80f, Event.SLEEP to 0.84f, Event.RESET to 0.90f,
    )

    private fun fadeOut(p: SoundPool, stream: Int, from: Float) {
        val steps = 5
        for (i in 1..steps) {
            fadeHandler.postDelayed({
                val v = from * (1f - i / steps.toFloat())
                runCatching { if (i == steps) p.stop(stream) else p.setVolume(stream, v, v) }
            }, i * 16L)
        }
    }

    /** Map an incoming filename to an event by its base name (case/extension-insensitive). */
    private fun eventForFilename(name: String): Event? {
        val base = name.substringBeforeLast('.').lowercase().trim()
        return Event.entries.firstOrNull { it.fileName == base }
    }

    private var audioManager: android.media.AudioManager? = null

    private fun rebuildPool(context: Context) {
        releasePool()
        audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager
        val sp = SoundPool.Builder()
            .setMaxStreams(10)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()
        sp.setOnLoadCompleteListener { p, id, status ->
            if (status != 0) return@setOnLoadCompleteListener
            loadedIds.add(id)
            if (bootPending && id == sampleIds[Event.BOOT]) {
                bootPending = false
                val g = gain() * OldClipShare * (trim[Event.BOOT] ?: 1f)
                runCatching { p.play(id, g, g, 1, 0, 1f) }
            }
        }
        customIds.clear()
        vidroRes.forEach { (name, res) -> runCatching { sp.load(context, res, 1).let { if (it != 0) vidroIds[name] = it } } }
        Event.entries.forEach { ev ->
            runCatching {
                val custom = clipFile(context, ev)
                if (custom.length() > 0L) customIds[ev] = true
                val id = if (custom.length() > 0L) sp.load(custom.absolutePath, 1)
                         else sp.load(context, ev.defaultRes, 1)
                if (id != 0) sampleIds[ev] = id
                // Second (alternating) sample: bundled-only. A custom "nav" import overrides the
                // primary tick and alternates against this bundled hover tick.
                if (ev.altRes != 0) sp.load(context, ev.altRes, 1).let { if (it != 0) altSampleIds[ev] = it }
            }.onFailure { Log.w(TAG, "load failed for ${ev.fileName}", it) }
        }
        pool = sp
    }

    /** Events served by an imported clip (those keep it instead of the editor's sound). */
    private val customIds = HashMap<Event, Boolean>()

    private fun releasePool() {
        sampleIds.clear()
        vidroIds.clear()
        altSampleIds.clear()
        loadedIds.clear()
        lastPlayMs.clear()
        pool?.let { runCatching { it.release() } }
        pool = null
    }
}
