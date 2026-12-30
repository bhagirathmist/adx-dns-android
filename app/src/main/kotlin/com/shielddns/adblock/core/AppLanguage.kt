package com.shielddns.adblock.core

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

enum class AppLanguage(
    val tag: String,
    val nativeName: String,
    val englishName: String,
) {
    SYSTEM("", "System Default", "System Default"),
    ENGLISH("en", "English", "English"),
    HINDI("hi", "हिन्दी", "Hindi"),
    SPANISH("es", "Español", "Spanish"),
    PORTUGUESE("pt", "Português", "Portuguese"),
    FRENCH("fr", "Français", "French"),
    GERMAN("de", "Deutsch", "German"),
    ARABIC("ar", "العربية", "Arabic"),
    RUSSIAN("ru", "Русский", "Russian"),
    JAPANESE("ja", "日本語", "Japanese"),
    KOREAN("ko", "한국어", "Korean"),
    CHINESE_SIMPLIFIED("zh-CN", "中文（简体）", "Chinese (Simplified)"),
    INDONESIAN("id", "Bahasa Indonesia", "Indonesian"),
    TURKISH("tr", "Türkçe", "Turkish"),
    ITALIAN("it", "Italiano", "Italian"),
    BENGALI("bn", "বাংলা", "Bengali"),
    TAMIL("ta", "தமிழ்", "Tamil"),
    TELUGU("te", "తెలుగు", "Telugu"),
    MARATHI("mr", "मराठी", "Marathi"),
    GUJARATI("gu", "ગુજરાતી", "Gujarati"),
    VIETNAMESE("vi", "Tiếng Việt", "Vietnamese"),
    THAI("th", "ไทย", "Thai"),
    URDU("ur", "اردو", "Urdu");

    companion object {
        private const val PREFS_NAME = "shielddns_prefs"
        private const val KEY_LANGUAGE_TAG = "app_language_tag"

        fun fromTag(tag: String?): AppLanguage {
            val clean = tag?.trim().orEmpty()
            if (clean.isEmpty()) return SYSTEM
            return entries.firstOrNull { it.tag.equals(clean, ignoreCase = true) }
                ?: entries.firstOrNull {
                    it.tag.isNotEmpty() && clean.startsWith(it.tag, ignoreCase = true)
                }
                ?: SYSTEM
        }

        fun getSavedTag(context: Context): String {
            return try {
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getString(KEY_LANGUAGE_TAG, "")
                    .orEmpty()
            } catch (_: Exception) {
                ""
            }
        }

        fun saveTag(context: Context, tag: String) {
            try {
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_LANGUAGE_TAG, tag)
                    .apply()
            } catch (_: Exception) {
            }
            applySystemPerAppLocale(context, tag)
        }

        fun applySystemPerAppLocale(context: Context, tag: String) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                try {
                    val lm = context.getSystemService(LocaleManager::class.java) ?: return
                    lm.applicationLocales = if (tag.isBlank()) {
                        LocaleList.getEmptyLocaleList()
                    } else {
                        LocaleList.forLanguageTags(tag)
                    }
                } catch (_: Exception) {
                }
            }
        }

        fun wrapContext(base: Context, tag: String = getSavedTag(base)): Context {
            val clean = tag.trim()
            if (clean.isEmpty()) return base
            return try {
                val locale = Locale.forLanguageTag(clean)
                Locale.setDefault(locale)
                val config = Configuration(base.resources.configuration)
                config.setLocale(locale)
                config.setLocales(LocaleList(locale))
                config.setLayoutDirection(locale)
                base.createConfigurationContext(config)
            } catch (_: Exception) {
                base
            }
        }
    }
}
