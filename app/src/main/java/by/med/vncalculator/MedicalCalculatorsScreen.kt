package by.med.vncalculator

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Stable
class MedicalCalculatorsUiState {
    var searchQuery by mutableStateOf("")
    var showFavoritesOnly by mutableStateOf(false)
    var activeCalculatorId by mutableStateOf<String?>(null)
    val expandedSpecialties = mutableStateMapOf<String, Boolean>()
    val calculatorInputs = mutableStateMapOf<String, MutableMap<String, String>>()

    fun getInputMap(calc: MedicalCalculatorDef): MutableMap<String, String> {
        return calculatorInputs.getOrPut(calc.id) {
            mutableStateMapOf<String, String>().apply {
                fillDefaults(calc, this)
            }
        }
    }

    fun resetCalculator(calc: MedicalCalculatorDef) {
        val m = getInputMap(calc)
        fillDefaults(calc, m)
    }

    private fun fillDefaults(calc: MedicalCalculatorDef, map: MutableMap<String, String>) {
        calc.inputs.forEach { inp ->
            map[inp.key] = when {
                inp.key == "tab_mode" && calc.defaultTab.isNotBlank() -> calc.defaultTab
                inp.defaultValue != null -> inp.defaultValue
                inp.type == "enum" -> inp.enumValues.firstOrNull().orEmpty()
                inp.type == "boolean" -> "false"
                else -> ""
            }
        }
    }

    fun hasSubScreenOpen(): Boolean = activeCalculatorId != null

    fun closeSubScreen() {
        activeCalculatorId = null
    }
}

internal fun calcIconFor(iconKey: String, categoryId: String): ImageVector = when (iconKey) {
    "cardiology", "ecg_heart", "monitor_heart", "favorite" -> Icons.Default.Favorite
    "emergency", "bolt", "local_fire_department", "notifications_active" -> Icons.Default.Warning
    "check_circle", "verified_user", "shield", "fact_check" -> Icons.Default.CheckCircle
    "checklist", "assignment", "analytics", "monitoring", "timeline", "trending_down" -> Icons.Default.List
    "child_care", "elderly", "accessibility_new", "directions_walk", "fitness_center" -> Icons.Default.Person
    "neurology", "psychology", "bedtime", "sentiment_dissatisfied" -> Icons.Default.Face
    "medication", "vaccines", "healing", "science", "biotech", "coronavirus" -> Icons.Default.Build
    "straighten", "speed", "monitor_weight" -> Icons.Default.DateRange
    "water_drop", "water_ec", "water_loss", "bloodtype", "kidney", "ac_unit" -> Icons.Default.Notifications
    "air", "pulmonology", "smoking_rooms" -> Icons.Default.Search
    else -> when (categoryId) {
        "cardiology_angiology" -> Icons.Default.Favorite
        "neurology_stroke" -> Icons.Default.Face
        "pulmonology" -> Icons.Default.Search
        "combustiology", "icu_resuscitation" -> Icons.Default.Warning
        "pediatrics" -> Icons.Default.Person
        "oncology_hematology", "nephrology_pharmacology", "anesthesiology_perioperative", "endocrinology" -> Icons.Default.Build
        "gastro_hepatology", "rheumatology_dermatology" -> Icons.Default.List
        else -> Icons.Default.Info
    }
}

private fun enumDisplayLabel(inp: MedicalCalcInput, value: String): String {
    inp.valueLabels[value]?.takeIf { it.isNotBlank() }?.let { return it }
    return when (value) {
        "male" -> "Мужской"
        "female" -> "Женский"
        "umol_L" -> "мкмоль/л"
        "mg_dL" -> "мг/дл"
        "0" -> "Нет / 0"
        "1" -> "Да / 1"
        else -> value
    }
}

@Composable
fun MedicalCalculatorsHubScreen(
    state: MedicalCalculatorsUiState,
    @Suppress("UNUSED_PARAMETER") vteState: VteUiState,
    @Suppress("UNUSED_PARAMETER") doseCalcState: DoseCalculatorUiState
) {
    val context = LocalContext.current
    val db = VnCalculatorEngine.medicalCalculatorsDb
    val cardScale = AppSettings.cardFontSize.cardTextScaleFactor
    val animMode = AppSettings.animationMode
    val compact = AppSettings.compactCards
    val viewMode = AppSettings.calcViewMode

    if (db == null) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            Text("База medical_calculators.json не найдена.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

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

    val q = state.searchQuery.trim().lowercase()
    val hasSearch = q.isNotBlank()
    val favSnapshot = AppSettings.favoriteKeys.toSet()
    val favCount = remember(db.formulas, favSnapshot) {
        db.formulas.count { favSnapshot.contains("med_calc_${it.id}") }
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    val titleStyle = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp * cardScale, lineHeight = 19.sp * cardScale)
    val bodyStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 12.2.sp * cardScale, lineHeight = 16.5.sp * cardScale)

    Column(
        modifier = Modifier.fillMaxSize().padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            ModuleSearchBar(
                value = state.searchQuery,
                onValueChange = { state.searchQuery = it },
                placeholder = "Поиск: СКФ, Caprini, Wells, HAS-BLED, GRACE, MELD..."
            )
        }

        // Favorites chip + List/Cards view mode switcher
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (state.showFavoritesOnly) primaryColor else MaterialTheme.colorScheme.surface,
                border = if (state.showFavoritesOnly) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                modifier = Modifier.noRippleClickable { state.showFavoritesOnly = !state.showFavoritesOnly }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                ) {
                    Icon(
                        imageVector = if (state.showFavoritesOnly) Icons.Filled.Star else Icons.Outlined.Star,
                        contentDescription = null,
                        tint = if (state.showFavoritesOnly) MaterialTheme.colorScheme.onPrimary else primaryColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (favCount > 0) "Избранное ($favCount)" else "Избранное",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale),
                        fontWeight = FontWeight.SemiBold,
                        color = if (state.showFavoritesOnly) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            val calcModes = CalcViewMode.entries
            ClinicalSegmentedTrack(
                options = calcModes.map { it.title },
                selectedIndex = calcModes.indexOf(viewMode).coerceAtLeast(0),
                onSelect = { AppSettings.updateCalcViewMode(context, calcModes[it]) },
                cardScale = cardScale,
                modifier = Modifier.width(176.dp)
            )
        }

        if (hasSearch || state.showFavoritesOnly) {
            val filteredFormulas = remember(db.formulas, q, state.showFavoritesOnly, favSnapshot) {
                db.formulas.filter { f ->
                    val favOk = !state.showFavoritesOnly || favSnapshot.contains("med_calc_${f.id}")
                    val qOk = if (q.isBlank()) true else {
                        f.name.lowercase().contains(q) ||
                            f.shortName.lowercase().contains(q) ||
                            f.cardSubtitle.lowercase().contains(q) ||
                            f.specialty.lowercase().contains(q) ||
                            f.description.lowercase().contains(q) ||
                            f.sourceProtocol.lowercase().contains(q)
                    }
                    favOk && qOk
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(if (viewMode == CalcViewMode.CARDS) 8.dp else 0.dp),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 16.dp)
            ) {
                if (viewMode == CalcViewMode.CARDS) {
                    val rows = filteredFormulas.chunked(2)
                    itemsIndexed(rows, key = { idx, _ -> "flat_row_$idx" }) { _, rowItems ->
                        CalculatorCardsRow(
                            items = rowItems,
                            favSnapshot = favSnapshot,
                            cardScale = cardScale,
                            onOpen = { state.activeCalculatorId = it.id },
                            onToggleFav = { AppSettings.toggleFavorite(context, "med_calc_${it.id}") }
                        )
                    }
                } else {
                    itemsIndexed(filteredFormulas, key = { _, it -> "flat_${it.id}" }) { index, calc ->
                        CalculatorListRowCard(
                            calc = calc,
                            isFav = favSnapshot.contains("med_calc_${calc.id}"),
                            titleStyle = titleStyle,
                            bodyStyle = bodyStyle,
                            cardScale = cardScale,
                            groupPosition = ClinicalGroupPosition.of(index, filteredFormulas.size),
                            onOpen = { state.activeCalculatorId = calc.id },
                            onToggleFav = { AppSettings.toggleFavorite(context, "med_calc_${calc.id}") }
                        )
                    }
                }
                if (filteredFormulas.isEmpty()) {
                    item(key = "calc_empty") {
                        Text(
                            text = if (state.showFavoritesOnly) "В избранном пока нет калькуляторов. Нажмите ☆ на нужном расчёте."
                            else "По запросу «${state.searchQuery.trim()}» ничего не найдено.",
                            style = bodyStyle,
                            color = mutedColor,
                            modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp)
                        )
                    }
                }
            }
        } else {
            val grouped = remember(db.formulas, db.specialties) {
                db.specialties.mapNotNull { sp ->
                    val items = db.formulas.filter { it.categoryId == sp.id }
                    if (items.isEmpty()) null else sp to items
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(0.dp),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 16.dp)
            ) {
                itemsIndexed(grouped, key = { _, it -> "sp_${it.first.id}" }) { index, (sp, itemsInSp) ->
                    val expanded = state.expandedSpecialties[sp.id] == true
                    IosAccordionCard(
                        title = sp.name,
                        expanded = expanded,
                        onToggle = { state.expandedSpecialties[sp.id] = !expanded },
                        animMode = animMode,
                        cardScale = cardScale,
                        trailingLabel = "${itemsInSp.size}",
                        compact = compact,
                        groupPosition = ClinicalGroupPosition.of(index, grouped.size)
                    ) {
                        if (viewMode == CalcViewMode.CARDS) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsInSp.chunked(2).forEach { rowItems ->
                                    CalculatorCardsRow(
                                        items = rowItems,
                                        favSnapshot = favSnapshot,
                                        cardScale = cardScale,
                                        onOpen = { state.activeCalculatorId = it.id },
                                        onToggleFav = { AppSettings.toggleFavorite(context, "med_calc_${it.id}") }
                                    )
                                }
                            }
                        } else {
                            Column {
                                itemsInSp.forEachIndexed { idx, calc ->
                                    val favKey = "med_calc_${calc.id}"
                                    val isFav = favSnapshot.contains(favKey)
                                    if (idx > 0) {
                                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { state.activeCalculatorId = calc.id }
                                            .padding(vertical = 8.dp, horizontal = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = calc.name,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp * cardScale),
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            val subtitleText = calc.cardSubtitle.ifBlank { calc.description }
                                            if (subtitleText.isNotBlank()) {
                                                Text(
                                                    text = formatClinicalText(subtitleText, primaryColor, mutedColor, errorColor, tertiaryColor),
                                                    style = bodyStyle,
                                                    color = mutedColor,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { AppSettings.toggleFavorite(context, favKey) },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isFav) Icons.Filled.Star else Icons.Outlined.Star,
                                                contentDescription = "Избранное",
                                                tint = if (isFav) primaryColor else mutedColor.copy(alpha = 0.5f),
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
        }
    }
}

@Composable
private fun CalculatorCardsRow(
    items: List<MedicalCalculatorDef>,
    favSnapshot: Set<String>,
    cardScale: Float,
    onOpen: (MedicalCalculatorDef) -> Unit,
    onToggleFav: (MedicalCalculatorDef) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { calc ->
            val isFav = favSnapshot.contains("med_calc_${calc.id}")
            val primaryColor = MaterialTheme.colorScheme.primary
            val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 104.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onOpen(calc) }
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(primaryColor.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = calcIconFor(calc.iconKey, calc.categoryId),
                                contentDescription = null,
                                tint = primaryColor,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        IconButton(
                            onClick = { onToggleFav(calc) },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                imageVector = if (isFav) Icons.Filled.Star else Icons.Outlined.Star,
                                contentDescription = "Избранное",
                                tint = if (isFav) primaryColor else mutedColor.copy(alpha = 0.45f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = calc.displayShortName,
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.8.sp * cardScale, lineHeight = 16.5.sp * cardScale),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val sub = calc.cardSubtitle.ifBlank { calc.description }
                    if (sub.isNotBlank()) {
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.8.sp * cardScale, lineHeight = 14.sp * cardScale),
                            color = mutedColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        if (items.size == 1) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun CalculatorListRowCard(
    calc: MedicalCalculatorDef,
    isFav: Boolean,
    titleStyle: androidx.compose.ui.text.TextStyle,
    bodyStyle: androidx.compose.ui.text.TextStyle,
    cardScale: Float,
    groupPosition: ClinicalGroupPosition = ClinicalGroupPosition.SINGLE,
    onOpen: () -> Unit,
    onToggleFav: () -> Unit
) {
    ClinicalSheetSurface(
        groupPosition = groupPosition,
        onClick = onOpen
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(calc.name, style = titleStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    text = "${calc.specialty.substringBefore(",").trim()} • ${calc.resultUnit}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val sub = calc.cardSubtitle.ifBlank { calc.description }
                if (sub.isNotBlank()) {
                    Text(sub, style = bodyStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            IconButton(onClick = onToggleFav, modifier = Modifier.size(34.dp)) {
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

@Composable
private fun HubBackBar(title: String, onBack: () -> Unit, trailing: @Composable RowScope.() -> Unit = {}) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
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
    val snapshot = inputMap.toMap()
    val result = MedicalCalculatorsEngine.evaluateMedicalCalculator(calc.id, snapshot)
    val primaryColor = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant

    var showRef by remember(calc.id) { mutableStateOf(false) }

    val visibleInputs = remember(calc.inputs, snapshot) {
        calc.inputs.filter { inp ->
            inp.key != "tab_mode" &&
                (inp.visibleIf.isBlank() || MedicalCalculatorsEngine.evaluateVisibleIf(inp.visibleIf, snapshot))
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        HubBackBar(title = calc.displayShortName, onBack = onBack) {
            IconButton(onClick = { AppSettings.toggleFavorite(context, favKey) }) {
                Icon(
                    imageVector = if (isFav) Icons.Filled.Star else Icons.Outlined.Star,
                    contentDescription = "Избранное",
                    tint = if (isFav) primaryColor else mutedColor
                )
            }
            IconButton(onClick = onReset) {
                Icon(Icons.Default.Refresh, contentDescription = "Сброс", tint = mutedColor)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(12.dp)
        ) {
            if (calc.tabs.isNotEmpty()) {
                item(key = "tabs") {
                    val curTab = inputMap["tab_mode"].orEmpty().ifBlank { calc.defaultTab.ifBlank { calc.tabs.first().id } }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(calc.tabs, key = { it.id }) { tab ->
                            val sel = curTab == tab.id
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (sel) primaryColor else MaterialTheme.colorScheme.surface,
                                border = if (sel) null else BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.noRippleClickable { inputMap["tab_mode"] = tab.id }
                            ) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale),
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                    color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (calc.description.isNotBlank()) {
                item(key = "desc") {
                    Text(
                        text = calc.description,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.8.sp * cardScale, lineHeight = 17.5.sp * cardScale),
                        color = mutedColor
                    )
                }
            }

            item(key = "inputs") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Group consecutive number inputs into 2-column rows (matching SKF calculator style)
                        var idx = 0
                        while (idx < visibleInputs.size) {
                            val inp = visibleInputs[idx]
                            val next = visibleInputs.getOrNull(idx + 1)
                            if (inp.type == "number" && next != null && next.type == "number") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    NumberInputBox(inp, inputMap, cardScale, Modifier.weight(1f))
                                    NumberInputBox(next, inputMap, cardScale, Modifier.weight(1f))
                                }
                                idx += 2
                            } else {
                                val curVal = inputMap[inp.key].orEmpty()
                                when (inp.type) {
                                    "boolean" -> {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                Text(
                                                    text = inp.label,
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp * cardScale),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                if (inp.help.isNotBlank()) {
                                                    Text(inp.help, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp * cardScale), color = mutedColor)
                                                }
                                            }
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
                                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.2.sp * cardScale),
                                                fontWeight = FontWeight.SemiBold,
                                                color = mutedColor
                                            )
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                items(inp.enumValues) { opt ->
                                                    val sel = curVal == opt
                                                    Surface(
                                                        shape = RoundedCornerShape(10.dp),
                                                        color = if (sel) primaryColor else MaterialTheme.colorScheme.surfaceContainerLow,
                                                        border = if (sel) null else BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                                                        modifier = Modifier.noRippleClickable { inputMap[inp.key] = opt }
                                                    ) {
                                                        Text(
                                                            text = enumDisplayLabel(inp, opt),
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                                            color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    else -> {
                                        NumberInputBox(inp, inputMap, cardScale, Modifier.fillMaxWidth())
                                    }
                                }
                                idx += 1
                            }
                        }
                    }
                }
            }

            item(key = "result") {
                val resColor = if (result?.isWarning == true) errorColor else primaryColor
                ClinicalReadoutPanel(
                    accentColor = primaryColor,
                    isWarning = result?.isWarning == true,
                    headerLabel = "РЕЗУЛЬТАТ РАСЧЁТА",
                    statusBadge = when {
                        result == null -> "Ожидание"
                        result.isWarning -> "Внимание"
                        else -> "Готово"
                    }
                ) {
                    if (result == null) {
                        Text(
                            text = "Введите параметры выше для расчёта",
                            style = MaterialTheme.typography.bodyMedium,
                            color = mutedColor
                        )
                    } else {
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(result.primaryValue, fontSize = 30.sp * cardScale, fontWeight = FontWeight.ExtraBold, color = resColor)
                            Text(
                                text = result.unit,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = mutedColor,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                        if (result.details.isNotBlank()) {
                            Text(result.details, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp * cardScale), color = MaterialTheme.colorScheme.onSurface)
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
                                copyToClipboardAndMaybeBridge(context, calc.name, txt, "Результат скопирован")
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Share, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Скопировать результат", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (calc.interpretationLines.isNotEmpty()) {
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                        Text(
                            text = "Подробная интерпретация и пороги:",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp * cardScale),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        calc.interpretationLines.forEach { line ->
                            Text(
                                text = formatClinicalText("• $line", primaryColor, mutedColor, errorColor, tertiaryColor),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.6.sp * cardScale, lineHeight = 17.8.sp * cardScale),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (calc.sourceProtocol.isNotBlank() || calc.referenceGuide.isNotBlank()) {
                item(key = "ref") {
                    IosAccordionCard(
                        title = "Справка",
                        expanded = showRef,
                        onToggle = { showRef = !showRef },
                        animMode = animMode,
                        cardScale = cardScale,
                        footerNote = if (calc.sourceProtocol.isNotBlank()) "Источник: ${calc.sourceProtocol}" else ""
                    ) {
                        if (calc.referenceGuide.isNotBlank()) {
                            Text(
                                text = formatClinicalText(calc.referenceGuide, primaryColor, mutedColor, errorColor, tertiaryColor),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp * cardScale, lineHeight = 18.5.sp * cardScale),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NumberInputBox(
    inp: MedicalCalcInput,
    inputMap: MutableMap<String, String>,
    cardScale: Float,
    modifier: Modifier = Modifier
) {
    val unitSuffix = if (inp.unit.isNotBlank()) " (${inp.unit})" else ""
    IosLabeledDecimalInputField(
        label = "${inp.label}$unitSuffix",
        value = inputMap[inp.key].orEmpty(),
        onValueChange = { raw ->
            inputMap[inp.key] = raw.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' || ch == '-' }
        },
        cardScale = cardScale,
        modifier = modifier
    )
}
