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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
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
import com.armsx2.ui.nexus.cena.CICLO
import com.armsx2.ui.nexus.cena.CenaArte
import com.armsx2.ui.nexus.cena.Ficha
import com.armsx2.ui.nexus.cena.KH
import com.armsx2.ui.nexus.cena.KW
import com.armsx2.ui.nexus.cena.KX
import com.armsx2.ui.nexus.cena.KY
import com.armsx2.ui.nexus.cena.LUZ_X0
import com.armsx2.ui.nexus.cena.LUZ_X1
import com.armsx2.ui.nexus.cena.LUZ_Y
import com.armsx2.ui.nexus.cena.Letras
import com.armsx2.ui.nexus.cena.LuzCapa
import com.armsx2.ui.nexus.cena.PASSO
import com.armsx2.ui.nexus.cena.PROCURA_W
import com.armsx2.ui.nexus.cena.Pecas
import com.armsx2.ui.nexus.cena.Pena
import com.armsx2.ui.nexus.cena.Quadro
import com.armsx2.ui.nexus.cena.RX
import com.armsx2.ui.nexus.cena.Troca
import com.armsx2.ui.nexus.cena.bandejaCd
import com.armsx2.ui.nexus.cena.cabe
import com.armsx2.ui.nexus.cena.cabecalho
import com.armsx2.ui.nexus.cena.cl
import com.armsx2.ui.nexus.cena.discosEmVista
import com.armsx2.ui.nexus.cena.fichaTroca
import com.armsx2.ui.nexus.cena.fundoTroca
import com.armsx2.ui.nexus.cena.hex
import com.armsx2.ui.nexus.cena.letraDe
import com.armsx2.ui.nexus.cena.lugarCd
import com.armsx2.ui.nexus.cena.luzVitrine
import com.armsx2.ui.nexus.cena.marcasDaLuz
import com.armsx2.ui.nexus.cena.noPainel
import com.armsx2.ui.nexus.cena.painelTroca
import com.armsx2.ui.nexus.cena.preparaCds
import com.armsx2.ui.nexus.cena.procuraX
import com.armsx2.ui.nexus.cena.procuraY
import com.armsx2.ui.nexus.cena.quadro
import com.armsx2.ui.nexus.cena.teclaTroca
import com.armsx2.ui.nexus.cena.vitrineDiscos
import com.armsx2.ui.nexus.cena.vitrineFrente
import com.armsx2.ui.nexus.cena.vitrineFundo
import com.armsx2.ui.settings.controllerFocusable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** Nexus2: "Trocar disco" opens this list of the library instead of the system file picker. */
internal object SwapDiscPanel {
    val open = mutableStateOf(false)
    const val LAYER = "menu.discs"
}

/**
 * The library, to swap the disc or switch game from the in-game menu (owner, editor 23/12, "Vitrine de vidro"): the other
 * games' discs stand in a glass box, the chosen one in front, beside the drive's panel with its cover, name and one key,
 * "Colocar no leitor". A short swipe moves one disc and it holds at each one (owner: "o deslizar tá muito sensível"); a
 * finger along the light under the box goes far, showing the first letter. A tap on the one in front puts it in the drive.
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
    // The disc in the drive is on the panel, not in the box (unless it is all there is).
    val list = remember(games, current?.uri) { games?.let { all -> all.filter { it.uri != current?.uri }.ifEmpty { all } } }
    SwapDiscShelf(list, current, onClose, onResumeMenu)
}

/** The screen itself. [parado] holds the picture still at one place of the row (pictures for the pull request). */
@Composable
internal fun SwapDiscShelf(list: List<GameInfo>?, current: GameInfo?, onClose: () -> Unit, onResumeMenu: () -> Unit, parado: Float? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val reduced = com.armsx2.ui.home.rememberReducedMotion()
    val density = LocalDensity.current.density
    val pecas = remember { Pecas(context, density) }
    val letras = remember { Letras(context) }
    // The row's place (between two discs while it moves), where it is going, and the sway of the light on the chosen one.
    val sel = remember { mutableFloatStateOf(parado ?: 0f) }
    var alvo by remember { mutableIntStateOf(Math.round(parado ?: 0f)) }
    var arrasta by remember { mutableStateOf(false) }
    var veloz by remember { mutableFloatStateOf(0f) }
    val giro = remember { mutableFloatStateOf(0f) }
    var press by remember { mutableStateOf(false) }
    val aperto by animateFloatAsState(if (press) 1f else 0f, tween(if (press) 120 else 280), label = "swap-key")
    // Bumped when a cover arrives, so the shelf draws again.
    var chegou by remember { mutableIntStateOf(0) }
    val n = list?.size ?: 0
    // From [CICLO] games on the row goes round: its place keeps counting and falls on a game by the remainder.
    val ciclo = n >= CICLO
    fun em(i: Int): GameInfo? = if (ciclo) list!![Math.floorMod(i, n)] else list?.getOrNull(i)
    var procura by remember { mutableStateOf(false) }
    val busca by animateFloatAsState(if (procura) 1f else 0f, tween(140), label = "swap-letter")
    val marcas = remember(list) { marcasDaLuz(list.orEmpty().map { it.titleSort.ifBlank { it.title } }) }
    val jogo = em(alvo)
    val atual = current != null && jogo?.uri == current.uri
    val irmao = jogo != null && isSiblingDisc(current, jogo)

    // Another disc of the running game is what is wanted: it comes chosen.
    LaunchedEffect(list) {
        val i = list?.indexOfFirst { isSiblingDisc(current, it) } ?: -1
        if (parado == null && i > 0) { alvo = i; sel.floatValue = i.toFloat() }
    }
    LaunchedEffect(Unit) { if (parado == null) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { preparaCds(); pecas.prepara() } }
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
                // A firm spring that never goes past (the Home row's own), carrying the finger's speed.
                val passos = maxOf(1, kotlin.math.ceil(dt / 8f).toInt()); val h = dt / 1000f / passos; var x = sel.floatValue
                repeat(passos) { veloz += (170f * (alvo - x) - 26.08f * veloz) * h; x += veloz * h }
                if (reduced || abs(x - alvo) < 0.0008f && abs(veloz) < 0.01f) { x = alvo.toFloat(); veloz = 0f }
                sel.floatValue = x
            }
        }
    }
    // The discs in sight, the nearest first, and the light of their covers.
    LaunchedEffect(list, alvo) {
        if (list == null) return@LaunchedEffect
        if (abs(sel.floatValue - alvo) > 2f && parado == null) delay(90) // going far: only where it stops
        for (g in (listOf(0, 1, -1, 2, 3, 4).mapNotNull { em(alvo + it) }).distinct()) if (CenaArte.soltoPronto(g) == null) launch { CenaArte.solto(context, g); chegou++ }
        for (g in (listOf(0, 1, -1).mapNotNull { em(alvo + it) }).distinct()) if (CenaArte.luzPronta(g) == null) launch { CenaArte.luz(context, g); chegou++ }
    }
    val disco by produceState(current?.let { CenaArte.discoPronto(it) }, current?.uri) { if (current != null) value = CenaArte.disco(context, current) }
    LaunchedEffect(jogo?.uri) {
        if (jogo == null || parado != null) return@LaunchedEffect
        delay(350)
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { CenaArte.disco(context, jogo).prepara() }
    }

    fun vai(i: Int, vel: Float = 0f) {
        val v = if (ciclo) i else i.coerceIn(0, maxOf(0, n - 1))
        if (v != alvo) { alvo = v; com.armsx2.NexusSons.capas(vel) }
    }
    val titulo = str("action.swapDisc"); val procurar = str("nexus.discs.browse")
    val rotuloTecla = str(if (atual) "nexus.discs.back" else "nexus.discs.insert")
    // What the panel says of the chosen game, as the Library's: the name, year and genre, the region.
    val familia = remember(jogo?.serial) { com.armsx2.ui.nexus.GameGenre.of(context, jogo?.serial) }
    val ano = remember(jogo?.serial) { com.armsx2.ui.nexus.GameGenre.yearOf(context, jogo?.serial) }
    val ficha = Ficha(
        (jogo?.title ?: "").uppercase(), listOfNotNull(ano?.toString(), familia?.let { str(it.labelKey) }).joinToString(" · "),
        familia?.color?.toArgb() ?: hex(0x8CC0FF), jogo?.region?.let { com.armsx2.ui.home.regionCode(it) }.orEmpty(),
    )
    // The scene of the chosen disc going into the drive plays over the game while the swap or the boot runs; it only
    // draws and sounds, it does not wait for either.
    fun coloca(reinicia: Boolean = false) {
        val g = jogo ?: return
        if (atual) { onClose(); onResumeMenu(); return }
        // A file:// URI has to reach the core as a plain path: toString() keeps the %20 of "Metal%20Slug..." and the core
        // then looks for a file with that literal name. nativePath() decodes it (content:// stays a URI).
        val path = com.armsx2.DiscIdentity.nativePath(g.uri)
        Troca.comeca(Troca.Cena(current, g, list.orEmpty(), alvo, giro.floatValue, ficha, titulo, procurar), reduced)
        onClose(); onResumeMenu()
        if (irmao && !reinicia) MainActivityRuntime.swapDiscTo(path) else MainActivityRuntime.launchGame(path, g)
    }
    // The scene goes on from the row at rest: a tap while it still rolls waits for it to stop.
    fun quandoParar(reinicia: Boolean = false) { scope.launch { while (parado == null && abs(sel.floatValue - alvo) > 0.01f) withFrameNanos { }; coloca(reinicia) } }
    fun tecla() { com.armsx2.NexusSons.botaoDown(); quandoParar() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val q = Quadro(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        fun pena(c: android.graphics.Canvas) = Pena(c, letras)
        val luzDe = { i: Int -> em(i)?.let { CenaArte.luzPronta(it) } }
        // The night with the covers' mist, the title and the panel. Each layer apart, so only what changes is drawn again.
        Canvas(Modifier.fillMaxSize().graphicsLayer().clickable(remember { MutableInteractionSource() }, null) {}) {
            chegou
            drawIntoCanvas { cv ->
                val p = pena(cv.nativeCanvas)
                p.fundoTroca(q, size.width, size.height); p.luzVitrine(q, size.width, size.height, sel.floatValue, 1f, if (n > 0) 1f else 0f, luzDe)
            }
        }
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            drawIntoCanvas { cv ->
                val p = pena(cv.nativeCanvas)
                p.quadro(q) { p.cabecalho(q, titulo); p.noPainel(q) { p.painelTroca(pecas); p.bandejaCd(pecas, disco, current != null, 0f) } }
            }
        }
        if (list.isNullOrEmpty()) {
            val vazio = str(if (list == null) "nexus.discs.loading" else "nexus.discs.empty")
            Canvas(Modifier.fillMaxSize()) { drawIntoCanvas { cv -> val p = pena(cv.nativeCanvas); p.quadro(q) { p.txt(p.cabe(vazio, 15f, letras.plexR, 480f), 290f, 220f + q.sobe, 15f, letras.plexR, hex(0x9FB0D2), al = 1) } } }
        } else {
            fun caixa(cv: android.graphics.Canvas, f: Pena.() -> Unit) { val p = pena(cv); p.quadro(q) { p.c.translate(0f, q.sobe); p.f() } }
            fun arteDe(i: Int) = CenaArte.soltoPronto(list[i])
            fun toca(o: Offset) {
                val x = (o.x - q.x) / q.s; val y = (o.y - q.y) / q.s - q.sobe
                val k = discosEmVista(n, sel.floatValue).map { it.second }.filter { it > -0.4f }.sortedBy { abs(it) }
                    .firstOrNull { val l = lugarCd(it); l.alfa > 0.3f && kotlin.math.hypot(x - l.x, y - l.y) < l.d / 2f + 4f } ?: return
                val i = (sel.floatValue + k).roundToInt()
                if (i == alvo) tecla() else vai(i)
            }
            Canvas(
                Modifier.fillMaxSize().graphicsLayer()
                    .pointerInput(n, q.s) {
                        // The row follows the finger and holds a little at each disc. Let go after a short swipe, however fast, it
                        // moves one place; a long drag stops at the disc it is on.
                        val vel = VelocityTracker(); var s0 = 0f; var dx = 0f; var vale = false
                        detectHorizontalDragGestures(
                            onDragStart = { o -> vale = (o.y - q.y) / q.s - q.sobe in 70f..LUZ_Y && (q.emPe || (o.x - q.x) / q.s < 540f); s0 = alvo.toFloat(); dx = 0f; vel.resetTracking(); arrasta = vale; if (vale) veloz = 0f },
                            onDragCancel = { if (vale) { arrasta = false; vale = false } },
                            onDragEnd = { if (vale) { vai(soltaEm(s0, -dx / q.s / PASSO, -vel.calculateVelocity().x / q.s / PASSO)); arrasta = false; vale = false } },
                        ) { ch, d ->
                            if (!vale) return@detectHorizontalDragGestures
                            ch.consume(); vel.addPosition(ch.uptimeMillis, ch.position); dx += d
                            val v = prende(s0 - dx / q.s / PASSO)
                            sel.floatValue = if (ciclo) v else v.coerceIn(-0.3f, n - 1 + 0.3f)
                            vai(sel.floatValue.roundToInt())
                        }
                    }
                    .pointerInput(list, jogo?.uri, current?.uri, q.s) { detectTapGestures { toca(it) } },
            ) {
                chegou
                drawIntoCanvas { cv ->
                    caixa(cv.nativeCanvas) {
                        val b = kotlin.math.floor(sel.floatValue).toInt(); val t = (sel.floatValue - b).let { it * it * (3f - 2f * it) }
                        vitrineFundo(pecas, LuzCapa.cor(luzDe(b), luzDe(b + 1), t)); vitrineDiscos(n, sel.floatValue, parte = 1) { arteDe(it) }
                    }
                }
            }
            // The light sways on the chosen one, over the others.
            Canvas(Modifier.fillMaxSize().graphicsLayer()) { chegou; drawIntoCanvas { cv -> caixa(cv.nativeCanvas) { vitrineDiscos(n, sel.floatValue, giro.floatValue, parte = 2) { arteDe(it) } } } }
            Canvas(Modifier.fillMaxSize().graphicsLayer()) {
                drawIntoCanvas { cv -> caixa(cv.nativeCanvas) { vitrineFrente(pecas, n, sel.floatValue, marcas, busca, if (busca > 0f) letraDe(em(sel.floatValue.roundToInt())?.let { it.titleSort.ifBlank { it.title } }.orEmpty()) else "") } }
            }
            // The cover and the words change while the row passes between two discs.
            val capa by produceState(jogo?.let { CenaArte.capaPronta(it) }, jogo?.uri) { value = jogo?.let { CenaArte.capaPronta(it) }; if (jogo != null && value == null) value = CenaArte.capa(context, jogo) }
            Canvas(Modifier.fillMaxSize().graphicsLayer()) {
                val v = cl((1f - 2f * abs(sel.floatValue - alvo) - 0.15f) / 0.5f).let { it * it * (3f - 2f * it) }
                drawIntoCanvas { cv -> val p = pena(cv.nativeCanvas); p.quadro(q) { p.noPainel(q) { p.fichaTroca(ficha, capa, v) } } }
            }
            Canvas(Modifier.fillMaxSize().graphicsLayer()) {
                drawIntoCanvas { cv -> val p = pena(cv.nativeCanvas); p.quadro(q) { p.noPainel(q) { p.teclaTroca(rotuloTecla, aperto) } } }
            }
            // What answers, over the drawing: the chosen disc for the pad (left and right move the row), the light, and the key.
            Toque(q, RX - CD / 2f, lugarCd(0f).y - CD / 2f + q.sobe, CD, CD, "discs.shelf", 200.dp, toca = false, onLeft = { vai(alvo - 1) }, onRight = { vai(alvo + 1) }) { tecla() }
            Box(
                Modifier.lugar(q, LUZ_X0 - 40f, LUZ_Y - 1f + q.sobe, LUZ_X1 - LUZ_X0 + 80f, 56f).pointerInput(n, q.s) {
                    // Along the light: the whole library in one pass of the finger, from the game it is at.
                    var s0 = 0; var dx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { s0 = alvo; dx = 0f; procura = true }, onDragCancel = { procura = false }, onDragEnd = { procura = false },
                    ) { ch, d ->
                        ch.consume(); dx += d
                        val volta = if (ciclo) Math.floorDiv(s0, n) * n else 0
                        vai(volta + (s0 - volta + dx / q.s / passoDaLuz(n)).roundToInt().coerceIn(0, n - 1))
                    }
                },
            )
            Box(
                Modifier.lugar(q, q.painelX(KX), q.painelY(KY - 4f), KW * q.pk, (KH + 8f) * q.pk).semantics { contentDescription = rotuloTecla; role = Role.Button }
                    .pointerInput(jogo?.uri, atual) {
                        detectTapGestures(onPress = {
                            press = true; com.armsx2.NexusSons.botaoDown()
                            val solto = tryAwaitRelease(); press = false
                            if (solto) { com.armsx2.NexusSons.botaoUp(); quandoParar() }
                        })
                    },
            )
            if (irmao) Pilula(q, q.procuraX() + (if (q.emPe) PROCURA_W - 78f else -90f), q.procuraY() + (if (q.emPe) 48f else 0f), 78f, str("nexus.discs.boot"), "discs.boot") { quandoParar(reinicia = true) }
        }
        Pilula(q, q.procuraX(), q.procuraY(), PROCURA_W, procurar, "discs.browse") { onClose(); MainActivityRuntime.promptSwapDisc() }
        Toque(q, q.fim - 21f, 15f, 42f, 42f, "discs.close", 21.dp, rotulo = str("action.close")) { onClose() }
    }
}

/** The row under the finger: it holds near each disc and passes quicker between two. */
internal fun prende(v: Float): Float { val f = kotlin.math.floor(v); val t = v - f; return f + 0.35f * t + 0.65f * t * t * (3f - 2f * t) }

/** Where the row stops, let go [andou] places from [s0] at [vel] places a second: a short swipe is one place, never more. */
internal fun soltaEm(s0: Float, andou: Float, vel: Float): Int {
    val c = s0.roundToInt(); val n = (s0 + andou).roundToInt()
    return if (n != c || abs(andou) <= 0.16f && abs(vel) <= 1.2f) n else c + (if ((if (abs(vel) > 1.2f) vel else andou) > 0f) 1 else -1)
}

/** How far a finger goes along the light for one game more: the whole library fits in one pass, few games stay apart. */
internal fun passoDaLuz(n: Int) = (420f / maxOf(1, n - 1)).coerceIn(1.5f, 84f)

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
