package com.gamerlauncher.app

import android.content.Context

class Store(ctx: Context) {
    private val p = ctx.getSharedPreferences("gamer_launcher", Context.MODE_PRIVATE)

    fun favs(): Set<String> = p.getStringSet("favs", emptySet())!!.toSet()
    fun saveFavs(s: Set<String>) { p.edit().putStringSet("favs", s).apply() }

    fun overrides(): Map<String, String> =
        p.getStringSet("ovr", emptySet())!!.mapNotNull {
            val i = it.indexOf('=')
            if (i > 0) it.substring(0, i) to it.substring(i + 1) else null
        }.toMap()

    fun setOverride(pkg: String, kind: Kind?) {
        val m = overrides().toMutableMap()
        if (kind == null) m.remove(pkg) else m[pkg] = kind.name
        p.edit().putStringSet("ovr", m.map { "${it.key}=${it.value}" }.toSet()).apply()
    }

    fun pf(id: String, k: String): String? = p.getString("pf_${id}_$k", null)
    fun setPf(id: String, k: String, v: String?) {
        val e = p.edit()
        if (v == null) e.remove("pf_${id}_$k") else e.putString("pf_${id}_$k", v)
        e.apply()
    }

    fun recent(): List<String> = p.getString("recent", "")!!.split('\n').filter { it.isNotBlank() }
    fun setRecent(l: List<String>) { p.edit().putString("recent", l.joinToString("\n")).apply() }

    var total: Int
        get() = p.getInt("total", 0)
        set(v) { p.edit().putInt("total", v).apply() }
    var sound: Boolean
        get() = p.getBoolean("sound", true)
        set(v) { p.edit().putBoolean("sound", v).apply() }
}
