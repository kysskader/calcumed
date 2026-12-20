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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class VnTabSubMode(val title: String) {
    ORDER_1657("Сроки ВН (Приказ № 1657)"),
    MEMO_VKK("Памятка по ВН и ВКК (№ 1/1, № 104)")
}

@Composable
fun VnCentralCodesScreen(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit
) {
    val db = VnCalculatorEngine.vnRulesDb
    val compact = AppSettings.compactCards
    val cardScale = AppSettings.cardFontSize.cardTextScaleFactor

    if (db == null) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            Text("Справочник vn_rules_1_1.json не найден.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val filteredCodes = remember(db.centralCodes, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) db.centralCodes else db.centralCodes.filter { c ->
            c.code.lowercase().contains(q) ||
                    matchesIcd10Query(c.icdCodes, searchQuery) ||
                    c.shortTitle.lowercase().contains(q) ||
                    c.fullTitle.lowercase().contains(q) ||
                    c.docType.lowercase().contains(q) ||
                    c.conditions.lowercase().contains(q) ||
                    c.specialMarks.lowercase().contains(q) ||
                    c.legalRef.lowercase().contains(q)
        }
    }

    val titleStyle = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp * cardScale, lineHeight = 20.sp * cardScale)
    val bodyStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp * cardScale, lineHeight = 17.5.sp * cardScale)

    Column(
        modifier = Modifier.fillMaxSize().padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            ModuleSearchBar(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = "Код (01–20), МКБ-10 (S72, O80, Z76), травма, уход..."
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 16.dp)
        ) {
            items(filteredCodes, key = { it.code }) { entry ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(if (compact) 11.dp else 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = entry.code,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp * cardScale),
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                                Text(
                                    text = entry.shortTitle,
                                    style = titleStyle,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (entry.docType.isNotBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = entry.docType,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }

                        if (entry.icdCodes.isNotEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "МКБ-10: ${entry.icdCodes.joinToString(", ")}",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp * cardScale),
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        if (entry.fullTitle.isNotBlank() && !entry.fullTitle.equals(entry.shortTitle, ignoreCase = true)) {
                            Text(
                                text = entry.fullTitle,
                                style = bodyStyle,
                                fontStyle = FontStyle.Italic,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = entry.conditions,
                                modifier = Modifier.padding(10.dp),
                                style = bodyStyle,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        if (entry.specialMarks.isNotBlank()) {
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)) {
                                        append("Особые отметки: ")
                                    }
                                    append(entry.specialMarks)
                                },
                                style = bodyStyle,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        if (entry.legalRef.isNotBlank()) {
                            Text(
                                text = entry.legalRef,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            if (searchQuery.isBlank() && db.workCapacityCodes.isNotEmpty()) {
                item(key = "work_capacity_codes") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = "Коды графы «Заключение о трудоспособности» (Пост. № 1/1)",
                                style = titleStyle,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            db.workCapacityCodes.forEach { wc ->
                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)) {
                                            append("${wc.code} — ")
                                        }
                                        append(wc.meaning)
                                    },
                                    style = bodyStyle,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            if (filteredCodes.isEmpty()) {
                item(key = "codes_empty") {
                    Text(
                        text = "По запросу «${searchQuery.trim()}» коды ВН не найдены.",
                        style = bodyStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun VnMemoVkkScreen(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit
) {
    val db = VnCalculatorEngine.vnRulesDb
    val compact = AppSettings.compactCards
    val cardScale = AppSettings.cardFontSize.cardTextScaleFactor
    val animMode = AppSettings.animationMode

    if (db == null) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            Text("Справочник vn_rules_1_1.json не найден.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val categories = remember(db.rulesSections) {
        listOf("Все") + db.rulesSections.map { it.category }.distinct()
    }
    var selectedCategory by remember { mutableStateOf("Все") }

    val hasSearch = searchQuery.isNotBlank()
    val filteredSections = remember(db.rulesSections, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        db.rulesSections.filter { sec ->
            val catOk = hasSearch || selectedCategory == "Все" || sec.category == selectedCategory
            val qOk = if (q.isBlank()) true else {
                sec.title.lowercase().contains(q) ||
                    sec.legalRef.lowercase().contains(q) ||
                    sec.category.lowercase().contains(q) ||
                    sec.items.any { it.lowercase().contains(q) }
            }
            catOk && qOk
        }
    }

    val titleStyle = MaterialTheme.typography.titleSmall.copy(fontSize = 15.5.sp * cardScale, lineHeight = 21.sp * cardScale)
    val bodyStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp * cardScale, lineHeight = 20.5.sp * cardScale)
    val primaryColor = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier.fillMaxSize().padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            ModuleSearchBar(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = "Поиск: ВКК, 10 дней, задним числом, уход, алкоголь, дубликат..."
            )
        }

        if (categories.size > 2) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp)
            ) {
                items(categories) { category ->
                    val isSelected = !hasSearch && selectedCategory == category
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        border = if (isSelected) null else BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.noRippleClickable {
                            selectedCategory = category
                            if (hasSearch) onSearchQueryChange("")
                        }
                    ) {
                        Text(
                            text = category,
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp * cardScale),
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(0.dp),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 16.dp)
        ) {
            itemsIndexed(filteredSections, key = { _, it -> it.id }) { index, section ->
                var expanded by remember(section.id, hasSearch) { mutableStateOf(hasSearch) }
                IosAccordionCard(
                    title = section.title,
                    expanded = expanded,
                    onToggle = { expanded = !expanded },
                    animMode = animMode,
                    cardScale = cardScale,
                    footerNote = section.legalRef,
                    compact = compact,
                    groupPosition = ClinicalGroupPosition.of(index, filteredSections.size)
                ) {
                    section.items.forEach { itemText ->
                        val formatted = remember(itemText, primaryColor, errorColor, tertiaryColor, mutedColor) {
                            formatVnMemoItem(
                                text = itemText,
                                primaryColor = primaryColor,
                                errorColor = errorColor,
                                tertiaryColor = tertiaryColor,
                                mutedColor = mutedColor
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                "• ",
                                style = bodyStyle,
                                fontWeight = FontWeight.ExtraBold,
                                color = primaryColor
                            )
                            Text(
                                text = formatted,
                                style = bodyStyle,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (filteredSections.isEmpty()) {
                item(key = "memo_empty") {
                    Text(
                        text = "По запросу «${searchQuery.trim()}» в памятке ВН/ВКК ничего не найдено.",
                        style = bodyStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }
        }
    }
}

private val clinicalLegalRefRegex = Regex("\\((?:п\\.|пп\\.|подп\\.|Прил\\.|Пост\\.|Приказ|гл\\.|Глава)[^)]*\\)")
private val clinicalThresholdRegex = Regex(
    "(10\\s+календарных\\s+дней|BI-RADS\\s+\\d[a-c–\\-\\d]*|TIRADS\\s+\\d[AB]?|ПСА\\s*[<>≤≥]\\s*\\d+(?:[.,]\\d+)?(?:\\s*нг/мл)?|≥\\s*\\d+\\s*(?:точек|мм|см|%|лет|мес\\.?|дн\\.?|ч\\.?)|1\\s+раз\\s+в\\s+\\d+\\s+\\p{L}+|\\b\\d+[–-]\\d+\\s*(?:лет|мес\\.?|нед\\.?|дн\\.?|к\\.д\\.|%|мм|см)\\b)",
    RegexOption.IGNORE_CASE
)
private val clinicalHardWarnRegex = Regex(
    "(НЕ\\s+вносятся|НЕ\\s+исправляются|НЕ\\s+проводится|НЕ\\s+подлежит|НЕ\\s+выдаётся|НЕ\\s+БОЛЕЕ\\s+\\d+\\s+исправлени\\p{L}*|ЗАПРЕТ|ВНОСЯТСЯ\\s+изменения|ТОЛЬКО\\s+если|ТОЛЬКО\\s+через\\s+ВКК|ТОЛЬКО\\s+по\\s+решению\\s+ВКК|противопоказан\\p{L}*|ургентное\\s+состояние|недооформлен|ВАЖНО)",
    RegexOption.IGNORE_CASE
)
private val clinicalQuoteRegex = Regex("«[^»]+»")

internal fun formatClinicalText(
    text: String,
    primaryColor: Color,
    mutedColor: Color,
    errorColor: Color = Color(0xFFC62828),
    tertiaryColor: Color = primaryColor
): AnnotatedString = buildAnnotatedString {
    append(text)
    val colonIdx = text.indexOf(':')
    if (colonIdx in 2..65 && !text.startsWith("http")) {
        addStyle(
            style = SpanStyle(fontWeight = FontWeight.Bold),
            start = 0,
            end = colonIdx + 1
        )
    }
    clinicalLegalRefRegex.findAll(text).forEach { m ->
        addStyle(
            style = SpanStyle(color = mutedColor, fontStyle = FontStyle.Italic),
            start = m.range.first,
            end = m.range.last + 1
        )
    }
    clinicalQuoteRegex.findAll(text).forEach { m ->
        addStyle(
            style = SpanStyle(fontWeight = FontWeight.SemiBold, color = tertiaryColor),
            start = m.range.first,
            end = m.range.last + 1
        )
    }
    clinicalThresholdRegex.findAll(text).forEach { m ->
        addStyle(
            style = SpanStyle(fontWeight = FontWeight.SemiBold, color = primaryColor),
            start = m.range.first,
            end = m.range.last + 1
        )
    }
    clinicalHardWarnRegex.findAll(text).forEach { m ->
        addStyle(
            style = SpanStyle(fontWeight = FontWeight.Bold, color = errorColor),
            start = m.range.first,
            end = m.range.last + 1
        )
    }
}

private val vnMemoCriticalRegex = Regex(
    "(НЕ\\s+(?:вносятся|исправляются|проводится|подлежит|выдаётся|оплачиваются|заполняются|работает|более\\s+\\d+\\s+исправлени\\p{L}*)|ВНОСЯТСЯ\\s+изменения|ТОЛЬКО\\s+(?:если|через\\s+ВКК|по\\s+решению\\s+ВКК|по\\s+решению\\s+МРЭК)|недооформлен|считается\\s+испорченным|ВАЖНО|ОДИН\\s+ЛН|строго\\s+в\\s+день|с\\s+разрешения\\s+руководителя|совместно\\s+с\\s+зав\\.\\s*отделением|совместно\\s+с\\s+заведующим\\s+отделением|единолично|\\bВКК\\b|\\bМРЭК\\b|код(?:ы|а)?\\s+«\\d+»|не\\s+ранее\\s+чем\\s+за\\s+\\d+\\s+календарных\\s+дн\\p{L}*|\\b(?:до\\s+|свыше\\s+|более\\s+|не\\s+более\\s+|на\\s+|с\\s+|за\\s+|через\\s+|в\\s+течение\\s+)?\\d+(?:[–/]\\d+)?\\s*(?:к\\.д\\.|календарных\\s+дн\\p{L}*|дн\\p{L}*|недел\\p{L}*|мес\\p{L}*|лет|года)\\b)",
    RegexOption.IGNORE_CASE
)
private val vnMemoQuoteRegex = Regex("«[^»]+»")
private val vnMemoLegalRefRegex = Regex("\\((?:п\\.|пп\\.|подп\\.)[^)]*\\)")

private fun formatVnMemoItem(
    text: String,
    primaryColor: Color,
    errorColor: Color,
    tertiaryColor: Color,
    mutedColor: Color
): AnnotatedString = buildAnnotatedString {
    append(text)

    // 1. Выделение заголовочного префикса до первого двоеточия
    val colonIdx = text.indexOf(':')
    if (colonIdx in 2..70) {
        addStyle(
            style = SpanStyle(fontWeight = FontWeight.Bold),
            start = 0,
            end = colonIdx + 1
        )
    }

    // 2. Ссылки на пункты постановлений
    vnMemoLegalRefRegex.findAll(text).forEach { m ->
        addStyle(
            style = SpanStyle(color = mutedColor, fontStyle = FontStyle.Italic),
            start = m.range.first,
            end = m.range.last + 1
        )
    }

    // 3. Официальные формулировки в кавычках «...»
    vnMemoQuoteRegex.findAll(text).forEach { m ->
        addStyle(
            style = SpanStyle(fontWeight = FontWeight.SemiBold, color = tertiaryColor),
            start = m.range.first,
            end = m.range.last + 1
        )
    }

    // 4. Ключевые сроки, комиссии, роли, пороги и запреты
    vnMemoCriticalRegex.findAll(text).forEach { m ->
        val v = m.value
        val isHardWarning = v.startsWith("НЕ ", ignoreCase = false) ||
                v.contains("недооформлен", ignoreCase = true) ||
                v.contains("испорченным", ignoreCase = true) ||
                v.contains("ТОЛЬКО", ignoreCase = false) ||
                v.contains("ВНОСЯТСЯ", ignoreCase = false) ||
                v.contains("ВАЖНО", ignoreCase = false)
        addStyle(
            style = SpanStyle(
                fontWeight = FontWeight.Bold,
                color = if (isHardWarning) errorColor else primaryColor
            ),
            start = m.range.first,
            end = m.range.last + 1
        )
    }
}

@Composable
internal fun ModuleSearchBar(value: String, onValueChange: (String) -> Unit, placeholder: String) {
    var isFocused by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(
            width = if (isFocused) 1.5.dp else 0.5.dp,
            color = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
        ),
        modifier = Modifier.fillMaxWidth().height(42.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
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
                    modifier = Modifier.fillMaxWidth().onFocusChanged { isFocused = it.isFocused }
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
