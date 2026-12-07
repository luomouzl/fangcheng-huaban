package com.funcgraph.app.plot2d

data class Point2D(val x: Double, val y: Double)
data class Segment2D(val a: Point2D, val b: Point2D)

object MarchingSquares {
    /** 每个网格边只内插一次，鞍点用双线性渐近判别。 */
    fun trace(
        viewport: Viewport, cells: Int, evaluate: (Double, Double) -> Double, check: () -> Unit = {}
    ): List<Segment2D> {
        val size = cells.coerceIn(1, 180)
        val stride = size + 1
        val samples = DoubleArray(stride * stride)
        val dx = viewport.width / size
        val dy = viewport.height / size
        for (i in 0..size) {
            check()
            for (j in 0..size) {
                samples[i * stride + j] = evaluate(viewport.left + j * dx, viewport.bottom + i * dy)
            }
        }
        val result = ArrayList<Segment2D>()
        val values = DoubleArray(4)
        val points = arrayOfNulls<Point2D>(4)
        for (i in 0 until size) {
            check()
            for (j in 0 until size) {
                val index = i * stride + j
                values[0] = samples[index]
                values[1] = samples[index + 1]
                values[2] = samples[index + stride + 1]
                values[3] = samples[index + stride]
                if (values.any { !it.isFinite() }) continue
                val x = viewport.left + j * dx
                val y = viewport.bottom + i * dy
                var count = 0
                for (edge in 0..3) {
                    val a = values[edge]
                    val b = values[(edge + 1) % 4]
                    points[edge] = null
                    if ((a < 0) == (b < 0)) continue
                    val t = zeroFraction(a, b)
                    points[edge] = when (edge) {
                        0 -> Point2D(x + t * dx, y)
                        1 -> Point2D(x + dx, y + t * dy)
                        2 -> Point2D(x + (1 - t) * dx, y + dy)
                        else -> Point2D(x, y + (1 - t) * dy)
                    }
                    count++
                }
                if (count == 2) {
                    result += Segment2D(points.first { it != null }!!, points.last { it != null }!!)
                } else if (count == 4) {
                    if (connectFirstPair(values[0], values[1], values[2], values[3])) {
                        result += Segment2D(points[0]!!, points[1]!!)
                        result += Segment2D(points[2]!!, points[3]!!)
                    } else {
                        result += Segment2D(points[0]!!, points[3]!!)
                        result += Segment2D(points[1]!!, points[2]!!)
                    }
                }
            }
        }
        return result
    }

    internal fun zeroFraction(a: Double, b: Double): Double {
        val scale = maxOf(kotlin.math.abs(a), kotlin.math.abs(b))
        if (scale == 0.0) return 0.5
        val first = a / scale
        return (first / (first - b / scale)).coerceIn(0.0, 1.0)
    }

    internal fun connectFirstPair(a: Double, b: Double, c: Double, d: Double): Boolean {
        val scale = maxOf(kotlin.math.abs(a), kotlin.math.abs(b), kotlin.math.abs(c), kotlin.math.abs(d))
        return scale == 0.0 || (a / scale) * (c / scale) >= (b / scale) * (d / scale)
    }
}
