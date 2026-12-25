package by.med.vncalculator

import android.content.Context
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.concurrent.atomic.AtomicLong

private val periodIdGenerator = AtomicLong(1L)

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
    val linkedIcd1657: String = "",
    val regulatoryRef: String = ""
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
    val variants: List<NosologyVariant>,
    val keywords: List<String> = emptyList()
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
    val reserveAntibiotics: List<String> = emptyList(),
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

    var vnRulesDb: VnRulesKnowledgeBase? = null
        private set

    var dispensary173OncoDb: Dispensary173AndOnco389Db? = null
        private set

    var vteDb: VteAnticoagulantsDb? = null
        private set

    var medicalCalculatorsDb: MedicalCalculatorsDb? = null
        private set

    fun initDirectories(context: Context) {
        AppSettings.init(context)
        if (order1657Directory.isEmpty()) {
            order1657Directory = DirectoryJsonParsers.loadOrder1657FromJson(context)
        }
        if (order1201Directory.isEmpty()) {
            val loaded = DirectoryJsonParsers.loadOrder1201FromJson(context)
            order1201Directory = loaded.entries
            dispensaryVersion = loaded.version
        }
        if (antibioticsDb == null) {
            antibioticsDb = DirectoryJsonParsers.loadAntibioticsFromJson(context)
        }
        if (vnRulesDb == null) {
            vnRulesDb = NewModulesJsonParsers.loadVnRules(context)
        }
        if (dispensary173OncoDb == null) {
            dispensary173OncoDb = NewModulesJsonParsers.loadDispensary173AndOnco389(context)
        }
        if (vteDb == null) {
            vteDb = NewModulesJsonParsers.loadVteAnticoagulants(context)
        }
        if (medicalCalculatorsDb == null) {
            medicalCalculatorsDb = MedicalCalculatorsEngine.loadMedicalCalculators(context)
        }
    }

    fun calculateEndDate(startDate: LocalDate, days: Int): LocalDate =
        if (days <= 1) startDate else startDate.plusDays((days - 1).toLong())

    /**
     * Объединяет пересекающиеся и идущие вплотную (стык-в-стык) периоды ВН,
     * исключая двойной учёт календарных дней при перехлёсте.
     */
    fun mergeContiguousAndOverlappingPeriods(periods: List<SickLeavePeriod>): List<Pair<LocalDate, LocalDate>> {
        if (periods.isEmpty()) return emptyList()
        val sorted = periods.sortedWith(compareBy<SickLeavePeriod> { it.startDate }.thenBy { it.endDate })
        val merged = mutableListOf<Pair<LocalDate, LocalDate>>()
        var curStart = sorted.first().startDate
        var curEnd = sorted.first().endDate
        for (i in 1 until sorted.size) {
            val next = sorted[i]
            if (!next.startDate.isAfter(curEnd.plusDays(1))) {
                if (next.endDate.isAfter(curEnd)) {
                    curEnd = next.endDate
                }
            } else {
                merged.add(curStart to curEnd)
                curStart = next.startDate
                curEnd = next.endDate
            }
        }
        merged.add(curStart to curEnd)
        return merged
    }

    /**
     * Суммарное количество уникальных календарных дней нетрудоспособности по списку периодов
     * (без двойного счёта при перехлёсте).
     */
    fun calculateTotalUniqueDays(periods: List<SickLeavePeriod>): Int {
        return mergeContiguousAndOverlappingPeriods(periods).sumOf { (start, end) ->
            (ChronoUnit.DAYS.between(start, end).toInt() + 1).coerceAtLeast(1)
        }
    }

    /**
     * Возвращает пару (дата начала, количество дней) последнего непрерывного случая ВН
     * с учётом возможных перехлёстов и вложенных периодов.
     */
    fun calculateLastContinuousCase(periods: List<SickLeavePeriod>): Pair<LocalDate, Int>? {
        val lastSpan = mergeContiguousAndOverlappingPeriods(periods).lastOrNull() ?: return null
        val days = (ChronoUnit.DAYS.between(lastSpan.first, lastSpan.second).toInt() + 1).coerceAtLeast(1)
        return lastSpan.first to days
    }

    fun calculateMilestones(caseStartDate: LocalDate, isTuberculosis: Boolean = false): List<VkkMilestone> {
        val maxContinuousDays = if (isTuberculosis) 180 else 120
        val milestones = mutableListOf(
            VkkMilestone(
                dayNumber = 10,
                targetDate = calculateEndDate(caseStartDate, 10),
                title = "Макс. единоличное продление врачом (далее с зав. отд.)"
            )
        )
        var currentDay = 30
        while (currentDay < maxContinuousDays) {
            milestones.add(
                VkkMilestone(
                    dayNumber = currentDay,
                    targetDate = calculateEndDate(caseStartDate, currentDay),
                    title = "Плановое направление на ВКК ($currentDay-й день)"
                )
            )
            currentDay += 30
        }
        milestones.add(
            VkkMilestone(
                dayNumber = maxContinuousDays,
                targetDate = calculateEndDate(caseStartDate, maxContinuousDays),
                title = "Предельный срок непрерывной ВН ($maxContinuousDays дн. — ВКК/МСЭК)",
                isLimitReached = true
            )
        )
        return milestones
    }
}
