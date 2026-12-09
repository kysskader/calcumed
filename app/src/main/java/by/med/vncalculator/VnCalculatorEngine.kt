package by.med.vncalculator

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.concurrent.atomic.AtomicLong

private val periodIdGenerator = AtomicLong(1L)

enum class ThemeMode(val title: String) {
    SYSTEM("Системная"),
    LIGHT("Светлая"),
    DARK("Тёмная")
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

object AppSettings {
    private const val PREFS_NAME = "vn_calculator_prefs"
    private const val KEY_THEME = "theme_mode"
    private const val KEY_DYNAMIC = "dynamic_color"
    private const val KEY_ACCENT_COLOR = "accent_color"
    private const val KEY_ANIM = "animation_mode"
    private const val KEY_COMPACT = "compact_cards"
    private const val KEY_LARGE_DIR_TEXT = "large_directory_text"
    private const val KEY_LARGE_ABX_TEXT = "large_antibiotics_text"
    private const val KEY_LARGE_CALC_TEXT = "large_calculator_text"
    private const val KEY_SMART_BACK = "smart_back_navigation"
    private const val KEY_MILESTONE_REMAINING = "show_milestone_remaining_days"
    private const val KEY_ENABLE_1657_COMPARISON = "enable_1657_comparison"
    private const val KEY_START_TAB_INDEX = "start_tab_index"
    private const val KEY_ENABLED_TABS = "enabled_tabs"
    private const val KEY_FAVORITES = "favorite_entries"

    var themeMode by mutableStateOf(ThemeMode.SYSTEM)
        private set

    var dynamicColor by mutableStateOf(true)
        private set

    var accentColor by mutableStateOf(AccentColor.BLUE)
        private set

    var animationMode by mutableStateOf(AnimationMode.LIGHT)
        private set

    var compactCards by mutableStateOf(false)
        private set

    var largeDirectoryText by mutableStateOf(false)
        private set

    var largeAntibioticsText by mutableStateOf(false)
        private set

    var largeCalculatorText by mutableStateOf(false)
        private set

    var smartBackNavigation by mutableStateOf(true)
        private set

    var showMilestoneRemainingDays by mutableStateOf(true)
        private set

    var enable1657Comparison by mutableStateOf(true)
        private set

    var startTabIndex by mutableIntStateOf(0)
        private set

    val enabledTabs = mutableStateListOf(0, 1, 2, 3)

    val favoriteKeys = mutableStateListOf<String>()

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedTheme = prefs.getString(KEY_THEME, ThemeMode.SYSTEM.name)
        themeMode = runCatching { ThemeMode.valueOf(savedTheme ?: "") }.getOrDefault(ThemeMode.SYSTEM)
        dynamicColor = prefs.getBoolean(KEY_DYNAMIC, true)
        val savedAccent = prefs.getString(KEY_ACCENT_COLOR, AccentColor.BLUE.name)
        accentColor = runCatching { AccentColor.valueOf(savedAccent ?: "") }.getOrDefault(AccentColor.BLUE)
        val savedAnim = prefs.getString(KEY_ANIM, AnimationMode.LIGHT.name)
        animationMode = runCatching { AnimationMode.valueOf(savedAnim ?: "") }.getOrDefault(AnimationMode.LIGHT)
        compactCards = prefs.getBoolean(KEY_COMPACT, false)
        largeDirectoryText = prefs.getBoolean(KEY_LARGE_DIR_TEXT, false)
        largeAntibioticsText = prefs.getBoolean(KEY_LARGE_ABX_TEXT, false)
        largeCalculatorText = prefs.getBoolean(KEY_LARGE_CALC_TEXT, false)
        smartBackNavigation = prefs.getBoolean(KEY_SMART_BACK, true)
        showMilestoneRemainingDays = prefs.getBoolean(KEY_MILESTONE_REMAINING, true)
        enable1657Comparison = prefs.getBoolean(KEY_ENABLE_1657_COMPARISON, true)

        val savedTabs = prefs.getStringSet(KEY_ENABLED_TABS, null)
            ?.mapNotNull { it.toIntOrNull() }
            ?.filter { it in 0..3 }
            ?.distinct()
            ?.sorted()
        enabledTabs.clear()
        if (savedTabs.isNullOrEmpty()) {
            enabledTabs.addAll(listOf(0, 1, 2, 3))
        } else {
            enabledTabs.addAll(savedTabs)
        }

        val savedStart = prefs.getInt(KEY_START_TAB_INDEX, 0).coerceIn(0, 3)
        startTabIndex = if (enabledTabs.contains(savedStart)) savedStart else enabledTabs.first()

        favoriteKeys.clear()
        val savedFavs = prefs.getStringSet(KEY_FAVORITES, emptySet()).orEmpty()
        favoriteKeys.addAll(savedFavs.sorted())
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

    fun updateLargeDirectoryText(context: Context, enabled: Boolean) {
        largeDirectoryText = enabled
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_LARGE_DIR_TEXT, enabled).apply()
    }

    fun updateLargeAntibioticsText(context: Context, enabled: Boolean) {
        largeAntibioticsText = enabled
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_LARGE_ABX_TEXT, enabled).apply()
    }

    fun updateLargeCalculatorText(context: Context, enabled: Boolean) {
        largeCalculatorText = enabled
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_LARGE_CALC_TEXT, enabled).apply()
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

    fun updateStartTabIndex(context: Context, index: Int) {
        if (!enabledTabs.contains(index)) return
        startTabIndex = index.coerceIn(0, 3)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putInt(KEY_START_TAB_INDEX, startTabIndex).apply()
    }

    fun isTabEnabled(index: Int): Boolean = enabledTabs.contains(index)

    fun setTabEnabled(context: Context, index: Int, enabled: Boolean) {
        if (index !in 0..3) return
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

    fun resetToDefaults(context: Context) {
        updateThemeMode(context, ThemeMode.SYSTEM)
        updateAccentColor(context, AccentColor.BLUE)
        updateDynamicColor(context, true)
        updateAnimationMode(context, AnimationMode.LIGHT)
        updateCompactCards(context, false)
        updateLargeDirectoryText(context, false)
        updateLargeAntibioticsText(context, false)
        updateLargeCalculatorText(context, false)
        updateSmartBackNavigation(context, true)
        updateShowMilestoneRemainingDays(context, true)
        updateEnable1657Comparison(context, true)
        enabledTabs.clear()
        enabledTabs.addAll(listOf(0, 1, 2, 3))
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_ENABLED_TABS, setOf("0", "1", "2", "3"))
            .apply()
        updateStartTabIndex(context, 0)
    }
}

data class SickLeavePeriod(
    val id: Long = periodIdGenerator.getAndIncrement(),
    val startDate: LocalDate,
    val endDate: LocalDate,
    val stageName: String = "Больничный"
) {
    val daysCount: Int
        get() = (ChronoUnit.DAYS.between(startDate, endDate).toInt() + 1).coerceAtLeast(1)
}

data class VkkMilestone(
    val dayNumber: Int,
    val targetDate: LocalDate,
    val title: String,
    val isLimitReached: Boolean = false
)

data class DurationVariant(
    val condition: String,
    val days: String
)

data class ClinicalDurationEntry(
    val category: String,
    val icdCode: String,
    val diagnosis: String,
    val variants: List<DurationVariant>,
    val note: String = ""
) {
    val favoriteKey: String
        get() = "1657|${icdCode.trim()}|${diagnosis.trim()}"
}

data class DispensaryEntry(
    val populationType: String,
    val chapter: String,
    val icdCode: String,
    val diagnosis: String,
    val shortObserver: String,
    val specialistsAndTerm: String,
    val mandatoryExams: List<String>,
    val byIndication: String = "",
    val linkedIcd1657: String = ""
) {
    val favoriteKey: String
        get() = "1201|${populationType.trim()}|${icdCode.trim()}|${diagnosis.trim()}"

    fun toClipboardText(): String {
        val sb = StringBuilder()
        sb.append("МКБ-10: ").append(icdCode.ifBlank { "не указан" })
        if (populationType.isNotBlank()) {
            sb.append(" (").append(populationType).append(")")
        }
        sb.append("\nДиагноз: ").append(diagnosis)
        if (specialistsAndTerm.isNotBlank()) {
            sb.append("\nНаблюдение и сроки: ").append(specialistsAndTerm)
        }
        if (mandatoryExams.isNotEmpty()) {
            sb.append("\nОбязательные обследования:\n")
            mandatoryExams.forEach { exam ->
                sb.append("• ").append(exam).append("\n")
            }
        }
        if (byIndication.isNotBlank()) {
            sb.append("\nПо показаниям / дополнения:\n").append(byIndication)
        }
        return sb.toString().trim()
    }
}

data class NosologyVariant(
    val severityOrProfile: String,
    val empiricalFirstLine: String,
    val betaLactamAllergyOrAlternative: String,
    val stepDownOral: String,
    val diaryTemplate: String
)

data class AntibioticNosologyEntry(
    val id: String,
    val category: String,
    val name: String,
    val icd10Codes: List<String>,
    val population: String,
    val setting: String,
    val sourceProtocol: String,
    val probablePathogens: List<String>,
    val variants: List<NosologyVariant>
) {
    val favoriteKey: String get() = "abx|nosology|$id"
}

data class AntifungalEntry(
    val id: String,
    val infection: String,
    val icd10Codes: List<String>,
    val pathogens: List<String>,
    val firstLine: String,
    val alternatives: String,
    val notes: String,
    val source: String
) {
    val favoriteKey: String get() = "abx|antifungal|$id"
}

data class PapRepeatInterval(
    val drug: String,
    val tHalf: String,
    val repeatInterval: String
)

data class PapProcedureEntry(
    val id: String,
    val category: String,
    val procedure: String,
    val recommendedRegimen: String,
    val allergyRegimen: String,
    val notIndicated: String,
    val diaryTemplate: String
)

data class PapAgeWeightRule(
    val condition: String,
    val minAgeMonths: Double,
    val maxAgeMonths: Double,
    val minWeightKg: Double,
    val maxWeightKg: Double,
    val doseMgPerKg: Double?,
    val doseMgPerKgRange: String,
    val fixedDoseMg: Double?,
    val maxSingleDoseMg: Double,
    val route: String,
    val timingMinutesBefore: Int,
    val infusionDurationMin: Int,
    val repeatIntervalHours: Int?
)

data class PapPediatricDrug(
    val drugId: String,
    val drugName: String,
    val indications: List<String>,
    val ageWeightRules: List<PapAgeWeightRule>,
    val contraindicationNote: String,
    val source: String
)

data class PapPediatricCalculatorData(
    val description: String,
    val generalRulesPediatric: String,
    val drugs: List<PapPediatricDrug>
)

data class PapReferenceData(
    val timing: String,
    val duration: String,
    val governance: String,
    val vancomycinIndications: String,
    val repeatTriggers: String,
    val repeatIntervals: List<PapRepeatInterval>,
    val allergyCombinations: List<String>,
    val pediatricDoses: List<String>,
    val procedures: List<PapProcedureEntry>,
    val pediatricPapCalc: PapPediatricCalculatorData?
)

data class DrugCalculatorEntry(
    val id: String,
    val name: String,
    val atcCode: String,
    val group: String,
    val isReserve: Boolean,
    val formsAvailable: String,
    val adultStandardDose: String,
    val pediatricDosing: String,
    val renalAdjustment: String,
    val hepaticAdjustment: String,
    val pregnancyLactation: String,
    val administration: String,
    val warningsAndInteractions: String
)

data class RenalHepaticSummaryData(
    val source: String,
    val cockcroftGaultAndCkdEpiNote: String,
    val noRenalAdjustmentRequired: List<String>,
    val hepaticAdjustmentRequired: List<Pair<String, String>>,
    val akiAndCkdDefinitions: String,
    val gfrCalculationFormulas: List<String>,
    val childPughNote: String,
    val childPughClasses: List<String>
)

data class MicrobiologyRulesData(
    val source: String,
    val bloodCulture: String,
    val urineCulture: String,
    val respiratorySamples: String,
    val skinAndWounds: String,
    val nosocomialInfections: String
)

data class ResistanceDeterminantEntry(
    val groupLabel: String,
    val genotype: String,
    val mechanism: String,
    val resistantTo: List<String>,
    val possibleAbx: List<String>,
    val note: String
)

data class ResistanceApp7Data(
    val source: String,
    val generalNote: String,
    val entries: List<ResistanceDeterminantEntry>
)

data class AntibioticsKnowledgeBase(
    val version: String,
    val reserveRule: String,
    val organizationalRules: List<String>,
    val stepDownCriteria: List<String>,
    val respDurationRules: String,
    val respClinicalStabilityRequired: String,
    val efficacyEvaluationWindow: String,
    val procalcitoninGuidance: List<Pair<String, String>>,
    val eucastS: String,
    val eucastI: String,
    val eucastR: String,
    val microbiologyRules: MicrobiologyRulesData,
    val nosologies: List<AntibioticNosologyEntry>,
    val antifungals: List<AntifungalEntry>,
    val pap: PapReferenceData,
    val drugs: List<DrugCalculatorEntry>,
    val renalHepaticSummary: RenalHepaticSummaryData,
    val forbiddenCombinations: List<Pair<String, String>>,
    val crossAllergyRules: List<String>,
    val typicalPrescribingErrors: List<String>,
    val resistanceApp7: ResistanceApp7Data
)

object VnCalculatorEngine {
    val dateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    var order1657Directory: List<ClinicalDurationEntry> = emptyList()
        private set

    var order1201Directory: List<DispensaryEntry> = emptyList()
        private set

    var dispensaryVersion: String = ""
        private set

    var antibioticsDb: AntibioticsKnowledgeBase? = null
        private set

    fun initDirectories(context: Context) {
        AppSettings.init(context)
        if (order1657Directory.isEmpty()) {
            order1657Directory = loadOrder1657FromJson(context)
        }
        if (order1201Directory.isEmpty()) {
            order1201Directory = loadOrder1201FromJson(context)
        }
        if (antibioticsDb == null) {
            antibioticsDb = loadAntibioticsFromJson(context)
        }
    }

    private fun JSONArray.toStringList(): List<String> =
        List(length()) { idx -> optString(idx, "").trim() }.filter { it.isNotEmpty() }

    private fun formatFlexValue(value: Any?): String {
        return when (value) {
            null, JSONObject.NULL -> ""
            is String -> value.trim()
            is JSONArray -> List(value.length()) { i -> formatFlexValue(value.opt(i)) }
                .filter { it.isNotEmpty() }
                .joinToString("\n") { line ->
                    val clean = line.trimStart('•', '-', ' ')
                    "• $clean"
                }
            is JSONObject -> value.keys().asSequence().mapNotNull { key ->
                val formattedVal = formatFlexValue(value.opt(key))
                if (formattedVal.isBlank()) null
                else {
                    val label = when (key) {
                        "indications" -> "Показания"
                        "rules" -> "Правила забора"
                        "not_indicated" -> "Не показано"
                        else -> key
                    }
                    if (formattedVal.contains("\n")) "$label:\n$formattedVal" else "$label: $formattedVal"
                }
            }.joinToString("\n\n")
            else -> value.toString().trim()
        }
    }

    private fun JSONObject?.flexText(key: String): String {
        if (this == null || !has(key) || isNull(key)) return ""
        return formatFlexValue(opt(key))
    }

    private fun loadAntibioticsFromJson(context: Context): AntibioticsKnowledgeBase? = runCatching {
        val jsonStr = context.assets.open("antibiotics_522.json").bufferedReader().use { it.readText() }
        val root = JSONObject(jsonStr)
        val meta = root.optJSONObject("metadata")
        val version = meta?.optString("version", "") ?: ""
        val reserveRule = meta?.optString("reserve_prescribing_rule", "") ?: ""
        val organizationalRules = meta?.optJSONArray("organizational_rules_prikaz_522")?.toStringList().orEmpty()

        val stepDownObj = root.optJSONObject("step_down_criteria")
        val stepDownList = stepDownObj?.optJSONArray("step_down_criteria")?.toStringList().orEmpty()
        val discObj = stepDownObj?.optJSONObject("discontinuation_criteria_respiratory")
        val respDurationRules = discObj?.optString("duration_rules", "") ?: ""
        val respStability = discObj?.optString("clinical_stability_required", "") ?: ""
        val efficacyWindow = stepDownObj?.optString("efficacy_evaluation_window", "") ?: ""

        val pctObj = stepDownObj?.optJSONObject("procalcitonin_guidance")
        val pctList = pctObj?.keys()?.asSequence()?.mapNotNull { k ->
            val desc = pctObj.optString(k, "").trim()
            if (desc.isNotEmpty()) k to desc else null
        }?.toList().orEmpty()

        val eucastObj = stepDownObj?.optJSONObject("eucast_interpretation_app5")
        val eucastS = eucastObj?.optString("S", "") ?: ""
        val eucastI = eucastObj?.optString("I", "") ?: ""
        val eucastR = eucastObj?.optString("R", "") ?: ""

        val microObj = root.optJSONObject("microbiology_sampling_rules")
        val microbiologyRules = MicrobiologyRulesData(
            source = microObj?.optString("source", "") ?: "",
            bloodCulture = microObj.flexText("blood_culture"),
            urineCulture = microObj.flexText("urine_culture"),
            respiratorySamples = microObj.flexText("respiratory_samples"),
            skinAndWounds = microObj.flexText("skin_and_wounds"),
            nosocomialInfections = microObj.flexText("nosocomial_infections")
        )

        val nosologiesArr = root.optJSONArray("nosologies") ?: JSONArray()
        val nosologies = List(nosologiesArr.length()) { i ->
            val obj = nosologiesArr.getJSONObject(i)
            val variantsArr = obj.optJSONArray("variants") ?: JSONArray()
            val variants = List(variantsArr.length()) { j ->
                val v = variantsArr.getJSONObject(j)
                NosologyVariant(
                    severityOrProfile = v.optString("severity_or_profile", ""),
                    empiricalFirstLine = v.optString("empirical_first_line", ""),
                    betaLactamAllergyOrAlternative = v.optString("beta_lactam_allergy_or_alternative", ""),
                    stepDownOral = v.optString("step_down_oral", ""),
                    diaryTemplate = v.optString("diary_template", "")
                )
            }
            AntibioticNosologyEntry(
                id = obj.optString("id", "nos_$i"),
                category = obj.optString("category", "Прочее"),
                name = obj.optString("name", ""),
                icd10Codes = obj.optJSONArray("icd10_codes")?.toStringList().orEmpty(),
                population = obj.optString("population", "all"),
                setting = obj.optString("setting", ""),
                sourceProtocol = obj.optString("source_protocol", ""),
                probablePathogens = obj.optJSONArray("probable_pathogens")?.toStringList().orEmpty(),
                variants = variants
            )
        }

        val antifungalsArr = root.optJSONArray("antifungal_therapy") ?: JSONArray()
        val antifungals = List(antifungalsArr.length()) { i ->
            val obj = antifungalsArr.getJSONObject(i)
            AntifungalEntry(
                id = obj.optString("id", "af_$i"),
                infection = obj.optString("infection", ""),
                icd10Codes = obj.optJSONArray("icd10_codes")?.toStringList().orEmpty(),
                pathogens = obj.optJSONArray("pathogens")?.toStringList().orEmpty(),
                firstLine = obj.optString("first_line", ""),
                alternatives = obj.optString("alternatives", ""),
                notes = obj.optString("notes", ""),
                source = obj.optString("source", "")
            )
        }

        val papObj = root.optJSONObject("perioperative_prophylaxis") ?: JSONObject()
        val papGen = papObj.optJSONObject("general_rules") ?: JSONObject()
        val repeatArr = papObj.optJSONArray("repeat_dosing_intervals") ?: JSONArray()
        val repeatIntervals = List(repeatArr.length()) { i ->
            val r = repeatArr.getJSONObject(i)
            PapRepeatInterval(
                drug = r.optString("drug", ""),
                tHalf = r.optString("t_half", ""),
                repeatInterval = r.optString("repeat_interval", "")
            )
        }
        val pedArr = papObj.optJSONArray("pediatric_pap_doses") ?: JSONArray()
        val pediatricDoses = List(pedArr.length()) { i ->
            val raw = pedArr.opt(i)
            if (raw is JSONObject) {
                val dName = raw.optString("drug", "")
                val dDose = raw.optString("dose", "")
                if (dName.isNotBlank() && dDose.isNotBlank()) "$dName: $dDose" else (dName.ifBlank { dDose })
            } else {
                raw?.toString().orEmpty().trim()
            }
        }.filter { it.isNotEmpty() }

        val procArr = papObj.optJSONArray("procedures") ?: JSONArray()
        val procedures = List(procArr.length()) { i ->
            val pr = procArr.getJSONObject(i)
            PapProcedureEntry(
                id = pr.optString("id", "pap_$i"),
                category = pr.optString("category", "Хирургия"),
                procedure = pr.optString("procedure", ""),
                recommendedRegimen = pr.optString("recommended_regimen", ""),
                allergyRegimen = pr.optString("allergy_regimen", ""),
                notIndicated = pr.optString("not_indicated", ""),
                diaryTemplate = pr.optString("diary_template", "")
            )
        }

        val pedCalcObj = papObj.optJSONObject("pediatric_pap_calculator")
        val pediatricPapCalc = if (pedCalcObj != null) {
            val dArr = pedCalcObj.optJSONArray("drugs") ?: JSONArray()
            val pedDrugs = List(dArr.length()) { i ->
                val d = dArr.getJSONObject(i)
                val rulesArr = d.optJSONArray("age_weight_rules") ?: JSONArray()
                val rules = List(rulesArr.length()) { j ->
                    val r = rulesArr.getJSONObject(j)
                    PapAgeWeightRule(
                        condition = r.optString("condition", ""),
                        minAgeMonths = r.optDouble("min_age_months", -1.0),
                        maxAgeMonths = r.optDouble("max_age_months", -1.0),
                        minWeightKg = r.optDouble("min_weight_kg", -1.0),
                        maxWeightKg = r.optDouble("max_weight_kg", -1.0),
                        doseMgPerKg = if (r.isNull("dose_mg_per_kg")) null else r.optDouble("dose_mg_per_kg"),
                        doseMgPerKgRange = r.optString("dose_mg_per_kg_range", ""),
                        fixedDoseMg = if (r.isNull("fixed_dose_mg")) null else r.optDouble("fixed_dose_mg"),
                        maxSingleDoseMg = r.optDouble("max_single_dose_mg", 0.0),
                        route = r.optString("route", ""),
                        timingMinutesBefore = r.optInt("timing_minutes_before", 0),
                        infusionDurationMin = r.optInt("infusion_duration_min", 0),
                        repeatIntervalHours = if (r.isNull("repeat_interval_hours")) null else r.optInt("repeat_interval_hours")
                    )
                }
                PapPediatricDrug(
                    drugId = d.optString("drug_id", ""),
                    drugName = d.optString("drug_name", ""),
                    indications = d.optJSONArray("indications")?.toStringList().orEmpty(),
                    ageWeightRules = rules,
                    contraindicationNote = d.optString("contraindication_note", ""),
                    source = d.optString("source", "")
                )
            }
            PapPediatricCalculatorData(
                description = pedCalcObj.optString("description", ""),
                generalRulesPediatric = pedCalcObj.optString("general_rules_pediatric", ""),
                drugs = pedDrugs
            )
        } else null

        val papData = PapReferenceData(
            timing = papGen.optString("timing", ""),
            duration = papGen.optString("duration", ""),
            governance = papGen.optString("governance", ""),
            vancomycinIndications = papGen.flexText("vancomycin_indications"),
            repeatTriggers = papObj.flexText("repeat_dosing_triggers"),
            repeatIntervals = repeatIntervals,
            allergyCombinations = papObj.optJSONArray("beta_lactam_type1_allergy_combinations")?.toStringList().orEmpty(),
            pediatricDoses = pediatricDoses,
            procedures = procedures,
            pediatricPapCalc = pediatricPapCalc
        )

        val drugsArr = root.optJSONArray("drugs_calculator_db") ?: JSONArray()
        val drugs = List(drugsArr.length()) { i ->
            val d = drugsArr.getJSONObject(i)
            DrugCalculatorEntry(
                id = d.optString("id", "drug_$i"),
                name = d.optString("name", ""),
                atcCode = d.optString("atc_code", ""),
                group = d.optString("group", ""),
                isReserve = d.optBoolean("is_reserve", false),
                formsAvailable = d.optString("forms_available", ""),
                adultStandardDose = d.optString("adult_standard_dose", ""),
                pediatricDosing = d.optString("pediatric_dosing", ""),
                renalAdjustment = d.optString("renal_adjustment", ""),
                hepaticAdjustment = d.optString("hepatic_adjustment", ""),
                pregnancyLactation = d.optString("pregnancy_lactation", ""),
                administration = d.optString("administration", ""),
                warningsAndInteractions = d.optString("warnings_and_interactions", "")
            )
        }

        val rhObj = root.optJSONObject("prikaz_522_renal_and_hepatic_summary") ?: JSONObject()
        val hepReqArr = rhObj.optJSONArray("hepatic_adjustment_required") ?: JSONArray()
        val hepaticRequired = List(hepReqArr.length()) { i ->
            val h = hepReqArr.getJSONObject(i)
            h.optString("drug", "") to h.optString("action", "")
        }.filter { it.first.isNotBlank() }
        val cpObj = rhObj.optJSONObject("child_pugh_classes")
        val renalHepatic = RenalHepaticSummaryData(
            source = rhObj.optString("source", ""),
            cockcroftGaultAndCkdEpiNote = rhObj.optString("cockcroft_gault_and_ckd_epi_note", ""),
            noRenalAdjustmentRequired = rhObj.optJSONArray("no_renal_adjustment_usually_required")?.toStringList().orEmpty(),
            hepaticAdjustmentRequired = hepaticRequired,
            akiAndCkdDefinitions = rhObj.optString("aki_and_ckd_definitions", ""),
            gfrCalculationFormulas = rhObj.optJSONArray("gfr_calculation_formulas")?.toStringList().orEmpty(),
            childPughNote = cpObj?.optString("note", "") ?: "",
            childPughClasses = cpObj?.optJSONArray("classes")?.toStringList().orEmpty()
        )

        val compObj = root.optJSONObject("compatibility_and_pitfalls") ?: JSONObject()
        val forbArr = compObj.optJSONArray("forbidden_or_irrational_combinations") ?: JSONArray()
        val forbidden = List(forbArr.length()) { i ->
            val f = forbArr.getJSONObject(i)
            f.optString("combination", "") to f.optString("reason", "")
        }.filter { it.first.isNotBlank() }
        val crossAllergy = compObj.optJSONArray("cross_allergy_rules")?.toStringList().orEmpty()
        val typicalErrors = compObj.optJSONArray("typical_prescribing_errors")?.toStringList().orEmpty()

        val resObj = root.optJSONObject("resistance_determinants_app7") ?: JSONObject()
        val resEntries = mutableListOf<ResistanceDeterminantEntry>()
        val gpArr = resObj.optJSONArray("gram_positive") ?: JSONArray()
        for (i in 0 until gpArr.length()) {
            val g = gpArr.getJSONObject(i)
            resEntries.add(
                ResistanceDeterminantEntry(
                    groupLabel = "Грамположительные",
                    genotype = g.optString("genotype", ""),
                    mechanism = g.optString("mechanism", ""),
                    resistantTo = g.optJSONArray("resistant_to")?.toStringList().orEmpty(),
                    possibleAbx = g.optJSONArray("possible_abx")?.toStringList().orEmpty(),
                    note = g.optString("note", "")
                )
            )
        }
        val gnArr = resObj.optJSONArray("gram_negative") ?: JSONArray()
        for (i in 0 until gnArr.length()) {
            val g = gnArr.getJSONObject(i)
            resEntries.add(
                ResistanceDeterminantEntry(
                    groupLabel = "Грамотрицательные",
                    genotype = g.optString("genotype", ""),
                    mechanism = g.optString("mechanism", ""),
                    resistantTo = g.optJSONArray("resistant_to")?.toStringList().orEmpty(),
                    possibleAbx = g.optJSONArray("possible_abx")?.toStringList().orEmpty(),
                    note = g.optString("note", "")
                )
            )
        }
        val resistanceApp7 = ResistanceApp7Data(
            source = resObj.optString("source", ""),
            generalNote = resObj.optString("general_note", ""),
            entries = resEntries
        )

        AntibioticsKnowledgeBase(
            version = version,
            reserveRule = reserveRule,
            organizationalRules = organizationalRules,
            stepDownCriteria = stepDownList,
            respDurationRules = respDurationRules,
            respClinicalStabilityRequired = respStability,
            efficacyEvaluationWindow = efficacyWindow,
            procalcitoninGuidance = pctList,
            eucastS = eucastS,
            eucastI = eucastI,
            eucastR = eucastR,
            microbiologyRules = microbiologyRules,
            nosologies = nosologies,
            antifungals = antifungals,
            pap = papData,
            drugs = drugs,
            renalHepaticSummary = renalHepatic,
            forbiddenCombinations = forbidden,
            crossAllergyRules = crossAllergy,
            typicalPrescribingErrors = typicalErrors,
            resistanceApp7 = resistanceApp7
        )
    }.getOrNull()

    private fun loadOrder1657FromJson(context: Context): List<ClinicalDurationEntry> = runCatching {
        val jsonStr = context.assets.open("order_1657.json").bufferedReader().use { it.readText() }
        val array = JSONArray(jsonStr)
        List(array.length()) { i ->
            val obj = array.getJSONObject(i)
            val variantsArr = obj.getJSONArray("variants")
            val variants = List(variantsArr.length()) { j ->
                val vObj = variantsArr.getJSONObject(j)
                DurationVariant(
                    condition = vObj.getString("condition"),
                    days = vObj.getString("days")
                )
            }
            ClinicalDurationEntry(
                category = obj.getString("category"),
                icdCode = obj.getString("icdCode"),
                diagnosis = obj.getString("diagnosis"),
                variants = variants,
                note = obj.optString("note", "")
            )
        }
    }.getOrDefault(emptyList())

    private fun loadOrder1201FromJson(context: Context): List<DispensaryEntry> = runCatching {
        val jsonStr = context.assets.open("dispensary_1201.json").bufferedReader().use { it.readText() }
        val root = JSONObject(jsonStr)

        val meta = root.optJSONObject("metadata")
        dispensaryVersion = meta?.optString("version", "") ?: ""

        val recordsArr = root.getJSONArray("records")
        val resultList = mutableListOf<DispensaryEntry>()

        for (i in 0 until recordsArr.length()) {
            val rec = recordsArr.getJSONObject(i)
            val popRaw = rec.optString("population", "")
            val populationType = when (popRaw) {
                "children" -> "Дети <18"
                "adults" -> "Взрослые"
                else -> "Взрослые и Дети"
            }

            val icdArr = rec.optJSONArray("icd10_codes")
            val icdCode = if (icdArr != null && icdArr.length() > 0) {
                List(icdArr.length()) { j -> icdArr.getString(j) }.joinToString(", ")
            } else {
                rec.optString("icd_codes", "")
            }

            val rawClass = rec.optString("icd10_class", "")
            val chapter = if (rawClass.isBlank()) "Прочее" else if (rawClass.lowercase().startsWith("класс")) rawClass else "Класс $rawClass"

            val specialistsAndTerm = rec.optString("observation_and_duration", "")
            val examsStr = rec.optString("exams_and_frequency", "")
            val mandatoryExams = if (examsStr.isNotBlank()) {
                examsStr.split(";").map { it.trim().replaceFirstChar { c -> c.uppercase() } }.filter { it.isNotEmpty() }
            } else emptyList()

            val protocolsArr = rec.optJSONArray("protocol_supplements")
            val byIndicationList = mutableListOf<String>()
            if (protocolsArr != null) {
                for (j in 0 until protocolsArr.length()) {
                    val pObj = protocolsArr.getJSONObject(j)
                    val pName = pObj.optString("protocol")
                    val pDetails = pObj.optString("details", pObj.optString("note", ""))
                    if (pName.isNotBlank() || pDetails.isNotBlank()) {
                        byIndicationList.add(if (pName.isNotBlank()) "$pName: $pDetails" else pDetails)
                    }
                }
            }
            val byIndication = byIndicationList.joinToString("\n\n")

            var shortObs = specialistsAndTerm.substringBefore("—").substringBefore(",").trim()
            if (shortObs.length > 34) shortObs = shortObs.take(34) + "..."
            if (shortObs.isBlank()) shortObs = "Специалист"

            resultList.add(
                DispensaryEntry(
                    populationType = populationType,
                    chapter = chapter,
                    icdCode = icdCode,
                    diagnosis = rec.optString("name", ""),
                    shortObserver = shortObs,
                    specialistsAndTerm = specialistsAndTerm,
                    mandatoryExams = mandatoryExams,
                    byIndication = byIndication,
                    linkedIcd1657 = rec.optString("linkedIcd1657", "")
                )
            )
        }
        resultList
    }.getOrDefault(emptyList())

    fun calculateEndDate(startDate: LocalDate, days: Int): LocalDate =
        if (days <= 1) startDate else startDate.plusDays((days - 1).toLong())

    fun calculateMilestones(caseStartDate: LocalDate, isTuberculosis: Boolean = false): List<VkkMilestone> {
        val maxContinuousDays = if (isTuberculosis) 180 else 120
        val milestones = mutableListOf(VkkMilestone(10, calculateEndDate(caseStartDate, 10), "Макс. единоличное продление врачом (далее с зав. отд.)"))
        var currentDay = 30
        while (currentDay < maxContinuousDays) {
            milestones.add(VkkMilestone(currentDay, calculateEndDate(caseStartDate, currentDay), "Плановое направление на ВКК ($currentDay-й день)"))
            currentDay += 30
        }
        milestones.add(VkkMilestone(maxContinuousDays, calculateEndDate(caseStartDate, maxContinuousDays), "Предельный срок непрерывной ВН ($maxContinuousDays дн. — ВКК/МСЭК)", true))
        return milestones
    }
}
