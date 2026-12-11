package com.dormail.sudoku.engine

import kotlin.random.Random

enum class Difficulty(val label: String, val targetClues: Int) {
    EASY("Easy", 40),
    MEDIUM("Medium", 32),
    HARD("Hard", 27),
    EXPERT("Expert", 23),
}

class Puzzle(val givens: IntArray, val solution: IntArray, val difficulty: Difficulty)

/**
 * Generates puzzles with exactly one solution:
 * 1. fill an empty grid with a randomized solver,
 * 2. blank cells in random order, keeping a removal only if the solution stays unique.
 *
 * Difficulty is currently controlled by clue count only. A technique-based grader
 * (singles, pairs, X-wing, ...) would rate puzzles more like a human would.
 */
class SudokuGenerator(private val random: Random = Random.Default) {

    fun generate(difficulty: Difficulty): Puzzle {
        val solution = SudokuSolver.solve(IntArray(81), random)
            ?: error("Empty grid must be solvable")
        val puzzle = solution.copyOf()
        var clues = 81
        for (i in (0 until 81).shuffled(random)) {
            if (clues <= difficulty.targetClues) break
            val backup = puzzle[i]
            puzzle[i] = 0
            if (SudokuSolver.countSolutions(puzzle, 2) == 1) clues-- else puzzle[i] = backup
        }
        return Puzzle(puzzle, solution, difficulty)
    }
}
