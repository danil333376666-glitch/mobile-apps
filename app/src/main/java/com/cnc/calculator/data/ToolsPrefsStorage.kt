package com.cnc.calculator.data

import android.content.Context
import com.cnc.calculator.model.ToolId
import com.cnc.calculator.model.WorkshopModuleId

internal data class CurrencyConverterInput(val fromId: String?, val toId: String?, val amount: String)

class ToolsPrefsStorage(context: Context) {
    private val appContext = context.applicationContext
    private val prefs by lazy {
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun loadFavoritePages(): List<List<ToolId>> {
        val rawV2 = prefs.getString(KEY_FAVORITE_PAGES_V2, null)
        if (rawV2 != null) {
            if (rawV2.isEmpty()) return listOf(emptyList<ToolId>())
            val seen = HashSet<ToolId>()
            val pages = rawV2.split("|").map { pageStr ->
                if (pageStr.isBlank()) {
                    emptyList()
                } else {
                    pageStr.split(",").mapNotNull { name ->
                        runCatching { ToolId.valueOf(name) }.getOrNull()
                    }.filter { seen.add(it) }.take(ITEMS_PER_PAGE)
                }
            }.filter { it.isNotEmpty() }
            return if (pages.isEmpty()) listOf(emptyList<ToolId>()) else pages
        }

        // Backwards-compatible migration from v1 flat list
        val rawV1 = prefs.getString(KEY_FAVORITES_V1, null)
        if (rawV1 != null) {
            if (rawV1.isEmpty()) return listOf(emptyList<ToolId>())
            val flat = rawV1.split(",").mapNotNull { name ->
                runCatching { ToolId.valueOf(name) }.getOrNull()
            }.distinct()
            val pages = flat.chunked(ITEMS_PER_PAGE)
            return if (pages.isEmpty()) listOf(emptyList<ToolId>()) else pages
        }

        return listOf(DEFAULT_FAVORITES)
    }

    fun saveFavoritePages(pages: List<List<ToolId>>) {
        val cleaned = pages.filter { it.isNotEmpty() }
        val serialized = cleaned.joinToString("|") { page ->
            page.joinToString(",") { it.name }
        }
        prefs.edit().putString(KEY_FAVORITE_PAGES_V2, serialized).apply()
    }

    fun loadRecents(): List<ToolId> {
        val raw = prefs.getString(KEY_RECENTS, null) ?: return emptyList()
        if (raw.isEmpty()) return emptyList()
        return raw.split(",").mapNotNull { name ->
            runCatching { ToolId.valueOf(name) }.getOrNull()
        }.distinct().take(MAX_RECENTS)
    }

    fun saveRecents(ids: List<ToolId>) {
        val joined = ids.distinct().take(MAX_RECENTS).joinToString(",") { it.name }
        prefs.edit().putString(KEY_RECENTS, joined).apply()
    }


    internal fun loadCurrencyConverterInput(): CurrencyConverterInput = CurrencyConverterInput(
        fromId = prefs.getString(KEY_CURRENCY_FROM, null),
        toId = prefs.getString(KEY_CURRENCY_TO, null),
        amount = prefs.getString(KEY_CURRENCY_AMOUNT, "1") ?: "1"
    )

    internal fun saveCurrencyConverterInput(fromId: String, toId: String, amount: String) {
        prefs.edit()
            .putString(KEY_CURRENCY_FROM, fromId)
            .putString(KEY_CURRENCY_TO, toId)
            .putString(KEY_CURRENCY_AMOUNT, amount)
            .apply()
    }

    fun loadDarkTheme(): Boolean {
        return prefs.getBoolean(KEY_DARK_THEME, false)
    }

    fun saveDarkTheme(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DARK_THEME, enabled).apply()
    }

    fun loadWorkshopFavorites(): Set<WorkshopModuleId> {
        val raw = prefs.getString(KEY_WORKSHOP_FAVS, null) ?: return emptySet()
        if (raw.isEmpty()) return emptySet()
        return raw.split(",").mapNotNull { name ->
            runCatching { WorkshopModuleId.valueOf(name) }.getOrNull()
        }.toSet()
    }

    fun saveWorkshopFavorites(ids: Set<WorkshopModuleId>) {
        val joined = ids.joinToString(",") { it.name }
        prefs.edit().putString(KEY_WORKSHOP_FAVS, joined).apply()
    }


    fun loadFavoriteThreads(): List<String> {
        val raw = prefs.getString(KEY_FAVORITE_THREADS, null) ?: return emptyList()
        if (raw.isEmpty()) return emptyList()
        return raw.split(";;").filter { it.isNotBlank() }
    }

    fun saveFavoriteThreads(keys: List<String>) {
        prefs.edit().putString(KEY_FAVORITE_THREADS, keys.joinToString(";;")).apply()
    }

    fun loadSoundEnabled(): Boolean = prefs.getBoolean(KEY_SOUND_ENABLED, true)
    fun saveSoundEnabled(enabled: Boolean) { prefs.edit().putBoolean(KEY_SOUND_ENABLED, enabled).apply() }

    fun loadHapticsEnabled(): Boolean = prefs.getBoolean(KEY_HAPTICS_ENABLED, true)
    fun saveHapticsEnabled(enabled: Boolean) { prefs.edit().putBoolean(KEY_HAPTICS_ENABLED, enabled).apply() }

    fun loadKeepScreenOn(): Boolean = prefs.getBoolean(KEY_KEEP_SCREEN_ON, false)
    fun saveKeepScreenOn(enabled: Boolean) { prefs.edit().putBoolean(KEY_KEEP_SCREEN_ON, enabled).apply() }

    fun loadLiquidGlass(): Boolean = prefs.getBoolean(KEY_LIQUID_GLASS, true)
    fun saveLiquidGlass(enabled: Boolean) { prefs.edit().putBoolean(KEY_LIQUID_GLASS, enabled).apply() }

    fun loadPrecision(): Int = prefs.getInt(KEY_PRECISION, 3).coerceIn(2, 4)
    fun savePrecision(digits: Int) { prefs.edit().putInt(KEY_PRECISION, digits.coerceIn(2, 4)).apply() }

    fun loadDefaultRadians(): Boolean = prefs.getBoolean(KEY_DEFAULT_RADIANS, false)
    fun saveDefaultRadians(rad: Boolean) { prefs.edit().putBoolean(KEY_DEFAULT_RADIANS, rad).apply() }

    fun loadAccentColorId(): Int = prefs.getInt(KEY_ACCENT_COLOR_ID, 0).coerceIn(0, 4)
    fun saveAccentColorId(id: Int) { prefs.edit().putInt(KEY_ACCENT_COLOR_ID, id.coerceIn(0, 4)).apply() }

    fun loadSoundVolumeLevel(): Int = prefs.getInt(KEY_SOUND_VOLUME, 1).coerceIn(0, 2)
    fun saveSoundVolumeLevel(level: Int) { prefs.edit().putInt(KEY_SOUND_VOLUME, level.coerceIn(0, 2)).apply() }

    fun loadCharAnimation(): Boolean = prefs.getBoolean(KEY_CHAR_ANIMATION, true)
    fun saveCharAnimation(enabled: Boolean) { prefs.edit().putBoolean(KEY_CHAR_ANIMATION, enabled).apply() }

    fun loadHighlightOperators(): Boolean = prefs.getBoolean(KEY_HIGHLIGHT_OPS, true)
    fun saveHighlightOperators(enabled: Boolean) { prefs.edit().putBoolean(KEY_HIGHLIGHT_OPS, enabled).apply() }

    fun loadThousandsSeparator(): Boolean = prefs.getBoolean(KEY_THOUSANDS_SEP, true)
    fun saveThousandsSeparator(enabled: Boolean) { prefs.edit().putBoolean(KEY_THOUSANDS_SEP, enabled).apply() }

    fun loadTooltipsEnabled(): Boolean = prefs.getBoolean(KEY_TOOLTIPS_ENABLED, true)
    fun saveTooltipsEnabled(enabled: Boolean) { prefs.edit().putBoolean(KEY_TOOLTIPS_ENABLED, enabled).apply() }

    fun loadDefaultCncBrand(): String = prefs.getString(KEY_DEFAULT_CNC_BRAND, "HAAS") ?: "HAAS"
    fun saveDefaultCncBrand(name: String) { prefs.edit().putString(KEY_DEFAULT_CNC_BRAND, name).apply() }

    fun loadDefaultSpindleMaxRpm(): Int = prefs.getInt(KEY_DEFAULT_SPINDLE_MAX_RPM, 4000).coerceIn(500, 12000)
    fun saveDefaultSpindleMaxRpm(rpm: Int) { prefs.edit().putInt(KEY_DEFAULT_SPINDLE_MAX_RPM, rpm.coerceIn(500, 12000)).apply() }

    companion object {
        private const val PREFS_NAME = "cnc_tools_prefs"
        private const val KEY_FAVORITES_V1 = "favorite_tools_v1"
        private const val KEY_FAVORITE_PAGES_V2 = "favorite_pages_v2"
        private const val KEY_RECENTS = "recent_tools_v1"
        private const val KEY_CURRENCY_FROM = "currency_from"
        private const val KEY_CURRENCY_TO = "currency_to"
        private const val KEY_CURRENCY_AMOUNT = "currency_amount"
        private const val KEY_DARK_THEME = "app_dark_theme_v1"
        private const val KEY_WORKSHOP_FAVS = "workshop_favorites_v1"
        private const val KEY_FAVORITE_THREADS = "workshop_favorite_threads_v1"
        private const val KEY_SOUND_ENABLED = "app_sound_enabled_v1"
        private const val KEY_HAPTICS_ENABLED = "app_haptics_enabled_v1"
        private const val KEY_KEEP_SCREEN_ON = "app_keep_screen_on_v1"
        private const val KEY_LIQUID_GLASS = "app_liquid_glass_v1"
        private const val KEY_PRECISION = "app_precision_v1"
        private const val KEY_DEFAULT_RADIANS = "app_default_radians_v1"
        private const val KEY_ACCENT_COLOR_ID = "app_accent_color_id_v1"
        private const val KEY_SOUND_VOLUME = "app_sound_volume_v1"
        private const val KEY_CHAR_ANIMATION = "app_char_animation_v1"
        private const val KEY_HIGHLIGHT_OPS = "app_highlight_ops_v1"
        private const val KEY_THOUSANDS_SEP = "app_thousands_sep_v1"
        private const val KEY_TOOLTIPS_ENABLED = "app_tooltips_enabled_v1"
        private const val KEY_DEFAULT_CNC_BRAND = "app_default_cnc_brand_v1"
        private const val KEY_DEFAULT_SPINDLE_MAX_RPM = "app_default_spindle_max_rpm_v1"
        const val ITEMS_PER_PAGE = 9
        private const val MAX_RECENTS = 18

        // Exact 9 default Favorites matching reference screenshot 13827.jpg
        val DEFAULT_FAVORITES: List<ToolId> = listOf(
            ToolId.ALG_PERCENT,
            ToolId.GEO_SHAPES,
            ToolId.GEO_BODIES,
            ToolId.UNIT_LENGTH,
            ToolId.UNIT_WEIGHT,
            ToolId.UNIT_VOLUME,
            ToolId.FIN_CURRENCY,
            ToolId.UNIT_TEMPERATURE,
            ToolId.UNIT_SPEED
        )
    }
}
