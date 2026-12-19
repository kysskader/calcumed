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
    var showFavoritesOnly by mutableStateOf(false)
    var activeCalculatorId by mutableStateOf<String?>(null)
    var showVteScales by mutableStateOf(false)
    val expandedSpecialties = mutableStateMapOf<String, Boolean>()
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

    fun hasSubScreenOpen(): Boolean = activeCalculatorId != null || showVteScales

    fun closeSubScreen() {
        activeCalculatorId = null
        showVteScales = false
    }
}

private data class VteScaleQuickItem(
    val scale: VteScaleType,
    val title: String,
    val subtitle: String,
    val keywords: String
)

private val vteScaleItems = listOf(
    VteScaleQuickItem(
        VteScaleType.CAPRINI,
        "Шкала Caprini (39 факторов риска)",
        "Оценка индивидуального риска ВТЭО у хирургических и стационарных пациентов",
        "caprini каприни втэо тромбоз риск операция"
    ),
    VteScaleQuickItem(
        VteScaleType.WELLS_DVT,
        "Шкала Wells для ТГВ",
        "Клиническая вероятность тромбоза глубоких вен (Постановление № 17, Прил. 3)",
        "wells веллс тгв глубоких вен тромбоз"
    ),
    VteScaleQuickItem(
        VteScaleType.WELLS_PE,
        "Шкала Wells для ТЭЛА",
        "Клиническая вероятность тромбоэмболии лёгочной артерии",
        "wells веллс тэла легочной артерии"
    ),
    VteScaleQuickItem(
        VteScaleType.HAS_BLED,
        "Шкала HAS-BLED",
        "Оценка риска больших кровотечений при антикоагулянтной терапии",
        "has-bled hasbled хасблед кровотечение риск"
    )
)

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

    if (state.showVteScales) {
        Column(modifier = Modifier.fillMaxSize()) {
            HubBackBar(title = "Шкалы ВТЭО и риски", onBack = { state.showVteScales = false })
            VteAnticoagulantsTab(
                subMode = VteSubMode.SCALES,
                vteState = vteState,
                doseCalcState = doseCalcState,
                onOpenHasBled = { vteState.selectedScale = VteScaleType.HAS_BLED }
            )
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
    val titleStyle = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp * cardScale, lineHeight = 19.5.sp * cardScale)
    val bodyStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp * cardScale, lineHeight = 17.sp * cardScale)

    Column(
        modifier = Modifier.fillMaxSize().padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            ModuleSearchBar(
                value = state.searchQuery,
                onValueChange = { state.searchQuery = it },
                placeholder = "Поиск: CKD-EPI, MELD, Паркланд, QTc, Caprini, Wells..."
            )
        }

        // Compact Favorites toggle chip
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (state.showFavoritesOnly) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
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
                        tint = if (state.showFavoritesOnly) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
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
        }

        if (hasSearch || state.showFavoritesOnly) {
            val matchedVte = remember(q, state.showFavoritesOnly) {
                if (state.showFavoritesOnly) emptyList() else vteScaleItems.filter {
                    it.title.lowercase().contains(q) || it.subtitle.lowercase().contains(q) || it.keywords.contains(q)
                }
            }
            val filteredFormulas = remember(db.formulas, q, state.showFavoritesOnly, favSnapshot) {
                db.formulas.filter { f ->
                    val favOk = !state.showFavoritesOnly || favSnapshot.contains("med_calc_${f.id}")
                    val qOk = if (q.isBlank()) true else {
                        f.name.lowercase().contains(q) ||
                            f.specialty.lowercase().contains(q) ||
                            f.description.lowercase().contains(q) ||
                            f.sourceProtocol.lowercase().contains(q)
                    }
                    favOk && qOk
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 16.dp)
            ) {
                items(matchedVte, key = { "vte_${it.scale.name}" }) { item ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        shadowElevation = 2.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                vteState.selectedScale = item.scale
                                state.showVteScales = true
                            }
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(item.title, style = titleStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text("Шкалы ВТЭО и риски", style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale), color = mutedColor)
                            Text(item.subtitle, style = bodyStyle, color = mutedColor)
                        }
                    }
                }
                items(filteredFormulas, key = { "flat_${it.id}" }) { calc ->
                    CalculatorListRowCard(
                        calc = calc,
                        isFav = favSnapshot.contains("med_calc_${calc.id}"),
                        titleStyle = titleStyle,
                        bodyStyle = bodyStyle,
                        cardScale = cardScale,
                        onOpen = { state.activeCalculatorId = calc.id },
                        onToggleFav = { AppSettings.toggleFavorite(context, "med_calc_${calc.id}") }
                    )
                }
                if (matchedVte.isEmpty() && filteredFormulas.isEmpty()) {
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
                verticalArrangement = Arrangement.spacedBy(if (compact) 9.dp else 11.dp),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 16.dp)
            ) {
                // First accordion group: Шкалы ВТЭО и риски кровотечений (4)
                item(key = "sp_vte_scales") {
                    val expanded = state.expandedSpecialties["vte_scales_group"] == true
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
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(if (compact) 11.dp else 13.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .noRippleClickable { state.expandedSpecialties["vte_scales_group"] = !expanded },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Шкалы ВТЭО и риски кровотечений",
                                    style = titleStyle,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Text(
                                    text = "${vteScaleItems.size}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale),
                                    fontWeight = FontWeight.Bold,
                                    color = primaryColor,
                                    modifier = Modifier.padding(end = 6.dp)
                                )
                                Icon(
                                    imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = mutedColor
                                )
                            }

                            val vteBody: @Composable () -> Unit = {
                                Column {
                                    vteScaleItems.forEach { item ->
                                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    vteState.selectedScale = item.scale
                                                    state.showVteScales = true
                                                }
                                                .padding(vertical = 9.dp, horizontal = 2.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp * cardScale),
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = item.subtitle,
                                                style = bodyStyle,
                                                color = mutedColor
                                            )
                                        }
                                    }
                                }
                            }

                            if (animMode == AnimationMode.OFF) {
                                if (expanded) vteBody()
                            } else {
                                AnimatedVisibility(
                                    visible = expanded,
                                    enter = expandVertically(tween(animMode.durationMs, easing = FastOutSlowInEasing)) + fadeIn(tween(animMode.durationMs)),
                                    exit = shrinkVertically(tween((animMode.durationMs * 0.85f).toInt(), easing = FastOutSlowInEasing)) + fadeOut(tween((animMode.durationMs * 0.85f).toInt()))
                                ) { vteBody() }
                            }
                        }
                    }
                }

                // 10 specialty accordion groups
                items(grouped, key = { "sp_${it.first.id}" }) { (sp, itemsInSp) ->
                    val expanded = state.expandedSpecialties[sp.id] == true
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
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(if (compact) 11.dp else 13.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .noRippleClickable { state.expandedSpecialties[sp.id] = !expanded },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = sp.name,
                                    style = titleStyle,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Text(
                                    text = "${itemsInSp.size}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale),
                                    fontWeight = FontWeight.Bold,
                                    color = primaryColor,
                                    modifier = Modifier.padding(end = 6.dp)
                                )
                                Icon(
                                    imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = mutedColor
                                )
                            }

                            val listBody: @Composable () -> Unit = {
                                Column {
                                    itemsInSp.forEach { calc ->
                                        val favKey = "med_calc_${calc.id}"
                                        val isFav = favSnapshot.contains(favKey)
                                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { state.activeCalculatorId = calc.id }
                                                .padding(vertical = 9.dp, horizontal = 2.dp),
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
                                                if (calc.description.isNotBlank()) {
                                                    Text(
                                                        text = formatClinicalText(calc.description, primaryColor, mutedColor, errorColor, tertiaryColor),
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

                            if (animMode == AnimationMode.OFF) {
                                if (expanded) listBody()
                            } else {
                                AnimatedVisibility(
                                    visible = expanded,
                                    enter = expandVertically(tween(animMode.durationMs, easing = FastOutSlowInEasing)) + fadeIn(tween(animMode.durationMs)),
                                    exit = shrinkVertically(tween((animMode.durationMs * 0.85f).toInt(), easing = FastOutSlowInEasing)) + fadeOut(tween((animMode.durationMs * 0.85f).toInt()))
                                ) { listBody() }
                            }
                        }
                    }
                }
            }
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
    onOpen: () -> Unit,
    onToggleFav: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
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
                if (calc.description.isNotBlank()) {
                    Text(calc.description, style = bodyStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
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
    val result = MedicalCalculatorsEngine.evaluateMedicalCalculator(calc.id, inputMap.toMap())
    val primaryColor = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant

    var showMethod by remember(calc.id) { mutableStateOf(false) }
    var showRef by remember(calc.id) { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        HubBackBar(title = calc.name, onBack = onBack) {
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
            if (calc.description.isNotBlank()) {
                item(key = "desc") {
                    Text(
                        text = calc.description,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp * cardScale, lineHeight = 18.sp * cardScale),
                        color = mutedColor
                    )
                }
            }

            item(key = "inputs") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                            color = mutedColor
                                        )
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(inp.enumValues) { opt ->
                                                val sel = curVal == opt
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = if (sel) primaryColor else MaterialTheme.colorScheme.surfaceContainerLow,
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

            item(key = "result") {
                val resColor = if (result?.isWarning == true) errorColor else primaryColor
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, if (result != null) resColor.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText(calc.name, txt))
                                    Toast.makeText(context, "Результат скопирован", Toast.LENGTH_SHORT).show()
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
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.8.sp * cardScale, lineHeight = 18.sp * cardScale),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            if (calc.formulaText.isNotBlank()) {
                item(key = "method") {
                    CalcTintedRefCard("Методика расчёта", showMethod, { showMethod = !showMethod }, animMode, cardScale) {
                        Text(
                            formatClinicalText(calc.formulaText, primaryColor, mutedColor, errorColor, tertiaryColor),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp * cardScale, lineHeight = 18.5.sp * cardScale),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            if (calc.sourceProtocol.isNotBlank() || calc.referenceGuide.isNotBlank()) {
                item(key = "ref") {
                    CalcTintedRefCard("Справка и протокол", showRef, { showRef = !showRef }, animMode, cardScale) {
                        if (calc.sourceProtocol.isNotBlank()) {
                            Text(
                                text = "Источник: ${calc.sourceProtocol}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp * cardScale),
                                fontStyle = FontStyle.Italic,
                                color = mutedColor
                            )
                        }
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
private fun CalcTintedRefCard(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    animMode: AnimationMode,
    cardScale: Float,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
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
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
