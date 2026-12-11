package com.dormail.sudoku.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SudokuGeneratorTest {

    private fun assertValidSolution(g: IntArray) {
        for (unit in 0 until 9) {
            val r = (0 until 9).map { g[unit * 9 + it] }.toSet()
            val c = (0 until 9).map { g[it * 9 + unit] }.toSet()
            val b = (0 until 81).filter { SudokuSolver.box(it) == unit }.map { g[it] }.toSet()
            assertEquals((1..9).toSet(), r)
            assertEquals((1..9).toSet(), c)
            assertEquals((1..9).toSet(), b)
        }
    }

    @Test
    fun generatedPuzzlesHaveUniqueMatchingSolution() {
        val gen = SudokuGenerator(Random(42))
        for (d in Difficulty.entries) repeat(5) {
            val p = gen.generate(d)
            assertValidSolution(p.solution)
            assertEquals(1, SudokuSolver.countSolutions(p.givens))
            for (i in 0 until 81) if (p.givens[i] != 0) assertEquals(p.solution[i], p.givens[i])
            val clues = p.givens.count { it != 0 }
            assertTrue("$d has $clues clues", clues <= d.targetClues + 6)
        }
    }

    @Test
    fun solverRejectsInvalidGrid() {
        val g = IntArray(81).also { it[0] = 5; it[1] = 5 }
        assertNull(SudokuSolver.solve(g))
        assertEquals(0, SudokuSolver.countSolutions(g))
    }

    @Test
    fun emptyGridHasMultipleSolutions() {
        assertEquals(2, SudokuSolver.countSolutions(IntArray(81), 2))
    }
}
