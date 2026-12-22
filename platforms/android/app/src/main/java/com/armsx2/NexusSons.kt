package com.armsx2

import android.os.SystemClock
import kotlin.random.Random

/**
 * Nexus2 (20/12): the interface sounds the owner approved in the editor ("Nexus 2: sons e som ambiente", 18/12:
 * estilo Vidro), with the phone-speaker fix he asked for on 19/12. Each sound fires where the editor fires it, with
 * the editor's pans, gains and pitches; the clips themselves are the editor's own Web Audio code rendered to files
 * (tools/nexus_sons). Approved then: Capas passando, Jogar e Continuar, Tampa do CD, Memory card, Estojo na Biblioteca,
 * Anos e ordem, Avisos, Salvar estado, Carregar estado, Captura de tela, Chaves em Ajustes, Ação não permitida. Turned
 * down, and not played: Jogo escolhido, CD girando, Menu dentro do jogo. The ambience ("Luz e poeira") is [NexusAmbient].
 * From the editor of 22/12 ("som, barra e disco", tools/nexus_sons/entrada_e_barra.py): the bar's "Mini mergulho", which
 * took the place of the old bubble and screen change, and "Mergulho" on entering a game, by the lid or by a swapped disc.
 */
object NexusSons {
    private val main = android.os.Handler(android.os.Looper.getMainLooper())
    private fun later(ms: Long, f: () -> Unit) { main.postDelayed(f, ms) }

    /** The editor's pan for bar item [i] of four. */
    internal fun barPan(i: Int): Float = ((i + 0.5f) / 4f * 2f - 1f) * 0.6f

    /** The editor's screen under the bar: 0 Início, 1 Biblioteca (the other tabs leave it as it was). */
    private var tela = 0

    /** The bar is on screen with tab [i] chosen, without a flight (first shown, or reduce motion). */
    fun barAt(i: Int) { if (i <= 1) { tela = i; NexusAmbient.screen(bib = i == 1) } }

    /** Mini mergulho: the bubble leaves tab [from] and lands on [to] (its pans and the landing are in the clip). When the
     *  Início and the Biblioteca swap, the ambience changes chord. */
    fun bolha(from: Int, to: Int) {
        if (from == to || from !in 0..3 || to !in 0..3) return
        MenuSfx.vidro("nav_$from$to")
        if (to <= 1 && to != tela) {
            tela = to
            NexusAmbient.screen(bib = to == 1)
        }
    }

    /** When the sound of entering a game was last taken care of. */
    private var entrada = -ENTRADA_VALE
    private const val ENTRADA_VALE = 6_000L

    /** Entrar no jogo, "Mergulho": from the tap on Continuar; it swells and hits 430 ms later, as the lid latches. */
    fun entrar() { entrada = SystemClock.uptimeMillis(); MenuSfx.vidro("entrar") }

    /** The scene on screen plays [entrar] itself, at its own moment. */
    fun entradaNaCena() { entrada = SystemClock.uptimeMillis() }

    /** A game starts, from anywhere: the same sound, unless the lid or the disc has just played it. */
    fun jogoAbre() { if (SystemClock.uptimeMillis() - entrada > ENTRADA_VALE) entrar() }

    /** Trocar disco: the old disc lets go; the new one seats. */
    fun discoSolta() { MenuSfx.vidro("disco_solta") }
    fun discoEncaixa() { MenuSfx.vidro("disco_encaixa", gain = 0.8f) }
    fun trava(gain: Float = 0.9f) { MenuSfx.vidro("trava", gain = gain) }

    private var lastCapa = 0L

    /** Capas passando: a cover passes the centre. [vel] is the editor's speed (covers per frame at 60 Hz): the pan
     *  follows the swipe, a fast one is louder and a little higher, and the bell's pitch varies as the editor's. */
    fun capas(vel: Float) {
        val now = SystemClock.uptimeMillis()
        if (now - lastCapa <= 34) return
        lastCapa = now
        val sp = minOf(1f, kotlin.math.abs(vel) / 6f)
        val pan = (-vel / 12f).coerceIn(-0.5f, 0.5f)
        MenuSfx.vidro("capas", gain = 0.55f + 0.45f * sp, pan = pan, rate = (1f + sp * 0.06f) * vary())
    }

    /** The editor picks each tick's bell between 2350 and 2480 Hz; the clip was rendered inside that range. */
    private fun vary() = Random.nextFloat() * (2480f - 2350f) / 2415f + 2350f / 2415f

    /** Jogar e Continuar: pressed, and 110 ms after the finger lifts. */
    fun botaoDown() { MenuSfx.vidro("botao_down") }
    fun botaoUp() { later(110) { MenuSfx.vidro("botao_up") } }

    /** Tampa do CD: opening, or on its way down. */
    fun tampa(open: Boolean) { MenuSfx.vidro(if (open) "tampa_abre" else "tampa_vai", pan = 0f) }

    /**
     * The lid reaching the tray, called every frame of its spring with the angle and speed before and after
     * (degrees, degrees a second): the latch as it comes under 0.7°, about 430 ms after it starts down (22/12: it
     * waited for the lid to go from 0.4° to nothing in one frame, which this spring never does, so it never sounded);
     * the little bounce after it, a tick at .3.
     */
    fun lidFrame(prevAngle: Float, prevSpeed: Float, angle: Float) {
        if (travou(prevAngle, angle)) trava()
        else if (prevAngle > 0.05f && angle <= 0.001f && kotlin.math.abs(prevSpeed) > 3f) MenuSfx.vidro("quique", gain = 0.3f)
    }

    internal fun travou(prevAngle: Float, angle: Float) = prevAngle > 0.7f && angle <= 0.7f

    /** Memory card: the card leaves the slot, the notice at 220 ms and the card seating at one second. */
    fun memoryCard() {
        MenuSfx.vidro("mc_sai")
        later(220) { aviso() }
        later(1000) { MenuSfx.vidro("mc_entra") }
    }

    /** Estojo na Biblioteca, panned a little at random as in the editor. */
    fun estojo() { MenuSfx.vidro("estojo", pan = Random.nextFloat() * 0.4f - 0.2f) }

    /** Anos (a year on the tray) and ordem (the sort key): the same tick, lower. */
    fun anos() { MenuSfx.vidro("anos", rate = vary()) }
    fun ordem() { MenuSfx.vidro("ordem", rate = vary()) }

    fun aviso() { MenuSfx.vidro("aviso") }
    fun salvar() { MenuSfx.vidro("salvar") }
    fun carregar() { MenuSfx.vidro("carregar") }
    fun captura() { MenuSfx.vidro("captura") }
    fun chave(on: Boolean) { MenuSfx.vidro(if (on) "chave_on" else "chave_off") }
    fun nao() { MenuSfx.vidro("nao") }

    /** Ajustes' "Ouvir": every approved sound once, in the editor's order. */
    suspend fun preview() {
        val steps: List<Pair<Long, () -> Unit>> = listOf(
            1400L to { bolha(0, 2) },
            900L to { listOf(0L, 90L, 170L, 240L, 300L, 360L).forEachIndexed { i, x -> later(x) { MenuSfx.vidro("capas", gain = 1f - i * 0.08f, pan = 0.3f - i * 0.12f, rate = vary()) } } },
            800L to { botaoDown(); later(130) { MenuSfx.vidro("botao_up") } },
            1400L to { tampa(false); later(330) { MenuSfx.vidro("trava") }; later(1100) { tampa(true) } },
            2600L to { MenuSfx.vidro("entrar") },
            1300L to { memoryCard() }, 600L to { estojo() },
            700L to { anos(); later(140) { anos() }; later(280) { anos() } },
            900L to { aviso() }, 1000L to { salvar() }, 1000L to { carregar() }, 800L to { captura() },
            500L to { chave(true) }, 700L to { chave(false) }, 900L to { nao() },
        )
        for ((wait, f) in steps) { f(); kotlinx.coroutines.delay(wait) }
    }
}
