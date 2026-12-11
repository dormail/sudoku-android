package com.dormail.sudoku.game

import com.dormail.sudoku.engine.Hint
import com.dormail.sudoku.engine.HintText

/** How far the player has opened a hint. */
enum class HintStage { NUDGE, WHERE, EXPLAIN }

class HintUi(val hint: Hint, val text: HintText, val stage: HintStage = HintStage.NUDGE)
