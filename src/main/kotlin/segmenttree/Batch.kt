package segmenttree

enum class Operation {
    ASSIGN,

    RANGE_ADD,

    RANGE_SUM,
}

/** Батч из операций одного типа: по три аргумента на операцию, лежат подряд. */
class Batch(val operation: Operation, val args: LongArray) {
    init {
        require(args.size % 3 == 0) { "Expected three arguments per operation" }
    }

    val size: Int get() = args.size / 3
}
