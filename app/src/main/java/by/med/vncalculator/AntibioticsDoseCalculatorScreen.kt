package by.med.vncalculator

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

internal const val DOSE_DOCTOR_DISCLAIMER = "Окончательное решение в выборе препарата и дозы принимает лечащий врач."

private var cachedDrugInstructions: Map<String, String>? = null

private fun normalizeInnKey(drugName: String): String =
    drugName
        .substringBefore('(')
        .substringBefore('/')
        .replace(Regex("""\b\d+(?:[.,]\d+)?\s*(?:мг|г|мкг|мл|ед|%)\b""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\s+"""), " ")
        .trim()
        .lowercase(Locale.ROOT)

internal fun getDrugInstructionUrl(context: android.content.Context, drugId: String, drugName: String): String? {
    val map = cachedDrugInstructions ?: runCatching {
        val raw = context.assets.open("drug_instructions.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val obj = org.json.JSONObject(raw)
        val out = mutableMapOf<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next().trim().lowercase(Locale.ROOT)
            val v = obj.optString(k).trim()
            if (v.isNotBlank()) out[k] = v
        }
        out
    }.getOrDefault(emptyMap()).also { cachedDrugInstructions = it }
    return map[drugId.trim().lowercase(Locale.ROOT)]?.takeIf { it.isNotBlank() }
        ?: map[normalizeInnKey(drugName)]?.takeIf { it.isNotBlank() }
}

internal fun openDrugInstructionUrl(context: android.content.Context, url: String) {
    runCatching {
        context.startActivity(
            android.content.Intent(
                android.content.Intent.ACTION_VIEW,
                android.net.Uri.parse(url)
            ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.onFailure {
        android.widget.Toast.makeText(context, "Не удалось открыть инструкцию", android.widget.Toast.LENGTH_SHORT).show()
    }
}

@Stable
class DoseCalculatorUiState(initialDrug: DrugCalculatorEntry? = null) {
    var renalCalcMode by mutableStateOf(RenalCalcMode.CKD)
    var weightText by mutableStateOf("75")
    var ageText by mutableStateOf("35")
    var scrText by mutableStateOf("")
    var baselineScrText by mutableStateOf("")
    var heightText by mutableStateOf("")
    var gfrManualText by mutableStateOf("")
    var isGfrAutoFilled by mutableStateOf(false)
    var isFemale by mutableStateOf(false)
    var isChild by mutableStateOf(false)
    var selectedDrugId by mutableStateOf(initialDrug?.id ?: "")
    var drugSearchText by mutableStateOf(initialDrug?.name ?: "")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AntibioticsDoseCalculatorSection(
    db: AntibioticsKnowledgeBase,
    cardScale: Float,
    titleStyle: TextStyle,
    bodyStyle: TextStyle,
    onOpenRulesWithQuery: (String) -> Unit = {},
    state: DoseCalculatorUiState = remember(db) { DoseCalculatorUiState(db.drugs.firstOrNull()) }
) {
    val context = LocalContext.current

    if (state.selectedDrugId.isBlank() && db.drugs.isNotEmpty()) {
        val first = db.drugs.first()
        state.selectedDrugId = first.id
        if (state.drugSearchText.isBlank()) state.drugSearchText = first.name
    }

    var drugDropdownExpanded by remember { mutableStateOf(false) }

    val selectedDrug = db.drugs.firstOrNull { it.id == state.selectedDrugId } ?: db.drugs.firstOrNull()
    val weightKg = state.weightText.replace(',', '.').toDoubleOrNull()?.coerceIn(0.5, 300.0)
    val ageYears = state.ageText.replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 120.0)
    val scrVal = state.scrText.replace(',', '.').toDoubleOrNull()
    val baselineScrVal = state.baselineScrText.replace(',', '.').toDoubleOrNull()
    val heightCm = state.heightText.replace(',', '.').toDoubleOrNull()?.coerceIn(30.0, 260.0)

    LaunchedEffect(scrVal, ageYears, weightKg, heightCm, state.isFemale, state.isChild, state.renalCalcMode, state.scrText) {
        if (!state.isChild) {
            if (state.scrText.isBlank()) {
                if (state.isGfrAutoFilled) {
                    state.gfrManualText = ""
                    state.isGfrAutoFilled = false
                }
            } else if (scrVal != null && ageYears != null) {
                val computed = calculateRenalFunctionValue(
                    mode = state.renalCalcMode,
                    scrMicromolPerL = scrVal,
                    ageYears = ageYears,
                    weightKg = weightKg,
                    heightCm = heightCm,
                    isFemale = state.isFemale
                )
                if (computed != null) {
                    state.gfrManualText = String.format(Locale.US, "%.1f", computed)
                    state.isGfrAutoFilled = true
                }
            }
        }
    }

    val pediatricSchwartzGfr = remember(state.isChild, heightCm, scrVal) {
        if (state.isChild) {
            calculateBedsideSchwartzGfr(heightCm = heightCm, scrMicromolPerL = scrVal)
        } else {
            null
        }
    }
    val gfrVal = if (state.isChild) {
        pediatricSchwartzGfr
    } else {
        state.gfrManualText.replace(',', '.').toDoubleOrNull()?.coerceIn(1.0, 250.0)
    }
    val hasRenalInput = if (state.isChild) {
        pediatricSchwartzGfr != null
    } else {
        state.scrText.isNotBlank() || state.gfrManualText.isNotBlank()
    }

    val computedRenalValue = remember(state.isChild, state.renalCalcMode, scrVal, ageYears, weightKg, heightCm, state.isFemale) {
        if (!state.isChild && scrVal != null && ageYears != null) {
            calculateRenalFunctionValue(
                mode = state.renalCalcMode,
                scrMicromolPerL = scrVal,
                ageYears = ageYears,
                weightKg = weightKg,
                heightCm = heightCm,
                isFemale = state.isFemale
            )
        } else {
            null
        }
    }
    val effectiveCrClForAki = computedRenalValue ?: gfrVal

    val ckdDeindexedGfr = remember(state.isChild, state.renalCalcMode, gfrVal, weightKg, heightCm) {
        if (!state.isChild && state.renalCalcMode == RenalCalcMode.CKD && gfrVal != null) {
            calculateDeindexedGfr(gfrPer173 = gfrVal, weightKg = weightKg, heightCm = heightCm)
        } else {
            null
        }
    }

    val akiEval = remember(state.isChild, state.renalCalcMode, scrVal, baselineScrVal, effectiveCrClForAki) {
        if (!state.isChild && state.renalCalcMode == RenalCalcMode.AKI) {
            evaluateAkiStage(scrVal, baselineScrVal, effectiveCrClForAki)
        } else {
            null
        }
    }

    val filteredDrugs = remember(db.drugs, state.drugSearchText, selectedDrug) {
        val q = state.drugSearchText.trim().lowercase()
        if (q.isBlank() || (selectedDrug != null && q == selectedDrug.name.lowercase())) {
            db.drugs
        } else {
            val matched = db.drugs.filter {
                it.name.lowercase().contains(q) ||
                        it.atcCode.lowercase().contains(q) ||
                        it.group.lowercase().contains(q)
            }
            matched.ifEmpty { db.drugs }
        }
    }

    val drugSortMode = AppSettings.drugListSortMode
    val sortedDrugs = remember(filteredDrugs) {
        filteredDrugs.sortedBy { it.name.lowercase(Locale.getDefault()) }
    }
    val groupedDrugs = remember(sortedDrugs) {
        sortedDrugs
            .groupBy { it.group.substringBefore(" (").trim().ifBlank { "Прочие препараты" } }
            .toSortedMap(String.CASE_INSENSITIVE_ORDER)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 16.dp)
    ) {
        if (!state.isChild) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RenalCalcMode.entries.forEach { mode ->
                        WebPillButton(
                            text = mode.title,
                            selected = state.renalCalcMode == mode,
                            onClick = {
                                if (state.renalCalcMode != mode) {
                                    state.renalCalcMode = mode
                                    if (state.scrText.isBlank() && state.isGfrAutoFilled) {
                                        state.gfrManualText = ""
                                        state.isGfrAutoFilled = false
                                    }
                                }
                            },
                            cardScale = cardScale,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WebPillButton(
                            text = "Взрослый",
                            selected = !state.isChild,
                            onClick = { state.isChild = false },
                            cardScale = cardScale,
                            horizontalPadding = 16.dp
                        )
                        WebPillButton(
                            text = "Ребёнок",
                            selected = state.isChild,
                            onClick = { state.isChild = true },
                            cardScale = cardScale,
                            horizontalPadding = 16.dp
                        )
                    if (!state.isChild) {
                            WebPillButton(
                                text = "М",
                                selected = !state.isFemale,
                                onClick = { state.isFemale = false },
                                cardScale = cardScale,
                                horizontalPadding = 14.dp
                            )
                            WebPillButton(
                                text = "Ж",
                                selected = state.isFemale,
                                onClick = { state.isFemale = true },
                                cardScale = cardScale,
                                horizontalPadding = 14.dp
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        WebLabeledInputField(
                            label = "Вес (кг)",
                            value = state.weightText,
                            onValueChange = { state.weightText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                            placeholder = "например, 75",
                            cardScale = cardScale,
                            modifier = Modifier.weight(1f)
                        )
                        WebLabeledInputField(
                            label = "Возраст (лет)",
                            value = state.ageText,
                            onValueChange = { state.ageText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                            placeholder = "например, 35",
                            cardScale = cardScale,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (state.isChild) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Необязательно — для расчёта детского СКФ (формула Шварца 2009)",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp * cardScale),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                WebLabeledInputField(
                                    label = "Рост (см)",
                                    value = state.heightText,
                                    onValueChange = { state.heightText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                    placeholder = "опционально",
                                    cardScale = cardScale,
                                    modifier = Modifier.weight(1f)
                                )
                                WebLabeledInputField(
                                    label = "Креатинин (мкмоль/л)",
                                    value = state.scrText,
                                    onValueChange = { state.scrText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                    placeholder = "опционально",
                                    cardScale = cardScale,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pediatricSchwartzGfr != null) {
                                val pStage = getCkdStageLabel(pediatricSchwartzGfr)
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.30f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "рСКФ (Шварц): ${formatDoseNumber(pediatricSchwartzGfr)} мл/мин/1.73 м² ($pStage)",
                                            style = bodyStyle,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (pediatricSchwartzGfr < 60.0) {
                                                "Сниженная функция почек — учтено в рекомендации ниже."
                                            } else {
                                                "Формула: 36,5 × Рост (см) / Креатинин (мкмоль/л)"
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (!state.isChild) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            WebLabeledInputField(
                                label = "Креатинин (мкмоль/л)",
                                value = state.scrText,
                                onValueChange = { state.scrText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                placeholder = "например, 95",
                                cardScale = cardScale,
                                modifier = Modifier.weight(1f)
                            )
                            WebLabeledInputField(
                                label = if (state.renalCalcMode == RenalCalcMode.AKI) "рКК (мл/мин)" else "рСКФ (мл/мин/1.73м²)",
                                value = state.gfrManualText,
                                onValueChange = {
                                    state.gfrManualText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }
                                    state.isGfrAutoFilled = false
                                },
                                placeholder = "",
                                cardScale = cardScale,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (state.renalCalcMode == RenalCalcMode.CKD) {
                            WebLabeledInputField(
                                label = "Рост (см)",
                                value = state.heightText,
                                onValueChange = { state.heightText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                placeholder = "опционально",
                                cardScale = cardScale,
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (gfrVal != null) {
                                val ckdSummary = getCkdStatusSummary(gfrVal)
                                val isLowGfr = gfrVal < 45.0
                                ClinicalReadoutPanel(
                                    accentColor = MaterialTheme.colorScheme.primary,
                                    isWarning = isLowGfr,
                                    headerLabel = "CKD-EPI 2021",
                                    statusBadge = ckdSummary.headline
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.Bottom,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = formatDoseNumber(gfrVal),
                                            fontSize = 28.sp * cardScale,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isLowGfr) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "мл/мин/1,73 м²",
                                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp * cardScale),
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(bottom = 4.dp)
                                        )
                                    }
                                    if (ckdDeindexedGfr != null) {
                                        Text(
                                            text = "С учётом ППТ: ${formatDoseNumber(ckdDeindexedGfr)} мл/мин",
                                            style = bodyStyle,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                    Text(
                                        text = ckdSummary.caveatNote,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                                        fontStyle = FontStyle.Italic,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null
                                            ) { onOpenRulesWithQuery("ХБП") }
                                            .padding(top = 2.dp)
                                    ) {
                                        Text(
                                            text = "Подробнее в справке (ХБП, А1–А3, правила)",
                                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale),
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            textDecoration = TextDecoration.Underline
                                        )
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                WebLabeledInputField(
                                    label = "Исх. Cr (мкмоль/л)",
                                    value = state.baselineScrText,
                                    onValueChange = { state.baselineScrText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                    placeholder = "опционально",
                                    cardScale = cardScale,
                                    modifier = Modifier.weight(1f)
                                )
                                WebLabeledInputField(
                                    label = "Рост (см)",
                                    value = state.heightText,
                                    onValueChange = { state.heightText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                    placeholder = "опционально",
                                    cardScale = cardScale,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (akiEval != null) {
                                val akiLoadingNote = "Нагрузочная доза при снижении СКФ/ОПП не уменьшается, изменяется поддерживающая доза."
                                if (akiEval.isCriticalRed) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = akiEval.description,
                                                style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp * cardScale),
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                            if (akiEval.warningText != null) {
                                                Text(
                                                    text = akiEval.warningText,
                                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp * cardScale),
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MaterialTheme.colorScheme.onErrorContainer
                                                )
                                            }
                                            HorizontalDivider(color = MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
                                            Text(
                                                text = akiLoadingNote,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp * cardScale),
                                                fontStyle = FontStyle.Italic,
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        }
                                    }
                                } else {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = akiEval.description,
                                                style = bodyStyle,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                            Text(
                                                text = akiLoadingNote,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp * cardScale),
                                                fontStyle = FontStyle.Italic,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Поиск и выбор препарата",
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp * cardScale),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 2.dp)
                )

                val animMode = AppSettings.animationMode
                val accentColor = MaterialTheme.colorScheme.primary
                val borderColor = rememberIosCardBorderColor(drugDropdownExpanded, accentColor, animMode)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    border = BorderStroke(1.dp, borderColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                    if (state.drugSearchText.isEmpty()) {
                                        Text(
                                            text = "Введите название препарата...",
                                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp * cardScale),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = state.drugSearchText,
                                        onValueChange = { typed ->
                                            state.drugSearchText = typed
                                            drugDropdownExpanded = true
                                            val exactMatch = db.drugs.firstOrNull {
                                                it.name.equals(typed.trim(), ignoreCase = true)
                                            }
                                            if (exactMatch != null) {
                                                state.selectedDrugId = exactMatch.id
                                            }
                                        },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                                            fontSize = 15.sp * cardScale,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        cursorBrush = SolidColor(accentColor),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (state.drugSearchText.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            state.drugSearchText = ""
                                            drugDropdownExpanded = true
                                        },
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Clear,
                                            contentDescription = "Очистить",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { drugDropdownExpanded = !drugDropdownExpanded },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = if (drugDropdownExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                        contentDescription = if (drugDropdownExpanded) "Свернуть список" else "Раскрыть список",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            val dropdownBody: @Composable () -> Unit = {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    HorizontalDivider(
                                        thickness = 0.5.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                                    )
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 280.dp)
                                            .verticalScroll(rememberScrollState())
                                    ) {
                                        if (drugSortMode == DrugListSortMode.ALPHABETICAL) {
                                            sortedDrugs.forEachIndexed { index, drug ->
                                                if (index > 0) {
                                                    HorizontalDivider(
                                                        thickness = 0.5.dp,
                                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                                    )
                                                }
                                                val isSelected = drug.id == state.selectedDrugId
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            state.selectedDrugId = drug.id
                                                            state.drugSearchText = drug.name
                                                            drugDropdownExpanded = false
                                                        }
                                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = if (drug.isReserve) "${drug.name} — антибиотик резерва" else drug.name,
                                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp * cardScale),
                                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                        color = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurface,
                                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                                    )
                                                    if (isSelected) {
                                                        Icon(
                                                            imageVector = Icons.Default.Check,
                                                            contentDescription = "Выбрано",
                                                            tint = accentColor,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            groupedDrugs.entries.forEachIndexed { gIdx, (groupTitle, drugsInGroup) ->
                                                if (gIdx > 0) {
                                                    HorizontalDivider(
                                                        thickness = 0.5.dp,
                                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                                                    )
                                                }
                                                Text(
                                                    text = groupTitle,
                                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale),
                                                    fontWeight = FontWeight.Bold,
                                                    color = accentColor,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                                )
                                                drugsInGroup.forEachIndexed { dIdx, drug ->
                                                    HorizontalDivider(
                                                        thickness = 0.5.dp,
                                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                                    )
                                                    val isSelected = drug.id == state.selectedDrugId
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clickable {
                                                                state.selectedDrugId = drug.id
                                                                state.drugSearchText = drug.name
                                                                drugDropdownExpanded = false
                                                            }
                                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = if (drug.isReserve) "${drug.name} — антибиотик резерва" else drug.name,
                                                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp * cardScale),
                                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                            color = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurface,
                                                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                                                        )
                                                        if (isSelected) {
                                                            Icon(
                                                                imageVector = Icons.Default.Check,
                                                                contentDescription = "Выбрано",
                                                                tint = accentColor,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            IosExpandableContent(visible = drugDropdownExpanded, animMode = animMode) {
                                dropdownBody()
                            }
                    }
                }
            }
        }

        if (selectedDrug != null) {
            item {
                val calculatedPrimaryLine = buildExactCalculatedDoseLine(
                    drug = selectedDrug,
                    isChild = state.isChild,
                    weightKg = weightKg,
                    ageYears = ageYears,
                    gfrValue = gfrVal,
                    hasRenalInput = hasRenalInput,
                    renalMode = state.renalCalcMode
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selectedDrug.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp * cardScale),
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            if (selectedDrug.atcCode.isNotBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = selectedDrug.atcCode,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Text(
                            text = selectedDrug.group,
                            style = bodyStyle,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (selectedDrug.isReserve) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Антибиотик резерва (Приложение 4 к Приказу МЗ РБ № 522)",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale),
                                    fontWeight = FontWeight.Bold,
                                    fontStyle = FontStyle.Italic,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = calculatedPrimaryLine,
                                modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 13.5.sp * cardScale,
                                    lineHeight = 19.sp * cardScale
                                ),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)) {
                                    append(if (state.isChild) "Дозирование (дети):\n" else "Стандартная доза (взрослые):\n")
                                }
                                append(if (state.isChild) selectedDrug.pediatricDosing else selectedDrug.adultStandardDose)
                            },
                            style = bodyStyle
                        )

                    if (!state.isChild) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = buildAnnotatedString {
                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)) {
                                                append("Коррекция при почечной недостаточности:\n")
                                            }
                                            append(selectedDrug.renalAdjustment)
                                        },
                                        style = bodyStyle
                                    )
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text(
                                        text = buildAnnotatedString {
                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)) {
                                                append("Печёночная недостаточность:\n")
                                            }
                                            append(selectedDrug.hepaticAdjustment)
                                        },
                                        style = bodyStyle
                                    )
                                }
                            }
                        }

                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                    append("Беременность и лактация:\n")
                                }
                                append(selectedDrug.pregnancyLactation)
                            },
                            style = bodyStyle
                        )
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                    append("Правила введения:\n")
                                }
                                append(selectedDrug.administration)
                            },
                            style = bodyStyle
                        )
                        if (selectedDrug.warningsAndInteractions.isNotBlank()) {
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)) {
                                        append("Предупреждения и взаимодействия:\n")
                                    }
                                    append(selectedDrug.warningsAndInteractions)
                                },
                                style = bodyStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        val prescriptionText = buildString {
                            append("Препарат: ${selectedDrug.name}\n")
                            append("$calculatedPrimaryLine\n")
                            append("Путь и режим введения: ${selectedDrug.administration}")
                        }

                        Button(
                            onClick = { copyAssignmentText(context, "Назначение: ${selectedDrug.name}", prescriptionText) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Скопировать назначение")
                        }
                        val abxInstrUrl = remember(selectedDrug.id, selectedDrug.name) {
                            getDrugInstructionUrl(context, selectedDrug.id, selectedDrug.name)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = DOSE_DOCTOR_DISCLAIMER,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp * cardScale),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f).padding(end = 6.dp)
                            )
                            if (abxInstrUrl != null) {
                                TextButton(
                                    onClick = { openDrugInstructionUrl(context, abxInstrUrl) },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text("Инструкция ↗", fontSize = 11.5.sp * cardScale)
                                }
                            }
                        }

                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        Text(
                            text = buildString {
                                append("Источник: Приказ МЗ РБ № 522, Постановление МЗ РБ № 93 (ХБП/ОПП), инструкция по мед. применению")
                                if (selectedDrug.atcCode.isNotBlank()) append(" • ATC: ${selectedDrug.atcCode}")
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp * cardScale,
                                lineHeight = 14.sp * cardScale,
                                fontStyle = FontStyle.Italic
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WebPillButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    cardScale: Float,
    modifier: Modifier = Modifier,
    horizontalPadding: androidx.compose.ui.unit.Dp = 12.dp
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier
            .heightIn(min = 38.dp)
            .noRippleClickable(onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 8.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp * cardScale),
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WebLabeledInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    cardScale: Float,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp * cardScale),
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(
                width = if (isFocused) 1.5.dp else 1.dp,
                color = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            ),
            modifier = Modifier.fillMaxWidth().height(44.dp)
        ) {
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp)
            ) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp * cardScale),
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 15.sp * cardScale,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { isFocused = it.isFocused }
                )
            }
        }
    }
}
