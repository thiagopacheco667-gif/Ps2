package com.armsx2.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.armsx2.EmuState
import com.armsx2.i18n.str
import com.armsx2.runtime.MainActivityRuntime
import kotlinx.coroutines.delay

/**
 * The "device is getting hot" warning (owner, 21/12, "Aviso B"). On the Home it takes the greeting's place for a
 * few seconds; anywhere else, a game included, it is a small pill at the top, centred.
 */
object HeatNotice {
    val celsius = mutableStateOf<Int?>(null)
    val token = mutableIntStateOf(0)
    /** Home greeting rows on screen; while there is one, it shows the warning and the pill stays away. */
    val homeHosts = mutableIntStateOf(0)

    fun show(temperature: Int) {
        celsius.value = temperature
        token.intValue += 1
    }

    /** Ends the warning shown as [shownToken]; a newer one is left alone. */
    fun dismiss(shownToken: Int) {
        if (token.intValue == shownToken) celsius.value = null
    }

    fun gameCoversHome(): Boolean =
        (MainActivityRuntime.eState.value == EmuState.RUNNING || MainActivityRuntime.eState.value == EmuState.PAUSED) &&
            !WindowImpl.showLibrary.value
}

val HeatAmber = Color(0xFFFFB454)

private const val HEAT_PILL_MS = 3000L

@Composable
fun HeatPillOverlay(scope: BoxScope) {
    val c = HeatNotice.celsius.value ?: return
    val token = HeatNotice.token.intValue
    val covered = HeatNotice.gameCoversHome()
    if (!covered && HeatNotice.homeHosts.intValue > 0) return
    var ready by remember(token, covered) { mutableStateOf(covered) }
    LaunchedEffect(token, covered) {
        if (!covered) {
            // Outside a game, give the Home a moment to appear and take the warning itself.
            com.armsx2.ui.nexus.NexusBoot.awaitHome()
            delay(600)
            ready = true
        }
        delay(HEAT_PILL_MS)
        HeatNotice.dismiss(token)
    }
    if (!ready) return
    val shape = RoundedCornerShape(50)
    with(scope) {
        Row(
            Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.safeDrawing).padding(top = 8.dp)
                .height(32.dp).background(Color(0xFF0A1430).copy(alpha = 0.92f), shape)
                .border(1.dp, HeatAmber.copy(alpha = 0.6f), shape).padding(start = 12.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Thermometer(Modifier.size(width = 10.dp, height = 18.dp))
            Spacer(Modifier.width(8.dp))
            Text(str("nexus.home.heat").replace("%d", c.toString()), color = Color(0xFFEAF2FF), fontSize = 14.sp, lineHeight = 18.sp,
                fontWeight = FontWeight.Medium, maxLines = 1, fontFamily = com.armsx2.ui.theme.NexusPlexCondensed)
        }
    }
}

/** A thin thermometer in amber: an outlined tube over a filled bulb. */
@Composable
fun Thermometer(modifier: Modifier) {
    Canvas(modifier) {
        val r = size.width / 2f
        val tube = size.width * 0.62f
        drawRoundRect(HeatAmber, Offset(r - tube / 2f, 0f), Size(tube, size.height - r), CornerRadius(tube / 2f), style = Stroke(1.2.dp.toPx()))
        drawCircle(HeatAmber, r, Offset(r, size.height - r))
        drawRect(HeatAmber, Offset(r - 1.dp.toPx(), size.height * 0.38f), Size(2.dp.toPx(), size.height * 0.62f - r))
    }
}
