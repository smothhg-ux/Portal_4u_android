package com.portalpasazera.data

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class DesignStyle { CLASSIC, LIQUID_GLASS }
enum class AccentColor { CYAN, GREEN, VIOLET, BLUE, AMBER, ROSE }

enum class AppLanguage(val tag: String) {
    EN("en"),
    PL("pl"),
    RU("ru");

    companion object {
        fun fromTag(tag: String?): AppLanguage = entries.firstOrNull { it.tag == tag } ?: EN
    }
}

/**
 * Persists user preferences (theme, language) in SharedPreferences and exposes
 * them as StateFlows so the UI reacts immediately.
 */
class SettingsRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(readTheme(prefs))
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()
    private val _accent = MutableStateFlow(
        runCatching { AccentColor.valueOf(prefs.getString(KEY_ACCENT, null) ?: "CYAN") }
            .getOrDefault(AccentColor.CYAN)
    )
    val accent: StateFlow<AccentColor> = _accent.asStateFlow()

    fun setAccent(value: AccentColor) {
        prefs.edit().putString(KEY_ACCENT, value.name).apply()
        _accent.value = value
    }

    private val _language = MutableStateFlow(readLanguage(prefs))
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _designStyle = MutableStateFlow(readDesignStyle(prefs))
    val designStyle: StateFlow<DesignStyle> = _designStyle.asStateFlow()

    private val _glassCrashNotice = MutableStateFlow(prefs.getBoolean(KEY_GLASS_NOTICE, false))
    val glassCrashNotice: StateFlow<Boolean> = _glassCrashNotice.asStateFlow()

    private val _nameFirst = MutableStateFlow(prefs.getBoolean(KEY_NAME_FIRST, false))
    val nameFirst: StateFlow<Boolean> = _nameFirst.asStateFlow()

    private val _sortByActual = MutableStateFlow(prefs.getBoolean(KEY_SORT_ACTUAL, true))
    val sortByActual: StateFlow<Boolean> = _sortByActual.asStateFlow()

    private val _groupIntercity = MutableStateFlow(prefs.getBoolean(KEY_GROUP_INTERCITY, true))
    val groupIntercity: StateFlow<Boolean> = _groupIntercity.asStateFlow()

    private val _splitIntercity = MutableStateFlow(prefs.getBoolean(KEY_SPLIT_INTERCITY, false))
    val splitIntercity: StateFlow<Boolean> = _splitIntercity.asStateFlow()

    private val _visibleCompanies = MutableStateFlow(
        prefs.getStringSet(KEY_VISIBLE_COMPANIES, emptySet()) ?: emptySet()
    )
    val visibleCompanies: StateFlow<Set<String>> = _visibleCompanies.asStateFlow()

    private val _companyLimit = MutableStateFlow(prefs.getInt(KEY_COMPANY_LIMIT, 0))
    val companyLimit: StateFlow<Int> = _companyLimit.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
        _themeMode.value = mode
    }

    fun setLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_LANGUAGE, language.tag).apply()
        _language.value = language
    }

    fun setDesignStyle(style: DesignStyle) {
        prefs.edit()
            .putString(KEY_DESIGN, style.name)
            .putBoolean(KEY_GLASS_NOTICE, false)
            .apply()
        _designStyle.value = style
        _glassCrashNotice.value = false
    }

    fun setNameFirst(value: Boolean) {
        prefs.edit().putBoolean(KEY_NAME_FIRST, value).apply()
        _nameFirst.value = value
    }

    fun setSortByActual(value: Boolean) {
        prefs.edit().putBoolean(KEY_SORT_ACTUAL, value).apply()
        _sortByActual.value = value
    }

    fun setGroupIntercity(value: Boolean) {
        prefs.edit()
            .putBoolean(KEY_GROUP_INTERCITY, value)
            // Company ids change with the grouping, so start from "all visible".
            .putStringSet(KEY_VISIBLE_COMPANIES, emptySet())
            .apply()
        _groupIntercity.value = value
        _visibleCompanies.value = emptySet()
    }

    fun setSplitIntercity(value: Boolean) {
        prefs.edit()
            .putBoolean(KEY_SPLIT_INTERCITY, value)
            .putStringSet(KEY_VISIBLE_COMPANIES, emptySet())
            .apply()
        _splitIntercity.value = value
        _visibleCompanies.value = emptySet()
    }

    fun setVisibleCompanies(ids: Set<String>) {
        prefs.edit().putStringSet(KEY_VISIBLE_COMPANIES, ids).apply()
        _visibleCompanies.value = ids
    }

    fun setCompanyLimit(limit: Int) {
        prefs.edit().putInt(KEY_COMPANY_LIMIT, limit).apply()
        _companyLimit.value = limit
    }

    fun dismissGlassCrashNotice() {
        prefs.edit().putBoolean(KEY_GLASS_NOTICE, false).apply()
        _glassCrashNotice.value = false
    }

    companion object {
        private const val PREFS_NAME = "portal_settings"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_ACCENT = "accent_color"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_DESIGN = "design_style"
        private const val KEY_GLASS_ATTEMPTS = "glass_crash_guard"
        private const val KEY_GLASS_NOTICE = "glass_crash_notice"
        private const val KEY_NAME_FIRST = "name_first"
        private const val KEY_SORT_ACTUAL = "sort_by_actual"
        private const val KEY_GROUP_INTERCITY = "group_intercity"
        private const val KEY_SPLIT_INTERCITY = "split_intercity"
        private const val KEY_VISIBLE_COMPANIES = "visible_companies"
        private const val KEY_COMPANY_LIMIT = "company_limit"

        /** Applied once per process: counts launches with Liquid Glass active. */
        private var guardAppliedThisProcess = false

        private fun prefs(context: Context): SharedPreferences =
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        /**
         * If the process died twice in a row while Liquid Glass was active,
         * switch to the classic design before the UI is built and remember to
         * show a notice in Settings.
         */
        fun applyGlassCrashGuard(context: Context) {
            if (guardAppliedThisProcess) return
            guardAppliedThisProcess = true
            val prefs = prefs(context)
            if (readDesignStyle(prefs) != DesignStyle.LIQUID_GLASS) return
            val attempts = prefs.getInt(KEY_GLASS_ATTEMPTS, 0)
            if (attempts >= 2) {
                prefs.edit()
                    .putString(KEY_DESIGN, DesignStyle.CLASSIC.name)
                    .putInt(KEY_GLASS_ATTEMPTS, 0)
                    .putBoolean(KEY_GLASS_NOTICE, true)
                    .apply()
            } else {
                prefs.edit().putInt(KEY_GLASS_ATTEMPTS, attempts + 1).apply()
            }
        }

        /** Called once the app has survived the first seconds after launch. */
        fun markGlassSessionHealthy(context: Context) {
            val prefs = prefs(context)
            if (prefs.getInt(KEY_GLASS_ATTEMPTS, 0) != 0) {
                prefs.edit().putInt(KEY_GLASS_ATTEMPTS, 0).apply()
            }
        }

        private fun readTheme(prefs: SharedPreferences): ThemeMode =
            runCatching { ThemeMode.valueOf(prefs.getString(KEY_THEME, null) ?: ThemeMode.DARK.name) }
                .getOrDefault(ThemeMode.DARK)

        private fun readLanguage(prefs: SharedPreferences): AppLanguage =
            AppLanguage.fromTag(prefs.getString(KEY_LANGUAGE, null))

        private fun readDesignStyle(prefs: SharedPreferences): DesignStyle =
            runCatching { DesignStyle.valueOf(prefs.getString(KEY_DESIGN, null) ?: DesignStyle.LIQUID_GLASS.name) }
                .getOrDefault(DesignStyle.CLASSIC)

        fun readLanguage(context: Context): AppLanguage =
            readLanguage(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))

        /**
         * Returns a context whose resources use the language picked in Settings.
         * Used by the Activity (attachBaseContext) and the home-screen widget.
         */
        fun localizedContext(context: Context): Context {
            val language = readLanguage(context)
            val locale = Locale.forLanguageTag(language.tag)
            val configuration = Configuration(context.resources.configuration).apply {
                setLocale(locale)
            }
            return context.createConfigurationContext(configuration)
        }
    }
}

