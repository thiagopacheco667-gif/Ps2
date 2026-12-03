package com.armsx2.ui.emulation

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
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
 * The library, to swap the disc or switch game from the in-game menu.
 *
 * Tapping a game swaps the mounted disc for it (NativeApp.changeDisc, the same path the file picker
 * takes — the running game keeps going, as multi-disc games need). "Iniciar" boots it as a new game
 * instead (launchGame stops the running one first). "Procurar arquivo" keeps the old file picker.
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
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        // Old behaviour, still reachable: a disc that is not in the library.
        Surface(
            onClick = { onClose(); MainActivityRuntime.promptSwapDisc() },
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                .controllerFocusable("discs.browse", RoundedCornerShape(14.dp), onConfirm = { onClose(); MainActivityRuntime.promptSwapDisc() }),
            shape = RoundedCornerShape(14.dp),
            color = Color.White.copy(alpha = 0.045f),
            border = BorderStroke(1.dp, Nx.Hair),
        ) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.Icon(
                    androidx.compose.ui.res.painterResource(com.armsx2.R.drawable.ic_nx_folder),
                    contentDescription = null, tint = Nx.Blue, modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(str("nexus.discs.browse"), fontSize = 13.sp, color = Nx.Text)
            }
        }
        val list = games
        when {
            list == null -> Text(str("nexus.discs.loading"), fontSize = 13.sp, color = Nx.Text2, modifier = Modifier.padding(8.dp))
            list.isEmpty() -> Text(str("nexus.discs.empty"), fontSize = 13.sp, color = Nx.Text2, modifier = Modifier.padding(8.dp))
            else -> Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                list.forEach { g ->
                    val inUse = current?.uri == g.uri
                    val swap = {
                        onClose(); onResumeMenu()
                        MainActivityRuntime.swapDiscTo(g.uri.toString())
                    }
                    val boot = {
                        onClose(); onResumeMenu()
                        MainActivityRuntime.launchGame(g.uri.toString(), g)
                    }
                    val shape = RoundedCornerShape(14.dp)
                    Row(
                        Modifier.fillMaxWidth().clip(shape)
                            .background(if (inUse) Nx.Capsule else Color.Transparent)
                            .border(1.dp, if (inUse) Nx.CapsuleEdge else Color.Transparent, shape)
                            .controllerFocusable("discs.${g.uri}", shape, onConfirm = { if (!inUse) swap() })
                            .clickable(enabled = !inUse, onClick = swap)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GameCoverArt(g, Modifier.width(34.dp).height(46.dp).clip(RoundedCornerShape(5.dp)))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(g.title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Nx.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (inUse) str("nexus.discs.inUse") else (g.serial ?: g.extension),
                                fontSize = 11.sp, color = if (inUse) Nx.Blue else Nx.Text2, maxLines = 1,
                            )
                        }
                        if (!inUse) {
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                onClick = boot,
                                shape = RoundedCornerShape(50),
                                color = Color.Transparent,
                                border = BorderStroke(1.dp, Nx.Edge),
                            ) {
                                Text(
                                    str("nexus.discs.boot"),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    fontSize = 12.sp, color = Nx.Text2,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

