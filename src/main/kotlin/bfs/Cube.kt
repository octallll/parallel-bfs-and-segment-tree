package bfs

import java.util.function.IntConsumer

class Cube(val n: Int) : Graph {
    init {
        require(n > 0)
    }

    private val plane = Math.multiplyExact(n, n)
    override val vertexCount = Math.multiplyExact(n, plane)

    fun vertex(x: Int, y: Int, z: Int): Int = x + y * n + z * plane

    fun coordinates(vertex: Int) = intArrayOf(vertex % n, vertex / n % n, vertex / plane)

    override fun forEachNeighbour(vertex: Int, visit: IntConsumer) {
        val x = vertex % n
        val inPlane = vertex % plane
        if (vertex >= plane) visit.accept(vertex - plane)
        if (inPlane >= n) visit.accept(vertex - n)
        if (x > 0) visit.accept(vertex - 1)
        if (x < n - 1) visit.accept(vertex + 1)
        if (inPlane < plane - n) visit.accept(vertex + n)
        if (vertex < vertexCount - plane) visit.accept(vertex + plane)
    }
}
