package by.med.vncalculator

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

private class TinyJsonParser(private val s: String) {
    private var i = 0

    private fun skipWs() {
        while (i < s.length && s[i].isWhitespace()) i++
    }

    fun parse(): Any? {
        skipWs()
        if (i >= s.length) return null
        return when (s[i]) {
            '{' -> parseObj()
            '[' -> parseArr()
            '"' -> parseStr()
            't' -> { i += 4; true }
            'f' -> { i += 5; false }
            'n' -> { i += 4; null }
            else -> parseNum()
        }
    }

    private fun parseObj(): Map<String, Any?> {
        val map = linkedMapOf<String, Any?>()
        i++ // '{'
        skipWs()
        if (i < s.length && s[i] == '}') { i++; return map }
        while (i < s.length) {
            skipWs()
            val key = parseStr()
            skipWs()
            i++ // ':'
            val v = parse()
            map[key] = v
            skipWs()
            if (i < s.length && s[i] == ',') { i++; continue }
            if (i < s.length && s[i] == '}') { i++; break }
        }
        return map
    }

    private fun parseArr(): List<Any?> {
        val list = mutableListOf<Any?>()
        i++ // '['
        skipWs()
        if (i < s.length && s[i] == ']') { i++; return list }
        while (i < s.length) {
            list.add(parse())
            skipWs()
            if (i < s.length && s[i] == ',') { i++; continue }
            if (i < s.length && s[i] == ']') { i++; break }
        }
        return list
    }

    private fun parseStr(): String {
        val sb = StringBuilder()
        i++ // '"'
        while (i < s.length) {
            val ch = s[i++]
            if (ch == '"') break
            if (ch == '\\' && i < s.length) {
                when (val esc = s[i++]) {
                    '"', '\\', '/' -> sb.append(esc)
                    'b' -> sb.append('\b')
                    'f' -> sb.append('\u000C')
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    'u' -> {
                        val hex = s.substring(i, (i + 4).coerceAtMost(s.length))
                        sb.append(hex.toInt(16).toChar())
                        i += 4
                    }
                    else -> sb.append(esc)
                }
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun parseNum(): Double {
        val start = i
        while (i < s.length && s[i] in "-+0123456789.eE") i++
        return s.substring(start, i).toDouble()
    }
}

@Suppress("UNCHECKED_CAST")
private fun parseJsonObj(text: String): Map<String, Any?> =
    TinyJsonParser(text).parse() as Map<String, Any?>

@Suppress("UNCHECKED_CAST")
private fun Map<String, Any?>.objList(key: String): List<Map<String, Any?>> =
    (this[key] as? List<Any?>)?.mapNotNull { it as? Map<String, Any?> } ?: emptyList()

@Suppress("UNCHECKED_CAST")
private fun Map<String, Any?>.str(key: String): String =
    when (val v = this[key]) {
        null -> ""
        is String -> v
        is Double -> if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()
        else -> v.toString()
    }

private fun Map<String, Any?>.dbl(key: String, default: Double): Double =
    (this[key] as? Number)?.toDouble() ?: default

class GlobalCalculatorsAndAbxAuditTest {

    private fun assetFile(name: String): File {
        val f1 = File("src/main/assets/$name")
        return if (f1.exists()) f1 else File("app/src/main/assets/$name")
    }

    @Test
    fun auditAllMedicalCalculators() {
        val raw = assetFile("medical_calculators.json").readText(Charsets.UTF_8)
        val root = parseJsonObj(raw)
        val calcs = root.objList("formulas")
        assertTrue("Expected formulas in JSON", calcs.isNotEmpty())

        val seenIds = mutableSetOf<String>()
        val issues = mutableListOf<String>()
        val leakedFieldIds = Regex("""\b(?:weight_kg|height_cm|scr_umol|scr_umol_l|creatinine_umol_l|pao2_mmhg|fio2_pct|fio2_frac|spo2_pct|paco2_mmhg|age_years|tab_mode|patient_group|sex)\b""")

        for ((idx, c) in calcs.withIndex()) {
            val id = c.str("id")
            val name = c.str("name")
            if (id.isBlank()) issues.add("formula[$idx]: blank id")
            if (!seenIds.add(id)) issues.add("formula[$idx]: duplicate id '$id'")
            if (name.isBlank()) issues.add("$id: blank name")
            if (c.toString().lowercase().contains("airassistant")) {
                issues.add("$id: contains forbidden 'airassistant' mention")
            }

            val inputs = c.objList("inputs")
            if (inputs.isEmpty()) {
                issues.add("$id: missing inputs")
                continue
            }

            val typical = mutableMapOf<String, String>()
            val lowEdge = mutableMapOf<String, String>()
            val highEdge = mutableMapOf<String, String>()

            for (inp in inputs) {
                val key = inp.str("key").ifBlank { inp.str("id") }
                val type = inp.str("type")
                val defaultVal = inp["default"]?.let { inp.str("default") }?.takeIf { it.isNotBlank() }
                val options = inp.objList("options")
                when (type) {
                    "number", "integer", "decimal" -> {
                        val min = inp.dbl("min", 1.0)
                        val max = inp.dbl("max", 100.0)
                        val mid = defaultVal ?: ((min + max) / 2.0).toString()
                        typical[key] = mid
                        lowEdge[key] = min.toString()
                        highEdge[key] = max.toString()
                    }
                    "boolean", "checkbox", "toggle", "switch" -> {
                        typical[key] = defaultVal ?: "false"
                        lowEdge[key] = "false"
                        highEdge[key] = "true"
                    }
                    "enum", "select", "radio", "segmented" -> {
                        if (options.isNotEmpty()) {
                            val first = options.first().str("value").ifBlank { options.first().str("id") }
                            val last = options.last().str("value").ifBlank { options.last().str("id") }
                            typical[key] = defaultVal ?: first
                            lowEdge[key] = first
                            highEdge[key] = last
                        } else if (defaultVal != null) {
                            typical[key] = defaultVal
                            lowEdge[key] = defaultVal
                            highEdge[key] = defaultVal
                        }
                    }
                    else -> {
                        if (defaultVal != null) {
                            typical[key] = defaultVal
                            lowEdge[key] = defaultVal
                            highEdge[key] = defaultVal
                        }
                    }
                }
            }

            listOf("typical" to typical, "low" to lowEdge, "high" to highEdge).forEach { (label, map) ->
                val res = try {
                    MedicalCalculatorsEngine.evaluateMedicalCalculator(id, map)
                } catch (e: Throwable) {
                    issues.add("$id [$label]: EXCEPTION ${e.javaClass.simpleName}: ${e.message}")
                    return@forEach
                }
                if (res == null) {
                    if (label == "typical") issues.add("$id [typical]: returned null (inputs=$map)")
                } else {
                    val pv = res.primaryValue
                    if (pv.contains("NaN", true) || pv.contains("Infinity", true) || pv.equals("null", true)) {
                        issues.add("$id [$label]: invalid primaryValue='$pv'")
                    }
                    if (label == "typical" && res.interpretation.isBlank()) {
                        issues.add("$id [typical]: blank interpretation")
                    }
                    if (label == "typical") {
                        leakedFieldIds.find(res.interpretation)?.let {
                            issues.add("$id [typical]: leaked field id '${it.value}' in interpretation")
                        }
                        leakedFieldIds.find(res.details)?.let {
                            issues.add("$id [typical]: leaked field id '${it.value}' in details")
                        }
                    }
                }
            }
        }

        println("=== GLOBAL CALCULATORS AUDIT: ${calcs.size} calculators, ${issues.size} issues ===")
        issues.forEach { println("ISSUE: $it") }
        assertTrue("Calculator audit found ${issues.size} issues:\n${issues.joinToString("\n")}", issues.isEmpty())
    }

    @Test
    fun auditAntibiotics522Json() {
        val raw = assetFile("antibiotics_522.json").readText(Charsets.UTF_8)
        assertTrue("antibiotics_522.json contains airassistant", !raw.lowercase().contains("airassistant"))
        val root = parseJsonObj(raw)
        val issues = mutableListOf<String>()

        val nosologies = root.objList("nosologies")
        val seenNos = mutableSetOf<String>()
        for ((i, n) in nosologies.withIndex()) {
            val id = n.str("id")
            if (id.isBlank() || !seenNos.add(id)) issues.add("nosology[$i]: bad/duplicate id '$id'")
            if (n.str("name").isBlank()) issues.add("nosology $id: blank name")
            if (n.str("category").isBlank()) issues.add("nosology $id: blank category")
            val variants = n.objList("variants")
            if (variants.isEmpty()) {
                issues.add("nosology $id: missing variants")
            } else {
                for ((j, v) in variants.withIndex()) {
                    if (v.str("empirical_first_line").isBlank()) {
                        issues.add("nosology $id variant[$j]: blank empirical_first_line")
                    }
                }
            }
        }

        val drugs = root.objList("drugs_calculator_db")
        val seenDrugs = mutableSetOf<String>()
        for ((i, d) in drugs.withIndex()) {
            val id = d.str("id")
            if (id.isBlank() || !seenDrugs.add(id)) issues.add("drug[$i]: bad/duplicate id '$id'")
            if (d.str("name").isBlank()) issues.add("drug $id: blank name")
            if (d.str("adult_standard_dose").isBlank()) issues.add("drug $id: blank adult_standard_dose")
            val renal = d.str("renal_adjustment")
            if (renal.isNotBlank()) {
                for (gfr in listOf(5.0, 15.0, 25.0, 40.0, 55.0, 90.0)) {
                    try {
                        extractMatchedRenalRegimen(renal, gfr)
                    } catch (e: Throwable) {
                        issues.add("drug $id renal gfr=$gfr: EXCEPTION ${e.message}")
                    }
                }
            }
        }

        @Suppress("UNCHECKED_CAST")
        val app7 = root["resistance_determinants_app7"] as? Map<String, Any?> ?: emptyMap()
        for (groupKey in listOf("gram_positive", "gram_negative")) {
            val arr = app7.objList(groupKey)
            for ((i, r) in arr.withIndex()) {
                val gen = r.str("genotype")
                if (gen.isBlank()) issues.add("app7 $groupKey[$i]: blank genotype")
                if ((r["resistant_to"] as? List<*>)?.isEmpty() != false) issues.add("app7 $gen: empty resistant_to")
                if ((r["possible_abx"] as? List<*>)?.isEmpty() != false) issues.add("app7 $gen: empty possible_abx")
            }
        }

        println("=== ANTIBIOTICS 522 AUDIT: ${nosologies.size} nosologies, ${drugs.size} drugs, ${issues.size} issues ===")
        issues.forEach { println("ISSUE: $it") }
        assertTrue("Antibiotics audit found ${issues.size} issues:\n${issues.joinToString("\n")}", issues.isEmpty())
    }

    @Test
    fun auditAllSimplifiedAbxBuilderMatrix() {
        val emptyDb = AntibioticsKnowledgeBase(
            version = "audit",
            reserveRule = "Согласование по п. 2 Приказа № 522",
            reserveAntibiotics = listOf("Меропенем", "Имипенем/циластатин", "Цефепим", "Линезолид"),
            organizationalRules = emptyList(),
            stepDownCriteria = emptyList(),
            respDurationRules = "",
            respClinicalStabilityRequired = "",
            efficacyEvaluationWindow = "",
            procalcitoninGuidance = emptyList(),
            eucastS = "",
            eucastI = "",
            eucastR = "",
            microbiologyRules = MicrobiologyRulesData("", "", "", "", "", ""),
            nosologies = emptyList(),
            antifungals = emptyList(),
            pap = PapReferenceData("", "", "", "", "", emptyList(), emptyList(), emptyList(), emptyList(), null),
            drugs = emptyList(),
            renalHepaticSummary = RenalHepaticSummaryData("", "", emptyList(), emptyList(), "", emptyList(), "", emptyList()),
            forbiddenCombinations = emptyList(),
            crossAllergyRules = listOf("Правило перекрёстной аллергии 1", "Правило перекрёстной аллергии 2"),
            typicalPrescribingErrors = emptyList(),
            resistanceApp7 = ResistanceApp7Data("Прил. 7", "", emptyList())
        )
        var combos = 0
        for ((area, _) in ABX_AREA_OPTIONS) {
            for (ped in listOf(false, true)) {
                for (hosp in listOf(false, true)) {
                    for (allergy in listOf(0, 1, 2)) {
                        val res = buildSimplifiedAbxRegimen(
                            db = emptyDb,
                            selectedAreas = listOf(area),
                            isPediatric = ped,
                            isHospital = hosp,
                            riskIcu = false,
                            riskPriorAbx = false,
                            riskMrsa = false,
                            riskEsbl = false,
                            riskPseudo = false,
                            needSourceControl = false,
                            selectedGenotypes = emptyList(),
                            allergyMode = allergy,
                            gfr = 75.0
                        )
                        assertTrue("Empty firstLine for $area ped=$ped hosp=$hosp allergy=$allergy", res.firstLine.isNotEmpty())
                        assertTrue("Empty alternatives for $area ped=$ped hosp=$hosp allergy=$allergy", res.alternatives.isNotEmpty())
                        val firstText = res.firstLine.joinToString(" ")
                        val altText = res.alternatives.joinToString(" ")
                        assertTrue("Missing dose unit in firstLine for $area ped=$ped hosp=$hosp allergy=$allergy: $firstText", firstText.contains("мг") || firstText.contains(" г"))
                        assertTrue("Missing dose unit in alternatives for $area ped=$ped hosp=$hosp allergy=$allergy: $altText", altText.contains("мг") || altText.contains(" г"))
                        combos++
                    }
                }
            }
        }
        println("=== SIMPLIFIED ABX MATRIX: $combos combinations, 0 issues ===")
    }
}
