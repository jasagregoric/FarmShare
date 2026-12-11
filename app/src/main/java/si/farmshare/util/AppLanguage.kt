package si.farmshare.util

import android.content.Context
import android.app.LocaleManager
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale

/**
 * App language. Slovenian is the default, whatever the phone's language is;
 * the user can switch to English on the login screen or in the profile
 * (on Android 13+ also in the system settings: Apps → FarmShare → Language).
 *
 * The choice is applied with AppCompat's per-app languages, which recreates the
 * open screens. It is also kept here so code without an Activity (formatting,
 * error messages from Repo, notifications) uses the same language.
 */
object AppLanguage {

    const val SLOVENIAN = "sl"
    const val ENGLISH = "en"

    private const val PREFS = "settings"
    private const val KEY_LANGUAGE = "language"

    /** "sl" or "en". */
    var tag: String = SLOVENIAN
        private set

    val isSlovenian: Boolean get() = tag == SLOVENIAN

    val locale: Locale get() = if (isSlovenian) Locale("sl", "SI") else Locale.UK

    /** Called once from Application.onCreate. */
    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // On Android 13+ the language may have been changed in the system settings – respect that.
        val fromSystem = systemLanguage(context)
        tag = fromSystem ?: prefs.getString(KEY_LANGUAGE, null)?.let(::normalize) ?: SLOVENIAN
        prefs.edit().putString(KEY_LANGUAGE, tag).apply()
        if (fromSystem != tag) apply(context, tag)
    }

    /** Switches the language; open screens are recreated in the new language. */
    fun set(context: Context, newTag: String) {
        val normalized = normalize(newTag)
        if (normalized == tag && systemLanguage(context) == normalized) return
        tag = normalized
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_LANGUAGE, tag).apply()
        apply(context, tag)
    }

    /**
     * Android 13+: the system's per-app language (LocaleManager). AppCompat only reaches
     * it through an open Activity, so from Application.onCreate we call it directly.
     * Older Androids: AppCompat keeps the language itself (autoStoreLocales in the manifest).
     */
    private fun apply(context: Context, tag: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(tag)
        } else {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
        }
    }

    /** The per-app language set in the system (Android 13+), or null. */
    private fun systemLanguage(context: Context): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        val locales = context.getSystemService(LocaleManager::class.java).applicationLocales
        return if (locales.isEmpty) null else normalize(locales[0].language)
    }

    /** A context whose resources are in the app language (for code that has no Activity). */
    fun localized(context: Context): Context {
        val config = Configuration(context.resources.configuration).apply { setLocale(locale) }
        return context.createConfigurationContext(config)
    }

    private fun normalize(language: String): String = if (language.startsWith(ENGLISH)) ENGLISH else SLOVENIAN
}
