package com.mcserverone.app

import android.content.SharedPreferences

/**
 * One vocabulary for every download (server cores, mods, Java): 自动 / 官方 / 镜像.
 * Choosing a global source in Settings writes it into every download page; each page can then be changed on its own.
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

    /**
     * What a download actually uses: the page's own choice. Picking a global source in Settings writes it into every page's
     * choice, so there is no hidden fallback — what the page shows is what it does.
     */
    fun effective(pageValue: String?, @Suppress("UNUSED_PARAMETER") preferences: SharedPreferences): String = normalize(pageValue)

    fun label(mode: String): String = when (normalize(mode)) {
        OFFICIAL -> tr(R.string.download_sources_001)
        MIRROR -> tr(R.string.download_sources_002)
        else -> tr(R.string.download_sources_003)
    }

    /** Short tag shown next to concrete sources, e.g. "BMCLAPI（镜像）". */
    fun tagged(name: String, mirror: Boolean): String =
        tr(R.string.source_tagged, name, tr(if (mirror) R.string.download_sources_002 else R.string.download_sources_001))

    /** 不带“（推荐）”的简短名称。 */
    fun shortLabel(mode: String): String = when (normalize(mode)) {
        OFFICIAL -> tr(R.string.download_sources_001)
        MIRROR -> tr(R.string.download_sources_002)
        else -> tr(R.string.source_auto_short)
    }
}
