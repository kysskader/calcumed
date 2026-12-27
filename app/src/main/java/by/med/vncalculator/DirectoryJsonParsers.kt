package by.med.vncalculator

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class LoadedDispensaryResult(
    val entries: List<DispensaryEntry>,
    val version: String
)

object DirectoryJsonParsers {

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

    fun loadOrder1657FromJson(context: Context): List<ClinicalDurationEntry> = runCatching {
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

    fun loadOrder1201FromJson(context: Context): LoadedDispensaryResult = runCatching {
        val jsonStr = context.assets.open("dispensary_1201.json").bufferedReader().use { it.readText() }
        val root = JSONObject(jsonStr)

        val meta = root.optJSONObject("metadata")
        val version = meta?.optString("version", "") ?: ""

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

            val appendixStr = if (rec.isNull("prikaz_1201_appendix")) "" else rec.opt("prikaz_1201_appendix")?.toString()?.trim().orEmpty()
            val itemStr = if (rec.isNull("prikaz_1201_item")) "" else rec.opt("prikaz_1201_item")?.toString()?.trim().orEmpty()
            val baseSource = rec.optString("base_source", "")
                .replace("Министерства здравоохранения Республики Беларусь", "МЗ РБ")
                .trim()
            val regulatoryRef = when {
                appendixStr.isNotBlank() && itemStr.isNotBlank() -> "Приказ МЗ РБ № 1201 • Прил. $appendixStr, п. $itemStr"
                appendixStr.isNotBlank() -> "Приказ МЗ РБ № 1201 • Прил. $appendixStr"
                itemStr.isNotBlank() && baseSource.isNotBlank() -> "$baseSource • п. $itemStr"
                baseSource.isNotBlank() -> baseSource
                else -> ""
            }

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
                    linkedIcd1657 = rec.optString("linkedIcd1657", ""),
                    regulatoryRef = regulatoryRef
                )
            )
        }
        LoadedDispensaryResult(entries = resultList, version = version)
    }.getOrDefault(LoadedDispensaryResult(entries = emptyList(), version = ""))

    fun loadAntibioticsFromJson(context: Context): AntibioticsKnowledgeBase? = runCatching {
        val jsonStr = context.assets.open("antibiotics_522.json").bufferedReader().use { it.readText() }
        val root = JSONObject(jsonStr)
        val meta = root.optJSONObject("metadata")
        val version = meta?.optString("version", "") ?: ""
        val reserveRule = meta?.optString("reserve_prescribing_rule", "") ?: ""
        val reserveAntibiotics = meta?.optJSONArray("reserve_antibiotics_prikaz_522_app4")?.toStringList().orEmpty()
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
                variants = variants,
                keywords = obj.optJSONArray("keywords")?.toStringList().orEmpty()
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
            reserveAntibiotics = reserveAntibiotics,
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
}
