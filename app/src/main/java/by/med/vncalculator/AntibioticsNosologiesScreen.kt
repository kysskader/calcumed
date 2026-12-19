package by.med.vncalculator

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AntibioticsNosologiesSection(
    db: AntibioticsKnowledgeBase,
    searchQuery: String,
    compact: Boolean,
    cardScale: Float,
    animMode: AnimationMode,
    titleStyle: TextStyle,
    bodyStyle: TextStyle
) {
    val context = LocalContext.current
    var populationFilter by remember { mutableStateOf("Все") }
    var favoritesOnly by remember { mutableStateOf(false) }

    val combinedList = remember(db) {
        val n = db.nosologies.map {
            CombinedAbxEntry(it.id, true, it.name, it.icd10Codes, it.population, it.probablePathogens, nosology = it)
        }
        val a = db.antifungals.map {
            CombinedAbxEntry(it.id, false, it.infection, it.icd10Codes, "all", it.pathogens, antifungal = it)
        }
        n + a
    }

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 12.dp)
    ) {
        item {
            NosologyPillFilter(
                text = "Избранное",
                selected = favoritesOnly,
                onClick = { favoritesOnly = !favoritesOnly },
                cardScale = cardScale,
                leadingIcon = {
                    Icon(
                        imageVector = if (favoritesOnly) Icons.Filled.Star else Icons.Outlined.Star,
                        contentDescription = null,
                        tint = if (favoritesOnly) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            )
        }
        val pops = listOf("Все", "Взрослые", "Дети")
        items(count = pops.size) { index ->
            val pop = pops[index]
            NosologyPillFilter(
                text = pop,
                selected = populationFilter == pop,
                onClick = { populationFilter = pop },
                cardScale = cardScale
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
        verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 12.dp),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 16.dp)
    ) {
        items(count = filteredNos.size, key = { index -> filteredNos[index].id }) { index ->
            val item = filteredNos[index]
            var isExpanded by rememberSaveable { mutableStateOf(false) }
            val isFav = favSnapshot.contains(item.favoriteKey)
            var activeVariantIndex by rememberSaveable { mutableIntStateOf(0) }
            var variantDropdownExpanded by remember { mutableStateOf(false) }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                shadowElevation = 2.dp,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isExpanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(if (compact) 12.dp else 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .noRippleClickable { isExpanded = !isExpanded },
                        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = item.codes.joinToString(", "),
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp * cardScale),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = when (item.population) {
                                        "children" -> "Дети"
                                        "adults" -> "Взрослые"
                                        else -> "Взрослые и дети"
                                    },
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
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
                        style = titleStyle.copy(
                            fontSize = 15.sp * cardScale,
                            lineHeight = 20.sp * cardScale
                        ),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = if (!isExpanded && compact) 2 else Int.MAX_VALUE,
                        overflow = TextOverflow.Ellipsis
                    )
                    }

                    val expandedContent: @Composable () -> Unit = {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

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
                                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text(
                                            text = "Вариант / тяжесть",
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp * cardScale),
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Box(modifier = Modifier.fillMaxWidth()) {
                                            Surface(
                                                onClick = { variantDropdownExpanded = !variantDropdownExpanded },
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (variantDropdownExpanded) MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 44.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = currentLabel,
                                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp * cardScale),
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f).padding(end = 6.dp)
                                                    )
                                                    Icon(
                                                        imageVector = if (variantDropdownExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            DropdownMenu(
                                                expanded = variantDropdownExpanded,
                                                onDismissRequest = { variantDropdownExpanded = false },
                                                modifier = Modifier.fillMaxWidth(0.84f)
                                            ) {
                                                repeat(nos.variants.size) { vIdx ->
                                                    if (vIdx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                                    DropdownMenuItem(
                                                        text = {
                                                            Text(
                                                                text = nos.variants[vIdx].severityOrProfile,
                                                                fontWeight = if (vIdx == activeVariantIndex) FontWeight.Bold else FontWeight.Normal
                                                            )
                                                        },
                                                        onClick = {
                                                            activeVariantIndex = vIdx
                                                            variantDropdownExpanded = false
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                val activeV = nos.variants.getOrNull(activeVariantIndex)
                                if (activeV != null) {
                                    if (nos.variants.size == 1 && activeV.severityOrProfile.isNotBlank()) {
                                        Text(
                                            text = activeV.severityOrProfile,
                                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp * cardScale),
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f),
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = "Стартовая эмпирическая терапия",
                                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale),
                                                fontWeight = FontWeight.Bold,
                                                fontStyle = FontStyle.Italic,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = activeV.empiricalFirstLine,
                                                style = bodyStyle.copy(lineHeight = 17.5.sp * cardScale),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }

                                    if (activeV.betaLactamAllergyOrAlternative.isNotBlank() || activeV.stepDownOral.isNotBlank()) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                if (activeV.betaLactamAllergyOrAlternative.isNotBlank()) {
                                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                        Text(
                                                            text = "Альтернатива / аллергия на бета-лактамы",
                                                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale),
                                                            fontWeight = FontWeight.Bold,
                                                            fontStyle = FontStyle.Italic,
                                                            color = MaterialTheme.colorScheme.secondary
                                                        )
                                                        Text(activeV.betaLactamAllergyOrAlternative, style = bodyStyle)
                                                    }
                                                }
                                                if (activeV.betaLactamAllergyOrAlternative.isNotBlank() && activeV.stepDownOral.isNotBlank()) {
                                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                                }
                                                if (activeV.stepDownOral.isNotBlank()) {
                                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                        Text(
                                                            text = "Ступенчатый переход внутривенно → внутрь",
                                                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale),
                                                            fontWeight = FontWeight.Bold,
                                                            fontStyle = FontStyle.Italic,
                                                            color = MaterialTheme.colorScheme.tertiary
                                                        )
                                                        Text(activeV.stepDownOral, style = bodyStyle)
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        FilledTonalButton(
                                            onClick = {
                                                val txt = "Диагноз: ${item.title} (${activeV.severityOrProfile})\nНазначение: ${activeV.diaryTemplate}"
                                                copyAssignmentText(context, "Назначение", txt)
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = "Скопировать назначение",
                                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale),
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                                if (nos.sourceProtocol.isNotBlank()) {
                                    Text(
                                        text = "Источник: ${nos.sourceProtocol}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                                        fontStyle = FontStyle.Italic,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else if (item.antifungal != null) {
                                val af = item.antifungal
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = buildAnnotatedString {
                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)) {
                                                append("1-я линия:\n")
                                            }
                                            append(af.firstLine)
                                        },
                                        modifier = Modifier.padding(12.dp),
                                        style = bodyStyle.copy(lineHeight = 17.5.sp * cardScale),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (af.alternatives.isNotBlank()) {
                                    Text(
                                        text = buildAnnotatedString {
                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)) {
                                                append("Альтернативы:\n")
                                            }
                                            append(af.alternatives)
                                        },
                                        style = bodyStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (af.notes.isNotBlank()) {
                                    Text(
                                        text = af.notes,
                                        style = bodyStyle,
                                        fontStyle = FontStyle.Italic,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                                if (af.source.isNotBlank()) {
                                    Text(
                                        text = "Источник: ${af.source}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                                        fontStyle = FontStyle.Italic,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                val afCopy = "Противогрибковая терапия (${af.infection}):\n1-я линия: ${af.firstLine}\n${af.notes}"
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    FilledTonalButton(
                                        onClick = { copyAssignmentText(context, "Антимикотики", afCopy) },
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Скопировать назначение",
                                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale),
                                            fontWeight = FontWeight.SemiBold
                                        )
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

@Composable
private fun NosologyPillFilter(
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
            .noRippleClickable(onClick)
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
