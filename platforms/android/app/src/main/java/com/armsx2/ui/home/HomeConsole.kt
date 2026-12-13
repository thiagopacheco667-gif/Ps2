package com.armsx2.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.armsx2.GameInfo
import com.armsx2.PlayTime
import com.armsx2.R
import com.armsx2.i18n.str
import com.armsx2.navigation.AppRoute
import com.armsx2.navigation.MainTab
import com.armsx2.navigation.UiNavigator
import com.armsx2.runtime.MainActivityRuntime
import com.armsx2.ui.common.GameCoverArt
import com.armsx2.ui.common.padFocusRing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/*
 * The Home's "Estante + Console" (owner's approval in editor XyVsJeS9Q2GgoRSsQJvzpV, 13/12, after the two
 * designers' review of the whole screen): a shelf of PS2 cases under a lamp on the top half, the front of a
 * console on the bottom half. The case in the middle of the shelf is "the inserted game": the backdrop, the
 * disc, the name and the button all show it. All sizes are the editor's (443 dp wide phone) times k.
 */

private val Ink = Color(0xFFEAF2FF)
private val Blue = Color(0xFF8CC0FF)
private val Grey = Color(0xFFA9BBDA)
private val Dim = Color(0xFF7686A6)

/** "SUA ESTANTE · 9 jogos · 14 h jogadas" in a glass plaque, with five tiny cases at the right. Real data. */
@Composable
internal fun ShelfPlaque(games: List<GameInfo>, k: Float, modifier: Modifier = Modifier) {
    PlayTime.revision.value
    val totalSeconds = remember(games, PlayTime.revision.value) {
        games.mapNotNull { it.serial }.distinct().sumOf { PlayTime.playedSeconds(it) }
    }
    val shape = RoundedCornerShape(20.dp * k)
    Row(
        modifier.fillMaxWidth().padding(horizontal = 20.dp * k).height(88.dp * k).clip(shape)
            .background(Brush.verticalGradient(listOf(Blue.copy(alpha = 0.10f), Color(0xFF0C1730).copy(alpha = 0.55f))))
            .border(1.dp, Blue.copy(alpha = 0.16f), shape)
            .padding(horizontal = 18.dp * k),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(str("nexus.home.shelf").uppercase(), fontSize = (10 * k).sp, letterSpacing = (2.2 * k).sp, fontWeight = FontWeight.Medium, color = Color(0xFF7FB3FF), maxLines = 1)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(str("nexus.home.library.count").replace("{n}", games.size.toString()), fontSize = (24 * k).sp, fontWeight = FontWeight.Light, letterSpacing = (1 * k).sp, color = Ink, maxLines = 1)
                if (totalSeconds > 0) Text(
                    "  ·  " + str("nexus.home.played").replace("{time}", PlayTime.formatPlayed(totalSeconds)),
                    fontSize = (14 * k).sp, color = Dim, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 3.dp * k),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp * k)) {
            for (g in games.take(5)) {
                Box(Modifier.width(20.dp * k).height(28.dp * k).shadow(3.dp, RoundedCornerShape(2.dp)).clip(RoundedCornerShape(2.dp))) {
                    GameCoverArt(g, Modifier.fillMaxSize(), whole = false)
                }
            }
        }
    }
}

/**
 * The shelf lamp, "clean light" (owner's choice in editor v22, 13/12, after the two designers' review: no dust, no
 * smoke). A soft beam that narrows to the fixture and fades out before reaching the floor, a faint blue halo behind
 * the centre case, a pool of light on the glass floor. It breathes slowly (0.90 ↔ 1 over 9 s) and gives a short pulse
 * when the shelf settles on a new game ([pulseKey] changes; 450 ms later the source brightens 0.55 → 0.70 in 200 ms
 * and eases back in 900 ms, the pool widens 360 → 385). The beam is blurred ONCE into a bitmap (no live blur: a
 * blurred layer with a changing alpha made the source flicker on the device); only its alpha changes per frame.
 * Sizes are the editor's (443 wide) × k; [beamTo] is the bottom of the centre case in this box.
 */
@Composable
internal fun ShelfLamp(k: Float, beamTo: Dp, modifier: Modifier = Modifier, pulseKey: Any? = null, coverH: Dp = 274.dp) {
    val time = androidx.compose.animation.core.rememberInfiniteTransition(label = "lamp")
    val breath = time.animateFloat(0.90f, 1f, androidx.compose.animation.core.infiniteRepeatable(tween(4500, easing = androidx.compose.animation.core.FastOutSlowInEasing), androidx.compose.animation.core.RepeatMode.Reverse), label = "breath")
    val pulse = remember { Animatable(0f) }
    LaunchedEffect(pulseKey) {
        if (pulseKey == null) return@LaunchedEffect
        delay(450)
        pulse.animateTo(1f, tween(200, easing = androidx.compose.animation.core.FastOutSlowInEasing))
        pulse.animateTo(0f, tween(900, easing = androidx.compose.animation.core.LinearOutSlowInEasing))
    }
    Box(modifier.drawWithCache {
        val cx = size.width / 2f
        val src = 6.dp.toPx() * k
        val bottom = beamTo.toPx().coerceAtMost(size.height)
        val u = k * density
        // The beam, drawn and blurred once in software (BlurMaskFilter softens its edges; the gradient fades it out
        // at 85 % of the height).
        val beamBmp = run {
            val w = size.width.toInt().coerceAtLeast(1); val h = size.height.toInt().coerceAtLeast(1)
            val b = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(b)
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            fun argb(a: Float, r: Int, g: Int, bl: Int) = android.graphics.Color.argb((a * 255).toInt(), r, g, bl)
            p.shader = android.graphics.LinearGradient(0f, src, 0f, bottom,
                intArrayOf(argb(0.22f, 214, 232, 255), argb(0.08f, 140, 192, 255), argb(0f, 140, 192, 255)),
                floatArrayOf(0f, 0.55f, 0.85f), android.graphics.Shader.TileMode.CLAMP)
            p.maskFilter = android.graphics.BlurMaskFilter((16f * u).coerceAtLeast(1f), android.graphics.BlurMaskFilter.Blur.NORMAL)
            val path = android.graphics.Path().apply {
                moveTo(cx - 30f * u, src); lineTo(cx + 30f * u, src); lineTo(cx + 150f * u, bottom); lineTo(cx - 150f * u, bottom); close()
            }
            c.drawPath(path, p)
            b.asImageBitmap()
        }
        val haloY = bottom - coverH.toPx() / 2f
        val haloR = 130f * u
        val fw = 84.dp.toPx() * k
        onDrawBehind {
            val pe = pulse.value.let { it * it * (3f - 2f * it) }
            val br = breath.value
            drawImage(beamBmp, alpha = br)
            // Halo behind the centre case (the cases are drawn over it).
            withTransform({ scale(1f, 300f / 260f, pivot = Offset(cx, haloY)) }) {
                drawCircle(Brush.radialGradient(listOf(Color(0xFF7FB3FF).copy(alpha = 0.07f * br), Color.Transparent), center = Offset(cx, haloY), radius = haloR), haloR, Offset(cx, haloY))
            }
            // Source glow, with the pulse.
            val sr = 50f * u
            drawCircle(Brush.radialGradient(listOf(Color(0xFFE6F1FF).copy(alpha = (0.55f + 0.15f * pe) * br), Color.Transparent), center = Offset(cx, src), radius = sr), sr, Offset(cx, src))
            // Pool of light on the glass floor, widening a little with the pulse.
            val pw = (360f + 25f * pe) * u; val ph = 80f * u
            withTransform({ scale(1f, ph / pw, pivot = Offset(cx, bottom)) }) {
                drawCircle(Brush.radialGradient(listOf(Color(0xFFB4D4FF).copy(alpha = 0.22f * (0.85f + 0.15f * pe)), Color.Transparent), center = Offset(cx, bottom), radius = pw / 2f), pw / 2f, Offset(cx, bottom))
            }
            // The fixture: a slim dark housing with a faint lens line.
            drawRoundRect(Color(0xFF0F1D3D), Offset(cx - fw / 2f, 0f), Size(fw, 7.dp.toPx() * k), CornerRadius(7.dp.toPx() * k))
            drawRoundRect(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFFEAF2FF).copy(alpha = 0.35f), Color.Transparent), startX = cx - fw / 2f, endX = cx + fw / 2f),
                Offset(cx - fw / 2f + 14.dp.toPx() * k, 5.5f.dp.toPx() * k), Size(fw - 28.dp.toPx() * k, 1.5f.dp.toPx() * k), CornerRadius(1.dp.toPx()))
        }
    })
}

/** The console front: disc + memory card bay on the left; clock visor, the game, and the action on the right. */
@Composable
internal fun ConsoleSlab(
    game: GameInfo?, isLast: Boolean, forceEn: Boolean, k: Float, focus: Modifier,
    onPlay: (GameInfo) -> Unit, library: List<GameInfo> = emptyList(), modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(22.dp * k)
    val running = game != null && MainActivityRuntime.currentGame.value?.uri == game.uri &&
        (MainActivityRuntime.eState.value == com.armsx2.EmuState.RUNNING || MainActivityRuntime.eState.value == com.armsx2.EmuState.PAUSED)
    PlayTime.revision.value
    Box(
        modifier.fillMaxWidth().padding(horizontal = 20.dp * k)
            .shadow(18.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .background(Color(0xFF0C1730).copy(alpha = 0.92f))
            .border(1.dp, Blue.copy(alpha = 0.18f), shape)
            .padding(16.dp * k),
    ) {
        // A fixed height (owner, 13/12): the panel no longer grows with a two-line name and pushes the shelf around.
        Row(Modifier.fillMaxWidth().height(256.dp * k)) {
            // Left: the disc in its tray, the two memory card slots under it; on "Ver todos" there is no disc.
            // "Ver todos" (owner's choice "Pilha de capas", editor v14): three library cases fanned out, slots below.
            if (game == null) Box(Modifier.width(124.dp * k).fillMaxHeight()) {
                val pile = library.take(3)
                val fan = listOf(Triple(1, -14f, -26f), Triple(2, 14f, 26f), Triple(0, 0f, 0f))
                for ((idx, rot, dx) in fan) {
                    val g = pile.getOrNull(idx) ?: continue
                    Box(
                        Modifier.align(Alignment.TopCenter).padding(top = 22.dp * k).offset(x = dx.dp * k)
                            .graphicsLayer { rotationZ = rot }
                            .width(66.dp * k).height(94.dp * k)
                            .shadow(8.dp, RoundedCornerShape(4.dp)).clip(RoundedCornerShape(4.dp))
                            .border(1.dp, Blue.copy(alpha = 0.18f), RoundedCornerShape(4.dp)),
                    ) { GameCoverArt(g, Modifier.fillMaxSize(), whole = false) }
                }
                Box(Modifier.align(Alignment.BottomCenter)) { MemoryBay(k) }
            } else
            Column(Modifier.width(124.dp * k).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = game != null,
                    enter = androidx.compose.animation.fadeIn(tween(200)) + androidx.compose.animation.scaleIn(tween(250), initialScale = 0.85f),
                    exit = androidx.compose.animation.fadeOut(tween(150)) + androidx.compose.animation.scaleOut(tween(200), targetScale = 0.85f),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        DiscTray(game, 116.dp * k)
                        Spacer(Modifier.height(14.dp * k))
                    }
                }
                if (game != null) MemoryBay(k)
            }
            Spacer(Modifier.width(16.dp * k))
            // Right: visor, the inserted game, the action at the bottom.
            Column(Modifier.weight(1f).fillMaxHeight()) {
                ClockVisor(k)
                Spacer(Modifier.height(14.dp * k))
                Text(
                    (if (game == null) str("nexus.home.collectionBand") else if (isLast) str("nexus.home.continue") else str("nexus.home.onShelf")).uppercase(),
                    fontSize = (10 * k).sp, letterSpacing = (1 * k).sp, fontWeight = FontWeight.Medium, color = Color(0xFF7FB3FF), maxLines = 1,
                )
                Text(
                    game?.displayTitle(forceEn) ?: str("nexus.home.library.count").replace("{n}", library.size.toString()),
                    fontSize = (21 * k).sp, lineHeight = (25 * k).sp, fontWeight = FontWeight.SemiBold, color = Ink,
                    maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp * k),
                )
                val meta by produceState("", game?.serial, library.size, PlayTime.revision.value) {
                    value = if (game == null) withContext(Dispatchers.IO) {
                        // Real data: total time played and how many genres the library has.
                        val serials = library.mapNotNull { it.serial }.distinct()
                        val total = serials.sumOf { PlayTime.playedSeconds(it) }
                        val genres = serials.mapNotNull { runCatching { com.armsx2.ui.nexus.GameGenre.of(context, it) }.getOrNull() }.distinct().size
                        listOfNotNull(
                            if (total > 0) com.armsx2.i18n.I18n.get("nexus.home.played").replace("{time}", PlayTime.formatPlayed(total)) else null,
                            if (genres > 0) com.armsx2.i18n.I18n.get("nexus.home.genres").replace("{n}", genres.toString()) else null,
                        ).joinToString(" · ")
                    } else withContext(Dispatchers.IO) {
                        val year = runCatching { com.armsx2.ui.nexus.GameGenre.yearOf(context, game.serial) }.getOrNull()
                        val fam = runCatching { com.armsx2.ui.nexus.GameGenre.of(context, game.serial) }.getOrNull()
                        val played = PlayTime.playedSeconds(game.serial)
                        listOfNotNull(
                            year?.toString(),
                            fam?.let { com.armsx2.i18n.I18n.get(it.labelKey) },
                            if (played > 0) com.armsx2.i18n.I18n.get("nexus.home.played").replace("{time}", PlayTime.formatPlayed(played)) else com.armsx2.i18n.I18n.get("nexus.home.notPlayed"),
                        ).joinToString(" · ")
                    }
                }
                if (meta.isNotEmpty()) Text(meta, fontSize = (13 * k).sp, color = Ink.copy(alpha = 0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp * k))
                Spacer(Modifier.weight(1f).heightIn(min = 14.dp * k))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val pill = RoundedCornerShape(50)
                    Row(
                        focus.weight(1f).height(52.dp * k).padFocusRing(pill).clip(pill).background(Ink)
                            .clickable {
                                com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SELECT)
                                when {
                                    game == null -> UiNavigator.selectTab(MainTab.Library)
                                    running -> com.armsx2.ui.WindowImpl.showLibrary.value = false
                                    else -> onPlay(game)
                                }
                            },
                        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (game != null) {
                            Icon(painterResource(R.drawable.ic_nx_play), null, tint = Color(0xFF071330), modifier = Modifier.size(18.dp * k))
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            when {
                                game == null -> str("nexus.home.openLibrary")
                                running -> str("nexus.home.backToGame")
                                isLast -> str("nexus.home.continueShort")
                                else -> str("nexus.home.playNow")
                            },
                            fontSize = (18 * k).sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF071330), maxLines = 1, softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

/** The inserted game's disc in a recessed tray; turns slowly and brakes to a stop while a game runs. */
@Composable
private fun DiscTray(game: GameInfo?, size: Dp) {
    val spin = remember { FloatArray(2).also { it[1] = 40f } }
    val angle = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) androidx.compose.runtime.withFrameMillis { t ->
            val dt = if (last == 0L) 0f else ((t - last) / 1000f).coerceAtMost(0.05f)
            last = t
            val target = if (MainActivityRuntime.eState.value == com.armsx2.EmuState.RUNNING) 0f else 40f
            spin[1] = if (target < spin[1]) maxOf(target, spin[1] - 45f * dt) else minOf(target, spin[1] + 30f * dt)
            spin[0] = (spin[0] + spin[1] * dt) % 360f
            angle.floatValue = spin[0]
        }
    }
    Box(
        Modifier.size(size).drawBehind {
            // The tray: a dark ring sunk into the console, with a faint lit edge.
            drawCircle(Color(0xFF050B1C), radius = this.size.minDimension / 2f)
            drawCircle(Blue.copy(alpha = 0.12f), radius = this.size.minDimension / 2f, style = Stroke(1.dp.toPx()))
        },
        contentAlignment = Alignment.Center,
    ) {
        if (game != null) com.armsx2.ui.nexus.NexusDisc(game, size - 8.dp, { angle.floatValue })
    }
}

/** Two memory card slots (MC1/MC2). A card sits in a slot when its file exists; it drops in when the Home
 *  opens and rises out of the slot when tapped, then the Memory Card screen opens. */
@Composable
private fun MemoryBay(k: Float) {
    val context = LocalContext.current
    val present by produceState(listOf(false, false)) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val dir = com.armsx2.MemoryCardBackup.cardsDir(context)
                val files = dir.listFiles().orEmpty()
                val sys = com.armsx2.config.ConfigStore.loadGlobal().system
                fun has(enabled: Boolean, name: String) = enabled && name.isNotBlank() && files.any { it.name.equals(name, ignoreCase = true) }
                listOf(has(sys.memoryCardSlot1Enabled, sys.memoryCardSlot1Filename), has(sys.memoryCardSlot2Enabled, sys.memoryCardSlot2Filename))
            }.getOrDefault(listOf(false, false))
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp * k)) {
        for (i in 0..1) SlotTile(i + 1, present[i], k)
    }
}

@Composable
private fun SlotTile(n: Int, present: Boolean, k: Float) {
    val scope = rememberCoroutineScope()
    // The card simply sits in its slot (owner, 13/12: no settling animation on opening). Only when tapped it
    // rises out of the slot, and the Memory Card screen opens.
    val lift = remember { Animatable(0f) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        val shape = RoundedCornerShape(8.dp * k)
        Box(
            Modifier.width(58.dp * k).height(44.dp * k).padFocusRing(shape)
                .clickable {
                    com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SELECT)
                    scope.launch {
                        // The card rises out of its slot, then the Memory Card screen opens.
                        if (present) lift.animateTo(-14f, spring(dampingRatio = 0.8f, stiffness = 500f))
                        delay(60)
                        UiNavigator.openFrom(AppRoute.MemoryCardManager())
                        delay(400); lift.snapTo(0f)
                    }
                }
                .drawBehind {
                    drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF0A1430), Color(0xFF050B1C))), cornerRadius = CornerRadius(8.dp.toPx() * k))
                    drawRoundRect(Color.Black.copy(alpha = 0.55f), cornerRadius = CornerRadius(8.dp.toPx() * k), style = Stroke(3.dp.toPx()))
                    drawLine(Blue.copy(alpha = 0.18f), Offset(6f, size.height), Offset(size.width - 6f, size.height), 1.dp.toPx())
                    drawRoundRect(Color(0xFF02050D), Offset(7.dp.toPx() * k, 25.dp.toPx() * k), Size(size.width - 14.dp.toPx() * k, 6.dp.toPx() * k), CornerRadius(2.dp.toPx()))
                },
        ) {
            if (present) {
                Box(
                    Modifier.offset(x = 12.dp * k, y = (-8).dp * k).width(34.dp * k).height(33.dp * k)
                        .graphicsLayer { translationY = lift.value * density },
                ) { MiniCard(Modifier.fillMaxSize()) }
            }
        }
        Spacer(Modifier.height(5.dp * k))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(5.dp).clip(CircleShape).background(if (present) Blue else Ink.copy(alpha = 0.2f)))
            Spacer(Modifier.width(4.dp))
            Text("MC$n", fontSize = (10 * k).sp, letterSpacing = (0.8 * k).sp, fontWeight = FontWeight.SemiBold, color = if (present) Blue else Dim, maxLines = 1)
        }
    }
}

/** The PS2 memory card, drawn (same shape as the library's): black body, ribbed top, PS2 label, LED. */
@Composable
private fun MiniCard(modifier: Modifier) {
    val tm = androidx.compose.ui.text.rememberTextMeasurer()
    Canvas(modifier) {
        val x = { v: Float -> v / 42f * size.width }; val y = { v: Float -> v / 40f * size.height }
        val body = Path().apply { moveTo(x(1f), y(1f)); lineTo(x(35f), y(1f)); lineTo(x(41f), y(7f)); lineTo(x(41f), y(40f)); lineTo(x(1f), y(40f)); close() }
        drawPath(body, Color(0xFF17181C))
        drawPath(body, Color(0xFF3A3C44), style = Stroke(1f))
        drawLine(Color.White.copy(alpha = 0.18f), Offset(x(2f), y(2f)), Offset(x(34.5f), y(2f)), 1f)
        for (i in 0 until 4) drawRoundRect(Color(0xFF2C2E35), topLeft = Offset(x(9f), y(4f + i * 2.6f)), size = Size(x(24f), y(1.1f)), cornerRadius = CornerRadius(1f))
        drawRoundRect(Color(0xFF0F1013), topLeft = Offset(x(6f), y(16f)), size = Size(x(30f), y(24f)), cornerRadius = CornerRadius(2f))
        // No light on the card itself (owner, 13/12): the slot's dot under it shows the card is there.
        val t = tm.measure("PS2", TextStyle(color = Color(0xFFD8DAE0), fontSize = (size.height * 0.2f / density).sp, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic))
        drawText(t, topLeft = Offset((size.width - t.size.width) / 2f, y(19f)))
    }
}

/** The console's visor: the time in thin digits with a soft glow, the date, battery and temperature. */
@Composable
private fun ClockVisor(k: Float) {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var battery by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            battery = runCatching {
                val i = context.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
                val level = i?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scale = i?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
                val temp = i?.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
                if (level < 0 || scale <= 0 || temp == Int.MIN_VALUE) null else (level * 100 / scale) to (temp / 10)
            }.getOrNull()
            delay(60_000L - (System.currentTimeMillis() % 60_000L))
        }
    }
    val time = remember(now) { java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(now)) }
    val date = remember(now) { java.text.SimpleDateFormat("EEE · dd MMM", java.util.Locale.getDefault()).format(java.util.Date(now)).uppercase().replace(".", "") }
    val shape = RoundedCornerShape(16.dp * k)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Color(0xFF050B1C).copy(alpha = 0.55f)).border(1.dp, Blue.copy(alpha = 0.16f), shape)
            .padding(horizontal = 14.dp * k, vertical = 10.dp * k),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            time, fontSize = (36 * k).sp, lineHeight = (38 * k).sp, fontWeight = FontWeight.ExtraLight, letterSpacing = (1 * k).sp, color = Ink, maxLines = 1, softWrap = false,
            style = TextStyle(shadow = Shadow(Blue.copy(alpha = 0.45f), Offset.Zero, 24f)), modifier = Modifier.weight(1f),
        )
        Column(horizontalAlignment = Alignment.End) {
            Text(date, fontSize = (10.5f * k).sp, letterSpacing = (1.2f * k).sp, fontWeight = FontWeight.SemiBold, color = Blue, maxLines = 1, softWrap = false)
            battery?.let { (p, c) -> Text("$p% · $c °C", fontSize = (11 * k).sp, color = Dim, maxLines = 1, softWrap = false, modifier = Modifier.padding(top = 2.dp)) }
        }
    }
}
