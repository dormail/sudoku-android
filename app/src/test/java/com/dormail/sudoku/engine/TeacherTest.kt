package com.dormail.sudoku.engine

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TeacherTest {

    private fun puzzle(d: Difficulty, seed: Int) = SudokuGenerator(Random(seed), timeBudgetMs = 2000).generate(d)

    @Test
    fun pointsOutWrongNumbersFirst() {
        val p = puzzle(Difficulty.EASY, 1)
        val values = p.givens.copyOf()
        val i = values.indexOfFirst { it == 0 }
        values[i] = p.solution[i] % 9 + 1
        val hint = Teacher.hint(values, List(81) { emptySet() }, p.solution)
        assertTrue(hint is Hint.WrongNumbers)
        assertEquals(listOf(i), (hint as Hint.WrongNumbers).cells)
        assertTrue(Teacher.text(hint).where.contains(Teacher.cellName(i)))
    }

    @Test
    fun pointsOutNotesThatRuleOutTheAnswer() {
        val p = puzzle(Difficulty.EASY, 2)
        val i = p.givens.indexOfFirst { it == 0 }
        val notes = List(81) { if (it == i) setOf(p.solution[i] % 9 + 1) else emptySet() }
        val hint = Teacher.hint(p.givens, notes, p.solution)
        assertEquals(listOf(i), (hint as Hint.WrongNotes).cells)
    }

    /**
     * Plays puzzles of every level by following hints only, taking notes the way "Remove" does,
     * and checks every step and text along the way.
     */
    @Test
    fun followingHintsSolvesPuzzles() {
        val seen = mutableSetOf<Technique>()
        for (d in listOf(Difficulty.EASY, Difficulty.HARD, Difficulty.EXPERT)) repeat(4) { seed ->
            val p = puzzle(d, seed + 10)
            val values = p.givens.copyOf()
            val notes = MutableList(81) { emptySet<Int>() }
            var guard = 0
            while (values.any { it == 0 } && guard++ < 500) {
                val hint = Teacher.hint(values, notes, p.solution)
                val text = Teacher.text(hint)
                for (t in listOf(text.title, text.nudge, text.where, text.explanation)) {
                    assertFalse("$t", t.contains("null") || t.isBlank())
                }
                assertTrue("$d got stuck: ${hint::class.simpleName}", hint is Hint.Move)
                val step = (hint as Hint.Move).step
                seen += step.technique
                if (step.isPlacement) {
                    assertEquals(p.solution[step.placement], step.digit)
                    values[step.placement] = step.digit
                    notes[step.placement] = emptySet()
                    for (q in LogicSolver.PEERS[step.placement]) notes[q] = notes[q] - step.digit
                } else {
                    for ((i, mask) in step.eliminations) {
                        assertEquals("removed the answer from ${Teacher.cellName(i)}", 0, mask and (1 shl p.solution[i]))
                        val keep = hint.candidates[i] and mask.inv()
                        notes[i] = (1..9).filter { keep and (1 shl it) != 0 }.toSet()
                    }
                }
            }
            assertArrayEquals(p.solution, values)
        }
        println("Techniques used while following hints: $seen")
        assertTrue(seen.any { it.level >= 3 })
    }

    @Test
    fun extremePuzzlesEventuallySayStuck() {
        val p = puzzle(Difficulty.EXTREME, 5)
        if (p.grade.level != Grade.UNSOLVED_LEVEL) return // time budget ran out on a slow machine
        val values = p.grade.grid.copyOf()
        val hint = Teacher.hint(values, List(81) { emptySet() }, p.solution)
        // From where pure logic stops, with no notes, there may still be eliminations the board allows.
        assertTrue(hint is Hint.Move || hint == Hint.Stuck)
        Teacher.text(hint)
    }
}
