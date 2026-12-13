package si.farmshare.util

import android.content.Context
import android.app.LocaleManager
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale

object AppLanguage {

    const val SLOVENIAN = "sl"
    const val ENGLISH = "en"

    private const val PREFS = "settings"
    private const val KEY_LANGUAGE = "language"

    var tag: String = SLOVENIAN
        private set

    val isSlovenian: Boolean get() = tag == SLOVENIAN

    val locale: Locale get() = if (isSlovenian) Locale("sl", "SI") else Locale.UK

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val fromSystem = systemLanguage(context)
        tag = fromSystem ?: prefs.getString(KEY_LANGUAGE, null)?.let(::normalize) ?: SLOVENIAN
        prefs.edit().putString(KEY_LANGUAGE, tag).apply()
        if (fromSystem != tag) apply(context, tag)
    }

    fun set(context: Context, newTag: String) {
        val normalized = normalize(newTag)
        if (normalized == tag && systemLanguage(context) == normalized) return
        tag = normalized
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_LANGUAGE, tag).apply()
        apply(context, tag)
    }

    private fun apply(context: Context, tag: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(tag)
        } else {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
        }
    }

    private fun systemLanguage(context: Context): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        val locales = context.getSystemService(LocaleManager::class.java).applicationLocales
        return if (locales.isEmpty) null else normalize(locales[0].language)
    }

    fun localized(context: Context): Context {
        val config = Configuration(context.resources.configuration).apply { setLocale(locale) }
        return context.createConfigurationContext(config)
    }

    private fun normalize(language: String): String = if (language.startsWith(ENGLISH)) ENGLISH else SLOVENIAN
}
