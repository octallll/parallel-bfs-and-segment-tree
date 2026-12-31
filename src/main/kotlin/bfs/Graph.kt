package bfs

import java.util.function.IntConsumer

interface Graph {
    val vertexCount: Int

    fun forEachNeighbour(vertex: Int, visit: IntConsumer)

    fun newDistances() = IntArray(vertexCount) { UNVISITED }

    fun resetDistances(dist: IntArray) = dist.fill(UNVISITED)

    companion object {
        const val UNVISITED = -1
    }
}

class AdjacencyList(private val edges: Array<IntArray>) : Graph {
    override val vertexCount = edges.size

    override fun forEachNeighbour(vertex: Int, visit: IntConsumer) {
        for (v in edges[vertex]) visit.accept(v)
    }
}
