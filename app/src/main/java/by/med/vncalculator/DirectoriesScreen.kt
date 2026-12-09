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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun Directory1657Tab(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onFilteredCountChange: (Int) -> Unit,
    onCompareInCalculator: (Order1657Reference) -> Unit = {}
) {
    val context = LocalContext.current
    val compact = AppSettings.compactCards
    val cardScale = AppSettings.cardFontSize.cardTextScaleFactor
    val compareEnabled = AppSettings.enable1657Comparison
    val favoritesSnapshot = AppSettings.favoriteKeys.toSet()

    var selectedCategory by remember { mutableStateOf("Все") }
    var onlyFavorites by remember { mutableStateOf(false) }

    val categories = remember { listOf("Все") + VnCalculatorEngine.order1657Directory.map { it.category }.distinct() }

    val filteredList = remember(searchQuery, selectedCategory, onlyFavorites, favoritesSnapshot) {
        VnCalculatorEngine.order1657Directory.filter { entry ->
            val matchesCategory = selectedCategory == "Все" || entry.category == selectedCategory
            val matchesFavorites = !onlyFavorites || favoritesSnapshot.contains(entry.favoriteKey)
            val matchesQuery = if (searchQuery.isBlank()) true else {
                val q = searchQuery.trim().lowercase()
                entry.icdCode.lowercase().contains(q) ||
                        entry.diagnosis.lowercase().contains(q) ||
                        entry.variants.any { it.condition.lowercase().contains(q) } ||
                        entry.note.lowercase().contains(q)
            }
            matchesCategory && matchesFavorites && matchesQuery
        }
    }

    LaunchedEffect(filteredList.size) { onFilteredCountChange(filteredList.size) }

    val titleStyle = MaterialTheme.typography.titleSmall.copy(
        fontSize = 14.sp * cardScale,
        lineHeight = 19.sp * cardScale
    )
    val bodyStyle = MaterialTheme.typography.bodySmall.copy(
        fontSize = 12.sp * cardScale,
        lineHeight = 16.sp * cardScale
    )
    val badgeStyle = MaterialTheme.typography.labelMedium.copy(
        fontSize = 12.sp * cardScale
    )

    Column(modifier = Modifier.fillMaxSize().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            CompactSearchBar(value = searchQuery, onValueChange = onSearchQueryChange, placeholder = "Код МКБ-10, диагноз, операция...")
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
            item {
                FilterChip(
                    selected = onlyFavorites,
                    onClick = { onlyFavorites = !onlyFavorites },
                    leadingIcon = {
                        Icon(
                            imageVector = if (onlyFavorites) Icons.Filled.Star else Icons.Outlined.Star,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Избранное (${favoritesSnapshot.size})", maxLines = 1, style = MaterialTheme.typography.labelMedium) }
                )
            }
            items(categories) { category ->
                FilterChip(
                    selected = !onlyFavorites && selectedCategory == category,
                    onClick = {
                        onlyFavorites = false
                        selectedCategory = category
                    },
                    label = { Text(category, maxLines = 1, style = MaterialTheme.typography.labelMedium) }
                )
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 8.dp)
        ) {
            itemsIndexed(
                items = filteredList,
                key = { index, entry -> "${index}_${entry.favoriteKey}" }
            ) { _, entry ->
                val isFav = AppSettings.isFavorite(entry.favoriteKey)
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(if (compact) 9.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            IcdBadge(entry.icdCode, modifier = Modifier.weight(1f, fill = false))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = entry.category,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            IconButton(
                                onClick = { AppSettings.toggleFavorite(context, entry.favoriteKey) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = if (isFav) Icons.Filled.Star else Icons.Outlined.Star,
                                    contentDescription = if (isFav) "Убрать из избранного" else "В избранное",
                                    tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Text(text = entry.diagnosis, style = titleStyle, fontWeight = FontWeight.Bold)
                        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(horizontal = if (compact) 8.dp else 10.dp, vertical = if (compact) 4.dp else 6.dp)) {
                                entry.variants.forEachIndexed { index, variant ->
                                    if (index > 0) HorizontalDivider(modifier = Modifier.padding(vertical = if (compact) 4.dp else 6.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    val fullDiagName = if (variant.condition.isNotBlank()) "${entry.diagnosis} (${variant.condition})" else entry.diagnosis
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(text = variant.condition, style = bodyStyle, modifier = Modifier.weight(1f).padding(end = 10.dp))
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .then(
                                                    if (compareEnabled) {
                                                        Modifier.clickable {
                                                            onCompareInCalculator(
                                                                Order1657Reference(
                                                                    icd10 = entry.icdCode,
                                                                    diagnosisName = fullDiagName,
                                                                    durationLabel = variant.days
                                                                )
                                                            )
                                                        }
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = variant.days,
                                                    style = badgeStyle,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    maxLines = 1
                                                )
                                                if (compareEnabled) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                        contentDescription = "Сверить в калькуляторе",
                                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (entry.note.isNotBlank()) {
                            Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth().padding(top = 2.dp)) {
                                Icon(Icons.Default.Info, null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(15.dp).padding(top = 1.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(text = entry.note, style = bodyStyle, color = MaterialTheme.colorScheme.tertiary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Dispensary1201Tab(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    expandedKey: String?,
    onExpandedKeyChange: (String?) -> Unit,
    onFilteredCountChange: (Int) -> Unit,
    onNavigateTo1657: (String) -> Unit
) {
    val compact = AppSettings.compactCards
    val cardScale = AppSettings.cardFontSize.cardTextScaleFactor
    val favoritesSnapshot = AppSettings.favoriteKeys.toSet()
    var selectedChapter by remember { mutableStateOf("Все") }
    var onlyFavorites by remember { mutableStateOf(false) }

    val allEntries = VnCalculatorEngine.order1201Directory
    val chapters = remember(allEntries) { listOf("Все") + allEntries.map { it.chapter }.distinct().sorted() }

    val filteredList = remember(allEntries, searchQuery, selectedChapter, onlyFavorites, favoritesSnapshot) {
        allEntries.filter { entry ->
            val matchesChapter = selectedChapter == "Все" || entry.chapter == selectedChapter
            val matchesFavorites = !onlyFavorites || favoritesSnapshot.contains(entry.favoriteKey)
            val matchesQuery = if (searchQuery.isBlank()) true else {
                val q = searchQuery.trim().lowercase()
                entry.icdCode.lowercase().contains(q) ||
                        entry.diagnosis.lowercase().contains(q) ||
                        entry.specialistsAndTerm.lowercase().contains(q) ||
                        entry.mandatoryExams.any { it.lowercase().contains(q) } ||
                        entry.byIndication.lowercase().contains(q) ||
                        entry.populationType.lowercase().contains(q)
            }
            matchesChapter && matchesFavorites && matchesQuery
        }
    }

    LaunchedEffect(filteredList.size) { onFilteredCountChange(filteredList.size) }

    Column(modifier = Modifier.fillMaxSize().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            CompactSearchBar(value = searchQuery, onValueChange = onSearchQueryChange, placeholder = "МКБ-10, диагноз, врач, анализ...")
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
            item {
                FilterChip(
                    selected = onlyFavorites,
                    onClick = { onlyFavorites = !onlyFavorites },
                    leadingIcon = {
                        Icon(
                            imageVector = if (onlyFavorites) Icons.Filled.Star else Icons.Outlined.Star,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Избранное (${favoritesSnapshot.size})", maxLines = 1, style = MaterialTheme.typography.labelMedium) }
                )
            }
            items(chapters) { chapter ->
                FilterChip(
                    selected = !onlyFavorites && selectedChapter == chapter,
                    onClick = {
                        onlyFavorites = false
                        selectedChapter = chapter
                    },
                    label = { Text(chapter, maxLines = 1, style = MaterialTheme.typography.labelMedium) }
                )
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 8.dp)
        ) {
            itemsIndexed(
                items = filteredList,
                key = { index, entry -> "${index}_${entry.favoriteKey}" }
            ) { _, entry ->
                val isExpanded = expandedKey == entry.favoriteKey
                ExpandableDispensaryCard(
                    entry = entry,
                    expanded = isExpanded,
                    cardScale = cardScale,
                    onToggleExpand = {
                        onExpandedKeyChange(if (isExpanded) null else entry.favoriteKey)
                    },
                    onNavigateTo1657 = onNavigateTo1657
                )
            }
        }
    }
}

private fun copyEntryToClipboard(context: Context, entry: DispensaryEntry) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    val clip = ClipData.newPlainText("Динамическое наблюдение", entry.toClipboardText())
    clipboard?.setPrimaryClip(clip)
    Toast.makeText(context, "Карточка скопирована", Toast.LENGTH_SHORT).show()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpandableDispensaryCard(
    entry: DispensaryEntry,
    expanded: Boolean,
    cardScale: Float,
    onToggleExpand: () -> Unit,
    onNavigateTo1657: (String) -> Unit
) {
    val context = LocalContext.current
    val animMode = AppSettings.animationMode
    val compact = AppSettings.compactCards
    val isFav = AppSettings.isFavorite(entry.favoriteKey)

    val titleStyle = MaterialTheme.typography.titleSmall.copy(
        fontSize = 14.sp * cardScale,
        lineHeight = 19.sp * cardScale
    )
    val bodyStyle = MaterialTheme.typography.bodySmall.copy(
        fontSize = 12.sp * cardScale,
        lineHeight = 16.sp * cardScale
    )

    ElevatedCard(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onToggleExpand)) {
        Column(modifier = Modifier.padding(if (compact) 9.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                FlowRow(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    IcdBadge(entry.icdCode)
                    Surface(
                        color = when (entry.populationType) {
                            "Дети <18" -> MaterialTheme.colorScheme.tertiaryContainer
                            "Взрослые и Дети" -> MaterialTheme.colorScheme.secondaryContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            entry.populationType,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                            fontWeight = FontWeight.SemiBold,
                            color = when (entry.populationType) {
                                "Дети <18" -> MaterialTheme.colorScheme.onTertiaryContainer
                                "Взрослые и Дети" -> MaterialTheme.colorScheme.onSecondaryContainer
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Text(
                        text = entry.chapter,
                        modifier = Modifier.align(Alignment.CenterVertically),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { AppSettings.toggleFavorite(context, entry.favoriteKey) },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = if (isFav) Icons.Filled.Star else Icons.Outlined.Star,
                            contentDescription = if (isFav) "Убрать из избранного" else "В избранное",
                            tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 2.dp)
                    )
                }
            }
            Text(
                text = entry.diagnosis,
                style = titleStyle,
                fontWeight = FontWeight.Bold,
                maxLines = if (!expanded && compact) 2 else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis
            )

            if (!expanded && !compact) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Person, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(entry.shortObserver, style = bodyStyle, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            val expandedContent: @Composable () -> Unit = {
                Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider()
                    if (entry.specialistsAndTerm.isNotBlank()) {
                        Surface(color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Person, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Наблюдение и сроки учета:", style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                                Text(entry.specialistsAndTerm, style = bodyStyle, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                        }
                    }
                    if (entry.mandatoryExams.isNotEmpty()) {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Перечень и кратность обследований:", style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                entry.mandatoryExams.forEach { exam ->
                                    Row(verticalAlignment = Alignment.Top) {
                                        Text("• ", style = bodyStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                        Text(exam, style = bodyStyle)
                                    }
                                }
                            }
                        }
                    }
                    if (entry.byIndication.isNotBlank()) {
                        Surface(color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Клинические протоколы (дополнения):", style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
                                Text(entry.byIndication, style = bodyStyle, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { copyEntryToClipboard(context, entry) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Скопировать текст", style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale), fontWeight = FontWeight.SemiBold)
                        }
                        if (entry.linkedIcd1657.isNotBlank()) {
                            TextButton(onClick = { onNavigateTo1657(entry.linkedIcd1657) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                                Text("Сроки ВН по № 1657", style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale), fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            if (animMode == AnimationMode.OFF) {
                if (expanded) expandedContent()
            } else {
                AnimatedVisibility(
                    visible = expanded,
                    enter = expandVertically(tween(animMode.durationMs, easing = FastOutSlowInEasing)) + fadeIn(tween(animMode.durationMs)),
                    exit = shrinkVertically(tween((animMode.durationMs * 0.85f).toInt(), easing = FastOutSlowInEasing)) + fadeOut(tween((animMode.durationMs * 0.85f).toInt()))
                ) { expandedContent() }
            }
        }
    }
}

@Composable
private fun CompactSearchBar(value: String, onValueChange: (String) -> Unit, placeholder: String) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth(0.92f).height(42.dp)) {
        Row(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                BasicTextField(value = value, onValueChange = onValueChange, singleLine = true, textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface), cursorBrush = SolidColor(MaterialTheme.colorScheme.primary), modifier = Modifier.fillMaxWidth())
            }
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }, modifier = Modifier.size(24.dp)) { Icon(Icons.Default.Clear, "Очистить", modifier = Modifier.size(16.dp)) }
            }
        }
    }
}

@Composable
private fun IcdBadge(code: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(6.dp)) {
        Text(code, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}
