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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Stable
class MedicalCalculatorsUiState {
    var searchQuery by mutableStateOf("")
    var selectedCategoryId by mutableStateOf("all") // "all", "fav", "vte", "converters", or specialty id
    var activeCalculatorId by mutableStateOf<String?>(null)
    var showVteScales by mutableStateOf(false)
    var showConverters by mutableStateOf(false)
    val calculatorInputs = mutableStateMapOf<String, MutableMap<String, String>>()

    fun getInputMap(calc: MedicalCalculatorDef): MutableMap<String, String> {
        return calculatorInputs.getOrPut(calc.id) {
            mutableStateMapOf<String, String>().apply {
                calc.inputs.forEach { inp ->
                    when (inp.type) {
                        "enum" -> this[inp.key] = inp.enumValues.firstOrNull().orEmpty()
                        "boolean" -> this[inp.key] = "false"
                        else -> this[inp.key] = ""
                    }
                }
            }
        }
    }

    fun resetCalculator(calc: MedicalCalculatorDef) {
        val m = getInputMap(calc)
        calc.inputs.forEach { inp ->
            m[inp.key] = when (inp.type) {
                "enum" -> inp.enumValues.firstOrNull().orEmpty()
                "boolean" -> "false"
                else -> ""
            }
        }
    }

    fun hasSubScreenOpen(): Boolean = activeCalculatorId != null || showVteScales || showConverters

    fun closeSubScreen() {
        activeCalculatorId = null
        showVteScales = false
        showConverters = false
    }
}

private fun enumDisplayLabel(value: String): String = when (value) {
    "male" -> "Мужской"
    "female" -> "Женский"
    "umol_L" -> "мкмоль/л"
    "mg_dL" -> "мг/дл"
    "0" -> "Нет / 0"
    "1" -> "Да / 1"
    else -> value
}

@Composable
fun MedicalCalculatorsHubScreen(
    state: MedicalCalculatorsUiState,
    vteState: VteUiState,
    doseCalcState: DoseCalculatorUiState
) {
    val context = LocalContext.current
    val db = VnCalculatorEngine.medicalCalculatorsDb
    val cardScale = AppSettings.cardFontSize.cardTextScaleFactor
    val animMode = AppSettings.animationMode
    val compact = AppSettings.compactCards

    if (db == null) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            Text("База medical_calculators.json не найдена.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    // Sub-screen 1: VTE Scales (Caprini, Wells, HAS-BLED)
    if (state.showVteScales) {
        Column(modifier = Modifier.fillMaxSize()) {
            HubBackBar(
                title = "Шкалы ВТЭО и риски",
                onBack = { state.showVteScales = false }
            )
            VteAnticoagulantsTab(
                subMode = VteSubMode.SCALES,
                vteState = vteState,
                doseCalcState = doseCalcState,
                onOpenHasBled = { vteState.selectedScale = VteScaleType.HAS_BLED }
            )
        }
        return
    }

    // Sub-screen 2: Unit Converters
    if (state.showConverters) {
        UnitConvertersScreen(
            converters = db.converters,
            cardScale = cardScale,
            onBack = { state.showConverters = false }
        )
        return
    }

    // Sub-screen 3: Individual Formula Calculator
    val activeCalc = state.activeCalculatorId?.let { id -> db.formulas.firstOrNull { it.id == id } }
    if (activeCalc != null) {
        MedicalCalculatorDetailScreen(
            calc = activeCalc,
            inputMap = state.getInputMap(activeCalc),
            onReset = { state.resetCalculator(activeCalc) },
            onBack = { state.activeCalculatorId = null },
            cardScale = cardScale,
            animMode = animMode,
            context = context
        )
        return
    }

    // Main Catalog View
    val q = state.searchQuery.trim().lowercase()
    val hasSearch = q.isNotBlank()
    val favSnapshot = AppSettings.favoriteKeys.toSet()

    val filteredFormulas = remember(db.formulas, q, state.selectedCategoryId, favSnapshot) {
        db.formulas.filter { f ->
            val favKey = "med_calc_${f.id}"
            val catOk = when {
                hasSearch -> true
                state.selectedCategoryId == "all" -> true
                state.selectedCategoryId == "fav" -> favSnapshot.contains(favKey)
                else -> f.categoryId == state.selectedCategoryId
            }
            val qOk = if (q.isBlank()) true else {
                f.name.lowercase().contains(q) ||
                    f.specialty.lowercase().contains(q) ||
                    f.description.lowercase().contains(q) ||
                    f.sourceProtocol.lowercase().contains(q)
            }
            catOk && qOk
        }
    }

    val titleStyle = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp * cardScale, lineHeight = 19.5.sp * cardScale)
    val bodyStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp * cardScale, lineHeight = 17.sp * cardScale)

    val chipItems = remember(db.specialties, favSnapshot) {
        val list = mutableListOf(
            "all" to "Все",
            "fav" to "Избранное",
            "vte" to "ВТЭО (4)",
            "converters" to "Конвертеры (5)"
        )
        db.specialties.forEach { sp ->
            val short = sp.name.substringBefore(",").substringBefore(" (").trim()
            list += sp.id to short
        }
        list
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            ModuleSearchBar(
                value = state.searchQuery,
                onValueChange = { state.searchQuery = it },
                placeholder = "Поиск: CKD-EPI, MELD, Паркланд, QTc, FIB-4, Caprini..."
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 12.dp)
        ) {
            items(chipItems, key = { it.first }) { (id, label) ->
                val isSelected = !hasSearch && state.selectedCategoryId == id
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    border = if (isSelected) null else BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.noRippleClickable {
                        when (id) {
                            "vte" -> state.showVteScales = true
                            "converters" -> state.showConverters = true
                            else -> {
                                state.selectedCategoryId = id
                                if (hasSearch) state.searchQuery = ""
                            }
                        }
                    }
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp * cardScale),
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 16.dp)
        ) {
            // Quick access cards for VTE Scales & Unit Converters when on "all" or matching search
            if ((state.selectedCategoryId == "all" && !hasSearch) || (hasSearch && ("втэо".contains(q) || "caprini".contains(q) || "wells".contains(q) || "has-bled".contains(q)))) {
                item(key = "quick_vte_card") {
                    QuickHubBanner(
                        title = "Шкалы ВТЭО и риски кровотечений (4 шкалы)",
                        subtitle = "Caprini (39 факторов), Wells ТГВ, Wells ТЭЛА, HAS-BLED • с памятью 3 расчётов",
                        badge = "№ 17",
                        onClick = { state.showVteScales = true },
                        cardScale = cardScale
                    )
                }
            }
            if ((state.selectedCategoryId == "all" && !hasSearch) || (hasSearch && ("конверт".contains(q) || "мкмоль".contains(q) || "bun".contains(q)))) {
                item(key = "quick_conv_card") {
                    QuickHubBanner(
                        title = "Конвертеры лабораторных единиц (5)",
                        subtitle = "Креатинин, билирубин, триглицериды, альбумин, мочевина ↔ BUN",
                        badge = "СИ",
                        onClick = { state.showConverters = true },
                        cardScale = cardScale
                    )
                }
            }

            items(filteredFormulas, key = { "calc_${it.id}" }) { calc ->
                val favKey = "med_calc_${calc.id}"
                val isFav = favSnapshot.contains(favKey)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    shadowElevation = 1.dp,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { state.activeCalculatorId = calc.id }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = calc.name,
                                style = titleStyle,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${calc.specialty.substringBefore(",").trim()} • ${calc.resultUnit}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (calc.description.isNotBlank()) {
                                Text(
                                    text = calc.description,
                                    style = bodyStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(onClick = { AppSettings.toggleFavorite(context, favKey) }, modifier = Modifier.size(34.dp)) {
                            Icon(
                                imageVector = if (isFav) Icons.Filled.Star else Icons.Outlined.Star,
                                contentDescription = "Избранное",
                                tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            if (filteredFormulas.isEmpty()) {
                item(key = "calc_empty") {
                    Text(
                        text = if (state.selectedCategoryId == "fav") "В избранном пока нет калькуляторов. Нажмите ☆ на нужной формуле."
                        else "По запросу «${state.searchQuery.trim()}» формулы не найдены.",
                        style = bodyStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickHubBanner(
    title: String,
    subtitle: String,
    badge: String,
    onClick: () -> Unit,
    cardScale: Float
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp * cardScale),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp * cardScale),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primary) {
                Text(
                    text = badge,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

@Composable
private fun HubBackBar(title: String, onBack: () -> Unit, trailing: @Composable RowScope.() -> Unit = {}) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "К списку")
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            trailing()
        }
    }
}

@Composable
private fun MedicalCalculatorDetailScreen(
    calc: MedicalCalculatorDef,
    inputMap: MutableMap<String, String>,
    onReset: () -> Unit,
    onBack: () -> Unit,
    cardScale: Float,
    animMode: AnimationMode,
    context: Context
) {
    val favKey = "med_calc_${calc.id}"
    val isFav = AppSettings.isFavorite(favKey)
    val result = MedicalCalculatorsEngine.evaluateMedicalCalculator(calc.id, inputMap.toMap())

    var showFormula by remember(calc.id) { mutableStateOf(false) }
    var showInterp by remember(calc.id) { mutableStateOf(false) }
    var showRef by remember(calc.id) { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        HubBackBar(title = calc.name, onBack = onBack) {
            IconButton(onClick = { AppSettings.toggleFavorite(context, favKey) }) {
                Icon(
                    imageVector = if (isFav) Icons.Filled.Star else Icons.Outlined.Star,
                    contentDescription = "Избранное",
                    tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onReset) {
                Icon(Icons.Default.Refresh, contentDescription = "Сброс", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(12.dp)
        ) {
            if (calc.description.isNotBlank()) {
                item(key = "desc") {
                    Text(
                        text = calc.description,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp * cardScale, lineHeight = 18.sp * cardScale),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Inputs Card
            item(key = "inputs") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        calc.inputs.forEach { inp ->
                            val curVal = inputMap[inp.key].orEmpty()
                            when (inp.type) {
                                "boolean" -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = inp.label,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp * cardScale),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                                        )
                                        Switch(
                                            checked = curVal.equals("true", ignoreCase = true) || curVal == "1",
                                            onCheckedChange = { inputMap[inp.key] = if (it) "true" else "false" }
                                        )
                                    }
                                }
                                "enum" -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = inp.label,
                                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp * cardScale),
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(inp.enumValues) { opt ->
                                                val sel = curVal == opt
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                                                    border = if (sel) null else BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                                                    modifier = Modifier.noRippleClickable { inputMap[inp.key] = opt }
                                                ) {
                                                    Text(
                                                        text = enumDisplayLabel(opt),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                else -> {
                                    val unitSuffix = if (inp.unit.isNotBlank()) " (${inp.unit})" else ""
                                    OutlinedTextField(
                                        value = curVal,
                                        onValueChange = { raw ->
                                            inputMap[inp.key] = raw.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' || ch == '-' }
                                        },
                                        label = { Text("${inp.label}$unitSuffix", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Live Result Card
            item(key = "result") {
                val resColor = if (result?.isWarning == true) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (result != null) resColor.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, if (result != null) resColor.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (result == null) {
                            Text(
                                text = "Введите параметры выше для расчёта",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = result.primaryValue,
                                    fontSize = 30.sp * cardScale,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = resColor
                                )
                                Text(
                                    text = result.unit,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 4.dp)
                                )
                            }
                            if (result.details.isNotBlank()) {
                                Text(
                                    text = result.details,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp * cardScale),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (result.interpretation.isNotBlank()) {
                                Text(
                                    text = result.interpretation,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp * cardScale),
                                    fontWeight = FontWeight.Bold,
                                    color = resColor
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    val txt = "${calc.name}: ${result.primaryValue} ${result.unit}" +
                                        (if (result.details.isNotBlank()) "\n${result.details}" else "") +
                                        (if (result.interpretation.isNotBlank()) "\n${result.interpretation}" else "")
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText(calc.name, txt))
                                    Toast.makeText(context, "Результат скопирован", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                            ) {
                                Icon(Icons.Default.Share, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Скопировать результат", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Collapsible Clean Clinic Reference Cards
            if (calc.formulaText.isNotBlank()) {
                item(key = "formula") {
                    CalcCleanRefCard("Формула", showFormula, { showFormula = !showFormula }, animMode, cardScale) {
                        Text(calc.formulaText, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp * cardScale), color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            if (calc.interpretationLines.isNotEmpty()) {
                item(key = "interp") {
                    CalcCleanRefCard("Интерпретация", showInterp, { showInterp = !showInterp }, animMode, cardScale) {
                        calc.interpretationLines.forEach { line ->
                            Text("• $line", style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp * cardScale), color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
            if (calc.sourceProtocol.isNotBlank() || calc.referenceGuide.isNotBlank()) {
                item(key = "ref") {
                    CalcCleanRefCard("Справка и протокол", showRef, { showRef = !showRef }, animMode, cardScale) {
                        if (calc.sourceProtocol.isNotBlank()) {
                            Text(
                                "Источник: ${calc.sourceProtocol}",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp * cardScale),
                                fontStyle = FontStyle.Italic,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (calc.referenceGuide.isNotBlank()) {
                            Text(calc.referenceGuide, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp * cardScale), color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalcCleanRefCard(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    animMode: AnimationMode,
    cardScale: Float,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 1.dp,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            if (expanded) {
                Box(modifier = Modifier.width(3.dp).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
            }
            Column(modifier = Modifier.weight(1f).padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().noRippleClickable(onToggle),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp * cardScale),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val body: @Composable () -> Unit = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                        content()
                    }
                }
                if (animMode == AnimationMode.OFF) {
                    if (expanded) body()
                } else {
                    AnimatedVisibility(
                        visible = expanded,
                        enter = expandVertically(tween(animMode.durationMs, easing = FastOutSlowInEasing)) + fadeIn(tween(animMode.durationMs)),
                        exit = shrinkVertically(tween((animMode.durationMs * 0.85f).toInt(), easing = FastOutSlowInEasing)) + fadeOut(tween((animMode.durationMs * 0.85f).toInt()))
                    ) { body() }
                }
            }
        }
    }
}

@Composable
private fun UnitConvertersScreen(
    converters: List<UnitConverterDef>,
    cardScale: Float,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        HubBackBar(title = "Конвертеры единиц", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(12.dp)
        ) {
            items(converters, key = { it.id }) { conv ->
                var leftText by remember(conv.id) { mutableStateOf("") }
                var rightText by remember(conv.id) { mutableStateOf("") }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = conv.name,
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp * cardScale),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = leftText,
                                onValueChange = { raw ->
                                    val clean = raw.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }
                                    leftText = clean
                                    val d = clean.replace(',', '.').toDoubleOrNull()
                                    rightText = if (d != null) String.format("%.2f", MedicalCalculatorsEngine.convertMedicalUnit(conv.id, d, true).first).replace('.', ',') else ""
                                },
                                label = { Text(conv.forwardLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = rightText,
                                onValueChange = { raw ->
                                    val clean = raw.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }
                                    rightText = clean
                                    val d = clean.replace(',', '.').toDoubleOrNull()
                                    leftText = if (d != null) String.format("%.2f", MedicalCalculatorsEngine.convertMedicalUnit(conv.id, d, false).first).replace('.', ',') else ""
                                },
                                label = { Text(conv.reverseLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (conv.formula.isNotBlank()) {
                            Text(
                                text = conv.formula,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
