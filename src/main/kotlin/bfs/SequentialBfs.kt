package bfs

import java.util.function.IntConsumer

object SequentialBfs {
    fun bfs(graph: Graph, dist: IntArray, start: Int, queue: IntArray = IntArray(graph.vertexCount)) {
        require(dist.size == graph.vertexCount && start in dist.indices)
        require(queue.size >= graph.vertexCount)

        var head = 0
        var tail = 0
        var distance = 0

        val visit = IntConsumer { v ->
            if (dist[v] == Graph.UNVISITED) {
                dist[v] = distance
                queue[tail++] = v
            }
        }

        dist[start] = 0
        queue[tail++] = start

        while (head < tail) {
            val u = queue[head++]

            distance = dist[u] + 1

            graph.forEachNeighbour(u, visit)
        }
    }
}
