package com.ai.assistance.operit.data.preferences

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID

/** 一个要被记住的日子：她的生日、他的生日、在一起的那天。 */
data class SpecialDay(
    val id: String,
    val month: Int,
    val day: Int,
    val label: String,
    val hour: Int = 9,
    val yearly: Boolean = true,
    val year: Int = 0,
    val lastFired: String = ""
)

/**
 * 特殊日子。他自己能记（[[]] 标记），她也能在设置里加。
 * 到点那天由自主模式开口，一天只提一次。
 */
class SpecialDayPreferences private constructor(context: Context) {
    private val prefs =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _days = MutableStateFlow(load())
    val days: StateFlow<List<SpecialDay>> = _days

    val current: List<SpecialDay>
        get() = _days.value

    fun add(
        label: String,
        month: Int,
        day: Int,
        hour: Int = 9,
        yearly: Boolean = true,
        year: Int = 0
    ): SpecialDay? {
        if (month !in 1..12 || day !in 1..31 || label.isBlank()) return null
        if (current.any { it.month == month && it.day == day && it.label == label.trim() }) {
            return null
        }
        val item =
            SpecialDay(
                id = UUID.randomUUID().toString().take(8),
                month = month,
                day = day,
                label = label.trim(),
                hour = hour.coerceIn(0, 23),
                yearly = yearly,
                year = year
            )
        save(_days.value + item)
        return item
    }

    fun remove(id: String) = save(_days.value.filterNot { it.id == id })

    fun removeByLabel(label: String): Boolean {
        val before = _days.value
        val after = before.filterNot { it.label == label.trim() }
        if (after.size == before.size) return false
        save(after)
        return true
    }

    fun markFired(id: String, dateKey: String) =
        save(_days.value.map { if (it.id == id) it.copy(lastFired = dateKey) else it })

    /** 今天到点了、而且今天还没提过的。 */
    fun dueNow(now: Calendar = Calendar.getInstance()): List<SpecialDay> {
        val key = dateKey(now)
        return _days.value.filter {
            it.month == now.get(Calendar.MONTH) + 1 &&
                it.day == now.get(Calendar.DAY_OF_MONTH) &&
                now.get(Calendar.HOUR_OF_DAY) >= it.hour &&
                it.lastFired != key
        }
    }

    /** 未来 [withinDays] 天内的日子（含今天），配「还有几天」。 */
    fun upcoming(
        withinDays: Int = 7,
        now: Calendar = Calendar.getInstance()
    ): List<Pair<SpecialDay, Int>> {
        val out = mutableListOf<Pair<SpecialDay, Int>>()
        for (offset in 0..withinDays) {
            val c = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, offset) }
            val m = c.get(Calendar.MONTH) + 1
            val d = c.get(Calendar.DAY_OF_MONTH)
            _days.value.filter { it.month == m && it.day == d }.forEach { out.add(it to offset) }
        }
        return out
    }

    fun dateKeyOf(now: Calendar = Calendar.getInstance()): String = dateKey(now)

    private fun dateKey(c: Calendar): String =
        String.format(
            "%04d-%02d-%02d",
            c.get(Calendar.YEAR),
            c.get(Calendar.MONTH) + 1,
            c.get(Calendar.DAY_OF_MONTH)
        )

    private fun load(): List<SpecialDay> {
        val raw = prefs.getString(KEY_DAYS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val label = o.optString("label").trim()
                if (label.isEmpty()) return@mapNotNull null
                SpecialDay(
                    id = o.optString("id"),
                    month = o.optInt("month"),
                    day = o.optInt("day"),
                    label = label,
                    hour = o.optInt("hour", 9),
                    yearly = o.optBoolean("yearly", true),
                    year = o.optInt("year", 0),
                    lastFired = o.optString("lastFired")
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun save(list: List<SpecialDay>) {
        val arr = JSONArray()
        list.forEach { d ->
            arr.put(
                JSONObject().apply {
                    put("id", d.id)
                    put("month", d.month)
                    put("day", d.day)
                    put("label", d.label)
                    put("hour", d.hour)
                    put("yearly", d.yearly)
                    put("year", d.year)
                    put("lastFired", d.lastFired)
                }
            )
        }
        prefs.edit().putString(KEY_DAYS, arr.toString()).apply()
        _days.value = list
    }

    companion object {
        private const val PREFS_NAME = "special_days"
        private const val KEY_DAYS = "days_json"

        @Volatile private var instance: SpecialDayPreferences? = null

        fun getInstance(context: Context): SpecialDayPreferences =
            instance
                ?: synchronized(this) {
                    instance
                        ?: SpecialDayPreferences(context.applicationContext).also { instance = it }
                }
    }
}
