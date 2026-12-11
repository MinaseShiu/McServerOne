package com.mcserverone.app

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/** Wraps [base] so resources resolve in the chosen app language ("system" keeps the device language). */
internal fun wrapWithLanguage(base: Context, language: String): Context {
    val locale = when (language) {
        "zh" -> Locale.SIMPLIFIED_CHINESE
        "en" -> Locale.ENGLISH
        else -> return base
    }
    Locale.setDefault(locale)
    val configuration = Configuration(base.resources.configuration)
    configuration.setLocale(locale)
    return base.createConfigurationContext(configuration)
}
