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
import androidx.compose.foundation.shape.RoundedCornerShape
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
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                shadowElevation = 2.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Параметры пациента (Пост. МЗ РБ № 173)",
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
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("Чек-лист диспансеризации № 173", checklist))
                                Toast.makeText(context, "Чек-лист скопирован", Toast.LENGTH_SHORT).show()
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
                    tonalElevation = 1.dp,
                    shadowElevation = 1.dp,
                    border = BorderStroke(
                        1.dp,
                        if (isScreening) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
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
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                shadowElevation = 1.dp,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    if (state.showForm2u) {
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
                            modifier = Modifier.fillMaxWidth().noRippleClickable { state.showForm2u = !state.showForm2u },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Форма 2/у-ДВ, факторы риска и примечания (Пост. № 173)",
                                style = titleStyle,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Icon(
                                imageVector = if (state.showForm2u) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        val bodyBlock: @Composable () -> Unit = {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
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

                        if (animMode == AnimationMode.OFF) {
                            if (state.showForm2u) bodyBlock()
                        } else {
                            AnimatedVisibility(
                                visible = state.showForm2u,
                                enter = expandVertically(tween(animMode.durationMs, easing = FastOutSlowInEasing)) + fadeIn(tween(animMode.durationMs)),
                                exit = shrinkVertically(tween((animMode.durationMs * 0.85f).toInt(), easing = FastOutSlowInEasing)) + fadeOut(tween((animMode.durationMs * 0.85f).toInt()))
                            ) { bodyBlock() }
                        }
                    }
                }
            }
        }
    }
}

enum class OncoSubMode(val title: String) {
    SCREENING("Скрининг"),
    DIAGNOSTIC_MIN("Диаг. минимум"),
    REFERENCE("Справка")
}

@Composable
private fun OncoCleanAccordionCard(
    title: String,
    subtitle: String = "",
    expanded: Boolean,
    onToggle: () -> Unit,
    titleStyle: androidx.compose.ui.text.TextStyle,
    cardScale: Float,
    animMode: AnimationMode,
    content: @Composable ColumnScope.() -> Unit
) {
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
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().noRippleClickable(onToggle),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(title, style = titleStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        if (subtitle.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    subtitle,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val bodyBlock: @Composable () -> Unit = {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp),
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
                    ) { bodyBlock() }
                }
            }
        }
    }
}

@Composable
fun Onco389Screen(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit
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

    var subModeName by rememberSaveable { mutableStateOf(OncoSubMode.SCREENING.name) }
    val subMode = OncoSubMode.entries.firstOrNull { it.name == subModeName } ?: OncoSubMode.SCREENING
    var selectedDmCategory by rememberSaveable { mutableStateOf("Все") }

    val q = searchQuery.trim().lowercase()
    val hasSearch = q.isNotBlank()

    val dmCategories = remember(db.diagnosticMinimums) {
        listOf("Все") + db.diagnosticMinimums.map { it.category }.distinct()
    }

    val titleStyle = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp * cardScale, lineHeight = 20.5.sp * cardScale)
    val bodyStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp * cardScale, lineHeight = 18.5.sp * cardScale)

    Column(
        modifier = Modifier.fillMaxSize().padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 3 вкладки: Скрининг | Диаг. минимум | Справка
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ModulePillToggle(
                text = OncoSubMode.SCREENING.title,
                selected = subMode == OncoSubMode.SCREENING,
                onClick = { subModeName = OncoSubMode.SCREENING.name },
                cardScale = cardScale,
                modifier = Modifier.weight(1f)
            )
            ModulePillToggle(
                text = OncoSubMode.DIAGNOSTIC_MIN.title,
                selected = subMode == OncoSubMode.DIAGNOSTIC_MIN,
                onClick = { subModeName = OncoSubMode.DIAGNOSTIC_MIN.name },
                cardScale = cardScale,
                modifier = Modifier.weight(1.2f)
            )
            ModulePillToggle(
                text = OncoSubMode.REFERENCE.title,
                selected = subMode == OncoSubMode.REFERENCE,
                onClick = { subModeName = OncoSubMode.REFERENCE.name },
                cardScale = cardScale,
                modifier = Modifier.weight(0.95f)
            )
        }

        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            ModuleSearchBar(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = when (subMode) {
                    OncoSubMode.SCREENING -> "Поиск: BI-RADS, ПСА, ВПЧ, 572, Форма 1-А..."
                    OncoSubMode.DIAGNOSTIC_MIN -> "Код МКБ-10 (C50, С34), локализация, анализ..."
                    OncoSubMode.REFERENCE -> "Поиск: сроки, 10 дней, BRCA, ECOG, № 35..."
                }
            )
        }

        when (subMode) {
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
                    verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 12.dp),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 16.dp)
                ) {
                    if (filteredDispPoints.isNotEmpty()) {
                        item(key = "onco_disp_summary") {
                            var expanded by remember(hasSearch) { mutableStateOf(hasSearch) }
                            OncoCleanAccordionCard(
                                title = "Диспансеризация: на что обращать внимание",
                                subtitle = "Постановление МЗ РБ № 173 (Прил. 1) • возраст и кратность",
                                expanded = expanded,
                                onToggle = { expanded = !expanded },
                                titleStyle = titleStyle,
                                cardScale = cardScale,
                                animMode = animMode
                            ) {
                                filteredDispPoints.forEach { pt ->
                                    Row(verticalAlignment = Alignment.Top) {
                                        Text("• ", style = bodyStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                        Text(pt, style = bodyStyle, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                        }
                    }

                    if (filteredPrograms.isNotEmpty()) {
                        item(key = "hdr_programs") {
                            Text(
                                text = "Программы ранней диагностики (№ 389, № 572)",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp * cardScale),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                            )
                        }
                        items(filteredPrograms, key = { "prog_${it.id}" }) { prog ->
                            var expanded by remember(prog.id, hasSearch) { mutableStateOf(hasSearch) }
                            OncoCleanAccordionCard(
                                title = prog.title,
                                subtitle = prog.legalRef,
                                expanded = expanded,
                                onToggle = { expanded = !expanded },
                                titleStyle = titleStyle,
                                cardScale = cardScale,
                                animMode = animMode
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
                                modifier = Modifier.padding(start = 4.dp, top = 4.dp)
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
                        items(filteredRedFlags, key = { "rf_${it.id}" }) { rf ->
                            var expanded by remember(rf.id, hasSearch) { mutableStateOf(hasSearch) }
                            OncoCleanAccordionCard(
                                title = rf.localization,
                                subtitle = rf.legalRef,
                                expanded = expanded,
                                onToggle = { expanded = !expanded },
                                titleStyle = titleStyle,
                                cardScale = cardScale,
                                animMode = animMode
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

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    items(dmCategories) { cat ->
                        val isSelected = !hasSearch && selectedDmCategory == cat
                        Surface(
                            shape = RoundedCornerShape(14.dp),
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
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 12.dp),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 16.dp)
                ) {
                    items(filteredDm, key = { "dm_${it.id}" }) { dm ->
                        var expanded by remember(dm.id, hasSearch) { mutableStateOf(hasSearch) }
                        OncoCleanAccordionCard(
                            title = dm.localization,
                            subtitle = "${dm.icd10Codes.joinToString(", ")} • ${dm.legalRef}",
                            expanded = expanded,
                            onToggle = { expanded = !expanded },
                            titleStyle = titleStyle,
                            cardScale = cardScale,
                            animMode = animMode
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
                                    Text("• ", style = bodyStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    Text(exam, style = bodyStyle, color = MaterialTheme.colorScheme.onSurface)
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
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Диаг. минимум ЗНО", sb.toString().trim()))
                                    Toast.makeText(context, "Перечень обследований скопирован", Toast.LENGTH_SHORT).show()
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

            OncoSubMode.REFERENCE -> {
                val filteredDeadlines = remember(db.deadlines, q) {
                    if (q.isBlank()) db.deadlines else db.deadlines.filter { it.lowercase().contains(q) }
                }
                val filteredProtocolNotes = remember(db.protocolNotes, q) {
                    if (q.isBlank()) db.protocolNotes else db.protocolNotes.filter { n ->
                        n.title.lowercase().contains(q) ||
                            n.legalRef.lowercase().contains(q) ||
                            n.items.any { it.lowercase().contains(q) }
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 12.dp),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 16.dp)
                ) {
                    if (filteredDeadlines.isNotEmpty()) {
                        item(key = "onco_deadlines") {
                            var expanded by remember(hasSearch) { mutableStateOf(true) }
                            OncoCleanAccordionCard(
                                title = "Сроки и организация ранней диагностики",
                                subtitle = "Приказ МЗ РБ № 389 • Постановление № 173 • критерии качества",
                                expanded = expanded,
                                onToggle = { expanded = !expanded },
                                titleStyle = titleStyle,
                                cardScale = cardScale,
                                animMode = animMode
                            ) {
                                filteredDeadlines.forEach { d ->
                                    Row(verticalAlignment = Alignment.Top) {
                                        Text("• ", style = bodyStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                        Text(d, style = bodyStyle, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                        }
                    }

                    items(filteredProtocolNotes, key = { "pn_${it.id}" }) { note ->
                        var expanded by remember(note.id, hasSearch) { mutableStateOf(hasSearch) }
                        OncoCleanAccordionCard(
                            title = note.title,
                            subtitle = note.legalRef,
                            expanded = expanded,
                            onToggle = { expanded = !expanded },
                            titleStyle = titleStyle,
                            cardScale = cardScale,
                            animMode = animMode
                        ) {
                            note.items.forEach { line ->
                                Row(verticalAlignment = Alignment.Top) {
                                    Text("• ", style = bodyStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    Text(line, style = bodyStyle, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }

                    if (filteredDeadlines.isEmpty() && filteredProtocolNotes.isEmpty()) {
                        item(key = "ref_empty") {
                            Text(
                                text = "По запросу «${searchQuery.trim()}» в справке ничего не найдено.",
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
