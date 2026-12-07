package com.funcgraph.app.plot2d

import com.funcgraph.app.math.PlotKind
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sign

enum class KeyPointType { ROOT, MAXIMUM, MINIMUM, Y_INTERCEPT, INTERSECTION }

/** 曲线上的关键点；curve 是曲线序号，用来取颜色。 */
data class KeyPoint(val x: Double, val y: Double, val type: KeyPointType, val curve: Int)

/**
 * 像 GeoGebra 那样自动找出可视范围内的零点、最高/最低点、与 y 轴交点和两线交点。
 * 只处理 y=f(x) 和 x=常数，隐函数曲线不找。全部用当前视野内的采样 + 二分/黄金分割细化，很快。
 */
object KeyPoints {
    private const val SAMPLES = 480
    private const val LIMIT = 80

    fun find(formulas: List<PlotFormula>, view: Viewport, check: () -> Unit = {}): List<KeyPoint> {
        val vars = DoubleArray(3)
        val functions = formulas.withIndex().filter { it.value.kind == PlotKind.FUNCTION_2D }
        val verticals = formulas.withIndex().filter { it.value.kind == PlotKind.VERTICAL_2D }
        if (functions.isEmpty()) return emptyList()
        val result = ArrayList<KeyPoint>()
        val step = view.width / SAMPLES
        val xs = DoubleArray(SAMPLES + 1) { view.left + it * step }
        val tolerance = view.height * 1e-3

        val tables = functions.map { (index, formula) ->
            check()
            val f = { x: Double -> vars[0] = x; vars[1] = 0.0; formula.evaluate(vars) }
            val ys = DoubleArray(xs.size) { f(xs[it]) }
            Triple(index, f, ys)
        }

        for ((index, f, ys) in tables) {
            check()
            // 与 y 轴交点
            if (0.0 in view.left..view.right) {
                val y0 = f(0.0)
                if (y0.isFinite() && y0 in view.bottom..view.top) result += KeyPoint(0.0, y0, KeyPointType.Y_INTERCEPT, index)
            }
            // 零点：符号变化后二分；若细化后函数值仍很大，说明是渐近线（如 tan、1/x），丢弃
            for (root in roots(xs, ys, f, tolerance)) result += KeyPoint(root, 0.0, KeyPointType.ROOT, index)
            // 最高/最低点：相邻差分符号翻转后黄金分割细化
            for (i in 1 until ys.size - 1) {
                val a = ys[i - 1]; val b = ys[i]; val c = ys[i + 1]
                if (!a.isFinite() || !b.isFinite() || !c.isFinite()) continue
                val left = b - a
                val right = c - b
                if (left == 0.0 && right == 0.0) continue
                val isMax = left > 0 && right <= 0 && !(left == 0.0)
                val isMin = left < 0 && right >= 0
                if (!isMax && !isMin) continue
                // 跳变太大的是间断点，不算
                if (abs(left) > view.height * 0.5 || abs(right) > view.height * 0.5) continue
                val x = golden(f, xs[i - 1], xs[i + 1], isMax)
                val y = f(x)
                if (!y.isFinite() || y !in view.bottom..view.top) continue
                // 恰好碰到 x 轴的顶点（如 y=x²）同时也是零点
                if (abs(y) < tolerance && result.none { it.curve == index && it.type == KeyPointType.ROOT && abs(it.x - x) < step * 2 }) {
                    result += KeyPoint(x, 0.0, KeyPointType.ROOT, index)
                }
                result += KeyPoint(x, y, if (isMax) KeyPointType.MAXIMUM else KeyPointType.MINIMUM, index)
            }
        }

        // 两条函数曲线的交点
        for (i in tables.indices) for (j in i + 1 until tables.size) {
            check()
            val (ia, fa, ya) = tables[i]
            val (_, fb, yb) = tables[j]
            val diff = DoubleArray(xs.size) { ya[it] - yb[it] }
            val g = { x: Double -> fa(x) - fb(x) }
            for (x in roots(xs, diff, g, tolerance)) {
                val y = fa(x)
                if (y.isFinite() && y in view.bottom..view.top) result += KeyPoint(x, y, KeyPointType.INTERSECTION, ia)
            }
        }
        // 竖直线 x=c 与函数曲线的交点
        for ((_, vertical) in verticals) {
            val c = vertical.evaluate(vars)
            if (!c.isFinite() || c !in view.left..view.right) continue
            for ((index, f, _) in tables) {
                val y = f(c)
                if (y.isFinite() && y in view.bottom..view.top) result += KeyPoint(c, y, KeyPointType.INTERSECTION, index)
            }
        }
        return dedupe(result, step, view.height / 200)
    }

    private fun roots(xs: DoubleArray, ys: DoubleArray, f: (Double) -> Double, tolerance: Double): List<Double> {
        val found = ArrayList<Double>()
        for (i in 0 until ys.size - 1) {
            val a = ys[i]; val b = ys[i + 1]
            if (!a.isFinite() || !b.isFinite()) continue
            if (a == 0.0) { found += xs[i]; continue }
            if (sign(a) == sign(b) || b == 0.0) continue
            var lo = xs[i]; var hi = xs[i + 1]; var flo = a
            repeat(60) {
                val mid = (lo + hi) / 2
                val fm = f(mid)
                if (!fm.isFinite()) return@repeat
                if (sign(fm) == sign(flo)) { lo = mid; flo = fm } else hi = mid
            }
            val x = (lo + hi) / 2
            val value = f(x)
            if (value.isFinite() && abs(value) <= max(tolerance, 1e-9)) found += x
        }
        return found
    }

    private fun golden(f: (Double) -> Double, start: Double, end: Double, maximum: Boolean): Double {
        val ratio = 0.6180339887498949
        var a = start; var b = end
        fun score(x: Double): Double { val v = f(x); return if (!v.isFinite()) Double.NEGATIVE_INFINITY else if (maximum) v else -v }
        var c = b - ratio * (b - a)
        var d = a + ratio * (b - a)
        var fc = score(c); var fd = score(d)
        repeat(50) {
            if (fc > fd) { b = d; d = c; fd = fc; c = b - ratio * (b - a); fc = score(c) }
            else { a = c; c = d; fc = fd; d = a + ratio * (b - a); fd = score(d) }
        }
        return (a + b) / 2
    }

    private fun dedupe(points: List<KeyPoint>, dx: Double, dy: Double): List<KeyPoint> {
        val kept = ArrayList<KeyPoint>()
        for (point in points) {
            if (kept.size >= LIMIT) break
            val duplicate = kept.any {
                it.curve == point.curve && it.type == point.type && abs(it.x - point.x) < dx && abs(it.y - point.y) < dy * 4
            } || (point.type == KeyPointType.INTERSECTION && kept.any {
                it.type == KeyPointType.INTERSECTION && abs(it.x - point.x) < dx && abs(it.y - point.y) < dy * 4
            })
            if (!duplicate) kept += point
        }
        return kept
    }
}
