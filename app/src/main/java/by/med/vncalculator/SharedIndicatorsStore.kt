package by.med.vncalculator

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class IndicatorSource(val title: String) {
    MANUAL("Вручную"),
    SCANNER("Сканер"),
    CALCULATOR("Авторасчёт")
}

data class SharedIndicatorEntry(
    val key: String,
    val rawValue: String,
    val unitKey: String,
    val source: IndicatorSource,
    val updatedAtMs: Long
)

data class SharedConflict(
    val key: String,
    val label: String,
    val existing: SharedIndicatorEntry,
    val incomingValue: String,
    val incomingUnitKey: String
)

/**
 * Сессионный «Общий стол показателей» — хранится ТОЛЬКО в оперативной памяти (RAM)
 * и автоматически очищается при закрытии приложения. Персональные данные пациента сюда не попадают.
 */
@Stable
class SharedIndicatorsState {
    companion object {
        const val STALE_THRESHOLD_MS = 2L * 60L * 60L * 1000L // 2 часа

        fun formatNumberCompact(value: Double, precision: Int): String {
            if (!value.isFinite()) return ""
            val raw = String.format(Locale.US, "%.${precision.coerceIn(0, 3)}f", value)
            return if (raw.contains('.')) raw.trimEnd('0').trimEnd('.') else raw
        }

        fun formatTimeHHMM(ms: Long): String =
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))
    }

    val entries = mutableStateMapOf<String, SharedIndicatorEntry>()

    fun setIndicator(
        key: String,
        value: String,
        unitKey: String = "",
        source: IndicatorSource = IndicatorSource.MANUAL,
        db: MedicalCalculatorsDb? = null,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) {
            entries.remove(key)
            if (key == "weight_kg" || key == "height_cm") {
                if (entries["bmi"]?.source == IndicatorSource.CALCULATOR) {
                    entries.remove("bmi")
                }
            }
            return
        }

        val def = db?.sharedIndicators?.get(key)
        val group = def?.unitRef?.takeIf { it.isNotBlank() }?.let { db.unitGroups[it] }
        val storedEntry = if (group != null) {
            val num = trimmed.replace(',', '.').toDoubleOrNull()
            if (num != null) {
                val fromKey = unitKey.ifBlank { group.baseUnitKey }
                val baseVal = group.convert(num, fromKey, group.baseUnitKey)
                val baseUnitDef = group.findUnitByKey(group.baseUnitKey)
                SharedIndicatorEntry(
                    key = key,
                    rawValue = formatNumberCompact(baseVal, (baseUnitDef?.precision ?: 2).coerceAtLeast(2)),
                    unitKey = group.baseUnitKey,
                    source = source,
                    updatedAtMs = nowMs
                )
            } else {
                SharedIndicatorEntry(key, trimmed, unitKey, source, nowMs)
            }
        } else {
            SharedIndicatorEntry(key, trimmed, unitKey.ifBlank { def?.unit.orEmpty() }, source, nowMs)
        }

        entries[key] = storedEntry

        if (key == "weight_kg" || key == "height_cm") {
            recomputeAutoBmi(db, nowMs)
        }
    }

    private fun recomputeAutoBmi(db: MedicalCalculatorsDb?, nowMs: Long) {
        val existingBmi = entries["bmi"]
        if (existingBmi != null && existingBmi.source == IndicatorSource.MANUAL) return
        val w = entries["weight_kg"]?.rawValue?.replace(',', '.')?.toDoubleOrNull() ?: return
        val hCm = getDisplayValue("height_cm", "cm", db)?.replace(',', '.')?.toDoubleOrNull()
            ?: entries["height_cm"]?.rawValue?.replace(',', '.')?.toDoubleOrNull()
            ?: return
        if (w <= 0.0 || hCm <= 50.0) return
        val hm = hCm / 100.0
        val bmi = w / (hm * hm)
        entries["bmi"] = SharedIndicatorEntry(
            key = "bmi",
            rawValue = formatNumberCompact(bmi, 1),
            unitKey = "кг/м²",
            source = IndicatorSource.CALCULATOR,
            updatedAtMs = nowMs
        )
    }

    fun getDisplayValue(
        key: String,
        targetUnitKey: String? = null,
        db: MedicalCalculatorsDb? = null
    ): String? {
        val entry = entries[key] ?: return null
        val def = db?.sharedIndicators?.get(key)
        val group = def?.unitRef?.takeIf { it.isNotBlank() }?.let { db.unitGroups[it] }
        if (group == null || targetUnitKey.isNullOrBlank() || targetUnitKey == entry.unitKey) {
            return entry.rawValue
        }
        val num = entry.rawValue.replace(',', '.').toDoubleOrNull() ?: return entry.rawValue
        val converted = group.convert(num, entry.unitKey, targetUnitKey)
        val targetDef = group.findUnitByKey(targetUnitKey)
        return formatNumberCompact(converted, targetDef?.precision ?: 2)
    }

    fun removeIndicator(key: String) {
        entries.remove(key)
        if ((key == "weight_kg" || key == "height_cm") && entries["bmi"]?.source == IndicatorSource.CALCULATOR) {
            entries.remove("bmi")
        }
    }

    fun clearAll() {
        entries.clear()
    }

    fun oldestUpdatedAtMs(): Long? = entries.values.minOfOrNull { it.updatedAtMs }

    fun isStale(nowMs: Long = System.currentTimeMillis()): Boolean {
        val oldest = oldestUpdatedAtMs() ?: return false
        return (nowMs - oldest) >= STALE_THRESHOLD_MS
    }

    fun checkIncomingConflicts(
        incoming: Map<String, Pair<String, String>>,
        db: MedicalCalculatorsDb? = null
    ): List<SharedConflict> {
        val conflicts = mutableListOf<SharedConflict>()
        incoming.forEach { (key, pair) ->
            val existing = entries[key] ?: return@forEach
            if (existing.source == IndicatorSource.MANUAL) {
                val (incVal, incUnit) = pair
                if (incVal.isNotBlank() && incVal.replace(',', '.') != existing.rawValue.replace(',', '.')) {
                    val label = db?.sharedIndicators?.get(key)?.label ?: key
                    conflicts.add(SharedConflict(key, label, existing, incVal, incUnit))
                }
            }
        }
        return conflicts
    }

    fun syncFromDoseCalc(doseCalcState: DoseCalculatorUiState, db: MedicalCalculatorsDb?) {
        setIndicator("weight_kg", doseCalcState.weightText, "кг", IndicatorSource.MANUAL, db)
        setIndicator("height_cm", doseCalcState.heightText, "cm", IndicatorSource.MANUAL, db)
        setIndicator("age_years", doseCalcState.ageText, "лет", IndicatorSource.MANUAL, db)
        setIndicator("sex", if (doseCalcState.isFemale) "female" else "male", "", IndicatorSource.MANUAL, db)
        if (doseCalcState.scrText.isNotBlank()) {
            setIndicator("creatinine_serum", doseCalcState.scrText, "umol_L", IndicatorSource.MANUAL, db)
        }
    }

    fun syncToDoseCalc(doseCalcState: DoseCalculatorUiState, db: MedicalCalculatorsDb?) {
        getDisplayValue("weight_kg", null, db)?.let { if (it != doseCalcState.weightText) doseCalcState.weightText = it }
        getDisplayValue("height_cm", "cm", db)?.let { if (it != doseCalcState.heightText) doseCalcState.heightText = it }
        getDisplayValue("age_years", null, db)?.let { if (it != doseCalcState.ageText) doseCalcState.ageText = it }
        getDisplayValue("sex", null, db)?.let {
            val fem = it == "female"
            if (fem != doseCalcState.isFemale) doseCalcState.isFemale = fem
        }
        getDisplayValue("creatinine_serum", "umol_L", db)?.let {
            if (it != doseCalcState.scrText) doseCalcState.scrText = it
        }
    }
}
