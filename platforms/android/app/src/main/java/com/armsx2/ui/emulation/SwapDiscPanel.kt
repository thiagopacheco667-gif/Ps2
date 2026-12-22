package com.armsx2.ui.emulation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.armsx2.GameInfo
import com.armsx2.i18n.str
import com.armsx2.runtime.MainActivityRuntime
import com.armsx2.ui.nexus.cena.CD
import com.armsx2.ui.nexus.cena.CenaArte
import com.armsx2.ui.nexus.cena.ESTANTE_X
import com.armsx2.ui.nexus.cena.Leitura
import com.armsx2.ui.nexus.cena.Letras
import com.armsx2.ui.nexus.cena.PASSO1
import com.armsx2.ui.nexus.cena.PASSO2
import com.armsx2.ui.nexus.cena.Pecas
import com.armsx2.ui.nexus.cena.Pena
import com.armsx2.ui.nexus.cena.Quadro
import com.armsx2.ui.nexus.cena.Troca
import com.armsx2.ui.nexus.cena.bandejaLista
import com.armsx2.ui.nexus.cena.estante
import com.armsx2.ui.nexus.cena.fechar
import com.armsx2.ui.nexus.cena.fundoTroca
import com.armsx2.ui.nexus.cena.hex
import com.armsx2.ui.nexus.cena.painelLista
import com.armsx2.ui.nexus.cena.quadro
import com.armsx2.ui.nexus.cena.tecla
import com.armsx2.ui.settings.controllerFocusable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sign

/** Nexus2: "Trocar disco" opens this list of the library instead of the system file picker. */
internal object SwapDiscPanel {
    val open = mutableStateOf(false)
    const val LAYER = "menu.discs"
}

/**
 * The library, to swap the disc or switch game from the in-game menu (owner, editor 22/12, "Painel e estante"): the
 * console's panel with the disc in the drive on the left, the games' loose discs on the right, and one key, "Colocar no
 * leitor", for the case in the middle. Swiping, tapping a case or the pad's left and right move the shelf.
 *
 * Another game is booted (launchGame stops the running one first). Putting a different game's disc under a running one
 * (NativeApp.changeDisc) leaves the running game reading the wrong disc — a black screen — so that swap is only done for
 * another disc of the SAME game ("Disc 1" / "Disc 2", see [isSiblingDisc]), where the running game keeps going, as
 * multi-disc games need; there a small "Iniciar" boots it as a new game instead. "Procurar arquivo" keeps the old picker,
 * for a disc that is not in the library.
 */
@Composable
internal fun SwapDiscList(onClose: () -> Unit, onResumeMenu: () -> Unit) {
    val context = LocalContext.current
    val games by produceState<List<GameInfo>?>(null) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                com.armsx2.data.library.GameLibraryRepository(context.applicationContext).loadCached().games
            }.getOrDefault(emptyList())
                .sortedBy { (it.titleSort.ifBlank { it.title }).lowercase() }
        }
    }
    val current = MainActivityRuntime.currentGame.value
    // The disc in the drive first, then the rest in order.
    val list = remember(games, current?.uri) { games?.let { all -> all.filter { it.uri == current?.uri } + all.filter { it.uri != current?.uri } } }
    SwapDiscShelf(list, current, onClose, onResumeMenu)
}

/** The screen itself. [parado] holds the picture still at one place of the shelf (pictures for the pull request). */
@Composable
internal fun SwapDiscShelf(list: List<GameInfo>?, current: GameInfo?, onClose: () -> Unit, onResumeMenu: () -> Unit, parado: Float? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val reduced = com.armsx2.ui.home.rememberReducedMotion()
    val density = LocalDensity.current.density
    val pecas = remember { Pecas(context, density * 0.92f) }
    val letras = remember { Letras(context) }
    // The shelf's place (between two cases while it moves), where it is going, and the turning disc.
    val sel = remember { mutableFloatStateOf(parado ?: 0f) }
    var alvo by remember { mutableIntStateOf(Math.round(parado ?: 0f)) }
    var arrasta by remember { mutableStateOf(false) }
    val giro = remember { mutableFloatStateOf(0f) }
    var press by remember { mutableStateOf(false) }
    val aperto by animateFloatAsState(if (press) 1f else 0f, tween(if (press) 120 else 280), label = "swap-key")
    // Bumped when a cover arrives, so the shelf draws again.
    var chegou by remember { mutableIntStateOf(0) }
    val ultimo = (list?.size ?: 0) - 1
    val noLeitor = current != null && list?.firstOrNull()?.uri == current.uri
    val jogo = list?.getOrNull(alvo)
    val atual = noLeitor && alvo == 0
    val irmao = jogo != null && isSiblingDisc(current, jogo)

    LaunchedEffect(Unit) { if (parado == null) pecas.prepara() }
    // The swap's scene still draws the shelf as it goes, and clears it itself.
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { if (Troca.cena.value == null) CenaArte.soltaEstante() } }
    LaunchedEffect(Unit) {
        if (parado != null) return@LaunchedEffect
        var last = 0L
        while (true) withFrameNanos { n ->
            val dt = if (last == 0L) 0f else ((n - last) / 1e6f).coerceAtMost(50f)
            last = n
            if (!reduced) giro.floatValue = (giro.floatValue + 40f * dt / 1000f) % 360f
            if (!arrasta && sel.floatValue != alvo.toFloat()) {
                val s = sel.floatValue + (alvo - sel.floatValue) * (1f - exp(-dt / 70f))
                sel.floatValue = if (reduced || abs(s - alvo) < 0.002f) alvo.toFloat() else s
            }
        }
    }
    // The discs around the middle, the nearest first; the discs of the drive and of the case in the middle.
    LaunchedEffect(list, alvo) {
        if (list == null) return@LaunchedEffect
        for (i in list.indices.filter { abs(it - alvo) <= 3 }.sortedBy { abs(it - alvo) }) if (CenaArte.soltoPronto(list[i]) == null) launch { CenaArte.solto(context, list[i]); chegou++ }
    }
    val disco by produceState(current?.let { CenaArte.discoPronto(it) }, current?.uri) { if (current != null) value = CenaArte.disco(context, current) }
    LaunchedEffect(jogo?.uri) {
        if (jogo == null || parado != null) return@LaunchedEffect
        delay(350)
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { CenaArte.disco(context, jogo).prepara() }
    }

    fun vai(i: Int, vel: Float = 0f) {
        val n = i.coerceIn(0, maxOf(0, ultimo))
        if (n != alvo) { alvo = n; com.armsx2.NexusSons.capas(vel) }
    }
    val noLeitorTxt = if (noLeitor) str("nexus.discs.inDrive") else ""
    // The scene of the chosen disc going into the drive plays over the game while the swap or the boot runs; it only
    // draws and sounds, it does not wait for either.
    fun coloca(reinicia: Boolean = false) {
        val g = jogo ?: return
        if (atual) { onClose(); onResumeMenu(); return }
        // A file:// URI has to reach the core as a plain path: toString() keeps the %20 of "Metal%20Slug..." and the core
        // then looks for a file with that literal name. nativePath() decodes it (content:// stays a URI).
        val path = com.armsx2.DiscIdentity.nativePath(g.uri)
        Troca.comeca(Troca.Cena(current, g, list.orEmpty(), alvo, noLeitorTxt), reduced)
        onClose(); onResumeMenu()
        if (irmao && !reinicia) MainActivityRuntime.swapDiscTo(path) else MainActivityRuntime.launchGame(path, g)
    }
    fun tecla() { com.armsx2.NexusSons.botaoDown(); coloca() }

    val titulo = str("action.swapDisc")
    val rotuloTecla = str(if (atual) "nexus.discs.back" else "nexus.discs.insert")
    val sobre = when {
        jogo == null -> ""
        atual -> str("nexus.discs.aboutHere")
        irmao -> str("nexus.discs.aboutSibling")
        current == null -> str("nexus.discs.aboutStart").replace("{title}", jogo.title)
        else -> str("nexus.discs.aboutOpen").replace("{title}", jogo.title)
    }
    val leitura = Leitura(str(if (current != null) "nexus.discs.inDrive" else "nexus.discs.swapping"), (current?.title ?: "PlayStation 2").uppercase())
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val q = Quadro(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        fun pena(c: android.graphics.Canvas) = Pena(c, letras)
        // Night, title, panel: still. Each layer apart, so the turning disc and the moving shelf redraw only themselves.
        Canvas(Modifier.fillMaxSize().graphicsLayer().clickable(remember { MutableInteractionSource() }, null) {}) {
            drawIntoCanvas { cv ->
                val p = pena(cv.nativeCanvas)
                p.fundoTroca(q, size.width, size.height)
                p.quadro(q) {
                    p.txt(titulo, if (q.emPe) 446f else 30f, 58f, 26f, letras.sairaL, hex(0xEAF2FF), ls = 0.6f)
                    p.fechar(860f, 48f)
                    if (!q.emPe) p.painelLista(pecas, leitura)
                }
            }
        }
        if (!q.emPe) Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            drawIntoCanvas { cv -> val p = pena(cv.nativeCanvas); p.quadro(q) { p.bandejaLista(pecas, disco, giro.floatValue) } }
        }
        if (list.isNullOrEmpty()) {
            val vazio = str(if (list == null) "nexus.discs.loading" else "nexus.discs.empty")
            Canvas(Modifier.fillMaxSize()) { drawIntoCanvas { cv -> val p = pena(cv.nativeCanvas); p.quadro(q) { p.txt(vazio, ESTANTE_X, 210f, 15f, letras.plexR, hex(0x9FB0D2), al = 1) } } }
        } else {
            Canvas(
                Modifier.fillMaxSize().graphicsLayer()
                    .pointerInput(list.size, q.s) {
                        // A finger on the shelf carries it; let go, it glides on with the swipe and rests on a case.
                        val vel = VelocityTracker(); var s0 = 0f; var dx = 0f; var vale = false
                        detectHorizontalDragGestures(
                            onDragStart = { o -> vale = (o.x - q.x) / q.s > 430f && (o.y - q.y) / q.s in 60f..300f; s0 = sel.floatValue; dx = 0f; vel.resetTracking(); arrasta = vale },
                            onDragCancel = { arrasta = false },
                            onDragEnd = {
                                if (vale) {
                                    val v = vel.calculateVelocity().x / q.s / 115f
                                    alvo = (sel.floatValue - (v * 0.18f).coerceIn(-9f, 9f)).roundToInt().coerceIn(0, ultimo)
                                    arrasta = false
                                }
                            },
                        ) { ch, d ->
                            if (!vale) return@detectHorizontalDragGestures
                            ch.consume(); vel.addPosition(ch.uptimeMillis, ch.position); dx += d
                            sel.floatValue = (s0 - dx / q.s / 115f).coerceIn(-0.25f, ultimo + 0.25f)
                            vai(sel.floatValue.roundToInt())
                        }
                    }
                    .pointerInput(list.size, q.s) {
                        // A tap on a case beside the middle one brings it there.
                        detectTapGestures { o ->
                            val x = (o.x - q.x) / q.s; val y = (o.y - q.y) / q.s
                            if (y in 60f..300f && x > 430f) {
                                val d = x - ESTANTE_X
                                if (abs(d) > CD / 2f) vai(alvo + sign(d).toInt() * (1 + ((abs(d) - PASSO1).coerceAtLeast(0f) / PASSO2).roundToInt()))
                            }
                        }
                    },
            ) {
                chegou
                drawIntoCanvas { cv -> val p = pena(cv.nativeCanvas); p.quadro(q) { p.estante(list.size, sel.floatValue, 1f, noLeitorTxt, parte = 1) { CenaArte.soltoPronto(list[it]) } } }
            }
            // The one in the middle turns, over the others.
            Canvas(Modifier.fillMaxSize().graphicsLayer()) {
                chegou
                drawIntoCanvas { cv -> val p = pena(cv.nativeCanvas); p.quadro(q) { p.estante(list.size, sel.floatValue, 1f, noLeitorTxt, giro.floatValue, parte = 2) { CenaArte.soltoPronto(list[it]) } } }
            }
            Canvas(Modifier.fillMaxSize().graphicsLayer()) {
                drawIntoCanvas { cv ->
                    val p = pena(cv.nativeCanvas)
                    p.quadro(q) {
                        p.txt(p.cabe(jogo?.title.orEmpty(), 19f, letras.plexSB, 420f), ESTANTE_X, 305f, 19f, letras.plexSB, hex(0xEAF2FF), al = 1)
                        p.tecla(ESTANTE_X - 116f, 320f, 232f, 46f, 0.9f, rotuloTecla, aperto)
                        p.txt(p.cabe(sobre, 13.5f, letras.plexR, 460f), ESTANTE_X, 391f, 13.5f, letras.plexR, hex(0x9FB0D2), al = 1)
                    }
                }
            }
            // What answers, over the drawing: the case in the middle for the pad (left and right turn the shelf), and the key.
            Toque(q, ESTANTE_X - CD / 2f, 90f, CD, CD, "discs.shelf", 200.dp, toca = false, onLeft = { vai(alvo - 1) }, onRight = { vai(alvo + 1) }) { tecla() }
            Box(
                Modifier.lugar(q, ESTANTE_X - 116f, 320f, 232f, 46f).semantics { contentDescription = rotuloTecla; role = Role.Button }
                    .pointerInput(jogo?.uri, atual) {
                        detectTapGestures(onPress = {
                            press = true; com.armsx2.NexusSons.botaoDown()
                            val solto = tryAwaitRelease(); press = false
                            if (solto) { com.armsx2.NexusSons.botaoUp(); scope.launch { delay(60); coloca() } }
                        })
                    },
            )
            if (irmao) Pilula(q, ESTANTE_X + 130f, 327f, 78f, str("nexus.discs.boot"), "discs.boot") { coloca(reinicia = true) }
        }
        val procura = { onClose(); MainActivityRuntime.promptSwapDisc() }
        Pilula(q, if (q.emPe) 446f else 28f, 350f, 128f, str("nexus.discs.browse"), "discs.browse", procura)
        Toque(q, 839f, 27f, 42f, 42f, "discs.close", 21.dp, rotulo = str("action.close")) { onClose() }
    }
}

/** A place of the drawing, in its own units. */
private fun Modifier.lugar(q: Quadro, x: Float, y: Float, w: Float, h: Float): Modifier = this
    .offset { IntOffset(q.px(x).roundToInt(), q.py(y).roundToInt()) }
    .layout { m, _ ->
        val p = m.measure(androidx.compose.ui.unit.Constraints.fixed((w * q.s).roundToInt(), (h * q.s).roundToInt()))
        layout(p.width, p.height) { p.place(0, 0) }
    }

/** An invisible button over the drawing, with the pad's ring. [toca] false leaves the finger to what is under it. */
@Composable
private fun Toque(
    q: Quadro, x: Float, y: Float, w: Float, h: Float, id: String, raio: Dp, toca: Boolean = true, rotulo: String? = null,
    onLeft: (() -> Unit)? = null, onRight: (() -> Unit)? = null, onClick: () -> Unit,
) {
    val m = Modifier.lugar(q, x, y, w, h).controllerFocusable(id, RoundedCornerShape(raio), onConfirm = onClick, onLeft = onLeft, onRight = onRight)
    Box(if (toca) m.clip(RoundedCornerShape(raio)).clickable(onClickLabel = rotulo, onClick = onClick) else m)
}

/** A quiet outlined button. */
@Composable
private fun Pilula(q: Quadro, x: Float, y: Float, w: Float, texto: String, id: String, onClick: () -> Unit) {
    val forma = RoundedCornerShape(50)
    Box(
        Modifier.lugar(q, x, y, w, 32f).controllerFocusable(id, forma, onConfirm = onClick).clip(forma)
            .background(Color.White.copy(alpha = 0.045f)).border(1.dp, Color(0xFF8CC0FF).copy(alpha = 0.22f), forma).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(texto, fontSize = with(LocalDensity.current) { (13f * q.s).toSp() }, lineHeight = androidx.compose.ui.unit.TextUnit.Unspecified, color = Color(0xFFC8DCFF),
            fontFamily = com.armsx2.ui.theme.NexusPlexCondensed, maxLines = 1, softWrap = false)
    }
}

/** [s] cut with "…" to fit [w]. */
private fun Pena.cabe(s: String, size: Float, face: android.graphics.Typeface, w: Float): String {
    if (largura(s, size, face) <= w) return s
    var n = s.length; while (n > 1 && largura(s.substring(0, n) + "…", size, face) > w) n--
    return s.substring(0, n).trimEnd() + "…"
}

/**
 * True when [other] is another disc of the game that is running ("Rogue Galaxy (Disc 1)" and
 * "Rogue Galaxy (Disc 2)"): the only case where swapping the disc under the running game makes
 * sense. Both titles must carry a disc marker and be the same once it is taken out, so a one-disc
 * game never counts and is started instead.
 */
private fun isSiblingDisc(current: GameInfo?, other: GameInfo): Boolean {
    if (current == null || current.uri == other.uri) return false
    val a = discBase(current.title) ?: return false
    val b = discBase(other.title) ?: return false
    return a == b
}

// Also the GameDB / Redump forms "[Disc1of2]", "Disc 1 of 2", "CD 2/3" (the old pattern needed a word
// break right after the number, so "Disc1of2" never matched and Xenosaga's discs were not siblings).
private val DiscMarker = Regex("""[\s\-–(\[]*\b(disc|disk|cd|dvd)\s*([0-9]+|[ivx]+)(\s*(of|/)\s*[0-9]+)?(?![a-z0-9])[)\]]?""", RegexOption.IGNORE_CASE)

/** The title without its disc marker, lower-cased and without punctuation; null if it has no marker. */
private fun discBase(title: String): String? {
    if (!DiscMarker.containsMatchIn(title)) return null
    return DiscMarker.replace(title, " ").lowercase()
        .replace(Regex("[^a-z0-9]+"), " ").trim().takeIf { it.isNotEmpty() }
}
