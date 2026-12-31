package segmenttree

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import org.junit.jupiter.api.DisplayName

class SegmentTreeTest {
    @Test
    @DisplayName("A single-element tree supports all three operations")
    fun singleElement() {
        val tree = SegmentTree(longArrayOf(7))
        tree.rangeAdd(0, 0, 5)
        assertEquals(12L, tree.pointQuery(0))
        tree.pointAssign(0, -3)
        assertEquals(-3L, tree.rangeSum(0, 0))
    }

    @Test
    @DisplayName("Empty batches leave the tree unchanged")
    fun emptyBatchesLeaveTreeUnchanged() {
        val tree = SegmentTree(16)
        tree.rangeAdd(0, 7, 5)
        val before = tree.copy()
        for (op in Operation.entries) {
            val batch = Batch(op, longArrayOf())
            SequentialBatch.applyInOrder(tree, batch, longArrayOf())
            ParallelBatch.apply(tree, batch, longArrayOf(), parallelism = 4)
            assertContentEquals(before.sum, tree.sum)
            assertContentEquals(before.lazy, tree.lazy)
        }
    }

    @Test
    @DisplayName("Range sums include pending additions without modifying the tree")
    fun queriesReadPendingAddsWithoutPushing() {
        val tree = SegmentTree(16)
        tree.rangeAdd(4, 7, -3)
        tree.rangeAdd(0, 15, 10)
        val before = tree.copy()
        val batch = Batch(Operation.RANGE_SUM, longArrayOf(0, 15, 0, 3, 5, 0, 6, 6, 0))
        val answers = LongArray(batch.size)
        ParallelBatch.apply(tree, batch, answers, parallelism = 4, topLevels = 2)
        assertContentEquals(longArrayOf(148, 24, 7), answers)
        assertContentEquals(before.sum, tree.sum)
        assertContentEquals(before.lazy, tree.lazy)
    }

    @Test
    @DisplayName("Full and partial range additions propagate in batch order")
    fun fullAndPartialAddsPushInBatchOrder() {
        val tree = SegmentTree(16)
        tree.rangeAdd(0, 15, 5)
        val batch = Batch(Operation.RANGE_ADD, longArrayOf(
            0, 3, 2,
            1, 1, 10,
            0, 3, -3,
            2, 3, 4,
            0, 15, 1,
        ))
        val reference = tree.copy()
        SequentialBatch.applyInOrder(reference, batch)
        ParallelBatch.apply(tree, batch, parallelism = 4, topLevels = 2)

        assertContentEquals(reference.sum, tree.sum)
        assertContentEquals(reference.lazy, tree.lazy)
        assertEquals(38L, tree.rangeSum(0, 3))
        assertEquals(110L, tree.rangeSum(0, 15))
    }

    @Test
    @DisplayName("The last assignment wins across chunk boundaries")
    fun lastAssignmentWinsAcrossChunks() {
        val tree = SegmentTree(16)
        tree.rangeAdd(0, 15, 10)
        val args = LongArray(3 * 4097)
        for (i in 0..4096) {
            args[3 * i] = 3
            args[3 * i + 2] = i.toLong()
        }
        ParallelBatch.apply(tree, Batch(Operation.ASSIGN, args), parallelism = 4, topLevels = 2)
        assertEquals(4096L, tree.pointQuery(3))
        assertEquals(4096L + 15 * 10, tree.rangeSum(0, 15))
    }

    @Test
    @DisplayName("Random batches produce the same results as a plain array")
    fun randomBatchesMatchPlainArray() {
        val random = Random(572)
        val values = LongArray(513) { random.nextLong(-1000, 1000) }
        val seq = SegmentTree(values)
        val par = seq.copy()

        for (op in listOf(Operation.RANGE_ADD, Operation.ASSIGN, Operation.RANGE_SUM)) {
            val expected = LongArray(5000)
            val args = LongArray(3 * expected.size)
            for (i in expected.indices) {
                val a = random.nextInt(values.size)
                val b = random.nextInt(values.size)
                val l = if (op == Operation.ASSIGN) a else minOf(a, b)
                val r = maxOf(a, b)
                val x = random.nextLong(-1000, 1000)
                args[3 * i] = l.toLong()
                args[3 * i + 1] = r.toLong()
                args[3 * i + 2] = x
                when (op) {
                    Operation.ASSIGN -> values[l] = x
                    Operation.RANGE_ADD -> for (j in l..r) values[j] += x
                    Operation.RANGE_SUM -> expected[i] = (l..r).sumOf { values[it] }
                }
            }

            val batch = Batch(op, args)
            val seqAnswers = LongArray(batch.size)
            val parAnswers = LongArray(batch.size)
            SequentialBatch.applyInOrder(seq, batch, seqAnswers)
            ParallelBatch.apply(par, batch, parAnswers, parallelism = 4)
            if (op == Operation.RANGE_SUM) {
                assertContentEquals(expected, seqAnswers)
                assertContentEquals(expected, parAnswers)
            }
            for (tree in listOf(seq, par)) {
                for (i in values.indices) assertEquals(values[i], tree.pointQuery(i), "$op at $i")
            }
        }
    }
}
