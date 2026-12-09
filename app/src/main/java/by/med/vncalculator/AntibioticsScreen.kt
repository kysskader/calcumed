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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import java.util.Locale

enum class AbxSubMode(val title: String) {
    NOSOLOGIES("Нозологии и микозы"),
    PAP("Периоперационная профилактика"),
    DOSES("Калькулятор доз"),
    RULES("Справочная информация")
}

private class CombinedAbxEntry(
    val id: String,
    val isNosology: Boolean,
    val title: String,
    val codes: List<String>,
    val population: String,
    val pathogens: List<String>,
    val nosology: AntibioticNosologyEntry? = null,
    val antifungal: AntifungalEntry? = null
) {
    val favoriteKey: String get() = if (isNosology) nosology!!.favoriteKey else antifungal!!.favoriteKey
}

private fun copyAssignmentText(context: Context, title: String, text: String) {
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompactOutlinedField(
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
        modifier = modifier.heightIn(min = 46.dp)
    )
}

@Composable
private fun NumericFieldWithUnitAfter(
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
        horizontalArrangement = Arrangement.spacedBy(5.dp)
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
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AntibioticsTab(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    subMode: AbxSubMode
) {
    val context = LocalContext.current
    val db = VnCalculatorEngine.antibioticsDb
    val compact = AppSettings.compactCards
    val cardScale = AppSettings.cardFontSize.cardTextScaleFactor
    val animMode = AppSettings.animationMode

    var populationFilter by remember { mutableStateOf("Все") }
    var favoritesOnly by remember { mutableStateOf(false) }
    var selectedPapCategory by remember { mutableStateOf("Все") }
    var showPediatricPapCalc by rememberSaveable { mutableStateOf(false) }

    var renalCalcMode by rememberSaveable { mutableStateOf(RenalCalcMode.CKD) }
    var weightText by remember { mutableStateOf("75") }
    var ageText by remember { mutableStateOf("35") }
    var scrText by remember { mutableStateOf("") }
    var baselineScrText by remember { mutableStateOf("") }
    var heightText by remember { mutableStateOf("") }
    var gfrManualText by remember { mutableStateOf("") }
    var isFemale by remember { mutableStateOf(false) }
    var isChild by remember { mutableStateOf(false) }
    var selectedDrugId by remember { mutableStateOf(db?.drugs?.firstOrNull()?.id ?: "") }
    var drugSearchText by remember { mutableStateOf(db?.drugs?.firstOrNull()?.name ?: "") }
    var drugDropdownExpanded by remember { mutableStateOf(false) }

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

    val combinedList = remember(db) {
        val n = db.nosologies.map {
            CombinedAbxEntry(it.id, true, it.name, it.icd10Codes, it.population, it.probablePathogens, nosology = it)
        }
        val a = db.antifungals.map {
            CombinedAbxEntry(it.id, false, it.infection, it.icd10Codes, "all", it.pathogens, antifungal = it)
        }
        n + a
    }

    val papCategories = remember(db) { listOf("Все") + db.pap.procedures.map { it.category }.distinct() }

    LaunchedEffect(scrText, ageText, weightText, heightText, isFemale, isChild, renalCalcMode) {
        if (!isChild && scrText.isNotBlank() && ageText.isNotBlank()) {
            val scr = scrText.replace(',', '.').toDoubleOrNull()
            val age = ageText.replace(',', '.').toDoubleOrNull()
            val w = weightText.replace(',', '.').toDoubleOrNull()
            val h = heightText.replace(',', '.').toDoubleOrNull()
            if (scr != null && age != null) {
                val computed = calculateRenalFunctionValue(
                    mode = renalCalcMode,
                    scrMicromolPerL = scr,
                    ageYears = age,
                    weightKg = w,
                    heightCm = h,
                    isFemale = isFemale
                )
                if (computed != null) {
                    gfrManualText = String.format(Locale.US, "%.1f", computed)
                }
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (subMode != AbxSubMode.DOSES) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                AbxSearchBar(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = when (subMode) {
                        AbxSubMode.NOSOLOGIES -> "Поиск: МКБ-10, возбудитель, диагноз..."
                        AbxSubMode.PAP -> "Поиск: операция, орган..."
                        AbxSubMode.RULES -> "Поиск: ПКТ, EUCAST, vanA, KPC, ESBL..."
                        AbxSubMode.DOSES -> ""
                    }
                )
            }
        }

        when (subMode) {
            AbxSubMode.NOSOLOGIES -> {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    item {
                        FilterChip(
                            selected = favoritesOnly,
                            onClick = { favoritesOnly = !favoritesOnly },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (favoritesOnly) Icons.Filled.Star else Icons.Outlined.Star,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("Избранное", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                    val pops = listOf("Все", "Взрослые", "Дети")
                    items(count = pops.size) { index ->
                        val pop = pops[index]
                        FilterChip(
                            selected = populationFilter == pop,
                            onClick = { populationFilter = pop },
                            label = { Text(pop, maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }

                val favSnapshot = AppSettings.favoriteKeys.toSet()
                val filteredNos = remember(combinedList, searchQuery, populationFilter, favoritesOnly, favSnapshot) {
                    combinedList.filter { item ->
                        val favOk = !favoritesOnly || favSnapshot.contains(item.favoriteKey)
                        val popOk = when (populationFilter) {
                            "Взрослые" -> item.population == "adults" || item.population == "all"
                            "Дети" -> item.population == "children" || item.population == "all"
                            else -> true
                        }
                        val qOk = if (searchQuery.isBlank()) true else {
                            val q = searchQuery.trim().lowercase()
                            item.title.lowercase().contains(q) ||
                                    item.codes.any { it.lowercase().contains(q) } ||
                                    item.pathogens.any { it.lowercase().contains(q) } ||
                                    (item.nosology?.variants?.any { v ->
                                        v.empiricalFirstLine.lowercase().contains(q) ||
                                                v.betaLactamAllergyOrAlternative.lowercase().contains(q)
                                    } == true)
                        }
                        favOk && popOk && qOk
                    }.sortedByDescending { favSnapshot.contains(it.favoriteKey) }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 12.dp)
                ) {
                    items(count = filteredNos.size, key = { index -> filteredNos[index].id }) { index ->
                        val item = filteredNos[index]
                        var isExpanded by rememberSaveable { mutableStateOf(false) }
                        val isFav = favSnapshot.contains(item.favoriteKey)
                        var activeVariantIndex by rememberSaveable { mutableIntStateOf(0) }
                        var variantDropdownExpanded by remember { mutableStateOf(false) }

                        ElevatedCard(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { isExpanded = !isExpanded }) {
                            Column(
                                modifier = Modifier.padding(if (compact) 10.dp else 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    FlowRow(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (item.codes.isNotEmpty()) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = item.codes.joinToString(", "),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale),
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                        }
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = when (item.population) {
                                                    "children" -> "Дети"
                                                    "adults" -> "Взрослые"
                                                    else -> "Взрослые и дети"
                                                },
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { AppSettings.toggleFavorite(context, item.favoriteKey) },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isFav) Icons.Filled.Star else Icons.Outlined.Star,
                                                contentDescription = null,
                                                tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Icon(
                                            imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(start = 2.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = item.title,
                                    style = titleStyle,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = if (!isExpanded && compact) 2 else Int.MAX_VALUE,
                                    overflow = TextOverflow.Ellipsis
                                )

                                val expandedContent: @Composable () -> Unit = {
                                    Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        HorizontalDivider()
                                        if (item.pathogens.isNotEmpty()) {
                                            Text(
                                                text = buildAnnotatedString {
                                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)) {
                                                        append("Возбудители: ")
                                                    }
                                                    append(item.pathogens.joinToString(", "))
                                                },
                                                style = bodyStyle,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        if (item.isNosology && item.nosology != null) {
                                            val nos = item.nosology
                                            if (nos.variants.size > 1) {
                                                val currentLabel = nos.variants.getOrNull(activeVariantIndex)?.severityOrProfile.orEmpty()
                                                ExposedDropdownMenuBox(
                                                    expanded = variantDropdownExpanded,
                                                    onExpandedChange = { variantDropdownExpanded = !variantDropdownExpanded }
                                                ) {
                                                    CompactOutlinedField(
                                                        value = currentLabel,
                                                        onValueChange = {},
                                                        readOnly = true,
                                                        label = "Вариант / тяжесть",
                                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = variantDropdownExpanded) },
                                                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                                                    )
                                                    ExposedDropdownMenu(
                                                        expanded = variantDropdownExpanded,
                                                        onDismissRequest = { variantDropdownExpanded = false }
                                                    ) {
                                                        repeat(nos.variants.size) { vIdx ->
                                                            if (vIdx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                                            DropdownMenuItem(
                                                                text = { Text(nos.variants[vIdx].severityOrProfile) },
                                                                onClick = {
                                                                    activeVariantIndex = vIdx
                                                                    variantDropdownExpanded = false
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            val activeV = nos.variants.getOrNull(activeVariantIndex)
                                            if (activeV != null) {
                                                if (nos.variants.size == 1 && activeV.severityOrProfile.isNotBlank()) {
                                                    Text(
                                                        text = activeV.severityOrProfile,
                                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp * cardScale),
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                Surface(
                                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                            Text("Стартовая эмпирическая терапия", style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale), fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.primary)
                                                            Text(activeV.empiricalFirstLine, style = bodyStyle)
                                                        }
                                                        if (activeV.betaLactamAllergyOrAlternative.isNotBlank()) {
                                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                                Text("Альтернатива / аллергия на бета-лактамы", style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale), fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.secondary)
                                                                Text(activeV.betaLactamAllergyOrAlternative, style = bodyStyle)
                                                            }
                                                        }
                                                        if (activeV.stepDownOral.isNotBlank()) {
                                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                                Text("Ступенчатый переход внутривенно → внутрь", style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale), fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.tertiary)
                                                                Text(activeV.stepDownOral, style = bodyStyle)
                                                            }
                                                        }
                                                    }
                                                }
                                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                                    TextButton(
                                                        onClick = {
                                                            val txt = "Диагноз: ${item.title} (${activeV.severityOrProfile})\nНазначение: ${activeV.diaryTemplate}"
                                                            copyAssignmentText(context, "Назначение", txt)
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                                    ) {
                                                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Скопировать назначение", style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale), fontWeight = FontWeight.SemiBold)
                                                    }
                                                }
                                            }
                                            if (nos.sourceProtocol.isNotBlank()) {
                                                Text("Источник: ${nos.sourceProtocol}", style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale), fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        } else if (item.antifungal != null) {
                                            val af = item.antifungal
                                            Text(
                                                text = buildAnnotatedString {
                                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)) {
                                                        append("1-я линия:\n")
                                                    }
                                                    append(af.firstLine)
                                                },
                                                style = bodyStyle
                                            )
                                            if (af.alternatives.isNotBlank()) {
                                                Text(
                                                    text = buildAnnotatedString {
                                                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                                            append("Альтернативы:\n")
                                                        }
                                                        append(af.alternatives)
                                                    },
                                                    style = bodyStyle,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (af.notes.isNotBlank()) Text(af.notes, style = bodyStyle, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.tertiary)
                                            if (af.source.isNotBlank()) Text("Источник: ${af.source}", style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale), fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            val afCopy = "Противогрибковая терапия (${af.infection}):\n1-я линия: ${af.firstLine}\n${af.notes}"
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                                TextButton(
                                                    onClick = { copyAssignmentText(context, "Антимикотики", afCopy) },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                                ) {
                                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Скопировать назначение", style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale), fontWeight = FontWeight.SemiBold)
                                                }
                                            }
                                        }
                                    }
                                }

                                if (animMode == AnimationMode.OFF) {
                                    if (isExpanded) expandedContent()
                                } else {
                                    AnimatedVisibility(
                                        visible = isExpanded,
                                        enter = expandVertically(tween(animMode.durationMs, easing = FastOutSlowInEasing)) + fadeIn(tween(animMode.durationMs)),
                                        exit = shrinkVertically(tween((animMode.durationMs * 0.85f).toInt(), easing = FastOutSlowInEasing)) + fadeOut(tween((animMode.durationMs * 0.85f).toInt()))
                                    ) { expandedContent() }
                                }
                            }
                        }
                    }
                }
            }

            AbxSubMode.PAP -> {
                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                    var papCatExpanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(
                        expanded = papCatExpanded,
                        onExpandedChange = { papCatExpanded = !papCatExpanded }
                    ) {
                        CompactOutlinedField(
                            value = selectedPapCategory,
                            onValueChange = {},
                            readOnly = true,
                            label = "Раздел хирургии",
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = papCatExpanded) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = papCatExpanded, onDismissRequest = { papCatExpanded = false }) {
                            repeat(papCategories.size) { index ->
                                val cat = papCategories[index]
                                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                DropdownMenuItem(
                                    text = { Text(cat) },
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
                    verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 12.dp)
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

                            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { showPediatricPapCalc = !showPediatricPapCalc },
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Расчёт антибиотикопрофилактики для детей",
                                            style = titleStyle,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.weight(1f).padding(end = 6.dp)
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = if (showPediatricPapCalc) "Скрыть" else "Показать",
                                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Icon(
                                                imageVector = if (showPediatricPapCalc) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    if (showPediatricPapCalc) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            NumericFieldWithUnitAfter(
                                                value = papChildWeightText,
                                                onValueChange = { papChildWeightText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                                label = "Вес",
                                                unit = "кг",
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                modifier = Modifier.weight(1f)
                                            )
                                            NumericFieldWithUnitAfter(
                                                value = papChildYearsText,
                                                onValueChange = { papChildYearsText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                                label = "Возраст",
                                                unit = "лет",
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                modifier = Modifier.weight(0.95f)
                                            )
                                            NumericFieldWithUnitAfter(
                                                value = papChildMonthsText,
                                                onValueChange = { papChildMonthsText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                                label = "Возраст",
                                                unit = "мес",
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                modifier = Modifier.weight(0.95f)
                                            )
                                        }

                                        ExposedDropdownMenuBox(
                                            expanded = papDrugDropdownExpanded,
                                            onExpandedChange = { papDrugDropdownExpanded = !papDrugDropdownExpanded }
                                        ) {
                                            CompactOutlinedField(
                                                value = selectedPedDrug?.drugName ?: "",
                                                onValueChange = {},
                                                readOnly = true,
                                                label = "Антибиотик",
                                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = papDrugDropdownExpanded) },
                                                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                                            )
                                            ExposedDropdownMenu(expanded = papDrugDropdownExpanded, onDismissRequest = { papDrugDropdownExpanded = false }) {
                                                repeat(pCalc.drugs.size) { index ->
                                                    val d = pCalc.drugs[index]
                                                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                                    DropdownMenuItem(
                                                        text = { Text(d.drugName) },
                                                        onClick = {
                                                            selectedPapDrugId = d.drugId
                                                            papDrugDropdownExpanded = false
                                                        }
                                                    )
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
                                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                                    shape = RoundedCornerShape(10.dp),
                                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        Text("Разовая доза: $doseStr", style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                                        Text("Возраст и масса: ${activeRule.condition}", style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale), fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                                        Text("Введение: $routeExpanded (за ${activeRule.timingMinutesBefore} минут, длительность инфузии ${activeRule.infusionDurationMin} минут)", style = bodyStyle, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                                        if (activeRule.repeatIntervalHours != null) {
                                                            Text("Повторное введение: через ${activeRule.repeatIntervalHours} часов", style = bodyStyle, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                                        }
                                                        if (selectedPedDrug.contraindicationNote.isNotBlank()) {
                                                            Text("Ограничения: ${expandMedicalAbbreviations(selectedPedDrug.contraindicationNote)}", style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale), fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.error)
                                                        }
                                                    }
                                                }
                                            } else {
                                                Text("Для введенных параметров нет подходящего правила или препарат противопоказан.", style = bodyStyle, color = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    items(count = filteredProcs.size, key = { index -> filteredProcs[index].id }) { index ->
                        val proc = filteredProcs[index]
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(if (compact) 10.dp else 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(proc.category, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)
                                Text(proc.procedure, style = titleStyle, fontWeight = FontWeight.Bold)
                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)) {
                                            append("Рекомендуемый режим:\n")
                                        }
                                        append(proc.recommendedRegimen)
                                    },
                                    style = bodyStyle
                                )
                                if (proc.allergyRegimen.isNotBlank()) {
                                    Text(
                                        text = buildAnnotatedString {
                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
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
                                    TextButton(
                                        onClick = { copyAssignmentText(context, "Профилактика: ${proc.procedure}", papCopy) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Скопировать", style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale), fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AbxSubMode.DOSES -> {
                val selectedDrug = db.drugs.firstOrNull { it.id == selectedDrugId } ?: db.drugs.firstOrNull()
                val weightKg = weightText.replace(',', '.').toDoubleOrNull()?.coerceIn(0.5, 300.0)
                val ageYears = ageText.replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 120.0)
                val scrVal = scrText.replace(',', '.').toDoubleOrNull()
                val baselineScrVal = baselineScrText.replace(',', '.').toDoubleOrNull()
                val heightCm = heightText.replace(',', '.').toDoubleOrNull()?.coerceIn(30.0, 260.0)
                val gfrVal = gfrManualText.replace(',', '.').toDoubleOrNull()?.coerceIn(1.0, 250.0)
                val hasRenalInput = !isChild && (scrText.isNotBlank() || gfrManualText.isNotBlank())

                val ckdCockcroftCrCl = remember(isChild, renalCalcMode, scrVal, ageYears, weightKg, heightCm, isFemale) {
                    if (!isChild && renalCalcMode == RenalCalcMode.CKD && scrVal != null && ageYears != null) {
                        calculateCockcroftGaultCrCl(
                            scrMicromolPerL = scrVal,
                            ageYears = ageYears,
                            weightKg = weightKg,
                            heightCm = heightCm,
                            isFemale = isFemale
                        )
                    } else {
                        null
                    }
                }

                val akiEval = remember(isChild, renalCalcMode, scrVal, baselineScrVal) {
                    if (!isChild && renalCalcMode == RenalCalcMode.AKI) {
                        evaluateAkiStage(scrVal, baselineScrVal)
                    } else {
                        null
                    }
                }

                val filteredDrugs = remember(db.drugs, drugSearchText, selectedDrug) {
                    val q = drugSearchText.trim().lowercase()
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

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 12.dp)
                ) {
                    if (!isChild) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RenalCalcMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = renalCalcMode == mode,
                                        onClick = { renalCalcMode = mode },
                                        label = {
                                            Text(
                                                text = mode.title,
                                                maxLines = 1,
                                                softWrap = false,
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    item {
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilterChip(
                                        selected = !isChild,
                                        onClick = { isChild = false },
                                        label = { Text("Взрослый", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium) }
                                    )
                                    FilterChip(
                                        selected = isChild,
                                        onClick = { isChild = true },
                                        label = { Text("Ребёнок", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium) }
                                    )
                                    if (!isChild) {
                                        FilterChip(
                                            selected = !isFemale,
                                            onClick = { isFemale = false },
                                            label = { Text("М", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium) }
                                        )
                                        FilterChip(
                                            selected = isFemale,
                                            onClick = { isFemale = true },
                                            label = { Text("Ж", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium) }
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    NumericFieldWithUnitAfter(
                                        value = weightText,
                                        onValueChange = { weightText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                        label = "Вес",
                                        unit = "кг",
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.weight(1f)
                                    )
                                    NumericFieldWithUnitAfter(
                                        value = ageText,
                                        onValueChange = { ageText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                        label = "Возраст",
                                        unit = "лет",
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                if (!isChild) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        NumericFieldWithUnitAfter(
                                            value = scrText,
                                            onValueChange = { scrText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                            label = "Креатинин",
                                            unit = "мкмоль/л",
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = Modifier.weight(1f)
                                        )
                                        NumericFieldWithUnitAfter(
                                            value = gfrManualText,
                                            onValueChange = { gfrManualText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                            label = if (renalCalcMode == RenalCalcMode.AKI) "рКК" else "рСКФ",
                                            unit = if (renalCalcMode == RenalCalcMode.AKI) "мл/мин" else "мл/мин/1.73м2",
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    if (renalCalcMode == RenalCalcMode.CKD) {
                                        NumericFieldWithUnitAfter(
                                            value = heightText,
                                            onValueChange = { heightText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                            label = "Рост",
                                            unit = "см",
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        if (gfrVal != null) {
                                            val stageLabel = getCkdStageLabel(gfrVal)
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(8.dp),
                                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Text(
                                                        text = "Стадия ХБП: $stageLabel",
                                                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp * cardScale),
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                    Text(
                                                        text = "рСКФ: ${formatDoseNumber(gfrVal)} мл/мин/1.73 м2",
                                                        style = bodyStyle,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    if (ckdCockcroftCrCl != null) {
                                                        Text(
                                                            text = "рКК: ${formatDoseNumber(ckdCockcroftCrCl)} мл/мин",
                                                            style = bodyStyle,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MaterialTheme.colorScheme.secondary
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            NumericFieldWithUnitAfter(
                                                value = baselineScrText,
                                                onValueChange = { baselineScrText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                                label = "Исх. Cr",
                                                unit = "мкмоль/л",
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                modifier = Modifier.weight(1f)
                                            )
                                            NumericFieldWithUnitAfter(
                                                value = heightText,
                                                onValueChange = { heightText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                                label = "Рост",
                                                unit = "см",
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                modifier = Modifier.weight(1f)
                                            )
                                        }

                                        if (akiEval != null) {
                                            if (akiEval.isCriticalRed) {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.errorContainer,
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(10.dp),
                                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Text(
                                                            text = akiEval.stageTitle,
                                                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp * cardScale),
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.onErrorContainer
                                                        )
                                                        Text(
                                                            text = akiEval.description,
                                                            style = bodyStyle,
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
                                                    }
                                                }
                                            } else {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(8.dp),
                                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                                    ) {
                                                        Text(
                                                            text = akiEval.stageTitle,
                                                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp * cardScale),
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.primary
                                                        )
                                                        Text(
                                                            text = akiEval.description,
                                                            style = bodyStyle,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                        ExposedDropdownMenuBox(
                            expanded = drugDropdownExpanded,
                            onExpandedChange = { drugDropdownExpanded = !drugDropdownExpanded }
                        ) {
                            CompactOutlinedField(
                                value = drugSearchText,
                                onValueChange = { typed ->
                                    drugSearchText = typed
                                    drugDropdownExpanded = true
                                    val exactMatch = db.drugs.firstOrNull {
                                        it.name.equals(typed.trim(), ignoreCase = true)
                                    }
                                    if (exactMatch != null) {
                                        selectedDrugId = exactMatch.id
                                    }
                                },
                                label = "Поиск и выбор препарата",
                                leadingIcon = {
                                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                trailingIcon = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (drugSearchText.isNotEmpty()) {
                                            IconButton(
                                                onClick = {
                                                    drugSearchText = ""
                                                    drugDropdownExpanded = true
                                                },
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Icon(Icons.Default.Clear, contentDescription = "Очистить", modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = drugDropdownExpanded)
                                    }
                                },
                                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryEditable).fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = drugDropdownExpanded,
                                onDismissRequest = { drugDropdownExpanded = false }
                            ) {
                                repeat(filteredDrugs.size) { index ->
                                    val drug = filteredDrugs[index]
                                    if (index > 0) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                    }
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (drug.isReserve) "${drug.name} — антибиотик резерва" else drug.name,
                                                fontWeight = FontWeight.Medium
                                            )
                                        },
                                        onClick = {
                                            selectedDrugId = drug.id
                                            drugSearchText = drug.name
                                            drugDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (selectedDrug != null) {
                        item {
                            val calculatedPrimaryLine = buildExactCalculatedDoseLine(
                                drug = selectedDrug,
                                isChild = isChild,
                                weightKg = weightKg,
                                ageYears = ageYears,
                                gfrValue = gfrVal,
                                hasRenalInput = hasRenalInput,
                                renalMode = renalCalcMode
                            )

                            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = selectedDrug.name,
                                            style = titleStyle,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (selectedDrug.atcCode.isNotBlank()) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = selectedDrug.atcCode,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }

                                    Text(selectedDrug.group, style = bodyStyle, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)

                                    if (selectedDrug.isReserve) {
                                        Text(
                                            text = "Антибиотик резерва (Приложение 4 к Приказу МЗ РБ № 522)",
                                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp * cardScale),
                                            fontWeight = FontWeight.Bold,
                                            fontStyle = FontStyle.Italic,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = calculatedPrimaryLine,
                                            modifier = Modifier.padding(8.dp),
                                            style = bodyStyle,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }

                                    Text(
                                        text = buildAnnotatedString {
                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)) {
                                                append(if (isChild) "Дозирование (дети):\n" else "Стандартная доза (взрослые):\n")
                                            }
                                            append(if (isChild) selectedDrug.pediatricDosing else selectedDrug.adultStandardDose)
                                        },
                                        style = bodyStyle
                                    )

                                    if (!isChild) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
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
                                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Скопировать назначение")
                                    }
                                }
                            }
                        }
                    }
                }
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

                val renalHepaticMatches = remember(db.renalHepaticSummary, searchQuery) {
                    if (!hasSearch) true else matchesQuery(
                        searchQuery,
                        db.renalHepaticSummary.cockcroftGaultAndCkdEpiNote,
                        db.renalHepaticSummary.akiAndCkdDefinitions,
                        db.renalHepaticSummary.childPughNote
                    ) || matchesQueryList(searchQuery, db.renalHepaticSummary.gfrCalculationFormulas) ||
                            matchesQueryList(searchQuery, db.renalHepaticSummary.childPughClasses)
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
                                titleStyle = titleStyle,
                                initiallyExpanded = hasSearch
                            ) {
                                if (db.pap.timing.isNotBlank()) {
                                    Text(
                                        buildAnnotatedString {
                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Время введения: ") }
                                            append(db.pap.timing)
                                        },
                                        style = bodyStyle
                                    )
                                }
                                if (db.pap.duration.isNotBlank()) {
                                    Text(
                                        buildAnnotatedString {
                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Длительность: ") }
                                            append(db.pap.duration)
                                        },
                                        style = bodyStyle
                                    )
                                }
                                if (db.pap.governance.isNotBlank()) {
                                    Text(
                                        buildAnnotatedString {
                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)) { append("Организация и контроль: ") }
                                            append(db.pap.governance)
                                        },
                                        style = bodyStyle
                                    )
                                }
                                if (db.pap.vancomycinIndications.isNotBlank()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Показания к ванкомицину", style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                                    Text(db.pap.vancomycinIndications, style = bodyStyle)
                                }
                                if (db.pap.repeatTriggers.isNotBlank()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Повторное введение во время операции", style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                                    Text(db.pap.repeatTriggers, style = bodyStyle)
                                }
                                if (db.pap.repeatIntervals.isNotEmpty()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Интервалы повторного введения", style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
                                    db.pap.repeatIntervals.forEach { rep ->
                                        Text(
                                            buildAnnotatedString {
                                                append("• ")
                                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(rep.drug) }
                                                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(" (период полувыведения ${rep.tHalf}): ") }
                                                append(rep.repeatInterval)
                                            },
                                            style = bodyStyle
                                        )
                                    }
                                }
                                if (db.pap.allergyCombinations.isNotEmpty()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("При аллергии на бета-лактамы I типа", style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                                    Text(db.pap.allergyCombinations.joinToString("\n") { "• $it" }, style = bodyStyle)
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
                                titleStyle = titleStyle,
                                initiallyExpanded = hasSearch
                            ) {
                                if (generalRulesText.isNotBlank()) {
                                    Text("Общие правила у детей", style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    Text(generalRulesText, style = bodyStyle)
                                }
                                if (db.pap.pediatricDoses.isNotEmpty()) {
                                    if (generalRulesText.isNotBlank()) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    }
                                    Text("Дозировки у детей", style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                                    Text(db.pap.pediatricDoses.joinToString("\n") { "• $it" }, style = bodyStyle)
                                }
                                if (pCalc != null && pCalc.drugs.isNotEmpty()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Препараты и режимы (педиатрия)", style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
                                    pCalc.drugs.forEachIndexed { dIdx, d ->
                                        if (dIdx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(d.drugName, style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                            d.ageWeightRules.forEach { r ->
                                                val dStr = if (r.fixedDoseMg != null) formatGramOrMg(r.fixedDoseMg) else r.doseMgPerKgRange.ifBlank { "${r.doseMgPerKg} мг/кг" }
                                                val rExpanded = expandMedicalAbbreviations(r.route)
                                                Text("• ${r.condition}: $dStr, $rExpanded, за ${r.timingMinutesBefore} минут", style = bodyStyle)
                                            }
                                            if (d.contraindicationNote.isNotBlank()) {
                                                Text(expandMedicalAbbreviations(d.contraindicationNote), style = bodyStyle, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (renalHepaticMatches) {
                        item(key = "rules_renal") {
                            CollapsibleReferenceSection(
                                title = "Функция почек и печени (Приказ № 522, Пост. № 93)",
                                titleColor = MaterialTheme.colorScheme.primary,
                                titleStyle = titleStyle,
                                initiallyExpanded = hasSearch
                            ) {
                                if (db.renalHepaticSummary.cockcroftGaultAndCkdEpiNote.isNotBlank()) {
                                    Text(db.renalHepaticSummary.cockcroftGaultAndCkdEpiNote, style = bodyStyle, fontStyle = FontStyle.Italic)
                                }
                                if (db.renalHepaticSummary.akiAndCkdDefinitions.isNotBlank()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Острое повреждение почек и хроническая болезнь почек", style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                                    Text(db.renalHepaticSummary.akiAndCkdDefinitions, style = bodyStyle)
                                }
                                if (db.renalHepaticSummary.gfrCalculationFormulas.isNotEmpty()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Формулы и методы оценки скорости клубочковой фильтрации", style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
                                    Text(db.renalHepaticSummary.gfrCalculationFormulas.joinToString("\n") { "• $it" }, style = bodyStyle)
                                }
                                if (db.renalHepaticSummary.childPughClasses.isNotEmpty()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text(db.renalHepaticSummary.childPughNote, style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    Text(db.renalHepaticSummary.childPughClasses.joinToString("\n") { "• $it" }, style = bodyStyle)
                                }
                            }
                        }
                    }

                    if (stepDownMatches) {
                        item(key = "rules_stepdown") {
                            CollapsibleReferenceSection(
                                title = "Ступенчатый переход и отмена АБТ (Приказ МЗ РБ № 522)",
                                titleColor = MaterialTheme.colorScheme.primary,
                                titleStyle = titleStyle,
                                initiallyExpanded = hasSearch
                            ) {
                                if (db.efficacyEvaluationWindow.isNotBlank()) {
                                    Text(
                                        buildAnnotatedString {
                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)) { append("Оценка эффективности: ") }
                                            append(db.efficacyEvaluationWindow)
                                        },
                                        style = bodyStyle
                                    )
                                }
                                if (db.stepDownCriteria.isNotEmpty()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Критерии ступенчатого перехода", style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                                    Text(db.stepDownCriteria.joinToString("\n") { "• $it" }, style = bodyStyle)
                                }
                                if (db.respDurationRules.isNotBlank() || db.respClinicalStabilityRequired.isNotBlank()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Отмена при респираторных инфекциях", style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
                                    if (db.respDurationRules.isNotBlank()) {
                                        Text(
                                            buildAnnotatedString {
                                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Длительность: ") }
                                                append(db.respDurationRules)
                                            },
                                            style = bodyStyle
                                        )
                                    }
                                    if (db.respClinicalStabilityRequired.isNotBlank()) {
                                        Text(
                                            buildAnnotatedString {
                                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Критерии отмены: ") }
                                                append(db.respClinicalStabilityRequired)
                                            },
                                            style = bodyStyle
                                        )
                                    }
                                }
                                if (db.procalcitoninGuidance.isNotEmpty()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Шкала прокальцитонина", style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    db.procalcitoninGuidance.forEach { (k, v) ->
                                        Text(
                                            buildAnnotatedString {
                                                append("• ")
                                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("$k: ") }
                                                append(v)
                                            },
                                            style = bodyStyle
                                        )
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                Text("EUCAST (Приложение 5 к Приказу МЗ РБ № 522)", style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                                Text(
                                    buildAnnotatedString {
                                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("• S: ") }
                                        append("${db.eucastS}\n")
                                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("• I: ") }
                                        append("${db.eucastI}\n")
                                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("• R: ") }
                                        append(db.eucastR)
                                    },
                                    style = bodyStyle
                                )
                            }
                        }
                    }

                    if (microMatches) {
                        item(key = "rules_micro") {
                            CollapsibleReferenceSection(
                                title = "Правила забора микробиологических посевов (Приложение 1 к Приказу МЗ РБ № 522)",
                                titleColor = MaterialTheme.colorScheme.primary,
                                titleStyle = titleStyle,
                                initiallyExpanded = hasSearch
                            ) {
                                if (db.microbiologyRules.bloodCulture.isNotBlank()) {
                                    Text("Гемокультура", style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    Text(db.microbiologyRules.bloodCulture, style = bodyStyle)
                                }
                                if (db.microbiologyRules.urineCulture.isNotBlank()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Посев мочи", style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                                    Text(db.microbiologyRules.urineCulture, style = bodyStyle)
                                }
                                if (db.microbiologyRules.respiratorySamples.isNotBlank()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Дыхательные пути", style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
                                    Text(db.microbiologyRules.respiratorySamples, style = bodyStyle)
                                }
                                if (db.microbiologyRules.skinAndWounds.isNotBlank()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Кожа и раны", style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    Text(db.microbiologyRules.skinAndWounds, style = bodyStyle)
                                }
                                if (db.microbiologyRules.nosocomialInfections.isNotBlank()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Внутрибольничные инфекции", style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                                    Text(db.microbiologyRules.nosocomialInfections, style = bodyStyle)
                                }
                            }
                        }
                    }

                    if (pitfallsMatches) {
                        item(key = "rules_pitfalls") {
                            CollapsibleReferenceSection(
                                title = "Нерациональные сочетания, аллергия и ошибки (Приказ МЗ РБ № 522)",
                                titleColor = MaterialTheme.colorScheme.primary,
                                titleStyle = titleStyle,
                                initiallyExpanded = hasSearch
                            ) {
                                if (db.forbiddenCombinations.isNotEmpty()) {
                                    Text("Нерациональные или нежелательные комбинации", style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                                    db.forbiddenCombinations.forEach { (comb, reason) ->
                                        Text(
                                            buildAnnotatedString {
                                                append("• ")
                                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(comb) }
                                                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append("\n  Причина: $reason") }
                                            },
                                            style = bodyStyle
                                        )
                                    }
                                }
                                if (db.crossAllergyRules.isNotEmpty()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Перекрёстная аллергия", style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
                                    Text(db.crossAllergyRules.joinToString("\n") { "• $it" }, style = bodyStyle)
                                }
                                if (db.typicalPrescribingErrors.isNotEmpty()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text("Типичные ошибки", style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                                    Text(db.typicalPrescribingErrors.joinToString("\n") { "• $it" }, style = bodyStyle)
                                }
                            }
                        }
                    }

                    if (resistanceMatches) {
                        item(key = "rules_resistance") {
                            CollapsibleReferenceSection(
                                title = "Детерминанты резистентности (Приложение 7 к Приказу МЗ РБ № 522) • ${filteredResistance.size}",
                                titleColor = MaterialTheme.colorScheme.primary,
                                titleStyle = titleStyle,
                                initiallyExpanded = hasSearch
                            ) {
                                if (db.resistanceApp7.generalNote.isNotBlank()) {
                                    Text(db.resistanceApp7.generalNote, style = bodyStyle, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                            style = titleStyle
                                        )
                                        Text(
                                            buildAnnotatedString {
                                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Механизм: ") }
                                                append(res.mechanism)
                                            },
                                            style = bodyStyle
                                        )
                                        if (res.resistantTo.isNotEmpty()) {
                                            Text(
                                                buildAnnotatedString {
                                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Устойчивость:\n") }
                                                    append(res.resistantTo.joinToString("\n") { "• $it" })
                                                },
                                                style = bodyStyle,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                        if (res.possibleAbx.isNotEmpty()) {
                                            Text(
                                                buildAnnotatedString {
                                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Возможные препараты:\n") }
                                                    append(res.possibleAbx.joinToString("\n") { "• $it" })
                                                },
                                                style = bodyStyle,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        if (res.note.isNotBlank()) {
                                            Text("Примечание: ${res.note}", style = bodyStyle, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (hasSearch && !papMatches && !pedMatches && !renalHepaticMatches && !stepDownMatches && !microMatches && !pitfallsMatches && !resistanceMatches) {
                        item(key = "rules_empty") {
                            Text(
                                text = "По запросу «${searchQuery.trim()}» ничего не найдено.",
                                style = bodyStyle,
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
private fun CollapsibleReferenceSection(
    title: String,
    titleColor: Color,
    titleStyle: TextStyle,
    initiallyExpanded: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    var expanded by remember(initiallyExpanded) { mutableStateOf(initiallyExpanded) }
    val animMode = AppSettings.animationMode

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { expanded = !expanded }
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = titleStyle,
                    fontWeight = FontWeight.Bold,
                    color = titleColor,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Icon(
                    imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val bodyBlock: @Composable () -> Unit = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    content = content
                )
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

@Composable
private fun AbxSearchBar(value: String, onValueChange: (String) -> Unit, placeholder: String) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(0.92f).height(42.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.Clear, contentDescription = "Очистить", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
