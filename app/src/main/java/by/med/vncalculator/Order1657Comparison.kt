package by.med.vncalculator

data class Order1657Reference(
    val icd10: String,
    val diagnosisName: String,
    val durationLabel: String
)

fun parseDurationBoundsDays(durationText: String): Pair<Int?, Int?> {
    val clean = durationText.lowercase()
    val rangeRegex = Regex("""(\d+)\s*[–—-]\s*(\d+)""")
    rangeRegex.find(clean)?.let { m ->
        return m.groupValues[1].toIntOrNull() to m.groupValues[2].toIntOrNull()
    }
    val singleRegex = Regex("""(\d+)""")
    val single = singleRegex.find(clean)?.groupValues?.get(1)?.toIntOrNull()
    return if (clean.contains("до")) {
        null to single
    } else {
        single to single
    }
}