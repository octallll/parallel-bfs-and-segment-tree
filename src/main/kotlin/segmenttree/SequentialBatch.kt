package segmenttree

object SequentialBatch {
    fun applyInOrder(tree: SegmentTree, batch: Batch, results: LongArray? = null) {
        if (batch.operation == Operation.RANGE_SUM) {
            require(results != null && results.size >= batch.size) { "Range sums need results" }
        }

        val args = batch.args
        val answers = results.takeIf { batch.operation == Operation.RANGE_SUM }

        for (i in 0 until batch.size) {
            val a = args[3 * i].toInt()
            val b = args[3 * i + 1].toInt()

            when (batch.operation) {
                Operation.ASSIGN -> tree.pointAssign(a, args[3 * i + 2])
                Operation.RANGE_ADD -> tree.rangeAdd(a, b, args[3 * i + 2])
                Operation.RANGE_SUM -> answers!![i] = tree.rangeSum(a, b)
            }
        }
    }
}
