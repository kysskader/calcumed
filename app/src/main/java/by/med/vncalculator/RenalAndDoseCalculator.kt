package by.med.vncalculator

import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToInt

enum class RenalCalcMode(val title: String) {
    CKD("ХБП (CKD-EPI 2021)"),
    AKI("ОПП (Джеллифф)")
}

fun formatDoseNumber(value: Double): String =
    String.format(Locale.US, "%.1f", value).removeSuffix(".0")

fun formatGramOrMg(mg: Double): String {
    val rounded = mg.roundToInt()
    return if (rounded >= 1000 && rounded % 500 == 0) {
        val grams = rounded / 1000.0
        "${formatDoseNumber(grams)} г ($rounded мг)"
    } else {
        "$rounded мг"
    }
}

fun expandMedicalAbbreviations(text: String): String {
    return text
        .replace(Regex("""(?<![А-Яа-яA-Za-z])в/в(?![А-Яа-яA-Za-z])"""), "внутривенно")
        .replace(Regex("""(?<![А-Яа-яA-Za-z])в/м(?![А-Яа-яA-Za-z])"""), "внутримышечно")
        .replace(Regex("""р/сут"""), "раз в сутки")
        .replace(Regex("""р/нед"""), "раз в неделю")
        .replace(Regex("""мг/сут(?![А-Яа-яA-Za-z])"""), "мг в сутки")
        .replace(Regex("""г/сут(?![А-Яа-яA-Za-z])"""), "г в сутки")
        .replace(Regex("""\bсут\b"""), "сутки")
        .replace(Regex("""\bнед\b"""), "недель")
        .replace(Regex("""\bмес\b"""), "месяцев")
        .replace(Regex("""\bмакс\.?"""), "максимум")
        .replace(Regex("""\bвзр\.?"""), "взрослые")
        .replace(Regex("""\bч\b"""), "часов")
}

// Обновлённая прикроватная формула Шварца (Bedside Schwartz 2009) для детей (1–17 лет):
// рСКФ (мл/мин/1.73 м²) = 36.5 × рост (см) / креатинин сыворотки (мкмоль/л)
fun calculateBedsideSchwartzGfr(
    heightCm: Double?,
    scrMicromolPerL: Double?
): Double? {
    if (heightCm == null || heightCm <= 20.0 || heightCm > 260.0) return null
    if (scrMicromolPerL == null || scrMicromolPerL <= 0.0) return null
    return ((36.5 * heightCm) / scrMicromolPerL).coerceAtLeast(1.0)
}

// CKD-EPI 2021 (без расового коэффициента): рСКФ в мл/мин/1.73 м2
fun calculateCkdEpi2021(
    scrMicromolPerL: Double,
    ageYears: Double,
    isFemale: Boolean
): Double? {
    if (scrMicromolPerL <= 0.0 || ageYears <= 0.0) return null
    val scrMgDl = scrMicromolPerL / 88.4
    val kappa = if (isFemale) 0.7 else 0.9
    val alpha = if (isFemale) -0.241 else -0.302
    val ratio = scrMgDl / kappa
    val minPart = minOf(ratio, 1.0).pow(alpha)
    val maxPart = maxOf(ratio, 1.0).pow(-1.200)
    val sexFactor = if (isFemale) 1.012 else 1.0
    return 142.0 * minPart * maxPart * (0.9938.pow(ageYears)) * sexFactor
}

// Расчётный клиренс креатинина (рКК в мл/мин) по Кокрофту–Голту (абсолютное значение в мл/мин с учётом веса, возраста и пола)
fun calculateCockcroftGaultCrCl(
    scrMicromolPerL: Double,
    ageYears: Double,
    weightKg: Double?,
    heightCm: Double? = null,
    isFemale: Boolean
): Double? {
    if (scrMicromolPerL <= 0.0 || ageYears <= 0.0 || weightKg == null || weightKg <= 0.0) return null
    val sexFactor = if (isFemale) 0.85 else 1.0
    val crCl = ((140.0 - ageYears) * weightKg * sexFactor) / (0.814 * scrMicromolPerL)
    if (crCl <= 0.0) return null
    return crCl.coerceAtLeast(1.0)
}

// Площадь поверхности тела (ППТ / BSA, м²) по формуле Дюбуа
fun calculateBsaDuBois(weightKg: Double?, heightCm: Double?): Double? {
    if (weightKg == null || weightKg <= 0.0 || heightCm == null || heightCm <= 0.0) return null
    return 0.007184 * weightKg.pow(0.425) * heightCm.pow(0.725)
}

// Индивидуальная (неиндексированная) рСКФ в мл/мин с пересчётом на ППТ пациента
fun calculateDeindexedGfr(gfrPer173: Double?, weightKg: Double?, heightCm: Double?): Double? {
    if (gfrPer173 == null || gfrPer173 <= 0.0) return null
    val bsa = calculateBsaDuBois(weightKg, heightCm) ?: return null
    return (gfrPer173 * (bsa / 1.73)).coerceAtLeast(1.0)
}

// Формула Джеллиффа (1973) для ОПП: расчётная скорость выведения креатинина / рКК (мл/мин)
fun calculateJelliffeAki(
    scrMicromolPerL: Double,
    ageYears: Double,
    weightKg: Double?,
    heightCm: Double?,
    isFemale: Boolean
): Double? {
    if (scrMicromolPerL <= 0.0 || ageYears <= 0.0) return null
    val scrMgDlEquiv = scrMicromolPerL * 0.0113
    val genderFactor = if (isFemale) 0.9 else 1.0
    val bsaFactor = if (weightKg != null && weightKg > 0.0 && heightCm != null && heightCm > 0.0) {
        (0.007184 * weightKg.pow(0.425) * heightCm.pow(0.725)) / 1.73
    } else {
        1.0
    }
    val numerator = (98.0 - 0.8 * (ageYears - 20.0)) * genderFactor * bsaFactor
    return (numerator / scrMgDlEquiv).coerceAtLeast(1.0)
}

fun calculateRenalFunctionValue(
    mode: RenalCalcMode,
    scrMicromolPerL: Double,
    ageYears: Double,
    weightKg: Double?,
    heightCm: Double?,
    isFemale: Boolean
): Double? = when (mode) {
    RenalCalcMode.CKD -> calculateCkdEpi2021(
        scrMicromolPerL = scrMicromolPerL,
        ageYears = ageYears,
        isFemale = isFemale
    )
    RenalCalcMode.AKI -> calculateJelliffeAki(
        scrMicromolPerL = scrMicromolPerL,
        ageYears = ageYears,
        weightKg = weightKg,
        heightCm = heightCm,
        isFemale = isFemale
    )
}

fun getCkdStageLabel(gfr: Double): String = when {
    gfr >= 90.0 -> "ХБП С1"
    gfr >= 60.0 -> "ХБП С2"
    gfr >= 45.0 -> "ХБП С3а"
    gfr >= 30.0 -> "ХБП С3б"
    gfr >= 15.0 -> "ХБП С4"
    else -> "ХБП С5"
}

data class CkdStatusSummary(
    val headline: String,
    val caveatNote: String
)

fun getCkdStatusSummary(gfr: Double): CkdStatusSummary {
    val stage = getCkdStageLabel(gfr)
    return if (gfr >= 60.0) {
        CkdStatusSummary(
            headline = "Диапазон $stage (рСКФ ≥ 60): ХБП только при маркерах повреждения почек ≥ 3 мес",
            caveatNote = "При длительности изменений < 3 мес оценивают ОПП/ОПЗ; нормальный креатинин не исключает снижения СКФ. Нагрузочная доза АМП не снижается."
        )
    } else {
        CkdStatusSummary(
            headline = "Стадия ХБП: $stage (при персистировании ≥ 3 мес)",
            caveatNote = "При остром изменении креатинина (< 3 мес) ориентируются на ОПП; нормальный креатинин не исключает ХБП у пожилых/женщин. Нагрузочная доза АМП не снижается."
        )
    }
}

data class AkiEvaluationResult(
    val stageTitle: String,
    val description: String,
    val warningText: String?,
    val isCriticalRed: Boolean
)

fun evaluateAkiStage(
    currentScr: Double?,
    baselineScr: Double?,
    crClValue: Double? = null
): AkiEvaluationResult? {
    if (currentScr == null || currentScr <= 0.0) return null
    val crClPart = crClValue?.let { "рКК = ${formatDoseNumber(it)} мл/мин" } ?: "рКК не рассчитан"

    if (currentScr >= 353.6) {
        return AkiEvaluationResult(
            stageTitle = "ОПП 3 стадия",
            description = "$crClPart — ОПП 3 стадия",
            warningText = "ВНИМАНИЕ!!! Возможно проведение ПЗТ!!!",
            isCriticalRed = true
        )
    }

    if (baselineScr != null && baselineScr > 0.0) {
        val ratio = currentScr / baselineScr
        val diff = currentScr - baselineScr
        return when {
            ratio >= 3.0 -> AkiEvaluationResult(
                stageTitle = "ОПП 3 стадия",
                description = "$crClPart — ОПП 3 стадия",
                warningText = "ВНИМАНИЕ!!! Возможно проведение ПЗТ!!!",
                isCriticalRed = true
            )
            ratio >= 2.0 -> AkiEvaluationResult(
                stageTitle = "ОПП 2 стадия",
                description = "$crClPart — ОПП 2 стадия",
                warningText = "ВНИМАНИЕ ПОВРЕЖДЕНИЕ ПОЧЕК",
                isCriticalRed = true
            )
            ratio >= 1.5 || diff > 26.5 -> AkiEvaluationResult(
                stageTitle = "ОПП 1 стадия",
                description = "$crClPart — ОПП 1 стадия",
                warningText = "ВНИМАНИЕ ПОВРЕЖДЕНИЕ ПОЧЕК",
                isCriticalRed = true
            )
            else -> AkiEvaluationResult(
                stageTitle = "Критерии ОПП не достигнуты",
                description = "$crClPart — критерии ОПП не достигнуты",
                warningText = null,
                isCriticalRed = false
            )
        }
    }

    return AkiEvaluationResult(
        stageTitle = "Укажите исходный креатинин",
        description = "$crClPart — укажите исходный креатинин для стадии ОПП 1–2",
        warningText = null,
        isCriticalRed = false
    )
}

private enum class RenalRuleKind { RANGE, LE, LT, GE, GT }

private data class ParsedRenalRule(
    val kind: RenalRuleKind,
    val low: Double,
    val high: Double,
    val text: String,
    val isTbOnly: Boolean
)

private fun extractRenalRuleDisplayText(segment: String): String {
    val cleaned = segment
        .replace(Regex("""^(?:Взрослые|далее)\s*:\s*""", RegexOption.IGNORE_CASE), "")
        .trim()
    val leadingThreshold = Regex(
        """^(?:при\s+)?(?:КК|СКФ|ХБП)(?:\s*/\s*(?:КК|СКФ))?\s*(?:(?:≤|<=|<|≥|>=|>)\s*)?\d+(?:\.\d+)?(?:[–-]\d+(?:\.\d+)?)?\s*(?:мл/мин(?:/1\.73\s*м²?)?)?\s*(?::|[—–-])\s*""",
        RegexOption.IGNORE_CASE
    )
    return if (leadingThreshold.containsMatchIn(cleaned)) {
        leadingThreshold.replaceFirst(cleaned, "").trim()
    } else {
        cleaned
    }
}

private fun parseAdultRenalRules(renalText: String): List<ParsedRenalRule> {
    if (renalText.isBlank()) return emptyList()
    // Заменяем только десятичную запятую (между цифрами), чтобы не ломать запятые в предложениях
    val normalized = renalText.replace(Regex("""(\d),(\d)"""), "$1.$2")
    val segments = normalized
        .split(';', '\n')
        .flatMap { part -> part.split("•") }
        .flatMap { part -> part.split(Regex(""",\s*(?=при\s+(?:КК|СКФ|ХБП))""", RegexOption.IGNORE_CASE)) }
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    val prefix = """(?:КК|СКФ|ХБП)(?:\s*/\s*(?:КК|СКФ))?"""
    val ltRangeRegex = Regex("""$prefix\s*(?:≤|<=|<)\s*(\d+(?:\.\d+)?)[–-](\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE)
    val rangeRegex = Regex("""$prefix\s*(\d+(?:\.\d+)?)\s*[–-]\s*(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE)
    val leRegex = Regex("""$prefix\s*(?:≤|<=)\s*(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE)
    val ltRegex = Regex("""$prefix\s*<\s*(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE)
    val geRegex = Regex("""$prefix\s*(?:≥|>=)\s*(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE)
    val gtRegex = Regex("""$prefix\s*>\s*(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE)

    val rules = mutableListOf<ParsedRenalRule>()
    for (rawSeg in segments) {
        // Отсекаем встроенные педиатрические блоки (например, «Дети (< 40 кг): ...») при взрослом расчёте
        val adultSeg = rawSeg.replace(Regex("""\.?\s*Дети\b.*$""", RegexOption.IGNORE_CASE), "").trim()
        if (adultSeg.isEmpty()) continue
        val isTbOnly = adultSeg.contains("при ТБ", ignoreCase = true) && !adultSeg.startsWith("КК < 10", ignoreCase = true)
        // Не даём скобочному примечанию про ТБ перебивать основной порог сегмента (например, у меропенема)
        val segForMatch = adultSeg.replace(Regex("""\([^)]*ТБ[^)]*\)""", RegexOption.IGNORE_CASE), "").trim()
        val display = extractRenalRuleDisplayText(adultSeg)

        val mLtRange = ltRangeRegex.find(segForMatch)
        if (mLtRange != null) {
            val low = mLtRange.groupValues[1].toDoubleOrNull()
            val high = mLtRange.groupValues[2].toDoubleOrNull()
            if (low != null && high != null && low < high) {
                rules.add(ParsedRenalRule(RenalRuleKind.LT, Double.NEGATIVE_INFINITY, high, display, isTbOnly))
                continue
            }
        }

        val mRange = rangeRegex.find(segForMatch)
        if (mRange != null) {
            val low = mRange.groupValues[1].toDoubleOrNull()
            val high = mRange.groupValues[2].toDoubleOrNull()
            if (low != null && high != null && low <= high) {
                rules.add(ParsedRenalRule(RenalRuleKind.RANGE, low, high, display, isTbOnly))
                continue
            }
        }

        val mLe = leRegex.find(segForMatch)
        if (mLe != null) {
            val bound = mLe.groupValues[1].toDoubleOrNull()
            if (bound != null) {
                rules.add(ParsedRenalRule(RenalRuleKind.LE, Double.NEGATIVE_INFINITY, bound, display, isTbOnly))
                continue
            }
        }

        val mLt = ltRegex.find(segForMatch)
        if (mLt != null) {
            val bound = mLt.groupValues[1].toDoubleOrNull()
            if (bound != null) {
                rules.add(ParsedRenalRule(RenalRuleKind.LT, Double.NEGATIVE_INFINITY, bound, display, isTbOnly))
                continue
            }
        }

        val mGe = geRegex.find(segForMatch)
        if (mGe != null) {
            val bound = mGe.groupValues[1].toDoubleOrNull()
            if (bound != null) {
                rules.add(ParsedRenalRule(RenalRuleKind.GE, bound, Double.POSITIVE_INFINITY, display, isTbOnly))
                continue
            }
        }

        val mGt = gtRegex.find(segForMatch)
        if (mGt != null) {
            val bound = mGt.groupValues[1].toDoubleOrNull()
            if (bound != null) {
                rules.add(ParsedRenalRule(RenalRuleKind.GT, bound, Double.POSITIVE_INFINITY, display, isTbOnly))
                continue
            }
        }
    }
    return rules
}

internal fun extractMatchedRenalRegimen(renalText: String, gfr: Double): String? {
    val allRules = parseAdultRenalRules(renalText)
    val rules = allRules.filter { !it.isTbOnly }
    if (rules.isEmpty()) return null

    // 1. Точное попадание в диапазон (при перекрытии выбираем наиболее узкий)
    val rangeMatch = rules
        .filter { it.kind == RenalRuleKind.RANGE && gfr >= it.low && gfr <= it.high }
        .minByOrNull { it.high - it.low }
    if (rangeMatch != null) return rangeMatch.text

    // 2. Попадание под порог < / ≤ (выбираем самый строгий — с наименьшей верхней границей)
    val upperMatch = rules
        .filter {
            (it.kind == RenalRuleKind.LE && gfr <= it.high) ||
                    (it.kind == RenalRuleKind.LT && gfr < it.high)
        }
        .minByOrNull { it.high }
    if (upperMatch != null) return upperMatch.text

    // 3. Попадание под порог > / ≥ (выбираем самый строгий — с наибольшей нижней границей)
    val lowerMatch = rules
        .filter {
            (it.kind == RenalRuleKind.GE && gfr >= it.low) ||
                    (it.kind == RenalRuleKind.GT && gfr > it.low)
        }
        .maxByOrNull { it.low }
    if (lowerMatch != null) return lowerMatch.text

    // 4. Зазор между целочисленными интервалами (например, 15.5 между 6–15 и 16–30 или 20.0 между < 20 и 21–60):
    // в целях безопасности выбираем более строгий (нижний) смежный интервал в пределах 1.0 мл/мин
    val hasHigherRule = rules.any {
        (it.kind == RenalRuleKind.RANGE && gfr < it.low) ||
                ((it.kind == RenalRuleKind.GE || it.kind == RenalRuleKind.GT) && gfr < it.low)
    }
    if (hasHigherRule) {
        val adjacentLower = rules
            .filter {
                (it.kind == RenalRuleKind.RANGE || it.kind == RenalRuleKind.LT || it.kind == RenalRuleKind.LE) &&
                        gfr >= it.high && (gfr - it.high) <= 1.0
            }
            .maxByOrNull { it.high }
        if (adjacentLower != null) return adjacentLower.text
    }

    return null
}

private fun isAboveAllRenalAdjustmentThresholds(renalText: String, gfr: Double): Boolean {
    val rules = parseAdultRenalRules(renalText).filter { !it.isTbOnly }
    if (rules.isEmpty()) return false
    val upperBoundedRules = rules.filter {
        it.kind == RenalRuleKind.RANGE || it.kind == RenalRuleKind.LT || it.kind == RenalRuleKind.LE
    }
    if (upperBoundedRules.isEmpty()) return false
    val maxThreshold = upperBoundedRules.maxOf { it.high }
    return gfr > maxThreshold
}

internal fun multiplyMgPerKg(text: String, weightKg: Double): String {
    // 1. Комбинированные диапазоны вида «20/5–40/10 мг/кг/сут»
    val comboRangeRegex = Regex("""(\d+(?:[.,]\d+)?)/(\d+(?:[.,]\d+)?)\s*[–—-]\s*(\d+(?:[.,]\d+)?)/(\d+(?:[.,]\d+)?)\s*мг/кг(/сут)?""")
    var result = comboRangeRegex.replace(text) { match ->
        val a1 = match.groupValues[1].replace(',', '.').toDoubleOrNull()
        val a2 = match.groupValues[2].replace(',', '.').toDoubleOrNull()
        val b1 = match.groupValues[3].replace(',', '.').toDoubleOrNull()
        val b2 = match.groupValues[4].replace(',', '.').toDoubleOrNull()
        val perDay = if (match.groupValues[5].isNotEmpty()) "/сут" else ""
        if (a1 != null && a2 != null && b1 != null && b2 != null) {
            "${(a1 * weightKg).roundToInt()}/${(a2 * weightKg).roundToInt()}–${(b1 * weightKg).roundToInt()}/${(b2 * weightKg).roundToInt()} мг$perDay"
        } else {
            match.value
        }
    }

    // 2. Одиночные комбинированные дозы вида «15/3,75 мг/кг(/сут)?»
    val comboSingleRegex = Regex("""(\d+(?:[.,]\d+)?)/(\d+(?:[.,]\d+)?)\s*мг/кг(/сут)?""")
    result = comboSingleRegex.replace(result) { match ->
        val a1 = match.groupValues[1].replace(',', '.').toDoubleOrNull()
        val a2 = match.groupValues[2].replace(',', '.').toDoubleOrNull()
        val perDay = if (match.groupValues[3].isNotEmpty()) "/сут" else ""
        if (a1 != null && a2 != null) {
            "${(a1 * weightKg).roundToInt()}/${(a2 * weightKg).roundToInt()} мг$perDay"
        } else {
            match.value
        }
    }

    // 3. Обычные дозы и диапазоны «50–100 мг/кг/сут» или «15 мг/кг» (с сохранением «/сут»)
    val mgPerKgRegex = Regex("""(\d+(?:[.,]\d+)?)\s*(?:[–—-]\s*(\d+(?:[.,]\d+)?)\s*)?мг/кг(/сут)?""")
    return mgPerKgRegex.replace(result) { match ->
        val first = match.groupValues[1].replace(',', '.').toDoubleOrNull()
        val second = match.groupValues[2].takeIf { it.isNotEmpty() }?.replace(',', '.')?.toDoubleOrNull()
        val perDay = if (match.groupValues[3].isNotEmpty()) "/сут" else ""
        if (first != null && second != null) {
            val a = (first * weightKg).roundToInt()
            val b = (second * weightKg).roundToInt()
            "$a–$b мг$perDay"
        } else if (first != null) {
            val v = (first * weightKg).roundToInt()
            "$v мг$perDay"
        } else {
            match.value
        }
    }
}

private fun ageUnitToYears(value: Double, unit: String): Double =
    if (unit.lowercase().startsWith("мес")) value / 12.0 else value

internal fun pickPediatricClauseForAge(pediatricText: String, ageYears: Double?): String {
    if (pediatricText.isBlank()) return ""
    val cleanLines = pediatricText
        .split('\n', ';')
        .flatMap { it.split("•") }
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    if (cleanLines.isEmpty()) return pediatricText.trim()
    if (ageYears == null) return cleanLines.first()

    val ageBandRegex = Regex("""(\d+(?:[.,]\d+)?)\s*(лет|года|год|мес)?\s*[–—-]\s*(\d+(?:[.,]\d+)?)\s*(лет|года|год|мес)""", RegexOption.IGNORE_CASE)
    val ltAgeRegex = Regex("""<\s*(\d+(?:[.,]\d+)?)\s*(лет|года|год|мес)""", RegexOption.IGNORE_CASE)
    val leAgeRegex = Regex("""(?:≤|<=)\s*(\d+(?:[.,]\d+)?)\s*(лет|года|год|мес)""", RegexOption.IGNORE_CASE)
    val geAgeRegex = Regex("""(?:≥|>=)\s*(\d+(?:[.,]\d+)?)\s*(лет|года|год|мес)""", RegexOption.IGNORE_CASE)
    val gtAgeRegex = Regex(""">\s*(\d+(?:[.,]\d+)?)\s*(лет|года|год|мес)""", RegexOption.IGNORE_CASE)

    fun extractClauseText(line: String): String {
        val lastColon = line.lastIndexOf(':')
        return if (lastColon in 0 until line.lastIndex) {
            line.substring(lastColon + 1).trim()
        } else {
            line.trim()
        }
    }

    for (line in cleanLines) {
        val mBand = ageBandRegex.find(line)
        if (mBand != null) {
            val v1 = mBand.groupValues[1].replace(',', '.').toDoubleOrNull()
            val u1 = mBand.groupValues[2].ifBlank { mBand.groupValues[4] }
            val v2 = mBand.groupValues[3].replace(',', '.').toDoubleOrNull()
            val u2 = mBand.groupValues[4]
            if (v1 != null && v2 != null) {
                val minY = ageUnitToYears(v1, u1)
                val maxY = ageUnitToYears(v2, u2)
                if (ageYears >= minY && ageYears <= maxY) {
                    return extractClauseText(line)
                }
            }
        }
    }

    for (line in cleanLines) {
        val mLt = ltAgeRegex.find(line)
        if (mLt != null) {
            val v = mLt.groupValues[1].replace(',', '.').toDoubleOrNull()
            if (v != null && ageYears < ageUnitToYears(v, mLt.groupValues[2])) {
                return extractClauseText(line)
            }
        }
        val mLe = leAgeRegex.find(line)
        if (mLe != null) {
            val v = mLe.groupValues[1].replace(',', '.').toDoubleOrNull()
            if (v != null && ageYears <= ageUnitToYears(v, mLe.groupValues[2])) {
                return extractClauseText(line)
            }
        }
        val mGe = geAgeRegex.find(line)
        if (mGe != null) {
            val v = mGe.groupValues[1].replace(',', '.').toDoubleOrNull()
            if (v != null && ageYears >= ageUnitToYears(v, mGe.groupValues[2])) {
                return extractClauseText(line)
            }
        }
        val mGt = gtAgeRegex.find(line)
        if (mGt != null) {
            val v = mGt.groupValues[1].replace(',', '.').toDoubleOrNull()
            if (v != null && ageYears > ageUnitToYears(v, mGt.groupValues[2])) {
                return extractClauseText(line)
            }
        }
    }

    return extractClauseText(cleanLines.first())
}

private fun resolveConcreteDoseText(
    drug: DrugCalculatorEntry,
    rawRegimen: String,
    isChild: Boolean,
    weightKg: Double?
): String {
    val standardSingleMg = when (drug.id) {
        "meropenem" -> 1000.0
        "cefazolin" -> if ((weightKg ?: 75.0) >= 120.0) 3000.0 else 2000.0
        "cefuroxime" -> 1500.0
        "ceftazidime" -> 2000.0
        "cefepime" -> 2000.0
        "ceftriaxone" -> 2000.0
        "cefotaxime" -> 2000.0
        "piperacillin_tazobactam" -> 4500.0
        "amoxicillin_clavulanate" -> 1200.0
        "vancomycin" -> ((weightKg ?: 75.0) * 15.0).coerceAtMost(if (isChild) 1500.0 else 2000.0)
        else -> null
    }

    var result = rawRegimen
    if (standardSingleMg != null) {
        result = result
            .replace("1/2 дозы", formatGramOrMg(standardSingleMg * 0.5))
            .replace("1 стандартная доза", formatGramOrMg(standardSingleMg))
            .replace("стандартная доза", formatGramOrMg(standardSingleMg))
    }

    if (weightKg != null) {
        result = multiplyMgPerKg(result, weightKg)
    }

    return expandMedicalAbbreviations(result)
}

fun buildChildDoseLine(
    drug: DrugCalculatorEntry,
    weightKg: Double?,
    ageYears: Double?
): String {
    val matchedClause = pickPediatricClauseForAge(drug.pediatricDosing, ageYears)
    val computed = if (weightKg != null) {
        multiplyMgPerKg(matchedClause, weightKg)
    } else {
        matchedClause
    }
    return expandMedicalAbbreviations(computed).trim().trimEnd('.').let { "$it." }
}

fun buildExactCalculatedDoseLine(
    drug: DrugCalculatorEntry,
    isChild: Boolean,
    weightKg: Double?,
    ageYears: Double?,
    gfrValue: Double?,
    hasRenalInput: Boolean,
    renalMode: RenalCalcMode
): String {
    if (isChild) {
        val baseLine = buildChildDoseLine(drug = drug, weightKg = weightKg, ageYears = ageYears)
        if (hasRenalInput && gfrValue != null) {
            val gfrStr = formatDoseNumber(gfrValue)
            val matched = extractMatchedRenalRegimen(drug.renalAdjustment, gfrValue)
            if (matched != null) {
                val concrete = expandMedicalAbbreviations(matched.trimEnd('.'))
                return "$baseLine\n\nС учётом детского рСКФ (Шварц) = $gfrStr мл/мин/1.73 м²: требуется коррекция режима — $concrete."
            }
            val noAdj = drug.renalAdjustment.contains("не требуется", ignoreCase = true) ||
                    drug.renalAdjustment.contains("не требует", ignoreCase = true)
            if (noAdj) {
                return "$baseLine\n\nДетский рСКФ (Шварц) = $gfrStr мл/мин/1.73 м²: коррекция дозы не требуется."
            }
            if (isAboveAllRenalAdjustmentThresholds(drug.renalAdjustment, gfrValue)) {
                return "$baseLine\n\nДетский рСКФ (Шварц) = $gfrStr мл/мин/1.73 м² (выше порога коррекции): стандартная детская доза."
            }
            if (gfrValue < 60.0 && drug.renalAdjustment.isNotBlank()) {
                val renalNote = expandMedicalAbbreviations(
                    drug.renalAdjustment.replace("•", "").replace('\n', ' ').replace(Regex("""\s+"""), " ").trim()
                ).trimEnd('.')
                return "$baseLine\n\nВнимание: детский рСКФ (Шварц) = $gfrStr мл/мин/1.73 м² — требуется коррекция/контроль: $renalNote."
            }
            return "$baseLine\n\nДетский рСКФ (Шварц) = $gfrStr мл/мин/1.73 м²."
        }
        return baseLine
    }

    val w = weightKg ?: 75.0
    val crClStr = gfrValue?.let { formatDoseNumber(it) }
    val metricName = if (renalMode == RenalCalcMode.AKI) "рКК (Джеллифф)" else "рСКФ (CKD-EPI 2021)"

    val defaultRegimen = when (drug.id) {
        "vancomycin" -> {
            val singleDose = (w * 15.0).roundToInt().coerceAtMost(2000)
            "$singleDose мг внутривенно каждые 8–12 часов"
        }
        "amikacin" -> {
            val dailyDose = (w * 15.0).roundToInt().coerceAtMost(1500)
            "$dailyDose мг в сутки внутривенно или внутримышечно 1 раз в сутки"
        }
        "gentamicin" -> {
            val minD = (w * 3.0).roundToInt()
            val maxD = (w * 5.0).roundToInt()
            "$minD–$maxD мг в сутки внутривенно или внутримышечно в 1–3 введения"
        }
        "daptomycin" -> {
            val minD = (w * 4.0).roundToInt()
            val maxD = (w * 6.0).roundToInt()
            "$minD–$maxD мг внутривенно 1 раз в сутки"
        }
        "voriconazole" -> {
            val load = (w * 6.0).roundToInt()
            val maint = (w * 4.0).roundToInt()
            "нагрузка $load мг внутривенно каждые 12 часов в 1-е сутки, далее $maint мг внутривенно каждые 12 часов"
        }
        "fluconazole" -> {
            val load = (w * 12.0).roundToInt().coerceAtMost(800)
            val maint = (w * 6.0).roundToInt().coerceAtMost(400)
            "нагрузка $load мг в 1-й день, далее $maint мг 1 раз в сутки"
        }
        else -> {
            val raw = drug.adultStandardDose.lineSequence().firstOrNull().orEmpty().trim()
            resolveConcreteDoseText(drug, raw, isChild = false, weightKg = weightKg)
        }
    }

    if (hasRenalInput && gfrValue != null) {
        val matched = extractMatchedRenalRegimen(drug.renalAdjustment, gfrValue)
        if (matched != null) {
            val concrete = resolveConcreteDoseText(drug, matched, isChild = false, weightKg = weightKg).trimEnd('.')
            val isWarningClause = concrete.startsWith("ПРОТИВОПОКАЗАН", ignoreCase = true) ||
                    concrete.startsWith("не рекоменду", ignoreCase = true) ||
                    concrete.startsWith("При КК", ignoreCase = true) ||
                    concrete.startsWith("С осторожностью", ignoreCase = true)
            return if (isWarningClause) {
                "Учитывая $metricName = $crClStr мл/мин: $concrete."
            } else {
                "Учитывая $metricName = $crClStr мл/мин, введение $concrete."
            }
        }
        val noAdj = drug.renalAdjustment.contains("не требуется", ignoreCase = true) ||
                drug.renalAdjustment.contains("не требует", ignoreCase = true)
        if (noAdj) {
            return "Учитывая $metricName = $crClStr мл/мин (коррекция не требуется), введение $defaultRegimen."
        }
        if (isAboveAllRenalAdjustmentThresholds(drug.renalAdjustment, gfrValue)) {
            return "Учитывая $metricName = $crClStr мл/мин (выше порога коррекции), введение $defaultRegimen."
        }
        if (gfrValue < 60.0 && drug.renalAdjustment.isNotBlank()) {
            val renalNote = expandMedicalAbbreviations(
                drug.renalAdjustment.replace("•", "").replace('\n', ' ').replace(Regex("""\s+"""), " ").trim()
            ).trimEnd('.')
            return "Учитывая $metricName = $crClStr мл/мин, требуется коррекция/контроль: $renalNote."
        }
    }

    return "Введение (вес ${formatDoseNumber(w)} кг): $defaultRegimen."
}
