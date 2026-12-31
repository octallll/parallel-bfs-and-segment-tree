package segmenttree

import kotlin.random.Random

object Application {
    private const val DEFAULT_SIZE = 10000000
    private const val DEFAULT_OPERATIONS = 500000
    private const val DEFAULT_RUNS = 5
    private const val DEFAULT_THREADS = 4
    private const val MAX_VALUE = 1000000000L
    private const val MAX_DELTA = 1000000L

    private val OPERATIONS = Operation.entries

    @JvmStatic
    fun main(args: Array<String>) {
        val size = argOrDefault(args, 0, DEFAULT_SIZE)
        val operations = argOrDefault(args, 1, DEFAULT_OPERATIONS)
        val runs = argOrDefault(args, 2, DEFAULT_RUNS)
        val threads = argOrDefault(args, 3, DEFAULT_THREADS)

        require(size > 0 && operations > 0 && runs > 0 && threads > 0)
        System.out.printf(
            "size=%d operations=%d runs=%d threads=%d topLevels=%d cpus=%d%n",
            size, operations, runs, threads, BatchProcessor.TOP_LEVELS, Runtime.getRuntime().availableProcessors(),
        )

        val random = Random(572)
        val values = LongArray(size) { random.nextLong(MAX_VALUE) }
        val seqTree = SegmentTree(values)
        val parTree = SegmentTree(values)
        val seqAnswers = LongArray(operations)
        val parAnswers = LongArray(operations)
        val seqTotal = DoubleArray(OPERATIONS.size)
        val parTotal = DoubleArray(OPERATIONS.size)

        for (run in 0..runs) {
            for (operation in OPERATIONS) {
                val batch = randomBatch(operation, operations, size, random)
                fun sequential() = measure { SequentialBatch.applyInOrder(seqTree, batch, seqAnswers) }
                fun parallel() = measure { ParallelBatch.apply(parTree, batch, parAnswers, threads) }

                val seqTime: Double
                val parTime: Double
                if (run % 2 == 1) {
                    seqTime = sequential()
                    parTime = parallel()
                } else {
                    parTime = parallel()
                    seqTime = sequential()
                }

                check(seqTree.sum.contentEquals(parTree.sum) && seqTree.lazy.contentEquals(parTree.lazy)) {
                    "Trees differ after $operation in run $run"
                }
                if (operation == Operation.RANGE_SUM) {
                    check(seqAnswers.contentEquals(parAnswers)) {
                        "Answers differ in run $run"
                    }
                }
                if (run == 0) continue
                System.out.printf("  run %d %-10s seq %6.1f ms, par %6.1f ms%n",
                    run, operation, seqTime, parTime)
                seqTotal[operation.ordinal] += seqTime
                parTotal[operation.ordinal] += parTime
            }
        }

        fun report(name: String, seq: Double, par: Double) {
            System.out.printf(
                "%-10s avg: seq %.1f ms, par %.1f ms, seq/par %.2f%n",
                name, seq / runs, par / runs, seq / par,
            )
        }
        for (op in OPERATIONS) {
            report(op.name, seqTotal[op.ordinal], parTotal[op.ordinal])
        }
        report("all", seqTotal.sum(), parTotal.sum())
    }

    private fun randomBatch(operation: Operation, count: Int, size: Int, random: Random): Batch {
        val args = LongArray(3 * count)

        for (i in 0 until count) {
            when (operation) {
                Operation.ASSIGN -> {
                    args[3 * i] = random.nextInt(size).toLong()
                    args[3 * i + 2] = random.nextLong(MAX_VALUE)
                }

                Operation.RANGE_ADD, Operation.RANGE_SUM -> {
                    val a = random.nextInt(size)
                    val b = random.nextInt(size)

                    args[3 * i] = minOf(a, b).toLong()
                    args[3 * i + 1] = maxOf(a, b).toLong()
                    args[3 * i + 2] = random.nextLong(2 * MAX_DELTA) - MAX_DELTA
                }
            }
        }

        return Batch(operation, args)
    }

    private fun argOrDefault(args: Array<String>, index: Int, defaultValue: Int): Int =
        if (args.size > index) args[index].toInt() else defaultValue

    private inline fun measure(action: () -> Unit): Double {
        val start = System.nanoTime()

        action()

        return (System.nanoTime() - start) / 1e6
    }
}
