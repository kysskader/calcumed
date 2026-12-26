package by.med.vncalculator

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal data class AbxVariantSummary(
    val profile: String,
    val primaryLine: String,
    val alternativeLine: String,
    val stepDownOral: String
)

internal data class AbxNosologySummary(
    val id: String,
    val name: String,
    val category: String,
    val sourceProtocol: String,
    val variants: List<AbxVariantSummary>
)

internal data class AbxResistanceSummary(
    val genotype: String,
    val groupLabel: String,
    val possibleAbx: List<String>,
    val resistantTo: List<String>,
    val note: String
)

internal data class AbxBuilderResult(
    val nosologies: List<AbxNosologySummary>,
    val resistance: List<AbxResistanceSummary>,
    val renalHints: List<Pair<String, String>>,
    val reserveDrugs: List<String>,
    val incompatibilities: List<String>,
    val actions: List<String>
)

private val BETA_LACTAM_STEMS = listOf(
    "пенициллин", "амоксициллин", "ампициллин", "пиперациллин",
    "цефазолин", "цефуроксим", "цефотаксим", "цефтриаксон", "цефтазидим",
    "цефепим", "цефоперазон", "цефтаролин", "цефтобипрол", "цефидерокол",
    "меропенем", "имипенем", "дорипенем", "эртапенем", "карбапенем"
)

private fun drugBaseStem(rawName: String): String =
    rawName.substringBefore("(").trim().lowercase()

private fun matchesForbiddenCombo(combo: String, combinedLower: String, hasMultipleSelections: Boolean): Boolean {
    val c = combo.lowercase()
    return when {
        c.contains("карбапенем") -> listOf("меропенем", "имипенем", "дорипенем", "эртапенем").any { it in combinedLower }
        c.contains("амоксициллин/клавуланат") || c.contains("пиперациллин/тазобактам") ->
            "амоксициллин/клавуланат" in combinedLower || "амоксиклав" in combinedLower || "пиперациллин/тазобактам" in combinedLower
        c.contains("два бета-лактама") ->
            hasMultipleSelections && BETA_LACTAM_STEMS.any { it in combinedLower }
        c.contains("линезолид") -> "линезолид" in combinedLower
        c.contains("ванкомицин") -> "ванкомицин" in combinedLower
        c.contains("флуконазол") -> "флуконазол" in combinedLower
        c.contains("вориконазол") -> "вориконазол" in combinedLower
        c.contains("цефтриаксон") -> "цефтриаксон" in combinedLower
        else -> false
    }
}

internal fun buildAntibioticRegimen(
    db: AntibioticsKnowledgeBase,
    selectedNosologyIds: List<String>,
    selectedGenotypes: List<String>,
    allergyMode: Int,
    isIcuOrSepsis: Boolean,
    needSourceControl: Boolean,
    gfr: Double?
): AbxBuilderResult {
    val byId = db.nosologies.associateBy { it.id }
    val selectedNosologies = selectedNosologyIds.mapNotNull { byId[it] }
    val nosologySummaries = selectedNosologies.map { entry ->
        AbxNosologySummary(
            id = entry.id,
            name = entry.name,
            category = entry.category,
            sourceProtocol = entry.sourceProtocol,
            variants = entry.variants.map { v ->
                AbxVariantSummary(
                    profile = v.severityOrProfile,
                    primaryLine = v.empiricalFirstLine,
                    alternativeLine = v.betaLactamAllergyOrAlternative,
                    stepDownOral = v.stepDownOral
                )
            }
        )
    }

    val resistanceSummaries = db.resistanceApp7.entries
        .filter { it.genotype in selectedGenotypes }
        .map { r ->
            AbxResistanceSummary(
                genotype = r.genotype,
                groupLabel = r.groupLabel,
                possibleAbx = r.possibleAbx,
                resistantTo = r.resistantTo,
                note = r.note
            )
        }

    val combinedTextLower = buildString {
        nosologySummaries.forEach { n ->
            n.variants.forEach { v ->
                if (allergyMode != 2) append(v.primaryLine).append('\n')
                append(v.alternativeLine).append('\n')
            }
        }
        resistanceSummaries.forEach { r ->
            append(r.possibleAbx.joinToString(", ")).append('\n')
        }
    }.lowercase()

    // Reserve drugs (Прил. 4)
    val reserveDrugs = db.reserveAntibiotics.filter { raw ->
        val stem = drugBaseStem(raw)
        (stem.length >= 4 && stem in combinedTextLower) ||
            (stem.contains("колистиметат") && "колистин" in combinedTextLower)
    }.distinct()

    // Renal dose adjustments for eGFR < 60
    val renalHints = if (gfr != null && gfr < 60.0) {
        val seen = mutableSetOf<String>()
        db.drugs.mapNotNull { drug ->
            val stem = drugBaseStem(drug.name)
            if (stem.length < 4 || stem !in combinedTextLower || !seen.add(drug.name)) return@mapNotNull null
            val matched = extractMatchedRenalRegimen(drug.renalAdjustment, gfr) ?: return@mapNotNull null
            drug.name to matched
        }.take(8)
    } else emptyList()

    // Incompatibilities & warnings
    val incompatibilities = mutableListOf<String>()
    resistanceSummaries.forEach { r ->
        incompatibilities.add("${r.genotype}: неэффективны — ${r.resistantTo.joinToString(", ")}")
    }
    if (allergyMode == 2) {
        incompatibilities.add("Тяжёлая аллергия на β-лактамы (анафилаксия / SCAR): стандартные β-лактамы исключены — используйте альтернативные схемы.")
        incompatibilities.addAll(db.crossAllergyRules)
    } else if (allergyMode == 1) {
        incompatibilities.addAll(db.crossAllergyRules.drop(1))
    }

    val hasMultipleSelections = (selectedNosologies.size + resistanceSummaries.size) >= 2
    db.forbiddenCombinations.forEach { (combo, reason) ->
        if (matchesForbiddenCombo(combo, combinedTextLower, hasMultipleSelections)) {
            incompatibilities.add("$combo: $reason")
        }
    }

    // Actions
    val actions = mutableListOf<String>()
    actions.add("Забор посевов (кровь × 2, моча/мокрота/отделяемое очага) ДО первой дозы АБ (не задерживать > 45–60 мин при шоке).")
    if (needSourceControl) {
        actions.add("Обязательный контроль очага (Source Control): дренирование, вскрытие абсцесса, удаление инфицированного катетера.")
    }
    if (isIcuOrSepsis) {
        actions.add("При сепсисе/ОРИТ: первая доза в течение 1 часа + продлённая инфузия β-лактамов (3–4 ч).")
    }
    if (reserveDrugs.isNotEmpty()) {
        actions.add("Препараты резерва (Приложение 4): требуется согласование по п. 2 Приказа МЗ РБ № 522.")
    }
    actions.add("Переоценка схемы через 48–72 часа (посевы, деэскалация и критерии IVOS).")

    return AbxBuilderResult(
        nosologies = nosologySummaries,
        resistance = resistanceSummaries,
        renalHints = renalHints,
        reserveDrugs = reserveDrugs,
        incompatibilities = incompatibilities.distinct(),
        actions = actions
    )
}

internal fun formatAbxBuilderCopyText(
    result: AbxBuilderResult,
    allergyMode: Int,
    egfrNote: String
): String = buildString {
    append("Подбор схемы АБТ (Приказ МЗ РБ № 522)\n")
    val allergyLabel = when (allergyMode) {
        1 -> "Нетяжёлая сыпь"
        2 -> "Анафилаксия / SCAR"
        else -> "Нет"
    }
    append("Аллергия на β-лактамы: $allergyLabel\n")
    append("Почки: $egfrNote\n")

    if (result.nosologies.isNotEmpty()) {
        append("\nСхемы по нозологиям:\n")
        result.nosologies.forEach { n ->
            append("\n• ${n.name} (${n.sourceProtocol})\n")
            n.variants.forEach { v ->
                if (v.profile.isNotBlank()) append("  [${v.profile}]\n")
                if (allergyMode == 2) {
                    if (v.alternativeLine.isNotBlank()) append("  Аллергия / альтернатива: ${v.alternativeLine}\n")
                    if (v.primaryLine.isNotBlank()) append("  ⚠ Стандарт (осторожно при анафилаксии): ${v.primaryLine}\n")
                } else {
                    if (v.primaryLine.isNotBlank()) append("  Выбор: ${v.primaryLine}\n")
                    if (v.alternativeLine.isNotBlank()) append("  Альтернатива / аллергия: ${v.alternativeLine}\n")
                }
                if (v.stepDownOral.isNotBlank()) append("  Переход на п/о: ${v.stepDownOral}\n")
            }
        }
    }

    if (result.resistance.isNotEmpty()) {
        append("\nКоррекция по Приложению 7:\n")
        result.resistance.forEach { r ->
            append("• ${r.genotype}: возможны — ${r.possibleAbx.joinToString(", ")}\n")
            if (r.note.isNotBlank()) append("  Примечание: ${r.note}\n")
        }
    }

    if (result.renalHints.isNotEmpty()) {
        append("\nКоррекция доз при СКФ < 60:\n")
        result.renalHints.forEach { (name, regimen) ->
            append("• $name: $regimen\n")
        }
    }

    if (result.reserveDrugs.isNotEmpty()) {
        append("\nПрепараты резерва (Прил. 4): ${result.reserveDrugs.joinToString(", ")}\n")
    }

    if (result.incompatibilities.isNotEmpty()) {
        append("\nНесовместимо / Исключено / Аллергия:\n")
        result.incompatibilities.forEach { append("• $it\n") }
    }

    if (result.actions.isNotEmpty()) {
        append("\nОбязательные действия:\n")
        result.actions.forEach { append("• $it\n") }
    }
}.trimEnd()

private fun resistanceChipLabel(genotype: String): String =
    if (genotype.contains("mecA")) "$genotype (MRSA)" else genotype

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AntibioticBuilderScreen(
    doseCalcState: DoseCalculatorUiState,
    cardScale: Float,
    onClose: () -> Unit,
    onOpenDoseCalc: () -> Unit = {}
) {
    val context = LocalContext.current
    val primary = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error
    val db = VnCalculatorEngine.antibioticsDb

    if (db == null) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("База Приказа № 522 не загружена", fontWeight = FontWeight.Bold, fontSize = 15.sp * cardScale, color = errorColor)
                OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
                    Text("Закрыть")
                }
            }
        }
        return
    }

    var searchQuery by remember { mutableStateOf("") }
    var showAllNosologies by remember { mutableStateOf(false) }
    val selectedNosologyIds = remember { mutableStateListOf<String>() }
    val selectedGenotypes = remember { mutableStateListOf<String>() }
    var isIcuOrSepsis by remember { mutableStateOf(false) }
    var needSourceControl by remember { mutableStateOf(false) }
    var allergyMode by remember { mutableIntStateOf(0) } // 0 нет, 1 нетяж. сыпь, 2 анафилаксия/SCAR

    val gfr = remember(doseCalcState.scrText, doseCalcState.ageText, doseCalcState.isFemale) {
        val cr = doseCalcState.scrText.replace(',', '.').toDoubleOrNull()
        val age = doseCalcState.ageText.replace(',', '.').toDoubleOrNull()
        if (cr != null && age != null && cr > 0) calculateCkdEpi2021(cr, age, doseCalcState.isFemale) else null
    }

    val egfrNote = remember(gfr) {
        if (gfr != null) {
            "рСКФ ≈ ${gfr.toInt()} мл/мин/1,73 м²" + when {
                gfr < 30.0 -> " — ОБЯЗАТЕЛЬНА редукция доз!"
                gfr < 60.0 -> " — проверьте интервал/дозу ниже."
                else -> " — стандартные дозы."
            }
        } else "СКФ не рассчитана — при ХБП/ОПП проверьте коррекцию в «СКФ и дозы»."
    }

    val filteredNosologies = remember(db.nosologies, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) db.nosologies
        else db.nosologies.filter { n ->
            n.name.lowercase().contains(q) ||
                n.category.lowercase().contains(q) ||
                n.icd10Codes.any { it.lowercase().contains(q) } ||
                n.probablePathogens.any { it.lowercase().contains(q) } ||
                n.keywords.any { it.lowercase().contains(q) }
        }
    }

    val visibleNosologies = if (searchQuery.isNotBlank() || showAllNosologies) {
        filteredNosologies
    } else {
        filteredNosologies.take(6)
    }

    val result = remember(
        db,
        selectedNosologyIds.toList(),
        selectedGenotypes.toList(),
        allergyMode,
        isIcuOrSepsis,
        needSourceControl,
        gfr
    ) {
        buildAntibioticRegimen(
            db = db,
            selectedNosologyIds = selectedNosologyIds.toList(),
            selectedGenotypes = selectedGenotypes.toList(),
            allergyMode = allergyMode,
            isIcuOrSepsis = isIcuOrSepsis,
            needSourceControl = needSourceControl,
            gfr = gfr
        )
    }

    val hasSelection = selectedNosologyIds.isNotEmpty() || selectedGenotypes.isNotEmpty()
    val copyText = remember(result, allergyMode, egfrNote) {
        formatAbxBuilderCopyText(result, allergyMode, egfrNote)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Подбор схемы АБТ (№ 522)", fontWeight = FontWeight.Bold, fontSize = 16.sp * cardScale, color = primary)
                    Text(
                        "Все ${db.nosologies.size} нозологий, Приложение 7, несовместимость и СКФ",
                        fontSize = 11.8.sp * cardScale,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.Close, contentDescription = "Закрыть подбор")
                }
            }
        }

        // Block 1: Nosologies (Приказ № 522)
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("1. Нозологии (Приказ № 522)", fontWeight = FontWeight.Bold, fontSize = 13.5.sp * cardScale, color = primary)
                    ModuleSearchBar(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = "Поиск по диагнозу, МКБ-10, возбудителю..."
                    )

                    if (selectedNosologyIds.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            selectedNosologyIds.forEach { id ->
                                val item = db.nosologies.firstOrNull { it.id == id } ?: return@forEach
                                FilterChip(
                                    selected = true,
                                    onClick = { selectedNosologyIds.remove(id) },
                                    label = { Text(item.name, fontSize = 11.5.sp * cardScale, maxLines = 1) },
                                    trailingIcon = {
                                        Icon(Icons.Default.Close, contentDescription = "Убрать", modifier = Modifier.size(15.dp))
                                    }
                                )
                            }
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }

                    if (visibleNosologies.isEmpty()) {
                        Text(
                            "По запросу «$searchQuery» нозологий не найдено.",
                            fontSize = 12.sp * cardScale,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            visibleNosologies.forEach { n ->
                                val isSel = n.id in selectedNosologyIds
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (isSel) selectedNosologyIds.remove(n.id) else selectedNosologyIds.add(n.id)
                                        }
                                        .padding(vertical = 6.dp, horizontal = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            n.name,
                                            fontSize = 12.5.sp * cardScale,
                                            fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (isSel) primary else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            "${n.category} • ${n.setting}",
                                            fontSize = 11.sp * cardScale,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = if (isSel) Icons.Default.Check else Icons.Default.Add,
                                        contentDescription = if (isSel) "Выбрано" else "Добавить",
                                        tint = if (isSel) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                HorizontalDivider(thickness = 0.4.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                            }
                        }
                        if (searchQuery.isBlank() && filteredNosologies.size > 6) {
                            TextButton(
                                onClick = { showAllNosologies = !showAllNosologies },
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text(
                                    if (showAllNosologies) "Свернуть список" else "Показать все (${filteredNosologies.size})",
                                    fontSize = 12.2.sp * cardScale
                                )
                            }
                        }
                    }
                }
            }
        }

        // Block 2: Resistance (Appendix 7) & risk factors
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("2. Резистентность (Приложение 7) и факторы риска", fontWeight = FontWeight.Bold, fontSize = 13.5.sp * cardScale, color = primary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        db.resistanceApp7.entries.forEach { entry ->
                            val sel = entry.genotype in selectedGenotypes
                            FilterChip(
                                selected = sel,
                                onClick = {
                                    if (sel) selectedGenotypes.remove(entry.genotype) else selectedGenotypes.add(entry.genotype)
                                },
                                label = { Text(resistanceChipLabel(entry.genotype), fontSize = 11.5.sp * cardScale) }
                            )
                        }
                        FilterChip(
                            selected = isIcuOrSepsis,
                            onClick = { isIcuOrSepsis = !isIcuOrSepsis },
                            label = { Text("ОРИТ / сепсис", fontSize = 11.5.sp * cardScale) }
                        )
                        FilterChip(
                            selected = needSourceControl,
                            onClick = { needSourceControl = !needSourceControl },
                            label = { Text("Нужна санация очага", fontSize = 11.5.sp * cardScale) }
                        )
                    }
                }
            }
        }

        // Block 3: Beta-lactam allergy & renal function
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("3. Аллергия на β-лактамы и почки", fontWeight = FontWeight.Bold, fontSize = 13.5.sp * cardScale, color = primary)
                    ClinicalSegmentedTrack(
                        options = listOf("Нет", "Сыпь", "Анафилаксия"),
                        selectedIndex = allergyMode,
                        onSelect = { allergyMode = it },
                        cardScale = cardScale
                    )
                    Text(egfrNote, fontSize = 12.2.sp * cardScale, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = onOpenDoseCalc, contentPadding = PaddingValues(0.dp)) {
                        Text("Открыть расчёт СКФ и доз АБ →", fontSize = 12.2.sp * cardScale)
                    }
                }
            }
        }

        if (hasSelection) {
            // Result 1: Nosology regimens
            if (result.nosologies.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                        border = BorderStroke(1.dp, primary.copy(alpha = 0.35f))
                    ) {
                        Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Схемы по нозологиям (Приказ № 522)", fontWeight = FontWeight.Bold, fontSize = 14.8.sp * cardScale, color = primary)
                            result.nosologies.forEachIndexed { idx, n ->
                                if (idx > 0) {
                                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(n.name, fontWeight = FontWeight.Bold, fontSize = 13.2.sp * cardScale, color = MaterialTheme.colorScheme.onSurface)
                                    Text(n.sourceProtocol, fontSize = 11.sp * cardScale, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    val lines = buildList {
                                        n.variants.forEach { v ->
                                            if (v.profile.isNotBlank()) add("Профиль: ${v.profile}")
                                            if (allergyMode == 2) {
                                                if (v.alternativeLine.isNotBlank()) add("Аллергия / альтернатива: ${v.alternativeLine}")
                                                if (v.primaryLine.isNotBlank()) add("⚠ Стандарт (осторожно при анафилаксии): ${v.primaryLine}")
                                            } else {
                                                if (v.primaryLine.isNotBlank()) add("Терапия выбора: ${v.primaryLine}")
                                                if (v.alternativeLine.isNotBlank()) add("Альтернатива / аллергия: ${v.alternativeLine}")
                                            }
                                            if (v.stepDownOral.isNotBlank()) add("Переход на п/о: ${v.stepDownOral}")
                                        }
                                    }
                                    if (lines.isNotEmpty()) {
                                        FormattedClinicalLines(lines.joinToString("\n"), cardScale, primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Result 2: Appendix 7 resistance correction
            if (result.resistance.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f),
                        border = BorderStroke(0.9.dp, primary.copy(alpha = 0.35f))
                    ) {
                        Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Коррекция по Приложению 7", fontWeight = FontWeight.Bold, fontSize = 14.2.sp * cardScale, color = primary)
                            val lines = buildList {
                                result.resistance.forEach { r ->
                                    add("${r.genotype} (${r.groupLabel}): ${r.possibleAbx.joinToString(", ")}")
                                    if (r.note.isNotBlank()) add("Примечание: ${r.note}")
                                }
                            }
                            FormattedClinicalLines(lines.joinToString("\n"), cardScale, primary)
                        }
                    }
                }
            }

            // Result 3: Renal dosing hints
            if (result.renalHints.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(0.9.dp, primary.copy(alpha = 0.35f))
                    ) {
                        Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "Коррекция доз при СКФ ${gfr?.toInt() ?: "< 60"} мл/мин",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp * cardScale,
                                color = primary
                            )
                            val lines = result.renalHints.map { (name, regimen) -> "$name: $regimen" }
                            FormattedClinicalLines(lines.joinToString("\n"), cardScale, primary)
                        }
                    }
                }
            }

            // Result 4: Reserve drugs (Appendix 4)
            if (result.reserveDrugs.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.32f),
                        border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f))
                    ) {
                        Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "Препараты резерва (Приложение 4)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp * cardScale,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            FormattedClinicalLines(
                                "Упомянуты: ${result.reserveDrugs.joinToString(", ")}\n${db.reserveRule}",
                                cardScale,
                                MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
            }

            // Result 5: Incompatibilities / Excluded / Allergy
            if (result.incompatibilities.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = errorColor.copy(alpha = 0.08f),
                        border = BorderStroke(0.9.dp, errorColor.copy(alpha = 0.35f))
                    ) {
                        Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = errorColor, modifier = Modifier.size(18.dp))
                                Text(
                                    "Несовместимо / Исключено / Аллергия",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp * cardScale,
                                    color = errorColor
                                )
                            }
                            FormattedClinicalLines(result.incompatibilities.joinToString("\n"), cardScale, errorColor)
                        }
                    }
                }
            }

            // Result 6: Mandatory actions
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                ) {
                    Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Обязательные действия", fontWeight = FontWeight.Bold, fontSize = 13.5.sp * cardScale, color = primary)
                        FormattedClinicalLines(result.actions.joinToString("\n"), cardScale, primary)
                    }
                }
            }

            // Bottom copy button
            item {
                OutlinedButton(
                    onClick = { copyAssignmentText(context, "Схема АБТ", copyText) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Скопировать всю схему", fontSize = 12.8.sp * cardScale)
                }
            }
        }
    }
}
