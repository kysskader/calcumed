package by.med.vncalculator

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.*

data class MedicalCalcSpecialty(
    val id: String,
    val name: String,
    val formulaCount: Int
)

data class MedicalCalcInput(
    val key: String,
    val label: String,
    val unit: String,
    val type: String, // "number", "enum", "boolean"
    val enumValues: List<String> = emptyList(),
    val valueLabels: Map<String, String> = emptyMap(),
    val defaultValue: String? = null,
    val help: String = "",
    val visibleIf: String = "",
    val optional: Boolean = false,
    val sharedKey: String = "",
    val unitRef: String = "",
    val min: Double? = null,
    val max: Double? = null
)

data class MedicalCalcTab(
    val id: String,
    val label: String,
    val description: String = ""
)

data class UnitOptionDef(
    val key: String,
    val label: String,
    val factorToBase: Double,
    val precision: Int,
    val isReciprocal60: Boolean = false
)

data class UnitGroupDef(
    val id: String,
    val name: String,
    val baseUnitKey: String,
    val units: List<UnitOptionDef>
) {
    fun findUnitByKey(key: String?): UnitOptionDef? =
        if (key.isNullOrBlank()) null else units.firstOrNull { it.key == key }

    fun findUnitByLabel(label: String): UnitOptionDef? {
        val norm = label.trim().lowercase()
        if (norm.isEmpty()) return units.firstOrNull { it.key == baseUnitKey } ?: units.firstOrNull()
        return units.firstOrNull { it.label.trim().lowercase() == norm }
            ?: units.firstOrNull { norm.contains(it.label.trim().lowercase()) || it.label.trim().lowercase().contains(norm) }
            ?: units.firstOrNull { it.key == baseUnitKey }
            ?: units.firstOrNull()
    }

    fun convert(value: Double, fromKey: String, toKey: String): Double {
        if (fromKey == toKey) return value
        val from = findUnitByKey(fromKey) ?: return value
        val to = findUnitByKey(toKey) ?: return value
        val baseVal = if (from.isReciprocal60) {
            if (value == 0.0) 0.0 else 60.0 / value
        } else value * from.factorToBase
        return if (to.isReciprocal60) {
            if (baseVal == 0.0) 0.0 else 60.0 / baseVal
        } else {
            if (to.factorToBase == 0.0) baseVal else baseVal / to.factorToBase
        }
    }
}

data class SharedIndicatorDef(
    val key: String,
    val label: String,
    val unit: String,
    val unitRef: String = "",
    val aliases: List<String> = emptyList()
)

data class InfusomatDilution(
    val label: String,
    val amount: Double,
    val volMl: Double,
    val pct: Double = 0.0,
    val ampMl: Double = 0.0
)

data class InfusomatPresetDef(
    val id: String,
    val name: String,
    val defaultAmount: Double,
    val amountKind: String,
    val defaultVolMl: Double,
    val doseUnit: String,
    val rangeText: String,
    val diluent: String,
    val defaultPct: Double = 0.0,
    val defaultAmpMl: Double = 0.0,
    val defaultDose: Double = 0.0,
    val quickDilutions: List<InfusomatDilution> = emptyList()
)

data class MedicalCalculatorDef(
    val id: String,
    val name: String,
    val shortName: String = "",
    val iconKey: String = "",
    val cardSubtitle: String = "",
    val specialty: String,
    val categoryId: String,
    val population: String,
    val sourceProtocol: String,
    val description: String,
    val whenToUse: String = "",
    val clinicalPearls: String = "",
    val limitations: String = "",
    val relatedCalculators: List<String> = emptyList(),
    val defaultTab: String = "",
    val tabs: List<MedicalCalcTab> = emptyList(),
    val inputs: List<MedicalCalcInput>,
    val drugPresets: List<InfusomatPresetDef> = emptyList(),
    val formulaText: String,
    val resultUnit: String,
    val interpretationLines: List<String>,
    val referenceGuide: String
) {
    val displayShortName: String get() = shortName.ifBlank { name }
}

data class UnitConverterDef(
    val id: String,
    val name: String,
    val formula: String,
    val forwardLabel: String,
    val reverseLabel: String
)

data class MedicalCalculatorsDb(
    val version: String,
    val specialties: List<MedicalCalcSpecialty>,
    val formulas: List<MedicalCalculatorDef>,
    val converters: List<UnitConverterDef>,
    val unitGroups: Map<String, UnitGroupDef> = emptyMap(),
    val sharedIndicators: Map<String, SharedIndicatorDef> = emptyMap()
)

data class MedicalCalcOutput(
    val primaryValue: String,
    val unit: String,
    val details: String = "",
    val interpretation: String = "",
    val isWarning: Boolean = false
)

object MedicalCalculatorsEngine {

    private fun JSONObject.optInterpretationLines(): List<String> {
        val raw = opt("interpretation") ?: return emptyList()
        return when (raw) {
            is String -> if (raw.isBlank()) emptyList() else listOf(raw.trim())
            is JSONArray -> List(raw.length()) { i ->
                val el = raw.opt(i)
                when (el) {
                    is JSONObject -> {
                        val head = el.optString("label", el.optString("range", el.optString("threshold", ""))).trim()
                        val meaning = el.optString("meaning", el.optString("interpretation", el.optString("note", ""))).trim()
                        val action = el.optString("clinical_action", "").trim()
                        buildString {
                            if (head.isNotBlank()) append(head)
                            if (meaning.isNotBlank() && !meaning.equals(head, ignoreCase = true)) {
                                if (isNotEmpty()) append(" — ")
                                append(meaning)
                            }
                            if (action.isNotBlank()) {
                                if (isNotEmpty()) append("\n   → ")
                                append(action)
                            }
                        }
                    }
                    else -> el?.toString()?.trim().orEmpty()
                }
            }.filter { it.isNotBlank() }
            is JSONObject -> raw.keys().asSequence().map { k ->
                "$k: ${raw.optString(k, "")}".trim()
            }.toList()
            else -> emptyList()
        }
    }

    private fun converterLabels(id: String): Pair<String, String> = when (id) {
        "creatinine_conv" -> "мкмоль/л" to "мг/дл"
        "bilirubin_conv" -> "мкмоль/л" to "мг/дл"
        "triglycerides_conv" -> "ммоль/л" to "мг/дл"
        "albumin_conv" -> "г/л" to "г/дл"
        "urea_bun_conv" -> "Мочевина (ммоль/л)" to "BUN (мг/дл)"
        else -> "Вход" to "Выход"
    }

    fun loadMedicalCalculators(context: Context): MedicalCalculatorsDb? = runCatching {
        val raw = context.assets.open("medical_calculators.json").bufferedReader().use { it.readText() }
        val root = JSONObject(raw)
        val meta = root.optJSONObject("metadata")
        val specArr = root.optJSONArray("specialties") ?: JSONArray()
        val specialties = List(specArr.length()) { i ->
            val o = specArr.getJSONObject(i)
            MedicalCalcSpecialty(
                id = o.optString("id", "spec_$i"),
                name = o.optString("name", ""),
                formulaCount = o.optInt("formulas_count", o.optInt("formula_count", 0))
            )
        }
        val fArr = root.optJSONArray("formulas") ?: JSONArray()
        val formulas = List(fArr.length()) { i ->
            val o = fArr.getJSONObject(i)
            val iArr = o.optJSONArray("inputs") ?: JSONArray()
            val inputs = List(iArr.length()) { j ->
                val io = iArr.getJSONObject(j)
                val vArr = io.optJSONArray("values")
                val vals = if (vArr != null) List(vArr.length()) { k -> vArr.opt(k)?.toString().orEmpty() } else emptyList()
                val vlObj = io.optJSONObject("value_labels")
                val valueLabels = buildMap {
                    if (vlObj != null) {
                        vlObj.keys().forEach { k -> put(k, vlObj.optString(k, k)) }
                    }
                }
                val defRaw = if (io.has("default") && !io.isNull("default")) io.opt("default")?.toString() else null
                MedicalCalcInput(
                    key = io.optString("key", "p_$j"),
                    label = io.optString("label", io.optString("key", "")),
                    unit = io.optString("unit", ""),
                    type = io.optString("type", "number"),
                    enumValues = vals,
                    valueLabels = valueLabels,
                    defaultValue = defRaw,
                    help = io.optString("help", ""),
                    visibleIf = io.optString("visible_if", ""),
                    optional = io.optBoolean("optional", false),
                    sharedKey = io.optString("shared_key", ""),
                    unitRef = io.optString("unit_ref", ""),
                    min = if (io.has("min") && !io.isNull("min")) io.optDouble("min") else null,
                    max = if (io.has("max") && !io.isNull("max")) io.optDouble("max") else null
                )
            }
            val tabsArr = o.optJSONArray("tabs")
            val tabs = if (tabsArr != null) List(tabsArr.length()) { t ->
                val to = tabsArr.getJSONObject(t)
                MedicalCalcTab(
                    id = to.optString("id", ""),
                    label = to.optString("label", ""),
                    description = to.optString("description", "")
                )
            } else emptyList()
            val refRaw = o.opt("reference_guide")
            val refStr = when (refRaw) {
                is String -> refRaw
                is JSONArray -> List(refRaw.length()) { k -> refRaw.optString(k, "") }.filter { it.isNotBlank() }.joinToString("\n• ", prefix = "• ")
                is JSONObject -> refRaw.keys().asSequence().joinToString("\n") { k -> "$k: ${refRaw.optString(k, "")}" }
                else -> ""
            }
            val presetsArr = o.optJSONArray("drug_presets")
            val drugPresets = if (presetsArr != null) List(presetsArr.length()) { p ->
                val po = presetsArr.getJSONObject(p)
                val qdArr = po.optJSONArray("quick_dilutions")
                val qdList = if (qdArr != null) List(qdArr.length()) { q ->
                    val qo = qdArr.getJSONObject(q)
                    InfusomatDilution(
                        label = qo.optString("label", ""),
                        amount = qo.optDouble("amount", 0.0),
                        volMl = qo.optDouble("vol_ml", 50.0),
                        pct = qo.optDouble("pct", 0.0),
                        ampMl = qo.optDouble("amp_ml", 0.0)
                    )
                } else emptyList()
                InfusomatPresetDef(
                    id = po.optString("id", ""),
                    name = po.optString("name", ""),
                    defaultAmount = po.optDouble("default_amount", 0.0),
                    amountKind = po.optString("amount_kind", "mg"),
                    defaultVolMl = po.optDouble("default_vol_ml", 50.0),
                    doseUnit = po.optString("dose_unit", "mcg_kg_min"),
                    rangeText = po.optString("range_text", ""),
                    diluent = po.optString("diluent", ""),
                    defaultPct = po.optDouble("default_pct", 0.0),
                    defaultAmpMl = po.optDouble("default_amp_ml", 0.0),
                    defaultDose = po.optDouble("default_dose", po.optDouble("min_dose", 0.0)),
                    quickDilutions = qdList
                )
            } else emptyList()
            val relArr = o.optJSONArray("related_calculators")
            val relatedCalcs = if (relArr != null) List(relArr.length()) { r -> relArr.optString(r, "") }.filter { it.isNotBlank() } else emptyList()
            fun JSONObject.flexField(key: String): String = when (val raw = opt(key)) {
                is String -> raw.trim()
                is JSONArray -> List(raw.length()) { k -> raw.optString(k, "").trim() }.filter { it.isNotBlank() }.joinToString("\n• ", prefix = "• ")
                else -> ""
            }
            MedicalCalculatorDef(
                id = o.optString("id", "calc_$i"),
                name = o.optString("name", ""),
                shortName = o.optString("short_name", ""),
                iconKey = o.optString("icon_key", ""),
                cardSubtitle = o.optString("card_subtitle", ""),
                specialty = o.optString("specialty", "Прочее"),
                categoryId = o.optString("category_id", "icu_resuscitation").ifBlank { "icu_resuscitation" },
                population = o.optString("population", "adults"),
                sourceProtocol = o.optString("source_protocol", ""),
                description = o.optString("description", ""),
                whenToUse = o.flexField("when_to_use"),
                clinicalPearls = o.flexField("clinical_pearls"),
                limitations = o.flexField("limitations"),
                relatedCalculators = relatedCalcs,
                defaultTab = o.optString("default_tab", ""),
                tabs = tabs,
                inputs = inputs,
                drugPresets = drugPresets,
                formulaText = o.optString("formula_text", ""),
                resultUnit = o.optString("result_unit", ""),
                interpretationLines = o.optInterpretationLines(),
                referenceGuide = refStr
            )
        }
        val cArr = root.optJSONArray("unit_conversions") ?: root.optJSONArray("unit_converters") ?: JSONArray()
        val converters = List(cArr.length()) { i ->
            val o = cArr.getJSONObject(i)
            val id = o.optString("id", "conv_$i")
            val (fl, rl) = converterLabels(id)
            UnitConverterDef(
                id = id,
                name = o.optString("name", ""),
                formula = o.optString("formula", ""),
                forwardLabel = fl,
                reverseLabel = rl
            )
        }
        val ugObj = root.optJSONObject("unit_conversions")
        val unitGroups = buildMap {
            if (ugObj != null) {
                ugObj.keys().forEach { gId ->
                    val go = ugObj.optJSONObject(gId) ?: return@forEach
                    val baseKey = go.optString("base_unit", "")
                    val unitsObj = go.optJSONObject("units") ?: return@forEach
                    val opts = mutableListOf<UnitOptionDef>()
                    unitsObj.keys().forEach { uKey ->
                        val uo = unitsObj.optJSONObject(uKey) ?: return@forEach
                        val isRecip = uo.optString("to_base", "").contains("60.0 / x")
                        opts.add(
                            UnitOptionDef(
                                key = uKey,
                                label = uo.optString("label", uKey),
                                factorToBase = uo.optDouble("factor_to_base", 1.0),
                                precision = uo.optInt("precision", 2),
                                isReciprocal60 = isRecip
                            )
                        )
                    }
                    if (opts.isNotEmpty()) {
                        put(gId, UnitGroupDef(gId, go.optString("name", gId), baseKey, opts))
                    }
                }
            }
        }
        val sdObj = meta?.optJSONObject("shared_indicators_dictionary")
        val sharedIndicators = buildMap {
            if (sdObj != null) {
                sdObj.keys().forEach { sKey ->
                    val so = sdObj.optJSONObject(sKey) ?: return@forEach
                    val aliasesArr = so.optJSONArray("aliases")
                    val aliases = buildList {
                        if (aliasesArr != null) {
                            for (ai in 0 until aliasesArr.length()) {
                                val a = aliasesArr.optString(ai).trim()
                                if (a.isNotEmpty()) add(a)
                            }
                        }
                    }
                    put(
                        sKey,
                        SharedIndicatorDef(
                            key = sKey,
                            label = so.optString("label", sKey),
                            unit = so.optString("unit", ""),
                            unitRef = so.optString("unit_ref", ""),
                            aliases = aliases
                        )
                    )
                }
            }
        }
        MedicalCalculatorsDb(
            version = meta?.optString("version", "2.1") ?: "2.1",
            specialties = specialties,
            formulas = formulas,
            converters = converters,
            unitGroups = unitGroups,
            sharedIndicators = sharedIndicators
        )
    }.getOrNull()

    data class LabConvertParam(
        val id: String,
        val name: String,
        val unitA: String,
        val unitB: String,
        val aToBFactor: Double,
        val note: String
    )

    val universalLabParams: List<LabConvertParam> = listOf(
        LabConvertParam("creatinine_conv", "Креатинин", "мкмоль/л", "мг/дл", 1.0 / 88.4, "мг/дл = мкмоль/л ÷ 88,4"),
        LabConvertParam("bilirubin_conv", "Билирубин", "мкмоль/л", "мг/дл", 1.0 / 17.1, "мг/дл = мкмоль/л ÷ 17,1"),
        LabConvertParam("glucose_conv", "Глюкоза", "ммоль/л", "мг/дл", 18.0182, "мг/дл = ммоль/л × 18,02"),
        LabConvertParam("cholesterol_conv", "Холестерин", "ммоль/л", "мг/дл", 38.67, "мг/дл = ммоль/л × 38,67"),
        LabConvertParam("triglycerides_conv", "Триглицериды", "ммоль/л", "мг/дл", 88.57, "мг/дл = ммоль/л × 88,57"),
        LabConvertParam("albumin_conv", "Альбумин", "г/л", "г/дл", 0.1, "г/дл = г/л ÷ 10"),
        LabConvertParam("urea_bun_conv", "Мочевина / BUN", "ммоль/л", "мг/дл BUN", 2.8, "BUN = мочевина × 2,8"),
        LabConvertParam("calcium_conv", "Кальций", "ммоль/л", "мг/дл", 4.008, "мг/дл = ммоль/л × 4,01"),
        LabConvertParam("iron_conv", "Железо", "мкмоль/л", "мкг/дл", 5.5845, "мкг/дл = мкмоль/л × 5,58"),
        LabConvertParam("uric_acid_conv", "Мочевая кислота", "мкмоль/л", "мг/дл", 1.0 / 59.48, "мг/дл = мкмоль/л ÷ 59,48")
    )

    fun convertMedicalUnit(converterId: String, value: Double, forward: Boolean): Pair<Double, String> {
        val param = universalLabParams.firstOrNull { it.id == converterId } ?: return value to ""
        return if (forward) (value * param.aToBFactor) to param.unitB
        else (value / param.aToBFactor) to param.unitA
    }

    private fun fmt(v: Double, dec: Int = 1): String {
        if (v.isNaN() || v.isInfinite()) return "—"
        return String.format("%.${dec}f", v).replace('.', ',')
    }

    private fun Map<String, String>.num(key: String): Double? =
        this[key]?.trim()?.replace(',', '.')?.toDoubleOrNull()

    private fun Map<String, String>.bool(key: String): Boolean =
        this[key]?.equals("true", ignoreCase = true) == true || this[key] == "1"

    private fun Map<String, String>.str(key: String, default: String = ""): String =
        this[key]?.trim().orEmpty().ifBlank { default }

    private fun isFemaleSex(v: Map<String, String>): Boolean =
        v.str("sex", "male").lowercase() == "female"

    fun evaluateMedicalCalculator(calcId: String, v: Map<String, String>): MedicalCalcOutput? {
        return when (calcId) {
            "ckd_epi_creatinine" -> {
                val age = v.num("age_years") ?: return null
                val scrRaw = v.num("creatinine_value") ?: return null
                if (age < 18 || scrRaw <= 0) return null
                val isFemale = isFemaleSex(v)
                val unit = v.str("creatinine_unit", "umol_L")
                val scrMgDl = if (unit == "mg_dL") scrRaw else scrRaw / 88.4
                val kappa = if (isFemale) 0.7 else 0.9
                val alpha = if (isFemale) -0.241 else -0.302
                val ratio = scrMgDl / kappa
                val gfr = 142.0 * min(ratio, 1.0).pow(alpha) * max(ratio, 1.0).pow(-1.200) * 0.9938.pow(age) * (if (isFemale) 1.012 else 1.0)
                val markers = v.bool("has_kidney_damage_markers")
                val stage = when {
                    gfr >= 90 -> if (markers) "ХБП С1 (≥ 90)" else "Норма (≥ 90; без маркеров — не ХБП)"
                    gfr >= 60 -> if (markers) "ХБП С2 (60–89)" else "Снижение незначительное (без маркеров — не ХБП)"
                    gfr >= 45 -> "ХБП С3а (45–59)"
                    gfr >= 30 -> "ХБП С3б (30–44)"
                    gfr >= 15 -> "ХБП С4 (15–29)"
                    else -> "ХБП С5 (< 15)"
                }
                MedicalCalcOutput(fmt(gfr, 1), "мл/мин/1,73 м²", "SCr: ${fmt(scrMgDl, 2)} мг/дл", stage, gfr < 45)
            }
            "jelliffe_1973_aki" -> {
                val age = v.num("age_years") ?: return null
                val scrRaw = v.num("creatinine_value") ?: return null
                if (age <= 0 || scrRaw <= 0) return null
                val isFemale = isFemaleSex(v)
                val unit = v.str("creatinine_unit", "umol_L")
                val scrMgDl = if (unit == "mg_dL") scrRaw else scrRaw / 88.4
                val base = (98.0 - 0.8 * (age - 20.0)) / scrMgDl * (if (isFemale) 0.9 else 1.0)
                val w = v.num("weight_kg")
                val h = v.num("height_cm")
                val detail = if (w != null && h != null && w > 0 && h > 0) {
                    val bsa = sqrt((h * w) / 3600.0)
                    "ППТ (Мостеллер): ${fmt(bsa, 2)} м² • с поправкой на ППТ: ${fmt(base * bsa / 1.73, 1)} мл/мин"
                } else "При стандартной ППТ 1,73 м²"
                val interp = if (base < 30) "Тяжёлое снижение клиренса при ОПП — коррекция доз!" else if (base < 60) "Умеренное снижение клиренса" else "Удовлетворительный клиренс"
                MedicalCalcOutput(fmt(max(base, 0.0), 1), "мл/мин/1,73 м²", detail, interp, base < 30)
            }
            "mdrd_gfr" -> {
                val age = v.num("age_years") ?: return null
                val scrUmol = v.num("creatinine_umol_l") ?: return null
                if (age <= 0 || scrUmol <= 0) return null
                val scrMgDl = scrUmol / 88.4
                val isFemale = isFemaleSex(v)
                val gfr = 175.0 * scrMgDl.pow(-1.154) * age.pow(-0.203) * (if (isFemale) 0.742 else 1.0)
                MedicalCalcOutput(fmt(gfr, 1), "мл/мин/1,73 м²", "Предпочтительнее CKD-EPI 2021 при СКФ > 60", if (gfr < 60) "Снижение СКФ (< 60)" else "СКФ ≥ 60", gfr < 45)
            }
            "rehberg_tareev_clearance" -> {
                val uc = v.num("urine_creatinine") ?: return null
                val sc = v.num("serum_creatinine") ?: return null
                val uv = v.num("urine_volume_ml") ?: return null
                val mins = v.num("collection_minutes") ?: 1440.0
                if (sc <= 0 || mins <= 0) return null
                val ccr = (uc / sc) * (uv / mins)
                val interp = when {
                    ccr < 15 -> "Терминальная ХБП (< 15)"
                    ccr < 30 -> "Выраженное снижение (15–29)"
                    ccr < 60 -> "Умеренное снижение (30–59)"
                    else -> "Норма / незначительное снижение (≥ 60)"
                }
                MedicalCalcOutput(fmt(ccr, 1), "мл/мин", "Диурез: ${fmt(uv / mins, 2)} мл/мин", interp, ccr < 45)
            }
            "renal_maintenance_dose_post93" -> {
                val ccr = v.num("patient_ccr") ?: return null
                val load = v.num("loading_dose_mg") ?: return null
                val norm = v.num("normal_ccr") ?: 100.0
                if (norm <= 0) return null
                val maint = load * (0.33 + 0.67 * (ccr / norm).coerceIn(0.0, 1.5))
                MedicalCalcOutput(fmt(maint, 0), "мг каждые 12 ч", "Первая (нагрузочная) доза остаётся полной: ${fmt(load, 0)} мг", "Ориентировочная поддерживающая доза", ccr < 30)
            }
            "neurogenic_bladder_qol" -> {
                val qs = (1..8).map { v.num("q$it") }
                if (qs.all { it != null }) {
                    val d1 = (qs[0]!! + qs[1]!!)
                    val d2 = (qs[2]!! + qs[3]!!)
                    val d3 = (qs[4]!! + qs[5]!!)
                    val d4 = (qs[6]!! + qs[7]!!)
                    val total = (d1 + d2 + d3 + d4) / 4.0
                    MedicalCalcOutput(
                        primaryValue = fmt(total, 2),
                        unit = "балла (0–8)",
                        details = "Ограничения: ${fmt(d1, 0)}/8 • Эмоции: ${fmt(d2, 0)}/8\nСоциум: ${fmt(d3, 0)}/8 • Дискомфорт и сон: ${fmt(d4, 0)}/8",
                        interpretation = when {
                            total <= 1.5 -> "Норма или минимальное снижение качества жизни"
                            total < 3.0 -> "Умеренное влияние на качество жизни"
                            else -> "Выраженное снижение качества жизни — пересмотр терапии!"
                        },
                        isWarning = total >= 3.0
                    )
                } else {
                    val d1 = v.num("d1_sum") ?: return null
                    val d2 = v.num("d2_sum") ?: return null
                    val d3 = v.num("d3_sum") ?: return null
                    val d4 = v.num("d4_sum") ?: return null
                    val total = (d1 + d2 + d3 + d4) / 4.0
                    MedicalCalcOutput(fmt(total, 2), "балла", "Сумма доменов: ${fmt(d1 + d2 + d3 + d4, 1)}", if (total >= 3.0) "Выраженное снижение качества жизни" else "Умеренное/низкое влияние на КЖ", total >= 3.0)
                }
            }
            "water_deficit_randall_no_bleeding" -> {
                val ht = v.num("ht") ?: return null
                val w = v.num("weight_kg") ?: return null
                val deficit = (1.0 - 40.0 / ht) * 0.2 * w
                MedicalCalcOutput(fmt(max(deficit, 0.0), 2), "л", "ОЦВ = 20 % массы тела (норма Ht 40 %)", if (deficit > 2.0) "Выраженный дефицит воды — показана инфузия" else "Умеренный/минимальный дефицит", deficit > 2.0)
            }
            "water_deficit_with_bleeding" -> {
                val w = v.num("weight_kg") ?: return null
                val na = v.num("na_plasma") ?: return null
                val deficit = ((na - 142.0) / 142.0) * 0.6 * w
                MedicalCalcOutput(fmt(max(deficit, 0.0), 2), "л", "Расчёт по гипернатриемии (цель Na 142 ммоль/л)", if (deficit > 2.0) "Значимый дефицит свободной воды" else "Дефицит невелик", deficit > 2.0)
            }
            "hyperhydration_fluid_balance" -> {
                val w = v.num("weight_kg") ?: return null
                val d = v.num("diuresis_ml") ?: return null
                val t = v.num("temp_c") ?: 36.6
                val fever = max(0.0, t - 37.0) * 100.0
                val insensible = 10.0 * w + fever
                val target = d + insensible
                MedicalCalcOutput(fmt(target, 0), "мл/сут", "Неощутимые потери + лихорадка: ${fmt(insensible, 0)} мл", "Ограничить суточное введение до указанного объёма", target < 1000)
            }
            "sodium_deficit_hyponatremia" -> {
                val w = v.num("weight_kg") ?: return null
                val naTarget = v.num("na_target") ?: return null
                val naCur = v.num("na_current") ?: return null
                val k = if (isFemaleSex(v)) 0.5 else 0.6
                val def = k * w * (naTarget - naCur)
                MedicalCalcOutput(fmt(max(def, 0.0), 0), "ммоль Na⁺", "≈ ${fmt(max(def, 0.0) / 0.154, 0)} мл 0,9% NaCl или ${fmt(max(def, 0.0) / 0.513, 0)} мл 3% NaCl", "Скорость коррекции ≤ 8–10 ммоль/л за 24 ч (риск ОДМ)!", naCur < 125)
            }
            "nacl_volume_hypochloremia" -> {
                val cl = v.num("cl_plasma") ?: return null
                val w = v.num("weight_kg") ?: return null
                val defMmol = (103.0 - cl) * 0.2 * w
                val liters = defMmol / 154.0
                MedicalCalcOutput(fmt(max(liters, 0.0), 2), "л 0,9% NaCl", "Дефицит Cl⁻: ${fmt(max(defMmol, 0.0), 0)} ммоль", if (cl < 90) "Выраженная гипохлоремия" else "Лёгкая/умеренная гипохлоремия", cl < 90)
            }
            "hcl_volume_alkalosis" -> {
                val be = v.num("be_excess") ?: return null
                val w = v.num("weight_kg") ?: return null
                val liters = (0.2 * w * be) / 100.0
                MedicalCalcOutput(fmt(max(liters, 0.0), 2), "л 0,1 н HCl", "Только в центральную вену под контролем КОС!", "Вводить медленно (риск гемолиза/ацидоза)", true)
            }
            "bicarbonate_acidosis" -> {
                val be = abs(v.num("be_abs") ?: return null)
                val w = v.num("weight_kg") ?: return null
                val ph = v.num("ph") ?: 7.2
                val mmol = 0.3 * w * be
                val ml4 = mmol / 0.5 // 4.2% NaHCO3 ~ 0.5 mmol/ml
                MedicalCalcOutput(fmt(mmol, 0), "ммоль NaHCO₃", "≈ ${fmt(ml4, 0)} мл 4,2% NaHCO₃ (часто вводят ½ дозы с контролем КЩС)", if (ph < 7.15) "Тяжёлый ацидоз (pH < 7,15)" else "Осторожно: коррекция при pH < 7,1–7,2", ph < 7.15)
            }
            "anion_gap_and_corrected" -> {
                val na = v.num("na") ?: return null
                val cl = v.num("cl") ?: return null
                val hco3 = v.num("hco3") ?: return null
                val alb = v.num("albumin_g_l") ?: 40.0
                val ag = na - (cl + hco3)
                val agCorr = ag + 0.25 * (40.0 - alb)
                val interp = when {
                    agCorr > 16 -> "Высокий анионный промежуток (лактатацидоз, кетоацидоз, ОПН, токсины)"
                    agCorr < 8 -> "Сниженный АП (гипоальбуминемия, парапротеинемия)"
                    else -> "Нормальный анионный промежуток (8–16 ммоль/л)"
                }
                MedicalCalcOutput(fmt(agCorr, 1), "ммоль/л (корр.)", "Некорригированный АП: ${fmt(ag, 1)} ммоль/л", interp, agCorr > 16)
            }
            "plasma_osmolarity_and_gap" -> {
                val na = v.num("na") ?: return null
                val k = v.num("k") ?: 4.0
                val glu = v.num("glucose") ?: return null
                val urea = v.num("urea") ?: return null
                val meas = v.num("measured_osm")
                val osm = 2.0 * (na + k) + glu + urea
                val gapStr = if (meas != null && meas > 0) " • Осмолярный разрыв: ${fmt(meas - osm, 1)} мОсм/л" else ""
                val isHigh = osm > 295 || osm < 275 || (meas != null && (meas - osm) > 10)
                val interp = when {
                    meas != null && (meas - osm) > 10 -> "Повышенный осмолярный разрыв (> 10): исключить метанол/этиленгликоль!"
                    osm > 295 -> "Гиперосмолярность (> 295)"
                    osm < 275 -> "Гипоосмолярность (< 275)"
                    else -> "Нормальная осмолярность (275–295 мОсм/л)"
                }
                MedicalCalcOutput(fmt(osm, 1), "мОсм/л", "Расчёт: 2(Na+K)+глюкоза+мочевина$gapStr", interp, isHigh)
            }
            "ibw_safe_ivl" -> {
                val h = v.num("height_cm") ?: return null
                val isFemale = isFemaleSex(v)
                val ibw = (if (isFemale) 45.5 else 50.0) + 0.91 * (h - 152.4)
                val vt6 = ibw * 6.0
                val vt8 = ibw * 8.0
                MedicalCalcOutput(fmt(max(ibw, 0.0), 1), "кг (ИМТ)", "ДО 6 мл/кг: ${fmt(vt6, 0)} мл • 8 мл/кг: ${fmt(vt8, 0)} мл", "Протективная ИВЛ (ОРДС): целевой ДО 6 мл/кг ИМТ", false)
            }
            "pbw_nivl" -> {
                val h = v.num("height_cm") ?: return null
                val isFemale = isFemaleSex(v)
                val pbw = (if (isFemale) 45.5 else 50.0) + 0.91 * (h - 152.4)
                MedicalCalcOutput(fmt(max(pbw, 0.0), 1), "кг (ДМТ)", "Ориентир ДО при НИВЛ (6–8 мл/кг): ${fmt(pbw * 6, 0)}–${fmt(pbw * 8, 0)} мл", "Используется для настройки режимов НИВЛ", false)
            }
            "lorentz_ideal_weight_and_mmt" -> {
                val h = v.num("height_cm") ?: return null
                val isFemale = isFemaleSex(v)
                val actW = v.num("actual_weight_kg") ?: 70.0
                val idw = if (isFemale) (h - 100.0) - (h - 150.0) / 2.0 else (h - 100.0) - (h - 150.0) / 4.0
                val mmt = idw + 0.25 * (actW - idw)
                MedicalCalcOutput(fmt(max(idw, 0.0), 1), "кг (Лоренц)", "Метаболическая масса тела (ММТ): ${fmt(max(mmt, 0.0), 1)} кг", "При ожирении расчёт калорийности ведётся по ММТ", false)
            }
            "aptt_ratio_heparin" -> {
                val p = v.num("aptt_patient") ?: return null
                val c = v.num("aptt_control") ?: return null
                if (c <= 0) return null
                val r = p / c
                val interp = when {
                    r < 1.5 -> "Ниже терапевтического диапазона — повысить скорость НФГ"
                    r <= 2.5 -> "Целевой терапевтический диапазон (1,5–2,5)"
                    else -> "Выше цели (> 2,5) — риск кровотечения, снизить/остановить НФГ"
                }
                MedicalCalcOutput(fmt(r, 2), "R(АЧТВ)", "Пациент / контроль", interp, r > 2.5 || r < 1.5)
            }
            "parkland_baxter_burns" -> {
                val w = v.num("weight_kg") ?: return null
                val tbsa = v.num("burn_area_pct") ?: return null
                val age50 = v.bool("age_over_50")
                val inh = v.bool("inhalation_or_electro")
                val coef = if (age50 || inh) 4.0 else 3.0 // 4 мл/кг/% при тяжёлых/ингаляционных/электроожогах
                val total = coef * w * tbsa
                MedicalCalcOutput(fmt(total, 0), "мл / 24 ч", "Первые 8 ч: ${fmt(total / 2, 0)} мл (${fmt(total / 16, 0)} мл/ч) • Следующие 16 ч: ${fmt(total / 2, 0)} мл (${fmt(total / 32, 0)} мл/ч)", "Коэффициент ${fmt(coef, 0)} мл/кг/%. Контроль диуреза 0,5–1 мл/кг/ч", tbsa >= 20)
            }
            "evans_burn_pediatric" -> {
                val w = v.num("weight_kg") ?: return null
                val tbsa = v.num("burn_area_pct") ?: return null
                val total = 2.0 * w * min(tbsa, 50.0) + 100.0 * w
                MedicalCalcOutput(fmt(total, 0), "мл / 24 ч", "½ объёма в первые 8 ч: ${fmt(total / 2, 0)} мл", "Учёт потолка площади 50 % + физиологическая потребность", tbsa >= 15)
            }
            "post_shock_burn_maintenance" -> {
                val deep = v.num("deep_burn_pct") ?: 0.0
                val sup = v.num("superficial_burn_pct") ?: 0.0
                val w = v.num("weight_kg") ?: return null
                val vol = 30.0 * w + (2.0 * deep + 1.0 * sup) * w
                MedicalCalcOutput(fmt(vol, 0), "мл/сут", "Физиол. потребность + потери через рану", "Ориентировочный суточный объём после выхода из шока", false)
            }
            "frank_index_itp" -> {
                val sup = v.num("superficial_pct") ?: 0.0
                val deep = v.num("deep_pct") ?: 0.0
                val inh = v.num("inhalation_severity") ?: 0.0
                val agg = v.num("aggravating_factors_count") ?: 0.0
                val itp = sup * 1.0 + deep * 3.0 + inh + agg * 10.0
                val interp = when {
                    itp < 30 -> "Прогноз благоприятный (< 30)"
                    itp <= 60 -> "Прогноз относительно благоприятный (30–60)"
                    itp <= 90 -> "Прогноз сомнительный (61–90)"
                    else -> "Прогноз неблагоприятный (> 90)"
                }
                MedicalCalcOutput(fmt(itp, 0), "ед.", "1% пов. = 1; 1% глуб. = 3; ИТ = ${fmt(inh, 0)}", interp, itp > 60)
            }
            "baux_index_burns" -> {
                val age = v.num("age_years") ?: return null
                val tbsa = v.num("burn_area_pct") ?: return null
                val inh = v.num("inhalation_severity") ?: 0.0
                val agg = v.num("aggravating_factors_count") ?: 0.0
                val baux = age + tbsa + (if (inh > 0) 17.0 else 0.0) + agg * 5.0
                val interp = when {
                    baux < 75 -> "Благоприятный прогноз (< 75)"
                    baux < 100 -> "Серьёзный прогноз (75–99)"
                    baux < 120 -> "Критический прогноз (100–119)"
                    else -> "Крайне тяжёлый прогноз (≥ 120)"
                }
                MedicalCalcOutput(fmt(baux, 0), "ед.", "Возраст + % ожога + ингаляционная травма (+17)", interp, baux >= 100)
            }
            "toronto_and_harris_benedict" -> {
                val isFemale = isFemaleSex(v)
                val w = v.num("weight_kg") ?: return null
                val h = v.num("height_cm") ?: return null
                val age = v.num("age_years") ?: return null
                val tbsa = v.num("burn_pct") ?: 0.0
                val ci = v.num("calories_intake") ?: 2000.0
                val t = v.num("temp_c") ?: 37.5
                val days = v.num("days_post_burn") ?: 3.0
                val hb = if (isFemale) 655.1 + 9.563 * w + 1.85 * h - 4.676 * age else 66.5 + 13.75 * w + 5.003 * h - 6.755 * age
                val toronto = -4343.0 + 10.5 * tbsa + 0.23 * ci + 0.84 * hb + 114.0 * t - 4.5 * days
                MedicalCalcOutput(fmt(max(toronto, hb), 0), "ккал/сут", "Харрис–Бенедикт (BMR): ${fmt(hb, 0)} ккал/сут", "Целевая суточная калорийность при ожогах (Торонто)", false)
            }
            "schofield_bmr" -> {
                val age = v.num("age_years") ?: return null
                val isFemale = isFemaleSex(v)
                val w = v.num("weight_kg") ?: return null
                val h = v.num("height_m") ?: 1.0
                val bmr = when {
                    age < 3 -> if (isFemale) 16.252 * w + 1023.2 * h - 413.5 else 0.167 * w + 1517.4 * h - 617.6
                    age < 10 -> if (isFemale) 16.969 * w + 161.8 * h + 371.2 else 19.59 * w + 130.3 * h + 414.9
                    age < 18 -> if (isFemale) 8.365 * w + 465.0 * h + 200.0 else 16.25 * w + 137.2 * h + 515.5
                    age < 30 -> if (isFemale) 14.818 * w + 486.6 else 15.057 * w + 692.2
                    age < 60 -> if (isFemale) 8.126 * w + 845.6 else 11.472 * w + 873.1
                    else -> if (isFemale) 9.082 * w + 658.5 else 11.711 * w + 587.7
                }
                MedicalCalcOutput(fmt(max(bmr, 0.0), 0), "ккал/сут", "Базальный обмен по Шофилду", "Умножить на фактор стресса/активности для расчёта потребности", false)
            }
            "qtc_bazett_framingham_fridericia" -> {
                val qt = v.num("qt_ms") ?: return null
                val rr = v.num("rr_sec") ?: return null
                if (rr <= 0) return null
                val bazett = qt / sqrt(rr)
                val frid = qt / rr.pow(1.0 / 3.0)
                val fram = qt + 154.0 * (1.0 - rr)
                val warn = bazett > 460
                val interp = when {
                    bazett > 500 -> "Высокий риск Torsades de Pointes (> 500 мс)!"
                    bazett > 460 -> "Удлинение QTc (> 460 мс)"
                    else -> "Нормальный QTc"
                }
                MedicalCalcOutput(fmt(bazett, 0), "мс (Базетт)", "Фредерик: ${fmt(frid, 0)} мс • Фремингем: ${fmt(fram, 0)} мс", interp, warn)
            }
            "lv_mass_and_index" -> {
                val ivs = v.num("ivsd_cm") ?: return null
                val lvidd = v.num("lvidd_cm") ?: return null
                val pwd = v.num("pwd_cm") ?: return null
                val h = v.num("height_m")
                val bsa = v.num("bsa_m2")
                val lvm = 0.8 * (1.04 * ((lvidd + ivs + pwd).pow(3) - lvidd.pow(3))) + 0.6
                val parts = mutableListOf<String>()
                if (bsa != null && bsa > 0) parts += "ИММЛЖ (ППТ): ${fmt(lvm / bsa, 1)} г/м²"
                if (h != null && h > 0) parts += "Индекс к росту^2,7: ${fmt(lvm / h.pow(2.7), 1)} г/м²·⁷"
                val warn = bsa != null && bsa > 0 && (lvm / bsa) > 115
                MedicalCalcOutput(fmt(lvm, 0), "г (ММЛЖ)", parts.joinToString(" • "), "ГЛЖ: > 115 г/м² (муж), > 95 г/м² (жен)", warn)
            }
            "cornell_voltage_and_product" -> {
                val sv3 = v.num("sv3_mm") ?: return null
                val ravl = v.num("ravl_mm") ?: return null
                val qrs = v.num("qrs_ms") ?: 90.0
                val volt = sv3 + ravl
                val prod = volt * qrs
                val warn = prod > 2440 || volt > 28
                MedicalCalcOutput(fmt(prod, 0), "мм·мс", "Корнельский вольтаж: ${fmt(volt, 1)} мм", if (prod > 2440) "Признак ГЛЖ (> 2440 мм·мс)" else "В пределах нормы", warn)
            }
            "abi_and_ica_stenosis" -> {
                val ankle = v.num("ankle_sbp") ?: return null
                val br = v.num("brachial_sbp") ?: return null
                if (br <= 0) return null
                val abi = ankle / br
                val tot = v.num("ica_total_diam")
                val res = v.num("ica_residual_diam")
                val stStr = if (tot != null && res != null && tot > 0) " • Стеноз ВСА (ECST): ${fmt((1.0 - res / tot) * 100.0, 1)}%" else ""
                val interp = when {
                    abi > 1.4 -> "Несжимаемые сосуды (> 1,4 — кальциноз)"
                    abi < 0.9 -> "ЗПА / снижение перфузии (< 0,9)"
                    else -> "Нормальный ЛПИ (0,9–1,4)"
                }
                MedicalCalcOutput(fmt(abi, 2), "ЛПИ", "Лодыжка / плечо$stStr", interp, abi < 0.9 || abi > 1.4)
            }
            "meld_and_meld_lt" -> {
                val cr = (v.num("creatinine_mg_dl") ?: return null).coerceIn(1.0, 4.0)
                val bili = max(v.num("bilirubin_mg_dl") ?: return null, 1.0)
                val inr = max(v.num("inr") ?: return null, 1.0)
                val meld = (3.78 * ln(bili) + 11.2 * ln(inr) + 9.57 * ln(cr) + 6.43).roundToInt().coerceIn(6, 40)
                val interp = when {
                    meld >= 30 -> "Очень высокий риск (< 3 мес. летальность > 50%)"
                    meld >= 20 -> "Высокий риск — показана оценка на трансплантацию"
                    meld >= 10 -> "Умеренный риск"
                    else -> "Низкий риск"
                }
                MedicalCalcOutput("$meld", "баллов", "SCr (1–4 мг/дл), Bilirubin (≥1), INR (≥1)", interp, meld >= 20)
            }
            "maddrey_discriminant_function" -> {
                val ptP = v.num("pt_patient_sec") ?: return null
                val ptC = v.num("pt_control_sec") ?: return null
                val biliUmol = v.num("bilirubin_umol_l") ?: return null
                val df = 4.6 * (ptP - ptC) + (biliUmol / 17.1)
                MedicalCalcOutput(fmt(df, 1), "балла", "Порог тяжести: DF ≥ 32", if (df >= 32) "Тяжёлый алкогольный гепатит — рассмотреть ГКС" else "DF < 32: низкая краткосрочная летальность", df >= 32)
            }
            "lille_model" -> {
                val age = v.num("age_years") ?: return null
                val alb = v.num("albumin_g_l") ?: return null
                val b0 = v.num("bili_day0_umol_l") ?: return null
                val b7 = v.num("bili_day7_umol_l") ?: return null
                val cr = v.num("creatinine_umol_l") ?: return null
                val pt = v.num("pt_sec") ?: return null
                val ri = if (cr > 115.0) 1.0 else 0.0
                val r = 3.19 - 0.101 * age + 0.147 * alb + 0.0165 * (b0 - b7) - 0.206 * ri - 0.0065 * b0 - 0.0096 * pt
                val lille = exp(-r) / (1.0 + exp(-r))
                MedicalCalcOutput(fmt(lille, 3), "индекс", "Порог ответа на ГКС: 0,45", if (lille >= 0.45) "Отсутствие ответа на ГКС (≥ 0,45)" else "Хороший ответ на ГКС (< 0,45)", lille >= 0.45)
            }
            "fib4_index" -> {
                val age = v.num("age_years") ?: return null
                val ast = v.num("ast") ?: return null
                val alt = v.num("alt") ?: return null
                val plt = v.num("platelets") ?: return null
                if (alt <= 0 || plt <= 0) return null
                val fib4 = (age * ast) / (plt * sqrt(alt))
                val interp = when {
                    fib4 > 2.67 -> "Высокая вероятность выраженного фиброза F3–F4 (> 2,67)"
                    fib4 >= 1.3 -> "Серая зона (1,3–2,67) — показана эластография"
                    else -> "Низкий риск фиброза (< 1,3)"
                }
                MedicalCalcOutput(fmt(fib4, 2), "индекс", "Возраст×АСТ / (Тр×√АЛТ)", interp, fib4 > 2.67)
            }
            "nafld_fibrosis_score_nfs" -> {
                val age = v.num("age_years") ?: return null
                val bmi = v.num("bmi") ?: return null
                val dm = v.num("ifg_or_dm") ?: 0.0
                val ast = v.num("ast") ?: return null
                val alt = v.num("alt") ?: return null
                val plt = v.num("platelets") ?: return null
                val alb = v.num("albumin_g_dl") ?: return null
                if (alt <= 0) return null
                val nfs = -1.675 + 0.037 * age + 0.094 * bmi + 1.13 * dm + 0.99 * (ast / alt) - 0.013 * plt - 0.66 * alb
                val interp = when {
                    nfs > 0.676 -> "Высокий риск фиброза F3–F4 (> 0,676)"
                    nfs >= -1.455 -> "Неопределённый риск — эластография"
                    else -> "Низкий риск фиброза (< -1,455)"
                }
                MedicalCalcOutput(fmt(nfs, 2), "балла", "Пороги: -1,455 и +0,676", interp, nfs > 0.676)
            }
            "hsi_steatosis_index" -> {
                val alt = v.num("alt") ?: return null
                val ast = v.num("ast") ?: return null
                val bmi = v.num("bmi") ?: return null
                val dm2 = if (v.bool("dm2")) 2.0 else 0.0
                val fem = if (v.bool("is_female")) 2.0 else 0.0
                if (ast <= 0) return null
                val hsi = 8.0 * (alt / ast) + bmi + dm2 + fem
                val interp = when {
                    hsi > 36 -> "Высокая вероятность стеатоза (> 36)"
                    hsi < 30 -> "Стеатоз маловероятен (< 30)"
                    else -> "Серая зона (30–36)"
                }
                MedicalCalcOutput(fmt(hsi, 1), "балла", "8×(АЛТ/АСТ) + ИМТ + СД2(+2) + жен(+2)", interp, hsi > 36)
            }
            "fli_fatty_liver_index" -> {
                val tg = v.num("tg_mg_dl") ?: return null
                val bmi = v.num("bmi") ?: return null
                val ggt = v.num("ggt") ?: return null
                val waist = v.num("waist_cm") ?: return null
                if (tg <= 0 || ggt <= 0) return null
                val z = 0.953 * ln(tg) + 0.139 * bmi + 0.718 * ln(ggt) + 0.053 * waist - 15.745
                val fli = (exp(z) / (1.0 + exp(z))) * 100.0
                val interp = when {
                    fli >= 60 -> "Высокий риск стеатоза печени (≥ 60)"
                    fli < 30 -> "Низкий риск (< 30)"
                    else -> "Промежуточный риск (30–59)"
                }
                MedicalCalcOutput(fmt(fli, 1), "баллов (0–100)", "Пороги: < 30 / ≥ 60", interp, fli >= 60)
            }
            "ani_index_ald_nafld" -> {
                val mcv = v.num("mcv") ?: return null
                val ast = v.num("ast") ?: return null
                val alt = v.num("alt") ?: return null
                val bmi = v.num("bmi") ?: return null
                val sexAdd = if (isFemaleSex(v)) 0.0 else 6.35
                if (alt <= 0) return null
                val ani = -58.5 + 0.637 * mcv + 3.91 * (ast / alt) - 0.406 * bmi + sexAdd
                val interp = if (ani > 0) "Вероятнее алкогольная болезнь печени (ANI > 0)" else "Вероятнее НАЖБП (ANI < 0)"
                MedicalCalcOutput(fmt(ani, 2), "балла", "Положительное значение — в пользу АБП", interp, ani > 0)
            }
            "albi_score_hcc" -> {
                val bili = v.num("bilirubin_umol_l") ?: return null
                val alb = v.num("albumin_g_l") ?: return null
                if (bili <= 0) return null
                val albi = log10(bili) * 0.66 + alb * (-0.085)
                val grade = when {
                    albi <= -2.60 -> "ALBI Grade 1 (хорошая функция)"
                    albi <= -1.39 -> "ALBI Grade 2 (умеренное снижение)"
                    else -> "ALBI Grade 3 (тяжёлое нарушение функции)"
                }
                MedicalCalcOutput(fmt(albi, 2), "балла", "Пороги: -2,60 и -1,39", grade, albi > -1.39)
            }
            "cama_sarcopenia_arm" -> {
                val mac = v.num("arm_circ_cm") ?: return null
                val tsf = v.num("triceps_fold_mm") ?: return null
                val adj = if (isFemaleSex(v)) 6.5 else 10.0
                val inner = mac - 0.314 * tsf
                val cama = (inner * inner) / (4.0 * PI) - adj
                val warn = if (isFemaleSex(v)) cama < 16.0 else cama < 21.4
                MedicalCalcOutput(fmt(max(cama, 0.0), 1), "см²", "Коррекция: -${fmt(adj, 1)} см²", if (warn) "Признак саркопении" else "Нормальная мышечная масса плеча", warn)
            }
            "bsa_mosteller_and_dubois" -> {
                val h = v.num("height_cm") ?: return null
                val w = v.num("weight_kg") ?: return null
                val mosteller = sqrt((h * w) / 3600.0)
                val dubois = 0.007184 * h.pow(0.725) * w.pow(0.425)
                MedicalCalcOutput(fmt(mosteller, 2), "м² (Мостеллер)", "Дюбуа: ${fmt(dubois, 2)} м²", "Используется для расчёта доз цитостатиков и деиндексации СКФ", false)
            }
            "vwf_dose_calculation" -> {
                val w = v.num("weight_kg") ?: return null
                val target = v.num("target_vwf_pct") ?: return null
                val base = v.num("baseline_vwf_pct") ?: 0.0
                val u6 = v.bool("age_under_6")
                val rec = if (u6) 1.5 else 2.0
                val dose = w * max(target - base, 0.0) / rec
                MedicalCalcOutput(fmt(dose, 0), "МЕ", "ΔvWF: ${fmt(max(target - base, 0.0), 0)}% • Коэффициент: ${fmt(rec, 1)}", "Ориентировочная разовая доза концентрата vWF", false)
            }
            "hemophilia_recovery_in_vivo" -> {
                val after = v.num("activity_after_pct") ?: return null
                val before = v.num("activity_before_pct") ?: 0.0
                val dosePerKg = v.num("dose_iu_per_kg") ?: return null
                if (dosePerKg <= 0) return null
                val rec = (after - before) / dosePerKg
                MedicalCalcOutput(fmt(rec, 2), "% / (МЕ/кг)", "Прирост активности: ${fmt(after - before, 1)}%", if (rec < 1.0) "Сниженное восстановление — исключить ингибитор!" else "Адекватное восстановление", rec < 1.0)
            }
            "smoking_index_pack_years" -> {
                val cigs = v.num("cigs_per_day") ?: return null
                val yrs = v.num("smoking_years") ?: return null
                val py = (cigs * yrs) / 20.0
                val interp = when {
                    py >= 25 -> "Высокий риск ХОБЛ и рака лёгкого (≥ 25 пачка/лет)"
                    py >= 10 -> "Достоверный фактор риска ХОБЛ (≥ 10 пачка/лет)"
                    else -> "Низкий/умеренный стаж (< 10 пачка/лет)"
                }
                MedicalCalcOutput(fmt(py, 1), "пачка/лет", "(сигарет/сут × лет) / 20", interp, py >= 10)
            }
            "respiratory_index_pf_ratio" -> {
                val pao2 = v.num("pao2_mmhg") ?: return null
                val fio2 = v.num("fio2_frac") ?: return null
                if (fio2 <= 0) return null
                val f = if (fio2 > 1.0) fio2 / 100.0 else fio2
                val pf = pao2 / f
                val interp = when {
                    pf <= 100 -> "Тяжёлый ОРДС (≤ 100)"
                    pf <= 200 -> "Среднетяжёлый ОРДС (101–200)"
                    pf <= 300 -> "Лёгкий ОРДС (201–300)"
                    else -> "Норма / отсутствие гипоксемии (> 300)"
                }
                MedicalCalcOutput(fmt(pf, 0), "мм рт. ст.", "FiO₂: ${fmt(f, 2)}", interp, pf <= 200)
            }
            "acq5_asthma_control" -> {
                val q1 = v.num("q1") ?: return null
                val q2 = v.num("q2") ?: return null
                val q3 = v.num("q3") ?: return null
                val q4 = v.num("q4") ?: return null
                val q5 = v.num("q5") ?: return null
                val score = (q1 + q2 + q3 + q4 + q5) / 5.0
                val interp = when {
                    score < 0.75 -> "Хорошо контролируемая астма (< 0,75)"
                    score <= 1.5 -> "Частично контролируемая (0,75–1,5)"
                    else -> "Неконтролируемая астма (> 1,5)"
                }
                MedicalCalcOutput(fmt(score, 2), "балла", "Среднее по 5 вопросам (0–6)", interp, score > 1.5)
            }
            "insulin_start_sd1" -> {
                val w = v.num("weight_kg") ?: return null
                val d = v.num("dose_per_kg") ?: 0.5
                val total = w * d
                MedicalCalcOutput(fmt(total, 1), "ЕД/сут", "Базальный (~50%): ${fmt(total * 0.5, 1)} ЕД • Болюсный (~50%): ${fmt(total * 0.5, 1)} ЕД", "Стартовая доза с последующей титрацией по гликемии", false)
            }
            "albumin_corrected_calcium" -> {
                val ca = v.num("ca_total_mmol") ?: return null
                val alb = v.num("albumin_g_l") ?: return null
                val corr = ca + 0.02 * (40.0 - alb)
                val interp = when {
                    corr < 2.15 -> "Гипокальциемия (< 2,15 ммоль/л)"
                    corr > 2.55 -> "Гиперкальциемия (> 2,55 ммоль/л)"
                    else -> "Нормальный скорректированный кальций"
                }
                MedicalCalcOutput(fmt(corr, 2), "ммоль/л", "Ca + 0,02 × (40 - альбумин)", interp, corr < 2.15 || corr > 2.55)
            }
            "albumin_dose_pediatrics" -> {
                val alb = v.num("albumin_g_l") ?: return null
                val w = v.num("weight_kg") ?: return null
                val grams = max(0.0, (25.0 - alb) * w * 0.04 * 2.0)
                val ml10 = grams * 10.0
                val ml20 = grams * 5.0
                MedicalCalcOutput(fmt(ml20, 0), "мл 20% альбумина", "Или ${fmt(ml10, 0)} мл 10% раствора (${fmt(grams, 1)} г сухого вещества)", "Медленная инфузия под контролем гемодинамики", alb < 20)
            }
            "rbc_transfusion_preterm" -> {
                val w = v.num("weight_kg") ?: return null
                val hbT = v.num("hb_target") ?: return null
                val hbA = v.num("hb_actual") ?: return null
                val vol = w * max(hbT - hbA, 0.0) * 0.4 // упрощённый расчёт 10–15 мл/кг ориентир
                val htT = v.num("ht_target")
                val htA = v.num("ht_actual")
                val htTr = v.num("ht_transf") ?: 60.0
                val volHt = if (htT != null && htA != null && htTr > 0) w * 85.0 * max(htT - htA, 0.0) / htTr else vol
                MedicalCalcOutput(fmt(volHt, 0), "мл ЭКК", "Расчёт по Hb: ${fmt(vol, 0)} мл • Стандартный болюс: ${fmt(w * 10, 0)}–${fmt(w * 15, 0)} мл", "Скорость инфузии 2–4 мл/кг/ч", false)
            }
            "das28_rheumatoid_arthritis" -> {
                val tjc = v.num("tjc28") ?: return null
                val sjc = v.num("sjc28") ?: return null
                val esr = max(v.num("esr_mm_h") ?: return null, 1.0)
                val vas = v.num("vas_mm") ?: return null
                val das = 0.56 * sqrt(tjc) + 0.28 * sqrt(sjc) + 0.70 * ln(esr) + 0.014 * vas
                val interp = when {
                    das < 2.6 -> "Ремиссия (< 2,6)"
                    das <= 3.2 -> "Низкая активность (2,6–3,2)"
                    das <= 5.1 -> "Умеренная активность (3,3–5,1)"
                    else -> "Высокая активность (> 5,1)"
                }
                MedicalCalcOutput(fmt(das, 2), "балла", "ЧБС: ${fmt(tjc, 0)}, ЧПС: ${fmt(sjc, 0)}, СОЭ: ${fmt(esr, 0)}", interp, das > 5.1)
            }
            "sdai_pmr" -> {
                val vp = v.num("vas_patient_cm") ?: return null
                val vd = v.num("vas_doctor_cm") ?: return null
                val mst = v.num("morning_stiffness_min") ?: return null
                val elev = v.num("arm_elevation") ?: return null
                val esr = v.num("esr_mm_h") ?: return null
                val score = vp + vd + mst * 0.1 + elev + esr / 10.0
                val interp = when {
                    score < 7 -> "Низкая активность (< 7)"
                    score <= 17 -> "Умеренная активность (7–17)"
                    else -> "Высокая активность (> 17)"
                }
                MedicalCalcOutput(fmt(score, 1), "балла", "Шкала активности ревматической полимиалгии", interp, score > 17)
            }
            "pasi_psoriasis_index" -> {
                val h = v.num("head_score_sum") ?: 0.0
                val a = v.num("arms_score_sum") ?: 0.0
                val t = v.num("trunk_score_sum") ?: 0.0
                val l = v.num("legs_score_sum") ?: 0.0
                val pasi = (0.1 * h + 0.2 * a + 0.3 * t + 0.4 * l).coerceIn(0.0, 72.0)
                val interp = when {
                    pasi < 10 -> "Лёгкий псориаз (< 10)"
                    pasi <= 20 -> "Среднетяжёлый (10–20)"
                    else -> "Тяжёлый псориаз (> 20)"
                }
                MedicalCalcOutput(fmt(pasi, 1), "баллов (0–72)", "Взвешенная сумма по 4 анатомическим зонам", interp, pasi > 20)
            }
            "map_and_cpp" -> {
                val sbp = v.num("sbp") ?: return null
                val dbp = v.num("dbp") ?: return null
                val icp = v.num("icp")
                val map = (sbp + 2.0 * dbp) / 3.0
                val cppStr = if (icp != null) " • ЦПД (САД − ВЧД): ${fmt(map - icp, 0)} мм рт. ст." else ""
                val warn = map < 65 || (icp != null && (map - icp) < 60)
                MedicalCalcOutput(fmt(map, 0), "мм рт. ст. (САД)", "САД = (САД+2×ДАД)/3$cppStr", if (map < 65) "Гипоперфузия (цель САД ≥ 65 мм рт. ст.)" else "Целевой уровень перфузии достигнут", warn)
            }
            "shock_index_algover" -> {
                val hr = v.num("hr") ?: return null
                val sbp = v.num("sbp") ?: return null
                if (sbp <= 0) return null
                val si = hr / sbp
                val interp = when {
                    si >= 1.5 -> "Тяжёлый шок (кровопотеря > 40 %)"
                    si >= 1.0 -> "Шок / выраженная гиповолемия (20–40 %)"
                    si >= 0.8 -> "Умеренный риск / скрытый шок"
                    else -> "Норма (0,5–0,7)"
                }
                MedicalCalcOutput(fmt(si, 2), "усл. ед.", "ЧСС / САД", interp, si >= 1.0)
            }
            "vasopressor_infusion_rate" -> {
                val dose = v.num("dose_mcg_kg_min") ?: return null
                val w = v.num("weight_kg") ?: return null
                val drugMg = v.num("drug_mg") ?: return null
                val vol = v.num("total_volume_ml") ?: return null
                if (drugMg <= 0 || vol <= 0) return null
                val concMcgMl = (drugMg * 1000.0) / vol
                val rate = (dose * w * 60.0) / concMcgMl
                MedicalCalcOutput(fmt(rate, 2), "мл/ч", "Концентрация: ${fmt(concMcgMl, 0)} мкг/мл", "Титровать по САД ≥ 65 мм рт. ст. (через ЦВК)", false)
            }
            "driving_pressure_ivl" -> {
                val pplat = v.num("pplat") ?: return null
                val peep = v.num("peep") ?: return null
                val dp = pplat - peep
                MedicalCalcOutput(fmt(dp, 1), "см вод. ст.", "ΔP = Pplat − PEEP", if (dp > 15) "Высокий риск баро-/волюмотравмы (> 15)!" else "Безопасный диапазон (≤ 15 см вод. ст.)", dp > 15)
            }
            "lipid_rescue_last" -> {
                val w = v.num("weight_kg") ?: return null
                val bolus = min(w * 1.5, 100.0)
                val inf = w * 0.25
                MedicalCalcOutput(fmt(bolus, 0), "мл болюс 20%", "Инфузия: ${fmt(inf, 1)} мл/мин (${fmt(inf * 60, 0)} мл/ч) • Макс: ${fmt(min(w * 12, 1000.0), 0)} мл", "20% жировая эмульсия (Интралипид) при токсичности МА", true)
            }
            "anaphylaxis_epinephrine_fluid" -> {
                val w = v.num("weight_kg") ?: return null
                val age = v.num("age_years") ?: 30.0
                val epiMg = min(0.5, max(0.05, w * 0.01))
                val bolus = if (age < 18) w * 20.0 else min(w * 20.0, 1000.0)
                MedicalCalcOutput(fmt(epiMg, 2), "мг в/м (0,1%)", "≈ ${fmt(epiMg, 2)} мл адреналина 1 мг/мл • Болюс кристаллоидов: ${fmt(bolus, 0)} мл", "Вводить в передненаружную поверхность бедра; повтор через 5–15 мин", true)
            }
            "fluid_bolus_shock_dehydration" -> {
                val w = v.num("weight_kg") ?: return null
                val isChild = v.str("patient_group", if (v.str("is_child", "0") == "1") "child" else "adult") == "child"
                val ctx = v.str("clinical_context", "septic_hypovolemic")
                when {
                    ctx == "cardiogenic_caution" -> MedicalCalcOutput(
                        primaryValue = if (isChild) fmt(w * 5.0, 0) else "250",
                        unit = "мл (пробный болюс)",
                        details = "Вводить осторожно за 15–30 мин с аускультацией лёгких и оценкой АД/ЧСС/SpO₂.\nПри отсутствии ответа или появлении хрипов — остановить болюс, начать инотропы/вазопрессоры.",
                        interpretation = "Кардиогенный шок / ХСН — риск отёка лёгких!",
                        isWarning = true
                    )
                    ctx == "dka" -> MedicalCalcOutput(
                        primaryValue = fmt(if (isChild) w * 10.0 else min(w * 15.0, 1000.0), 0),
                        unit = "мл NaCl 0,9%",
                        details = if (isChild) "Ввести медленно за 60 мин (не быстрее!). Далее физиологическая потребность + дефицит за 48 ч; инсулин не ранее 1 ч инфузии."
                        else "За 1-й час в/в капельно; далее коррекция электролитов (K⁺!), инсулинотерапия и контроль гликемии каждый час.",
                        interpretation = "Регидратация при ДКА (осторожно — риск отёка мозга у детей!)",
                        isWarning = true
                    )
                    isChild -> MedicalCalcOutput(
                        primaryValue = fmt(w * 10.0, 0) + "–" + fmt(w * 20.0, 0),
                        unit = "мл кристаллоидов",
                        details = "Ввести за 15–20 мин (10–20 мл/кг). Переоценить перфузию, ЧСС, АД, капиллярное наполнение, печень и лёгкие.\nПовторять до 40–60 мл/кг при сохранении шока.",
                        interpretation = "Шок / тяжёлая дегидратация у ребёнка",
                        isWarning = true
                    )
                    else -> MedicalCalcOutput(
                        primaryValue = fmt(min(w * 30.0, 2000.0), 0),
                        unit = "мл кристаллоидов",
                        details = "Ориентир 20–30 мл/кг сбалансированных кристаллоидов в/в в первые 1–3 ч.\nПереоценивать гемодинамику после каждого болюса по 250–500 мл (лактат, диурез, САД ≥ 65 мм рт. ст.).",
                        interpretation = "Септический / гиповолемический шок у взрослого",
                        isWarning = true
                    )
                }
            }
            "physiological_fluid_requirement_and_fever" -> {
                val w = v.num("weight_kg") ?: return null
                val t = v.num("temp_c") ?: 36.6
                val rr = v.num("rr_min") ?: 16.0
                val base = when {
                    w <= 10 -> w * 100.0
                    w <= 20 -> 1000.0 + (w - 10.0) * 50.0
                    else -> 1500.0 + (w - 20.0) * 20.0
                }
                val feverAdd = max(0.0, t - 37.0) * (base * 0.12)
                val rrAdd = max(0.0, rr - 20.0) * 25.0
                val total = base + feverAdd + rrAdd
                MedicalCalcOutput(fmt(total, 0), "мл/сут", "База (Холлидей–Сигар): ${fmt(base, 0)} мл • Поправка на T°/ЧДД: +${fmt(feverAdd + rrAdd, 0)} мл", "≈ ${fmt(total / 24.0, 0)} мл/ч", false)
            }
            "pediatric_cpr_emergency_calc" -> {
                val w = v.num("weight_kg") ?: return null
                fun fmtSyringe(ml: Double): String = when {
                    ml < 1.0 -> fmt(ml, 2)
                    ml <= 5.0 -> fmt(ml, 1)
                    else -> fmt(kotlin.math.round(ml * 2.0) / 2.0, 1)
                }
                val defib4 = min(w * 4.0, 200.0)
                val defib8 = min(w * 8.0, 200.0)
                val epiMg = min(w * 0.01, 1.0)
                val epiMl10k = epiMg / 0.1 // разведение 1:10 000 (0,1 мг/мл)
                val amioMg = min(w * 5.0, 300.0)
                val amioMl = amioMg / 50.0 // 50 мг/мл
                val atroMg = min(w * 0.02, 0.5)
                val atroMl = atroMg / 1.0 // 0,1% (1 мг/мл)
                val adenStartMg = min(w * 0.05, 6.0)
                val adenStartMl = adenStartMg / 3.0 // 3 мг/мл
                val adenStepMg = min(w * 0.05, 6.0)
                MedicalCalcOutput(
                    primaryValue = "${fmt(defib4, 0)} Дж",
                    unit = "ЭИТ (4 Дж/кг; макс. до ${fmt(defib8, 0)} Дж)",
                    details = "Дефибрилляция (Пост. № 118, гл. 3): 4 Дж/кг (${fmt(defib4, 0)} Дж); при отсутствии эффекта после 5 разрядов допускается до 8 Дж/кг (${fmt(defib8, 0)} Дж, макс. 200 Дж)\n" +
                        "Эпинефрин (гидротартрат 1,8/1,82 мг/мл или гидрохлорид 1 мг/мл) → развести до 1:10 000 (0,1 мг/мл): ${fmt(epiMg, 2)} мг (${fmtSyringe(epiMl10k)} мл в/в, в/к)\n" +
                        "Амиодарон (50 мг/мл): ${fmt(amioMg, 0)} мг (${fmtSyringe(amioMl)} мл)\n" +
                        "Атропин 0,1% (1 мг/мл — только при ваготонической брадикардии / холинергич. токсичности / ФОС): ${fmt(atroMg, 2)} мг (${fmtSyringe(atroMl)} мл, повтор через 5 мин)\n" +
                        "Аденозин (3 мг/мл, СВТ, Пост. № 118 гл. 4): старт 50 мкг/кг = ${fmt(adenStartMg, 2)} мг (${fmtSyringe(adenStartMl)} мл), +${fmt(adenStepMg, 2)} мг каждые 2 мин\n" +
                        "Кальция хлорид 10% (строго ЦВК!): ${fmt(min(w * 20.0, 1000.0), 0)} мг • MgSO₄ 25%: ${fmt(min(w * 25.0, 2000.0), 0)} мг\n" +
                        "Болюс кристаллоида: ${fmt(w * 10.0, 0)}–${fmt(w * 20.0, 0)} мл",
                    interpretation = "Экстренные дозы детям (Пост. МЗ РБ № 118, вес ${fmt(w, 1)} кг)",
                    isWarning = true
                )
            }
            "ufh_bolus_and_infusion_start" -> {
                val w = v.num("weight_kg") ?: return null
                val isVte = v.str("indication", "1") == "1"
                val bolus = if (isVte) w * 80.0 else min(w * 60.0, 4000.0)
                val rate = if (isVte) w * 18.0 else min(w * 12.0, 1000.0)
                MedicalCalcOutput(fmt(bolus, 0), "МЕ болюс в/в", "Старт инфузии: ${fmt(rate, 0)} МЕ/ч (контроль АЧТВ через 6 ч)", if (isVte) "Схема для ВТЭО (80 МЕ/кг + 18 МЕ/кг/ч)" else "Схема для ОКС (60 МЕ/кг + 12 МЕ/кг/ч)", false)
            }
            "therapeutic_hypothermia_cold_saline" -> {
                val w = v.num("weight_kg") ?: return null
                val vol = w * 30.0
                MedicalCalcOutput(fmt(vol, 0), "мл (4°C NaCl 0,9%)", "30 мл/кг охлаждённого кристаллоида", "Целевая температура 32–36°C под контролем гемодинамики", false)
            }
            else -> MedicalCalculatorsV29Handlers.calculate(calcId, v)
        }
    }

    /**
     * Простой рекурсивный парсер для выражений `visible_if` из medical_calculators_v2.9.json
     * (поддерживает ||, &&, !, ==, !=, скобки, строковые литералы '...', булевы ключи).
     */
    fun evaluateVisibleIf(expr: String, values: Map<String, String>): Boolean {
        val cleaned = expr.trim()
        if (cleaned.isEmpty()) return true
        return try {
            VisibleIfParser(cleaned, values).parse()
        } catch (_: Exception) {
            true
        }
    }

    private class VisibleIfParser(private val s: String, private val values: Map<String, String>) {
        private var pos = 0

        fun parse(): Boolean {
            val res = parseOr()
            skipWs()
            return res
        }

        private fun skipWs() {
            while (pos < s.length && s[pos].isWhitespace()) pos++
        }

        private fun match(tok: String): Boolean {
            skipWs()
            if (s.startsWith(tok, pos)) {
                pos += tok.length
                return true
            }
            return false
        }

        private fun parseOr(): Boolean {
            var left = parseAnd()
            while (match("||")) {
                val right = parseAnd()
                left = left || right
            }
            return left
        }

        private fun parseAnd(): Boolean {
            var left = parseNot()
            while (match("&&")) {
                val right = parseNot()
                left = left && right
            }
            return left
        }

        private fun parseNot(): Boolean {
            return if (match("!")) !parseNot() else parsePrimary()
        }

        private fun parsePrimary(): Boolean {
            skipWs()
            if (match("(")) {
                val res = parseOr()
                match(")")
                return res
            }
            val ident = readIdent()
            if (ident.isEmpty()) return true
            skipWs()
            val curVal = values[ident]?.trim().orEmpty()
            return when {
                match("==") -> {
                    val lit = readLiteral()
                    curVal.equals(lit, ignoreCase = true)
                }
                match("!=") -> {
                    val lit = readLiteral()
                    !curVal.equals(lit, ignoreCase = true)
                }
                else -> curVal.equals("true", ignoreCase = true) || curVal == "1" || curVal.equals("да", ignoreCase = true)
            }
        }

        private fun readIdent(): String {
            skipWs()
            val start = pos
            while (pos < s.length && (s[pos].isLetterOrDigit() || s[pos] == '_')) pos++
            return s.substring(start, pos)
        }

        private fun readLiteral(): String {
            skipWs()
            if (pos < s.length && (s[pos] == '\'' || s[pos] == '"')) {
                val q = s[pos++]
                val start = pos
                while (pos < s.length && s[pos] != q) pos++
                val res = s.substring(start, pos)
                if (pos < s.length) pos++
                return res
            }
            return readIdent()
        }
    }
}
