package com.armsx2

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.edit
import com.armsx2.runtime.MainActivityRuntime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Music for the in-game pause menu, which is otherwise silent — and people sit in it, browsing
 * settings or reading achievements, for minutes at a time.
 *
 * Deliberately NOT [LibraryMusic] with a different gate. That one refuses to play unless
 * `eState == STOPPED`, which is exactly the opposite of what this needs, and the two have opposite
 * lifetimes: the library track runs for as long as you are in the library, this one for as long as
 * the pause overlay is up. Sharing one player would mean one of them constantly fighting the
 * other's start conditions.
 *
 * No audio focus request and no deference to other playing audio — both would break it. On an
 * overlay pause the game keeps its audio DEVICE open and merely underruns to silence: pauseForOverlay
 * calls setOutputPauseSuppressed(true) so Android does not reclaim an idle low-latency stream and
 * stall the resume (#333). That means AudioManager reports the game's stream as "active" the whole
 * time the menu is up, even though nothing is audible — so an isMusicActive() check (as LibraryMusic
 * uses to stay out of Spotify's way) would make this never play at all. Instead we simply play a
 * second stream over the silent game one, and do not request focus so the game's own stream and its
 * resume are left completely untouched.
 */
object PauseMusic {
    private const val TAG = "PauseMusic"
    private const val EnabledKey = "pauseMusic.enabled"
    private const val VolumeKey = "pauseMusic.volumePercent"
    private const val CustomNameKey = "pauseMusic.customName"
    private const val DefaultVolumePercent = 35

    // Ease in from silence rather than slamming on at full volume, and ease back out so resuming the
    // game isn't a hard cut. Ambient track, so a long, gentle fade-in suits it.
    private const val FadeInMs = 2600L
    private const val FadeOutMs = 900L
    private const val FadeSteps = 32

    /** On by default — the menu was silent and this fills it; the toggle turns it off. */
    val enabled = mutableStateOf(true)
    val volumePercent = mutableStateOf(DefaultVolumePercent)
    /** Display name of an imported track, or null when using the bundled one. */
    val customName = mutableStateOf<String?>(null)

    private var player: MediaPlayer? = null

    // True only while the activity is in the foreground. Guards start() so NO path can begin playback
    // behind a backgrounded app — in particular the LaunchedEffect that fires as onPause opens the
    // pause overlay (setting overlayVisible = true) would otherwise start the track on the OS home
    // screen. A MediaPlayer with USAGE_MEDIA is not auto-paused by the system on background, so the
    // gate has to be ours.
    @Volatile private var foreground = true

    // Drives the volume ramps. Main.immediate so setVolume lands on the same thread the player lives
    // on; SupervisorJob so one cancelled ramp never tears the scope down.
    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private var fadeJob: Job? = null

    /**
     * Foreground state, from the activity's onResume (true) / onPause (false). Backgrounding also
     * pauses any current playback immediately; the guard in [start] then keeps it from being
     * restarted by a late effect firing while we are still in the background.
     */
    fun setForeground(fg: Boolean) {
        foreground = fg
        if (!fg) pause()
    }

    private fun gain(): Float = (volumePercent.value.coerceIn(0, 100)) / 100f

    private fun cancelFade() {
        fadeJob?.cancel()
        fadeJob = null
    }

    /** Imported track, stored extension-less — MediaPlayer sniffs the container. */
    private fun customFile(context: Context): java.io.File =
        java.io.File(context.filesDir, "pause_music_custom")

    fun load() {
        enabled.value = MainActivityRuntime.prefs.getBoolean(EnabledKey, true)
        volumePercent.value = MainActivityRuntime.prefs.getInt(VolumeKey, DefaultVolumePercent)
        customName.value = MainActivityRuntime.prefs.getString(CustomNameKey, null)
        // Owner's choice (03/12): the standard track for every pause; the game-sound capture stays off.
        gameAudio.value = false
        syncTap()
    }

    fun set(context: Context, value: Boolean) {
        enabled.value = value
        MainActivityRuntime.prefs.edit { putBoolean(EnabledKey, value) }
        syncTap()
        // Start immediately if a menu is already up — the most likely place to flip this toggle is
        // the in-game Settings screen, which is inGameScreen (overlayVisible is false by then), so
        // checking only the pause menu would have made the switch look dead exactly where it's used.
        if (!value) {
            stop()
        } else if (com.armsx2.ui.WindowImpl.overlayVisible.value ||
            com.armsx2.ui.WindowImpl.inGameScreen.value != null
        ) {
            start(context)
        }
    }

    fun setVolume(percent: Int) {
        val p = percent.coerceIn(0, 100)
        volumePercent.value = p
        MainActivityRuntime.prefs.edit { putInt(VolumeKey, p) }
        // A manual change is an explicit request for this level — take over any in-progress fade so
        // the slider doesn't fight the ramp.
        cancelFade()
        runCatching { player?.setVolume(gain(), gain()) }
    }

    // ---- per-game track (Nexus2) ----
    // The game's own soundtrack is inside the disc and comes out mixed into the game's audio, so it
    // cannot be pulled out on its own. What we can do: let each game have its own pause track — a
    // file the user picks (their own copy of that game's music, for example) — played in place of
    // the general one while that game is paused.
    private const val GameNamePrefix = "pauseMusic.game."
    /** Play back the game's own last seconds of sound (captured by the core) when the game has no
     *  track of its own. On by default — this is what "the game's music in the pause" can mean
     *  without the user picking a file. */
    private const val GameAudioKey = "pauseMusic.gameAudio"
    private const val GameAudioMinSec = 4
    private const val GameAudioFadeSec = 1.5
    val gameAudio = mutableStateOf(true)
    /** True while the current player is the captured game sound. */
    val playingGameAudio = mutableStateOf(false)
    private var preparing = false
    private var token = 0

    private fun syncTap() {
        runCatching { kr.co.iefriends.pcsx2.NativeApp.setPauseAudioTap(enabled.value && gameAudio.value) }
            .onFailure { gameAudioStatus.value = "error:${it.javaClass.simpleName}"; Log.w(TAG, "tap enable", it) }
    }

    fun setGameAudio(context: Context, on: Boolean) {
        gameAudio.value = on
        MainActivityRuntime.prefs.edit { putBoolean(GameAudioKey, on) }
        syncTap()
        restart(context)
    }

    /** The captured sound as a seamless loop (WAV in cache), or null when there is too little of it
     *  or it is silence. The loop's end is cross-faded into its start, so it never clicks. */
    /** Why the last pause did or did not play the game's own sound, for the menu to show:
     *  "ok:<seconds>", "short:<seconds>", "silent", "error:<what>". Null before any try. */
    val gameAudioStatus = mutableStateOf<String?>(null)

    private fun buildGameLoop(context: Context): java.io.File? {
        val rate = runCatching { kr.co.iefriends.pcsx2.NativeApp.getPauseAudioRate() }
            .onFailure { gameAudioStatus.value = "error:${it.javaClass.simpleName}"; Log.w(TAG, "tap rate", it) }
            .getOrDefault(0)
        if (rate <= 0) return null
        val buf = ShortArray(rate * 2 * 30)
        val frames = runCatching { kr.co.iefriends.pcsx2.NativeApp.copyPauseAudio(buf) }
            .onFailure { gameAudioStatus.value = "error:${it.javaClass.simpleName}"; Log.w(TAG, "tap copy", it) }
            .getOrDefault(0)
        Log.i(TAG, "game audio: $frames frames at $rate Hz")
        if (frames < rate * GameAudioMinSec) {
            if (gameAudioStatus.value?.startsWith("error") != true) gameAudioStatus.value = "short:${frames / rate}"
            return null
        }
        var sum = 0.0
        for (i in 0 until frames * 2) { val v = buf[i] / 32768.0; sum += v * v }
        val rmsDb = 10 * kotlin.math.log10(sum / (frames * 2) + 1e-12)
        if (rmsDb < -50) { gameAudioStatus.value = "silent"; return null }
        gameAudioStatus.value = "ok:${frames / rate}"
        val x = minOf((rate * GameAudioFadeSec).toInt(), frames / 4)
        val len = frames - x
        val out = ShortArray(len * 2)
        System.arraycopy(buf, x * 2, out, 0, len * 2)
        for (i in 0 until x) {
            val g = i.toDouble() / x
            val a = kotlin.math.sqrt(1 - g); val b = kotlin.math.sqrt(g)
            for (c in 0..1) {
                val o = (len - x + i) * 2 + c
                out[o] = (out[o] * a + buf[i * 2 + c] * b).toInt().coerceIn(-32768, 32767).toShort()
            }
        }
        val f = java.io.File(context.cacheDir, "pause_game_audio.wav")
        val dataBytes = len * 4
        val hdr = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()); putInt(36 + dataBytes); put("WAVE".toByteArray())
            put("fmt ".toByteArray()); putInt(16); putShort(1); putShort(2); putInt(rate); putInt(rate * 4)
            putShort(4); putShort(16); put("data".toByteArray()); putInt(dataBytes)
        }
        val body = java.nio.ByteBuffer.allocate(dataBytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        body.asShortBuffer().put(out)
        f.outputStream().use { it.write(hdr.array()); it.write(body.array()) }
        return f
    }

    /** Name of the current game's own pause track, or null. Refreshed by [refreshGame]. */
    val gameTrackName = mutableStateOf<String?>(null)
    /** Serial the playing player was built for, so reopening the menu in another game rebuilds it. */
    private var playingSerial: String? = null

    private fun safe(serial: String) = serial.replace(Regex("[^A-Za-z0-9_.-]"), "_")
    private fun gameFile(context: Context, serial: String): java.io.File =
        java.io.File(java.io.File(context.filesDir, "pause_music_games").apply { mkdirs() }, safe(serial))
    private fun currentSerial(): String? =
        com.armsx2.ui.InGameOverlay.currentSerial.value?.takeIf { it.isNotBlank() }

    fun refreshGame() {
        gameTrackName.value = currentSerial()?.let { MainActivityRuntime.prefs.getString(GameNamePrefix + safe(it), null) }
    }

    fun setGameTrack(context: Context, uri: android.net.Uri, displayName: String): Boolean {
        val serial = currentSerial() ?: return false
        val ok = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                gameFile(context, serial).outputStream().use { input.copyTo(it) }
            } != null
        }.getOrDefault(false)
        if (ok) {
            MainActivityRuntime.prefs.edit { putString(GameNamePrefix + safe(serial), displayName) }
            gameTrackName.value = displayName
            restart(context)
        }
        return ok
    }

    fun clearGameTrack(context: Context) {
        val serial = currentSerial() ?: return
        runCatching { gameFile(context, serial).delete() }
        MainActivityRuntime.prefs.edit { remove(GameNamePrefix + safe(serial)) }
        gameTrackName.value = null
        restart(context)
    }

    fun setCustomTrack(context: Context, uri: android.net.Uri, displayName: String): Boolean {
        val ok = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                customFile(context).outputStream().use { input.copyTo(it) }
            } != null
        }.getOrDefault(false)
        if (ok) {
            customName.value = displayName
            MainActivityRuntime.prefs.edit { putString(CustomNameKey, displayName) }
            restart(context)
        }
        return ok
    }

    fun clearCustomTrack(context: Context) {
        runCatching { customFile(context).delete() }
        customName.value = null
        MainActivityRuntime.prefs.edit { remove(CustomNameKey) }
        restart(context)
    }

    private fun restart(context: Context) {
        val wasPlaying = player != null
        stop()
        if (wasPlaying) start(context)
    }

    /**
     * Start playing (or resume a paused player).
     *
     * No isMusicActive() guard, unlike LibraryMusic — see the class header: the game's own audio
     * device stays open and silent while the menu is up, so that check would always see it as active
     * and this would never play.
     *
     * Built by hand rather than MediaPlayer.create() for the same reason as LibraryMusic: create()
     * prepares internally, so attributes set afterwards land on an already-prepared player and are
     * ignored — and those attributes are what make Android treat this as media.
     */
    fun start(context: Context) {
        if (!enabled.value || !foreground) return
        refreshGame()
        if (player != null && playingSerial != currentSerial()) stop()
        if (player == null && preparing) return
        if (player == null && gameTrackName.value == null && gameAudio.value && currentSerial() != null) {
            // The game's own sound: build the loop off the main thread, then play it; if there is
            // not enough of it, fall back to the general track as before.
            preparing = true
            val my = ++token
            scope.launch {
                val loop = kotlinx.coroutines.withContext(Dispatchers.IO) { runCatching { buildGameLoop(context) }.getOrNull() }
                preparing = false
                if (my != token || player != null || !enabled.value || !foreground) return@launch
                val menuUp = com.armsx2.ui.WindowImpl.overlayVisible.value || com.armsx2.ui.WindowImpl.inGameScreen.value != null
                if (!menuUp) return@launch
                createPlayer(context, loop)
            }
            return
        }
        if (player != null) {
            // Already have a player — paused in the background, or a fade-out we're interrupting by
            // reopening the menu. Cancel any ramp, make sure it's running, and go straight to full
            // volume (no dip): a resume from background was already at full, and a snap up on a quick
            // reopen reads as instant rather than abrupt.
            // Already playing (a repeat call while the menu is up, or mid fade-in): leave it alone.
            // Snapping to full volume here is what cut the fade-in short.
            if (isPlaying()) return
            cancelFade()
            runCatching { player?.start() }
            fadeIn()
            return
        }
        createPlayer(context, null)
    }

    private fun createPlayer(context: Context, gameLoop: java.io.File?) {
        val created = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                val custom = customFile(context)
                val serial = currentSerial()
                val own = serial?.let { gameFile(context, it) }
                if (gameLoop != null) {
                    setDataSource(gameLoop.absolutePath)
                } else if (gameTrackName.value != null && own != null && own.length() > 0L) {
                    setDataSource(own.absolutePath)
                } else if (customName.value != null && custom.length() > 0L) {
                    setDataSource(custom.absolutePath)
                } else {
                    setDataSource(
                        context,
                        android.net.Uri.parse("android.resource://${context.packageName}/${R.raw.pause_music}"),
                    )
                }
                isLooping = true
                setVolume(0f, 0f) // start silent; fadeIn() ramps up
                prepare()
                start()
                player = this
                playingSerial = serial
                playingGameAudio.value = gameLoop != null
            }
        }.isSuccess
        if (created) fadeIn() else Log.w(TAG, "start failed")
    }

    /** Ramp from silence up to the set volume so the track eases in instead of slamming on. */
    private fun fadeIn() {
        cancelFade()
        fadeJob = scope.launch {
            for (i in 1..FadeSteps) {
                val f = i.toFloat() / FadeSteps
                val v = gain() * f * f // eased (ear-even) rise; gain() read each step so a live volume change tracks
                runCatching { player?.setVolume(v, v) }
                delay(FadeInMs / FadeSteps) // throws on cancel, ending the ramp
            }
            runCatching { player?.setVolume(gain(), gain()) }
        }
    }

    /**
     * Fade out over [FadeOutMs], then release — the overlay closed, the game resumed, or the toggle
     * went off. Ownership of the player is handed to the fade coroutine immediately (player = null)
     * so a start() during the fade builds a fresh player and the two cross-fade; the try/finally
     * releases the old one even if that start() cancels this ramp, so nothing leaks.
     */
    fun stop() {
        token++
        preparing = false
        val p = player ?: return
        playingGameAudio.value = false
        player = null
        cancelFade()
        fadeJob = scope.launch {
            try {
                for (i in FadeSteps - 1 downTo 0) {
                    val f = i.toFloat() / FadeSteps
                    val v = gain() * f * f // eased fall, same curve as the rise
                    runCatching { p.setVolume(v, v) }
                    delay(FadeOutMs / FadeSteps)
                }
            } finally {
                runCatching { if (p.isPlaying) p.stop() }
                runCatching { p.release() }
            }
        }
    }

    /** Suspend without releasing — the app went to the background with the menu still up. */
    fun pause() {
        cancelFade()
        runCatching { player?.takeIf { it.isPlaying }?.pause() }
    }

    fun isPlaying(): Boolean = runCatching { player?.isPlaying == true }.getOrDefault(false)
}
