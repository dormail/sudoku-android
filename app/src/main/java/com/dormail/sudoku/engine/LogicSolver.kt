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
 * One deduction. Either a [placement] of [digit], or [eliminations] (cell -> bitmask of digits
 * that can't go there). [pattern] are the cells that make the technique work, [units] the
 * rows/columns/boxes it's about (see [LogicSolver.unitName]), [digits] a bitmask of the digits
 * it's about. For wings, [pattern] starts with the pivot.
 */
class Step(
    val technique: Technique,
    val placement: Int = -1,
    val digit: Int = 0,
    val eliminations: Map<Int, Int> = emptyMap(),
    val pattern: List<Int> = emptyList(),
    val units: List<Int> = emptyList(),
    val digits: Int = 0,
) {
    val isPlacement get() = placement >= 0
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
    const val ALL = 0x3FE

    /** 27 units: rows 0..8, columns 9..17, boxes 18..26. Boxes go left to right, top to bottom. */
    val UNITS: Array<IntArray> = Array(27) { u ->
        when {
            u < 9 -> IntArray(9) { u * 9 + it }
            u < 18 -> IntArray(9) { it * 9 + (u - 9) }
            else -> {
                val b = u - 18
                IntArray(9) { (b / 3 * 3 + it / 3) * 9 + b % 3 * 3 + it % 3 }
            }
        }
    }
    val PEERS: Array<IntArray> = Array(81) { i ->
        (0 until 81).filter { it != i && sees(it, i) }.toIntArray()
    }

    fun sees(a: Int, b: Int) = a / 9 == b / 9 || a % 9 == b % 9 ||
        SudokuSolver.box(a) == SudokuSolver.box(b)

    fun unitName(u: Int) = when {
        u < 9 -> "row ${u + 1}"
        u < 18 -> "column ${u - 8}"
        else -> "box ${u - 17}"
    }

    /** Candidates allowed by the numbers on the board; 0 for filled cells. */
    fun candidates(values: IntArray): IntArray = IntArray(81) { i ->
        if (values[i] != 0) 0 else {
            var m = ALL
            for (p in PEERS[i]) if (values[p] != 0) m = m and (1 shl values[p]).inv()
            m
        }
    }

    fun grade(givens: IntArray): Grade = Run(givens.copyOf(), candidates(givens)).solve()

    /**
     * The easiest next deduction from [values] with the given [candidates] (as a player's notes
     * would narrow them down), or null if none of the techniques apply.
     */
    fun nextStep(values: IntArray, candidates: IntArray): Step? =
        Run(values.copyOf(), candidates.copyOf()).next()

    private class Run(val v: IntArray, val cand: IntArray) {
        val steps = sortedMapOf<Technique, Int>()

        val finders: List<() -> Step?> = listOf(
            ::nakedSingle,
            ::hiddenSingle,
            ::lockedCandidates,
            { nakedSubset(2) },
            { hiddenSubset(2) },
            { nakedSubset(3) },
            { hiddenSubset(3) },
            { fish(2) },
            { nakedSubset(4) },
            { hiddenSubset(4) },
            { fish(3) },
            ::xyWing,
            ::xyzWing,
        )

        fun next(): Step? {
            if ((0 until 81).any { v[it] == 0 && cand[it] == 0 }) return null // contradiction
            for (f in finders) f()?.let { return it }
            return null
        }

        fun solve(): Grade {
            while (v.any { it == 0 }) {
                val step = next() ?: break
                apply(step)
                steps[step.technique] = (steps[step.technique] ?: 0) + 1
            }
            val level = if (v.any { it == 0 }) Grade.UNSOLVED_LEVEL
            else steps.keys.maxOfOrNull { it.level } ?: 1
            return Grade(level, steps, v)
        }

        fun apply(step: Step) {
            if (step.isPlacement) {
                val i = step.placement
                v[i] = step.digit
                cand[i] = 0
                val clear = (1 shl step.digit).inv()
                for (p in PEERS[i]) cand[p] = cand[p] and clear
            }
            for ((i, mask) in step.eliminations) cand[i] = cand[i] and mask.inv()
        }

        /** Adds [mask] for cell [i] to [out] if any of those digits is still a candidate there. */
        fun eliminate(out: MutableMap<Int, Int>, i: Int, mask: Int) {
            val hit = cand[i] and mask
            if (v[i] == 0 && hit != 0) out[i] = (out[i] ?: 0) or hit
        }

        fun nakedSingle(): Step? {
            for (i in 0 until 81) if (v[i] == 0 && Integer.bitCount(cand[i]) == 1) {
                return Step(Technique.NAKED_SINGLE, placement = i, digit = Integer.numberOfTrailingZeros(cand[i]), pattern = listOf(i))
            }
            return null
        }

        fun hiddenSingle(): Step? {
            // Boxes first: that's where people usually spot them.
            for (u in (18 until 27) + (0 until 18)) for (d in 1..9) {
                val bit = 1 shl d
                var where = -1
                var count = 0
                for (i in UNITS[u]) if (cand[i] and bit != 0) { where = i; count++ }
                if (count == 1) {
                    return Step(Technique.HIDDEN_SINGLE, placement = where, digit = d, pattern = listOf(where), units = listOf(u), digits = bit)
                }
            }
            return null
        }

        /** A digit confined to one line inside a box (pointing), or to one box inside a line (claiming). */
        fun lockedCandidates(): Step? {
            for (b in 18 until 27) for (d in 1..9) {
                val bit = 1 shl d
                val cells = UNITS[b].filter { cand[it] and bit != 0 }
                if (cells.size < 2) continue
                val lines = listOf(cells.map { it / 9 }.distinct(), cells.map { it % 9 + 9 }.distinct())
                for (line in lines) if (line.size == 1) {
                    val out = mutableMapOf<Int, Int>()
                    for (i in UNITS[line[0]]) if (i !in UNITS[b]) eliminate(out, i, bit)
                    if (out.isNotEmpty()) return Step(Technique.LOCKED_CANDIDATES, eliminations = out, pattern = cells, units = listOf(b, line[0]), digits = bit)
                }
            }
            for (u in 0 until 18) for (d in 1..9) {
                val bit = 1 shl d
                val cells = UNITS[u].filter { cand[it] and bit != 0 }
                if (cells.size < 2) continue
                val boxes = cells.map { SudokuSolver.box(it) }.distinct()
                if (boxes.size != 1) continue
                val box = 18 + boxes[0]
                val out = mutableMapOf<Int, Int>()
                for (i in UNITS[box]) if (i !in UNITS[u]) eliminate(out, i, bit)
                if (out.isNotEmpty()) return Step(Technique.LOCKED_CANDIDATES, eliminations = out, pattern = cells, units = listOf(u, box), digits = bit)
            }
            return null
        }

        /** n cells in a unit with only n candidates between them. */
        fun nakedSubset(n: Int): Step? {
            val technique = when (n) { 2 -> Technique.NAKED_PAIR; 3 -> Technique.NAKED_TRIPLE; else -> Technique.NAKED_QUAD }
            for (u in 0 until 27) {
                val unit = UNITS[u]
                val open = unit.filter { v[it] == 0 && Integer.bitCount(cand[it]) in 2..n }
                if (open.size < n) continue
                var found: Step? = null
                combinations(open.size, n) { idx ->
                    var union = 0
                    for (k in idx) union = union or cand[open[k]]
                    if (Integer.bitCount(union) == n) {
                        val chosen = idx.map { open[it] }
                        val out = mutableMapOf<Int, Int>()
                        for (i in unit) if (i !in chosen) eliminate(out, i, union)
                        if (out.isNotEmpty()) found = Step(technique, eliminations = out, pattern = chosen, units = listOf(u), digits = union)
                    }
                    found != null
                }
                found?.let { return it }
            }
            return null
        }

        /** n digits in a unit that fit only in the same n cells. */
        fun hiddenSubset(n: Int): Step? {
            val technique = when (n) { 2 -> Technique.HIDDEN_PAIR; 3 -> Technique.HIDDEN_TRIPLE; else -> Technique.HIDDEN_QUAD }
            for (u in 0 until 27) {
                val unit = UNITS[u]
                val positions = IntArray(10) // bit k = unit[k] can hold digit d
                for (d in 1..9) for (k in 0 until 9) if (cand[unit[k]] and (1 shl d) != 0) positions[d] = positions[d] or (1 shl k)
                val digits = (1..9).filter { Integer.bitCount(positions[it]) in 2..n }
                if (digits.size < n) continue
                var found: Step? = null
                combinations(digits.size, n) { idx ->
                    var cells = 0
                    var keep = 0
                    for (k in idx) { cells = cells or positions[digits[k]]; keep = keep or (1 shl digits[k]) }
                    if (Integer.bitCount(cells) == n) {
                        val chosen = (0 until 9).filter { cells and (1 shl it) != 0 }.map { unit[it] }
                        val out = mutableMapOf<Int, Int>()
                        for (i in chosen) eliminate(out, i, keep.inv() and ALL)
                        if (out.isNotEmpty()) found = Step(technique, eliminations = out, pattern = chosen, units = listOf(u), digits = keep)
                    }
                    found != null
                }
                found?.let { return it }
            }
            return null
        }

        /** X-wing (n = 2) and swordfish (n = 3), with rows or columns as base lines. */
        fun fish(n: Int): Step? {
            val technique = if (n == 2) Technique.X_WING else Technique.SWORDFISH
            for (d in 1..9) {
                val bit = 1 shl d
                for (byRow in listOf(true, false)) {
                    fun cell(a: Int, b: Int) = if (byRow) a * 9 + b else b * 9 + a
                    val lineMask = IntArray(9) // positions of d across each base line
                    for (a in 0 until 9) for (b in 0 until 9) if (cand[cell(a, b)] and bit != 0) lineMask[a] = lineMask[a] or (1 shl b)
                    val lines = (0 until 9).filter { Integer.bitCount(lineMask[it]) in 2..n }
                    if (lines.size < n) continue
                    var found: Step? = null
                    combinations(lines.size, n) { idx ->
                        var cover = 0
                        for (k in idx) cover = cover or lineMask[lines[k]]
                        if (Integer.bitCount(cover) == n) {
                            val base = idx.map { lines[it] }
                            val out = mutableMapOf<Int, Int>()
                            for (a in 0 until 9) if (a !in base) for (b in 0 until 9) if (cover and (1 shl b) != 0) eliminate(out, cell(a, b), bit)
                            if (out.isNotEmpty()) {
                                val pattern = base.flatMap { a -> (0 until 9).filter { lineMask[a] and (1 shl it) != 0 }.map { cell(a, it) } }
                                val baseUnits = base.map { if (byRow) it else it + 9 }
                                val coverUnits = (0 until 9).filter { cover and (1 shl it) != 0 }.map { if (byRow) it + 9 else it }
                                found = Step(technique, eliminations = out, pattern = pattern, units = baseUnits + coverUnits, digits = bit)
                            }
                        }
                        found != null
                    }
                    found?.let { return it }
                }
            }
            return null
        }

        /** Pivot {a,b} seeing pincers {a,c} and {b,c}: c goes from cells seeing both pincers. */
        fun xyWing(): Step? {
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
                    val out = mutableMapOf<Int, Int>()
                    for (i in PEERS[p]) if (i != pivot && i != q && sees(i, q)) eliminate(out, i, c)
                    if (out.isNotEmpty()) return Step(Technique.XY_WING, eliminations = out, pattern = listOf(pivot, p, q), digits = c)
                }
            }
            return null
        }

        /** Pivot {a,b,c} seeing pincers {a,c} and {b,c}: c goes from cells seeing all three. */
        fun xyzWing(): Step? {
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
                    val out = mutableMapOf<Int, Int>()
                    for (i in PEERS[pivot]) if (i != p && i != q && sees(i, p) && sees(i, q)) eliminate(out, i, c)
                    if (out.isNotEmpty()) return Step(Technique.XYZ_WING, eliminations = out, pattern = listOf(pivot, p, q), digits = c)
                }
            }
            return null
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
