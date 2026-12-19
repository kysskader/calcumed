package by.med.vncalculator

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

// ============================================================================
// 1. ВН / ВКК и центральные коды ЛВН (Постановление № 1/1 и № 104)
// ============================================================================

data class VnCentralCodeEntry(
    val code: String,
    val icdCodes: List<String> = emptyList(),
    val shortTitle: String,
    val fullTitle: String,
    val docType: String,
    val conditions: String,
    val specialMarks: String,
    val legalRef: String
)

private fun normalizeIcdToken(raw: String): String {
    val sb = StringBuilder(raw.length)
    for (ch in raw.trim().uppercase()) {
        val mapped = when (ch) {
            'А' -> 'A'
            'В' -> 'B'
            'С' -> 'C'
            'Е' -> 'E'
            'Н' -> 'H'
            'К' -> 'K'
            'М' -> 'M'
            'О' -> 'O'
            'Р' -> 'P'
            'Т' -> 'T'
            'Х' -> 'X'
            else -> ch
        }
        sb.append(mapped)
    }
    return sb.toString()
}

private data class IcdInterval(val low: Int, val high: Int)

private fun parseIcdPoint(token: String): IcdInterval? {
    val clean = normalizeIcdToken(token)
    val match = Regex("^([A-Z])(\\d{1,2})(?:\\.(\\d))?$").matchEntire(clean) ?: return null
    val letterIdx = match.groupValues[1][0] - 'A'
    val digits = match.groupValues[2]
    val minorStr = match.groupValues[3]
    return when {
        digits.length == 1 -> {
            val d = digits.toInt()
            val start = letterIdx * 1000 + d * 100
            IcdInterval(start, start + 99)
        }
        minorStr.isEmpty() -> {
            val major = digits.toInt()
            val start = letterIdx * 1000 + major * 10
            IcdInterval(start, start + 9)
        }
        else -> {
            val major = digits.toInt()
            val minor = minorStr.toInt()
            val exact = letterIdx * 1000 + major * 10 + minor
            IcdInterval(exact, exact)
        }
    }
}

private fun parseIcdRange(entry: String): IcdInterval? {
    val parts = entry.split('–', '—', '-').map { it.trim() }.filter { it.isNotEmpty() }
    return when (parts.size) {
        1 -> parseIcdPoint(parts[0])
        2 -> {
            val a = parseIcdPoint(parts[0]) ?: return null
            val b = parseIcdPoint(parts[1]) ?: return null
            IcdInterval(minOf(a.low, b.low), maxOf(a.high, b.high))
        }
        else -> null
    }
}

fun matchesIcd10Query(icdCodes: List<String>, rawQuery: String): Boolean {
    if (icdCodes.isEmpty()) return false
    val q = normalizeIcdToken(rawQuery)
    if (q.isBlank()) return false
    if (icdCodes.any { normalizeIcdToken(it).contains(q) }) return true
    val qInterval = parseIcdPoint(q) ?: return false
    return icdCodes.any { entry ->
        val range = parseIcdRange(entry) ?: return@any false
        qInterval.low <= range.high && qInterval.high >= range.low
    }
}

data class VnWorkCapacityCode(
    val code: String,
    val meaning: String
)

data class VnRuleSection(
    val id: String,
    val category: String = "Общие правила",
    val title: String,
    val legalRef: String,
    val items: List<String>
)

data class VnRulesKnowledgeBase(
    val version: String,
    val sources: String,
    val centralCodes: List<VnCentralCodeEntry>,
    val workCapacityCodes: List<VnWorkCapacityCode>,
    val rulesSections: List<VnRuleSection>
)

// ============================================================================
// 2. Диспансеризация (Пост. № 173) и Онконастороженность (Приказ № 389)
// ============================================================================

data class Dispensary173PeriodicityRule(
    val id: String,
    val label: String,
    val frequency: String,
    val workdays: String
)

data class Dispensary173Exam(
    val id: String,
    val title: String,
    val minAge: Int,
    val maxAge: Int,
    val sex: String, // "all", "female", "male"
    val freq18to39: String,
    val freq40Plus: String,
    val note: String,
    val legalRef: String
)

data class Dispensary173Data(
    val title: String,
    val legalRef: String,
    val periodicityRules: List<Dispensary173PeriodicityRule>,
    val physicalAndRiskForm2u: List<String>,
    val notes: List<String>,
    val exams: List<Dispensary173Exam>
)

data class OncoScreeningProgram(
    val id: String,
    val title: String,
    val target: String,
    val workup: String,
    val routing: String,
    val legalRef: String
)

data class OncoRedFlagLocalization(
    val id: String,
    val localization: String,
    val redFlags: List<String>,
    val action: String,
    val legalRef: String
)

data class OncoProtocolNote(
    val id: String,
    val title: String,
    val legalRef: String,
    val items: List<String>
)

data class OncoDiagnosticMinimum(
    val id: String,
    val category: String,
    val localization: String,
    val icd10Codes: List<String>,
    val legalRef: String,
    val mandatoryExams: List<String>,
    val additionalExams: List<String>,
    val verificationAndRouting: String,
    val keyNotes: String
)

data class Onco389Data(
    val title: String,
    val legalRef: String,
    val deadlines: List<String>,
    val dispensaryScreeningPoints: List<String> = emptyList(),
    val screeningPrograms: List<OncoScreeningProgram>,
    val redFlagsLocalizations: List<OncoRedFlagLocalization>,
    val diagnosticMinimums: List<OncoDiagnosticMinimum> = emptyList(),
    val protocolNotes: List<OncoProtocolNote> = emptyList()
)

data class Dispensary173AndOnco389Db(
    val version: String,
    val dispensary173: Dispensary173Data,
    val onco389: Onco389Data
)

data class MatchedDispensary173Exam(
    val exam: Dispensary173Exam,
    val applicableFrequency: String,
    val isAgeSexScreening: Boolean
)

data class Dispensary173PlanResult(
    val periodicityLabel: String,
    val frequency: String,
    val workdays: String,
    val exams: List<MatchedDispensary173Exam>
)

fun buildDispensary173Plan(
    data: Dispensary173Data,
    ageYears: Int,
    isFemale: Boolean
): Dispensary173PlanResult {
    val isPensionOrPrePension = if (isFemale) ageYears >= 53 else ageYears >= 58
    val periodicity = when {
        ageYears < 40 -> data.periodicityRules.firstOrNull { it.id == "age_18_39" }
            ?: Dispensary173PeriodicityRule("age_18_39", "18–39 лет", "1 раз в 3 года", "1 рабочий день (п. 5.1)")
        isPensionOrPrePension -> data.periodicityRules.firstOrNull { it.id == "pension_and_5y_before" }
            ?: Dispensary173PeriodicityRule("pension_and_5y_before", "За 5 лет до пенсии и пенсионеры", "1 раз в год", "2 рабочих дня (п. 5.2)")
        else -> data.periodicityRules.firstOrNull { it.id == "age_40_pre_pension" }
            ?: Dispensary173PeriodicityRule("age_40_pre_pension", "40 лет и старше", "1 раз в год", "1 рабочий день (п. 5.1)")
    }

    val matchedExams = data.exams.mapNotNull { exam ->
        val sexOk = when (exam.sex) {
            "female" -> isFemale
            "male" -> !isFemale
            else -> true
        }
        val ageOk = ageYears in exam.minAge..exam.maxAge
        if (!sexOk || !ageOk) return@mapNotNull null
        val freq = if (ageYears < 40) exam.freq18to39.ifBlank { exam.freq40Plus } else exam.freq40Plus.ifBlank { exam.freq18to39 }
        val isSpecialScreening = exam.id in setOf("iop", "pap_21_29", "hpv_30_39", "hpv_40_60", "mammography", "psa")
        MatchedDispensary173Exam(
            exam = exam,
            applicableFrequency = freq,
            isAgeSexScreening = isSpecialScreening
        )
    }

    return Dispensary173PlanResult(
        periodicityLabel = periodicity.label,
        frequency = periodicity.frequency,
        workdays = periodicity.workdays,
        exams = matchedExams
    )
}

fun buildDispensary173ChecklistText(
    data: Dispensary173Data,
    plan: Dispensary173PlanResult,
    ageYears: Int,
    isFemale: Boolean
): String = buildString {
    val sexLabel = if (isFemale) "Женский" else "Мужской"
    appendLine("Чек-лист диспансеризации (Пост. МЗ РБ № 173)")
    appendLine("Пациент: $ageYears лет, пол: $sexLabel")
    appendLine("Группа: ${plan.periodicityLabel}")
    appendLine("Периодичность: ${plan.frequency} | Выделяется: ${plan.workdays}")
    appendLine()
    appendLine("Необходимые обследования и осмотры (${plan.exams.size}):")
    plan.exams.forEachIndexed { idx, matched ->
        append("${idx + 1}. ${matched.exam.title} — ${matched.applicableFrequency}")
        if (matched.exam.note.isNotBlank()) {
            append(" (${matched.exam.note})")
        }
        appendLine()
    }
    if (data.physicalAndRiskForm2u.isNotEmpty()) {
        appendLine()
        appendLine("Осмотр и оценка факторов риска (Форма 2/у-ДВ):")
        data.physicalAndRiskForm2u.forEach { item ->
            appendLine("• $item")
        }
    }
    if (data.notes.isNotEmpty()) {
        appendLine()
        appendLine("Рекомендации и примечания:")
        data.notes.forEach { note ->
            appendLine("• $note")
        }
    }
}.trim()

// ============================================================================
// 3. Антикоагулянты и ВТЭО (Пост. № 17, № 55, № 57)
// ============================================================================

data class VteDrugEntry(
    val id: String,
    val name: String,
    val group: String,
    val prophylactic: String,
    val therapeutic: String,
    val renalCutoffs: String,
    val minCrClAvoid: Int,
    val reduceCrCl: Int,
    val legalRef: String
)

data class PerioperativeAntithromboticEntry(
    val drug: String,
    val category: String,
    val lowRisk: String,
    val highRisk: String,
    val bridging: String,
    val neuraxial: String,
    val legalRef: String
)

data class VteAnticoagulantsDb(
    val version: String,
    val sources: String,
    val contraindicationsAkt17: List<String>,
    val duration17App4: List<String>,
    val switchingRules17: List<String>,
    val drugs: List<VteDrugEntry>,
    val perioperative: List<PerioperativeAntithromboticEntry>
)

data class VteDoseCalculationResult(
    val headline: String,
    val warning: String?,
    val isContraindicated: Boolean
)

fun calculateVteDrugDose(
    drug: VteDrugEntry,
    isTherapeutic: Boolean,
    weightKg: Double?,
    ageYears: Double?,
    crClMlMin: Double?
): VteDoseCalculationResult {
    val w = weightKg ?: 75.0
    val age = ageYears ?: 50.0
    val crCl = crClMlMin

    val contraindicated = crCl != null && drug.minCrClAvoid > 0 && crCl < drug.minCrClAvoid
    val caution = !contraindicated && crCl != null && drug.reduceCrCl > 0 && crCl < drug.reduceCrCl

    if (contraindicated) {
        return VteDoseCalculationResult(
            headline = "ПРОТИВОПОКАЗАН при рСКФ ${formatDoseNumber(crCl!!)} мл/мин (< ${drug.minCrClAvoid} мл/мин).",
            warning = "Рассмотрите НФГ (не требует коррекции по СКФ) или альтернативу согласно Постановлению № 17. ${drug.renalCutoffs}",
            isContraindicated = true
        )
    }

    val doseText = when (drug.id) {
        "enoxaparin" -> {
            if (!isTherapeutic) {
                when {
                    crCl != null && crCl < 30.0 -> "20 мг (2000 анти-Ха МЕ) подкожно 1 раз в сутки (снижение дозы при СКФ 15–29 мл/мин)"
                    w > 100.0 -> "40 мг подкожно 2 раза в сутки или 60 мг 1 раз в сутки (высокая масса тела > 100 кг)"
                    else -> "40 мг (4000 анти-Ха МЕ) подкожно 1 раз в сутки (при умеренном риске — 20 мг 1 раз в сутки)"
                }
            } else {
                val perDose = (w * 1.0).roundToInt()
                if (crCl != null && crCl < 30.0) {
                    "$perDose мг подкожно 1 раз в сутки (1 мг/кг 1 раз в сутки — коррекция при СКФ 15–29 мл/мин)"
                } else {
                    val onceDaily = (w * 1.5).roundToInt()
                    "$perDose мг подкожно каждые 12 часов (1 мг/кг × 2 раза в сутки) или $onceDaily мг 1 раз в сутки"
                }
            }
        }
        "nadroparin" -> {
            if (!isTherapeutic) {
                val orthoStart = (w * 38.0).roundToInt()
                val orthoDay4 = (w * 57.0).roundToInt()
                "Общая хирургия: 2850 МЕ (0,3 мл) подкожно 1 раз в сутки; ортопедия: ~$orthoStart МЕ 1 раз в сутки (с 4-х суток ~$orthoDay4 МЕ)"
            } else {
                val doseIu = (w * 86.0).roundToInt()
                val doseMl = formatDoseNumber((w / 10.0) * 0.1)
                "$doseIu МЕ (~$doseMl мл) подкожно каждые 12 часов"
            }
        }
        "dalteparin" -> {
            if (!isTherapeutic) {
                "Высокий риск / онкохирургия: 5000 МЕ подкожно 1 раз в сутки (умеренный риск: 2500 МЕ 1 раз в сутки)"
            } else {
                val bid = (w * 100.0).roundToInt()
                val qd = (w * 200.0).roundToInt().coerceAtMost(18000)
                "$bid МЕ подкожно каждые 12 часов или $qd МЕ 1 раз в сутки (максимум 18 000 МЕ в сутки)"
            }
        }
        "fondaparinux" -> {
            if (!isTherapeutic) {
                if (crCl != null && crCl < 50.0) "1,5 мг подкожно 1 раз в сутки (снижение при СКФ 20–50 мл/мин)"
                else "2,5 мг подкожно 1 раз в сутки (через ≥ 6 часов после операции)"
            } else {
                when {
                    w < 50.0 -> "5 мг подкожно 1 раз в сутки (вес < 50 кг)"
                    w > 100.0 -> "10 мг подкожно 1 раз в сутки (вес > 100 кг)"
                    else -> "7,5 мг подкожно 1 раз в сутки (вес 50–100 кг)"
                }
            }
        }
        "ufh" -> {
            if (!isTherapeutic) {
                "5000 ЕД подкожно каждые 8–12 часов (безопасен при любой СКФ)"
            } else {
                val bolus = (w * 80.0).roundToInt()
                val rate = (w * 18.0).roundToInt()
                "Болюс внутривенно $bolus ЕД (80 ЕД/кг), затем инфузия $rate ЕД/ч (18 ЕД/кг/ч) под контролем АЧТВ ×1,5–2,0"
            }
        }
        "rivaroxaban" -> {
            if (!isTherapeutic) {
                "10 мг внутрь 1 раз в сутки (продлённая профилактика ТГВ: 10–20 мг 1 раз в сутки, пункт 44 Постановления № 17)"
            } else {
                "С 1-х суток 15 мг 2 раза в сутки (21 день), далее 20 мг 1 раз в сутки ≥ 3 месяцев (пункт 30 Постановления № 17)"
            }
        }
        "apixaban" -> {
            if (!isTherapeutic) {
                "2,5 мг внутрь 2 раза в сутки (пункт 44 Постановления № 17)"
            } else {
                "С 1-х по 7-е сутки 10 мг 2 раза в сутки, с 8-х суток 5 мг 2 раза в сутки ≥ 3 месяцев (пункт 30 Постановления № 17)"
            }
        }
        "dabigatran" -> {
            if (!isTherapeutic) {
                if ((crCl != null && crCl < 50.0) || age > 75.0) {
                    "150 мг 1 раз в сутки (ортопедия, коррекция по возрасту > 75 лет или СКФ 30–50); продлённая профилактика ТГВ — 110 мг 2 раза в сутки"
                } else {
                    "220 мг 1 раз в сутки (ортопедия); продлённая профилактика ТГВ — 110 мг 2 раза в сутки (пункт 44 Постановления № 17)"
                }
            } else {
                if (age >= 80.0) {
                    "После 5 суток НМГ, с 6-х суток: 110 мг 2 раза в сутки ≥ 3 месяцев (возраст ≥ 80 лет)"
                } else {
                    "После 5 суток НМГ, с 6-х суток: 150 мг 2 раза в сутки ≥ 3 месяцев (пункт 29 Постановления № 17)"
                }
            }
        }
        else -> if (isTherapeutic) drug.therapeutic else drug.prophylactic
    }

    val warningText = when {
        caution -> "Требуется осторожность/коррекция при рСКФ ${formatDoseNumber(crCl!!)} мл/мин. ${drug.renalCutoffs}"
        drug.id == "dabigatran" && age > 75.0 && crCl != null && crCl in 30.0..60.0 ->
            "Контроль гемоглобина, СКФ, АЛТ и АСТ не реже 1 раза в 6 месяцев (пункт 45 Постановления № 17)."
        else -> null
    }

    return VteDoseCalculationResult(
        headline = doseText,
        warning = warningText,
        isContraindicated = false
    )
}

// ============================================================================
// Парсеры новых JSON-баз
// ============================================================================

object NewModulesJsonParsers {

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return List(length()) { idx -> optString(idx, "").trim() }.filter { it.isNotEmpty() }
    }

    fun loadVnRules(context: Context): VnRulesKnowledgeBase? = runCatching {
        val raw = context.assets.open("vn_rules_1_1.json").bufferedReader().use { it.readText() }
        val root = JSONObject(raw)
        val codesArr = root.optJSONArray("central_codes") ?: JSONArray()
        val codes = List(codesArr.length()) { i ->
            val o = codesArr.getJSONObject(i)
            VnCentralCodeEntry(
                code = o.optString("code", ""),
                icdCodes = o.optJSONArray("icd_codes").toStringList(),
                shortTitle = o.optString("short_title", ""),
                fullTitle = o.optString("full_title", ""),
                docType = o.optString("doc_type", ""),
                conditions = o.optString("conditions", ""),
                specialMarks = o.optString("special_marks", ""),
                legalRef = o.optString("legal_ref", "")
            )
        }
        val wcArr = root.optJSONArray("work_capacity_codes") ?: JSONArray()
        val wcCodes = List(wcArr.length()) { i ->
            val o = wcArr.getJSONObject(i)
            VnWorkCapacityCode(
                code = o.optString("code", ""),
                meaning = o.optString("meaning", "")
            )
        }
        val secArr = root.optJSONArray("rules_sections") ?: JSONArray()
        val sections = List(secArr.length()) { i ->
            val o = secArr.getJSONObject(i)
            VnRuleSection(
                id = o.optString("id", "sec_$i"),
                category = o.optString("category", "Общие правила").ifBlank { "Общие правила" },
                title = o.optString("title", ""),
                legalRef = o.optString("legal_ref", ""),
                items = o.optJSONArray("items").toStringList()
            )
        }
        VnRulesKnowledgeBase(
            version = root.optString("version", ""),
            sources = root.optString("sources", ""),
            centralCodes = codes,
            workCapacityCodes = wcCodes,
            rulesSections = sections
        )
    }.getOrNull()

    fun loadDispensary173AndOnco389(context: Context): Dispensary173AndOnco389Db? = runCatching {
        val raw = context.assets.open("dispensary_173_onco_389.json").bufferedReader().use { it.readText() }
        val root = JSONObject(raw)
        val dObj = root.getJSONObject("dispensary_173")
        val pArr = dObj.optJSONArray("periodicity_rules") ?: JSONArray()
        val pRules = List(pArr.length()) { i ->
            val o = pArr.getJSONObject(i)
            Dispensary173PeriodicityRule(
                id = o.optString("id", ""),
                label = o.optString("label", ""),
                frequency = o.optString("frequency", ""),
                workdays = o.optString("workdays", "")
            )
        }
        val eArr = dObj.optJSONArray("exams") ?: JSONArray()
        val exams = List(eArr.length()) { i ->
            val o = eArr.getJSONObject(i)
            Dispensary173Exam(
                id = o.optString("id", "e_$i"),
                title = o.optString("title", ""),
                minAge = o.optInt("min_age", 18),
                maxAge = o.optInt("max_age", 120),
                sex = o.optString("sex", "all"),
                freq18to39 = o.optString("freq_18_39", ""),
                freq40Plus = o.optString("freq_40_plus", ""),
                note = o.optString("note", ""),
                legalRef = o.optString("legal_ref", "")
            )
        }
        val dispData = Dispensary173Data(
            title = dObj.optString("title", ""),
            legalRef = dObj.optString("legal_ref", ""),
            periodicityRules = pRules,
            physicalAndRiskForm2u = dObj.optJSONArray("physical_and_risk_form_2u").toStringList(),
            notes = dObj.optJSONArray("notes").toStringList(),
            exams = exams
        )

        val oObj = root.getJSONObject("onco_389")
        val sArr = oObj.optJSONArray("screening_programs") ?: JSONArray()
        val programs = List(sArr.length()) { i ->
            val o = sArr.getJSONObject(i)
            OncoScreeningProgram(
                id = o.optString("id", "sp_$i"),
                title = o.optString("title", ""),
                target = o.optString("target", ""),
                workup = o.optString("workup", ""),
                routing = o.optString("routing", ""),
                legalRef = o.optString("legal_ref", "")
            )
        }
        val rfArr = oObj.optJSONArray("red_flags_localizations") ?: JSONArray()
        val redFlags = List(rfArr.length()) { i ->
            val o = rfArr.getJSONObject(i)
            OncoRedFlagLocalization(
                id = o.optString("id", "rf_$i"),
                localization = o.optString("localization", ""),
                redFlags = o.optJSONArray("red_flags").toStringList(),
                action = o.optString("action", ""),
                legalRef = o.optString("legal_ref", "")
            )
        }
        val pnArr = oObj.optJSONArray("protocol_notes") ?: JSONArray()
        val protocolNotes = List(pnArr.length()) { i ->
            val o = pnArr.getJSONObject(i)
            OncoProtocolNote(
                id = o.optString("id", "pn_$i"),
                title = o.optString("title", ""),
                legalRef = o.optString("legal_ref", ""),
                items = o.optJSONArray("items").toStringList()
            )
        }
        val dmArr = oObj.optJSONArray("diagnostic_minimums") ?: JSONArray()
        val diagnosticMinimums = List(dmArr.length()) { i ->
            val o = dmArr.getJSONObject(i)
            OncoDiagnosticMinimum(
                id = o.optString("id", "dm_$i"),
                category = o.optString("category", "Прочее"),
                localization = o.optString("localization", ""),
                icd10Codes = o.optJSONArray("icd10_codes").toStringList(),
                legalRef = o.optString("legal_ref", ""),
                mandatoryExams = o.optJSONArray("mandatory_exams").toStringList(),
                additionalExams = o.optJSONArray("additional_exams").toStringList(),
                verificationAndRouting = o.optString("verification_and_routing", ""),
                keyNotes = o.optString("key_notes", "")
            )
        }
        val oncoData = Onco389Data(
            title = oObj.optString("title", ""),
            legalRef = oObj.optString("legal_ref", ""),
            deadlines = oObj.optJSONArray("deadlines").toStringList(),
            dispensaryScreeningPoints = oObj.optJSONArray("dispensary_screening_points").toStringList(),
            screeningPrograms = programs,
            redFlagsLocalizations = redFlags,
            diagnosticMinimums = diagnosticMinimums,
            protocolNotes = protocolNotes
        )

        Dispensary173AndOnco389Db(
            version = root.optString("version", ""),
            dispensary173 = dispData,
            onco389 = oncoData
        )
    }.getOrNull()

    fun loadVteAnticoagulants(context: Context): VteAnticoagulantsDb? = runCatching {
        val raw = context.assets.open("vte_anticoagulants.json").bufferedReader().use { it.readText() }
        val root = JSONObject(raw)
        val dArr = root.optJSONArray("drugs") ?: JSONArray()
        val drugs = List(dArr.length()) { i ->
            val o = dArr.getJSONObject(i)
            VteDrugEntry(
                id = o.optString("id", "vte_$i"),
                name = o.optString("name", ""),
                group = o.optString("group", ""),
                prophylactic = o.optString("prophylactic", ""),
                therapeutic = o.optString("therapeutic", ""),
                renalCutoffs = o.optString("renal_cutoffs", ""),
                minCrClAvoid = o.optInt("min_crcl_avoid", 0),
                reduceCrCl = o.optInt("reduce_crcl", 0),
                legalRef = o.optString("legal_ref", "")
            )
        }
        val pArr = root.optJSONArray("perioperative") ?: JSONArray()
        val periop = List(pArr.length()) { i ->
            val o = pArr.getJSONObject(i)
            PerioperativeAntithromboticEntry(
                drug = o.optString("drug", ""),
                category = o.optString("category", ""),
                lowRisk = o.optString("low_risk", ""),
                highRisk = o.optString("high_risk", ""),
                bridging = o.optString("bridging", ""),
                neuraxial = o.optString("neuraxial", ""),
                legalRef = o.optString("legal_ref", "")
            )
        }
        VteAnticoagulantsDb(
            version = root.optString("version", ""),
            sources = root.optString("sources", ""),
            contraindicationsAkt17 = root.optJSONArray("contraindications_akt_17").toStringList(),
            duration17App4 = root.optJSONArray("duration_17_app4").toStringList(),
            switchingRules17 = root.optJSONArray("switching_rules_17").toStringList(),
            drugs = drugs,
            perioperative = periop
        )
    }.getOrNull()
}
