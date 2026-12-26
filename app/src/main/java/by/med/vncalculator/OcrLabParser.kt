package by.med.vncalculator

import java.util.Locale

data class OcrLabField(
    val id: String,
    val label: String,
    val value: String,
    val unit: String,
    val sharedKeys: List<String> = emptyList(),
    val isCreatinineUmol: Boolean = false
)

data class OcrParseResult(
    val isLabSlip: Boolean,
    val fields: List<OcrLabField>,
    val rawText: String,
    val engineNote: String = ""
)

private data class LabRule(
    val id: String,
    val label: String,
    val unit: String,
    val pattern: Regex,
    val range: ClosedFloatingPointRange<Double>,
    val sharedKeys: List<String> = emptyList(),
    val isCreatinineUmol: Boolean = false,
    val transform: (Double) -> Double = { it },
    val precision: Int = 2
)

private fun fmtOcrNum(v: Double, precision: Int): String {
    val raw = String.format(Locale.US, "%.${precision.coerceIn(0, 3)}f", v)
    return if (raw.contains('.')) raw.trimEnd('0').trimEnd('.') else raw
}

private val LAB_RULES: List<LabRule> = listOf(
    // ABG / Gas (Edan / Radiometer / Gem)
    LabRule(
        id = "ph", label = "pH крови", unit = "",
        pattern = Regex("""(?iu)(?<![a-zа-я(])ph(?!\s*\(t\))\b[^\d\-]{0,12}(\d[.,]\d{2,3})"""),
        range = 6.5..7.9, sharedKeys = listOf("abg_ph"), precision = 3
    ),
    LabRule(
        id = "po2", label = "pO₂", unit = "мм рт. ст.",
        pattern = Regex("""(?iu)\bp[o0]2(?!\s*\(|\s*/)[^\d\-]{0,12}(\d{2,3}(?:[.,]\d+)?)"""),
        range = 15.0..650.0, sharedKeys = listOf("pao2_mmhg", "pao2"), precision = 1
    ),
    LabRule(
        id = "pco2", label = "pCO₂", unit = "мм рт. ст.",
        pattern = Regex("""(?iu)\bp?c[o0][2z](?!\s*\()[^\d\-]{0,12}(\d{1,3}(?:[.,]\d+)?)"""),
        range = 10.0..150.0, sharedKeys = listOf("paco2_mmhg"), precision = 1
    ),
    LabRule(
        id = "hco3", label = "HCO₃⁻ (act)", unit = "ммоль/л",
        pattern = Regex("""(?iu)\bc?hc[o0]3[\s\-]*(?:act(?:,\s*r)?|std(?:,?\s*r)?|\(p\))?[^\d\-]{0,12}(\d{1,2}(?:[.,]\d+)?)"""),
        range = 3.0..60.0, sharedKeys = listOf("hco3_mmol", "hco3"), precision = 1
    ),
    LabRule(
        id = "be", label = "BE (ecf)", unit = "ммоль/л",
        pattern = Regex("""(?iu)\bbe\s*(?:\(\s*(?:ecf|b)\s*\)(?:,\s*r)?)?[^\d\-]{0,12}(-?\s*\d{1,2}(?:[.,]\d+)?)"""),
        range = -35.0..35.0, precision = 1
    ),
    LabRule(
        id = "lactate", label = "Лактат", unit = "ммоль/л",
        pattern = Regex("""(?iu)(?:(?<![a-z])lac\b|лактат)[^\d\-]{0,12}(\d{1,2}(?:[.,]\d+)?)"""),
        range = 0.1..30.0, sharedKeys = listOf("lactate_mmol"), precision = 2
    ),
    LabRule(
        id = "fio2", label = "FiO₂", unit = "доля",
        pattern = Regex("""(?iu)\bf[i1l][o0]2\b[^\d\-]{0,12}(\d{2,3}(?:[.,]\d+)?|0[.,]\d{2})"""),
        range = 0.21..1.0, sharedKeys = listOf("fio2_frac", "fio2"),
        transform = { if (it > 1.0) it / 100.0 else it }, precision = 2
    ),
    LabRule(
        id = "spo2", label = "sO₂ / SpO₂", unit = "%",
        pattern = Regex("""(?iu)\b(?:[sa5][o0]2|sp[o0]2)(?:\(?est\)?,?\s*r)?[^\d\-]{0,12}(\d{2,3}(?:[.,]\d+)?)"""),
        range = 40.0..100.0, sharedKeys = listOf("spo2"), precision = 0
    ),
    LabRule(
        id = "temp_c", label = "Температура", unit = "°C",
        pattern = Regex("""(?iu)(?:температура|\btemp\b)[^\d\-]{0,12}(\d{2}(?:[.,]\d+)?)"""),
        range = 30.0..43.0, sharedKeys = listOf("temp_c", "temperature_c"), precision = 1
    ),

    // Electrolytes & Metabolites
    LabRule(
        id = "na", label = "Натрий (Na⁺)", unit = "ммоль/л",
        pattern = Regex("""(?iu)(?:\bna[+t*]?|натрий)[^\d\-]{0,12}(\d{3}(?:[.,]\d+)?)"""),
        range = 100.0..190.0, sharedKeys = listOf("na_mmol", "sodium"), precision = 1
    ),
    LabRule(
        id = "k", label = "Калий (K⁺)", unit = "ммоль/л",
        pattern = Regex("""(?iu)(?:\bk[+*†]|(?<![a-zа-яё])k(?=\s+\d[.,]\d)|калий)[^\d\-]{0,12}(\d{1,2}(?:[.,]\d+)?)"""),
        range = 1.5..10.0, sharedKeys = listOf("k_mmol", "potassium"), precision = 2
    ),
    LabRule(
        id = "cl", label = "Хлор (Cl⁻)", unit = "ммоль/л",
        pattern = Regex("""(?iu)(?:\bc[l1i][\-−]?|хлор)[^\d\-]{0,12}(\d{2,3}(?:[.,]\d+)?)"""),
        range = 60.0..150.0, sharedKeys = listOf("cl_mmol", "chloride"), precision = 1
    ),
    LabRule(
        id = "ca_ion", label = "Кальций (Ca²⁺)", unit = "ммоль/л",
        pattern = Regex("""(?iu)(?:\bca[+t*2]+(?!\s*\(7\.4\))|\bica\b|кальций)[^\d\-]{0,12}(\d[.,]\d{1,2})"""),
        range = 0.4..3.5, sharedKeys = listOf("calcium_total"), precision = 2
    ),
    LabRule(
        id = "glucose", label = "Глюкоза", unit = "ммоль/л",
        pattern = Regex("""(?iu)(?:\bglu\b|глюкоза)[^\d\-]{0,20}(\d{1,2}(?:[.,]\d+)?)"""),
        range = 0.5..60.0, sharedKeys = listOf("glucose"), precision = 2
    ),

    // CBC (Sysmex & Russian)
    LabRule(
        id = "hb", label = "Гемоглобин (HGB)", unit = "г/л",
        pattern = Regex("""(?iu)(?:\bhgb\b|\bthb[a-z(),.\s]{0,12}|гемоглобин)[^\d\-]{0,16}(\d{2,3}(?:[.,]\d+)?)"""),
        range = 20.0..250.0, sharedKeys = listOf("hb_g_l", "hemoglobin"), precision = 0
    ),
    LabRule(
        id = "hct", label = "Гематокрит (HCT)", unit = "%",
        pattern = Regex("""(?iu)(?:\bhct\b|гематокрит)[^\d\-]{0,16}(\d{2}(?:[.,]\d+)?)"""),
        range = 10.0..75.0, sharedKeys = listOf("hematocrit_pct", "hematocrit"), precision = 1
    ),
    LabRule(
        id = "rbc", label = "Эритроциты (RBC)", unit = "×10¹²/л",
        pattern = Regex("""(?iu)(?:\brbc\b|эритроциты)[^\d\-]{0,16}(\d[.,]\d{1,2})"""),
        range = 1.0..9.0, precision = 2
    ),
    LabRule(
        id = "wbc", label = "Лейкоциты (WBC)", unit = "×10⁹/л",
        pattern = Regex("""(?iu)(?:\bwbc\b|лейкоциты)[^\d\-]{0,16}(\d{1,3}(?:[.,]\d+)?)"""),
        range = 0.1..300.0, sharedKeys = listOf("wbc_10e9", "wbc"), precision = 2
    ),
    LabRule(
        id = "plt", label = "Тромбоциты (PLT)", unit = "×10⁹/л",
        pattern = Regex("""(?iu)(?:\bplt\b|тромбоциты)[^\d\-]{0,16}(\d{1,4})"""),
        range = 5.0..2000.0, sharedKeys = listOf("platelets_10e9", "platelets"), precision = 0
    ),
    LabRule(
        id = "neut", label = "Нейтрофилы (АЧН)", unit = "×10⁹/л",
        pattern = Regex("""(?iu)\bneut(?!\s*%)[^\d\-]{0,12}(\d{1,2}(?:[.,]\d+)?)"""),
        range = 0.0..100.0, precision = 2
    ),
    LabRule(
        id = "esr", label = "СОЭ", unit = "мм/ч",
        pattern = Regex("""(?iu)(?<![a-zа-яё])соэ(?![a-zа-яё])[^\d\-]{0,12}(\d{1,3})"""),
        range = 1.0..150.0, precision = 0
    ),

    // Biochemistry (Mindray & Russian)
    LabRule(
        id = "creatinine", label = "Креатинин", unit = "мкмоль/л",
        pattern = Regex("""(?iu)креатинин(?:\s*\([^)]*\))?\s*(\d{2,4}(?:[.,]\d+)?)"""),
        range = 15.0..2500.0, sharedKeys = listOf("creatinine_umol", "creatinine_serum"),
        isCreatinineUmol = true, precision = 1
    ),
    LabRule(
        id = "urea", label = "Мочевина", unit = "ммоль/л",
        pattern = Regex("""(?iu)мочевина(?:\s*\([^)]*\))?\s*(\d{1,3}(?:[.,]\d+)?)"""),
        range = 0.5..100.0, sharedKeys = listOf("urea_mmol", "urea"), precision = 1
    ),
    LabRule(
        id = "bili_total", label = "Билирубин общий", unit = "мкмоль/л",
        pattern = Regex("""(?iu)(?:бил\.?\s*общ(?:ий)?|билирубин\s*общ(?:ий)?)(?:\s*\([^)]*\))?\s*(\d{1,4}(?:[.,]\d+)?)"""),
        range = 1.0..1000.0, sharedKeys = listOf("bilirubin_umol", "bilirubin_total"), precision = 1
    ),
    LabRule(
        id = "bili_direct", label = "Билирубин прямой", unit = "мкмоль/л",
        pattern = Regex("""(?iu)(?:бил\.?\s*прям\.?|билирубин\s*прям(?:ой)?)(?:\s*\([^)]*\))?\s*(\d{1,3}(?:[.,]\d+)?)"""),
        range = 0.1..500.0, precision = 2
    ),
    LabRule(
        id = "alt", label = "АЛТ (АЛАТ)", unit = "Ед/л",
        pattern = Regex("""(?iu)(?:алат|алт|alt)(?:\s*\([^)]*\))?\s*(\d{1,5}(?:[.,]\d+)?)"""),
        range = 1.0..10000.0, sharedKeys = listOf("alt"), precision = 0
    ),
    LabRule(
        id = "ast", label = "АСТ (АСАТ)", unit = "Ед/л",
        pattern = Regex("""(?iu)(?:асат|аст|ast)(?:\s*\([^)]*\))?\s*(\d{1,5}(?:[.,]\d+)?)"""),
        range = 1.0..10000.0, sharedKeys = listOf("ast"), precision = 0
    ),
    LabRule(
        id = "albumin", label = "Альбумин", unit = "г/л",
        pattern = Regex("""(?iu)альбумин(?:\s*\([^)]*\))?\s*(\d{1,2}(?:[.,]\d+)?)"""),
        range = 5.0..70.0, sharedKeys = listOf("albumin_g_l", "albumin"), precision = 1
    ),
    LabRule(
        id = "total_protein", label = "Общий белок", unit = "г/л",
        pattern = Regex("""(?iu)общ\.?\s*белок(?:\s*\([^)]*\))?\s*(\d{2,3}(?:[.,]\d+)?)"""),
        range = 20.0..120.0, precision = 1
    ),
    LabRule(
        id = "crp", label = "СРБ", unit = "мг/л",
        pattern = Regex("""(?iu)(?:(?<![a-zа-яё])срб(?![a-zа-яё])|\bcrp\b)(?:\s*\([^)]*\))?\s*(\d{1,3}(?:[.,]\d+)?)"""),
        range = 0.1..600.0, precision = 1
    ),
    LabRule(
        id = "ldh", label = "ЛДГ", unit = "Ед/л",
        pattern = Regex("""(?iu)(?:\bldh\b|(?<![a-zа-яё])лдг(?![a-zа-яё]))(?:\s*\([^)]*\))?\s*(\d{2,5}(?:[.,]\d+)?)"""),
        range = 50.0..10000.0, precision = 0
    ),
    LabRule(
        id = "ck", label = "Креатинкиназа (КФК)", unit = "Ед/л",
        pattern = Regex("""(?iu)(?:кр\.?\s*киназа|креатинкиназа|(?<![a-zа-яё])кфк(?![a-zа-яё]))(?:\s*\([^)]*\))?\s*(\d{1,5}(?:[.,]\d+)?)"""),
        range = 10.0..50000.0, precision = 1
    ),

    // Coagulogram
    LabRule(
        id = "inr", label = "МНО (INR)", unit = "",
        pattern = Regex("""(?iu)(?:(?<![a-zа-яё])мно(?![a-zа-яё])|\binr\b)[^\d\-]{0,12}(\d{1,2}[.,]\d{1,2})"""),
        range = 0.5..15.0, sharedKeys = listOf("inr"), precision = 2
    ),
    LabRule(
        id = "aptt", label = "АЧТВ", unit = "с",
        pattern = Regex("""(?iu)(?:(?<![a-zа-яё])ачтв(?![a-zа-яё])|\baptt\b)[^\d\-]{0,12}(\d{2,3}(?:[.,]\d+)?)"""),
        range = 15.0..200.0, precision = 1
    ),
    LabRule(
        id = "pt", label = "ПВ", unit = "с",
        pattern = Regex("""(?iu)(?:протромбиновое\s*время|(?<![a-zа-яё])пв(?![a-zа-яё])|\bpt\b)[^\d\-]{0,12}(\d{1,3}(?:[.,]\d+)?)"""),
        range = 5.0..120.0, sharedKeys = listOf("pt_sec"), precision = 1
    ),
    LabRule(
        id = "fibrinogen", label = "Фибриноген", unit = "г/л",
        pattern = Regex("""(?iu)фибриноген[^\d\-]{0,12}(\d{1,2}(?:[.,]\d+)?)"""),
        range = 0.3..15.0, sharedKeys = listOf("fibrinogen"), precision = 2
    ),
    LabRule(
        id = "ddimer", label = "D-димер", unit = "мкг/л",
        pattern = Regex("""(?iu)(?:d|д)[\-\s]?димер[^\d\-]{0,12}(\d{2,5}(?:[.,]\d+)?)"""),
        range = 10.0..50000.0, precision = 0
    )
)

private val REF_RANGE_TAIL = Regex("""[\[(]\s*\d+[.,]?\d*\s*[-–—]\s*\d+[.,]?\d*\s*[\])]""")
private val REF_SECTION_START = Regex("""(?iu)референт""")

private val SKIPPED_SHARED_KEYS = setOf(
    "sex", "gcs", "gcs_total", "nihss_total", "sofa_total", "bmi", "bsa_m2"
)

private val NOISE_ALIASES = setOf(
    "кг", "см", "м", "лет", "г/л", "г/дл", "ммоль/л", "мкмоль/л", "ед/л", "е/л",
    "%", "м/ж", "m/f", "мм рт. ст.", "уд/мин", "вдох/мин", "°c", "сек", "с", "мг/л", "мг/дл"
)

private fun sharedKeySanityRange(key: String): ClosedFloatingPointRange<Double> = when (key) {
    "age_years" -> 0.1..120.0
    "weight_kg" -> 1.0..300.0
    "height_cm" -> 30.0..250.0
    "sbp", "sbp_mmhg" -> 40.0..300.0
    "dbp" -> 20.0..200.0
    "hr", "hr_bpm" -> 20.0..250.0
    "rr", "rr_bpm" -> 4.0..80.0
    "temp_c", "temperature_c" -> 30.0..43.0
    "spo2" -> 40.0..100.0
    "ggt" -> 1.0..5000.0
    "triglycerides" -> 0.1..100.0
    "abg_ph" -> 6.5..7.9
    else -> 0.01..50000.0
}

private val CYR_TO_LAT_HOMOGLYPHS = mapOf(
    'А' to 'A', 'В' to 'B', 'Е' to 'E', 'К' to 'K', 'М' to 'M', 'Н' to 'H',
    'О' to 'O', 'Р' to 'P', 'С' to 'C', 'Т' to 'T', 'Х' to 'X',
    'а' to 'a', 'в' to 'b', 'е' to 'e', 'к' to 'k', 'м' to 'm', 'н' to 'h',
    'о' to 'o', 'р' to 'p', 'с' to 'c', 'т' to 't', 'х' to 'x'
)

internal fun toLatinHomoglyphs(s: String): String = buildString(s.length) {
    for (ch in s) append(CYR_TO_LAT_HOMOGLYPHS[ch] ?: ch)
}

private val TEMP_FALLBACK_RULES: List<LabRule> = listOf(
    LabRule(
        id = "ph", label = "pH крови", unit = "",
        pattern = Regex("""(?iu)\bph\s*\(t\)[,.\s]*r?[^\d\-]{0,10}(\d[.,]\d{2,3})"""),
        range = 6.5..7.9, sharedKeys = listOf("abg_ph"), precision = 3
    ),
    LabRule(
        id = "po2", label = "pO₂", unit = "мм рт. ст.",
        pattern = Regex("""(?iu)\bp[o0]2\s*\(t\)[,.\s]*r?[^\d\-]{0,10}(\d{2,3}(?:[.,]\d+)?)"""),
        range = 15.0..650.0, sharedKeys = listOf("pao2_mmhg", "pao2"), precision = 1
    ),
    LabRule(
        id = "pco2", label = "pCO₂", unit = "мм рт. ст.",
        pattern = Regex("""(?iu)\bp?c[o0][2z]\s*\(t\)[,.\s]*r?[^\d\-]{0,10}(\d{1,3}(?:[.,]\d+)?)"""),
        range = 10.0..150.0, sharedKeys = listOf("paco2_mmhg"), precision = 1
    )
)

fun parseOcrLabText(
    rawText: String,
    sharedIndicators: Map<String, SharedIndicatorDef> = emptyMap()
): OcrParseResult {
    val lines = rawText.lines()
    val cleanedLines = mutableListOf<String>()
    for (line in lines) {
        if (REF_SECTION_START.containsMatchIn(line)) break
        val stripped = REF_RANGE_TAIL.replace(line, " ")
            .replace('−', '-')
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (stripped.isNotEmpty()) cleanedLines.add(stripped)
    }

    val found = linkedMapOf<String, OcrLabField>()
    // Pass 1a: primary non-(T) hospital/analyzer lines
    for (line in cleanedLines) {
        if (line.contains("(T)", ignoreCase = true) || line.contains("(Т)", ignoreCase = true)) continue
        val latinLine = toLatinHomoglyphs(line)
        for (rule in LAB_RULES) {
            if (rule.id in found) continue
            val m = rule.pattern.find(line) ?: rule.pattern.find(latinLine) ?: continue
            val numStr = m.groupValues[1].replace(',', '.').replace(" ", "")
            val rawVal = numStr.toDoubleOrNull() ?: continue
            val value = rule.transform(rawVal)
            if (value !in rule.range) continue
            found[rule.id] = OcrLabField(
                id = rule.id,
                label = rule.label,
                value = fmtOcrNum(value, rule.precision),
                unit = rule.unit,
                sharedKeys = rule.sharedKeys,
                isCreatinineUmol = rule.isCreatinineUmol
            )
        }
    }

    // Pass 1b: fallback to (T) temperature-corrected gas lines if primary pH/pO2/pCO2 was garbled
    for (line in cleanedLines) {
        if (!line.contains("(T)", ignoreCase = true) && !line.contains("(Т)", ignoreCase = true)) continue
        val latinLine = toLatinHomoglyphs(line)
        for (rule in TEMP_FALLBACK_RULES) {
            if (rule.id in found) continue
            val m = rule.pattern.find(line) ?: rule.pattern.find(latinLine) ?: continue
            val numStr = m.groupValues[1].replace(',', '.').replace(" ", "")
            val rawVal = numStr.toDoubleOrNull() ?: continue
            if (rawVal !in rule.range) continue
            found[rule.id] = OcrLabField(
                id = rule.id,
                label = rule.label,
                value = fmtOcrNum(rawVal, rule.precision),
                unit = rule.unit,
                sharedKeys = rule.sharedKeys
            )
        }
    }

    // Pass 2: fallback dictionary aliases from medical_calculators.json (shared_indicators_dictionary)
    if (sharedIndicators.isNotEmpty()) {
        val matchedSharedKeys = found.values.flatMap { it.sharedKeys }.toMutableSet()
        val candidates = sharedIndicators.values
            .filter { it.key !in SKIPPED_SHARED_KEYS && it.key !in matchedSharedKeys && it.aliases.isNotEmpty() }
            .map { def ->
                val cleanAliases = def.aliases
                    .map { it.trim() }
                    .filter { a ->
                        val lower = a.lowercase()
                        a.length >= 2 && lower !in NOISE_ALIASES && !a.all { ch -> ch.isDigit() || ch == '.' || ch == ',' }
                    }
                    .sortedByDescending { it.length }
                def to cleanAliases
            }
            .filter { it.second.isNotEmpty() }

        for (line in cleanedLines) {
            if (line.contains("(T)", ignoreCase = true)) continue
            for ((def, aliases) in candidates) {
                if (def.key in matchedSharedKeys) continue
                val range = sharedKeySanityRange(def.key)
                for (alias in aliases) {
                    val rx = Regex("""(?iu)(?<![a-zа-яё])${Regex.escape(alias)}(?![a-zа-яё])(?:\s*\([^)]*\))?[^\d\-]{0,12}(-?\d+(?:[.,]\d+)?)""")
                    val m = rx.find(line) ?: continue
                    val rawVal = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: continue
                    if (rawVal !in range) continue
                    val fid = "shared_${def.key}"
                    if (fid !in found) {
                        found[fid] = OcrLabField(
                            id = fid,
                            label = def.label,
                            value = fmtOcrNum(rawVal, 2),
                            unit = def.unit,
                            sharedKeys = listOf(def.key),
                            isCreatinineUmol = def.key.contains("creatinine")
                        )
                        matchedSharedKeys.add(def.key)
                    }
                    break
                }
            }
        }
    }

    val fields = found.values.toList()
    val isLab = fields.size >= 2
    return OcrParseResult(
        isLabSlip = isLab,
        fields = fields,
        rawText = if (isLab) rawText.trim() else cleanOcrPlainText(rawText)
    )
}

/**
 * Merges two offline OCR passes:
 * - [latinText]: Google ML Kit (high-accuracy digits, decimal dots, ABG/Sysmex thermal receipts)
 * - [cyrillicText]: Tesseract `rus` (Cyrillic biochemistry, coagulogram, Russian prose)
 */
fun parseHybridOcrText(
    latinText: String,
    cyrillicText: String,
    sharedIndicators: Map<String, SharedIndicatorDef> = emptyMap(),
    engineNote: String = ""
): OcrParseResult {
    val latinRes = parseOcrLabText(latinText, sharedIndicators)
    val cyrRes = parseOcrLabText(cyrillicText, sharedIndicators)

    val merged = linkedMapOf<String, OcrLabField>()
    // ML Kit Latin/digit pass takes priority for ABG/Sysmex/numeric accuracy
    for (f in latinRes.fields) merged[f.id] = f
    for (f in cyrRes.fields) {
        if (f.id !in merged) merged[f.id] = f
    }

    val fields = merged.values.toList()
    val isLab = fields.size >= 2

    val rawText = if (isLab) {
        if (latinRes.fields.size >= cyrRes.fields.size && latinRes.rawText.isNotBlank()) {
            latinRes.rawText
        } else {
            cyrRes.rawText.ifBlank { latinRes.rawText }
        }
    } else {
        val rusWords = Regex("""[А-Яа-яЁё]{3,}""").findAll(cyrillicText).count()
        val engWords = Regex("""[A-Za-z]{3,}""").findAll(latinText).count()
        if (rusWords >= 3 && rusWords >= engWords) {
            cleanOcrPlainText(cyrillicText).ifBlank { cleanOcrPlainText(latinText) }
        } else {
            cleanOcrPlainText(latinText).ifBlank { cleanOcrPlainText(cyrillicText) }
        }
    }

    return OcrParseResult(
        isLabSlip = isLab,
        fields = fields,
        rawText = rawText,
        engineNote = engineNote
    )
}

fun cleanOcrPlainText(raw: String): String {
    if (raw.isBlank()) return ""
    // Rejoin hyphenated word breaks across newlines
    val dehyphenated = raw
        .replace("\r\n", "\n")
        .replace(Regex("""(?<=[А-Яа-яЁёA-Za-z])-\s*\n\s*(?=[а-яёa-z])"""), "")

    val paragraphs = mutableListOf<String>()
    val current = StringBuilder()

    for (rawLine in dehyphenated.lines()) {
        val cleaned = rawLine
            .trim()
            .replace(Regex("""^[\|\[\]]+\s*"""), "")
            .replace(Regex("""\s*[\|\[\]]+$"""), "")
            .trim()
        if (cleaned.isEmpty()) {
            if (current.isNotEmpty()) {
                paragraphs.add(current.toString())
                current.clear()
            }
            continue
        }
        if (current.isEmpty()) {
            current.append(cleaned)
        } else {
            val prevEndsSentence = current.last() in ".!?;:"
            val startsContinuation = cleaned.first().isLowerCase() || cleaned.first() in ",;:"
            if (!prevEndsSentence || startsContinuation) {
                current.append(' ').append(cleaned)
            } else {
                paragraphs.add(current.toString())
                current.clear()
                current.append(cleaned)
            }
        }
    }
    if (current.isNotEmpty()) paragraphs.add(current.toString())
    return paragraphs.joinToString("\n\n").trim()
}

fun formatOcrLabSummary(fields: List<OcrLabField>): String =
    fields.joinToString("\n") { f ->
        val u = if (f.unit.isNotBlank()) " ${f.unit}" else ""
        "${f.label}: ${f.value}$u"
    }

private val PII_HEADER_SKIP = Regex("""(?iu)(?:проба\s+пациента|сведения\s+о\s+пациенте|тип\s+пробы|под\s+редакцией)""")
private val PII_LABEL_NAME = Regex("""(?iu)^(\s*(?:ф\.?\s*и\.?\s*о\.?|пациент(?:ка)?|больно(?:й|я)|пац-та|фамилия|имя|отчество)\s*[:\-–]?\s*)(.+)$""")
private val PII_FULL_NAME = Regex("""(?<![А-Яа-яЁёA-Za-z])([А-ЯЁ][а-яё]{2,24})\s+([А-ЯЁ][а-яё]{2,20})\s+([А-ЯЁ][а-яё]{4,24}(?:ович|евич|ич|овна|евна|ична|инична))(?![А-Яа-яЁёA-Za-z])""")
private val PII_SURNAME_INITIALS = Regex("""(?<![А-Яа-яЁёA-Za-z])([А-ЯЁ][а-яё]{2,24})\s+([А-ЯЁ]\.\s*[А-ЯЁ]\.)""")
private val PII_BIRTH_DATE = Regex("""(?iu)((?:дата\s*рожд(?:ения)?|д\.?\s*р\.?|г\.?\s*р\.?)\s*[:\-–]?\s*)(\d{1,2}[./-]\d{1,2}[./-]\d{2,4}|\d{4}\s*г\.?)""")
private val PII_BY_ID = Regex("""\b\d{7}[A-Za-zА-Яа-я]\d{3}[A-Za-zА-Яа-я]{2}\d\b""")
private val PII_LABEL_ID = Regex("""(?iu)((?:ид\s*пациента|№\s*(?:истории|карты|иб|мед\.?\s*карты)|история\s*болезни\s*№?|паспорт|идент\.?\s*номер)\s*[:\-–]?\s*)([A-Za-zА-Яа-я0-9\-/]{3,24})""")
private val PII_PHONE = Regex("""(?iu)(?:\+?\s*375|8\s*\(?0\d{2}\)?|\+7)[\s\-()]*(?:\d[\s\-()]*){7,10}""")
private val PII_ADDRESS = Regex("""(?iu)((?:адрес(?:\s+проживания)?|проживает|место\s+жительства)\s*[:\-–]?\s*)(.+)$""")

fun anonymizeOcrText(raw: String): String {
    if (raw.isBlank()) return raw
    return raw.lines().joinToString("\n") { line ->
        var s = line
        if (!PII_HEADER_SKIP.containsMatchIn(s)) {
            val nm = PII_LABEL_NAME.find(s)
            if (nm != null && nm.groupValues[2].count { it.isLetter() } >= 2 && !nm.groupValues[2].contains("[ФИО скрыто]")) {
                s = nm.groupValues[1] + "[ФИО скрыто]"
            }
            s = PII_FULL_NAME.replace(s, "[ФИО скрыто]")
            s = PII_SURNAME_INITIALS.replace(s, "[ФИО скрыто]")
        }
        s = PII_BIRTH_DATE.replace(s) { "${it.groupValues[1]}[ДР скрыта]" }
        s = PII_BY_ID.replace(s, "[№ скрыт]")
        s = PII_LABEL_ID.replace(s) { "${it.groupValues[1]}[№ скрыт]" }
        s = PII_PHONE.replace(s, "[Тел. скрыт]")
        s = PII_ADDRESS.replace(s) { "${it.groupValues[1]}[Адрес скрыт]" }
        s
    }
}

private val LAB_NOISE_REGEX = Regex(
    """(?iu)(?:\b(?:wbc|rbc|hgb|hct|mcv|mch|mchc|plt|rdw|mpv|pdw|pct|neut|lymph|mono|eo|baso|ph|po2|pco2|hco3|be\(|lac|glu|na\+|k\+|ca\+\+|cl-|crea|urea|alt|ast|bili|inr|aptt|crp)\b|ммоль/л|мкмоль/л|mmol/l|nmol/l|mmhg|10\^9|10\^12|×10|г/л\b|g/l\b|референт)"""
)
private val SUMMARY_PERIOD = Regex(
    """(?iu)(?:поступил|выписан|находился\s+на\s+лечении|стационарн|госпитализ|отделени[еия]\s+[а-яё]|с\s+\d{1,2}[./]\d{1,2}[./]\d{2,4}\s+по\s+\d{1,2}[./]\d{1,2}[./]\d{2,4})"""
)
private val SUMMARY_DIAG = Regex(
    """(?iu)(?:диагноз|основн(?:ой|ое)|осложнени[ея]|сопутствующ|\b[A-Z]\d{2}(?:\.\d)?\b)"""
)
private val SUMMARY_OPS = Regex(
    """(?iu)(?:операци[яи]|выполнено|вмешательств|хирургическ|лапароскоп|эндоскоп|стентирован|дренирован|резекци|удалени|биопси|ангиограф|анестези)"""
)
private val SUMMARY_THERAPY = Regex(
    """(?iu)(?:рекомендован|назначен|продолжить\s+при[её]м|терапи[яи]|лечени[ея]:|при\s+выписке)"""
)
private val SUMMARY_MED_LINE = Regex(
    """(?iu)\b\d+(?:[.,]\d+)?\s*(?:мг|г|мкг|ед|мл)\b.*(?:таб|капс|р/д|раз|сут|утром|вечером|в/в|в/м|п/к|ежедневно)"""
)
private val PURE_DIAG_HEADER = Regex("""(?iu)^диагноз\s*[:\-–]?\s*$""")
private val PURE_THERAPY_HEADER = Regex("""(?iu)^(?:рекомендации|лечение|терапия|назначения)\s*[:\-–]?\s*$""")

fun summarizeDischargeForAnamnesis(rawText: String): String {
    if (rawText.isBlank()) return ""
    val lines = rawText.lines()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("--- Страница") && !LAB_NOISE_REGEX.containsMatchIn(it) }

    val period = linkedSetOf<String>()
    val diagnosis = linkedSetOf<String>()
    val operations = linkedSetOf<String>()
    val therapy = linkedSetOf<String>()

    var captureDiag = 0
    var captureTherapy = 0

    for (line in lines) {
        if (PURE_DIAG_HEADER.matches(line)) {
            captureDiag = 2
            continue
        }
        if (PURE_THERAPY_HEADER.matches(line)) {
            captureTherapy = 3
            continue
        }

        if (captureDiag > 0 && diagnosis.size < 4) {
            diagnosis.add(line)
            captureDiag--
            continue
        }
        if (captureTherapy > 0 && therapy.size < 5) {
            therapy.add(line)
            captureTherapy--
            continue
        }

        if (SUMMARY_PERIOD.containsMatchIn(line) && period.size < 3) {
            period.add(line)
        }
        if (SUMMARY_DIAG.containsMatchIn(line) && diagnosis.size < 4) {
            diagnosis.add(line)
        }
        if (SUMMARY_OPS.containsMatchIn(line) && operations.size < 4) {
            operations.add(line)
        }
        if ((SUMMARY_THERAPY.containsMatchIn(line) || SUMMARY_MED_LINE.containsMatchIn(line)) && therapy.size < 5) {
            therapy.add(line)
        }
    }

    val parts = mutableListOf<String>()
    if (period.isNotEmpty()) parts.add("Госпитализация: " + period.joinToString("; "))
    if (diagnosis.isNotEmpty()) parts.add("Диагноз: " + diagnosis.joinToString("; "))
    if (operations.isNotEmpty()) parts.add("Вмешательства: " + operations.joinToString("; "))
    if (therapy.isNotEmpty()) parts.add("Терапия / рекомендации:\n" + therapy.joinToString("\n") { "• $it" })
    return parts.joinToString("\n\n")
}
