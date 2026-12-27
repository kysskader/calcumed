package by.med.vncalculator

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class FavoriteDisplayItem(
    val key: String,
    val title: String,
    val subtitle: String,
    val onOpen: () -> Unit
)

@Composable
fun FavoritesScreen(
    onOpenProtocol: (String) -> Unit,
    onOpenCalculator: (String) -> Unit,
    onOpen1657: (String) -> Unit,
    onOpen1201: (String) -> Unit,
    onOpenAntibiotic: (String) -> Unit
) {
    val context = LocalContext.current
    val cardScale = AppSettings.cardFontSize.cardTextScaleFactor
    val animMode = AppSettings.animationMode
    val compact = AppSettings.compactCards
    var searchQuery by remember { mutableStateOf("") }
    val favPrefs = remember(context) { context.getSharedPreferences("favorites_ui_prefs", Context.MODE_PRIVATE) }
    var isCardsMode by remember { mutableStateOf(favPrefs.getBoolean("cards_mode", false)) }
    val favSnapshot = AppSettings.favoriteKeys.toList()

    val repo = remember(context) { ClinicalProtocolsRepository(context) }
    var protoTitles by remember { mutableStateOf<Map<String, Pair<String, String>>>(emptyMap()) }
    val protoIds = remember(favSnapshot) {
        favSnapshot.filter { it.startsWith("clinical_proto_") }.map { it.removePrefix("clinical_proto_") }
    }
    LaunchedEffect(protoIds) {
        if (protoIds.isEmpty()) {
            protoTitles = emptyMap()
        } else {
            protoTitles = withContext(Dispatchers.IO) {
                val map = mutableMapOf<String, Pair<String, String>>()
                protoIds.forEach { pid ->
                    runCatching {
                        repo.getProtocolSummary(pid)?.let { p ->
                            map[pid] = p.title to listOf(p.category, p.decreeNumber.takeIf { it.isNotBlank() }?.let { "№ $it" }).filterNotNull().filter { it.isNotBlank() }.joinToString(" • ")
                        }
                    }
                }
                map
            }
        }
    }

    val groups = remember(favSnapshot, protoTitles) {
        val protoItems = protoIds.mapNotNull { pid ->
            val info = protoTitles[pid]
            val title = info?.first ?: "Протокол ($pid)"
            val sub = info?.second ?: "Клинический протокол МЗ РБ"
            FavoriteDisplayItem("clinical_proto_$pid", title, sub) { onOpenProtocol(pid) }
        }
        val calcDb = VnCalculatorEngine.medicalCalculatorsDb
        val calcItems = favSnapshot.filter { it.startsWith("med_calc_") }.mapNotNull { key ->
            val id = key.removePrefix("med_calc_")
            val c = calcDb?.formulas?.firstOrNull { it.id == id }
            FavoriteDisplayItem(key, c?.name ?: id, c?.specialty ?: "Калькулятор") { onOpenCalculator(id) }
        }
        val o1657Items = favSnapshot.filter { it.startsWith("1657|") }.map { key ->
            val parts = key.split('|')
            val icd = parts.getOrNull(1).orEmpty()
            val dx = parts.getOrNull(2).orEmpty()
            FavoriteDisplayItem(key, dx.ifBlank { icd }, if (icd.isNotBlank()) "МКБ-10: $icd" else "Сроки ВН № 1657") {
                onOpen1657(icd.ifBlank { dx })
            }
        }
        val o1201Items = favSnapshot.filter { it.startsWith("1201|") }.map { key ->
            val parts = key.split('|')
            val pop = parts.getOrNull(1).orEmpty()
            val icd = parts.getOrNull(2).orEmpty()
            val dx = parts.getOrNull(3).orEmpty()
            FavoriteDisplayItem(key, dx.ifBlank { icd }, listOf(icd.takeIf { it.isNotBlank() }?.let { "МКБ-10: $it" }, pop).filterNotNull().filter { it.isNotBlank() }.joinToString(" • ")) {
                onOpen1201(icd.ifBlank { dx })
            }
        }
        val abxDb = VnCalculatorEngine.antibioticsDb
        val abxItems = favSnapshot.filter { it.startsWith("abx|") }.map { key ->
            val parts = key.split('|')
            val kind = parts.getOrNull(1).orEmpty()
            val id = parts.getOrNull(2).orEmpty()
            if (kind == "antifungal") {
                val a = abxDb?.antifungals?.firstOrNull { it.id == id }
                FavoriteDisplayItem(key, a?.infection ?: id, "Противогрибковая терапия") { onOpenAntibiotic(a?.infection ?: "") }
            } else {
                val n = abxDb?.nosologies?.firstOrNull { it.id == id }
                FavoriteDisplayItem(key, n?.name ?: id, n?.category ?: "Антибиотикотерапия") { onOpenAntibiotic(n?.name ?: "") }
            }
        }

        listOf(
            "Клинические протоколы" to protoItems,
            "Калькуляторы и шкалы" to calcItems,
            "Сроки ВН (№ 1657)" to o1657Items,
            "Наблюдение (№ 1201)" to o1201Items,
            "Антибиотики (№ 522)" to abxItems
        ).filter { it.second.isNotEmpty() }
    }

    val q = searchQuery.trim().lowercase()
    val filteredGroups = remember(groups, q) {
        if (q.isBlank()) groups
        else groups.mapNotNull { (title, items) ->
            val matched = items.filter {
                it.title.lowercase().contains(q) || it.subtitle.lowercase().contains(q)
            }
            if (matched.isEmpty()) null else title to matched
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            ModuleSearchBar(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = "Поиск по всему избранному..."
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.End
        ) {
            ClinicalSegmentedTrack(
                options = listOf("Список", "Карточки"),
                selectedIndex = if (isCardsMode) 1 else 0,
                onSelect = { idx ->
                    val next = idx == 1
                    isCardsMode = next
                    favPrefs.edit().putBoolean("cards_mode", next).apply()
                },
                cardScale = cardScale,
                modifier = Modifier.width(176.dp)
            )
        }

        if (filteredGroups.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = if (groups.isEmpty()) "В избранном пока пусто.\nНажимайте ☆ на протоколах, калькуляторах, диагнозах № 1657/1201 и схемах антибиотиков."
                    else "По запросу «${searchQuery.trim()}» ничего не найдено.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            val expandedMap = remember { mutableStateMapOf<String, Boolean>() }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                itemsIndexed(filteredGroups, key = { _, it -> "fav_grp_${it.first}" }) { index, (groupTitle, items) ->
                    val expanded = expandedMap[groupTitle] ?: true
                    IosAccordionCard(
                        title = groupTitle,
                        expanded = expanded,
                        onToggle = { expandedMap[groupTitle] = !expanded },
                        animMode = animMode,
                        cardScale = cardScale,
                        trailingLabel = "${items.size}",
                        compact = compact,
                        groupPosition = ClinicalGroupPosition.of(index, filteredGroups.size)
                    ) {
                        if (isCardsMode) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items.chunked(2).forEach { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowItems.forEach { item ->
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                                border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clickable { item.onOpen() }
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.Top
                                                    ) {
                                                        Text(
                                                            text = item.title,
                                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.6.sp * cardScale, lineHeight = 16.5.sp * cardScale),
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f).padding(end = 4.dp)
                                                        )
                                                        Icon(
                                                            imageVector = Icons.Filled.Star,
                                                            contentDescription = "Убрать из избранного",
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier
                                                                .size(18.dp)
                                                                .clickable { AppSettings.toggleFavorite(context, item.key) }
                                                        )
                                                    }
                                                    if (item.subtitle.isNotBlank()) {
                                                        Text(
                                                            text = item.subtitle,
                                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.6.sp * cardScale),
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        if (rowItems.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        } else {
                            Column {
                                items.forEachIndexed { idx, item ->
                                    if (idx > 0) {
                                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { item.onOpen() }
                                            .padding(vertical = 8.dp, horizontal = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp * cardScale),
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (item.subtitle.isNotBlank()) {
                                                Text(
                                                    text = item.subtitle,
                                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp * cardScale),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { AppSettings.toggleFavorite(context, item.key) },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Star,
                                                contentDescription = "Убрать из избранного",
                                                tint = MaterialTheme.colorScheme.primary,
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
