package segmenttree

class SegmentTree(val size: Int) {
    val levels = levelsFor(size)
    val leaves = 1 shl levels
    val sum = LongArray(2 * leaves)
    val lazy = LongArray(leaves)

    constructor(values: LongArray) : this(values.size) {
        values.copyInto(sum, leaves)
        rebuildAbove(leaves)
    }

    fun copy(): SegmentTree = SegmentTree(size).also {
        sum.copyInto(it.sum)
        lazy.copyInto(it.lazy)
    }

    private companion object {
        fun levelsFor(size: Int): Int {
            require(size >= 1) { "Size must be positive: $size" }
            return 32 - Integer.numberOfLeadingZeros(size - 1)
        }
    }

    fun pull(v: Int, length: Int) {
        sum[v] = sum[2 * v] + sum[2 * v + 1] + lazy[v] * length
    }

    fun rebuildAbove(first: Int) {
        var width = first
        var length = leaves / first

        while (width > 1) {
            width /= 2
            length *= 2

            for (v in width until 2 * width) pull(v, length)
        }
    }

    fun pointQuery(i: Int): Long {
        require(i in 0 until size) { "Invalid index: $i" }

        var v = leaves + i
        var value = sum[v]

        while (v > 1) {
            v /= 2
            value += lazy[v]
        }

        return value
    }

    fun pointAssign(i: Int, value: Long) = assignInSubtree(1, i, value)

    fun assignInSubtree(root: Int, i: Int, value: Long) {
        val delta = value - pointQuery(i)
        var v = leaves + i

        while (v >= root) {
            sum[v] += delta
            v /= 2
        }
    }

    fun rangeAdd(l: Int, r: Int, x: Long) {
        require(l in 0..r && r < size) { "Range must be inside [0, $size): $l..$r" }
        modify(l, r + 1, x)
    }

    private fun applyAdd(node: Int, len: Int, add: Long) {
        sum[node] += add * len
        if (node < leaves) lazy[node] += add
    }

    private fun push(node: Int, len: Int) {
        val add = lazy[node]
        if (add == 0L) return

        applyAdd(2 * node, len / 2, add)
        applyAdd(2 * node + 1, len / 2, add)
        lazy[node] = 0L
    }

    fun modify(
        ql: Int, qr: Int, add: Long,
        node: Int = 1, nl: Int = 0, nr: Int = leaves,
    ) {
        if (qr <= nl || nr <= ql) return

        if (ql <= nl && nr <= qr) {
            applyAdd(node, nr - nl, add)
            return
        }

        push(node, nr - nl)
        val mid = (nl + nr) / 2

        modify(ql, qr, add, 2 * node, nl, mid)
        modify(ql, qr, add, 2 * node + 1, mid, nr)

        sum[node] = sum[2 * node] + sum[2 * node + 1]
    }

    fun rangeSum(l: Int, r: Int): Long {
        require(l in 0..r && r < size) { "Range must be inside [0, $size): $l..$r" }
        return sum(l, r + 1)
    }

    private fun sum(
        ql: Int, qr: Int,
        node: Int = 1, nl: Int = 0, nr: Int = leaves,
        pending: Long = 0L,
    ): Long {
        if (ql <= nl && nr <= qr) return sum[node] + pending * (nr - nl)
        if (nr <= ql || qr <= nl) return 0L

        val add = pending + lazy[node]
        val mid = (nl + nr) / 2

        return sum(ql, qr, 2 * node, nl, mid, add) +
            sum(ql, qr, 2 * node + 1, mid, nr, add)
    }
}
