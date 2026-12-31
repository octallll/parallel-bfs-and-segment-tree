package segmenttree

import java.util.concurrent.ForkJoinPool
import java.util.concurrent.RecursiveAction

object ParallelBatch {
    const val TOP_LEVELS = BatchProcessor.TOP_LEVELS

    fun apply(
        tree: SegmentTree,
        batch: Batch,
        results: LongArray? = null,
        parallelism: Int,
        topLevels: Int = TOP_LEVELS,
    ) {
        require(parallelism >= 1) { "Parallelism must be positive: $parallelism" }

        val processor = BatchProcessor(tree, batch, results, topLevels) { count, body ->
            ParallelFor(0, count, body).invoke()
        }

        if (processor.direct) {
            processor.run()
            return
        }

        ForkJoinPool(parallelism).use { pool ->
            pool.invoke(object : RecursiveAction() {
                override fun compute() = processor.run()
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
                return
            }

            val mid = (from + to) ushr 1

            invokeAll(ParallelFor(from, mid, body), ParallelFor(mid, to, body))
        }
    }
}
