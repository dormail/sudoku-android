package com.dormail.sudoku.engine

import kotlin.random.Random

/**
 * Levels are set by the hardest technique a puzzle needs (see [Technique.level]), not by
 * clue count:
 * - Easy: singles only, with extra clues left in
 * - Medium: singles only, as few clues as possible
 * - Hard: pointing/claiming, naked and hidden pairs
 * - Expert: triples, quads, X-wing, swordfish, XY-wing, XYZ-wing
 * - Extreme: none of these are enough; needs chains or trial and error
 *
 * Among random puzzles roughly 60% are Easy/Medium, 15% Hard, 7% Expert and 30% Extreme.
 */
enum class Difficulty(val label: String, val levels: IntRange, val minClues: Int = 0) {
    EASY("Easy", 1..1, minClues = 36),
    MEDIUM("Medium", 1..1),
    HARD("Hard", 2..2),
    EXPERT("Expert", 3..4),
    EXTREME("Extreme", Grade.UNSOLVED_LEVEL..Grade.UNSOLVED_LEVEL),
}

class Puzzle(val givens: IntArray, val solution: IntArray, val difficulty: Difficulty, val grade: Grade)

/**
 * Generates puzzles with exactly one solution:
 * 1. fill an empty grid with a randomized solver,
 * 2. blank cells in random order, keeping a removal only if the solution stays unique,
 * 3. grade the result with [LogicSolver] and start over until it matches the level.
 *
 * Hard levels are rare among random puzzles, so attempts are limited by [timeBudgetMs];
 * if time runs out, the closest puzzle found is used.
 */
class SudokuGenerator(
    private val random: Random = Random.Default,
    private val timeBudgetMs: Long = 4000,
) {

    fun generate(difficulty: Difficulty): Puzzle {
        val deadline = System.nanoTime() + timeBudgetMs * 1_000_000
        var best: Puzzle? = null
        while (true) {
            val p = candidate(difficulty)
            if (p.grade.level in difficulty.levels) return p
            if (best == null || distance(p, difficulty) < distance(best, difficulty)) best = p
            if (System.nanoTime() > deadline) return best
        }
    }

    // Too hard counts as further off than too easy by one level, so a fallback leans easier.
    private fun distance(p: Puzzle, d: Difficulty): Int {
        val level = p.grade.level
        return when {
            level < d.levels.first -> (d.levels.first - level) * 2
            level > d.levels.last -> (level - d.levels.last) * 2 + 1
            else -> 0
        }
    }

    private fun candidate(difficulty: Difficulty): Puzzle {
        val solution = SudokuSolver.solve(IntArray(81), random)
            ?: error("Empty grid must be solvable")
        val puzzle = solution.copyOf()
        var clues = 81
        for (i in (0 until 81).shuffled(random)) {
            if (clues <= difficulty.minClues) break
            val backup = puzzle[i]
            puzzle[i] = 0
            if (SudokuSolver.countSolutions(puzzle, 2) == 1) clues-- else puzzle[i] = backup
        }
        return Puzzle(puzzle, solution, difficulty, LogicSolver.grade(puzzle))
    }
}
