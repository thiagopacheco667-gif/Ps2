package com.armsx2.ui.emulation

import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.armsx2.GameInfo
import com.armsx2.i18n.str
import com.armsx2.runtime.MainActivityRuntime
import com.armsx2.ui.common.GameCoverArt
import com.armsx2.ui.settings.controllerFocusable

/** Nexus2: "Trocar disco" opens this list of the library instead of the system file picker. */
internal object SwapDiscPanel {
    val open = mutableStateOf(false)
    const val LAYER = "menu.discs"
}

/**
 * The library, to swap the disc or switch game from the in-game menu — laid out sideways, as a shelf
 * of covers you scroll across (the in-game screens are landscape; the app's own library is a grid).
 *
 * Tapping a cover swaps the mounted disc for it (NativeApp.changeDisc, the same path the file picker
 * takes — the running game keeps going, as multi-disc games need). "Iniciar" under it boots it as a
 * new game instead (launchGame stops the running one first). "Procurar arquivo" keeps the old picker.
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
    val list = games?.let { all -> all.filter { it.uri == current?.uri } + all.filter { it.uri != current?.uri } }
    Column(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        when {
            list == null -> Text(str("nexus.discs.loading"), fontSize = 13.sp, color = Nx.Text2, modifier = Modifier.padding(horizontal = 20.dp, vertical = 30.dp))
            list.isEmpty() -> Text(str("nexus.discs.empty"), fontSize = 13.sp, color = Nx.Text2, modifier = Modifier.padding(horizontal = 20.dp, vertical = 30.dp))
            else -> Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top,
            ) {
                list.forEach { g -> DiscShelfItem(g, inUse = current?.uri == g.uri, onClose, onResumeMenu) }
            }
        }
        // Old behaviour, still reachable: a disc that is not in the library.
        val browse = { onClose(); MainActivityRuntime.promptSwapDisc() }
        Surface(
            onClick = browse,
            modifier = Modifier.padding(start = 16.dp, top = 6.dp)
                .controllerFocusable("discs.browse", RoundedCornerShape(50), onConfirm = browse),
            shape = RoundedCornerShape(50),
            color = Color.White.copy(alpha = 0.045f),
            border = BorderStroke(1.dp, Nx.Edge),
        ) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.Icon(
                    androidx.compose.ui.res.painterResource(com.armsx2.R.drawable.ic_nx_folder),
                    contentDescription = null, tint = Nx.Blue, modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(str("nexus.discs.browse"), fontSize = 12.sp, color = Nx.Text)
            }
        }
    }
}

/** One cover on the shelf: lifts and takes the accent edge when the pad is on it. */
@Composable
private fun DiscShelfItem(g: GameInfo, inUse: Boolean, onClose: () -> Unit, onResumeMenu: () -> Unit) {
    // The core takes a plain path for file:// games (decoded: "NBA Street Vol. 2.iso", not
    // "NBA%20Street…", which it could not find) and the URI itself for content://, exactly as the
    // library's own launch does.
    val path = if (g.uri.scheme == "file") g.uri.path ?: g.uri.toString() else g.uri.toString()
    val swap = { onClose(); onResumeMenu(); com.armsx2.ui.nexus.DiscSwapAnim.play(g); MainActivityRuntime.swapDiscTo(path) }
    val boot = { onClose(); onResumeMenu(); MainActivityRuntime.launchGame(path, g) }
    val id = "discs.${g.uri}"
    val focused = com.armsx2.ui.settings.SettingsControllerNav.isSelected(id)
    val lift by androidx.compose.animation.core.animateFloatAsState(if (focused) 1.06f else 1f, androidx.compose.animation.core.tween(160), label = "shelf-lift")
    val shape = RoundedCornerShape(12.dp)
    Column(Modifier.width(118.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .graphicsLayer { scaleX = lift; scaleY = lift }
                .width(118.dp).height(162.dp)
                .shadow(if (focused) 14.dp else 6.dp, shape)
                .clip(shape)
                .border(if (inUse || focused) 2.dp else 1.dp, if (inUse || focused) Nx.Blue else Nx.Edge, shape)
                .controllerFocusable(id, shape, onConfirm = { if (!inUse) swap() })
                .clickable(enabled = !inUse, onClick = swap),
        ) {
            GameCoverArt(g, Modifier.fillMaxSize())
            if (inUse) {
                Text(
                    str("nexus.discs.inUse"),
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .background(Nx.Night.copy(alpha = 0.78f)).padding(vertical = 4.dp),
                    fontSize = 10.sp, color = Nx.Blue, fontWeight = FontWeight.SemiBold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            g.title, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Nx.Text, maxLines = 2,
            overflow = TextOverflow.Ellipsis, lineHeight = 15.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.height(32.dp),
        )
        if (!inUse) {
            Spacer(Modifier.height(4.dp))
            Surface(
                onClick = boot,
                modifier = Modifier.controllerFocusable("$id.boot", RoundedCornerShape(50), onConfirm = boot),
                shape = RoundedCornerShape(50),
                color = Color.Transparent,
                border = BorderStroke(1.dp, Nx.Edge),
            ) {
                Text(str("nexus.discs.boot"), modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp), fontSize = 11.sp, color = Nx.Text2)
            }
        }
    }
}
