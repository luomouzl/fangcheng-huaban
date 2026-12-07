package com.funcgraph.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.funcgraph.app.R
import com.funcgraph.app.ui.theme.Grape
import com.funcgraph.app.ui.theme.Lemon
import com.funcgraph.app.ui.theme.Mint
import com.funcgraph.app.ui.theme.Pink
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val captions = intArrayOf(R.string.loading_blocks, R.string.loading_color, R.string.loading_work, R.string.loading_done)

@Composable
fun CuteLoader(progress: Int, lowPerformance: Boolean, modifier: Modifier = Modifier) {
    val cycle = rememberInfiniteTransition(label = "小方")
    val bounce by cycle.animateFloat(
        0f, 1f, infiniteRepeatable(tween(950, easing = LinearEasing), RepeatMode.Restart), label = "弹跳"
    )
    val orbit = if (lowPerformance) null else cycle.animateFloat(
        0f, 1f, infiniteRepeatable(tween(3_600, easing = LinearEasing)), label = "星星"
    )
    var caption by remember { mutableIntStateOf(0) }
    var fadeTarget by remember { mutableIntStateOf(1) }
    val alpha by animateFloatAsState(fadeTarget.toFloat(), tween(160), label = "加载文案")
    LaunchedEffect(lowPerformance) {
        while (true) {
            delay(if (lowPerformance) 1_200 else 1_040)
            if (!lowPerformance) {
                fadeTarget = 0
                delay(160)
            }
            caption = (caption + 1) % captions.size
            fadeTarget = 1
        }
    }
    Column(
        modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Canvas(Modifier.size(150.dp, 112.dp)) {
            val arc = 4f * bounce * (1f - bounce)
            drawCube(arc, orbit?.value ?: 0f, !lowPerformance, bounce, showStars = !lowPerformance)
        }
        Text(
            stringResource(captions[caption]), textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (lowPerformance) 1f else alpha)
        )
        val primary = MaterialTheme.colorScheme.primary
        LinearProgressIndicator(
            progress = { progress.coerceIn(0, 100) / 100f },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)),
            color = primary,
            trackColor = primary.copy(alpha = 0.15f),
            strokeCap = StrokeCap.Round
        )
        Text(stringResource(R.string.progress_percent, progress), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun LittleCube(modifier: Modifier = Modifier) {
    Canvas(modifier.size(126.dp, 100.dp)) { drawCube(0f, 0f, false, 0f, showStars = true) }
}

/** 圆角等距多边形与面部表情都在画布上绘制。 */
private fun DrawScope.drawCube(bounce: Float, orbit: Float, animated: Boolean, phase: Float, showStars: Boolean) {
    val unit = minOf(size.width / 150f, size.height / 112f)
    val mid = size.width / 2
    fun p(x: Float, y: Float) = Offset(mid + x * unit, size.height / 2 + y * unit)
    val shadow = (32f - 10f * bounce) * unit
    drawOval(Grape.copy(alpha = 0.19f - bounce * 0.08f), p(0f, 42f) - Offset(shadow, 0f), Size(2 * shadow, 9 * unit))
    if (showStars) {
        repeat(3) { star ->
            val angle = 2 * PI * (orbit + star / 3.0)
            val center = p(52f * cos(angle).toFloat(), 9f + 31f * sin(angle).toFloat())
            val radius = unit * (5f + 2f * cos(2 * angle).toFloat())
            val path = Path().apply {
                moveTo(center.x, center.y - radius)
                lineTo(center.x + radius * 0.28f, center.y - radius * 0.28f)
                lineTo(center.x + radius, center.y)
                lineTo(center.x + radius * 0.28f, center.y + radius * 0.28f)
                lineTo(center.x, center.y + radius)
                lineTo(center.x - radius * 0.28f, center.y + radius * 0.28f)
                lineTo(center.x - radius, center.y)
                lineTo(center.x - radius * 0.28f, center.y - radius * 0.28f)
                close()
            }
            drawPath(path, if (star == 1) Pink else Lemon, alpha = 0.65f + 0.35f * bounce)
        }
    }
    val stretch = if (animated) (bounce - 0.4f) * 0.19f else 0f
    withTransform({
        translate(top = -bounce * 23 * unit)
        scale(1 - stretch, 1 + stretch, p(0f, 29f))
    }) {
        drawPath(roundedFace(p(0f, -27f), p(34f, -10f), p(0f, 7f), p(-34f, -10f)), Color(0xFFB9A7FF))
        drawPath(roundedFace(p(-34f, -10f), p(0f, 7f), p(0f, 38f), p(-34f, 21f)), Pink)
        drawPath(roundedFace(p(0f, 7f), p(34f, -10f), p(34f, 21f), p(0f, 38f)), Mint)
        val blink = animated && phase in 0.48f..0.56f
        for ((x, y) in listOf(-23f to 9f, -11f to 15f)) {
            val at = p(x, y)
            if (blink) {
                drawLine(Color(0xFF33234E), at - Offset(2f * unit, unit), at + Offset(2f * unit, unit), 2f * unit)
            } else {
                drawCircle(Color(0xFF33234E), 2.9f * unit, at)
                drawCircle(Color.White, 0.85f * unit, at - Offset(unit, unit))
            }
            drawOval(Color(0xFFFA557E).copy(alpha = 0.65f), at + Offset(-4f * unit, 5f * unit), Size(8 * unit, 4 * unit))
        }
    }
}

private fun roundedFace(first: Offset, second: Offset, third: Offset, fourth: Offset): Path = Path().apply {
    fun roundCorner(previous: Offset, corner: Offset, next: Offset, start: Boolean = false) {
        val before = corner + (previous - corner) * 0.11f
        val after = corner + (next - corner) * 0.11f
        if (start) moveTo(before.x, before.y) else lineTo(before.x, before.y)
        quadraticBezierTo(corner.x, corner.y, after.x, after.y)
    }
    roundCorner(fourth, first, second, start = true)
    roundCorner(first, second, third)
    roundCorner(second, third, fourth)
    roundCorner(third, fourth, first)
    close()
}
