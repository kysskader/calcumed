package by.med.vncalculator

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Biotech
import androidx.compose.material.icons.filled.Bloodtype
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Coronavirus
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Elderly
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MedicalInformation
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.SentimentDissatisfied
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmokingRooms
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.Vaccines
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WaterDrop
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
    val backStack = mutableStateListOf<String>()
    val expandedSpecialties = mutableStateMapOf<String, Boolean>()
    val calculatorInputs = mutableStateMapOf<String, MutableMap<String, String>>()

    fun openCalculator(id: String, fromRelated: Boolean = false) {
        if (fromRelated && activeCalculatorId != null && activeCalculatorId != id) {
            backStack.add(activeCalculatorId!!)
        } else if (!fromRelated) {
            backStack.clear()
        }
        activeCalculatorId = id
    }

    fun navigateBack() {
        if (backStack.isNotEmpty()) {
            activeCalculatorId = backStack.removeAt(backStack.lastIndex)
        } else {
            activeCalculatorId = null
        }
    }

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
        navigateBack()
    }

    fun clearToRoot() {
        backStack.clear()
        activeCalculatorId = null
        searchQuery = ""
        showFavoritesOnly = false
    }
}

internal fun calcIconFor(iconKey: String, categoryId: String): ImageVector = when (iconKey) {
    "ac_unit" -> Icons.Default.AcUnit
    "accessibility_new" -> Icons.Default.AccessibilityNew
    "air", "pulmonology" -> Icons.Default.Air
    "analytics", "monitoring" -> Icons.Default.Analytics
    "assignment" -> Icons.Default.Assignment
    "bedtime" -> Icons.Default.Bedtime
    "biotech" -> Icons.Default.Biotech
    "bloodtype" -> Icons.Default.Bloodtype
    "bolt" -> Icons.Default.Bolt
    "cardiology", "ecg_heart", "monitor_heart" -> Icons.Default.MonitorHeart
    "check_circle" -> Icons.Default.CheckCircle
    "checklist" -> Icons.Default.Checklist
    "child_care" -> Icons.Default.ChildCare
    "coronavirus" -> Icons.Default.Coronavirus
    "directions_walk" -> Icons.Default.DirectionsWalk
    "elderly" -> Icons.Default.Elderly
    "emergency" -> Icons.Default.Emergency
    "fact_check" -> Icons.Default.FactCheck
    "favorite" -> Icons.Default.Favorite
    "fitness_center" -> Icons.Default.FitnessCenter
    "healing" -> Icons.Default.Healing
    "local_fire_department" -> Icons.Default.LocalFireDepartment
    "medical_information" -> Icons.Default.MedicalInformation
    "medication" -> Icons.Default.Medication
    "monitor_weight" -> Icons.Default.MonitorWeight
    "neurology", "psychology" -> Icons.Default.Psychology
    "notifications_active" -> Icons.Default.NotificationsActive
    "science", "kidney" -> Icons.Default.Science
    "sentiment_dissatisfied" -> Icons.Default.SentimentDissatisfied
    "shield" -> Icons.Default.Shield
    "smoking_rooms" -> Icons.Default.SmokingRooms
    "speed" -> Icons.Default.Speed
    "straighten" -> Icons.Default.Straighten
    "timeline" -> Icons.Default.Timeline
    "trending_down" -> Icons.Default.TrendingDown
    "vaccines" -> Icons.Default.Vaccines
    "verified_user" -> Icons.Default.VerifiedUser
    "water_drop", "water_ec", "water_loss" -> Icons.Default.WaterDrop
    else -> when (categoryId) {
        "surgery" -> Icons.Default.MedicalServices
        "cardiology_angiology" -> Icons.Default.MonitorHeart
        "neurology_stroke" -> Icons.Default.Psychology
        "pulmonology" -> Icons.Default.Air
        "combustiology" -> Icons.Default.LocalFireDepartment
        "pediatrics" -> Icons.Default.ChildCare
        "oncology_hematology" -> Icons.Default.Biotech
        "nephrology_pharmacology" -> Icons.Default.WaterDrop
        "anesthesiology_perioperative" -> Icons.Default.Medication
        "gastro_hepatology" -> Icons.Default.MedicalInformation
        "endocrinology" -> Icons.Default.Science
        else -> Icons.Default.Analytics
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

private const val CALC_UI_PREFS = "med_calc_ui_prefs"
private const val KEY_RECENT_CALCS = "recent_calc_ids"
private const val MAX_RECENT_CALCS = 6
private const val HINT_KEY_HUB = "hint_seen_calc_hub"
private const val HINT_KEY_DETAIL = "hint_seen_calc_detail"
private const val HINT_KEY_INFUSOMAT = "hint_seen_calc_infusomat"

private fun loadRecentCalcIds(context: Context): List<String> {
    val raw = context.getSharedPreferences(CALC_UI_PREFS, Context.MODE_PRIVATE)
        .getString(KEY_RECENT_CALCS, "").orEmpty()
    if (raw.isBlank()) return emptyList()
    return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(MAX_RECENT_CALCS)
}

private fun saveRecentCalcId(context: Context, calcId: String): List<String> {
    val current = loadRecentCalcIds(context).toMutableList()
    current.remove(calcId)
    current.add(0, calcId)
    val trimmed = current.take(MAX_RECENT_CALCS)
    context.getSharedPreferences(CALC_UI_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_RECENT_CALCS, trimmed.joinToString(","))
        .apply()
    return trimmed
}

private fun isCalcHintSeen(context: Context, key: String): Boolean =
    context.getSharedPreferences(CALC_UI_PREFS, Context.MODE_PRIVATE).getBoolean(key, false)

private fun markCalcHintSeen(context: Context, key: String) {
    context.getSharedPreferences(CALC_UI_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(key, true)
        .apply()
}

@Composable
private fun CalcUiHintDialog(
    title: String,
    bullets: List<String>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                bullets.forEach { b ->
                    Text(
                        text = "• $b",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Понятно", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedicalCalculatorsHubScreen(
    state: MedicalCalculatorsUiState,
    @Suppress("UNUSED_PARAMETER") vteState: VteUiState,
    doseCalcState: DoseCalculatorUiState,
    sharedState: SharedIndicatorsState = remember { SharedIndicatorsState() },
    onReturnToFavorites: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val db = VnCalculatorEngine.medicalCalculatorsDb
    val cardScale = AppSettings.cardFontSize.cardTextScaleFactor
    val animMode = AppSettings.animationMode
    val compact = AppSettings.compactCards
    val viewMode = AppSettings.calcViewMode
    var showSharedSheet by remember { mutableStateOf(false) }
    var recentCalcIds by remember { mutableStateOf(loadRecentCalcIds(context)) }
    var showHubHint by remember { mutableStateOf(false) }

    val activeCalc = state.activeCalculatorId?.let { id -> db?.formulas?.firstOrNull { it.id == id } }
    LaunchedEffect(activeCalc?.id) {
        activeCalc?.id?.let { id ->
            recentCalcIds = saveRecentCalcId(context, id)
        }
    }
    LaunchedEffect(activeCalc == null) {
        if (activeCalc == null && !isCalcHintSeen(context, HINT_KEY_HUB)) {
            showHubHint = true
        }
    }
    if (showHubHint && activeCalc == null) {
        CalcUiHintDialog(
            title = "Подсказка: Калькуляторы",
            bullets = listOf(
                "«Недавно открытые» сверху позволяют быстро вернуться к последним расчётам.",
                "Переключайте вид «Список / Карточки» — выбор сохраняется автоматически.",
                "Звёздочка добавляет калькулятор в «Избранное» (фильтр рядом с переключателем).",
                "Если вы ввели рост, вес, возраст или анализы, баннер «Показатели пациента» подставит их в другие калькуляторы автоматически."
            ),
            onDismiss = {
                markCalcHintSeen(context, HINT_KEY_HUB)
                showHubHint = false
            }
        )
    }

    if (db == null) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            Text("База medical_calculators.json не найдена.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    if (showSharedSheet) {
        SharedIndicatorsBottomSheet(
            sharedState = sharedState,
            db = db,
            onClearAll = {
                sharedState.clearAll()
                doseCalcState.scrText = ""
                doseCalcState.heightText = ""
                doseCalcState.gfrManualText = ""
                doseCalcState.isGfrAutoFilled = false
            },
            onDismiss = { showSharedSheet = false }
        )
    }

    if (activeCalc != null) {
        MedicalCalculatorDetailScreen(
            calc = activeCalc,
            db = db,
            sharedState = sharedState,
            doseCalcState = doseCalcState,
            vteState = vteState,
            inputMap = state.getInputMap(activeCalc),
            onReset = { state.resetCalculator(activeCalc) },
            onBack = {
                if (state.backStack.isNotEmpty()) {
                    state.navigateBack()
                } else if (onReturnToFavorites != null) {
                    state.closeSubScreen()
                    onReturnToFavorites()
                } else {
                    state.navigateBack()
                }
            },
            onOpenCalculator = { state.openCalculator(it, fromRelated = true) },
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
        if (sharedState.entries.isNotEmpty()) {
            val oldestMs = sharedState.oldestUpdatedAtMs()
            val isStale = sharedState.isStale()
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isStale) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(
                    0.8.dp,
                    if (isStale) MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .clickable { showSharedSheet = true }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Показатели пациента: ${sharedState.entries.size}",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp * cardScale),
                            fontWeight = FontWeight.Bold,
                            color = if (isStale) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                        if (isStale && oldestMs != null) {
                            Text(
                                text = "Данные от ${SharedIndicatorsState.formatTimeHHMM(oldestMs)} — проверьте, тот же ли пациент",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp * cardScale),
                                color = MaterialTheme.colorScheme.error
                            )
                        } else {
                            Text(
                                text = "Подставляются автоматически • нажмите для просмотра",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp * cardScale),
                                color = mutedColor
                            )
                        }
                    }
                    TextButton(
                        onClick = {
                            sharedState.clearAll()
                            doseCalcState.scrText = ""
                            doseCalcState.heightText = ""
                            doseCalcState.gfrManualText = ""
                            doseCalcState.isGfrAutoFilled = false
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("Сбросить", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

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

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = { showHubHint = true },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                        contentDescription = "Справка по интерфейсу",
                        tint = mutedColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                val calcModes = CalcViewMode.entries
                ClinicalSegmentedTrack(
                    options = calcModes.map { it.title },
                    selectedIndex = calcModes.indexOf(viewMode).coerceAtLeast(0),
                    onSelect = { AppSettings.updateCalcViewMode(context, calcModes[it]) },
                    cardScale = cardScale,
                    modifier = Modifier.width(164.dp)
                )
            }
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
            val recentCalcs = remember(recentCalcIds, db.formulas) {
                recentCalcIds.mapNotNull { rid -> db.formulas.firstOrNull { it.id == rid } }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(0.dp),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 16.dp)
            ) {
                if (recentCalcs.isNotEmpty()) {
                    item(key = "recent_header") {
                        Text(
                            text = "Недавно открытые",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = primaryColor,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                    item(key = "recent_row") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            recentCalcs.forEach { rc ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                    border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.25f)),
                                    modifier = Modifier
                                        .width(188.dp)
                                        .clickable { state.activeCalculatorId = rc.id }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = calcIconFor(rc.iconKey, rc.categoryId),
                                            contentDescription = null,
                                            tint = primaryColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                            Text(
                                                text = rc.displayShortName,
                                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale),
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = rc.specialty,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp * cardScale),
                                                color = mutedColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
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
internal fun ProfileCalculatorsGrid(
    calculatorIds: List<String>,
    onOpenCalculator: (String) -> Unit,
    cardScale: Float,
    searchQuery: String = ""
) {
    val context = LocalContext.current
    val db = VnCalculatorEngine.medicalCalculatorsDb
    if (db == null) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("База калькуляторов не загружена.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    val favSnapshot = AppSettings.favoriteKeys.toSet()
    val q = searchQuery.trim().lowercase()
    val items = remember(calculatorIds, db.formulas, q) {
        val ordered = calculatorIds.mapNotNull { id -> db.formulas.firstOrNull { it.id == id } }
        if (q.isBlank()) ordered
        else ordered.filter {
            it.name.lowercase().contains(q) ||
                it.displayShortName.lowercase().contains(q) ||
                it.cardSubtitle.lowercase().contains(q)
        }
    }
    if (items.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                text = "Калькуляторы не найдены.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }
    val rows = remember(items) { items.chunked(2) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 16.dp)
    ) {
        itemsIndexed(rows, key = { idx, row -> "prof_row_${idx}_${row.first().id}" }) { _, rowItems ->
            CalculatorCardsRow(
                items = rowItems,
                favSnapshot = favSnapshot,
                cardScale = cardScale,
                onOpen = { onOpenCalculator(it.id) },
                onToggleFav = { AppSettings.toggleFavorite(context, "med_calc_${it.id}") }
            )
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SharedIndicatorsBottomSheet(
    sharedState: SharedIndicatorsState,
    db: MedicalCalculatorsDb,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Общий стол показателей (${sharedState.entries.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                TextButton(
                    onClick = {
                        onClearAll()
                        onDismiss()
                    }
                ) {
                    Text("Очистить (новый пациент)", color = MaterialTheme.colorScheme.error)
                }
            }
            Text(
                text = "Хранится только в оперативной памяти до закрытия приложения.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalDivider()
            val sortedEntries = sharedState.entries.values.sortedBy { it.key }
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(sortedEntries, key = { it.key }) { entry ->
                    val def = db.sharedIndicators[entry.key]
                    val group = def?.unitRef?.takeIf { it.isNotBlank() }?.let { db.unitGroups[it] }
                    val unitLabel = group?.findUnitByKey(entry.unitKey)?.label ?: def?.unit ?: entry.unitKey
                    val valDisplay = when (entry.key) {
                        "sex" -> if (entry.rawValue == "female") "Женский" else "Мужской"
                        else -> listOf(entry.rawValue, unitLabel).filter { it.isNotBlank() }.joinToString(" ")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(def?.label ?: entry.key, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "$valDisplay • ${entry.source.title} • ${SharedIndicatorsState.formatTimeHHMM(entry.updatedAtMs)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { sharedState.removeIndicator(entry.key) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Удалить", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

private val DOSE_DISCLAIMER_CALC_IDS = setOf(
    "infusomat_calculator",
    "ufh_dosing_and_titration",
    "anticoagulant_antidotes",
    "fluid_bolus_shock_dehydration",
    "potassium_deficit_kcl",
    "sodium_deficit_hyponatremia",
    "free_water_deficit",
    "fluid_icu_balance",
    "fluid_deficit_percent",
    "local_anesthetic_max_dose",
    "armitage_caudal_block"
)

private val WEIGHT_LINK_CALCS = setOf(
    "infusomat_calculator",
    "ufh_dosing_and_titration",
    "fluid_icu_balance",
    "fluid_phys_requirement",
    "fluid_bolus_shock_dehydration",
    "burn_shock_prognosis",
    "sodium_deficit_hyponatremia",
    "potassium_deficit_kcl",
    "vent_pbw_vt",
    "pediatric_cpr_emergency_calc"
)

@Composable
private fun MedicalCalculatorDetailScreen(
    calc: MedicalCalculatorDef,
    db: MedicalCalculatorsDb,
    sharedState: SharedIndicatorsState,
    doseCalcState: DoseCalculatorUiState,
    vteState: VteUiState,
    inputMap: MutableMap<String, String>,
    onReset: () -> Unit,
    onBack: () -> Unit,
    onOpenCalculator: (String) -> Unit,
    cardScale: Float,
    animMode: AnimationMode,
    context: Context
) {
    val favKey = "med_calc_${calc.id}"
    val isFav = AppSettings.isFavorite(favKey)

    // Pre-fill empty shared_key inputs from the session table on calculator open
    LaunchedEffect(calc.id) {
        calc.inputs.forEach { inp ->
            if (inp.sharedKey.isNotBlank() && inputMap[inp.key].isNullOrBlank()) {
                val group = inp.unitRef.takeIf { it.isNotBlank() }?.let { db.unitGroups[it] }
                val targetUnitKey = group?.findUnitByLabel(inp.unit)?.key
                sharedState.getDisplayValue(inp.sharedKey, targetUnitKey, db)?.let { v ->
                    if (inp.type == "enum") {
                        if (v in inp.enumValues) inputMap[inp.key] = v
                    } else {
                        inputMap[inp.key] = v
                    }
                }
            }
        }
        if (calc.id == "infusomat_calculator" && inputMap["dose_value"].isNullOrBlank()) {
            val pid = inputMap["drug_preset_id"].orEmpty()
            val preset = calc.drugPresets.firstOrNull { it.id == pid }
            if (preset != null && preset.defaultDose > 0) {
                inputMap["dose_value"] = SharedIndicatorsState.formatNumberCompact(preset.defaultDose, 3)
            }
        }
    }

    val snapshot = inputMap.toMap()
    val result = MedicalCalculatorsEngine.evaluateMedicalCalculator(calc.id, snapshot)
    LaunchedEffect(calc.id, result?.primaryValue) {
        val pv = result?.primaryValue?.trim().orEmpty()
        if (pv.isNotBlank()) {
            when (calc.id) {
                "sofa_score" -> pv.replace(',', '.').toDoubleOrNull()?.let {
                    sharedState.setIndicator("sofa_total", SharedIndicatorsState.formatNumberCompact(it, 0), "", IndicatorSource.CALCULATOR, db)
                }
                "nihss_adult" -> pv.replace(',', '.').toDoubleOrNull()?.let {
                    sharedState.setIndicator("nihss_total", SharedIndicatorsState.formatNumberCompact(it, 0), "", IndicatorSource.CALCULATOR, db)
                }
                "gcs_adult" -> pv.replace("T", "").replace(',', '.').toDoubleOrNull()?.let {
                    sharedState.setIndicator("gcs_total", SharedIndicatorsState.formatNumberCompact(it, 0), "", IndicatorSource.CALCULATOR, db)
                }
                "ckd_epi_mdrd" -> pv.replace(',', '.').toDoubleOrNull()?.let {
                    sharedState.setIndicator("egfr_ml_min", SharedIndicatorsState.formatNumberCompact(it, 1), "", IndicatorSource.CALCULATOR, db)
                }
            }
        }
    }
    val primaryColor = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant

    var showRef by remember(calc.id) { mutableStateOf(false) }
    var showLimitations by remember(calc.id) { mutableStateOf(false) }
    var formExpanded by remember(calc.id) { mutableStateOf(false) }
    var showDetailHint by remember(calc.id) { mutableStateOf(false) }
    val enumExpandedMap = remember(calc.id) { mutableStateMapOf<String, Boolean>() }
    val hintKey = if (calc.id == "infusomat_calculator") HINT_KEY_INFUSOMAT else HINT_KEY_DETAIL
    LaunchedEffect(calc.id) {
        if (!isCalcHintSeen(context, hintKey)) {
            showDetailHint = true
        }
    }
    if (showDetailHint) {
        val bullets = if (calc.id == "infusomat_calculator") {
            listOf(
                "Выбор препарата автоматически подставляет форму выпуска, объём и стартовую дозу.",
                "Ниже препарата выберите форму выпуска из списка и быстрый объём шприца («Без разв.», 20, 50, 100 мл).",
                "Доза (или скорость) и единица дозирования вводятся в одной строке.",
                "Переключатель «Направление расчета» включает обратный пересчёт «Скорость → доза»."
            )
        } else {
            listOf(
                "Тап по единице измерения (например, «мкмоль/л ⇄») быстро переключает единицы, а долгое нажатие открывает полный список.",
                "Общие показатели пациента (вес, рост, возраст, креатинин и др.) подставляются автоматически.",
                "Тактика и интерпретация находятся прямо в карточке результата.",
                "Пояснения к полям, градации значений и источник собраны в разделе «Справка и источник»."
            )
        }
        CalcUiHintDialog(
            title = if (calc.id == "infusomat_calculator") "Подсказка: Инфузомат" else "Подсказка: Калькулятор",
            bullets = bullets,
            onDismiss = {
                markCalcHintSeen(context, hintKey)
                showDetailHint = false
            }
        )
    }

    val writeShared: (MedicalCalcInput, String) -> Unit = { inp, newVal ->
        if (inp.sharedKey.isNotBlank()) {
            val group = inp.unitRef.takeIf { it.isNotBlank() }?.let { db.unitGroups[it] }
            val unitKey = group?.findUnitByLabel(inp.unit)?.key ?: inp.unit
            sharedState.setIndicator(inp.sharedKey, newVal, unitKey, IndicatorSource.MANUAL, db)
            sharedState.syncToDoseCalc(doseCalcState, db)
        }
    }

    val visibleInputs = remember(calc.inputs, snapshot) {
        calc.inputs.filter { inp ->
            inp.key != "tab_mode" &&
                (inp.visibleIf.isBlank() || MedicalCalculatorsEngine.evaluateVisibleIf(inp.visibleIf, snapshot))
        }
    }

    val activePreset = if (calc.drugPresets.isNotEmpty()) {
        val pid = inputMap["drug_preset_id"].orEmpty()
        calc.drugPresets.firstOrNull { it.id == pid }
    } else null
    val relatedDefs = remember(calc.relatedCalculators, db.formulas) {
        calc.relatedCalculators.mapNotNull { rid -> db.formulas.firstOrNull { it.id == rid } }
    }

    val fieldHints = remember(calc.inputs) {
        calc.inputs.filter { it.help.isNotBlank() }
    }
    val doseUnitInput = remember(calc.inputs) {
        when (calc.id) {
            "infusomat_calculator" -> calc.inputs.firstOrNull { it.key == "dose_unit" }
            "ufh_dosing_and_titration" -> calc.inputs.firstOrNull { it.key == "current_rate_unit" }
            else -> null
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        HubBackBar(title = calc.displayShortName, onBack = onBack) {
            IconButton(onClick = { showDetailHint = true }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                    contentDescription = "Справка по экрану",
                    tint = mutedColor
                )
            }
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

            val purposeText = calc.whenToUse.ifBlank { calc.description }
            if (purposeText.isNotBlank()) {
                item(key = "desc") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "Для чего калькулятор",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.2.sp * cardScale),
                                fontWeight = FontWeight.Bold,
                                color = primaryColor
                            )
                            Text(
                                text = purposeText,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.6.sp * cardScale, lineHeight = 17.5.sp * cardScale),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (calc.id in WEIGHT_LINK_CALCS) {
                item(key = "weight_link") {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(0.6.dp, primaryColor.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenCalculator("body_weight_and_anthropometry") }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Рассчитать идеальный / скорректированный вес (ИМТ / IBW)",
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.8.sp * cardScale),
                                fontWeight = FontWeight.SemiBold,
                                color = primaryColor,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "→",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = primaryColor
                            )
                        }
                    }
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
                        var idx = 0
                        while (idx < visibleInputs.size) {
                            val inp = visibleInputs[idx]
                            val unitPairKey = doseUnitInput?.key
                            if (unitPairKey != null && inp.key == unitPairKey) {
                                idx += 1
                                continue
                            }
                            val nextRaw = visibleInputs.getOrNull(idx + 1)
                            val next = if (unitPairKey != null && nextRaw?.key == unitPairKey) {
                                visibleInputs.getOrNull(idx + 2)
                            } else nextRaw
                            val isInfDoseRow = unitPairKey != null && (
                                (calc.id == "infusomat_calculator" && (inp.key == "dose_value" || inp.key == "rate_ml_h_input")) ||
                                    (calc.id == "ufh_dosing_and_titration" && inp.key == "current_rate_value")
                                )
                            val nextIsInfDose = unitPairKey != null && (
                                (calc.id == "infusomat_calculator" && (next?.key == "dose_value" || next?.key == "rate_ml_h_input")) ||
                                    (calc.id == "ufh_dosing_and_titration" && next?.key == "current_rate_value")
                                )
                            val canPair = !isInfDoseRow && !nextIsInfDose &&
                                inp.type == "number" &&
                                next != null && next.type == "number" &&
                                inp.label.length <= 28 && next.label.length <= 28
                            if (isInfDoseRow && doseUnitInput != null) {
                                val unitCurVal = inputMap[doseUnitInput.key].orEmpty()
                                val isUnitExp = enumExpandedMap[doseUnitInput.key] == true
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    NumberInputBox(inp, db, inputMap, cardScale, { writeShared(inp, it) }, Modifier.weight(1.1f))
                                    Column(modifier = Modifier.weight(0.9f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "Единица",
                                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.8.sp * cardScale),
                                            fontWeight = FontWeight.SemiBold,
                                            color = mutedColor,
                                            maxLines = 1
                                        )
                                        IosInlineDropdownSelector(
                                            items = doseUnitInput.enumValues,
                                            selectedItem = doseUnitInput.enumValues.firstOrNull { it == unitCurVal } ?: doseUnitInput.enumValues.firstOrNull(),
                                            itemLabel = { enumDisplayLabel(doseUnitInput, it) },
                                            onSelect = { opt ->
                                                inputMap[doseUnitInput.key] = opt
                                                writeShared(doseUnitInput, opt)
                                            },
                                            expanded = isUnitExp,
                                            onExpandedChange = { enumExpandedMap[doseUnitInput.key] = it },
                                            nested = true,
                                            animMode = animMode,
                                            cardScale = cardScale,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                                idx += 1
                            } else if (canPair && next != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    NumberInputBox(inp, db, inputMap, cardScale, { writeShared(inp, it) }, Modifier.weight(1f))
                                    NumberInputBox(next, db, inputMap, cardScale, { writeShared(next, it) }, Modifier.weight(1f))
                                }
                                idx = if (unitPairKey != null && nextRaw?.key == unitPairKey) idx + 3 else idx + 2
                            } else {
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
                                                onCheckedChange = {
                                                    val v = if (it) "true" else "false"
                                                    inputMap[inp.key] = v
                                                    writeShared(inp, v)
                                                }
                                            )
                                        }
                                    }
                                    "enum" -> {
                                        val applyEnum: (String) -> Unit = { opt ->
                                            inputMap[inp.key] = opt
                                            writeShared(inp, opt)
                                            if (calc.id == "infusomat_calculator" && inp.key == "drug_preset_id" && opt != "custom") {
                                                calc.drugPresets.firstOrNull { it.id == opt }?.let { preset ->
                                                    if (preset.defaultPct > 0 && preset.defaultAmpMl > 0) {
                                                        inputMap["prep_mode"] = "from_percent"
                                                        inputMap["stock_conc_pct"] = SharedIndicatorsState.formatNumberCompact(preset.defaultPct, 3)
                                                        inputMap["ampoule_volume_ml"] = SharedIndicatorsState.formatNumberCompact(preset.defaultAmpMl, 1)
                                                    } else {
                                                        inputMap["prep_mode"] = "from_amount"
                                                    }
                                                    inputMap["drug_amount"] = SharedIndicatorsState.formatNumberCompact(preset.defaultAmount, 2)
                                                    inputMap["final_volume_ml"] = SharedIndicatorsState.formatNumberCompact(preset.defaultVolMl, 1)
                                                    inputMap["dose_unit"] = preset.doseUnit
                                                    if (preset.defaultDose > 0) {
                                                        inputMap["dose_value"] = SharedIndicatorsState.formatNumberCompact(preset.defaultDose, 3)
                                                    }
                                                }
                                            }
                                        }
                                        val labels = inp.enumValues.map { enumDisplayLabel(inp, it) }
                                        val isShortBinary = inp.enumValues.size == 2 && labels.all { it.length <= 12 }
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = inp.label,
                                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.2.sp * cardScale),
                                                fontWeight = FontWeight.SemiBold,
                                                color = mutedColor
                                            )
                                            if (isShortBinary) {
                                                ClinicalSegmentedTrack(
                                                    options = labels,
                                                    selectedIndex = inp.enumValues.indexOf(curVal).coerceAtLeast(0),
                                                    onSelect = { applyEnum(inp.enumValues[it]) },
                                                    cardScale = cardScale,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            } else {
                                                val isExp = enumExpandedMap[inp.key] == true
                                                IosInlineDropdownSelector(
                                                    items = inp.enumValues,
                                                    selectedItem = inp.enumValues.firstOrNull { it == curVal } ?: inp.enumValues.firstOrNull(),
                                                    itemLabel = { enumDisplayLabel(inp, it) },
                                                    onSelect = { applyEnum(it) },
                                                    expanded = isExp,
                                                    onExpandedChange = { enumExpandedMap[inp.key] = it },
                                                    nested = true,
                                                    animMode = animMode,
                                                    cardScale = cardScale,
                                                    searchable = inp.enumValues.size >= 10
                                                )
                                            }
                                            if (calc.id == "infusomat_calculator" && inp.key == "drug_preset_id" && activePreset != null) {
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                                                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                                                ) {
                                                    Column(modifier = Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        if (activePreset.quickDilutions.isNotEmpty()) {
                                                            val curDil = activePreset.quickDilutions.firstOrNull { dil ->
                                                                if (dil.pct > 0 && dil.ampMl > 0 && inputMap["prep_mode"] == "from_percent") {
                                                                    inputMap["stock_conc_pct"]?.replace(',', '.')?.toDoubleOrNull() == dil.pct &&
                                                                        inputMap["ampoule_volume_ml"]?.replace(',', '.')?.toDoubleOrNull() == dil.ampMl
                                                                } else {
                                                                    inputMap["drug_amount"]?.replace(',', '.')?.toDoubleOrNull() == dil.amount
                                                                }
                                                            } ?: activePreset.quickDilutions.first()
                                                            Text(
                                                                text = "Форма выпуска",
                                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.2.sp * cardScale),
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = primaryColor
                                                            )
                                                            val infInstrUrl = remember(activePreset.id, activePreset.name) {
                                                                getDrugInstructionUrl(context, activePreset.id, activePreset.name)
                                                            }
                                                            if (infInstrUrl != null) {
                                                                TextButton(
                                                                    onClick = { openDrugInstructionUrl(context, infInstrUrl) },
                                                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                                                ) {
                                                                    Text("Инструкция ↗", fontSize = 11.2.sp * cardScale)
                                                                }
                                                            }
                                                            IosInlineDropdownSelector(
                                                                items = activePreset.quickDilutions,
                                                                selectedItem = curDil,
                                                                itemLabel = { it.label },
                                                                onSelect = { dil ->
                                                                    if (dil.pct > 0 && dil.ampMl > 0) {
                                                                        inputMap["prep_mode"] = "from_percent"
                                                                        inputMap["stock_conc_pct"] = SharedIndicatorsState.formatNumberCompact(dil.pct, 3)
                                                                        inputMap["ampoule_volume_ml"] = SharedIndicatorsState.formatNumberCompact(dil.ampMl, 1)
                                                                    } else {
                                                                        inputMap["prep_mode"] = "from_amount"
                                                                    }
                                                                    inputMap["drug_amount"] = SharedIndicatorsState.formatNumberCompact(dil.amount, 2)
                                                                    val curVol = inputMap["final_volume_ml"]?.replace(',', '.')?.toDoubleOrNull()
                                                                    if (curVol == null || curVol <= 0) {
                                                                        inputMap["final_volume_ml"] = SharedIndicatorsState.formatNumberCompact(dil.volMl, 1)
                                                                    }
                                                                },
                                                                expanded = formExpanded,
                                                                onExpandedChange = { formExpanded = it },
                                                                nested = true,
                                                                animMode = animMode,
                                                                cardScale = cardScale,
                                                                itemKey = { it.label }
                                                            )
                                                        }
                                                        val curVolNum = inputMap["final_volume_ml"]?.replace(',', '.')?.toDoubleOrNull()
                                                        val ampVolNum = inputMap["ampoule_volume_ml"]?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
                                                        val volChips = listOf(
                                                            "Без разв." to (if (ampVolNum > 0) ampVolNum else 50.0),
                                                            "20 мл" to 20.0,
                                                            "50 мл" to 50.0,
                                                            "100 мл" to 100.0
                                                        )
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            volChips.forEach { (label, vMl) ->
                                                                val isSelVol = curVolNum != null && kotlin.math.abs(curVolNum - vMl) < 0.01 &&
                                                                    (label != "Без разв." || ampVolNum > 0)
                                                                Surface(
                                                                    shape = RoundedCornerShape(9.dp),
                                                                    color = if (isSelVol) primaryColor else MaterialTheme.colorScheme.surface,
                                                                    border = if (isSelVol) null else BorderStroke(0.5.dp, primaryColor.copy(alpha = 0.45f)),
                                                                    modifier = Modifier.noRippleClickable {
                                                                        inputMap["final_volume_ml"] = SharedIndicatorsState.formatNumberCompact(vMl, 1)
                                                                    }
                                                                ) {
                                                                    Text(
                                                                        text = label,
                                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                                                                        fontWeight = if (isSelVol) FontWeight.Bold else FontWeight.Medium,
                                                                        color = if (isSelVol) MaterialTheme.colorScheme.onPrimary else primaryColor,
                                                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                        if (activePreset.rangeText.isNotBlank()) {
                                                            Text("Диапазон: ${activePreset.rangeText}", style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.3.sp * cardScale), color = MaterialTheme.colorScheme.onSurface)
                                                        }
                                                        if (activePreset.diluent.isNotBlank()) {
                                                            Text("Растворитель: ${activePreset.diluent}", style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp * cardScale), color = mutedColor)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    else -> {
                                        NumberInputBox(inp, db, inputMap, cardScale, { writeShared(inp, it) }, Modifier.fillMaxWidth())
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
                        if (result.interpretation.isNotBlank()) {
                            Text(
                                text = result.interpretation,
                                style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp * cardScale, lineHeight = 19.sp * cardScale),
                                fontWeight = FontWeight.Bold,
                                color = resColor
                            )
                        }
                        if (result.details.isNotBlank()) {
                            val detailsTitle = if (calc.id == "body_weight_and_anthropometry") {
                                "Антропометрические и респираторные параметры"
                            } else {
                                "Рекомендации"
                            }
                            val detailLines = result.details
                                .lines()
                                .map { it.trim() }
                                .filter { it.isNotEmpty() }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = resColor.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, resColor.copy(alpha = 0.30f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = detailsTitle,
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp * cardScale),
                                        fontWeight = FontWeight.Bold,
                                        color = resColor
                                    )
                                    detailLines.forEach { line ->
                                        val cleanLine = line.removePrefix("•").trim()
                                        val colonIdx = cleanLine.indexOf(':')
                                        val isLabeled = colonIdx in 2..36 && !cleanLine.substring(0, colonIdx).contains("http")
                                        val styledLine = if (isLabeled) {
                                            androidx.compose.ui.text.buildAnnotatedString {
                                                pushStyle(
                                                    androidx.compose.ui.text.SpanStyle(
                                                        fontWeight = FontWeight.Bold,
                                                        color = resColor
                                                    )
                                                )
                                                append(cleanLine.substring(0, colonIdx + 1))
                                                pop()
                                                append(" ")
                                                append(
                                                    formatClinicalText(
                                                        cleanLine.substring(colonIdx + 1).trim(),
                                                        primaryColor,
                                                        mutedColor,
                                                        errorColor,
                                                        tertiaryColor
                                                    )
                                                )
                                            }
                                        } else {
                                            formatClinicalText(cleanLine, primaryColor, mutedColor, errorColor, tertiaryColor)
                                        }
                                        Text(
                                            text = styledLine,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontSize = 14.5.sp * cardScale,
                                                lineHeight = 21.5.sp * cardScale
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                        if (calc.clinicalPearls.isNotBlank()) {
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Внимание / справка",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.6.sp * cardScale),
                                    fontWeight = FontWeight.Bold,
                                    color = primaryColor
                                )
                                Text(
                                    text = formatClinicalText(calc.clinicalPearls, primaryColor, mutedColor, errorColor, tertiaryColor),
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.3.sp * cardScale, lineHeight = 17.5.sp * cardScale),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val txt = "${calc.name}: ${result.primaryValue} ${result.unit}" +
                                    (if (result.interpretation.isNotBlank()) "\n${result.interpretation}" else "") +
                                    (if (result.details.isNotBlank()) "\n${result.details}" else "")
                                copyToClipboardAndMaybeBridge(context, calc.name, txt, "Результат скопирован")
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Share, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Скопировать результат", fontWeight = FontWeight.SemiBold)
                        }
                        if (calc.id in DOSE_DISCLAIMER_CALC_IDS) {
                            Text(
                                text = DOSE_DOCTOR_DISCLAIMER,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp * cardScale),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (calc.limitations.isNotBlank()) {
                item(key = "limitations") {
                    IosAccordionCard(
                        title = "Ограничения и нюансы",
                        expanded = showLimitations,
                        onToggle = { showLimitations = !showLimitations },
                        animMode = animMode,
                        cardScale = cardScale
                    ) {
                        Text(
                            text = formatClinicalText(calc.limitations, primaryColor, mutedColor, errorColor, tertiaryColor),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.8.sp * cardScale, lineHeight = 18.sp * cardScale),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (calc.sourceProtocol.isNotBlank() || calc.referenceGuide.isNotBlank() || calc.interpretationLines.isNotEmpty() || calc.formulaText.isNotBlank() || fieldHints.isNotEmpty()) {
                item(key = "ref") {
                    IosAccordionCard(
                        title = "Справка и источник",
                        expanded = showRef,
                        onToggle = { showRef = !showRef },
                        animMode = animMode,
                        cardScale = cardScale,
                        footerNote = if (calc.sourceProtocol.isNotBlank()) "Источник: ${calc.sourceProtocol}" else ""
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (fieldHints.isNotEmpty()) {
                                Text(
                                    text = "Пояснения к полям",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.8.sp * cardScale),
                                    fontWeight = FontWeight.Bold,
                                    color = primaryColor
                                )
                                fieldHints.forEach { fh ->
                                    Text(
                                        text = formatClinicalText("• ${fh.label}: ${fh.help}", primaryColor, mutedColor, errorColor, tertiaryColor),
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.4.sp * cardScale, lineHeight = 17.5.sp * cardScale),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (calc.interpretationLines.isNotEmpty() || calc.formulaText.isNotBlank() || calc.referenceGuide.isNotBlank()) {
                                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                                }
                            }
                            if (calc.interpretationLines.isNotEmpty()) {
                                Text(
                                    text = "Градация и расшифровка значений",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.8.sp * cardScale),
                                    fontWeight = FontWeight.Bold,
                                    color = primaryColor
                                )
                                calc.interpretationLines.forEach { line ->
                                    Text(
                                        text = formatClinicalText("• $line", primaryColor, mutedColor, errorColor, tertiaryColor),
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.6.sp * cardScale, lineHeight = 17.8.sp * cardScale),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            if (calc.formulaText.isNotBlank()) {
                                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                                Text(
                                    text = "Методика / начисление баллов",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.8.sp * cardScale),
                                    fontWeight = FontWeight.Bold,
                                    color = primaryColor
                                )
                                Text(
                                    text = formatClinicalText(calc.formulaText, primaryColor, mutedColor, errorColor, tertiaryColor),
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp * cardScale, lineHeight = 17.8.sp * cardScale),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (calc.referenceGuide.isNotBlank()) {
                                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                                Text(
                                    text = "Справочная информация",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.8.sp * cardScale),
                                    fontWeight = FontWeight.Bold,
                                    color = primaryColor
                                )
                                Text(
                                    text = formatClinicalText(calc.referenceGuide, primaryColor, mutedColor, errorColor, tertiaryColor),
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.6.sp * cardScale, lineHeight = 18.sp * cardScale),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            if (relatedDefs.isNotEmpty()) {
                item(key = "related") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Связанные калькуляторы",
                                style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.5.sp * cardScale),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            relatedDefs.forEachIndexed { rIdx, rel ->
                                if (rIdx > 0) {
                                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenCalculator(rel.id) }
                                        .padding(vertical = 7.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = rel.displayShortName,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp * cardScale),
                                        fontWeight = FontWeight.Medium,
                                        color = primaryColor,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    Text("→", color = primaryColor, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NumberInputBox(
    inp: MedicalCalcInput,
    db: MedicalCalculatorsDb,
    inputMap: MutableMap<String, String>,
    cardScale: Float,
    onSharedValueChanged: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val unitGroup = inp.unitRef.takeIf { it.isNotBlank() }?.let { db.unitGroups[it] }
    val hasUnitSwitcher = unitGroup != null && unitGroup.units.size >= 2
    val nativeUnit = remember(inp.key, unitGroup) { unitGroup?.findUnitByLabel(inp.unit) }
    var activeUnitKey by remember(inp.key) { mutableStateOf(nativeUnit?.key.orEmpty()) }
    var showUnitPickerDialog by remember { mutableStateOf(false) }
    val activeUnit = unitGroup?.findUnitByKey(activeUnitKey) ?: nativeUnit

    if (showUnitPickerDialog && unitGroup != null && activeUnit != null) {
        AlertDialog(
            onDismissRequest = { showUnitPickerDialog = false },
            title = { Text("Единицы измерения: ${unitGroup.name}", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    unitGroup.units.forEachIndexed { i, opt ->
                        if (i > 0) HorizontalDivider(thickness = 0.5.dp)
                        val selected = opt.key == activeUnit.key
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    activeUnitKey = opt.key
                                    showUnitPickerDialog = false
                                }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = opt.label,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            if (selected) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showUnitPickerDialog = false }) { Text("Закрыть") }
            }
        )
    }

    val nativeValStr = inputMap[inp.key].orEmpty()
    val displayValue = remember(nativeValStr, activeUnitKey, nativeUnit?.key) {
        if (!hasUnitSwitcher || unitGroup == null || nativeUnit == null || activeUnit == null || activeUnit.key == nativeUnit.key) {
            nativeValStr
        } else {
            val num = nativeValStr.replace(',', '.').toDoubleOrNull()
            if (num == null) nativeValStr
            else SharedIndicatorsState.formatNumberCompact(
                unitGroup.convert(num, nativeUnit.key, activeUnit.key),
                activeUnit.precision
            )
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val labelText = if (hasUnitSwitcher) inp.label else {
            if (inp.unit.isNotBlank()) "${inp.label} (${inp.unit})" else inp.label
        }
        IosLabeledDecimalInputField(
            label = labelText,
            value = displayValue,
            onValueChange = { raw ->
                val cleaned = raw.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' || ch == '-' }
                val storedNative = if (!hasUnitSwitcher || unitGroup == null || nativeUnit == null || activeUnit == null || activeUnit.key == nativeUnit.key) {
                    cleaned
                } else {
                    val num = cleaned.replace(',', '.').toDoubleOrNull()
                    if (num == null) cleaned
                    else SharedIndicatorsState.formatNumberCompact(
                        unitGroup.convert(num, activeUnit.key, nativeUnit.key),
                        nativeUnit.precision.coerceAtLeast(2)
                    )
                }
                inputMap[inp.key] = storedNative
                onSharedValueChanged(storedNative)
            },
            cardScale = cardScale,
            modifier = Modifier.fillMaxWidth()
        )
        if (hasUnitSwitcher && unitGroup != null && activeUnit != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .combinedClickable(
                        onClick = {
                            val curIdx = unitGroup.units.indexOfFirst { it.key == activeUnit.key }.coerceAtLeast(0)
                            activeUnitKey = unitGroup.units[(curIdx + 1) % unitGroup.units.size].key
                        },
                        onLongClick = { showUnitPickerDialog = true }
                    )
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${activeUnit.label} ⇄",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
