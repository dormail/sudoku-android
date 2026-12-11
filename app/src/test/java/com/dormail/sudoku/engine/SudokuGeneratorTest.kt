package com.dormail.sudoku.engine

import org.junit.Assert.assertArrayEquals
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
        val gen = SudokuGenerator(Random(42), timeBudgetMs = 300)
        for (d in Difficulty.entries) repeat(3) {
            val p = gen.generate(d)
            assertValidSolution(p.solution)
            assertEquals(1, SudokuSolver.countSolutions(p.givens))
            for (i in 0 until 81) if (p.givens[i] != 0) assertEquals(p.solution[i], p.givens[i])
        }
    }

    @Test
    fun everyDifficultyHitsItsLevels() {
        val gen = SudokuGenerator(Random(1))
        for (d in Difficulty.entries) repeat(5) {
            val p = gen.generate(d)
            assertTrue("$d got level ${p.grade.level}", p.grade.level in d.levels)
            assertTrue(p.givens.count { it != 0 } >= d.minClues)
        }
    }

    @Test
    fun expertNeedsMoreThanSingles() {
        val g = SudokuGenerator(Random(3)).generate(Difficulty.EXPERT).grade
        assertTrue(g.steps.keys.any { it.level >= 3 })
    }

    /**
     * Every elimination must be sound: whatever the logic solver fills in has to match the
     * real solution, and a puzzle it calls solved must be solved completely and correctly.
     */
    @Test
    fun logicSolverNeverContradictsTheSolution() {
        val random = Random(7)
        val levels = IntArray(6)
        repeat(400) {
            val solution = SudokuSolver.solve(IntArray(81), random)!!
            val puzzle = solution.copyOf()
            for (i in (0 until 81).shuffled(random)) {
                val backup = puzzle[i]
                puzzle[i] = 0
                if (SudokuSolver.countSolutions(puzzle, 2) != 1) puzzle[i] = backup
            }
            val g = LogicSolver.grade(puzzle)
            levels[g.level]++
            for (i in 0 until 81) if (g.grid[i] != 0) assertEquals("cell $i", solution[i], g.grid[i])
            if (g.solved) assertArrayEquals(solution, g.grid)
        }
        println("Levels of 400 minimal puzzles (1..5): ${levels.drop(1)}")
        assertTrue(levels[1] + levels[2] > 0)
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
