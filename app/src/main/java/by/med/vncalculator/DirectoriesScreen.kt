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
    val favorites1657Count = remember(favoritesSnapshot) {
        VnCalculatorEngine.order1657Directory.count { favoritesSnapshot.contains(it.favoriteKey) }
    }

    var selectedCategory by remember { mutableStateOf("Все") }
    var onlyFavorites by remember { mutableStateOf(false) }

    val categories = remember { listOf("Все") + VnCalculatorEngine.order1657Directory.map { it.category }.distinct() }

    val filteredList = remember(searchQuery, selectedCategory, onlyFavorites, favoritesSnapshot) {
        VnCalculatorEngine.order1657Directory.filter { entry ->
            val matchesCategory = selectedCategory == "Все" || entry.category == selectedCategory
            val matchesFavorites = !onlyFavorites || favoritesSnapshot.contains(entry.favoriteKey)
            val matchesQuery = if (searchQuery.isBlank()) true else {
                val q = searchQuery.trim().lowercase()
                val icdTokens = entry.icdCode.split(",", ";").map { it.trim() }.filter { it.isNotEmpty() }
                matchesIcd10Query(icdTokens, searchQuery) ||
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
        fontSize = 15.sp * cardScale,
        lineHeight = 20.sp * cardScale
    )
    val bodyStyle = MaterialTheme.typography.bodySmall.copy(
        fontSize = 12.5.sp * cardScale,
        lineHeight = 17.sp * cardScale
    )
    val badgeStyle = MaterialTheme.typography.labelMedium.copy(
        fontSize = 12.sp * cardScale
    )

    Column(
        modifier = Modifier.fillMaxSize().padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            CompactSearchBar(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = "Код МКБ-10, диагноз, операция..."
            )
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 12.dp)
        ) {
            item {
                DirectoryPillFilter(
                    text = "Избранное ($favorites1657Count)",
                    selected = onlyFavorites,
                    onClick = { onlyFavorites = !onlyFavorites },
                    cardScale = cardScale,
                    leadingIcon = {
                        Icon(
                            imageVector = if (onlyFavorites) Icons.Filled.Star else Icons.Outlined.Star,
                            contentDescription = null,
                            tint = if (onlyFavorites) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
            }
            items(categories) { category ->
                DirectoryPillFilter(
                    text = category,
                    selected = !onlyFavorites && selectedCategory == category,
                    onClick = {
                        onlyFavorites = false
                        selectedCategory = category
                    },
                    cardScale = cardScale
                )
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 12.dp),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 16.dp)
        ) {
            itemsIndexed(
                items = filteredList,
                key = { index, entry -> "${index}_${entry.favoriteKey}" }
            ) { _, entry ->
                val isFav = AppSettings.isFavorite(entry.favoriteKey)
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
                        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IcdBadge(entry.icdCode, cardScale = cardScale, modifier = Modifier.weight(1f, fill = false))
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
                        Text(
                            text = entry.diagnosis,
                            style = titleStyle,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(
                                    horizontal = if (compact) 10.dp else 12.dp,
                                    vertical = if (compact) 6.dp else 8.dp
                                )
                            ) {
                                entry.variants.forEachIndexed { index, variant ->
                                    if (index > 0) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(vertical = if (compact) 5.dp else 7.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                        )
                                    }
                                    val fullDiagName = if (variant.condition.isNotBlank()) "${entry.diagnosis} (${variant.condition})" else entry.diagnosis
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = variant.condition,
                                            style = bodyStyle,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f).padding(end = 10.dp)
                                        )
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .then(
                                                    if (compareEnabled) {
                                                        Modifier.clickable(
                                                            interactionSource = remember { MutableInteractionSource() },
                                                            indication = null
                                                        ) {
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
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = variant.days,
                                                    style = badgeStyle,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1
                                                )
                                                if (compareEnabled) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                        contentDescription = "Сверить в калькуляторе",
                                                        tint = MaterialTheme.colorScheme.primary,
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
                            Row(
                                verticalAlignment = Alignment.Top,
                                modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(15.dp).padding(top = 2.dp)
                                )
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
    val favorites1201Count = remember(allEntries, favoritesSnapshot) {
        allEntries.count { favoritesSnapshot.contains(it.favoriteKey) }
    }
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
                        entry.populationType.lowercase().contains(q) ||
                        entry.regulatoryRef.lowercase().contains(q)
            }
            matchesChapter && matchesFavorites && matchesQuery
        }
    }

    LaunchedEffect(filteredList.size) { onFilteredCountChange(filteredList.size) }

    Column(
        modifier = Modifier.fillMaxSize().padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            CompactSearchBar(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = "МКБ-10, диагноз, врач, анализ..."
            )
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 12.dp)
        ) {
            item {
                DirectoryPillFilter(
                    text = "Избранное ($favorites1201Count)",
                    selected = onlyFavorites,
                    onClick = { onlyFavorites = !onlyFavorites },
                    cardScale = cardScale,
                    leadingIcon = {
                        Icon(
                            imageVector = if (onlyFavorites) Icons.Filled.Star else Icons.Outlined.Star,
                            contentDescription = null,
                            tint = if (onlyFavorites) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
            }
            items(chapters) { chapter ->
                DirectoryPillFilter(
                    text = chapter,
                    selected = !onlyFavorites && selectedChapter == chapter,
                    onClick = {
                        onlyFavorites = false
                        selectedChapter = chapter
                    },
                    cardScale = cardScale
                )
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 12.dp),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 16.dp)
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
        fontSize = 15.sp * cardScale,
        lineHeight = 20.sp * cardScale
    )
    val bodyStyle = MaterialTheme.typography.bodySmall.copy(
        fontSize = 12.5.sp * cardScale,
        lineHeight = 17.5.sp * cardScale
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 2.dp,
        border = BorderStroke(
            width = 1.dp,
            color = if (expanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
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
                modifier = Modifier
                    .weight(1f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onToggleExpand
                    )
                    .padding(if (compact) 12.dp else 14.dp),
                verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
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
                    IcdBadge(entry.icdCode, cardScale = cardScale)
                    Surface(
                        color = when (entry.populationType) {
                            "Дети <18" -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f)
                            "Взрослые и Дети" -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            entry.populationType,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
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
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = if (!expanded && compact) 2 else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis
            )

            if (entry.regulatoryRef.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = entry.regulatoryRef,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp * cardScale,
                            lineHeight = 14.5.sp * cardScale
                        ),
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = if (expanded) Int.MAX_VALUE else 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!expanded && !compact) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Person, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = entry.shortObserver,
                        style = bodyStyle,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            val expandedContent: @Composable () -> Unit = {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                    if (entry.specialistsAndTerm.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Person, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Наблюдение и сроки учета:",
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(entry.specialistsAndTerm, style = bodyStyle, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                    if (entry.mandatoryExams.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Перечень и кратность обследований:",
                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                entry.mandatoryExams.forEach { exam ->
                                    Row(verticalAlignment = Alignment.Top) {
                                        Text("• ", style = bodyStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                        Text(exam, style = bodyStyle, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                        }
                    }
                    if (entry.byIndication.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "Клинические протоколы (дополнения):",
                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                                Text(entry.byIndication, style = bodyStyle, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = { copyEntryToClipboard(context, entry) },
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
                        if (entry.linkedIcd1657.isNotBlank()) {
                            FilledTonalButton(
                                onClick = { onNavigateTo1657(entry.linkedIcd1657) },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "Сроки ВН № 1657",
                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale),
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, modifier = Modifier.size(15.dp))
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
}

@Composable
private fun DirectoryPillFilter(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    cardScale: Float,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier
            .heightIn(min = 36.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        ) {
            if (leadingIcon != null) {
                leadingIcon()
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp * cardScale),
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun CompactSearchBar(value: String, onValueChange: (String) -> Unit, placeholder: String) {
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

@Composable
private fun IcdBadge(code: String, cardScale: Float = 1f, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = code,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp * cardScale),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}
