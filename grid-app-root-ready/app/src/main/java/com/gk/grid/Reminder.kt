package com.gk.grid

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.Calendar

object Reminder {
    private fun pi(c: Context, code: Int, i: Intent) =
        PendingIntent.getBroadcast(c, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    fun rescheduleAll(c: Context) {
        val am = c.getSystemService(AlarmManager::class.java)
        val sp = c.applicationContext.getSharedPreferences("gk", 0)
        for (code in sp.getStringSet("codes", emptySet())!!) {
            am.cancel(pi(c, code.toInt(), Intent(c, ReminderReceiver::class.java)))
        }
        Store.load(c)
        val now = System.currentTimeMillis()
        val list = mutableListOf<Triple<Long, String, String>>()
        for ((k, v) in Store.plan) {
            val p = k.split("|")
            val name = Store.liveName(v) ?: continue
            val hr = Store.BLOCKS[p[1].toInt()].first
            val cal = Store.parse(p[0]); cal.set(Calendar.HOUR_OF_DAY, hr)
            val at = cal.timeInMillis - 10 * 60000
            if (at > now) list.add(Triple(at, "Next block at $hr:00", name))
        }
        for (t in Store.tasks) {
            if (t.done || t.shelf || t.d.isEmpty()) continue
            val cal = Store.parse(t.d); cal.set(Calendar.HOUR_OF_DAY, 9)
            if (cal.timeInMillis > now) list.add(Triple(cal.timeInMillis, "Due today", t.t))
        }
        val codes = mutableSetOf<String>()
        list.sortedBy { it.first }.take(200).forEachIndexed { i, (at, title, text) ->
            val intent = Intent(c, ReminderReceiver::class.java).putExtra("title", title).putExtra("text", text)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi(c, i + 1, intent))
            codes.add((i + 1).toString())
        }
        sp.edit().putStringSet("codes", codes).apply()
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("gk", "Reminders", NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(c, "gk")
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(i.getStringExtra("title"))
            .setContentText(i.getStringExtra("text"))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        nm.notify((System.currentTimeMillis() % 100000).toInt(), n)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) { Reminder.rescheduleAll(c) }
}
