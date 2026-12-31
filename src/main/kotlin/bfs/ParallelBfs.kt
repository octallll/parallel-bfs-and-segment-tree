package bfs

import java.util.concurrent.ForkJoinPool
import java.util.concurrent.RecursiveAction
import java.util.concurrent.RecursiveTask

object ParallelBfs {
    const val SEQUENTIAL_FRONTIER = LayerBfs.SEQUENTIAL_FRONTIER

    fun bfs(
        graph: Graph,
        dist: IntArray,
        start: Int,
        parallelism: Int,
        chunks: Int = LayerBfs.DEFAULT_CHUNKS,
        sequentialFrontier: Int = SEQUENTIAL_FRONTIER,
    ): Int {
        require(parallelism > 0)

        val traversal = LayerBfs(graph, dist, start, chunks, sequentialFrontier) { parts, body ->
            ParallelFor(0, parts, body).invoke()
        }

        ForkJoinPool(parallelism).use { pool ->
            return pool.invoke(object : RecursiveTask<Int>() {
                override fun compute() = traversal.run()
            })
        }
    }

    private class ParallelFor(
        private val from: Int,
        private val to: Int,
        private val body: (Int) -> Unit,
    ) : RecursiveAction() {
        override fun compute() {
            if (to - from == 1) {
                body(from)
            } else {
                val mid = (from + to) ushr 1
                invokeAll(ParallelFor(from, mid, body), ParallelFor(mid, to, body))
            }
        }
    }
}
