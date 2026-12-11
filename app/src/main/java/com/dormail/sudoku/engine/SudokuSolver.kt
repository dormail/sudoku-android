package com.dormail.sudoku.engine

import kotlin.random.Random

/**
 * Backtracking solver using bitmasks for candidates and "fewest candidates first"
 * cell selection. Grids are IntArray(81), row-major, 0 = empty, 1..9 = digit.
 */
object SudokuSolver {
    private const val ALL = 0x3FE // bits 1..9

    fun row(i: Int) = i / 9
    fun col(i: Int) = i % 9
    fun box(i: Int) = (i / 27) * 3 + (i % 9) / 3

    /** Number of solutions, counting stops at [limit]. Returns 0 for an invalid grid. */
    fun countSolutions(grid: IntArray, limit: Int = 2): Int {
        val g = grid.copyOf()
        val masks = initMasks(g) ?: return 0
        return search(g, masks[0], masks[1], masks[2], limit, null)
    }

    /** Solves [grid] (choosing randomly among candidates if [random] given). Null if unsolvable. */
    fun solve(grid: IntArray, random: Random? = null): IntArray? {
        val g = grid.copyOf()
        val masks = initMasks(g) ?: return null
        return if (search(g, masks[0], masks[1], masks[2], 1, random) == 1) g else null
    }

    private fun initMasks(g: IntArray): Array<IntArray>? {
        val rows = IntArray(9)
        val cols = IntArray(9)
        val boxes = IntArray(9)
        for (i in 0 until 81) {
            val v = g[i]
            if (v == 0) continue
            val bit = 1 shl v
            val r = row(i); val c = col(i); val b = box(i)
            if ((rows[r] or cols[c] or boxes[b]) and bit != 0) return null
            rows[r] = rows[r] or bit
            cols[c] = cols[c] or bit
            boxes[b] = boxes[b] or bit
        }
        return arrayOf(rows, cols, boxes)
    }

    /** On reaching [limit] the grid is left filled with the last solution found. */
    private fun search(
        g: IntArray, rows: IntArray, cols: IntArray, boxes: IntArray,
        limit: Int, random: Random?,
    ): Int {
        var best = -1
        var bestMask = 0
        var bestCount = 10
        for (i in 0 until 81) {
            if (g[i] != 0) continue
            val mask = ALL and (rows[row(i)] or cols[col(i)] or boxes[box(i)]).inv()
            val count = Integer.bitCount(mask)
            if (count == 0) return 0
            if (count < bestCount) {
                best = i; bestMask = mask; bestCount = count
                if (count == 1) break
            }
        }
        if (best == -1) return 1

        val digits = IntArray(bestCount)
        var n = 0
        for (d in 1..9) if (bestMask and (1 shl d) != 0) digits[n++] = d
        random?.let { digits.shuffle(it) }

        val r = row(best); val c = col(best); val b = box(best)
        var found = 0
        for (d in digits) {
            val bit = 1 shl d
            g[best] = d
            rows[r] = rows[r] or bit; cols[c] = cols[c] or bit; boxes[b] = boxes[b] or bit
            found += search(g, rows, cols, boxes, limit - found, random)
            if (found >= limit) return found
            rows[r] = rows[r] and bit.inv(); cols[c] = cols[c] and bit.inv(); boxes[b] = boxes[b] and bit.inv()
        }
        g[best] = 0
        return found
    }
}
