package by.med.vncalculator

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class AbxSubMode(val title: String) {
    NOSOLOGIES("Нозологии и микозы"),
    PAP("Периоперационная профилактика"),
    DOSES("Калькулятор СКФ"),
    RULES("Справочная информация")
}

internal fun copyAssignmentText(context: Context, title: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(title, text))
    Toast.makeText(context, "Назначение скопировано", Toast.LENGTH_SHORT).show()
}

private fun matchesQuery(query: String, vararg fields: String): Boolean {
    val q = query.trim().lowercase()
    if (q.isBlank()) return true
    return fields.any { it.lowercase().contains(q) }
}

private fun matchesQueryList(query: String, items: List<String>): Boolean {
    val q = query.trim().lowercase()
    if (q.isBlank()) return true
    return items.any { it.lowercase().contains(q) }
}

@Composable
internal fun Modifier.noRippleClickable(onClick: () -> Unit): Modifier =
    this.clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onClick
    )

@Composable
internal fun CompactOutlinedField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    readOnly: Boolean = false,
    leadingIcon: (@Composable (() -> Unit))? = null,
    trailingIcon: (@Composable (() -> Unit))? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    centerBoldDigits: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        readOnly = readOnly,
        singleLine = true,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        },
        textStyle = if (centerBoldDigits) {
            MaterialTheme.typography.bodyMedium.copy(
                fontSize = 15.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        } else {
            MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                lineHeight = 18.sp
            )
        },
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        keyboardOptions = keyboardOptions,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            unfocusedContainerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
            disabledContainerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
        ),
        modifier = modifier.heightIn(min = 46.dp)
    )
}

@Composable
internal fun NumericFieldWithUnitAfter(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    unit: String,
    modifier: Modifier = Modifier,
    readOnly: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        CompactOutlinedField(
            value = value,
            onValueChange = onValueChange,
            label = label,
            readOnly = readOnly,
            keyboardOptions = keyboardOptions,
            centerBoldDigits = true,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = unit,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AntibioticsTab(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    subMode: AbxSubMode,
    onOpenRulesWithQuery: (String) -> Unit = {},
    doseCalcState: DoseCalculatorUiState = remember { DoseCalculatorUiState(VnCalculatorEngine.antibioticsDb?.drugs?.firstOrNull()) }
) {
    val context = LocalContext.current
    val db = VnCalculatorEngine.antibioticsDb
    val compact = AppSettings.compactCards
    val cardScale = AppSettings.cardFontSize.cardTextScaleFactor
    val animMode = AppSettings.animationMode

    var selectedPapCategory by remember { mutableStateOf("Все") }
    var showPediatricPapCalc by rememberSaveable { mutableStateOf(false) }

    var papChildWeightText by remember { mutableStateOf("15") }
    var papChildYearsText by remember { mutableStateOf("3") }
    var papChildMonthsText by remember { mutableStateOf("0") }
    var selectedPapDrugId by remember { mutableStateOf(db?.pap?.pediatricPapCalc?.drugs?.firstOrNull()?.drugId ?: "") }
    var papDrugDropdownExpanded by remember { mutableStateOf(false) }

    val titleStyle = MaterialTheme.typography.titleSmall.copy(
        fontSize = 14.sp * cardScale,
        lineHeight = 19.sp * cardScale
    )
    val bodyStyle = MaterialTheme.typography.bodySmall.copy(
        fontSize = 12.sp * cardScale,
        lineHeight = 16.sp * cardScale
    )
    val rulesTitleStyle = MaterialTheme.typography.titleMedium.copy(
        fontSize = 15.sp * cardScale,
        lineHeight = 20.sp * cardScale
    )
    val rulesBodyStyle = MaterialTheme.typography.bodyMedium.copy(
        fontSize = 13.5.sp * cardScale,
        lineHeight = 18.5.sp * cardScale
    )
    val rulesSubheadingStyle = MaterialTheme.typography.labelLarge.copy(
        fontSize = 14.5.sp * cardScale,
        lineHeight = 19.sp * cardScale
    )

    if (db == null) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            Text(
                text = "Справочник antibiotics_522.json не найден. Проверьте файл в папке assets.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val papCategories = remember(db) { listOf("Все") + db.pap.procedures.map { it.category }.distinct() }

    Column(
        modifier = Modifier.fillMaxSize().padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (subMode != AbxSubMode.DOSES) {
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                AbxSearchBar(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = when (subMode) {
                        AbxSubMode.NOSOLOGIES -> "Поиск: МКБ-10, возбудитель, диагноз..."
                        AbxSubMode.PAP -> "Поиск: операция, орган..."
                        AbxSubMode.RULES -> "Поиск: ХБП, альбуминурия, ПКТ, EUCAST..."
                        AbxSubMode.DOSES -> ""
                    }
                )
            }
        }

        when (subMode) {
            AbxSubMode.NOSOLOGIES -> {
                AntibioticsNosologiesSection(
                    db = db,
                    searchQuery = searchQuery,
                    compact = compact,
                    cardScale = cardScale,
                    animMode = animMode,
                    titleStyle = titleStyle,
                    bodyStyle = bodyStyle
                )
            }

            AbxSubMode.PAP -> {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "Раздел хирургии",
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp * cardScale),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 2.dp)
                    )
                    var papCatExpanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(
                        expanded = papCatExpanded,
                        onExpandedChange = { papCatExpanded = !papCatExpanded }
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            shadowElevation = 2.dp,
                            border = BorderStroke(
                                1.dp,
                                if (papCatExpanded) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .heightIn(min = 46.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = selectedPapCategory,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.5.sp * cardScale),
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Icon(
                                    imageVector = if (papCatExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        ExposedDropdownMenu(expanded = papCatExpanded, onDismissRequest = { papCatExpanded = false }) {
                            repeat(papCategories.size) { index ->
                                val cat = papCategories[index]
                                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                DropdownMenuItem(
                                    text = { Text(cat, fontWeight = if (cat == selectedPapCategory) FontWeight.Bold else FontWeight.Normal) },
                                    onClick = {
                                        selectedPapCategory = cat
                                        papCatExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                val filteredProcs = remember(db.pap.procedures, searchQuery, selectedPapCategory) {
                    db.pap.procedures.filter { p ->
                        val catOk = selectedPapCategory == "Все" || p.category == selectedPapCategory
                        val qOk = if (searchQuery.isBlank()) true else {
                            val q = searchQuery.trim().lowercase()
                            p.procedure.lowercase().contains(q) ||
                                    p.recommendedRegimen.lowercase().contains(q) ||
                                    p.allergyRegimen.lowercase().contains(q) ||
                                    p.notIndicated.lowercase().contains(q)
                        }
                        catOk && qOk
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 12.dp),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 16.dp)
                ) {
                    if (db.pap.pediatricPapCalc != null) {
                        item {
                            val pCalc = db.pap.pediatricPapCalc
                            val selectedPedDrug = pCalc.drugs.firstOrNull { it.drugId == selectedPapDrugId } ?: pCalc.drugs.firstOrNull()
                            val pWeight = papChildWeightText.replace(',', '.').toDoubleOrNull()?.coerceIn(0.5, 150.0)
                            val pYears = papChildYearsText.replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 18.0) ?: 0.0
                            val pMonthsExtra = papChildMonthsText.replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 216.0) ?: 0.0
                            val hasAgeInput = papChildYearsText.isNotBlank() || papChildMonthsText.isNotBlank()
                            val totalMonths = pYears * 12.0 + pMonthsExtra

                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                shadowElevation = 2.dp,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .noRippleClickable { showPediatricPapCalc = !showPediatricPapCalc },
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Расчёт антибиотикопрофилактики для детей",
                                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp * cardScale),
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = if (showPediatricPapCalc) "Скрыть" else "Показать",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp * cardScale),
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.tertiary
                                                )
                                                Icon(
                                                    imageVector = if (showPediatricPapCalc) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.tertiary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }

                                    if (showPediatricPapCalc) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            PapLabeledInputField(
                                                label = "Вес (кг)",
                                                value = papChildWeightText,
                                                onValueChange = { papChildWeightText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                                placeholder = "15",
                                                cardScale = cardScale,
                                                modifier = Modifier.weight(1f)
                                            )
                                            PapLabeledInputField(
                                                label = "Возраст (лет)",
                                                value = papChildYearsText,
                                                onValueChange = { papChildYearsText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                                placeholder = "3",
                                                cardScale = cardScale,
                                                modifier = Modifier.weight(1f)
                                            )
                                            PapLabeledInputField(
                                                label = "Возраст (мес)",
                                                value = papChildMonthsText,
                                                onValueChange = { papChildMonthsText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                                placeholder = "0",
                                                cardScale = cardScale,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }

                                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Text(
                                                text = "Антибиотик",
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp * cardScale),
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            ExposedDropdownMenuBox(
                                                expanded = papDrugDropdownExpanded,
                                                onExpandedChange = { papDrugDropdownExpanded = !papDrugDropdownExpanded }
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                                    border = BorderStroke(
                                                        1.dp,
                                                        if (papDrugDropdownExpanded) MaterialTheme.colorScheme.primary
                                                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                                    ),
                                                    modifier = Modifier
                                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                                        .fillMaxWidth()
                                                        .height(44.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = selectedPedDrug?.drugName ?: "",
                                                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.5.sp * cardScale),
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f).padding(end = 6.dp)
                                                        )
                                                        Icon(
                                                            imageVector = if (papDrugDropdownExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                                ExposedDropdownMenu(expanded = papDrugDropdownExpanded, onDismissRequest = { papDrugDropdownExpanded = false }) {
                                                    repeat(pCalc.drugs.size) { index ->
                                                        val d = pCalc.drugs[index]
                                                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                                        DropdownMenuItem(
                                                            text = { Text(d.drugName, fontWeight = if (d.drugId == selectedPapDrugId) FontWeight.Bold else FontWeight.Normal) },
                                                            onClick = {
                                                                selectedPapDrugId = d.drugId
                                                                papDrugDropdownExpanded = false
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        if (selectedPedDrug != null && pWeight != null) {
                                            val activeRule = selectedPedDrug.ageWeightRules.firstOrNull { r ->
                                                val ageOk = if (!hasAgeInput) true else {
                                                    (r.minAgeMonths < 0 || totalMonths >= r.minAgeMonths) &&
                                                            (r.maxAgeMonths < 0 || totalMonths <= r.maxAgeMonths)
                                                }
                                                val wOk = (r.minWeightKg < 0 || pWeight >= r.minWeightKg) &&
                                                        (r.maxWeightKg < 0 || pWeight <= r.maxWeightKg)
                                                ageOk && wOk
                                            }
                                            if (activeRule != null) {
                                                val doseVal = if (activeRule.fixedDoseMg != null) activeRule.fixedDoseMg else (activeRule.doseMgPerKg?.times(pWeight))
                                                val doseStr = doseVal?.let { formatGramOrMg(it.coerceAtMost(activeRule.maxSingleDoseMg)) } ?: activeRule.doseMgPerKgRange
                                                val routeExpanded = expandMedicalAbbreviations(activeRule.route)
                                                Surface(
                                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f),
                                                    shape = RoundedCornerShape(14.dp),
                                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        Text(
                                                            text = "Разовая доза: $doseStr",
                                                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp * cardScale),
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = MaterialTheme.colorScheme.primary
                                                        )
                                                        Text(
                                                            text = "Возраст и масса: ${activeRule.condition}",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp * cardScale),
                                                            fontStyle = FontStyle.Italic,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                        Text(
                                                            text = "Введение: $routeExpanded (за ${activeRule.timingMinutesBefore} минут, длительность инфузии ${activeRule.infusionDurationMin} минут)",
                                                            style = bodyStyle,
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                        if (activeRule.repeatIntervalHours != null) {
                                                            Text(
                                                                text = "Повторное введение: через ${activeRule.repeatIntervalHours} часов",
                                                                style = bodyStyle,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = MaterialTheme.colorScheme.onSurface
                                                            )
                                                        }
                                                        if (selectedPedDrug.contraindicationNote.isNotBlank()) {
                                                            Text(
                                                                text = "Ограничения: ${expandMedicalAbbreviations(selectedPedDrug.contraindicationNote)}",
                                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp * cardScale),
                                                                fontStyle = FontStyle.Italic,
                                                                color = MaterialTheme.colorScheme.error
                                                            )
                                                        }
                                                    }
                                                }
                                            } else {
                                                Text(
                                                    text = "Для введенных параметров нет подходящего правила или препарат противопоказан.",
                                                    style = bodyStyle,
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    items(count = filteredProcs.size, key = { index -> filteredProcs[index].id }) { index ->
                        val proc = filteredProcs[index]
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            shadowElevation = 2.dp,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(if (compact) 12.dp else 14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = proc.category,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp * cardScale),
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Text(
                                    text = proc.procedure,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontSize = 15.sp * cardScale,
                                        lineHeight = 20.sp * cardScale
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = buildAnnotatedString {
                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)) {
                                                append("Рекомендуемый режим:\n")
                                            }
                                            append(proc.recommendedRegimen)
                                        },
                                        modifier = Modifier.padding(12.dp),
                                        style = bodyStyle.copy(lineHeight = 17.5.sp * cardScale),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                if (proc.allergyRegimen.isNotBlank()) {
                                    Text(
                                        text = buildAnnotatedString {
                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)) {
                                                append("При аллергии:\n")
                                            }
                                            append(proc.allergyRegimen)
                                        },
                                        style = bodyStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (proc.notIndicated.isNotBlank()) {
                                    Text(
                                        text = buildAnnotatedString {
                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)) {
                                                append("Когда не показана:\n")
                                            }
                                            append(proc.notIndicated)
                                        },
                                        style = bodyStyle,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                                val papCopy = if (proc.diaryTemplate.isNotBlank()) {
                                    "${proc.diaryTemplate}\nОперация: ${proc.procedure}"
                                } else {
                                    "Профилактика (${proc.procedure}): ${proc.recommendedRegimen}"
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    FilledTonalButton(
                                        onClick = { copyAssignmentText(context, "Профилактика: ${proc.procedure}", papCopy) },
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Скопировать",
                                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AbxSubMode.DOSES -> {
                AntibioticsDoseCalculatorSection(
                    db = db,
                    cardScale = cardScale,
                    titleStyle = titleStyle,
                    bodyStyle = bodyStyle,
                    onOpenRulesWithQuery = onOpenRulesWithQuery,
                    state = doseCalcState
                )
            }

            AbxSubMode.RULES -> {
                val hasSearch = searchQuery.isNotBlank()
                val papMatches = remember(db.pap, searchQuery) {
                    if (!hasSearch) true else matchesQuery(
                        searchQuery,
                        db.pap.timing,
                        db.pap.duration,
                        db.pap.governance,
                        db.pap.vancomycinIndications,
                        db.pap.repeatTriggers
                    ) || matchesQueryList(searchQuery, db.pap.allergyCombinations) ||
                            db.pap.repeatIntervals.any { matchesQuery(searchQuery, it.drug, it.tHalf, it.repeatInterval) }
                }

                val pCalc = db.pap.pediatricPapCalc
                val pedMatches = remember(pCalc, db.pap.pediatricDoses, searchQuery) {
                    if (!hasSearch) true else matchesQuery(searchQuery, pCalc?.generalRulesPediatric.orEmpty()) ||
                            matchesQueryList(searchQuery, db.pap.pediatricDoses) ||
                            (pCalc?.drugs?.any { d ->
                                matchesQuery(searchQuery, d.drugName, d.contraindicationNote) ||
                                        matchesQueryList(searchQuery, d.indications) ||
                                        d.ageWeightRules.any { r -> matchesQuery(searchQuery, r.condition, r.route, r.doseMgPerKgRange) }
                            } == true)
                }

                val ckdExtraSearchTexts = listOf(
                    "ХБП С1 ≥ 90 мл/мин/1,73 м2: только при маркерах повреждения почек ≥ 3 мес. Стандартные дозы АМП.",
                    "ХБП С2 60–89 мл/мин/1,73 м2: только при маркерах повреждения почек ≥ 3 мес. Проверять пороги для тейкопланина (< 90), даптомицина и колистина.",
                    "ХБП С3а 45–59 мл/мин/1,73 м2: коррекция доз при пороге < 50 мл/мин (левофлоксацин, меропенем, имипенем, цефепим, цефтазидим, цефтазидим/авибактам, цефтаролин, пиперациллин/тазобактам, ванкомицин, аминогликозиды). Избегать нитрофурантоина при СКФ < 45.",
                    "ХБП С3б 30–44 мл/мин/1,73 м2: коррекция поддерживающих доз/интервалов большинства бета-лактамов, фторхинолонов (кроме моксифлоксацина), карбапенемов, аминогликозидов и ко-тримоксазола. Нитрофурантоин противопоказан.",
                    "ХБП С4 15–29 мл/мин/1,73 м2: снижение поддерживающих доз или интервал 24–48 ч; приоритет АМП без почечной элиминации (цефтриаксон, моксифлоксацин, линезолид, клиндамицин, метронидазол, доксициклин).",
                    "ХБП С5 < 15 мл/мин/1,73 м2: на программном гемодиализе (N18.5) поддерживающие дозы диализируемых АМП — строго ПОСЛЕ сеанса ГД; при перитонеальном диализе — по схемам Постановления № 93.",
                    "Альбуминурия А1 (нормальная / незначительно повышенная): ОАК/СКр < 30 мг/г (< 3 мг/ммоль); суточная экскреция альбумина < 30 мг/сут.",
                    "Альбуминурия А2 (умеренно повышенная / микроальбуминурия): ОАК/СКр 30–300 мг/г (3–30 мг/ммоль); суточная экскреция альбумина 30–300 мг/сут.",
                    "Альбуминурия А3 (значительно повышенная / макроальбуминурия): ОАК/СКр > 300 мг/г (> 30 мг/ммоль); суточная экскреция альбумина > 300 мг/сут.",
                    "При расчётной СКФ ≥ 60 мл/мин/1,73 м2 (C1–C2) и отсутствии стойких (≥ 3 месяцев) маркеров повреждения почек (альбуминурия А2–А3, изменения мочевого осадка, структурные аномалии почек) диагноз ХБП не выставляется.",
                    "Длительность < 3 месяцев: при остром повышении креатинина или снижении диуреза ХБП не выставляется — оценивается ОПП или острое почечное заболевание (формула Джеллиффа).",
                    "Нормальный креатинин не исключает ХБП: возможны стадии С1–С2 при маркерах повреждения почек ≥ 3 мес, либо рСКФ < 60 мл/мин/1,73 м2 у пожилых и женщин даже при формально нормальном креатинине.",
                    "Первая (нагрузочная) доза АМП при снижении СКФ/ОПП не уменьшается; корректируются поддерживающие дозы или интервалы."
                )

                val renalHepaticMatches = remember(db.renalHepaticSummary, searchQuery) {
                    if (!hasSearch) true else matchesQuery(
                        searchQuery,
                        db.renalHepaticSummary.cockcroftGaultAndCkdEpiNote,
                        db.renalHepaticSummary.akiAndCkdDefinitions,
                        db.renalHepaticSummary.childPughNote
                    ) || matchesQueryList(searchQuery, db.renalHepaticSummary.gfrCalculationFormulas) ||
                            matchesQueryList(searchQuery, db.renalHepaticSummary.childPughClasses) ||
                            matchesQueryList(searchQuery, ckdExtraSearchTexts)
                }

                val stepDownMatches = remember(db, searchQuery) {
                    if (!hasSearch) true else matchesQuery(
                        searchQuery,
                        db.efficacyEvaluationWindow,
                        db.respDurationRules,
                        db.respClinicalStabilityRequired,
                        db.eucastS,
                        db.eucastI,
                        db.eucastR
                    ) || matchesQueryList(searchQuery, db.stepDownCriteria) ||
                            db.procalcitoninGuidance.any { matchesQuery(searchQuery, it.first, it.second) }
                }

                val microMatches = remember(db.microbiologyRules, searchQuery) {
                    if (!hasSearch) true else matchesQuery(
                        searchQuery,
                        db.microbiologyRules.bloodCulture,
                        db.microbiologyRules.urineCulture,
                        db.microbiologyRules.respiratorySamples,
                        db.microbiologyRules.skinAndWounds,
                        db.microbiologyRules.nosocomialInfections
                    )
                }

                val pitfallsMatches = remember(db, searchQuery) {
                    if (!hasSearch) true else matchesQueryList(searchQuery, db.crossAllergyRules) ||
                            matchesQueryList(searchQuery, db.typicalPrescribingErrors) ||
                            db.forbiddenCombinations.any { matchesQuery(searchQuery, it.first, it.second) }
                }

                val filteredResistance = remember(db.resistanceApp7.entries, searchQuery) {
                    db.resistanceApp7.entries.filter { r ->
                        if (!hasSearch) true else matchesQuery(
                            searchQuery,
                            r.genotype,
                            r.mechanism,
                            r.note
                        ) || matchesQueryList(searchQuery, r.resistantTo) ||
                                matchesQueryList(searchQuery, r.possibleAbx)
                    }
                }
                val resistanceMatches = !hasSearch || filteredResistance.isNotEmpty() ||
                        matchesQuery(searchQuery, db.resistanceApp7.generalNote)

                val reserveRuleDisplayText = db.reserveRule.ifBlank {
                    "Согласно п. 2 Приказа МЗ РБ № 522 от 06.05.2026: назначение антибактериальных препаратов резерва (Приложение 4) допускается только после согласования с врачом – клиническим фармакологом, заместителем главного врача по медицинской части или врачом-инфекционистом. При критических состояниях или полирезистентных инфекциях допустимо применение незарегистрированных АМП по решению врачебного консилиума."
                }
                val ceftriaxoneOrder251Note = "По Приказу № 251 от 11.03.2026 назначение цефтриаксона беременным, роженицам и детям требует врачебного консилиума (предпочтителен цефотаксим)."
                val reserveDrugsList = db.reserveAntibiotics.ifEmpty {
                    listOf(
                        "Ампициллин/сульбактам", "Цефоперазон/сульбактам", "Имипенем/циластатин",
                        "Меропенем", "Дорипенем", "Колистиметат натрия (колистин)",
                        "Фосфомицин натрия (для в/в введения)", "Цефтазидим/авибактам",
                        "Азтреонам/авибактам", "Азтреонам", "Тигециклин", "Цефидерокол",
                        "Линезолид", "Даптомицин"
                    )
                }
                val orgRulesList = db.organizationalRules.ifEmpty {
                    listOf(
                        "Бактериологические исследования — по клиническим протоколам и Приложению 1 к Приказу № 522.",
                        "Профилактическое бактериологическое обследование на дифтерию — только непривитым, без данных о прививках или по эпидпоказаниям.",
                        "Экспресс-тесты (фенотипическая детекция карбапенемаз, молекулярные панели) и определение чувствительности по EUCAST (Приложение 5).",
                        "Постоянно действующие рабочие группы (комиссии) начиная с уровня ЦРБ (Приказ № 1453 от 28.11.2025) и мониторинг резистентности в хирургии, ОРИТ, отделениях новорождённых и родовспоможении.",
                        "Приоритет пероральной терапии над парентеральной при равной эффективности, стабильной гемодинамике, сохранном глотании и работе ЖКТ (п. 3)."
                    )
                }
                val reserveOrgMatches = remember(reserveRuleDisplayText, reserveDrugsList, orgRulesList, searchQuery) {
                    if (!hasSearch) true else matchesQuery(
                        searchQuery,
                        "Препараты резерва Приложение 4 организация работы Приказ 522 251 1453",
                        reserveRuleDisplayText,
                        ceftriaxoneOrder251Note
                    ) || matchesQueryList(searchQuery, reserveDrugsList) ||
                            matchesQueryList(searchQuery, orgRulesList)
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 12.dp)
                ) {
                    if (papMatches) {
                        item(key = "rules_pap") {
                            CollapsibleReferenceSection(
                                title = "Памятка по антибиотикопрофилактике (Приказ МЗ РБ № 522)",
                                titleColor = MaterialTheme.colorScheme.primary,
                                titleStyle = rulesTitleStyle,
                                initiallyExpanded = hasSearch
                            ) {
                                if (db.pap.timing.isNotBlank()) {
                                    Text(
                                        buildAnnotatedString {
                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Время введения: ") }
                                            append(db.pap.timing)
                                        },
                                        style = rulesBodyStyle
                                    )
                                }
                                if (db.pap.duration.isNotBlank()) {
                                    Text(
                                        buildAnnotatedString {
                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Длительность: ") }
                                            append(db.pap.duration)
                                        },
                                        style = rulesBodyStyle
                                    )
                                }
                                if (db.pap.governance.isNotBlank()) {
                                    Text(
                                        buildAnnotatedString {
                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)) { append("Организация и контроль: ") }
                                            append(db.pap.governance)
                                        },
                                        style = rulesBodyStyle
                                    )
                                }
                                if (db.pap.vancomycinIndications.isNotBlank()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Показания к ванкомицину", style = rulesSubheadingStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                                    Text(db.pap.vancomycinIndications, style = rulesBodyStyle)
                                }
                                if (db.pap.repeatTriggers.isNotBlank()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Повторное введение во время операции", style = rulesSubheadingStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                                    Text(db.pap.repeatTriggers, style = rulesBodyStyle)
                                }
                                if (db.pap.repeatIntervals.isNotEmpty()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Интервалы повторного введения", style = rulesSubheadingStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
                                    db.pap.repeatIntervals.forEach { rep ->
                                        Text(
                                            buildAnnotatedString {
                                                append("• ")
                                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(rep.drug) }
                                                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(" (период полувыведения ${rep.tHalf}): ") }
                                                append(rep.repeatInterval)
                                            },
                                            style = rulesBodyStyle
                                        )
                                    }
                                }
                                if (db.pap.allergyCombinations.isNotEmpty()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("При аллергии на бета-лактамы I типа", style = rulesSubheadingStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                                    Text(db.pap.allergyCombinations.joinToString("\n") { "• $it" }, style = rulesBodyStyle)
                                }
                            }
                        }
                    }

                    if (pedMatches && (pCalc != null || db.pap.pediatricDoses.isNotEmpty())) {
                        item(key = "rules_ped") {
                            val generalRulesText = pCalc?.generalRulesPediatric.orEmpty()
                            CollapsibleReferenceSection(
                                title = "Антибиотикопрофилактика у детей — справка (Приказ МЗ РБ № 522)",
                                titleColor = MaterialTheme.colorScheme.tertiary,
                                titleStyle = rulesTitleStyle,
                                initiallyExpanded = hasSearch
                            ) {
                                if (generalRulesText.isNotBlank()) {
                                    Text("Общие правила у детей", style = rulesSubheadingStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    Text(generalRulesText, style = rulesBodyStyle)
                                }
                                if (db.pap.pediatricDoses.isNotEmpty()) {
                                    if (generalRulesText.isNotBlank()) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    }
                                    Text("Дозировки у детей", style = rulesSubheadingStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                                    Text(db.pap.pediatricDoses.joinToString("\n") { "• $it" }, style = rulesBodyStyle)
                                }
                                if (pCalc != null && pCalc.drugs.isNotEmpty()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Препараты и режимы (педиатрия)", style = rulesSubheadingStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
                                    pCalc.drugs.forEachIndexed { dIdx, d ->
                                        if (dIdx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(d.drugName, style = rulesSubheadingStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                            d.ageWeightRules.forEach { r ->
                                                val dStr = if (r.fixedDoseMg != null) formatGramOrMg(r.fixedDoseMg) else r.doseMgPerKgRange.ifBlank { "${r.doseMgPerKg} мг/кг" }
                                                val rExpanded = expandMedicalAbbreviations(r.route)
                                                Text("• ${r.condition}: $dStr, $rExpanded, за ${r.timingMinutesBefore} минут", style = rulesBodyStyle)
                                            }
                                            if (d.contraindicationNote.isNotBlank()) {
                                                Text(expandMedicalAbbreviations(d.contraindicationNote), style = rulesBodyStyle, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (renalHepaticMatches) {
                        val expandRenalSection = hasSearch ||
                                searchQuery.contains("хбп", ignoreCase = true) ||
                                searchQuery.contains("альбум", ignoreCase = true) ||
                                searchQuery.contains("скф", ignoreCase = true)
                        item(key = "rules_renal") {
                            CollapsibleReferenceSection(
                                title = "Функция почек, ХБП, альбуминурия и печень (№ 522, № 93, № 85)",
                                titleColor = MaterialTheme.colorScheme.primary,
                                titleStyle = rulesTitleStyle,
                                initiallyExpanded = expandRenalSection
                            ) {
                                if (db.renalHepaticSummary.cockcroftGaultAndCkdEpiNote.isNotBlank()) {
                                    Text(db.renalHepaticSummary.cockcroftGaultAndCkdEpiNote, style = rulesBodyStyle, fontStyle = FontStyle.Italic)
                                }
                                if (db.renalHepaticSummary.akiAndCkdDefinitions.isNotBlank()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Острое повреждение почек и хроническая болезнь почек", style = rulesSubheadingStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                                    Text(db.renalHepaticSummary.akiAndCkdDefinitions, style = rulesBodyStyle)
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                Text("Стадии ХБП (C1–C5) и правило при рСКФ ≥ 60", style = rulesSubheadingStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Text(
                                    "• При расчётной СКФ ≥ 60 мл/мин/1,73 м² (диапазоны C1 и C2) и отсутствии стойких (≥ 3 месяцев) маркеров повреждения почек (альбуминурия А2–А3, изменения мочевого осадка, структурные аномалии почек) диагноз ХБП не устанавливается.\n" +
                                            "• Стадия С1 (≥ 90 мл/мин/1,73 м², только при маркерах повреждения ≥ 3 мес): стандартные дозы АМП.\n" +
                                            "• Стадия С2 (60–89 мл/мин/1,73 м², только при маркерах повреждения ≥ 3 мес): стандартные дозы для большинства АМП; проверять пороги для тейкопланина (< 90 мл/мин), даптомицина и колистина.\n" +
                                            "• Стадия С3а (45–59 мл/мин/1,73 м²): коррекция доз при пороге < 50 мл/мин (левофлоксацин, меропенем, имипенем, цефепим, цефтазидим, цефтазидим/авибактам, цефтаролин, пиперациллин/тазобактам, ванкомицин, аминогликозиды). Избегать нитрофурантоина при СКФ < 45.\n" +
                                            "• Стадия С3б (30–44 мл/мин/1,73 м²): коррекция поддерживающих доз/интервалов большинства бета-лактамов, фторхинолонов (кроме моксифлоксацина), карбапенемов, аминогликозидов и ко-тримоксазола. Нитрофурантоин противопоказан.\n" +
                                            "• Стадия С4 (15–29 мл/мин/1,73 м²): снижение поддерживающих доз или интервал 24–48 ч; приоритет АМП без почечной элиминации (цефтриаксон, моксифлоксацин, линезолид, клиндамицин, метронидазол, доксициклин).\n" +
                                            "• Стадия С5 (< 15 мл/мин/1,73 м²): при программном гемодиализе (N18.5) поддерживающие дозы диализируемых АМП вводятся строго ПОСЛЕ сеанса ГД; при перитонеальном диализе — по схемам Постановления № 93.",
                                    style = rulesBodyStyle
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                Text("Категории альбуминурии (А1–А3, Пост. № 93 и № 85)", style = rulesSubheadingStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
                                Text(
                                    "• Категория А1 (нормальная / незначительно повышенная): ОАК/СКр < 30 мг/г (< 3 мг/ммоль); суточная экскреция альбумина < 30 мг/сут.\n" +
                                            "• Категория А2 (умеренно повышенная / микроальбуминурия): ОАК/СКр 30–300 мг/г (3–30 мг/ммоль); суточная экскреция альбумина 30–300 мг/сут.\n" +
                                            "• Категория А3 (значительно повышенная / макроальбуминурия): ОАК/СКр > 300 мг/г (> 30 мг/ммоль); суточная экскреция альбумина > 300 мг/сут.",
                                    style = rulesBodyStyle
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                Text("Диагностические оговорки и расчёт доз при ПН", style = rulesSubheadingStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                                Text(
                                    "• Длительность < 3 месяцев: при остром повышении креатинина или снижении диуреза ХБП не выставляется — оценивается ОПП или острое почечное заболевание (формула Джеллиффа).\n" +
                                            "• Ловушка нормального креатинина: нормальный креатинин не исключает ХБП — возможны стадии С1–С2 при маркерах повреждения почек ≥ 3 мес, либо рСКФ < 60 мл/мин/1,73 м² у пожилых и женщин даже при формально нормальном креатинине.\n" +
                                            "• Нагрузочная доза: при снижении СКФ/ОПП первая (нагрузочная) доза АМП не уменьшается; корректируются поддерживающие дозы или интервалы.\n" +
                                            "• Формула поддерживающей дозы (Пост. № 93): (КК пациента [мл/мин] × Начальная загрузочная доза [мг]) / КК в норме [мл/мин].",
                                    style = rulesBodyStyle
                                )
                                if (db.renalHepaticSummary.gfrCalculationFormulas.isNotEmpty()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Формулы и методы оценки скорости клубочковой фильтрации", style = rulesSubheadingStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
                                    Text(db.renalHepaticSummary.gfrCalculationFormulas.joinToString("\n") { "• $it" }, style = rulesBodyStyle)
                                }
                                if (db.renalHepaticSummary.childPughClasses.isNotEmpty()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text(db.renalHepaticSummary.childPughNote, style = rulesSubheadingStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    Text(db.renalHepaticSummary.childPughClasses.joinToString("\n") { "• $it" }, style = rulesBodyStyle)
                                }
                            }
                        }
                    }

                    if (stepDownMatches) {
                        item(key = "rules_stepdown") {
                            CollapsibleReferenceSection(
                                title = "Ступенчатый переход и отмена АБТ (Приказ МЗ РБ № 522)",
                                titleColor = MaterialTheme.colorScheme.primary,
                                titleStyle = rulesTitleStyle,
                                initiallyExpanded = hasSearch
                            ) {
                                if (db.efficacyEvaluationWindow.isNotBlank()) {
                                    Text(
                                        buildAnnotatedString {
                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)) { append("Оценка эффективности: ") }
                                            append(db.efficacyEvaluationWindow)
                                        },
                                        style = rulesBodyStyle
                                    )
                                }
                                if (db.stepDownCriteria.isNotEmpty()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Критерии ступенчатого перехода", style = rulesSubheadingStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                                    Text(db.stepDownCriteria.joinToString("\n") { "• $it" }, style = rulesBodyStyle)
                                }
                                if (db.respDurationRules.isNotBlank() || db.respClinicalStabilityRequired.isNotBlank()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Отмена при респираторных инфекциях", style = rulesSubheadingStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
                                    if (db.respDurationRules.isNotBlank()) {
                                        Text(
                                            buildAnnotatedString {
                                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Длительность: ") }
                                                append(db.respDurationRules)
                                            },
                                            style = rulesBodyStyle
                                        )
                                    }
                                    if (db.respClinicalStabilityRequired.isNotBlank()) {
                                        Text(
                                            buildAnnotatedString {
                                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Критерии отмены: ") }
                                                append(db.respClinicalStabilityRequired)
                                            },
                                            style = rulesBodyStyle
                                        )
                                    }
                                }
                                if (db.procalcitoninGuidance.isNotEmpty()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Шкала прокальцитонина", style = rulesSubheadingStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    db.procalcitoninGuidance.forEach { (k, v) ->
                                        Text(
                                            buildAnnotatedString {
                                                append("• ")
                                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("$k: ") }
                                                append(v)
                                            },
                                            style = rulesBodyStyle
                                        )
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                Text("EUCAST (Приложение 5 к Приказу МЗ РБ № 522)", style = rulesSubheadingStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                                Text(
                                    buildAnnotatedString {
                                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("• S: ") }
                                        append("${db.eucastS}\n")
                                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("• I: ") }
                                        append("${db.eucastI}\n")
                                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("• R: ") }
                                        append(db.eucastR)
                                    },
                                    style = rulesBodyStyle
                                )
                            }
                        }
                    }

                    if (microMatches) {
                        item(key = "rules_micro") {
                            CollapsibleReferenceSection(
                                title = "Правила забора микробиологических посевов (Приложение 1 к Приказу МЗ РБ № 522)",
                                titleColor = MaterialTheme.colorScheme.primary,
                                titleStyle = rulesTitleStyle,
                                initiallyExpanded = hasSearch
                            ) {
                                if (db.microbiologyRules.bloodCulture.isNotBlank()) {
                                    Text("Гемокультура", style = rulesSubheadingStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    Text(db.microbiologyRules.bloodCulture, style = rulesBodyStyle)
                                }
                                if (db.microbiologyRules.urineCulture.isNotBlank()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Посев мочи", style = rulesSubheadingStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                                    Text(db.microbiologyRules.urineCulture, style = rulesBodyStyle)
                                }
                                if (db.microbiologyRules.respiratorySamples.isNotBlank()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Дыхательные пути", style = rulesSubheadingStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
                                    Text(db.microbiologyRules.respiratorySamples, style = rulesBodyStyle)
                                }
                                if (db.microbiologyRules.skinAndWounds.isNotBlank()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Кожа и раны", style = rulesSubheadingStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    Text(db.microbiologyRules.skinAndWounds, style = rulesBodyStyle)
                                }
                                if (db.microbiologyRules.nosocomialInfections.isNotBlank()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Внутрибольничные инфекции", style = rulesSubheadingStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                                    Text(db.microbiologyRules.nosocomialInfections, style = rulesBodyStyle)
                                }
                            }
                        }
                    }

                    if (pitfallsMatches) {
                        item(key = "rules_pitfalls") {
                            CollapsibleReferenceSection(
                                title = "Нерациональные сочетания, аллергия и ошибки (Приказ МЗ РБ № 522)",
                                titleColor = MaterialTheme.colorScheme.primary,
                                titleStyle = rulesTitleStyle,
                                initiallyExpanded = hasSearch
                            ) {
                                if (db.forbiddenCombinations.isNotEmpty()) {
                                    Text("Нерациональные или нежелательные комбинации", style = rulesSubheadingStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                                    db.forbiddenCombinations.forEach { (comb, reason) ->
                                        Text(
                                            buildAnnotatedString {
                                                append("• ")
                                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(comb) }
                                                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append("\n  Причина: $reason") }
                                            },
                                            style = rulesBodyStyle
                                        )
                                    }
                                }
                                if (db.crossAllergyRules.isNotEmpty()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Перекрёстная аллергия", style = rulesSubheadingStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
                                    Text(db.crossAllergyRules.joinToString("\n") { "• $it" }, style = rulesBodyStyle)
                                }
                                if (db.typicalPrescribingErrors.isNotEmpty()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Типичные ошибки", style = rulesSubheadingStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                                    Text(db.typicalPrescribingErrors.joinToString("\n") { "• $it" }, style = rulesBodyStyle)
                                }
                            }
                        }
                    }

                    if (resistanceMatches) {
                        item(key = "rules_resistance") {
                            CollapsibleReferenceSection(
                                title = "Детерминанты резистентности (Приложение 7 к Приказу МЗ РБ № 522) • ${filteredResistance.size}",
                                titleColor = MaterialTheme.colorScheme.primary,
                                titleStyle = rulesTitleStyle,
                                initiallyExpanded = hasSearch
                            ) {
                                if (db.resistanceApp7.generalNote.isNotBlank()) {
                                    Text(db.resistanceApp7.generalNote, style = rulesBodyStyle, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                }
                                filteredResistance.forEachIndexed { rIdx, res ->
                                    if (rIdx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            buildAnnotatedString {
                                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)) { append(res.genotype) }
                                                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(" (${res.groupLabel})") }
                                            },
                                            style = rulesSubheadingStyle
                                        )
                                        Text(
                                            buildAnnotatedString {
                                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Механизм: ") }
                                                append(res.mechanism)
                                            },
                                            style = rulesBodyStyle
                                        )
                                        if (res.resistantTo.isNotEmpty()) {
                                            Text(
                                                buildAnnotatedString {
                                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Устойчивость:\n") }
                                                    append(res.resistantTo.joinToString("\n") { "• $it" })
                                                },
                                                style = rulesBodyStyle,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                        if (res.possibleAbx.isNotEmpty()) {
                                            Text(
                                                buildAnnotatedString {
                                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Возможные препараты:\n") }
                                                    append(res.possibleAbx.joinToString("\n") { "• $it" })
                                                },
                                                style = rulesBodyStyle,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        if (res.note.isNotBlank()) {
                                            Text("Примечание: ${res.note}", style = rulesBodyStyle, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (reserveOrgMatches) {
                        item(key = "rules_reserve_org") {
                            CollapsibleReferenceSection(
                                title = "Препараты резерва (Прил. 4) и организация работы (№ 522, № 251)",
                                titleColor = MaterialTheme.colorScheme.primary,
                                titleStyle = rulesTitleStyle,
                                initiallyExpanded = hasSearch
                            ) {
                                Text("Порядок согласования препаратов резерва", style = rulesSubheadingStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                                Text(
                                    text = "$reserveRuleDisplayText\n$ceftriaxoneOrder251Note",
                                    style = rulesBodyStyle
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                Text("Антибиотики резерва (Приложение 4)", style = rulesSubheadingStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                                Text(
                                    text = reserveDrugsList.joinToString("\n") { "• $it" },
                                    style = rulesBodyStyle
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                Text("Организационные правила (Приказ № 522, № 1453)", style = rulesSubheadingStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
                                Text(
                                    text = orgRulesList.joinToString("\n") { "• $it" },
                                    style = rulesBodyStyle
                                )
                            }
                        }
                    }

                    if (hasSearch && !papMatches && !pedMatches && !renalHepaticMatches && !stepDownMatches && !microMatches && !pitfallsMatches && !resistanceMatches && !reserveOrgMatches) {
                        item(key = "rules_empty") {
                            Text(
                                text = "По запросу «${searchQuery.trim()}» ничего не найдено.",
                                style = rulesBodyStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PapLabeledInputField(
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
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp * cardScale),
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

@Composable
private fun CollapsibleReferenceSection(
    title: String,
    titleColor: Color,
    titleStyle: TextStyle,
    initiallyExpanded: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    var expanded by remember(initiallyExpanded) { mutableStateOf(initiallyExpanded) }
    val animMode = AppSettings.animationMode

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 2.dp,
        border = BorderStroke(
            1.dp,
            if (expanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            if (expanded) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
            Column(
                modifier = Modifier.weight(1f).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().noRippleClickable { expanded = !expanded },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = titleStyle,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val bodyBlock: @Composable () -> Unit = {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.22f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            content = content
                        )
                    }
                }

                if (animMode == AnimationMode.OFF) {
                    if (expanded) bodyBlock()
                } else {
                    AnimatedVisibility(
                        visible = expanded,
                        enter = expandVertically(tween(animMode.durationMs, easing = FastOutSlowInEasing)) + fadeIn(tween(animMode.durationMs)),
                        exit = shrinkVertically(tween((animMode.durationMs * 0.85f).toInt(), easing = FastOutSlowInEasing)) + fadeOut(tween((animMode.durationMs * 0.85f).toInt()))
                    ) {
                        bodyBlock()
                    }
                }
            }
        }
    }
}

@Composable
private fun AbxSearchBar(value: String, onValueChange: (String) -> Unit, placeholder: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth().height(46.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }, modifier = Modifier.size(26.dp)) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = "Очистить",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
