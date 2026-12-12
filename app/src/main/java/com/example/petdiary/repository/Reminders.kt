package com.example.petdiary.repository

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.petdiary.data.PetLogic

/** Ежедневные напоминания «ЧЧ:ММ|текст» в SharedPreferences; срабатывают через AlarmManager. */
object Reminders {
    private fun prefs(c: Context) = c.getSharedPreferences("reminders", Context.MODE_PRIVATE)

    fun all(c: Context): List<String> = prefs(c).getStringSet("items", emptySet())!!.sorted()

    fun add(c: Context, hour: Int, minute: Int, text: String) {
        save(c, all(c) + "%02d:%02d|%s".format(hour, minute, text.replace("|", " ")))
        scheduleAll(c)
    }

    fun remove(c: Context, item: String) {
        cancel(c, item)
        save(c, all(c) - item)
    }

    private fun save(c: Context, items: List<String>) = prefs(c).edit().putStringSet("items", items.toSet()).apply()

    private fun intent(c: Context, item: String) = PendingIntent.getBroadcast(
        c, item.hashCode(), Intent(c, ReminderReceiver::class.java).putExtra("item", item),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun cancel(c: Context, item: String) =
        (c.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(intent(c, item))

    fun scheduleAll(c: Context) = all(c).forEach { schedule(c, it) }

    fun schedule(c: Context, item: String) {
        val (time, _) = item.split("|", limit = 2).let { it[0] to it.getOrElse(1) { "" } }
        val (h, m) = time.split(":").map { it.toIntOrNull() ?: 0 }
        val at = PetLogic.nextTrigger(h, m, System.currentTimeMillis())
        (c.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
            .setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent(c, item))
    }

    fun notify(c: Context, text: String) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("reminders", "Напоминания", NotificationManager.IMPORTANCE_DEFAULT))
        val n = NotificationCompat.Builder(c, "reminders")
            .setSmallIcon(android.R.drawable.ic_popup_reminder).setContentTitle("PetDiary").setContentText(text)
            .setAutoCancel(true).build()
        runCatching { nm.notify(text.hashCode(), n) } // без разрешения на Android 13+ просто тихо пропускаем
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val item = i.getStringExtra("item")
        if (item == null) { Reminders.scheduleAll(c); return } // после перезагрузки телефона
        Reminders.notify(c, item.substringAfter("|"))
        Reminders.schedule(c, item)
    }
}
