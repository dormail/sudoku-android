package com.dormail.sudoku.engine

/** Solving techniques a person would use, grouped into levels of difficulty. */
enum class Technique(val level: Int, val label: String) {
    NAKED_SINGLE(1, "Naked single"),
    HIDDEN_SINGLE(1, "Hidden single"),
    LOCKED_CANDIDATES(2, "Pointing / claiming"),
    NAKED_PAIR(2, "Naked pair"),
    HIDDEN_PAIR(2, "Hidden pair"),
    NAKED_TRIPLE(3, "Naked triple"),
    HIDDEN_TRIPLE(3, "Hidden triple"),
    X_WING(3, "X-wing"),
    NAKED_QUAD(4, "Naked quad"),
    HIDDEN_QUAD(4, "Hidden quad"),
    SWORDFISH(4, "Swordfish"),
    XY_WING(4, "XY-wing"),
    XYZ_WING(4, "XYZ-wing"),
}

/**
 * How a person would solve a puzzle. [level] is the level of the hardest technique needed,
 * or [UNSOLVED_LEVEL] if the techniques here aren't enough (it then needs chains or guessing).
 * [steps] counts how often each technique was used, [grid] is how far it got (0 = unsolved).
 */
class Grade(val level: Int, val steps: Map<Technique, Int>, val grid: IntArray) {
    val solved get() = level != UNSOLVED_LEVEL

    companion object {
        const val UNSOLVED_LEVEL = 5
    }
}

/**
 * Solves with human techniques, always using the easiest one that makes progress, the way
 * a person would. Candidates are bitmasks (bit d set = d still possible).
 */
object LogicSolver {
    private const val ALL = 0x3FE

    /** 27 units: rows 0..8, columns 9..17, boxes 18..26. */
    private val UNITS: Array<IntArray> = Array(27) { u ->
        when {
            u < 9 -> IntArray(9) { u * 9 + it }
            u < 18 -> IntArray(9) { it * 9 + (u - 9) }
            else -> {
                val b = u - 18
                IntArray(9) { (b / 3 * 3 + it / 3) * 9 + b % 3 * 3 + it % 3 }
            }
        }
    }
    private val PEERS: Array<IntArray> = Array(81) { i ->
        (0 until 81).filter { it != i && sees(it, i) }.toIntArray()
    }

    private fun sees(a: Int, b: Int) = a / 9 == b / 9 || a % 9 == b % 9 ||
        SudokuSolver.box(a) == SudokuSolver.box(b)

    fun grade(givens: IntArray): Grade = Run(givens).solve()

    private class Run(givens: IntArray) {
        val v = givens.copyOf()
        val cand = IntArray(81)
        val steps = sortedMapOf<Technique, Int>()

        init {
            for (i in 0 until 81) if (v[i] == 0) {
                var m = ALL
                for (p in PEERS[i]) if (v[p] != 0) m = m and (1 shl v[p]).inv()
                cand[i] = m
            }
        }

        fun solve(): Grade {
            val techniques: List<Pair<Technique, () -> Boolean>> = listOf(
                Technique.NAKED_SINGLE to ::nakedSingle,
                Technique.HIDDEN_SINGLE to ::hiddenSingle,
                Technique.LOCKED_CANDIDATES to ::lockedCandidates,
                Technique.NAKED_PAIR to { nakedSubset(2) },
                Technique.HIDDEN_PAIR to { hiddenSubset(2) },
                Technique.NAKED_TRIPLE to { nakedSubset(3) },
                Technique.HIDDEN_TRIPLE to { hiddenSubset(3) },
                Technique.X_WING to { fish(2) },
                Technique.NAKED_QUAD to { nakedSubset(4) },
                Technique.HIDDEN_QUAD to { hiddenSubset(4) },
                Technique.SWORDFISH to { fish(3) },
                Technique.XY_WING to ::xyWing,
                Technique.XYZ_WING to ::xyzWing,
            )
            while (v.any { it == 0 }) {
                if ((0 until 81).any { v[it] == 0 && cand[it] == 0 }) break // contradiction
                val used = techniques.firstOrNull { it.second() }?.first ?: break
                steps[used] = (steps[used] ?: 0) + 1
            }
            val level = if (v.any { it == 0 }) Grade.UNSOLVED_LEVEL
            else steps.keys.maxOfOrNull { it.level } ?: 1
            return Grade(level, steps, v)
        }

        fun place(i: Int, d: Int) {
            v[i] = d
            cand[i] = 0
            val clear = (1 shl d).inv()
            for (p in PEERS[i]) cand[p] = cand[p] and clear
        }

        /** Removes [mask] from cell [i]; true if anything changed. */
        fun eliminate(i: Int, mask: Int): Boolean {
            if (v[i] != 0 || cand[i] and mask == 0) return false
            cand[i] = cand[i] and mask.inv()
            return true
        }

        fun nakedSingle(): Boolean {
            for (i in 0 until 81) if (v[i] == 0 && Integer.bitCount(cand[i]) == 1) {
                place(i, Integer.numberOfTrailingZeros(cand[i])); return true
            }
            return false
        }

        fun hiddenSingle(): Boolean {
            for (unit in UNITS) for (d in 1..9) {
                val bit = 1 shl d
                var where = -1
                var count = 0
                for (i in unit) if (cand[i] and bit != 0) { where = i; count++ }
                if (count == 1) { place(where, d); return true }
            }
            return false
        }

        /** A digit confined to one line inside a box (or one box inside a line). */
        fun lockedCandidates(): Boolean {
            var progress = false
            for (b in 18 until 27) for (lineBase in listOf(0, 9)) {
                for (d in 1..9) {
                    val bit = 1 shl d
                    val cells = UNITS[b].filter { cand[it] and bit != 0 }
                    if (cells.size < 2) continue
                    // Pointing: all of the box's d's in one row/column → clear rest of that line.
                    val line = if (lineBase == 0) cells.map { it / 9 }.distinct() else cells.map { it % 9 + 9 }.distinct()
                    if (line.size == 1) for (i in UNITS[line[0]]) if (i !in UNITS[b]) progress = eliminate(i, bit) || progress
                    if (progress) return true
                }
            }
            for (u in 0 until 18) for (d in 1..9) {
                val bit = 1 shl d
                val cells = UNITS[u].filter { cand[it] and bit != 0 }
                if (cells.size < 2) continue
                // Claiming: all of a line's d's in one box → clear rest of that box.
                val boxes = cells.map { SudokuSolver.box(it) }.distinct()
                if (boxes.size == 1) for (i in UNITS[18 + boxes[0]]) if (i !in UNITS[u]) progress = eliminate(i, bit) || progress
                if (progress) return true
            }
            return false
        }

        /** n cells in a unit with only n candidates between them. */
        fun nakedSubset(n: Int): Boolean {
            for (unit in UNITS) {
                val open = unit.filter { v[it] == 0 && Integer.bitCount(cand[it]) in 2..n }
                if (open.size < n) continue
                var progress = false
                combinations(open.size, n) { idx ->
                    var union = 0
                    for (k in idx) union = union or cand[open[k]]
                    if (Integer.bitCount(union) == n) {
                        val chosen = idx.map { open[it] }
                        for (i in unit) if (i !in chosen) progress = eliminate(i, union) || progress
                    }
                    progress
                }
                if (progress) return true
            }
            return false
        }

        /** n digits in a unit that fit only in the same n cells. */
        fun hiddenSubset(n: Int): Boolean {
            for (unit in UNITS) {
                val positions = IntArray(10) // bit k = unit[k] can hold digit d
                for (d in 1..9) for (k in 0 until 9) if (cand[unit[k]] and (1 shl d) != 0) positions[d] = positions[d] or (1 shl k)
                val digits = (1..9).filter { Integer.bitCount(positions[it]) in 2..n }
                if (digits.size < n) continue
                var progress = false
                combinations(digits.size, n) { idx ->
                    var cells = 0
                    var keep = 0
                    for (k in idx) { cells = cells or positions[digits[k]]; keep = keep or (1 shl digits[k]) }
                    if (Integer.bitCount(cells) == n) {
                        for (k in 0 until 9) if (cells and (1 shl k) != 0) progress = eliminate(unit[k], keep.inv() and ALL) || progress
                    }
                    progress
                }
                if (progress) return true
            }
            return false
        }

        /** X-wing (n = 2) and swordfish (n = 3), with rows or columns as base lines. */
        fun fish(n: Int): Boolean {
            for (d in 1..9) {
                val bit = 1 shl d
                for (byRow in listOf(true, false)) {
                    val lineMask = IntArray(9) // positions of d across each base line
                    for (a in 0 until 9) for (b in 0 until 9) {
                        val i = if (byRow) a * 9 + b else b * 9 + a
                        if (cand[i] and bit != 0) lineMask[a] = lineMask[a] or (1 shl b)
                    }
                    val lines = (0 until 9).filter { Integer.bitCount(lineMask[it]) in 2..n }
                    if (lines.size < n) continue
                    var progress = false
                    combinations(lines.size, n) { idx ->
                        var cover = 0
                        for (k in idx) cover = cover or lineMask[lines[k]]
                        if (Integer.bitCount(cover) == n) {
                            val base = idx.map { lines[it] }
                            for (a in 0 until 9) if (a !in base) for (b in 0 until 9) if (cover and (1 shl b) != 0) {
                                val i = if (byRow) a * 9 + b else b * 9 + a
                                progress = eliminate(i, bit) || progress
                            }
                        }
                        progress
                    }
                    if (progress) return true
                }
            }
            return false
        }

        /** Pivot {a,b} seeing pincers {a,c} and {b,c}: c goes from cells seeing both pincers. */
        fun xyWing(): Boolean {
            for (pivot in 0 until 81) {
                val pm = cand[pivot]
                if (v[pivot] != 0 || Integer.bitCount(pm) != 2) continue
                val pincers = PEERS[pivot].filter {
                    v[it] == 0 && Integer.bitCount(cand[it]) == 2 && Integer.bitCount(cand[it] and pm) == 1
                }
                for (x in pincers.indices) for (y in x + 1 until pincers.size) {
                    val p = pincers[x]; val q = pincers[y]
                    val c = cand[p] and pm.inv()
                    if (c != cand[q] and pm.inv() || (cand[p] and cand[q] and pm) != 0) continue
                    var progress = false
                    for (i in PEERS[p]) if (i != pivot && sees(i, q) && i != q) progress = eliminate(i, c) || progress
                    if (progress) return true
                }
            }
            return false
        }

        /** Pivot {a,b,c} seeing pincers {a,c} and {b,c}: c goes from cells seeing all three. */
        fun xyzWing(): Boolean {
            for (pivot in 0 until 81) {
                val pm = cand[pivot]
                if (v[pivot] != 0 || Integer.bitCount(pm) != 3) continue
                val pincers = PEERS[pivot].filter {
                    v[it] == 0 && Integer.bitCount(cand[it]) == 2 && cand[it] and pm == cand[it]
                }
                for (x in pincers.indices) for (y in x + 1 until pincers.size) {
                    val p = pincers[x]; val q = pincers[y]
                    if (cand[p] == cand[q]) continue
                    val c = cand[p] and cand[q]
                    if (Integer.bitCount(c) != 1) continue
                    var progress = false
                    for (i in PEERS[pivot]) if (i != p && i != q && sees(i, p) && sees(i, q)) progress = eliminate(i, c) || progress
                    if (progress) return true
                }
            }
            return false
        }

        /** Calls [block] with each n-subset of 0 until size; stops when it returns true. */
        fun combinations(size: Int, n: Int, block: (IntArray) -> Boolean) {
            val idx = IntArray(n) { it }
            while (true) {
                if (block(idx)) return
                var k = n - 1
                while (k >= 0 && idx[k] == size - n + k) k--
                if (k < 0) return
                idx[k]++
                for (j in k + 1 until n) idx[j] = idx[j - 1] + 1
            }
        }
    }
}
