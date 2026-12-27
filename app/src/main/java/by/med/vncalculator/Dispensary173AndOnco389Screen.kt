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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import kotlinx.coroutines.launch
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class ObsTabSubMode(val title: String) {
    ORDER_1201("Динамическое наблюдение (№ 1201)"),
    DISPENSARY_173("Диспансеризация (Пост. № 173)"),
    ONCO_389("Онкология (Приказ № 389)")
}

@Stable
class Dispensary173UiState {
    var ageText by mutableStateOf("45")
    var isFemale by mutableStateOf(true)
    var showForm2u by mutableStateOf(false)
}

@Composable
fun Dispensary173Screen(
    state: Dispensary173UiState = remember { Dispensary173UiState() }
) {
    val db = VnCalculatorEngine.dispensary173OncoDb?.dispensary173
    val compact = AppSettings.compactCards
    val cardScale = AppSettings.cardFontSize.cardTextScaleFactor
    val animMode = AppSettings.animationMode
    val context = LocalContext.current

    if (db == null) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            Text("Справочник dispensary_173_onco_389.json не найден.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val ageInt = state.ageText.toIntOrNull()
    val plan = remember(db, ageInt, state.isFemale) {
        if (ageInt != null && ageInt >= 18) {
            buildDispensary173Plan(db, ageInt.coerceAtMost(120), state.isFemale)
        } else {
            null
        }
    }

    val titleStyle = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp * cardScale, lineHeight = 20.sp * cardScale)
    val bodyStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp * cardScale, lineHeight = 17.5.sp * cardScale)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 9.dp else 12.dp),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 16.dp)
    ) {
        item(key = "disp173_inputs") {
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
                    Text(
                        text = "Параметры пациента",
                        style = titleStyle,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        var ageFocused by remember { mutableStateOf(false) }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(
                                text = "Возраст (лет, ≥ 18)",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp * cardScale),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    if (ageFocused) 1.5.dp else 1.dp,
                                    if (ageFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                ),
                                modifier = Modifier.fillMaxWidth().height(44.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.CenterStart,
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp)
                                ) {
                                    BasicTextField(
                                        value = state.ageText,
                                        onValueChange = { raw -> state.ageText = raw.filter { it.isDigit() }.take(3) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                                            fontSize = 16.sp * cardScale,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        modifier = Modifier.fillMaxWidth().onFocusChanged { ageFocused = it.isFocused }
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ModulePillToggle(
                                text = "Мужчина",
                                selected = !state.isFemale,
                                onClick = { state.isFemale = false },
                                cardScale = cardScale
                            )
                            ModulePillToggle(
                                text = "Женщина",
                                selected = state.isFemale,
                                onClick = { state.isFemale = true },
                                cardScale = cardScale
                            )
                        }
                    }

                    if (ageInt != null && ageInt < 18) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Постановление МЗ РБ № 173 от 16.12.2024 регулирует диспансеризацию только взрослого населения (18 лет и старше).",
                                modifier = Modifier.padding(10.dp),
                                style = bodyStyle,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    } else if (plan != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "Группа: ${plan.periodicityLabel}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp * cardScale),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Периодичность: ${plan.frequency} • Выделяется: ${plan.workdays}",
                                    style = bodyStyle,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Положено обследований и осмотров: ${plan.exams.size}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp * cardScale),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        FilledTonalButton(
                            onClick = {
                                val checklist = buildDispensary173ChecklistText(
                                    data = db,
                                    plan = plan,
                                    ageYears = (ageInt ?: 18).coerceIn(18, 120),
                                    isFemale = state.isFemale
                                )
                                copyToClipboardAndMaybeBridge(context, "Чек-лист диспансеризации № 173", checklist, "Чек-лист скопирован")
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Скопировать чек-лист",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp * cardScale),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        if (plan != null) {
            items(plan.exams, key = { it.exam.id }) { matched ->
                val isScreening = matched.isAgeSexScreening
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isScreening) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    border = BorderStroke(
                        1.dp,
                        if (isScreening) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(if (compact) 11.dp else 13.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = matched.exam.title,
                                style = titleStyle,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Surface(
                                color = if (isScreening) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = matched.applicableFrequency,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                                    fontWeight = FontWeight.Bold,
                                    color = if (isScreening) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        if (matched.exam.note.isNotBlank()) {
                            Text(
                                text = matched.exam.note,
                                style = bodyStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (matched.exam.legalRef.isNotBlank()) {
                            Text(
                                text = matched.exam.legalRef,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        item(key = "disp173_form2u") {
            IosAccordionCard(
                title = "Форма 2/у-ДВ, факторы риска и примечания",
                footerNote = "Постановление МЗ РБ № 173",
                expanded = state.showForm2u,
                onToggle = { state.showForm2u = !state.showForm2u },
                animMode = animMode,
                cardScale = cardScale,
                compact = compact
            ) {
                db.physicalAndRiskForm2u.forEach { line ->
                    Text("• $line", style = bodyStyle, color = MaterialTheme.colorScheme.onSurface)
                }
                if (db.notes.isNotEmpty()) {
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                    db.notes.forEach { note ->
                        Text("• $note", style = bodyStyle, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

enum class OncoSubMode(val title: String) {
    DIAGNOSTIC_MIN("Диаг. минимум"),
    SCREENING("Скрининг"),
    CALCULATORS("Калькуляторы")
}

@Composable
private fun OncoCleanAccordionCard(
    title: String,
    subtitle: String = "",
    footerNote: String = "",
    expanded: Boolean,
    onToggle: () -> Unit,
    titleStyle: androidx.compose.ui.text.TextStyle,
    cardScale: Float,
    animMode: AnimationMode,
    groupPosition: ClinicalGroupPosition = ClinicalGroupPosition.SINGLE,
    groupBottomSpacing: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    IosAccordionCard(
        title = title,
        subtitle = subtitle,
        footerNote = footerNote,
        expanded = expanded,
        onToggle = onToggle,
        animMode = animMode,
        cardScale = cardScale,
        groupPosition = groupPosition,
        groupBottomSpacing = groupBottomSpacing,
        content = content
    )
}

@Composable
fun Onco389Screen(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onOpenCalculator: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val db = VnCalculatorEngine.dispensary173OncoDb?.onco389
    val compact = AppSettings.compactCards
    val cardScale = AppSettings.cardFontSize.cardTextScaleFactor
    val animMode = AppSettings.animationMode

    if (db == null) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            Text("Справочник dispensary_173_onco_389.json не найден.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    var subModeName by rememberSaveable { mutableStateOf(OncoSubMode.DIAGNOSTIC_MIN.name) }
    val subMode = OncoSubMode.entries.firstOrNull { it.name == subModeName } ?: OncoSubMode.DIAGNOSTIC_MIN
    var selectedDmCategory by rememberSaveable { mutableStateOf("Все") }

    val q = searchQuery.trim().lowercase()
    val hasSearch = q.isNotBlank()

    val dmCategories = remember(db.diagnosticMinimums) {
        listOf("Все") + db.diagnosticMinimums.map { it.category }.distinct()
    }

    val titleStyle = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp * cardScale, lineHeight = 20.5.sp * cardScale)
    val bodyStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp * cardScale, lineHeight = 18.5.sp * cardScale)

    val primaryColor = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier.fillMaxSize().padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 3 вкладки со свайпом: Диаг. минимум | Скрининг | Калькуляторы
        val oncoModes = listOf(OncoSubMode.DIAGNOSTIC_MIN, OncoSubMode.SCREENING, OncoSubMode.CALCULATORS)
        val oncoPagerState = rememberPagerState(
            initialPage = oncoModes.indexOf(subMode).coerceAtLeast(0),
            pageCount = { oncoModes.size }
        )
        val oncoScope = rememberCoroutineScope()
        LaunchedEffect(oncoPagerState.currentPage) {
            val targetMode = oncoModes[oncoPagerState.currentPage]
            if (subMode != targetMode) subModeName = targetMode.name
        }
        LaunchedEffect(subModeName) {
            val idx = oncoModes.indexOf(subMode).coerceAtLeast(0)
            if (oncoPagerState.currentPage != idx) {
                if (AppSettings.animationMode == AnimationMode.OFF) oncoPagerState.scrollToPage(idx)
                else oncoPagerState.animateScrollToPage(idx)
            }
        }
        ClinicalSegmentedTrack(
            options = oncoModes.map { it.title },
            selectedIndex = oncoPagerState.currentPage,
            pagerPosition = oncoPagerState.currentPage + oncoPagerState.currentPageOffsetFraction,
            onSelect = { idx ->
                oncoScope.launch {
                    if (AppSettings.animationMode == AnimationMode.OFF) oncoPagerState.scrollToPage(idx)
                    else oncoPagerState.animateScrollToPage(idx)
                }
            },
            cardScale = cardScale,
            modifier = Modifier.padding(horizontal = 12.dp)
        )

        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            ModuleSearchBar(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = when (oncoModes[oncoPagerState.currentPage]) {
                    OncoSubMode.SCREENING -> "Поиск: BI-RADS, ПСА, ВПЧ, 572, Форма 1-А..."
                    OncoSubMode.DIAGNOSTIC_MIN -> "Код МКБ-10 (C50, С34), орган, анализ..."
                    OncoSubMode.CALCULATORS -> "Поиск: АЧН, Карновский, ECOG, MASCC, ППТ..."
                }
            )
        }

        HorizontalPager(
            state = oncoPagerState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) { page ->
            when (oncoModes[page]) {
            OncoSubMode.SCREENING -> {
                val filteredDispPoints = remember(db.dispensaryScreeningPoints, q) {
                    if (q.isBlank()) db.dispensaryScreeningPoints else db.dispensaryScreeningPoints.filter { it.lowercase().contains(q) }
                }
                val filteredPrograms = remember(db.screeningPrograms, q) {
                    if (q.isBlank()) db.screeningPrograms else db.screeningPrograms.filter { p ->
                        p.title.lowercase().contains(q) || p.target.lowercase().contains(q) ||
                            p.workup.lowercase().contains(q) || p.routing.lowercase().contains(q) ||
                            p.legalRef.lowercase().contains(q)
                    }
                }
                val filteredRedFlags = remember(db.redFlagsLocalizations, q) {
                    if (q.isBlank()) db.redFlagsLocalizations else db.redFlagsLocalizations.filter { r ->
                        r.localization.lowercase().contains(q) ||
                            r.redFlags.any { it.lowercase().contains(q) } ||
                            r.action.lowercase().contains(q) ||
                            r.legalRef.lowercase().contains(q)
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 16.dp)
                ) {
                    if (filteredDispPoints.isNotEmpty()) {
                        item(key = "onco_disp_summary") {
                            var expanded by remember(hasSearch) { mutableStateOf(hasSearch) }
                            OncoCleanAccordionCard(
                                title = "Диспансеризация: на что обращать внимание",
                                subtitle = "Возраст и кратность обследований",
                                footerNote = "Постановление МЗ РБ № 173 (Прил. 1)",
                                expanded = expanded,
                                onToggle = { expanded = !expanded },
                                titleStyle = titleStyle,
                                cardScale = cardScale,
                                animMode = animMode,
                                groupPosition = ClinicalGroupPosition.SINGLE,
                                groupBottomSpacing = 12.dp
                            ) {
                                filteredDispPoints.forEach { pt ->
                                    Row(verticalAlignment = Alignment.Top) {
                                        Text("• ", style = bodyStyle, fontWeight = FontWeight.Bold, color = primaryColor)
                                        Text(
                                            formatClinicalText(pt, primaryColor, mutedColor, errorColor, tertiaryColor),
                                            style = bodyStyle,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (filteredPrograms.isNotEmpty()) {
                        item(key = "hdr_programs") {
                            Text(
                                text = "Программы ранней диагностики",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp * cardScale),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(start = 4.dp, top = 2.dp, bottom = 6.dp)
                            )
                        }
                        itemsIndexed(filteredPrograms, key = { _, it -> "prog_${it.id}" }) { index, prog ->
                            var expanded by remember(prog.id, hasSearch) { mutableStateOf(hasSearch) }
                            OncoCleanAccordionCard(
                                title = prog.title,
                                footerNote = prog.legalRef,
                                expanded = expanded,
                                onToggle = { expanded = !expanded },
                                titleStyle = titleStyle,
                                cardScale = cardScale,
                                animMode = animMode,
                                groupPosition = ClinicalGroupPosition.of(index, filteredPrograms.size),
                                groupBottomSpacing = 12.dp
                            ) {
                                Text(
                                    buildAnnotatedString {
                                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)) { append("Целевая группа: ") }
                                        append(prog.target)
                                    },
                                    style = bodyStyle
                                )
                                Text(
                                    buildAnnotatedString {
                                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)) { append("Объём и подготовка: ") }
                                        append(prog.workup)
                                    },
                                    style = bodyStyle
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text("Тактика и маршрутизация:", style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
                                        Text(prog.routing, style = bodyStyle, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                        }
                    }

                    if (filteredRedFlags.isNotEmpty()) {
                        item(key = "hdr_redflags") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(start = 4.dp, top = 2.dp, bottom = 6.dp)
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "«Красные флаги» — Форма 1-А (9 локализаций)",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp * cardScale),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        itemsIndexed(filteredRedFlags, key = { _, it -> "rf_${it.id}" }) { index, rf ->
                            var expanded by remember(rf.id, hasSearch) { mutableStateOf(hasSearch) }
                            OncoCleanAccordionCard(
                                title = rf.localization,
                                footerNote = rf.legalRef,
                                expanded = expanded,
                                onToggle = { expanded = !expanded },
                                titleStyle = titleStyle,
                                cardScale = cardScale,
                                animMode = animMode,
                                groupPosition = ClinicalGroupPosition.of(index, filteredRedFlags.size)
                            ) {
                                rf.redFlags.forEach { flag ->
                                    Row(verticalAlignment = Alignment.Top) {
                                        Text("• ", style = bodyStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                                        Text(flag, style = bodyStyle, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = buildAnnotatedString {
                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)) {
                                                append("Минимум дообследования и тактика: ")
                                            }
                                            append(rf.action)
                                        },
                                        modifier = Modifier.padding(9.dp),
                                        style = bodyStyle,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    if (filteredDispPoints.isEmpty() && filteredPrograms.isEmpty() && filteredRedFlags.isEmpty()) {
                        item(key = "scr_empty") {
                            Text(
                                text = "По запросу «${searchQuery.trim()}» в разделе «Скрининг» ничего не найдено.",
                                style = bodyStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            OncoSubMode.DIAGNOSTIC_MIN -> {
                val filteredDm = remember(db.diagnosticMinimums, q, selectedDmCategory) {
                    db.diagnosticMinimums.filter { dm ->
                        val catOk = hasSearch || selectedDmCategory == "Все" || dm.category == selectedDmCategory
                        val qOk = if (q.isBlank()) true else {
                            matchesIcd10Query(dm.icd10Codes, searchQuery) ||
                                dm.localization.lowercase().contains(q) ||
                                dm.category.lowercase().contains(q) ||
                                dm.legalRef.lowercase().contains(q) ||
                                dm.mandatoryExams.any { it.lowercase().contains(q) } ||
                                dm.additionalExams.any { it.lowercase().contains(q) } ||
                                dm.verificationAndRouting.lowercase().contains(q) ||
                                dm.keyNotes.lowercase().contains(q)
                        }
                        catOk && qOk
                    }
                }

                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        items(dmCategories) { cat ->
                            val isSelected = !hasSearch && selectedDmCategory == cat
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                border = if (isSelected) null else BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.noRippleClickable {
                                    selectedDmCategory = cat
                                    if (hasSearch) onSearchQueryChange("")
                                }
                            ) {
                                Text(
                                    text = cat,
                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp * cardScale),
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(0.dp),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 16.dp)
                    ) {
                    itemsIndexed(filteredDm, key = { _, it -> "dm_${it.id}" }) { index, dm ->
                        var expanded by remember(dm.id, hasSearch) { mutableStateOf(hasSearch) }
                        OncoCleanAccordionCard(
                            title = dm.localization,
                            subtitle = dm.icd10Codes.joinToString(", "),
                            footerNote = dm.legalRef,
                            expanded = expanded,
                            onToggle = { expanded = !expanded },
                            titleStyle = titleStyle,
                            cardScale = cardScale,
                            animMode = animMode,
                            groupPosition = ClinicalGroupPosition.of(index, filteredDm.size)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "МКБ-10: ${dm.icd10Codes.joinToString(", ")}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp * cardScale),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Text(
                                text = "Обязательный минимум обследований:",
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp * cardScale),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            dm.mandatoryExams.forEach { exam ->
                                Row(verticalAlignment = Alignment.Top) {
                                    Text("• ", style = bodyStyle, fontWeight = FontWeight.Bold, color = primaryColor)
                                    Text(
                                        formatClinicalText(exam, primaryColor, mutedColor, errorColor, tertiaryColor),
                                        style = bodyStyle,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            if (dm.additionalExams.isNotEmpty()) {
                                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                Text(
                                    text = "Дополнительно по показаниям:",
                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp * cardScale),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                dm.additionalExams.forEach { exam ->
                                    Row(verticalAlignment = Alignment.Top) {
                                        Text("• ", style = bodyStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                                        Text(exam, style = bodyStyle, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }

                            if (dm.verificationAndRouting.isNotBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = buildAnnotatedString {
                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)) {
                                                append("Верификация и маршрутизация: ")
                                            }
                                            append(dm.verificationAndRouting)
                                        },
                                        style = bodyStyle,
                                        modifier = Modifier.padding(9.dp)
                                    )
                                }
                            }

                            if (dm.keyNotes.isNotBlank()) {
                                Text(
                                    text = dm.keyNotes,
                                    style = bodyStyle,
                                    fontStyle = FontStyle.Italic,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    val sb = StringBuilder()
                                    sb.appendLine("${dm.localization} (${dm.icd10Codes.joinToString(", ")})")
                                    sb.appendLine("Обязательный минимум:")
                                    dm.mandatoryExams.forEach { sb.appendLine("• $it") }
                                    if (dm.additionalExams.isNotEmpty()) {
                                        sb.appendLine("Дополнительно по показаниям:")
                                        dm.additionalExams.forEach { sb.appendLine("• $it") }
                                    }
                                    if (dm.verificationAndRouting.isNotBlank()) {
                                        sb.appendLine("Тактика: ${dm.verificationAndRouting}")
                                    }
                                    copyToClipboardAndMaybeBridge(context, "Диаг. минимум ЗНО", sb.toString().trim(), "Перечень обследований скопирован")
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Скопировать минимум", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    if (filteredDm.isEmpty()) {
                        item(key = "dm_empty") {
                            Text(
                                text = "По запросу «${searchQuery.trim()}» локализации не найдены.",
                                style = bodyStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                    }
                }
            }
            OncoSubMode.CALCULATORS -> {
                ProfileCalculatorsGrid(
                    calculatorIds = listOf(
                        "anc_absolute_neutrophils",
                        "ecog_karnofsky_status",
                        "mascc_febrile_neutropenia",
                        "bsa_mosteller_and_dubois",
                        "khorana_vte_score",
                        "albi_score_hcc",
                        "cama_sarcopenia_arm"
                    ),
                    onOpenCalculator = onOpenCalculator,
                    cardScale = cardScale,
                    searchQuery = searchQuery
                )
            }
            }
        }
    }
}

@Composable
internal fun ModulePillToggle(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    cardScale: Float,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier
            .heightIn(min = 42.dp)
            .noRippleClickable(onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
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
