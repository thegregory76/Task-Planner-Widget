package com.gk.grid

import android.content.Context
import android.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale

data class Task(val id: Long, var t: String, var q: Int, var d: String, var done: Boolean, var shelf: Boolean)

object Store {
    val NAME = arrayOf("Red", "Green", "Yellow", "Blue")
    val HINT = arrayOf("Important · dreading it", "Important · easy", "Minor · dreading it", "Minor · easy")
    val COL = intArrayOf(Color.parseColor("#E5484D"), Color.parseColor("#30A46C"), Color.parseColor("#D99A00"), Color.parseColor("#3B82F6"))
    val BLOCKS = listOf(9 to 11, 13 to 15, 16 to 18, 20 to 22)
    val tasks = mutableListOf<Task>()
    val plan = mutableMapOf<String, String>()

    fun ymd(c: Calendar): String = String.format(Locale.US, "%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))

    fun parse(d: String): Calendar {
        val p = d.split("-")
        return Calendar.getInstance().apply { clear(); set(p[0].toInt(), p[1].toInt() - 1, p[2].toInt()) }
    }

    private fun sp(c: Context) = c.applicationContext.getSharedPreferences("gk", 0)

    fun load(c: Context) {
        tasks.clear(); plan.clear()
        try {
            val ja = JSONArray(sp(c).getString("tasks", "[]"))
            for (i in 0 until ja.length()) {
                val o = ja.getJSONObject(i)
                tasks.add(Task(o.getLong("id"), o.getString("t"), o.getInt("q"), o.getString("d"), o.getBoolean("done"), o.getBoolean("shelf")))
            }
            val jp = JSONObject(sp(c).getString("plan", "{}"))
            val it = jp.keys()
            while (it.hasNext()) { val k = it.next(); plan[k] = jp.getString(k) }
        } catch (e: Exception) { }
    }

    fun save(c: Context) {
        val ja = JSONArray()
        for (t in tasks) ja.put(JSONObject().put("id", t.id).put("t", t.t).put("q", t.q).put("d", t.d).put("done", t.done).put("shelf", t.shelf))
        val jp = JSONObject()
        for ((k, v) in plan) jp.put(k, v)
        sp(c).edit().putString("tasks", ja.toString()).putString("plan", jp.toString()).apply()
        GridWidget.refresh(c)
        Reminder.rescheduleAll(c)
    }

    // text + colour for a planner cell, or null if empty
    fun info(key: String): Pair<String, Int>? {
        val v = plan[key] ?: return null
        if (v.startsWith("t:")) {
            val t = tasks.find { it.id == v.substring(2).toLongOrNull() } ?: return null
            if (t.shelf) return null
            return Pair((if (t.done) "✓ " else "") + t.t, COL[t.q])
        }
        return Pair(v.substring(2), Color.parseColor("#6B7078"))
    }

    // name for reminders: null if nothing live in the slot
    fun liveName(v: String): String? {
        if (v.startsWith("t:")) {
            val t = tasks.find { it.id == v.substring(2).toLongOrNull() } ?: return null
            return if (t.done || t.shelf) null else t.t
        }
        return v.substring(2)
    }
}
