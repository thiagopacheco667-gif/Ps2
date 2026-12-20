package com.armsx2.ui.nexus

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.armsx2.CustomCovers
import com.armsx2.GameInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Nexus2: the accent colour of a game, taken from its cover, for the in-game menu.
 *
 * Cost: once per game per app run. The cover is asked for at 48×64 (usually already in Coil's
 * memory or disk cache from the library), its pixels are read on a background thread, and the
 * result is kept in [cache]. Nothing runs while the menu is open or while the game plays.
 *
 * The colour is the cover's dominant saturated hue, brought to a fixed brightness so the menu stays
 * readable whatever the cover looks like. A cover with no real colour (black, white, grey) gives
 * null, and the menu keeps the Nexus2 violet.
 */
object GameAccent {
    private val cache = ConcurrentHashMap<String, Int>()
    private const val None = 0

    internal fun fromBitmap(bitmap: Bitmap): Int? {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return null
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        // 18 hue bins of 20°, weighted by saturation × brightness: a big pale area loses to a
        // smaller vivid one, which is what reads as "the cover's colour".
        val weight = FloatArray(18)
        val sumH = FloatArray(18)
        val sumS = FloatArray(18)
        val hsv = FloatArray(3)
        for (p in pixels) {
            if ((p ushr 24) < 128) continue
            android.graphics.Color.colorToHSV(p, hsv)
            val s = hsv[1]
            val v = hsv[2]
            if (s < 0.25f || v < 0.20f) continue
            val bin = ((hsv[0] / 20f).toInt()).coerceIn(0, 17)
            val wgt = s * v
            weight[bin] += wgt
            sumH[bin] += hsv[0] * wgt
            sumS[bin] += s * wgt
        }
        var best = -1
        for (i in weight.indices) if (best < 0 || weight[i] > weight[best]) best = i
        // Any colour at all wins: a mostly white or dark cover still gets the hue it has. Only a cover
        // with no saturated pixel (pure black/white/grey) keeps the Nexus2 violet.
        if (best < 0 || weight[best] <= 0f) return null
        val hue = sumH[best] / weight[best]
        val sat = (sumS[best] / weight[best]).coerceIn(0.50f, 0.80f)
        return android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, 0.86f))
    }

    /** The colour already worked out for [game] this run, without loading anything. */
    fun cached(game: GameInfo?): Int? = game?.let { cache[it.uri.toString()] }?.takeIf { it != None }

    private val prefetchScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.Main)

    /** Work the colour out in the background, not tied to any screen: leaving the game page (to
     *  play) must not cancel it. */
    fun prefetch(context: android.content.Context, game: GameInfo) {
        if (cache.containsKey(game.uri.toString())) return
        val app = context.applicationContext
        prefetchScope.launch { load(app, game) }
    }

    internal suspend fun load(context: android.content.Context, game: GameInfo): Int? {
        val key = game.uri.toString()
        cache[key]?.let { return it.takeIf { c -> c != None } }
        // The custom-cover lookup reads the covers folder: off the main thread.
        val data: Any = withContext(Dispatchers.IO) {
            runCatching { CustomCovers.fileFor(context, game) }.getOrNull() ?: game.coverUrl
        } ?: return null
        // Only an analysed cover is remembered. A cancelled or failed load (left the page, no network)
        // is NOT stored as "no colour": the next opening tries again. Storing it is what kept every
        // game violet, because opening a game cancels the page's load half-way.
        var analysed = false
        val result = try {
            val request = ImageRequest.Builder(context)
                .data(data)
                .size(48, 64)
                .allowHardware(false)
                .build()
            val drawable = (context.imageLoader.execute(request) as? SuccessResult)?.drawable
            // Not always a BitmapDrawable (animated or vector covers): draw it into a small bitmap then.
            val bitmap = (drawable as? BitmapDrawable)?.bitmap
                ?: drawable?.toBitmap(48, 64)
                ?: return null
            withContext(Dispatchers.Default) { fromBitmap(bitmap) }.also { analysed = true }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            null
        }
        if (analysed) cache[key] = result ?: None
        return result
    }
}

/** The running game's accent, or null while it loads / when the cover has no usable colour. */
@Composable
fun rememberGameAccent(game: GameInfo?): Color? {
    val context = LocalContext.current
    // Start from the cached colour, so a menu reopened for the same game never flashes violet.
    var accent by remember(game?.uri) { mutableStateOf(GameAccent.cached(game)?.let { Color(it) }) }
    LaunchedEffect(game?.uri) {
        // Owner's request: the genre's colour first (action red, adventure blue…); the cover's own
        // colour only for a game whose genre is not known.
        val genre = game?.let { g ->
            kotlinx.coroutines.withContext(Dispatchers.IO) { GameGenre.of(context.applicationContext, g.serial) }
        }
        accent = genre?.color
            ?: game?.let { GameAccent.load(context.applicationContext, it) }?.let { Color(it) }
    }
    return accent
}

/**
 * The theme's colours with the game's accent: primary and its container follow the game, the
 * surfaces get a light tint of it. Text colours stay the theme's own, so contrast does not depend
 * on the cover.
 */
fun ColorScheme.withGameAccent(accent: Color?): ColorScheme {
    if (accent == null) return this
    // Nexus2 (owner 19/12, Ajustes item 2): the text colour with the higher contrast on the accent. The old 0.45 cut chose
    // white on 7 of 11 genre colours at 2.3–3.2:1; the night ink passes 6:1 on every one.
    val ink = Color(0xFF050B1C)
    fun contrast(a: Color, b: Color): Float { val hi = maxOf(a.luminance(), b.luminance()); val lo = minOf(a.luminance(), b.luminance()); return (hi + 0.05f) / (lo + 0.05f) }
    val onAccent = if (contrast(accent, ink) >= contrast(accent, Color.White)) ink else Color.White
    return copy(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = lerp(surface, accent, 0.30f),
        onPrimaryContainer = onSurface,
        secondary = accent,
        surface = lerp(surface, accent, 0.06f),
        surfaceVariant = lerp(surfaceVariant, accent, 0.10f),
    )
}
