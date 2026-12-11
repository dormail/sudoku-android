package com.dormail.sudoku.game

import com.dormail.sudoku.engine.Difficulty
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

enum class GameResult { IN_PROGRESS, WON, ABANDONED }

/**
 * One game. [startedAt] (epoch ms) doubles as its id. [moved] is false until the first move;
 * games left before any move aren't counted at all.
 */
data class GameRecord(
    val startedAt: Long,
    val difficulty: Difficulty,
    val result: GameResult = GameResult.IN_PROGRESS,
    val endedAt: Long? = null,
    val seconds: Long = 0,
    val mistakes: Int = 0,
    val hints: Int = 0,
    val moved: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("startedAt", startedAt)
        .put("difficulty", difficulty.name)
        .put("result", result.name)
        .put("endedAt", endedAt ?: JSONObject.NULL)
        .put("seconds", seconds)
        .put("mistakes", mistakes)
        .put("hints", hints)
        .put("moved", moved)

    companion object {
        fun fromJson(o: JSONObject): GameRecord? {
            val difficulty = Difficulty.entries.firstOrNull { it.name == o.optString("difficulty") } ?: return null
            val result = GameResult.entries.firstOrNull { it.name == o.optString("result") } ?: return null
            return GameRecord(
                startedAt = o.getLong("startedAt"),
                difficulty = difficulty,
                result = result,
                endedAt = if (o.isNull("endedAt")) null else o.getLong("endedAt"),
                seconds = o.optLong("seconds"),
                mistakes = o.optInt("mistakes"),
                hints = o.optInt("hints"),
                moved = o.optBoolean("moved"),
            )
        }
    }
}

/**
 * All games, kept as JSON in the app's files (included in Android's backup). Writes go to a
 * temporary file first, so a crash mid-write can't corrupt the history.
 */
class StatsStore(private val file: File) {
    private val _records = MutableStateFlow(load())
    val records: StateFlow<List<GameRecord>> = _records.asStateFlow()

    @Synchronized
    fun upsert(record: GameRecord) {
        val list = _records.value.toMutableList()
        val i = list.indexOfFirst { it.startedAt == record.startedAt }
        if (i >= 0) list[i] = record else list += record
        _records.value = list
        save(list)
    }

    @Synchronized
    fun remove(startedAt: Long) {
        _records.value = _records.value.filterNot { it.startedAt == startedAt }
        save(_records.value)
    }

    /** Anything still in progress belongs to an earlier app run: count it as given up. */
    private fun load(): List<GameRecord> {
        val text = runCatching { file.readText() }.getOrNull() ?: return emptyList()
        val array = runCatching { JSONArray(text) }.getOrNull() ?: return emptyList()
        return (0 until array.length())
            .mapNotNull { array.optJSONObject(it)?.let(GameRecord::fromJson) }
            .mapNotNull {
                when {
                    it.result != GameResult.IN_PROGRESS -> it
                    it.moved -> it.copy(result = GameResult.ABANDONED, endedAt = it.endedAt ?: it.startedAt)
                    else -> null
                }
            }
    }

    private fun save(list: List<GameRecord>) {
        val array = JSONArray()
        list.forEach { array.put(it.toJson()) }
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".tmp")
        tmp.writeText(array.toString())
        if (!tmp.renameTo(file)) {
            file.writeText(array.toString())
            tmp.delete()
        }
    }
}
