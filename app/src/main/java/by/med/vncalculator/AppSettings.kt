package by.med.vncalculator

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

enum class ThemeMode(val title: String) {
    SYSTEM("Системная"),
    LIGHT("Светлая"),
    DARK("Тёмная")
}

enum class DrugListSortMode(val title: String) {
    ALPHABETICAL("По алфавиту"),
    BY_GROUP("По группам")
}

enum class AccentColor(
    val title: String,
    val lightPrimary: Color,
    val lightOnPrimary: Color,
    val lightPrimaryContainer: Color,
    val lightOnPrimaryContainer: Color,
    val lightSecondaryContainer: Color,
    val lightOnSecondaryContainer: Color,
    val darkPrimary: Color,
    val darkOnPrimary: Color,
    val darkPrimaryContainer: Color,
    val darkOnPrimaryContainer: Color,
    val darkSecondaryContainer: Color,
    val darkOnSecondaryContainer: Color
) {
    BLUE(
        title = "Синий",
        lightPrimary = Color(0xFF2B5F8F),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFD6E6F5),
        lightOnPrimaryContainer = Color(0xFF102A43),
        lightSecondaryContainer = Color(0xFFE0EAF4),
        lightOnSecondaryContainer = Color(0xFF1A2B3C),
        darkPrimary = Color(0xFF94C2EC),
        darkOnPrimary = Color(0xFF0E2F4D),
        darkPrimaryContainer = Color(0xFF1F476B),
        darkOnPrimaryContainer = Color(0xFFD6E6F5),
        darkSecondaryContainer = Color(0xFF334352),
        darkOnSecondaryContainer = Color(0xFFE0EAF4)
    ),
    TERRACOTTA(
        title = "Терракотовый",
        lightPrimary = Color(0xFFA3523B),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFF4DDD6),
        lightOnPrimaryContainer = Color(0xFF3D190F),
        lightSecondaryContainer = Color(0xFFF2E3DE),
        lightOnSecondaryContainer = Color(0xFF361F18),
        darkPrimary = Color(0xFFE3A18D),
        darkOnPrimary = Color(0xFF4D1F12),
        darkPrimaryContainer = Color(0xFF6E3424),
        darkOnPrimaryContainer = Color(0xFFF4DDD6),
        darkSecondaryContainer = Color(0xFF4F3933),
        darkOnSecondaryContainer = Color(0xFFF2E3DE)
    ),
    EMERALD(
        title = "Изумрудный",
        lightPrimary = Color(0xFF2E6F54),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFD5EAE0),
        lightOnPrimaryContainer = Color(0xFF0E2E21),
        lightSecondaryContainer = Color(0xFFDFECE6),
        lightOnSecondaryContainer = Color(0xFF182E25),
        darkPrimary = Color(0xFF8BC9AE),
        darkOnPrimary = Color(0xFF0E3827),
        darkPrimaryContainer = Color(0xFF1E4D39),
        darkOnPrimaryContainer = Color(0xFFD5EAE0),
        darkSecondaryContainer = Color(0xFF32473E),
        darkOnSecondaryContainer = Color(0xFFDFECE6)
    ),
    INDIGO(
        title = "Индиго",
        lightPrimary = Color(0xFF4A569D),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFDFE2F5),
        lightOnPrimaryContainer = Color(0xFF171E47),
        lightSecondaryContainer = Color(0xFFE5E7F4),
        lightOnSecondaryContainer = Color(0xFF20243D),
        darkPrimary = Color(0xFFB3BCEB),
        darkOnPrimary = Color(0xFF1E2759),
        darkPrimaryContainer = Color(0xFF303A70),
        darkOnPrimaryContainer = Color(0xFFDFE2F5),
        darkSecondaryContainer = Color(0xFF3C4057),
        darkOnSecondaryContainer = Color(0xFFE5E7F4)
    ),
    BURGUNDY(
        title = "Бордовый",
        lightPrimary = Color(0xFF8C3F56),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFF2DCE2),
        lightOnPrimaryContainer = Color(0xFF3B1220),
        lightSecondaryContainer = Color(0xFFF0E1E6),
        lightOnSecondaryContainer = Color(0xFF331B23),
        darkPrimary = Color(0xFFDFA0B2),
        darkOnPrimary = Color(0xFF4A1828),
        darkPrimaryContainer = Color(0xFF5E2839),
        darkOnPrimaryContainer = Color(0xFFF2DCE2),
        darkSecondaryContainer = Color(0xFF4D383F),
        darkOnSecondaryContainer = Color(0xFFF0E1E6)
    ),
    SLATE(
        title = "Графитовый",
        lightPrimary = Color(0xFF4D6073),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFDCE4EC),
        lightOnPrimaryContainer = Color(0xFF182430),
        lightSecondaryContainer = Color(0xFFE3E9EF),
        lightOnSecondaryContainer = Color(0xFF202A33),
        darkPrimary = Color(0xFFAEBFD0),
        darkOnPrimary = Color(0xFF1D2C3A),
        darkPrimaryContainer = Color(0xFF344352),
        darkOnPrimaryContainer = Color(0xFFDCE4EC),
        darkSecondaryContainer = Color(0xFF3B444D),
        darkOnSecondaryContainer = Color(0xFFE3E9EF)
    ),
    AMBER(
        title = "Янтарный",
        lightPrimary = Color(0xFF8F6324),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFF3E6D0),
        lightOnPrimaryContainer = Color(0xFF362308),
        lightSecondaryContainer = Color(0xFFF0E8DA),
        lightOnSecondaryContainer = Color(0xFF302413),
        darkPrimary = Color(0xFFDEC08A),
        darkOnPrimary = Color(0xFF47300C),
        darkPrimaryContainer = Color(0xFF634416),
        darkOnPrimaryContainer = Color(0xFFF3E6D0),
        darkSecondaryContainer = Color(0xFF4D4232),
        darkOnSecondaryContainer = Color(0xFFF0E8DA)
    ),
    PLUM(
        title = "Сливовый",
        lightPrimary = Color(0xFF6E4B7E),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFE9DFEE),
        lightOnPrimaryContainer = Color(0xFF2B1736),
        lightSecondaryContainer = Color(0xFFECE4F0),
        lightOnSecondaryContainer = Color(0xFF291D30),
        darkPrimary = Color(0xFFC9AEE0),
        darkOnPrimary = Color(0xFF391F47),
        darkPrimaryContainer = Color(0xFF4B3157),
        darkOnPrimaryContainer = Color(0xFFE9DFEE),
        darkSecondaryContainer = Color(0xFF463B4D),
        darkOnSecondaryContainer = Color(0xFFECE4F0)
    ),
    OLIVE(
        title = "Оливковый",
        lightPrimary = Color(0xFF5A6B38),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFE2E8D5),
        lightOnPrimaryContainer = Color(0xFF212B0E),
        lightSecondaryContainer = Color(0xFFE7ECDD),
        lightOnSecondaryContainer = Color(0xFF232B17),
        darkPrimary = Color(0xFFB5C496),
        darkOnPrimary = Color(0xFF2A3614),
        darkPrimaryContainer = Color(0xFF3D4A25),
        darkOnPrimaryContainer = Color(0xFFE2E8D5),
        darkSecondaryContainer = Color(0xFF404736),
        darkOnSecondaryContainer = Color(0xFFE7ECDD)
    )
}

enum class AnimationMode(val title: String, val subtitle: String, val durationMs: Int) {
    OFF("Выкл", "Мгновенный отклик без переходов", 0),
    LIGHT("Лёгкие", "Быстрое и аккуратное раскрытие", 160),
    SMOOTH("Плавные", "Мягкая смена вкладок и прогресс-баров", 260)
}

enum class FontSizePreset(
    val title: String,
    val uiScaleFactor: Float,
    val cardTextScaleFactor: Float
) {
    STANDARD("Стандарт", 1.0f, 1.0f),
    MEDIUM("Средний", 1.08f, 1.12f),
    LARGE("Крупный", 1.16f, 1.24f)
}

data class VteScaleHistoryRecord(
    val timestampMs: Long,
    val scoreText: String,
    val riskTitle: String,
    val selectedIds: List<String>
)

object AppSettings {
    private const val PREFS_NAME = "vn_calculator_prefs"
    private const val KEY_THEME = "theme_mode"
    private const val KEY_DYNAMIC = "dynamic_color"
    private const val KEY_ACCENT_COLOR = "accent_color"
    private const val KEY_INTERFACE_FONT_PRESET = "interface_font_size_preset"
    private const val KEY_CARD_FONT_PRESET = "card_font_size_preset"
    private const val KEY_ANIM = "animation_mode"
    private const val KEY_COMPACT = "compact_cards"
    private const val KEY_SMART_BACK = "smart_back_navigation"
    private const val KEY_MILESTONE_REMAINING = "show_milestone_remaining_days"
    private const val KEY_ENABLE_1657_COMPARISON = "enable_1657_comparison"
    private const val KEY_START_TAB_INDEX = "start_tab_index"
    private const val KEY_ENABLED_TABS = "enabled_tabs"
    private const val KEY_VTE_TAB_MIGRATED = "vte_tab_migrated_v18"
    private const val KEY_FAVORITES = "favorite_entries"
    private const val KEY_DRUG_LIST_SORT_MODE = "drug_list_sort_mode"
    private const val KEY_DEFAULT_VN_SUBMODE = "default_vn_submode"
    private const val KEY_DEFAULT_OBS_SUBMODE = "default_obs_submode"
    private const val KEY_DEFAULT_ABX_SUBMODE = "default_abx_submode"
    private const val KEY_DEFAULT_VTE_SUBMODE = "default_vte_submode"
    private const val KEY_VTE_SCALE_HISTORY_PREFIX = "vte_scale_history_"

    var themeMode by mutableStateOf(ThemeMode.SYSTEM)
        private set

    var dynamicColor by mutableStateOf(true)
        private set

    var accentColor by mutableStateOf(AccentColor.BLUE)
        private set

    var interfaceFontSize by mutableStateOf(FontSizePreset.STANDARD)
        private set

    var cardFontSize by mutableStateOf(FontSizePreset.STANDARD)
        private set

    var animationMode by mutableStateOf(AnimationMode.LIGHT)
        private set

    var compactCards by mutableStateOf(false)
        private set

    var smartBackNavigation by mutableStateOf(true)
        private set

    var showMilestoneRemainingDays by mutableStateOf(true)
        private set

    var enable1657Comparison by mutableStateOf(true)
        private set

    var drugListSortMode by mutableStateOf(DrugListSortMode.ALPHABETICAL)
        private set

    var startTabIndex by mutableIntStateOf(0)
        private set

    val enabledTabs = mutableStateListOf(0, 1, 2, 3, 4)

    val favoriteKeys = mutableStateListOf<String>()

    var defaultVnSubMode by mutableStateOf(VnTabSubMode.ORDER_1657)
        private set

    var defaultObsSubMode by mutableStateOf(ObsTabSubMode.ORDER_1201)
        private set

    var defaultAbxSubMode by mutableStateOf(AbxSubMode.NOSOLOGIES)
        private set

    var defaultVteSubMode by mutableStateOf(VteSubMode.SCALES)
        private set

    val vteScaleHistory = mutableStateMapOf<VteScaleType, List<VteScaleHistoryRecord>>()

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedTheme = prefs.getString(KEY_THEME, ThemeMode.SYSTEM.name)
        themeMode = runCatching { ThemeMode.valueOf(savedTheme ?: "") }.getOrDefault(ThemeMode.SYSTEM)
        dynamicColor = prefs.getBoolean(KEY_DYNAMIC, true)
        val savedAccent = prefs.getString(KEY_ACCENT_COLOR, AccentColor.BLUE.name)
        accentColor = runCatching { AccentColor.valueOf(savedAccent ?: "") }.getOrDefault(AccentColor.BLUE)

        val savedInterfaceFont = prefs.getString(KEY_INTERFACE_FONT_PRESET, FontSizePreset.STANDARD.name)
        interfaceFontSize = runCatching { FontSizePreset.valueOf(savedInterfaceFont ?: "") }.getOrDefault(FontSizePreset.STANDARD)

        val savedCardFont = prefs.getString(KEY_CARD_FONT_PRESET, FontSizePreset.STANDARD.name)
        cardFontSize = runCatching { FontSizePreset.valueOf(savedCardFont ?: "") }.getOrDefault(FontSizePreset.STANDARD)

        val savedAnim = prefs.getString(KEY_ANIM, AnimationMode.LIGHT.name)
        animationMode = runCatching { AnimationMode.valueOf(savedAnim ?: "") }.getOrDefault(AnimationMode.LIGHT)
        compactCards = prefs.getBoolean(KEY_COMPACT, false)
        smartBackNavigation = prefs.getBoolean(KEY_SMART_BACK, true)
        showMilestoneRemainingDays = prefs.getBoolean(KEY_MILESTONE_REMAINING, true)
        enable1657Comparison = prefs.getBoolean(KEY_ENABLE_1657_COMPARISON, true)

        val savedDrugSort = prefs.getString(KEY_DRUG_LIST_SORT_MODE, DrugListSortMode.ALPHABETICAL.name)
        drugListSortMode = runCatching { DrugListSortMode.valueOf(savedDrugSort ?: "") }.getOrDefault(DrugListSortMode.ALPHABETICAL)

        val savedTabs = prefs.getStringSet(KEY_ENABLED_TABS, null)
            ?.mapNotNull { it.toIntOrNull() }
            ?.filter { it in 0..4 }
            ?.distinct()
            ?.sorted()
            ?.toMutableList()
        enabledTabs.clear()
        if (savedTabs.isNullOrEmpty()) {
            enabledTabs.addAll(listOf(0, 1, 2, 3, 4))
        } else {
            if (!prefs.getBoolean(KEY_VTE_TAB_MIGRATED, false) && 4 !in savedTabs) {
                savedTabs.add(4)
                prefs.edit()
                    .putStringSet(KEY_ENABLED_TABS, savedTabs.map { it.toString() }.toSet())
                    .putBoolean(KEY_VTE_TAB_MIGRATED, true)
                    .apply()
            }
            enabledTabs.addAll(savedTabs.sorted())
        }

        val savedStart = prefs.getInt(KEY_START_TAB_INDEX, 0).coerceIn(0, 4)
        startTabIndex = if (enabledTabs.contains(savedStart)) savedStart else enabledTabs.first()

        favoriteKeys.clear()
        val savedFavs = prefs.getStringSet(KEY_FAVORITES, emptySet()).orEmpty()
        favoriteKeys.addAll(savedFavs.sorted())

        val savedVnSub = prefs.getString(KEY_DEFAULT_VN_SUBMODE, VnTabSubMode.ORDER_1657.name)
        defaultVnSubMode = runCatching { VnTabSubMode.valueOf(savedVnSub ?: "") }.getOrDefault(VnTabSubMode.ORDER_1657)

        val savedObsSub = prefs.getString(KEY_DEFAULT_OBS_SUBMODE, ObsTabSubMode.ORDER_1201.name)
        defaultObsSubMode = runCatching { ObsTabSubMode.valueOf(savedObsSub ?: "") }.getOrDefault(ObsTabSubMode.ORDER_1201)

        val savedAbxSub = prefs.getString(KEY_DEFAULT_ABX_SUBMODE, AbxSubMode.NOSOLOGIES.name)
        defaultAbxSubMode = runCatching { AbxSubMode.valueOf(savedAbxSub ?: "") }.getOrDefault(AbxSubMode.NOSOLOGIES)

        val savedVteSub = prefs.getString(KEY_DEFAULT_VTE_SUBMODE, VteSubMode.SCALES.name)
        defaultVteSubMode = runCatching { VteSubMode.valueOf(savedVteSub ?: "") }.getOrDefault(VteSubMode.SCALES)

        vteScaleHistory.clear()
        VteScaleType.entries.forEach { scale ->
            val raw = prefs.getString("$KEY_VTE_SCALE_HISTORY_PREFIX${scale.name}", null)
            vteScaleHistory[scale] = parseScaleHistory(raw)
        }
    }

    fun updateInterfaceFontSize(context: Context, preset: FontSizePreset) {
        interfaceFontSize = preset
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_INTERFACE_FONT_PRESET, preset.name)
            .apply()
    }

    fun updateCardFontSize(context: Context, preset: FontSizePreset) {
        cardFontSize = preset
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CARD_FONT_PRESET, preset.name)
            .apply()
    }

    fun updateThemeMode(context: Context, mode: ThemeMode) {
        themeMode = mode
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putString(KEY_THEME, mode.name).apply()
    }

    fun updateDynamicColor(context: Context, enabled: Boolean) {
        dynamicColor = enabled
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_DYNAMIC, enabled).apply()
    }

    fun updateAccentColor(context: Context, accent: AccentColor) {
        accentColor = accent
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putString(KEY_ACCENT_COLOR, accent.name).apply()
        if (dynamicColor) {
            updateDynamicColor(context, false)
        }
    }

    fun updateAnimationMode(context: Context, mode: AnimationMode) {
        animationMode = mode
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putString(KEY_ANIM, mode.name).apply()
    }

    fun updateCompactCards(context: Context, compact: Boolean) {
        compactCards = compact
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_COMPACT, compact).apply()
    }

    fun updateSmartBackNavigation(context: Context, enabled: Boolean) {
        smartBackNavigation = enabled
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_SMART_BACK, enabled).apply()
    }

    fun updateShowMilestoneRemainingDays(context: Context, enabled: Boolean) {
        showMilestoneRemainingDays = enabled
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_MILESTONE_REMAINING, enabled).apply()
    }

    fun updateEnable1657Comparison(context: Context, enabled: Boolean) {
        enable1657Comparison = enabled
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_ENABLE_1657_COMPARISON, enabled).apply()
    }

    fun updateDrugListSortMode(context: Context, mode: DrugListSortMode) {
        drugListSortMode = mode
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DRUG_LIST_SORT_MODE, mode.name)
            .apply()
    }

    fun updateStartTabIndex(context: Context, index: Int) {
        if (!enabledTabs.contains(index)) return
        startTabIndex = index.coerceIn(0, 4)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putInt(KEY_START_TAB_INDEX, startTabIndex).apply()
    }

    fun isTabEnabled(index: Int): Boolean = enabledTabs.contains(index)

    fun setTabEnabled(context: Context, index: Int, enabled: Boolean) {
        if (index !in 0..4) return
        if (!enabled && enabledTabs.size <= 1 && enabledTabs.contains(index)) return
        val updated = enabledTabs.toMutableSet()
        if (enabled) updated.add(index) else updated.remove(index)
        val sorted = updated.sorted()
        enabledTabs.clear()
        enabledTabs.addAll(sorted)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_ENABLED_TABS, sorted.map { it.toString() }.toSet())
            .apply()
        if (!enabledTabs.contains(startTabIndex)) {
            updateStartTabIndex(context, enabledTabs.first())
        }
    }

    fun isFavorite(key: String): Boolean = favoriteKeys.contains(key)

    fun toggleFavorite(context: Context, key: String) {
        if (favoriteKeys.contains(key)) {
            favoriteKeys.remove(key)
        } else {
            favoriteKeys.add(key)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_FAVORITES, favoriteKeys.toSet())
            .apply()
    }

    fun updateDefaultVnSubMode(context: Context, mode: VnTabSubMode) {
        defaultVnSubMode = mode
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DEFAULT_VN_SUBMODE, mode.name)
            .apply()
    }

    fun updateDefaultObsSubMode(context: Context, mode: ObsTabSubMode) {
        defaultObsSubMode = mode
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DEFAULT_OBS_SUBMODE, mode.name)
            .apply()
    }

    fun updateDefaultAbxSubMode(context: Context, mode: AbxSubMode) {
        defaultAbxSubMode = mode
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DEFAULT_ABX_SUBMODE, mode.name)
            .apply()
    }

    fun updateDefaultVteSubMode(context: Context, mode: VteSubMode) {
        defaultVteSubMode = mode
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DEFAULT_VTE_SUBMODE, mode.name)
            .apply()
    }

    fun getVteScaleHistory(scale: VteScaleType): List<VteScaleHistoryRecord> =
        vteScaleHistory[scale].orEmpty()

    fun saveVteScaleHistory(
        context: Context,
        scale: VteScaleType,
        scoreText: String,
        riskTitle: String,
        selectedIds: List<String>
    ) {
        val sortedIds = selectedIds.distinct().sorted()
        val newRecord = VteScaleHistoryRecord(
            timestampMs = System.currentTimeMillis(),
            scoreText = scoreText,
            riskTitle = riskTitle,
            selectedIds = sortedIds
        )
        val existing = vteScaleHistory[scale].orEmpty()
        val deduped = existing.filterNot { it.selectedIds.sorted() == sortedIds }
        val updated = (listOf(newRecord) + deduped).take(3)
        vteScaleHistory[scale] = updated
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("$KEY_VTE_SCALE_HISTORY_PREFIX${scale.name}", serializeScaleHistory(updated))
            .apply()
    }

    private fun serializeScaleHistory(records: List<VteScaleHistoryRecord>): String {
        val arr = JSONArray()
        records.forEach { rec ->
            val obj = JSONObject()
            obj.put("ts", rec.timestampMs)
            obj.put("score", rec.scoreText)
            obj.put("risk", rec.riskTitle)
            val idsArr = JSONArray()
            rec.selectedIds.forEach { idsArr.put(it) }
            obj.put("ids", idsArr)
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun parseScaleHistory(raw: String?): List<VteScaleHistoryRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                val idsArr = obj.optJSONArray("ids") ?: JSONArray()
                val ids = List(idsArr.length()) { j -> idsArr.optString(j, "") }.filter { it.isNotBlank() }
                VteScaleHistoryRecord(
                    timestampMs = obj.optLong("ts", 0L),
                    scoreText = obj.optString("score", "0"),
                    riskTitle = obj.optString("risk", ""),
                    selectedIds = ids
                )
            }.take(3)
        }.getOrDefault(emptyList())
    }

    fun resetToDefaults(context: Context) {
        updateThemeMode(context, ThemeMode.SYSTEM)
        updateAccentColor(context, AccentColor.BLUE)
        updateInterfaceFontSize(context, FontSizePreset.STANDARD)
        updateCardFontSize(context, FontSizePreset.STANDARD)
        updateDynamicColor(context, true)
        updateAnimationMode(context, AnimationMode.LIGHT)
        updateCompactCards(context, false)
        updateSmartBackNavigation(context, true)
        updateShowMilestoneRemainingDays(context, true)
        updateEnable1657Comparison(context, true)
        updateDrugListSortMode(context, DrugListSortMode.ALPHABETICAL)
        updateDefaultVnSubMode(context, VnTabSubMode.ORDER_1657)
        updateDefaultObsSubMode(context, ObsTabSubMode.ORDER_1201)
        updateDefaultAbxSubMode(context, AbxSubMode.NOSOLOGIES)
        updateDefaultVteSubMode(context, VteSubMode.SCALES)
        enabledTabs.clear()
        enabledTabs.addAll(listOf(0, 1, 2, 3, 4))
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_ENABLED_TABS, setOf("0", "1", "2", "3", "4"))
            .putBoolean(KEY_VTE_TAB_MIGRATED, true)
            .apply()
        updateStartTabIndex(context, 0)
    }
}
