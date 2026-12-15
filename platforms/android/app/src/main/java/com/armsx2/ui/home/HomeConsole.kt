package com.armsx2.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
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
import kotlin.math.roundToInt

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

/** Ink printed on the shell: a dark lip above, a faint light catch below. */
private val Printed = TextStyle(fontFamily = com.armsx2.ui.theme.NexusInter, shadow = Shadow(Color.Black.copy(alpha = 0.75f), Offset(0f, -1.5f), 0f))

/** The console shell: matte night-blue plastic, a soft highlight at the top-left, a faint vertical grain and a
 *  chamfered edge (light top lip, dark bottom lip). */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawConsoleShell(radius: Float) {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF121D38), Color(0xFF0A1328), Color(0xFF08101F))))
    drawRect(Brush.radialGradient(listOf(Color(0xFF8CAADC).copy(alpha = 0.10f), Color.Transparent), center = Offset(size.width * 0.3f, 0f), radius = size.width * 0.9f))
    var x = 0f; val step = 3.dp.toPx()
    while (x < size.width) { drawLine(Color.White.copy(alpha = 0.012f), Offset(x, 0f), Offset(x, size.height), 1f); x += step }
    drawRoundRect(Color(0xFFAAC8FF).copy(alpha = 0.16f), Offset(1f, 1f), Size(size.width - 2f, size.height - 2f), CornerRadius(radius), style = Stroke(1.dp.toPx()), blendMode = androidx.compose.ui.graphics.BlendMode.SrcOver)
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f)), startY = size.height - 4.dp.toPx(), endY = size.height))
}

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
            // A recessed panel in the shell: darker floor, inner shadow from the top lip, lit lower edge.
            .background(Brush.verticalGradient(listOf(Color(0xFF0E1830), Color(0xFF0A1328))))
            .drawWithContent {
                drawContent()
                drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent), endY = 8.dp.toPx()))
            }
            .border(1.dp, Color(0xFF1A2848), shape)
            .padding(horizontal = 18.dp * k),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(str("nexus.home.shelf").uppercase(), fontSize = (10 * k).sp, letterSpacing = (2.2 * k).sp, fontWeight = FontWeight.Medium, color = Color(0xFF6F8FC0), maxLines = 1, style = Printed)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(str("nexus.home.library.count").replace("{n}", games.size.toString()), fontSize = (24 * k).sp, fontWeight = FontWeight.Light, letterSpacing = (1 * k).sp, color = Color(0xFFD9E4F5), maxLines = 1, style = Printed)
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
            // Physical console (owner, editor v36): matte night-blue plastic with a chamfered edge — light on the top
            // edge, dark on the bottom one, a faint vertical grain — drawn once.
            .drawBehind { drawConsoleShell(22.dp.toPx() * k) }
            .border(1.dp, Color(0xFF1E2D52), shape)
            .padding(16.dp * k),
    ) {
      // The app's own face (Inter) everywhere on the console, never the phone's system font (owner, 14/12).
      androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalTextStyle provides androidx.compose.material3.LocalTextStyle.current.copy(fontFamily = com.armsx2.ui.theme.NexusInter)) {
        // A fixed height (owner, 13/12): the panel no longer grows with a two-line name and pushes the shelf around.
        Row(Modifier.fillMaxWidth().height(256.dp * k)) {
            // Left: the disc in its tray, the two memory card slots under it; on "Ver todos" there is no disc.
            // "Ver todos" (owner's choice "Pilha de capas", editor v14): three library cases fanned out, slots below.
            if (game == null) Box(Modifier.width(124.dp * k).fillMaxHeight()) {
                val pile = library.take(3)
                val fan = listOf(Triple(1, -12f, -18f), Triple(2, 12f, 18f), Triple(0, 0f, 0f))
                for ((idx, rot, dx) in fan) {
                    val g = pile.getOrNull(idx) ?: continue
                    Box(
                        Modifier.align(Alignment.Center).offset(x = dx.dp * k)
                            .graphicsLayer { rotationZ = rot }
                            .width(66.dp * k).height(94.dp * k)
                            .shadow(8.dp, RoundedCornerShape(4.dp)).clip(RoundedCornerShape(4.dp))
                            .border(1.dp, Blue.copy(alpha = 0.18f), RoundedCornerShape(4.dp)),
                    ) { GameCoverArt(g, Modifier.fillMaxSize(), whole = false) }
                }
                // No memory cards here (owner, 13/12): only the fanned cases, centred.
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
                    fontSize = (9.5f * k).sp, letterSpacing = (2.3f * k).sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF6F8FC0), maxLines = 1,
                    style = Printed,
                )
                Text(
                    (game?.displayTitle(forceEn) ?: str("nexus.home.library.count").replace("{n}", library.size.toString())).uppercase(),
                    // Silk-screened on the shell: caps, wide tracking, ink with a faint grain and a lip of shadow.
                    fontSize = (17 * k).sp, lineHeight = (21 * k).sp, fontWeight = FontWeight.Bold, letterSpacing = (1.5f * k).sp,
                    style = Printed.copy(brush = Brush.verticalGradient(listOf(Color(0xFFE6EEF9), Color(0xFFB9C7DC)))),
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
                if (meta.isNotEmpty()) Text(meta.uppercase(), fontSize = (10.5f * k).sp, letterSpacing = (0.6f * k).sp, color = Color(0xFF7F93B8), style = Printed, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp * k))
                Spacer(Modifier.weight(1f).heightIn(min = 14.dp * k))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // A mechanical key (owner, editor v36): a cap on a darker base; it sinks when pressed.
                    val pill = RoundedCornerShape(14.dp * k)
                    val keySrc = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    val down by keySrc.collectIsPressedAsState()
                    val press by androidx.compose.animation.core.animateFloatAsState(if (down) 1f else 0f, tween(80), label = "key")
                    Row(
                        focus.weight(1f).height(56.dp * k)
                            // A key seated in an even recess of the shell (owner, 14/12: centred, not lifted): dark well,
                            // light lower lip; the cap sinks (scales down a hair and darkens) when pressed.
                            .drawBehind {
                                drawRoundRect(Color(0xFF04080F), cornerRadius = CornerRadius(17.dp.toPx() * k))
                                drawRoundRect(Color(0xFFAAC8FF).copy(alpha = 0.14f), Offset(2f, 2f), Size(size.width - 4f, size.height - 4f), CornerRadius(16.dp.toPx() * k), style = Stroke(1f))
                            }
                            .padding(4.dp * k)
                            .graphicsLayer { val s = 1f - 0.03f * press; scaleX = s; scaleY = s }
                            .shadow((3f * (1f - press)).dp, pill, ambientColor = Color.Black, spotColor = Color.Black)
                            .padFocusRing(pill).clip(pill)
                            .background(Brush.verticalGradient(listOf(Color(0xFFF4F8FF), Color(0xFFD7E2F3), Color(0xFFC3D1E8))))
                            .drawWithContent { drawContent(); if (press > 0f) drawRect(Color.Black.copy(alpha = 0.12f * press)) }
                            .clickable(interactionSource = keySrc, indication = null) {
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
            // A round cavity sunk into the shell: deep inner shadow, a brushed-metal rim, light on its lower lip.
            val r = this.size.minDimension / 2f
            drawCircle(Brush.radialGradient(0.58f to Color(0xFF03060E), 0.70f to Color(0xFF0B1530), 0.72f to Color(0xFF1A2748), 0.76f to Color(0xFF070D1C), 1f to Color(0xFF070D1C), radius = r), r)
            drawCircle(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent), endY = this.size.height * 0.45f), r)
            drawCircle(Brush.sweepGradient(listOf(Color.Transparent, Color(0xFFDCE6FA).copy(alpha = 0.16f), Color.Transparent, Color(0xFFC8D7F0).copy(alpha = 0.10f), Color.Transparent)), r - 7.dp.toPx(), style = Stroke(1.6f.dp.toPx()))
            drawArc(Color(0xFFAAC8FF).copy(alpha = 0.14f), 20f, 140f, false, style = Stroke(1.dp.toPx()))
        },
        contentAlignment = Alignment.Center,
    ) {
        if (game != null) Box(Modifier.shadow(6.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)) {
            com.armsx2.ui.nexus.NexusDisc(game, size - 8.dp, { angle.floatValue })
        }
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
    // The classic 3D memory card (owner, 13/12, editor v31): renders of the app's faithful card model
    // (assets/models/ps2_memory_card.glb, tools/mc3d) lying in the slot's slit, seen from the slot's angle.
    // Tapped, it slides out of the slit (5 rendered frames) and back, and the Memory Card screen opens.
    val frame = remember { Animatable(0f) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        val shape = RoundedCornerShape(8.dp * k)
        Box(
            Modifier.width(58.dp * k).height(49.dp * k).padFocusRing(shape)
                .clickable {
                    com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SELECT)
                    scope.launch {
                        if (present) frame.animateTo(4f, tween(160, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                        delay(60)
                        UiNavigator.openFrom(AppRoute.MemoryCardManager())
                        if (present) frame.animateTo(0f, tween(220))
                    }
                }
                .drawBehind {
                    // Only the opening, cut into the shell (owner, editor v36: no box around it): a dark slit with
                    // shadow inside and a lit lower lip.
                    val x = 6.dp.toPx() * k; val y = 7.dp.toPx() * k; val w = size.width - 12.dp.toPx() * k; val h = 9.dp.toPx() * k
                    if (present) {
                        // Contact shadow of the card on the shell, and a soft one under its body.
                        val cy = 46.dp.toPx() * k; val rw = 27.dp.toPx() * k; val rh = 6.dp.toPx() * k
                        withTransform({ scale(1f, rh / rw, pivot = Offset(size.width / 2f, cy)) }) {
                            drawCircle(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.75f), Color.Transparent), center = Offset(size.width / 2f, cy), radius = rw), rw, Offset(size.width / 2f, cy))
                        }
                    }
                    drawRoundRect(Color(0xFF050A16), Offset(x - 1f, y - 1f), Size(w + 2f, h + 2f), CornerRadius(3.dp.toPx()))
                    drawRoundRect(Brush.verticalGradient(listOf(Color.Black, Color(0xFF03060E)), startY = y, endY = y + h), Offset(x, y), Size(w, h), CornerRadius(3.dp.toPx()))
                    drawLine(Color(0xFFAAC8FF).copy(alpha = 0.22f), Offset(x + 2f, y + h + 1f), Offset(x + w - 2f, y + h + 1f), 1.dp.toPx())
                },
        ) {
            if (present) {
                val frames = McFrames
                Image(
                    painterResource(frames[frame.value.roundToInt().coerceIn(0, 4)]), contentDescription = null,
                    // The card's back edge is hidden inside the slit (clipped under the upper lip).
                    modifier = Modifier.offset(x = 4.dp * k, y = 9.dp * k).width(49.8f.dp * k).height(50.4f.dp * k)
                        .drawWithContent { clipRect(top = 3.dp.toPx() * k) { this@drawWithContent.drawContent() } },
                )
                // The slit's upper lip over the card, casting its shadow on it: the card reads as coming out of the slot.
                Box(
                    Modifier.offset(x = 7.dp * k, y = 8.dp * k).width(44.dp * k).height(4.dp * k)
                        .drawBehind {
                            drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent), startY = size.height, endY = size.height + 7.dp.toPx() * k), Offset(0f, size.height), Size(size.width, 7.dp.toPx() * k))
                        }
                        .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)).background(Color.Black),
                )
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

private val McFrames = listOf(R.drawable.nx_mc3d_0, R.drawable.nx_mc3d_1, R.drawable.nx_mc3d_2, R.drawable.nx_mc3d_3, R.drawable.nx_mc3d_4)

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
        // A real display (owner, editor v36): thick bezel, dark glass lit from inside, a fine pixel grid.
        Modifier.fillMaxWidth()
            .border(3.dp, Color(0xFF060B18), shape).padding(3.dp).border(2.dp, Color(0xFF1B2949), RoundedCornerShape(12.dp * k))
            .clip(RoundedCornerShape(12.dp * k))
            .drawBehind {
                drawRect(Brush.radialGradient(listOf(Color(0xFF0B1A3A), Color(0xFF02060F)), center = Offset(size.width / 2f, size.height * 1.2f), radius = size.width * 0.8f))
                drawRect(Brush.radialGradient(listOf(Color(0xFF5090FF).copy(alpha = 0.10f), Color.Transparent), radius = size.width * 0.6f))
            }
            .drawWithContent {
                drawContent()
                val step = 2.dp.toPx() / 2f * 2f
                var y = 0f; while (y < size.height) { drawLine(Color.Black.copy(alpha = 0.22f), Offset(0f, y), Offset(size.width, y), 1f); y += step }
                drawRect(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.05f), Color.Transparent), end = Offset(size.width * 0.5f, size.height)))
                drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent), endY = 8.dp.toPx()))
            }
            .padding(horizontal = 12.dp * k, vertical = 8.dp * k),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            time, fontSize = (36 * k).sp, lineHeight = (38 * k).sp, fontWeight = FontWeight.Light, letterSpacing = (1 * k).sp, color = Color(0xFFCFE3FF), maxLines = 1, softWrap = false,
            style = TextStyle(fontFamily = com.armsx2.ui.theme.NexusInter, shadow = Shadow(Color(0xFF78B4FF).copy(alpha = 0.75f), Offset.Zero, 14f)), modifier = Modifier.weight(1f),
        )
        Column(horizontalAlignment = Alignment.End) {
            Text(date, fontSize = (10.5f * k).sp, letterSpacing = (1.2f * k).sp, fontWeight = FontWeight.SemiBold, color = Blue, maxLines = 1, softWrap = false)
            battery?.let { (p, c) -> Text("$p% · $c °C", fontSize = (11 * k).sp, color = Dim, maxLines = 1, softWrap = false, modifier = Modifier.padding(top = 2.dp)) }
        }
    }
}
