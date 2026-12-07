package com.funcgraph.app.plot3d

import com.funcgraph.app.math.PlotKind
import com.funcgraph.app.plot2d.PlotFormula
import com.funcgraph.app.plot2d.Sampler2D
import com.funcgraph.app.plot2d.Viewport
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal const val FLOATS_PER_VERTEX = 9

data class Mesh3D(val vertices: FloatBuffer, val triangleVertices: Int, val lineVertices: Int)
data class GraphMesh(val mesh: Mesh3D, val labels: List<String>)

object MeshBuilder {
    private val stops = arrayOf(
        floatArrayOf(0.486f, 0.361f, 1f),
        floatArrayOf(1f, 0.478f, 0.612f),
        floatArrayOf(1f, 0.693f, 0.549f),
        floatArrayOf(0.18f, 0.769f, 0.627f)
    )

    private data class Surface(val values: DoubleArray, val cells: Int)
    private data class HeightRange(val min: Double, val max: Double) {
        val span get() = max - min
        fun height(z: Double) = 10 * unit(z) - 5
        fun unit(z: Double) = ((z.coerceIn(min, max) - min) / span).coerceIn(0.0, 1.0)
    }

    fun build(
        formulas: List<PlotFormula>, lowPerformance: Boolean, check: () -> Unit = {}, progress: (Int) -> Unit = {}
    ): GraphMesh {
        val selected = formulas.take(3)
        val surfaceCells = if (lowPerformance) 40 else 64
        val volumes = if (lowPerformance) 28 else 40
        val heights = ArrayList<Double>()
        val surfaces = selected.mapIndexed { index, formula ->
            if (formula.kind != PlotKind.SURFACE_3D) null
            else sampleSurface(formula, surfaceCells, heights, check) { row ->
                progress((18.0 * (index + row) / selected.size).roundToInt())
            }
        }
        heights.sort()
        val range = range(heights, selected.any { it.kind != PlotKind.SURFACE_3D })
        val triangles = Vertices()
        val lines = Vertices()
        for ((index, formula) in selected.withIndex()) {
            check()
            fun report(part: Double) {
                progress((18 + 80.0 * (index + part) / selected.size).roundToInt())
            }
            when (formula.kind) {
                PlotKind.SURFACE_3D -> buildSurface(surfaces[index]!!, range, triangles, check, ::report)
                PlotKind.IMPLICIT_3D -> {
                    val vars = DoubleArray(3)
                    MarchingCubes.build(volumes, { x, y, z ->
                        vars[0] = x
                        vars[1] = y
                        vars[2] = z
                        formula.evaluate(vars)
                    }, ::report, check) { a, b, c -> triangles.triangle(a, b, c, range) }
                }
                else -> {
                    val curve = Sampler2D.sample(formula, Viewport(width = 10.0), 640, false, check)
                    for (segment in curve.segments) {
                        val a = segment.a
                        val b = segment.b
                        if (abs(a.x) > 5 || abs(a.y) > 5 || abs(b.x) > 5 || abs(b.y) > 5) continue
                        lines.vertex(a.x.toFloat(), range.height(0.0).toFloat(), -a.y.toFloat(), 0f, 0f, 0f, stops[index])
                        lines.vertex(b.x.toFloat(), range.height(0.0).toFloat(), -b.y.toFloat(), 0f, 0f, 0f, stops[index])
                    }
                    report(1.0)
                }
            }
        }
        check()
        val buffer = ByteBuffer.allocateDirect((triangles.used + lines.used) * Float.SIZE_BYTES)
            .order(ByteOrder.nativeOrder()).asFloatBuffer()
        triangles.write(buffer)
        lines.write(buffer)
        buffer.position(0)
        progress(100)
        return GraphMesh(
            Mesh3D(buffer, triangles.used / FLOATS_PER_VERTEX, lines.used / FLOATS_PER_VERTEX),
            selected.map { it.label }
        )
    }

    private fun range(values: List<Double>, includeCube: Boolean): HeightRange {
        if (values.isEmpty()) return HeightRange(-5.0, 5.0)
        val lower = values[((values.size - 1) * 0.02).toInt()]
        val upper = values[((values.size - 1) * 0.98).toInt()]
        val min = if (includeCube) minOf(-5.0, lower) else lower
        val max = if (includeCube) maxOf(5.0, upper) else upper
        if (max - min > 1e-9) return HeightRange(min, max)
        val pad = maxOf(1.0, abs(min) * 0.01)
        return HeightRange(min - pad, max + pad)
    }

    private fun sampleSurface(
        formula: PlotFormula, cells: Int, heights: MutableList<Double>, check: () -> Unit, progress: (Double) -> Unit
    ): Surface {
        val vars = DoubleArray(3)
        val stride = cells + 1
        val values = DoubleArray(stride * stride)
        for (row in 0..cells) {
            check()
            vars[1] = 10.0 * row / cells - 5
            for (column in 0..cells) {
                vars[0] = 10.0 * column / cells - 5
                val value = formula.evaluate(vars)
                val finiteHeight = if (value.isFinite()) value.coerceIn(-1e150, 1e150) else Double.NaN
                values[row * stride + column] = finiteHeight
                if (finiteHeight.isFinite()) heights += finiteHeight
            }
            progress((row + 1.0) / stride)
        }
        return Surface(values, cells)
    }

    private fun buildSurface(
        surface: Surface, range: HeightRange, sink: Vertices, check: () -> Unit, progress: (Double) -> Unit
    ) {
        val cells = surface.cells
        val stride = cells + 1
        val step = 10.0 / cells
        fun point(x: Int, y: Int) = Point3D(x * step - 5, y * step - 5, surface.values[y * stride + x])
        for (y in 0 until cells) {
            check()
            for (x in 0 until cells) {
                val a = point(x, y)
                val b = point(x + 1, y)
                val c = point(x + 1, y + 1)
                val d = point(x, y + 1)
                sink.triangle(a, b, c, range)
                sink.triangle(a, c, d, range)
            }
            progress((y + 1.0) / cells)
        }
    }

    private class Vertices {
        private var values = FloatArray(4_096)
        var used = 0
            private set

        fun write(buffer: FloatBuffer) {
            buffer.put(values, 0, used)
        }

        fun vertex(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, color: FloatArray) {
            val next = used + FLOATS_PER_VERTEX
            val maxFloats = 3_600_000
            require(next <= maxFloats)
            if (next > values.size) values = values.copyOf(minOf(values.size * 2, maxFloats))
            values[used++] = x
            values[used++] = y
            values[used++] = z
            values[used++] = nx
            values[used++] = ny
            values[used++] = nz
            values[used++] = color[0]
            values[used++] = color[1]
            values[used++] = color[2]
        }

        fun triangle(a: Point3D, b: Point3D, c: Point3D, range: HeightRange) {
            if (!a.z.isFinite() || !b.z.isFinite() || !c.z.isFinite()) return
            val ay = range.height(a.z)
            val by = range.height(b.z)
            val cy = range.height(c.z)
            val ux = b.x - a.x
            val uy = by - ay
            val uz = a.y - b.y
            val vx = c.x - a.x
            val vy = cy - ay
            val vz = a.y - c.y
            val nx = uy * vz - uz * vy
            val ny = uz * vx - ux * vz
            val nz = ux * vy - uy * vx
            val length = sqrt(nx * nx + ny * ny + nz * nz)
            if (length < 1e-12) return
            coloredVertex(a, ay, nx / length, ny / length, nz / length, range)
            coloredVertex(b, by, nx / length, ny / length, nz / length, range)
            coloredVertex(c, cy, nx / length, ny / length, nz / length, range)
        }

        private fun coloredVertex(p: Point3D, height: Double, nx: Double, ny: Double, nz: Double, range: HeightRange) {
            val phase = (range.unit(p.z) * 3).toFloat()
            val i = phase.toInt().coerceAtMost(2)
            val blend = phase - i
            val color = FloatArray(3) { channel -> stops[i][channel] + (stops[i + 1][channel] - stops[i][channel]) * blend }
            vertex(p.x.toFloat(), height.toFloat(), -p.y.toFloat(), nx.toFloat(), ny.toFloat(), nz.toFloat(), color)
        }
    }
}
