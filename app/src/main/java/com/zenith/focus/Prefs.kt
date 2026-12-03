package com.zenith.focus

import android.content.Context
import org.json.JSONObject
import java.util.Calendar

/** Parsed copy of the settings the web UI saves from the Blocks tab. */
data class Cfg(
    val block: Set<String>,
    val limits: Map<String, Int>,
    val yt: Boolean,
    val ig: Boolean,
    val notif: Boolean,
    val sites: List<String>,
    val adult: Boolean,
    val uninstall: Boolean,
    val split: Boolean,
    val floating: Boolean,
    val pause: Boolean,
) {
    companion object {
        val EMPTY = Cfg(emptySet(), emptyMap(), false, false, false, emptyList(), false, false, false, false, false)

        fun parse(json: String?): Cfg {
            return try {
                val o = JSONObject(json ?: "{}")
                val block = mutableSetOf<String>()
                val limits = mutableMapOf<String, Int>()
                val apps = o.optJSONObject("apps")
                if (apps != null) {
                    for (pkg in apps.keys()) {
                        val a = apps.optJSONObject(pkg) ?: continue
                        if (a.optBoolean("block", false)) block.add(pkg)
                        val lim = a.optInt("limit", 0)
                        if (lim > 0) limits[pkg] = lim
                    }
                }
                val sites = mutableListOf<String>()
                val arr = o.optJSONArray("sites")
                if (arr != null) for (i in 0 until arr.length()) sites.add(arr.optString(i))
                Cfg(
                    block, limits,
                    o.optBoolean("yt", false), o.optBoolean("ig", false), o.optBoolean("notif", false),
                    sites, o.optBoolean("adult", false), o.optBoolean("uninstall", false),
                    o.optBoolean("split", false), o.optBoolean("floating", false),
                    o.optBoolean("pause", false),
                )
            } catch (e: Exception) {
                EMPTY
            }
        }
    }
}

/** One study window. days: 0 = Monday ... 6 = Sunday. Times are minutes since midnight. */
data class Sched(val days: Set<Int>, val start: Int, val end: Int, val strict: Boolean)

/** Focus-session state and saved config, shared by the activity and the services. */
object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("zenith", Context.MODE_PRIVATE)

    fun startBlocking(c: Context, untilMs: Long, strict: Boolean) {
        sp(c).edit().putBoolean("blocking", true).putLong("until", untilMs).putBoolean("strict", strict).apply()
    }

    /**
     * Returns false when a strict focus round refuses to stop.
     * A strict round cannot be ended early by anything, including the "force" flag.
     * It ends only when its time runs out.
     */
    fun stopBlocking(c: Context, @Suppress("UNUSED_PARAMETER") force: Boolean): Boolean {
        if (sessionStrict(c)) return false
        sp(c).edit().putBoolean("blocking", false).putLong("until", 0L).putBoolean("strict", false).apply()
        return true
    }

    /** until == 0 means open-ended (stopwatch). */
    private fun sessionActive(c: Context): Boolean {
        val s = sp(c)
        if (!s.getBoolean("blocking", false)) return false
        val until = s.getLong("until", 0L)
        return until == 0L || System.currentTimeMillis() < until
    }

    private fun sessionStrict(c: Context): Boolean {
        if (!sessionActive(c)) return false
        val s = sp(c)
        val until = s.getLong("until", 0L)
        if (until != 0L && until - System.currentTimeMillis() < 2000L) return false
        return s.getBoolean("strict", false)
    }

    /** Blocking is on during a focus round or inside a scheduled study window. */
    fun isActive(c: Context): Boolean = sessionActive(c) || scheduleNow(c) != null

    fun isStrictActive(c: Context): Boolean = sessionStrict(c) || (scheduleNow(c)?.strict == true)

    fun untilMs(c: Context): Long = sp(c).getLong("until", 0L)

    fun configJson(c: Context): String = sp(c).getString("config", "{}") ?: "{}"

    /** Settings cannot be changed while a strict round or strict study window is running. */
    fun setConfig(c: Context, json: String) {
        if (isStrictActive(c)) return
        sp(c).edit().putString("config", json).apply()
    }

    fun cfg(c: Context): Cfg = Cfg.parse(configJson(c))

    // ---- "open anyway" pass from the pause screen ----
    fun allowFor(c: Context, pkg: String, ms: Long) {
        sp(c).edit().putLong("allow_$pkg", System.currentTimeMillis() + ms).apply()
    }

    fun allowedNow(c: Context, pkg: String): Boolean =
        System.currentTimeMillis() < sp(c).getLong("allow_$pkg", 0L)

    // ---- study schedule ----
    private var schedJson: String? = null
    private var schedList: List<Sched> = emptyList()

    private fun mins(t: String): Int {
        val p = t.split(":")
        if (p.size != 2) return -1
        val h = p[0].trim().toIntOrNull() ?: return -1
        val m = p[1].trim().toIntOrNull() ?: return -1
        return h * 60 + m
    }

    private fun schedules(c: Context): List<Sched> {
        val json = configJson(c)
        if (json == schedJson) return schedList
        val out = mutableListOf<Sched>()
        try {
            val arr = JSONObject(json).optJSONArray("schedules")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val ds = mutableSetOf<Int>()
                    val da = o.optJSONArray("d")
                    if (da != null) for (j in 0 until da.length()) ds.add(da.optInt(j))
                    val s = mins(o.optString("s"))
                    val e = mins(o.optString("e"))
                    if (s >= 0 && e >= 0 && s != e && ds.isNotEmpty()) out.add(Sched(ds, s, e, o.optBoolean("x", false)))
                }
            }
        } catch (_: Exception) {
        }
        schedJson = json
        schedList = out
        return out
    }

    /** The study window that is running right now, if any. Windows may cross midnight. */
    fun scheduleNow(c: Context): Sched? {
        val list = schedules(c)
        if (list.isEmpty()) return null
        val cal = Calendar.getInstance()
        val dow = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
        val m = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        for (s in list) {
            if (s.start < s.end) {
                if (dow in s.days && m >= s.start && m < s.end) return s
            } else {
                if ((dow in s.days && m >= s.start) || (((dow + 6) % 7) in s.days && m < s.end)) return s
            }
        }
        return null
    }
}
