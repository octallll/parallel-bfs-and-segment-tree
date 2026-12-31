package bfs

import kotlin.random.Random

object Application {
    private const val DEFAULT_SIZE = 500
    private const val DEFAULT_RUNS = 5
    private const val DEFAULT_THREADS = 4
    private const val WARMUP_SIZE = 150
    private const val SEED = 572

    @JvmStatic
    fun main(args: Array<String>) {
        require(args.size <= 5) { "Expected: size runs threads chunks sequentialFrontier" }
        val size = argOrDefault(args, 0, DEFAULT_SIZE)
        val runs = argOrDefault(args, 1, DEFAULT_RUNS)
        val threads = argOrDefault(args, 2, DEFAULT_THREADS)
        val chunks = argOrDefault(args, 3, LayerBfs.DEFAULT_CHUNKS)
        val sequentialFrontier = argOrDefault(args, 4, LayerBfs.SEQUENTIAL_FRONTIER)

        require(size > 0 && runs > 0) { "Size and runs must be positive" }
        System.out.printf(
            "size=%dx%dx%d runs=%d threads=%d chunks=%d sequentialFrontier=%d cpus=%d%n",
            size, size, size, runs, threads, chunks, sequentialFrontier,
            Runtime.getRuntime().availableProcessors(),
        )

        val cube = Cube(size)
        val random = Random(SEED)
        val seqDistances = cube.newDistances()
        val parDistances = cube.newDistances()
        val queue = IntArray(cube.vertexCount)

        val small = Cube(minOf(WARMUP_SIZE, size))
        val corner = small.vertex(0, 0, 0)
        ParallelBfs.bfs(small, small.newDistances(), corner, threads, chunks, sequentialFrontier)
        SequentialBfs.bfs(small, small.newDistances(), corner)

        var fifoTotal = 0.0
        var parTotal = 0.0

        for (run in 1..runs) {
            val start = cube.vertex(random.nextInt(size), random.nextInt(size), random.nextInt(size))

            fun sequential(): Double {
                cube.resetDistances(seqDistances)
                return measure { SequentialBfs.bfs(cube, seqDistances, start, queue) }
            }

            fun parallel(): Double {
                cube.resetDistances(parDistances)
                return measure { ParallelBfs.bfs(cube, parDistances, start, threads, chunks, sequentialFrontier) }
            }

            val fifoTime: Double
            val parTime: Double
            if (run % 2 == 1) {
                fifoTime = sequential()
                parTime = parallel()
            } else {
                parTime = parallel()
                fifoTime = sequential()
            }
            check(seqDistances.contentEquals(parDistances)) { "FIFO and parallel BFS differ on run $run" }

            System.out.printf(
                "  run %d start=%s: FIFO %.0f ms, par %.0f ms%n",
                run, cube.coordinates(start).contentToString(), fifoTime, parTime,
            )

            fifoTotal += fifoTime
            parTotal += parTime
        }

        System.out.printf("seq (FIFO) average: %.0f ms%n", fifoTotal / runs)
        System.out.printf("par average: %.0f ms%n", parTotal / runs)
        System.out.printf("speedup FIFO/par = %.2f%n", fifoTotal / parTotal)
    }

    private fun argOrDefault(args: Array<String>, index: Int, defaultValue: Int): Int =
        if (args.size > index) args[index].toInt() else defaultValue

    private inline fun measure(action: () -> Unit): Double {
        val start = System.nanoTime()

        action()

        return (System.nanoTime() - start) / 1e6
    }
}
