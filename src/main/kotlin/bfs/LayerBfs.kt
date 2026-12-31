package bfs

import java.lang.invoke.MethodHandles
import java.util.function.IntConsumer

class LayerBfs(
    private val graph: Graph,
    private val dist: IntArray,
    private val start: Int,
    chunkCount: Int,
    private val threshold: Int,
    private val parallelFor: (Int, (Int) -> Unit) -> Unit,
) {
    companion object {
        const val DEFAULT_CHUNKS = 16
        const val SEQUENTIAL_FRONTIER = 4000
        // Для CAS над элементами массива
        private val element = MethodHandles.arrayElementVarHandle(IntArray::class.java)
    }

    init {
        require(chunkCount > 0 && threshold >= 0)
        require(dist.size == graph.vertexCount && start in dist.indices)
    }

    private class Buffer(private val dist: IntArray) : IntConsumer {
        var data = IntArray(32)
        var size = 0
        var distance = 0

        override fun accept(v: Int) {
            // Пропускаем уже заполенных, не тратим лишний CAS
            if (element.getOpaque(dist, v) as Int != Graph.UNVISITED) return
            if (!element.compareAndSet(dist, v, Graph.UNVISITED, distance)) return

            if (size == data.size) {
                data = data.copyOf(2 * size)
            }

            data[size++] = v
        }
    }

    private val chunks = minOf(chunkCount, graph.vertexCount)
    private var current = Array(chunks) { Buffer(dist) }
    private var next = Array(chunks) { Buffer(dist) }
    private val prefix = IntArray(chunks + 1)
    private val firstBlock = IntArray(chunks)
    private val boundaries = IntArray(chunks + 1)

    fun run(): Int {
        dist[start] = 0
        current[0].data[0] = start
        current[0].size = 1
        prefix[1] = 1

        var size = 1
        var level = 0
        var processed = 0

        while (size > 0) {
            processed += size
            size = advance(size, level + 1)
            level++
        }

        return processed
    }

    /**
     Одна итерация BFS -- переход с одного слоя на следующий
    **/
    private fun advance(size: Int, distance: Int): Int {
        val parts = if (size < threshold) 1 else minOf(size, chunks)

        var block = 0

        for (p in 0 until parts) {
            boundaries[p] = (p.toLong() * size / parts).toInt()

            while (prefix[block + 1] <= boundaries[p]) {
                block++
            }

            firstBlock[p] = block
        }

        boundaries[parts] = size

        if (parts == 1) {
            expand(0, distance)
        } else {
            parallelFor(parts) { p -> expand(p, distance) }
        }

        val old = current
        current = next
        next = old

        for (p in 0 until parts) prefix[p + 1] = prefix[p] + current[p].size

        return prefix[parts]
    }

    /**
     Обработка части слоя (под номером p), distance -- расстояние до вершин следующего слоя
    **/
    private fun expand(p: Int, distance: Int) {
        val out = next[p]
        out.size = 0
        out.distance = distance

        var from = boundaries[p]
        val to = boundaries[p + 1]
        var block = firstBlock[p]

        while (from < to) {
            while (prefix[block + 1] <= from) block++

            val end = minOf(to, prefix[block + 1])
            val vertices = current[block].data
            val offset = prefix[block]

            for (i in from - offset until end - offset) {
                graph.forEachNeighbour(vertices[i], out)
            }

            from = end
        }
    }
}
