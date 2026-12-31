package bfs

import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import org.junit.jupiter.api.DisplayName

class BfsTest {
    @Test
    @DisplayName("BFS handles cycles, duplicate edges and unreachable vertices")
    fun cyclesDuplicatesAndUnreachableVertices() {
        val graph = AdjacencyList(arrayOf(
            intArrayOf(0, 1, 1, 2),
            intArrayOf(3),
            intArrayOf(0, 3),
            intArrayOf(1),
            intArrayOf(),
        ))
        checkGraph(graph, 0, intArrayOf(0, 1, 1, 2, -1))
        checkGraph(graph, 4, intArrayOf(-1, -1, -1, -1, 0))
    }

    @Test
    @DisplayName("Distances in a cube match Manhattan distances")
    fun cubeDistancesAreManhattan() {
        val cube = Cube(65)
        val start = cube.vertex(32, 32, 32)
        val expected = IntArray(cube.vertexCount) { v ->
            val (x, y, z) = cube.coordinates(v)
            abs(x - 32) + abs(y - 32) + abs(z - 32)
        }
        checkGraph(cube, start, expected)
    }

    @Test
    @DisplayName("BFS finds the shortest path through the only opening in a wall")
    fun detourThroughSingleOpening() {
        val cube = Cube(5)
        val seq = cube.newDistances()
        for (x in 0..4) for (y in 0..4) {
            seq[cube.vertex(x, y, 1)] = -2
        }
        seq[cube.vertex(4, 4, 1)] = Graph.UNVISITED
        val par = seq.copyOf()
        val start = cube.vertex(0, 0, 0)
        SequentialBfs.bfs(cube, seq, start)
        ParallelBfs.bfs(cube, par, start, parallelism = 4, sequentialFrontier = 0)
        assertEquals(18, seq[cube.vertex(0, 0, 2)])
        assertContentEquals(seq, par)
    }

    @Test
    @DisplayName("BFS can reuse the distance array with a different start vertex")
    fun reuseDistancesWithAnotherStart() {
        val graph = AdjacencyList(arrayOf(intArrayOf(1, 2), intArrayOf(2), intArrayOf()))
        val dist = graph.newDistances()
        for (start in listOf(0, 1)) {
            graph.resetDistances(dist)
            val expected = graph.newDistances()
            SequentialBfs.bfs(graph, expected, start)
            ParallelBfs.bfs(graph, dist, start, parallelism = 4, sequentialFrontier = 0)
            assertContentEquals(expected, dist)
        }
    }

    @Test
    @DisplayName("A neighbour shared by 4096 vertices is processed only once")
    fun sharedNeighbourIsProcessedOnce() {
        val width = 4096
        val graph = AdjacencyList(Array(width + 2) { v ->
            when (v) {
                0 -> IntArray(width) { it + 1 }
                in 1..width -> intArrayOf(width + 1)
                else -> intArrayOf()
            }
        })
        val dist = graph.newDistances()
        val processed = ParallelBfs.bfs(graph, dist, 0, parallelism = 4)
        assertEquals(graph.vertexCount, processed)
        assertEquals(2, dist[width + 1])
    }

    @Test
    @DisplayName("BFS distances match edge relaxation on a random directed graph")
    fun randomDirectedGraphMatchesShortestPaths() {
        val random = Random(572)
        val n = 50
        val edges = Array(n) { IntArray(random.nextInt(1, 8)) { random.nextInt(n) } }
        val expected = IntArray(n) { n }
        expected[0] = 0

        // Независимый эталон через релаксацию рёбер.
        repeat(n - 1) {
            for (u in edges.indices) for (v in edges[u]) {
                expected[v] = minOf(expected[v], expected[u] + 1)
            }
        }
        for (v in expected.indices) if (expected[v] == n) expected[v] = -1
        checkGraph(AdjacencyList(edges), 0, expected)
    }

    private fun checkGraph(graph: Graph, start: Int, expected: IntArray) {
        val seq = graph.newDistances()
        val par = graph.newDistances()
        SequentialBfs.bfs(graph, seq, start)
        val count = ParallelBfs.bfs(graph, par, start, parallelism = 4, chunks = 7, sequentialFrontier = 0)
        assertContentEquals(expected, seq)
        assertContentEquals(expected, par)
        assertEquals(expected.count { it >= 0 }, count)
    }
}
