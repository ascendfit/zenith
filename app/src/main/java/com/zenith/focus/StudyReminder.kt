package com.zenith.focus

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.webkit.JavascriptInterface
import org.json.JSONArray

/** Schedules a notification at every study session the web UI sends. */
object StudyReminder {
    private const val CH = "zenith_study"

    private fun sp(c: Context) = c.getSharedPreferences("zenith_rem", Context.MODE_PRIVATE)

    fun save(c: Context, json: String) {
        sp(c).edit().putString("list", json).apply()
    }

    fun schedule(c: Context) {
        val s = sp(c)
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val prev = s.getInt("count", 0)
        for (i in 0 until prev) am.cancel(pi(c, i, "", ""))
        val arr = try {
            JSONArray(s.getString("list", "[]"))
        } catch (_: Exception) {
            JSONArray()
        }
        val now = System.currentTimeMillis()
        var n = 0
        for (i in 0 until minOf(arr.length(), 120)) {
            val o = arr.optJSONObject(i) ?: continue
            val t = o.optLong("t")
            if (t <= now) continue
            try {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi(c, n, o.optString("title"), o.optString("text")))
                n++
            } catch (_: Exception) {
            }
        }
        s.edit().putInt("count", n).apply()
    }

    private fun pi(c: Context, code: Int, title: String, text: String): PendingIntent =
        PendingIntent.getBroadcast(
            c, 5000 + code,
            Intent(c, ReminderReceiver::class.java).putExtra("title", title).putExtra("text", text),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    fun notify(c: Context, title: String, text: String) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CH, "Study time", NotificationManager.IMPORTANCE_HIGH))
        val id = (System.currentTimeMillis() % 100000).toInt()
        val open = PendingIntent.getActivity(
            c, id,
            Intent(c, MainActivity::class.java)
                .putExtra("autostart", true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = Notification.Builder(c, CH)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title.ifEmpty { "Time to study" })
            .setContentText(text.ifEmpty { "Tap to start your timer." })
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            nm.notify(id, n)
        } catch (_: SecurityException) {
            // Notification permission not granted.
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        when (i.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> StudyReminder.schedule(c)
            else -> StudyReminder.notify(c, i.getStringExtra("title") ?: "", i.getStringExtra("text") ?: "")
        }
    }
}

/** Exposed to the web UI as ZenithRem. */
class ReminderBridge(private val c: Context) {
    @JavascriptInterface
    fun set(json: String) {
        StudyReminder.save(c, json)
        StudyReminder.schedule(c)
    }

    /** True once after the user opened Zenith from a study notification. */
    @JavascriptInterface
    fun take(): Boolean {
        val s = c.getSharedPreferences("zenith_rem", Context.MODE_PRIVATE)
        val a = s.getBoolean("auto", false)
        if (a) s.edit().putBoolean("auto", false).apply()
        return a
    }
}
