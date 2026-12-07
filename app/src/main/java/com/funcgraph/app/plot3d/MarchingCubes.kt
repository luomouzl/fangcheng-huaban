package com.funcgraph.app.plot3d

import com.funcgraph.app.plot2d.MarchingSquares

internal data class Point3D(val x: Double, val y: Double, val z: Double)

internal object MarchingCubes {
    private val corners = arrayOf(
        intArrayOf(0, 0, 0), intArrayOf(1, 0, 0), intArrayOf(1, 1, 0), intArrayOf(0, 1, 0),
        intArrayOf(0, 0, 1), intArrayOf(1, 0, 1), intArrayOf(1, 1, 1), intArrayOf(0, 1, 1)
    )
    private val edges = arrayOf(
        0 to 1, 1 to 2, 2 to 3, 3 to 0, 4 to 5, 5 to 6, 6 to 7, 7 to 4,
        0 to 4, 1 to 5, 2 to 6, 3 to 7
    )
    private val faces = arrayOf(
        intArrayOf(0, 1, 2, 3, 0, 1, 2, 3), intArrayOf(4, 5, 6, 7, 4, 5, 6, 7),
        intArrayOf(0, 1, 5, 4, 0, 9, 4, 8), intArrayOf(3, 2, 6, 7, 2, 10, 6, 11),
        intArrayOf(0, 3, 7, 4, 3, 11, 7, 8), intArrayOf(1, 2, 6, 5, 1, 10, 5, 9)
    )

    /** 从每个立方体的 12 条边提取闭环，共享面使用相同的渐近判别。 */
    fun build(
        cells: Int,
        evaluate: (Double, Double, Double) -> Double,
        progress: (Double) -> Unit,
        check: () -> Unit,
        triangle: (Point3D, Point3D, Point3D) -> Unit
    ) {
        val grid = cells.coerceIn(1, 40)
        val side = grid + 1
        val samples = DoubleArray(side * side * side)
        val step = 10.0 / grid
        fun slot(x: Int, y: Int, z: Int) = (z * side + y) * side + x
        for (z in 0..grid) {
            for (y in 0..grid) {
                check()
                for (x in 0..grid) {
                    samples[slot(x, y, z)] = evaluate(x * step - 5, y * step - 5, z * step - 5)
                }
            }
            progress(0.48 * (z + 1) / side)
        }

        val values = DoubleArray(8)
        val points = arrayOfNulls<Point3D>(12)
        val first = IntArray(12)
        val second = IntArray(12)
        val seen = BooleanArray(12)
        val loop = IntArray(12)
        val active = IntArray(4)
        fun connect(a: Int, b: Int) {
            if (first[a] == -1) first[a] = b else second[a] = b
            if (first[b] == -1) first[b] = a else second[b] = a
        }
        for (z in 0 until grid) {
            for (y in 0 until grid) {
                check()
                for (x in 0 until grid) {
                    var mask = 0
                    var valid = true
                    for ((i, offset) in corners.withIndex()) {
                        val sample = samples[slot(x + offset[0], y + offset[1], z + offset[2])]
                        values[i] = sample
                        valid = valid && sample.isFinite()
                        if (sample < 0) mask = mask or (1 shl i)
                    }
                    if (!valid || mask == 0 || mask == 255) continue
                    first.fill(-1)
                    second.fill(-1)
                    seen.fill(false)
                    for ((edge, endpoints) in edges.withIndex()) {
                        val (a, b) = endpoints
                        val v0 = values[a]
                        val v1 = values[b]
                        points[edge] = if ((v0 < 0) == (v1 < 0)) null else {
                            val t = MarchingSquares.zeroFraction(v0, v1)
                            val p = corners[a]
                            val q = corners[b]
                            Point3D(
                                (x + p[0] + t * (q[0] - p[0])) * step - 5,
                                (y + p[1] + t * (q[1] - p[1])) * step - 5,
                                (z + p[2] + t * (q[2] - p[2])) * step - 5
                            )
                        }
                    }
                    for (face in faces) {
                        var count = 0
                        for (i in 4..7) if (points[face[i]] != null) active[count++] = face[i]
                        if (count == 2) connect(active[0], active[1])
                        if (count == 4) {
                            if (MarchingSquares.connectFirstPair(values[face[0]], values[face[1]], values[face[2]], values[face[3]])) {
                                connect(active[0], active[1])
                                connect(active[2], active[3])
                            } else {
                                connect(active[0], active[3])
                                connect(active[1], active[2])
                            }
                        }
                    }
                    for (edge in edges.indices) {
                        if (seen[edge] || first[edge] == -1) continue
                        var current = edge
                        var previous = -1
                        var count = 0
                        while (current >= 0 && !seen[current]) {
                            seen[current] = true
                            loop[count++] = current
                            val next = if (first[current] == previous) second[current] else first[current]
                            previous = current
                            current = next
                        }
                        if (current != edge || count < 3) continue
                        val a = points[loop[0]]!!
                        for (i in 1 until count - 1) triangle(a, points[loop[i]]!!, points[loop[i + 1]]!!)
                    }
                }
            }
            progress(0.48 + 0.52 * (z + 1) / grid)
        }
    }
}
