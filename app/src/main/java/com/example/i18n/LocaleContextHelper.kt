package com.example.i18n

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

object LocaleContextHelper {

    fun localizedContext(baseContext: Context, language: AppLanguage): Context {
        val locale = Locale(language.code)
        val config = Configuration(baseContext.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return baseContext.createConfigurationContext(config)
    }

    fun syncSystemAppLocaleIfSupported(context: Context, language: AppLanguage) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                val lm = context.getSystemService(LocaleManager::class.java) ?: return
                val currentTags = lm.applicationLocales.toLanguageTags()
                if (!currentTags.equals(language.code, ignoreCase = true) &&
                    !currentTags.startsWith("${language.code}-", ignoreCase = true)
                ) {
                    lm.applicationLocales = LocaleList.forLanguageTags(language.code)
                }
            }
        }
    }

    fun resolvePreferredLanguage(context: Context): AppLanguage {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val tag = runCatching {
                val lm = context.getSystemService(LocaleManager::class.java)
                val locales = lm?.applicationLocales
                if (locales != null && !locales.isEmpty) {
                    locales.get(0)?.toLanguageTag()
                } else {
                    null
                }
            }.getOrNull()
            if (!tag.isNullOrBlank()) {
                return AppLanguage.fromCode(tag)
            }
        }
        return AppLanguage.fromCode(Locale.getDefault().language)
    }
}
