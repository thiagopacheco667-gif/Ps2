package com.armsx2

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.edit
import com.armsx2.runtime.MainActivityRuntime
import kotlin.random.Random

/**
 * Nexus2 (20/12): the ambience the owner approved in the editor, "Luz e poeira" (18/12): a soft chord that breathes,
 * with rare glints; its chord changes between the Início and the Biblioteca. The chord is the editor's pad rendered
 * to a 60 s loop per screen (res/raw/nx_ambiente_*.ogg, tools/nexus_sons); the glints are the editor's bells, one
 * chance in ~2 every 2.6 s, on a note of the chord two or three octaves up, at a random gain and pan, as glint() does.
 *
 * The owner's rules for the app (18/12): it goes quiet when a game opens and comes back on leaving it; it stops in the
 * background; Ajustes has a switch for it (and the interface sounds' switch turns it off too). It takes the place of
 * the library's bundled music (the two would play on top of each other); a track the user imported still plays, and
 * then the ambience waits. Timings as the editor's: in over 3 s, a new chord in over 3 s while the old one fades over
 * 2.5 s, out over 1.2 s when a game opens.
 */
object NexusAmbient {
    private const val TAG = "NexusAmbient"
    private const val EnabledKey = "ui.ambient"
    private const val IN_MS = 3000L
    private const val CHORD_OUT_MS = 2500L
    private const val OUT_MS = 1200L
    private const val GLINT_EVERY_MS = 2600L

    val enabled = mutableStateOf(true)

    /** The two chords' notes (Hz), as the editor's CH. */
    internal val CHORDS = mapOf(
        false to floatArrayOf(146.83f, 220f, 277.18f, 329.63f, 369.99f),
        true to floatArrayOf(98f, 146.83f, 220f, 246.94f, 369.99f),
    )

    /** One looping chord with its own fade: [level] goes from [from] to [to] over [ms] from [start]. */
    private class Voice(val bib: Boolean, val player: MediaPlayer) {
        var level = 0f; var from = 0f; var to = 1f; var start = 0L; var ms = IN_MS; var release = false
        fun fade(target: Float, over: Long, now: Long) { from = level; to = target; start = now; ms = over }
    }

    private val voices = ArrayList<Voice>()
    private var bib = false
    private var ducked = false
    private var waitingForBoot = false
    private var appContext: Context? = null
    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    fun load() { enabled.value = MainActivityRuntime.prefs.getBoolean(EnabledKey, true) }

    fun set(context: Context, value: Boolean) {
        enabled.value = value
        MainActivityRuntime.prefs.edit { putBoolean(EnabledKey, value) }
        refresh(context)
    }

    /** True when the ambience takes the library music's place: both switches on and no track of the user's. */
    fun replacesMusic(customTrack: String?): Boolean = enabled.value && MenuSfx.enabled.value && customTrack == null

    /** After a switch changed: start or stop as the switches now say. */
    fun refresh(context: Context) {
        // The library's bundled music gives way when the ambience comes, and comes back when it goes.
        if (replacesMusic(LibraryMusic.customName.value)) { LibraryMusic.stop(context); start(context) }
        else { stop(context, at = 0L); LibraryMusic.start(context) }
    }

    fun isPlaying(): Boolean = voices.any { runCatching { it.player.isPlaying }.getOrDefault(false) }

    /** The Início (false) or the Biblioteca (true) is under the bar: the chord follows. */
    fun screen(bib: Boolean) {
        if (bib == this.bib) return
        this.bib = bib
        val ctx = appContext ?: return
        if (voices.none { !it.release }) return
        val now = SystemClock.uptimeMillis()
        for (v in voices) if (!v.release) { v.release = true; v.fade(0f, CHORD_OUT_MS, now) }
        voice(ctx, bib)?.let { it.fade(if (ducked) 0f else 1f, IN_MS, now); voices += it }
        tick()
    }

    /** A screen with its own music (Online Icons, the museum, the textures) is open: the ambience steps aside. */
    fun theme(on: Boolean, over: Long = if (on) OUT_MS else IN_MS) {
        ducked = on
        val now = SystemClock.uptimeMillis()
        for (v in voices) if (!v.release) v.fade(if (on) 0f else 1f, over, now)
        tick()
    }

    /** Called when the boot animation ends: the ambience it held back now fades in. */
    fun afterBoot() { if (waitingForBoot) { waitingForBoot = false; appContext?.let { start(it) } } }

    /** Begin, if we should: the switches on, the library in front with no game, nobody else's music or podcast, the
     *  phone's sound on. Already there but paused (back from the background), it just goes on. */
    fun start(context: Context) {
        appContext = context.applicationContext
        if (!replacesMusic(LibraryMusic.customName.value)) return
        if (com.armsx2.ui.nexus.NexusBoot.active.value) { waitingForBoot = true; return }
        if (MainActivityRuntime.eState.value != EmuState.STOPPED) return
        val am = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager
        if (am?.ringerMode?.let { it != android.media.AudioManager.RINGER_MODE_NORMAL } == true) return
        if (voices.any { !it.release }) {
            voices.forEach { runCatching { if (!it.player.isPlaying) it.player.start() } }
            tick(); glints(); return
        }
        if (am != null && LibraryMusic.otherMediaPlaying(am)) return
        val v = voice(context, bib) ?: return
        v.fade(if (ducked) 0f else 1f, IN_MS, SystemClock.uptimeMillis())
        voices += v
        tick(); glints()
    }

    /** A game is opening, or a switch went off: out over the editor's 1.2 s (or at once with [at] 0), then gone. */
    fun stop(context: Context, at: Long = OUT_MS) {
        appContext = context.applicationContext
        waitingForBoot = false
        main.removeCallbacks(glintStep)
        val now = SystemClock.uptimeMillis()
        if (at <= 0L) { voices.forEach { release(it) }; voices.clear(); return }
        for (v in voices) { v.release = true; v.fade(0f, at, now) }
        tick()
    }

    /** The app went to the background: quiet at once, kept where it was. */
    fun pause() {
        main.removeCallbacks(glintStep)
        main.removeCallbacks(fadeStep)
        val each = voices.iterator()
        while (each.hasNext()) {
            val v = each.next()
            if (v.release) { release(v); each.remove() } else { v.level = v.to; runCatching { if (v.player.isPlaying) v.player.pause() } }
        }
        applyVolume()
    }

    /** The interface sounds' volume changed. */
    fun applyVolume() {
        val g = MenuSfx.level()
        for (v in voices) runCatching { v.player.setVolume(g * v.level, g * v.level) }
    }

    private fun voice(context: Context, bib: Boolean): Voice? = runCatching {
        val res = if (bib) R.raw.nx_ambiente_bib else R.raw.nx_ambiente_inicio
        val p = MediaPlayer()
        // A game-style sound (USAGE_GAME, sonification): not media, so it never counts as someone's music.
        p.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        p.setDataSource(context, android.net.Uri.parse("android.resource://${context.packageName}/$res"))
        p.isLooping = true
        p.setVolume(0f, 0f)
        p.prepare()
        // Each chord starts somewhere in its minute, as the editor's starts wherever its slow swells are.
        runCatching { p.seekTo(Random.nextInt(0, 55_000)) }
        p.start()
        Voice(bib, p)
    }.onFailure { Log.w(TAG, "start failed", it) }.getOrNull()

    private fun release(v: Voice) {
        runCatching { if (v.player.isPlaying) v.player.stop() }
        runCatching { v.player.release() }
    }

    private fun tick() { main.removeCallbacks(fadeStep); main.post(fadeStep) }

    /** The fades, every 20 ms while one runs; the editor's ramps are linear. */
    private val fadeStep = object : Runnable {
        override fun run() {
            val now = SystemClock.uptimeMillis()
            var moving = false
            val each = voices.iterator()
            while (each.hasNext()) {
                val v = each.next()
                val x = if (v.ms <= 0L) 1f else ((now - v.start).toFloat() / v.ms).coerceIn(0f, 1f)
                v.level = v.from + (v.to - v.from) * x
                if (x < 1f) moving = true
                else if (v.release) { release(v); each.remove() }
            }
            applyVolume()
            if (moving) main.postDelayed(this, 20)
        }
    }

    private fun glints() { main.removeCallbacks(glintStep); main.postDelayed(glintStep, GLINT_EVERY_MS) }

    /** The editor's glint(): with the pad up and not stepping aside, one bell on a note of the chord ×4 or ×8. */
    private val glintStep = object : Runnable {
        override fun run() {
            if (voices.none { !it.release }) return
            if (!ducked && Random.nextFloat() < 0.55f) {
                val notes = CHORDS.getValue(bib)
                val f = notes[Random.nextInt(notes.size)] * (if (Random.nextFloat() < 0.5f) 4 else 8)
                // The clips are rendered at the editor's top gain (.016); it picks .008-.016.
                MenuSfx.vidro("brilho_${Math.round(f)}", gain = 0.5f + 0.5f * Random.nextFloat(), pan = Random.nextFloat() * 1.4f - 0.7f)
            }
            main.postDelayed(this, GLINT_EVERY_MS)
        }
    }
}
