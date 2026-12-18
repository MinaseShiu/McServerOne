package com.mcserverone.app

import android.content.SharedPreferences

/**
 * One vocabulary for every download (server cores, mods, Java): 自动 / 官方 / 镜像.
 * The global choice lives in Settings; each download page may override it with 官方 or 镜像.
 * A page left on 自动 follows the global choice.
 */
internal object DownloadSources {
    const val AUTO = "auto"
    const val OFFICIAL = "official"
    const val MIRROR = "mirror"
    const val GLOBAL_PREF = "global_source"

    /** Accepts legacy stored values (bmclapi, ghproxy*) and maps them to the unified ones. */
    fun normalize(value: String?): String = when (value) {
        OFFICIAL -> OFFICIAL
        MIRROR, "bmclapi", "ghproxy", "ghproxy-com", "ghproxy-net" -> MIRROR
        else -> AUTO
    }

    fun global(preferences: SharedPreferences): String = normalize(preferences.getString(GLOBAL_PREF, AUTO))

    /** A page-level 官方/镜像 wins; 自动 falls back to the global choice. */
    fun effective(pageValue: String?, preferences: SharedPreferences): String {
        val page = normalize(pageValue)
        return if (page != AUTO) page else global(preferences)
    }

    fun label(mode: String): String = when (normalize(mode)) {
        OFFICIAL -> "官方"
        MIRROR -> "镜像"
        else -> "自动（推荐）"
    }

    /** Short tag shown next to concrete sources, e.g. "BMCLAPI（镜像）". */
    fun tagged(name: String, mirror: Boolean): String = "$name（${if (mirror) "镜像" else "官方"}）"
}
