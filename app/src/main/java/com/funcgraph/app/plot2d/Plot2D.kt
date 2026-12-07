package com.funcgraph.app.plot2d

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as NativeCanvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.funcgraph.app.R
import com.funcgraph.app.math.NumberFormat
import com.funcgraph.app.math.Pretty
import com.funcgraph.app.ui.theme.curveColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

data class ChartStyle(
    val surface: Int, val ink: Int, val grid: Int, val axis: Int, val colors: List<Int>,
    val density: Float, val fontScale: Float
)

private data class Transform(
    val panX: Double, val panY: Double, val zoom: Double, val focusX: Double, val focusY: Double
)

@Composable
fun rememberChartStyle(): ChartStyle {
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val colors = curveColors
    return remember(scheme, density, colors) {
        ChartStyle(
            scheme.surface.toArgb(), scheme.onSurface.toArgb(), scheme.primary.copy(alpha = 0.15f).toArgb(),
            scheme.onSurfaceVariant.copy(alpha = 0.7f).toArgb(), colors.map { it.toArgb() },
            density.density, density.fontScale
        )
    }
}

@Composable
fun Plot2D(
    graph: Graph2D, viewport: Viewport, style: ChartStyle,
    onTransform: (Double, Double, Double, Double, Double) -> Unit,
    onReset: () -> Unit, modifier: Modifier = Modifier,
    selected: KeyPoint? = null, onSelect: (KeyPoint?) -> Unit = {}
) {
    val context = LocalContext.current
    val drawer = remember { ChartDrawer() }
    val onViewportChange by rememberUpdatedState(onTransform)
    val reset by rememberUpdatedState(onReset)
    val latestGraph by rememberUpdatedState(graph)
    val latestViewport by rememberUpdatedState(viewport)
    val select by rememberUpdatedState(onSelect)
    val names = keyPointNames()
    val gestures = remember { Channel<Unit>(Channel.CONFLATED) }
    var pending by remember { mutableStateOf<Transform?>(null) }
    var marker by remember { mutableStateOf<Point2D?>(null) }
    LaunchedEffect(gestures) {
        for (signal in gestures) {
            withFrameNanos { }
            val t = pending ?: continue
            pending = null
            onViewportChange(t.panX, t.panY, t.zoom, t.focusX, t.focusY)
        }
    }
    Canvas(
        modifier.pointerInput(Unit) {
            detectTapGestures(
                onTap = { at ->
                    marker = null
                    // 点到关键点附近（28dp 内）就选中它，显示坐标
                    val view = latestViewport
                    val radius = 28 * density
                    val hit = latestGraph.keyPoints.minByOrNull { point ->
                        val dx = ((point.x - view.left) / view.width * size.width - at.x).toFloat()
                        val dy = ((view.top - point.y) / view.height * size.height - at.y).toFloat()
                        dx * dx + dy * dy
                    }?.takeIf { point ->
                        val dx = ((point.x - view.left) / view.width * size.width - at.x).toFloat()
                        val dy = ((view.top - point.y) / view.height * size.height - at.y).toFloat()
                        dx * dx + dy * dy <= radius * radius
                    }
                    select(hit)
                },
                onDoubleTap = {
                    marker = null
                    pending = null
                    reset()
                },
                onLongPress = { at ->
                    select(null)
                    marker = closest(
                        latestGraph, latestViewport, at.x.toDouble() / size.width, at.y.toDouble() / size.height
                    )
                }
            )
        }.pointerInput(Unit) {
            detectTransformGestures(panZoomLock = true) { center, pan, zoom, _ ->
                marker = null
                val previous = pending
                pending = Transform(
                    (previous?.panX ?: 0.0) + pan.x.toDouble() / size.width,
                    (previous?.panY ?: 0.0) + pan.y.toDouble() / size.height,
                    (previous?.zoom ?: 1.0) * zoom,
                    center.x.toDouble() / size.width, center.y.toDouble() / size.height
                )
                gestures.trySend(Unit)
            }
        }
    ) {
        drawIntoCanvas { canvas ->
            drawer.draw(canvas.nativeCanvas, size.width, size.height, viewport, graph, style, marker, selected, names) {
                context.getString(R.string.more_curves, it)
            }
        }
    }
}

@Composable
fun keyPointNames(): Map<KeyPointType, String> {
    val context = LocalContext.current
    return remember(context) {
        mapOf(
            KeyPointType.ROOT to context.getString(R.string.kp_root),
            KeyPointType.MAXIMUM to context.getString(R.string.kp_max),
            KeyPointType.MINIMUM to context.getString(R.string.kp_min),
            KeyPointType.Y_INTERCEPT to context.getString(R.string.kp_y),
            KeyPointType.INTERSECTION to context.getString(R.string.kp_cross)
        )
    }
}

private fun closest(graph: Graph2D, view: Viewport, x: Double, y: Double): Point2D? {
    var best = 0.0025
    var point: Point2D? = null
    for (curve in graph.curves) for ((a, b) in curve.segments) {
        val ax = (a.x - view.left) / view.width
        val ay = (view.top - a.y) / view.height / view.aspect
        val bx = (b.x - a.x) / view.width
        val by = (a.y - b.y) / view.height / view.aspect
        val length = bx * bx + by * by
        if (!length.isFinite() || length == 0.0) continue
        val t = (((x - ax) * bx + (y / view.aspect - ay) * by) / length).coerceIn(0.0, 1.0)
        val dx = x - ax - t * bx
        val dy = y / view.aspect - ay - t * by
        val distance = dx * dx + dy * dy
        if (distance < best) {
            best = distance
            point = Point2D(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
        }
    }
    return point
}

private class ChartDrawer {
    private val path = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun draw(
        canvas: NativeCanvas, width: Float, height: Float, view: Viewport, graph: Graph2D, style: ChartStyle,
        marker: Point2D? = null, selected: KeyPoint? = null, names: Map<KeyPointType, String> = emptyMap(),
        moreLabel: (Int) -> String
    ) {
        fun px(x: Double) = ((x - view.left) / view.width * width).coerceIn(-1e6, 1e6).toFloat()
        fun py(y: Double) = ((view.top - y) / view.height * height).coerceIn(-1e6, 1e6).toFloat()
        val dp = style.density
        paint.style = Paint.Style.FILL
        canvas.drawColor(style.surface)
        canvas.save()
        canvas.clipRect(0f, 0f, width, height)
        paint.typeface = Typeface.DEFAULT
        paint.fontFeatureSettings = "tnum"
        paint.textSize = 11f * dp * style.fontScale
        paint.strokeWidth = dp
        val step = gridStep(view.width * 64.0 * dp / width.coerceAtLeast(1f))
        val xAxis = py(0.0)
        val yAxis = px(0.0)
        val xLabelY = (xAxis + paint.textSize + 2 * dp).coerceIn(paint.textSize, maxOf(paint.textSize, height - 5 * dp))
        val yLabelX = (yAxis + 4 * dp).coerceIn(4 * dp, maxOf(4 * dp, width - 55 * dp))

        fun grid(first: Double, last: Double, item: (Double) -> Unit) {
            val start = ceil(first / step)
            val count = (floor(last / step) - start).toInt().coerceIn(-1, 140)
            for (index in 0..count) item((start + index) * step)
        }
        grid(view.left, view.right) { x ->
            val pixel = px(x)
            paint.color = style.grid
            canvas.drawLine(pixel, 0f, pixel, height, paint)
            if (abs(x) >= step / 2) {
                paint.color = style.ink
                val label = NumberFormat.format(x).replace('-', '−')
                val textWidth = paint.measureText(label)
                // 刻度文字不能被画布边缘截断
                if (pixel - textWidth / 2 >= 2 * dp && pixel + textWidth / 2 <= width - 2 * dp) {
                    canvas.drawText(label, pixel - textWidth / 2, xLabelY, paint)
                }
            }
        }
        grid(view.bottom, view.top) { y ->
            val pixel = py(y)
            paint.color = style.grid
            canvas.drawLine(0f, pixel, width, pixel, paint)
            if (abs(y) >= step / 2) {
                paint.color = style.ink
                // 顶部留给 y 轴名称，避免和刻度数字叠在一起
                if (pixel - paint.textSize >= 20 * dp && pixel <= height - 2 * dp) {
                    canvas.drawText(NumberFormat.format(y).replace('-', '−'), yLabelX, pixel - 3 * dp, paint)
                }
            }
        }
        paint.color = style.axis
        paint.strokeWidth = 1.4f * dp
        canvas.drawLine(0f, xAxis, width, xAxis, paint)
        canvas.drawLine(yAxis, 0f, yAxis, height, paint)
        paint.color = style.ink
        if (yAxis in 0f..width) canvas.drawText("y", (yAxis + 4 * dp).coerceAtMost(width - 9 * dp), 14 * dp, paint)
        if (xAxis in 0f..height) canvas.drawText("x", width - 11 * dp, (xAxis - 4 * dp).coerceAtLeast(14 * dp), paint)
        if (yAxis in 0f..width && xAxis in 0f..height) canvas.drawText("0", yLabelX, xLabelY, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.2f * dp
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        for ((index, curve) in graph.curves.withIndex()) {
            path.rewind()
            var last: Point2D? = null
            for ((a, b) in curve.segments) {
                if (last != a) path.moveTo(px(a.x), py(a.y))
                path.lineTo(px(b.x), py(b.y))
                last = b
            }
            paint.color = style.colors[index % style.colors.size]
            canvas.drawPath(path, paint)
        }
        // 关键点：白心彩边的小圆点，选中的放大并显示名称和坐标
        for (point in graph.keyPoints) {
            val x = px(point.x)
            val y = py(point.y)
            if (x !in 0f..width || y !in 0f..height) continue
            val color = style.colors[point.curve % style.colors.size]
            val chosen = point == selected
            paint.style = Paint.Style.FILL
            paint.color = if (chosen) color else style.surface
            canvas.drawCircle(x, y, (if (chosen) 6.5f else 4.5f) * dp, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2f * dp
            paint.color = color
            canvas.drawCircle(x, y, (if (chosen) 6.5f else 4.5f) * dp, paint)
        }
        paint.style = Paint.Style.FILL
        legend(canvas, width, height, graph, style, moreLabel)
        if (selected != null) bubble(canvas, width, px(selected.x), py(selected.y), style,
            "${names[selected.type] ?: ""} ${Pretty.point(selected.x, selected.y)}".trim(),
            style.colors[selected.curve % style.colors.size])
        if (marker != null) {
            val x = px(marker.x)
            val y = py(marker.y)
            paint.color = style.ink
            if (x in 0f..width && y in 0f..height) canvas.drawCircle(x, y, 4 * dp, paint)
            bubble(canvas, width, x, y, style, Pretty.point(marker.x, marker.y), style.ink)
        }
        canvas.restore()
    }

    /** 坐标气泡：圆角胶囊 + 白字，自动避开画布边缘。 */
    private fun bubble(canvas: NativeCanvas, width: Float, x: Float, y: Float, style: ChartStyle, text: String, color: Int) {
        val dp = style.density
        if (x !in 0f..width || y < 0f) return
        paint.style = Paint.Style.FILL
        val previousSize = paint.textSize
        paint.textSize = 12.5f * dp * style.fontScale
        val textWidth = paint.measureText(text)
        val labelX = (x - textWidth / 2).coerceIn(10 * dp, maxOf(10 * dp, width - textWidth - 10 * dp))
        val above = y - 16 * dp
        val labelY = if (above - paint.textSize < 6 * dp) y + 16 * dp + paint.textSize else above
        paint.color = color
        canvas.drawRoundRect(
            labelX - 9 * dp, labelY - paint.textSize - 3 * dp, labelX + textWidth + 9 * dp, labelY + 7 * dp,
            12 * dp, 12 * dp, paint
        )
        paint.color = android.graphics.Color.WHITE
        canvas.drawText(text, labelX, labelY, paint)
        paint.textSize = previousSize
    }

    private fun legend(
        canvas: NativeCanvas, width: Float, height: Float, graph: Graph2D, style: ChartStyle, moreLabel: (Int) -> String
    ) {
        val dp = style.density
        val rowHeight = maxOf(21 * dp, paint.textSize + 7 * dp)
        val capacity = ((height * 0.50f - 12 * dp) / rowHeight).toInt().coerceIn(1, 7)
        val overflow = graph.formulas.size > capacity
        val shown = if (overflow) capacity - 1 else graph.formulas.size
        val rows = shown + if (overflow) 1 else 0
        if (rows == 0 || width < 80 * dp) return
        val available = width * 0.49f - 24 * dp
        fun shorten(text: String): String {
            val length = paint.breakText(text, true, available.coerceAtLeast(0f), null)
            return if (length < text.length) text.take((length - 1).coerceAtLeast(0)) + "…" else text
        }
        val labels = graph.formulas.take(shown).map { shorten(it.label) }
        val rest = if (overflow) shorten(moreLabel(graph.formulas.size - shown)) else ""
        val widest = (labels + rest).maxOf { paint.measureText(it) }
        paint.color = style.surface
        canvas.drawRoundRect(8 * dp, 8 * dp, (37 * dp + widest).coerceAtMost(width - 8 * dp), 14 * dp + rows * rowHeight, 12 * dp, 12 * dp, paint)
        for ((index, label) in labels.withIndex()) {
            val y = 13 * dp + index * rowHeight + rowHeight / 2
            paint.color = style.colors[index % style.colors.size]
            canvas.drawCircle(19 * dp, y, 3.5f * dp, paint)
            paint.color = style.ink
            canvas.drawText(label, 27 * dp, y + paint.textSize * 0.32f, paint)
        }
        if (overflow) {
            paint.color = style.ink
            canvas.drawText(rest, 16 * dp, 13 * dp + shown * rowHeight + rowHeight * 0.73f, paint)
        }
    }

    private fun gridStep(raw: Double): Double {
        val base = 10.0.pow(floor(log10(raw)))
        val ratio = raw / base
        return base * when {
            ratio <= 1 -> 1
            ratio <= 2 -> 2
            ratio <= 5 -> 5
            else -> 10
        }
    }
}

/** 通过 MediaStore 保存当前视野，失败时清理未完成的条目。 */
suspend fun saveChart(
    context: Context, graph: Graph2D, view: Viewport, style: ChartStyle, width: Int, height: Int
): Boolean {
    if (Build.VERSION.SDK_INT < 29 || width <= 0 || height <= 0) return false
    val scale = minOf(1f, 2_000f / maxOf(width, height))
    val w = (width * scale).toInt().coerceAtLeast(1)
    val h = (height * scale).toInt().coerceAtLeast(1)
    return withContext(Dispatchers.Default) {
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        try {
            ChartDrawer().draw(NativeCanvas(bitmap), w.toFloat(), h.toFloat(), view, graph, style.copy(density = style.density * scale)) { count ->
                context.getString(R.string.more_curves, count)
            }
            withContext(Dispatchers.IO) {
                saveBitmap(context, bitmap)
            }
        } finally {
            bitmap.recycle()
        }
    }
}

private fun saveBitmap(context: Context, bitmap: Bitmap): Boolean {
    val resolver = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "FuncGraph_${System.currentTimeMillis()}.png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/${context.getString(R.string.app_name)}")
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
    var saved = false
    try {
        val written = resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } == true
        if (!written) return false
        saved = resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null) > 0
        return saved
    } finally {
        if (!saved) resolver.delete(uri, null, null)
    }
}
