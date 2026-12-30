package com.albatora.app.util

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import java.util.Locale

object AppLocaleHelper {
    const val PREFS_NAME = "albatora_locale_prefs"
    const val KEY_LANGUAGE = "app_language"
    const val LANG_SYSTEM = "system"
    const val LANG_KO = "ko"
    const val LANG_EN = "en"

    private fun normalizeTag(tag: String?): String = when (tag?.lowercase(Locale.ROOT)) {
        LANG_KO -> LANG_KO
        LANG_EN -> LANG_EN
        else -> LANG_SYSTEM
    }

    private fun prefs(context: Context) =
        (runCatching { context.applicationContext }.getOrNull() ?: context)
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getSavedLanguageTag(context: Context): String =
        normalizeTag(prefs(context).getString(KEY_LANGUAGE, LANG_SYSTEM))

    fun getEffectiveSelectionTag(context: Context, fallbackSettingsTag: String): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val lm = context.getSystemService(LocaleManager::class.java)
            if (lm != null) {
                val locales = lm.applicationLocales
                if (locales.isEmpty) return LANG_SYSTEM
                return when (locales[0]?.language?.lowercase(Locale.ROOT)) {
                    LANG_KO -> LANG_KO
                    LANG_EN -> LANG_EN
                    else -> normalizeTag(fallbackSettingsTag)
                }
            }
        }
        val saved = getSavedLanguageTag(context)
        return if (saved != LANG_SYSTEM) saved else normalizeTag(fallbackSettingsTag)
    }

    fun saveLanguageTag(context: Context, tag: String) {
        prefs(context).edit().putString(KEY_LANGUAGE, normalizeTag(tag)).apply()
    }

    fun applyLocale(context: Context, tag: String) {
        val normalized = normalizeTag(tag)
        saveLanguageTag(context, normalized)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val lm = context.getSystemService(LocaleManager::class.java)
            val list = if (normalized == LANG_SYSTEM) {
                LocaleList.getEmptyLocaleList()
            } else {
                LocaleList.forLanguageTags(normalized)
            }
            lm?.applicationLocales = list
        } else {
            val targetLocale = if (normalized == LANG_SYSTEM) {
                val sysLocales = Resources.getSystem().configuration.locales
                if (!sysLocales.isEmpty) sysLocales[0] else Locale.getDefault()
            } else {
                Locale.forLanguageTag(normalized)
            }
            Locale.setDefault(targetLocale)
            findActivity(context)?.recreate()
        }
    }

    fun wrapContext(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return base
        }
        val tag = getSavedLanguageTag(base)
        if (tag == LANG_SYSTEM) return base
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLocales(LocaleList(locale))
        return base.createConfigurationContext(config)
    }

    private fun findActivity(context: Context): Activity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }
}
