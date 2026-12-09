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
        .replace(Regex("""\bсут\b"""), "сутки")
        .replace(Regex("""\bнед\b"""), "недель")
        .replace(Regex("""\bмес\b"""), "месяцев")
        .replace(Regex("""\bмакс\.?"""), "максимум")
        .replace(Regex("""\bвзр\.?"""), "взрослые")
        .replace(Regex("""\bч\b"""), "часов")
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

// Расчётный клиренс креатинина (рКК в мл/мин) по Кокрофту–Голту (с учётом веса, возраста, пола и опционально BSA по росту и весу)
fun calculateCockcroftGaultCrCl(
    scrMicromolPerL: Double,
    ageYears: Double,
    weightKg: Double?,
    heightCm: Double?,
    isFemale: Boolean
): Double? {
    if (scrMicromolPerL <= 0.0 || ageYears <= 0.0 || weightKg == null || weightKg <= 0.0) return null
    val sexFactor = if (isFemale) 0.85 else 1.0
    val crCl = ((140.0 - ageYears) * weightKg * sexFactor) / (0.814 * scrMicromolPerL)
    if (crCl <= 0.0) return null
    val bsaAdjusted = if (heightCm != null && heightCm > 0.0) {
        val bsa = 0.007184 * weightKg.pow(0.425) * heightCm.pow(0.725)
        crCl * (bsa / 1.73)
    } else {
        crCl
    }
    return bsaAdjusted.coerceAtLeast(1.0)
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

data class AkiEvaluationResult(
    val stageTitle: String,
    val description: String,
    val warningText: String?,
    val isCriticalRed: Boolean
)

fun evaluateAkiStage(currentScr: Double?, baselineScr: Double?): AkiEvaluationResult? {
    if (currentScr == null || currentScr <= 0.0) return null

    if (currentScr >= 353.6) {
        return AkiEvaluationResult(
            stageTitle = "ОПП 3 стадия",
            description = "Креатинин крови ≥ 353,6 мкмоль/л (критерий тяжёлого острого повреждения почек).",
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
                description = "Рост креатинина в ${formatDoseNumber(ratio)} раза от исходного (+${formatDoseNumber(diff)} мкмоль/л).",
                warningText = "ВНИМАНИЕ!!! Возможно проведение ПЗТ!!!",
                isCriticalRed = true
            )
            ratio >= 2.0 -> AkiEvaluationResult(
                stageTitle = "ОПП 2 стадия",
                description = "Рост креатинина в ${formatDoseNumber(ratio)} раза от исходного (+${formatDoseNumber(diff)} мкмоль/л).",
                warningText = "ВНИМАНИЕ ПОВРЕЖДЕНИЕ ПОЧЕК",
                isCriticalRed = true
            )
            ratio >= 1.5 || diff > 26.5 -> AkiEvaluationResult(
                stageTitle = "ОПП 1 стадия",
                description = "Рост креатинина в ${formatDoseNumber(ratio)} раза от исходного (+${formatDoseNumber(diff)} мкмоль/л).",
                warningText = "ВНИМАНИЕ ПОВРЕЖДЕНИЕ ПОЧЕК",
                isCriticalRed = true
            )
            else -> AkiEvaluationResult(
                stageTitle = "Критерии ОПП не достигнуты",
                description = "Прирост креатинина: +${formatDoseNumber(diff)} мкмоль/л (в ${formatDoseNumber(ratio)} раза от исходного).",
                warningText = null,
                isCriticalRed = false
            )
        }
    }

    return AkiEvaluationResult(
        stageTitle = "Укажите исходный креатинин",
        description = "Для определения стадии ОПП 1–2 введите исходный уровень креатинина.",
        warningText = null,
        isCriticalRed = false
    )
}

private fun extractMatchedRenalRegimen(renalText: String, gfr: Double): String? {
    if (renalText.isBlank()) return null
    val normalized = renalText.replace(',', '.')
    val segments = normalized
        .split(';', '\n')
        .flatMap { part -> part.split("•") }
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    val rangeRegex = Regex("""(?:КК|СКФ|ХБП)?\s*(\d+(?:\.\d+)?)\s*[–—-]\s*(\d+(?:\.\d+)?)""")
    val leRegex = Regex("""(?:КК|СКФ|ХБП)?\s*(?:≤|<=)\s*(\d+(?:\.\d+)?)""")
    val ltRegex = Regex("""(?:КК|СКФ|ХБП)?\s*<\s*(\d+(?:\.\d+)?)""")
    val geRegex = Regex("""(?:КК|СКФ|ХБП)?\s*(?:≥|>=)\s*(\d+(?:\.\d+)?)""")
    val gtRegex = Regex("""(?:КК|СКФ|ХБП)?\s*>\s*(\d+(?:\.\d+)?)""")

    for (seg in segments) {
        val mRange = rangeRegex.find(seg)
        if (mRange != null) {
            val low = mRange.groupValues[1].toDoubleOrNull()
            val high = mRange.groupValues[2].toDoubleOrNull()
            if (low != null && high != null && gfr >= low && gfr <= high) {
                return seg.substringAfter(':', seg).trim()
            }
        }
    }

    for (seg in segments) {
        val mLe = leRegex.find(seg)
        if (mLe != null) {
            val bound = mLe.groupValues[1].toDoubleOrNull()
            if (bound != null && gfr <= bound) {
                return seg.substringAfter(':', seg).trim()
            }
        }
        val mLt = ltRegex.find(seg)
        if (mLt != null) {
            val bound = mLt.groupValues[1].toDoubleOrNull()
            if (bound != null && gfr < bound) {
                return seg.substringAfter(':', seg).trim()
            }
        }
    }

    for (seg in segments) {
        val mGe = geRegex.find(seg)
        if (mGe != null) {
            val bound = mGe.groupValues[1].toDoubleOrNull()
            if (bound != null && gfr >= bound) {
                return seg.substringAfter(':', seg).trim()
            }
        }
        val mGt = gtRegex.find(seg)
        if (mGt != null) {
            val bound = mGt.groupValues[1].toDoubleOrNull()
            if (bound != null && gfr > bound) {
                return seg.substringAfter(':', seg).trim()
            }
        }
    }

    return null
}

private fun multiplyMgPerKg(text: String, weightKg: Double): String {
    val mgPerKgRegex = Regex("""(\d+(?:[.,]\d+)?)\s*(?:[–—-]\s*(\d+(?:[.,]\d+)?)\s*)?мг/кг(?:/сут)?""")
    return mgPerKgRegex.replace(text) { match ->
        val first = match.groupValues[1].replace(',', '.').toDoubleOrNull()
        val second = match.groupValues[2].takeIf { it.isNotEmpty() }?.replace(',', '.')?.toDoubleOrNull()
        if (first != null && second != null) {
            val a = (first * weightKg).roundToInt()
            val b = (second * weightKg).roundToInt()
            "$a–$b мг"
        } else if (first != null) {
            val v = (first * weightKg).roundToInt()
            "$v мг"
        } else {
            match.value
        }
    }
}

private fun pickPediatricClauseForAge(pediatricText: String, ageYears: Double?): String {
    if (pediatricText.isBlank()) return ""
    val cleanLines = pediatricText
        .split('\n', ';')
        .flatMap { it.split("•") }
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    if (cleanLines.isEmpty()) return pediatricText.trim()
    if (ageYears == null) return cleanLines.first()

    val ageBandRegex = Regex("""(\d+(?:[.,]\d+)?)\s*(?:лет|года|год|мес)\s*[–—-]\s*(\d+(?:[.,]\d+)?)\s*(?:лет|года|год)""")
    val ltYearsRegex = Regex("""<\s*(\d+(?:[.,]\d+)?)\s*(?:лет|года|год)""")
    val geYearsRegex = Regex("""(?:≥|>=)\s*(\d+(?:[.,]\d+)?)\s*(?:лет|года|год)""")
    val gtYearsRegex = Regex(""">\s*(\d+(?:[.,]\d+)?)\s*(?:лет|года|год)""")

    for (line in cleanLines) {
        val mBand = ageBandRegex.find(line)
        if (mBand != null) {
            val v1 = mBand.groupValues[1].replace(',', '.').toDoubleOrNull()
            val v2 = mBand.groupValues[2].replace(',', '.').toDoubleOrNull()
            val minY = if (line.contains("мес") && !line.startsWith("мес")) 0.0 else (v1 ?: 0.0)
            val maxY = v2 ?: 999.0
            if (ageYears >= minY && ageYears <= maxY) {
                return line.substringAfter(':', line).trim()
            }
        }
    }

    for (line in cleanLines) {
        val mLt = ltYearsRegex.find(line)
        if (mLt != null) {
            val bound = mLt.groupValues[1].replace(',', '.').toDoubleOrNull()
            if (bound != null && ageYears < bound) {
                return line.substringAfter(':', line).trim()
            }
        }
        val mGe = geYearsRegex.find(line)
        if (mGe != null) {
            val bound = mGe.groupValues[1].replace(',', '.').toDoubleOrNull()
            if (bound != null && ageYears >= bound) {
                return line.substringAfter(':', line).trim()
            }
        }
        val mGt = gtYearsRegex.find(line)
        if (mGt != null) {
            val bound = mGt.groupValues[1].replace(',', '.').toDoubleOrNull()
            if (bound != null && ageYears > bound) {
                return line.substringAfter(':', line).trim()
            }
        }
    }

    return cleanLines.first().substringAfter(':', cleanLines.first()).trim()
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
        return buildChildDoseLine(drug = drug, weightKg = weightKg, ageYears = ageYears)
    }

    val w = weightKg ?: 75.0
    val crClStr = gfrValue?.let { formatDoseNumber(it) }
    val metricName = if (renalMode == RenalCalcMode.AKI) "рКК (Джеллифф)" else "рСКФ (CKD-EPI 2021)"

    if (hasRenalInput && gfrValue != null) {
        val matched = extractMatchedRenalRegimen(drug.renalAdjustment, gfrValue)
        if (matched != null) {
            val concrete = resolveConcreteDoseText(drug, matched, isChild = false, weightKg = weightKg)
            return "Учитывая $metricName = $crClStr мл/мин, введение $concrete."
        }
        val noAdj = drug.renalAdjustment.contains("не требуется", ignoreCase = true) ||
                drug.renalAdjustment.contains("не требует", ignoreCase = true)
        if (noAdj) {
            val base = drug.adultStandardDose.lineSequence().firstOrNull().orEmpty().trim()
            val concreteBase = resolveConcreteDoseText(drug, base, isChild = false, weightKg = weightKg)
            return "Учитывая $metricName = $crClStr мл/мин (коррекция не требуется), введение $concreteBase."
        }
    }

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

    return "Введение (вес ${formatDoseNumber(w)} кг): $defaultRegimen."
}
