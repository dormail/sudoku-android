package com.dormail.sudoku.engine

/** What the teacher has to say about the current board. */
sealed interface Hint {
    /** Numbers on the board that are wrong. */
    class WrongNumbers(val cells: List<Int>) : Hint

    /** Cells whose notes leave out the number that actually goes there. */
    class WrongNotes(val cells: List<Int>) : Hint

    /** The next deduction. [candidates] are the candidates it was found with. */
    class Move(val step: Step, val candidates: IntArray) : Hint

    /** None of the techniques apply: chains or trial and error are needed. */
    data object Stuck : Hint
}

/**
 * The hint text in three levels: a [nudge] that only names the idea, [where] to look, and the
 * full [explanation] of this case. [howTo] explains the technique in general.
 */
class HintText(val title: String, val nudge: String, val where: String, val explanation: String, val howTo: String?)

/**
 * Looks at the board the way a teacher would: first mistakes, then notes that rule out the
 * right number, then the easiest technique that makes progress with the player's own notes.
 */
object Teacher {

    /**
     * [values] are the numbers on the board, [notes] the player's candidate notes per cell
     * (empty = no notes; those cells count as "anything the board allows").
     */
    fun hint(values: IntArray, notes: List<Set<Int>>, solution: IntArray): Hint {
        val wrong = (0 until 81).filter { values[it] != 0 && values[it] != solution[it] }
        if (wrong.isNotEmpty()) return Hint.WrongNumbers(wrong)

        val badNotes = (0 until 81).filter { values[it] == 0 && notes[it].isNotEmpty() && solution[it] !in notes[it] }
        if (badNotes.isNotEmpty()) return Hint.WrongNotes(badNotes)

        val cand = LogicSolver.candidates(values)
        for (i in 0 until 81) if (values[i] == 0 && notes[i].isNotEmpty()) {
            var m = 0
            for (d in notes[i]) m = m or (1 shl d)
            cand[i] = cand[i] and m
        }
        val step = LogicSolver.nextStep(values, cand) ?: return Hint.Stuck
        return Hint.Move(step, cand)
    }

    fun cellName(i: Int) = "R${i / 9 + 1}C${i % 9 + 1}"

    private fun cells(list: Collection<Int>) = list.sorted().joinToString(", ") { cellName(it) }

    private fun digits(mask: Int) = (1..9).filter { mask and (1 shl it) != 0 }

    private fun digitList(mask: Int): String {
        val d = digits(mask)
        return if (d.size <= 1) d.joinToString() else d.dropLast(1).joinToString(", ") + " and " + d.last()
    }

    private fun removals(step: Step): String = step.eliminations.toSortedMap().entries.joinToString(", ") { (cell, mask) ->
        "${digitList(mask)} from ${cellName(cell)}"
    }

    fun text(hint: Hint): HintText = when (hint) {
        is Hint.WrongNumbers -> {
            val n = hint.cells.size
            HintText(
                title = "Mistake on the board",
                nudge = if (n == 1) "One of the numbers on the board is wrong." else "$n numbers on the board are wrong.",
                where = "Check ${cells(hint.cells)}.",
                explanation = (if (n == 1) "${cells(hint.cells)} doesn't" else "${cells(hint.cells)} don't") +
                    " hold the right number. Everything you worked out from there may be off too.",
                howTo = null,
            )
        }
        is Hint.WrongNotes -> HintText(
            title = "Notes rule out the answer",
            nudge = "Some of your notes leave out the number that belongs in their cell.",
            where = "Look at the notes in ${cells(hint.cells)}.",
            explanation = "The notes in ${cells(hint.cells)} are missing the number that goes there. " +
                "Something crossed it out too early; check again which numbers the row, column and box still allow.",
            howTo = null,
        )
        Hint.Stuck -> HintText(
            title = "Beyond the basic techniques",
            nudge = "None of the techniques I know make progress here.",
            where = "Look for a cell with only two candidates.",
            explanation = "This position needs chains: pick a cell with two candidates, assume one of them " +
                "and follow the consequences. If that leads to a contradiction, the other one is right.",
            howTo = null,
        )
        is Hint.Move -> moveText(hint.step, hint.candidates)
    }

    private fun moveText(step: Step, cand: IntArray): HintText {
        val t = step.technique
        val unit = step.units.firstOrNull()?.let(LogicSolver::unitName)
        val d = digitList(step.digits)
        return when (t) {
            Technique.NAKED_SINGLE -> HintText(
                t.label,
                nudge = "There's a cell that can only take one number.",
                where = "Look at ${cellName(step.placement)}.",
                explanation = "Its row, column and box rule out every number but ${step.digit}, so " +
                    "${cellName(step.placement)} is ${step.digit}.",
                howTo = HOW_TO.getValue(t),
            )
            Technique.HIDDEN_SINGLE -> HintText(
                t.label,
                nudge = "A number has only one place left somewhere.",
                where = "Look at ${step.digit} in $unit.",
                explanation = "In $unit, ${step.digit} fits only in ${cellName(step.placement)}: every other " +
                    "free cell there already sees a ${step.digit}. So ${cellName(step.placement)} is ${step.digit}.",
                howTo = HOW_TO.getValue(t),
            )
            Technique.LOCKED_CANDIDATES -> {
                val (first, second) = step.units.map(LogicSolver::unitName)
                val pointing = step.units[0] >= 18
                HintText(
                    if (pointing) "Pointing" else "Claiming",
                    nudge = "A number is locked into the overlap of a box and a line.",
                    where = "Look at $d in $first.",
                    explanation = "In $first, $d can only go in ${cells(step.pattern)}, all inside $second. " +
                        "So the $d of $second must be one of those cells: remove ${removals(step)}.",
                    howTo = HOW_TO.getValue(t),
                )
            }
            Technique.NAKED_PAIR, Technique.NAKED_TRIPLE, Technique.NAKED_QUAD -> HintText(
                t.label,
                nudge = "Some cells share the same few candidates.",
                where = "Look at $unit.",
                explanation = "${cells(step.pattern)} can only hold $d between them, so those numbers go " +
                    "into these cells and nowhere else in $unit. Remove ${removals(step)}.",
                howTo = HOW_TO.getValue(t),
            )
            Technique.HIDDEN_PAIR, Technique.HIDDEN_TRIPLE, Technique.HIDDEN_QUAD -> HintText(
                t.label,
                nudge = "A few numbers are squeezed into the same few cells.",
                where = "Look at $d in $unit.",
                explanation = "In $unit, $d fit only in ${cells(step.pattern)}. Those cells must hold exactly " +
                    "these numbers, so their other candidates go: remove ${removals(step)}.",
                howTo = HOW_TO.getValue(t),
            )
            Technique.X_WING, Technique.SWORDFISH -> {
                val n = if (t == Technique.X_WING) 2 else 3
                val base = step.units.take(n).map(LogicSolver::unitName)
                val cover = step.units.drop(n).map(LogicSolver::unitName)
                HintText(
                    t.label,
                    nudge = "Look at where one number can go across several rows or columns.",
                    where = "Look at $d in ${base.joinToString(" and ")}.",
                    explanation = "In ${base.joinToString(", ")}, $d fits only within ${cover.joinToString(", ")}. " +
                        "Each of those lines takes its $d in one of these spots, which uses up the $d of " +
                        "${cover.joinToString(", ")}. Remove ${removals(step)}.",
                    howTo = HOW_TO.getValue(t),
                )
            }
            Technique.XY_WING, Technique.XYZ_WING -> {
                val (pivot, p, q) = step.pattern
                fun opts(i: Int) = digits(cand[i]).joinToString("/")
                HintText(
                    t.label,
                    nudge = "Look for cells with two or three candidates that see each other.",
                    where = "Start at ${cellName(pivot)}.",
                    explanation = "${cellName(pivot)} is ${opts(pivot)}, ${cellName(p)} is ${opts(p)} and " +
                        "${cellName(q)} is ${opts(q)}. Whatever ${cellName(pivot)} turns out to be, one of " +
                        "${if (t == Technique.XYZ_WING) "the three" else "${cellName(p)} and ${cellName(q)}"} is $d. " +
                        "So a cell that sees ${if (t == Technique.XYZ_WING) "all three" else "both"} can't be $d: " +
                        "remove ${removals(step)}.",
                    howTo = HOW_TO.getValue(t),
                )
            }
        }
    }

    private val SUBSETS_NAKED = "When N cells of a row, column or box can only hold the same N numbers " +
        "between them, those numbers must go into these cells. Remove them from the other cells of that unit."
    private val SUBSETS_HIDDEN = "When N numbers of a row, column or box fit only into the same N cells, " +
        "those cells must hold exactly these numbers. Remove every other candidate from them."
    private val FISH = "If in N rows a number fits only within the same N columns, each of those rows " +
        "takes its copy in one of these columns, and together they fill the number for all N columns. So " +
        "it can't go anywhere else in those columns. The same works with rows and columns swapped. " +
        "N = 2 is an X-wing, N = 3 a swordfish."

    private val HOW_TO = mapOf(
        Technique.NAKED_SINGLE to "Pick a cell and cross out every number already in its row, column and " +
            "box. If only one is left, that's the answer.",
        Technique.HIDDEN_SINGLE to "Pick a number and a row, column or box that's missing it. If every free " +
            "cell but one already sees that number, it goes in the remaining cell.",
        Technique.LOCKED_CANDIDATES to "Pointing: if within a box a number can only go in one row (or " +
            "column), that row's copy is inside the box, so remove it from the rest of the row. Claiming: if " +
            "within a row or column a number fits only inside one box, remove it from the rest of that box.",
        Technique.NAKED_PAIR to SUBSETS_NAKED,
        Technique.NAKED_TRIPLE to SUBSETS_NAKED,
        Technique.NAKED_QUAD to SUBSETS_NAKED,
        Technique.HIDDEN_PAIR to SUBSETS_HIDDEN,
        Technique.HIDDEN_TRIPLE to SUBSETS_HIDDEN,
        Technique.HIDDEN_QUAD to SUBSETS_HIDDEN,
        Technique.X_WING to FISH,
        Technique.SWORDFISH to FISH,
        Technique.XY_WING to "Find a pivot cell with two candidates XY that sees two cells with XZ and YZ " +
            "(the pincers). If the pivot is X, the XZ pincer is Z; if it's Y, the YZ pincer is Z. Either " +
            "way one pincer is Z, so no cell that sees both pincers can be Z.",
        Technique.XYZ_WING to "Like an XY-wing, but the pivot has three candidates XYZ and sees pincers XZ " +
            "and YZ. One of the three cells is Z, so a cell that sees all three can't be Z.",
    )
}
