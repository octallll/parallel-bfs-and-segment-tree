package segmenttree

class BatchProcessor(
    private val tree: SegmentTree,
    private val batch: Batch,
    private val results: LongArray?,
    private val topLevels: Int,
    private val forParts: (Int, (Int) -> Unit) -> Unit,
) {
    companion object {
        const val TOP_LEVELS = 8
        private const val OPS_PER_CHUNK = 4096
    }

    init {
        require(topLevels >= 1) { "Top levels must be positive: $topLevels" }
        if (batch.operation == Operation.RANGE_SUM) require(results != null && results.size >= batch.size)
    }

    private val subtrees = 1 shl topLevels
    private val chunks = (batch.size + OPS_PER_CHUNK - 1) / OPS_PER_CHUNK
    private val shift = tree.levels - topLevels

    val direct = topLevels >= tree.levels || batch.size == 0

    fun run() {
        if (direct) {
            SequentialBatch.applyInOrder(tree, batch, results)
            return
        }

        when (batch.operation) {
            Operation.RANGE_SUM -> sums()
            Operation.ASSIGN -> assigns()
            Operation.RANGE_ADD -> additions()
        }
    }

    private fun sums() {
        val answers = requireNotNull(results) { "Range sums need results" }
        val args = batch.args

        forParts(chunks) { chunk ->
            val to = minOf(batch.size, (chunk + 1) * OPS_PER_CHUNK)

            for (i in chunk * OPS_PER_CHUNK until to) {
                answers[i] = tree.rangeSum(args[3 * i].toInt(), args[3 * i + 1].toInt())
            }
        }
    }

    private fun assigns() {
        val args = batch.args
        val counts = IntArray(chunks * subtrees)

        forParts(chunks) { chunk ->
            val to = minOf(batch.size, (chunk + 1) * OPS_PER_CHUNK)

            for (i in chunk * OPS_PER_CHUNK until to) {
                val index = args[3 * i].toInt()
                require(index in 0 until tree.size)
                counts[chunk * subtrees + (index ushr shift)]++
            }
        }

        val (starts, positions) = layout(counts)
        val order = IntArray(batch.size)

        forParts(chunks) { chunk ->
            val to = minOf(batch.size, (chunk + 1) * OPS_PER_CHUNK)
            val cursor = positions[chunk]

            for (i in chunk * OPS_PER_CHUNK until to) {
                val subtree = args[3 * i].toInt() ushr shift
                order[cursor[subtree]++] = i
            }
        }

        forParts(subtrees) { subtree ->
            val root = subtrees + subtree

            for (position in starts[subtree] until starts[subtree + 1]) {
                val offset = 3 * order[position]
                tree.assignInSubtree(root, args[offset].toInt(), args[offset + 2])
            }
        }

        tree.rebuildAbove(subtrees)
    }

    /**
     Для памяти того, что на границе поддерева нужно протолкнуть очередной modify
     **/
    private class Updates(capacity: Int) {
        var offsets = IntArray(capacity)
        var pending = LongArray(capacity)
        var size = 0

        fun append(offset: Int, add: Long) {
            if (size == offsets.size) {
                offsets = offsets.copyOf(size * 2)
                pending = pending.copyOf(size * 2)
            }

            offsets[size] = offset
            pending[size] = add
            size++
        }
    }

    private fun additions() {
        val args = batch.args
        val updates = Array(subtrees) { Updates(1 + 2 * batch.size / subtrees) }
        val top = tree.lazy.copyOf(2 * subtrees)

        for (i in 0 until batch.size) {
            val offset = 3 * i
            val l = args[offset].toInt()
            val r = args[offset + 1].toInt() + 1

            require(l in 0..<r && r <= tree.size)

            split(top, updates, offset, l, r, 1, 0, tree.leaves)
        }

        top.copyInto(tree.lazy, endIndex = subtrees)

        forParts(subtrees) { subtree ->
            val root = subtrees + subtree
            val nl = subtree shl shift
            val nr = (subtree + 1) shl shift
            val list = updates[subtree]

            for (i in 0 until list.size) {
                val offset = list.offsets[i]

                tree.lazy[root] = list.pending[i]
                tree.modify(args[offset].toInt(), args[offset + 1].toInt() + 1, args[offset + 2], root, nl, nr)
            }

            tree.lazy[root] = top[root]
            tree.pull(root, nr - nl)
        }

        tree.rebuildAbove(subtrees)
    }

    /**
     Делит на независимые поддеревья (subtrees)
    **/
    private fun split(
        top: LongArray, updates: Array<Updates>, offset: Int,
        ql: Int, qr: Int, node: Int, nl: Int, nr: Int,
    ) {
        if (qr <= nl || nr <= ql) return

        if (ql <= nl && nr <= qr) {
            top[node] += batch.args[offset + 2]
            return
        }

        if (node >= subtrees) {
            updates[node - subtrees].append(offset, top[node])
        } else {
            top[2 * node] += top[node]
            top[2 * node + 1] += top[node]

            val mid = (nl + nr) / 2

            split(top, updates, offset, ql, qr, 2 * node, nl, mid)
            split(top, updates, offset, ql, qr, 2 * node + 1, mid, nr)
        }

        top[node] = 0L
    }

    /**
    Возвращает куда записывать операции каждого чанка
     **/
    private fun layout(counts: IntArray): Pair<IntArray, Array<IntArray>> {
        val starts = IntArray(subtrees + 1)
        val positions = Array(chunks) { IntArray(subtrees) }
        var total = 0

        for (subtree in 0 until subtrees) {
            starts[subtree] = total

            for (chunk in 0 until chunks) {
                positions[chunk][subtree] = total
                total += counts[chunk * subtrees + subtree]
            }
        }

        starts[subtrees] = total

        return starts to positions
    }
}
