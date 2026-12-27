package by.med.vncalculator

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ProtocolAudienceFilter(val label: String) {
    ALL("Все"),
    ADULTS("Взрослые"),
    CHILDREN("Дети")
}

class ClinicalProtocolsUiState {
    var searchQuery by mutableStateOf("")
    var showFavoritesOnly by mutableStateOf(false)
    var selectedSpecialty by mutableStateOf<String?>(null)
    var openedProtocol by mutableStateOf<ClinicalProtocolSummary?>(null)
    var totalProtocolCount by mutableIntStateOf(411)
    var readerFontOffset by mutableFloatStateOf(0f) // -0.15f .. +0.35f локальный масштаб шрифта в ридере
    var isProtocolFullscreen by mutableStateOf(false)
}

private const val PROTO_FAV_PREFIX = "clinical_proto_"
private const val RECENT_PREFS_NAME = "clinical_protocols_ui_prefs"
private const val KEY_RECENT_IDS = "recent_protocol_ids"
private const val MAX_RECENT_PROTOCOLS = 6

private val ICD_INLINE_REGEX = Regex("\\b[A-Z]\\d{2}(?:\\.\\d{1,2})?(?:\\s*[-–—]\\s*[A-Z]?\\d{2}(?:\\.\\d{1,2})?)?\\b")
private val NUMBERED_ITEM_REGEX = Regex("^(\\d{1,3}\\.(?:\\d{1,2}\\.)?)\\s+")
private val SUB_ITEM_REGEX = Regex("^([а-яa-z]\\)|[-–—•*])\\s+")
private val NOTE_CALLOUT_REGEX = Regex("^(Примечани[ея]|Внимание|Важно)(?:\\s*[:.\\-–—]|$)", RegexOption.IGNORE_CASE)
private val TABLE_OR_NOTE_REGEX = Regex("^(Таблица\\s+\\d+|Приложение(?:\\s+\\d+)?|ГЛАВА\\s+\\d+)\\b", RegexOption.IGNORE_CASE)
private val TRAILING_ABBR_REGEX = Regex("(?:^|\\s)(г|гг|др|т\\.д|т\\.п|см|им|ст|мл|мг|мкг|кг|сут|мин|ч|табл|капс|п|пп|рис|табл|утв|ред|доп|введ|р-р|в/в|в/м)\\.$", RegexOption.IGNORE_CASE)
private val SHORT_COLON_LABEL_REGEX = Regex("^((?:\\d{1,3}\\.(?:\\d{1,2}\\.)?\\s+)?[А-ЯЁA-Z][^:;,.\\n]{2,36}:)\\s+")
private val MD_TABLE_SEP_CELL_REGEX = Regex("^:?-{2,}:?$")

// МНН и характерные фармакологические суффиксы лекарственных препаратов для выделения курсивом
private val DRUG_ITALIC_REGEX = Regex(
    "(?<![А-Яа-яЁёA-Za-z])(?:" +
        "[а-яё]{3,}(?:циллин|мицин|флоксацин|коназол|пенем|бактам|спорин|празол|сартан|статин|прил|олол|дипин|парин|ксабан|тидин|сетрон|триптан|зепам|филлин|глифлозин|глиптин|глутид|золон|метазон|коксиб|фенак|профен|каин|маб|ниб|вир)[а-яё]{0,3}|" +
        "пропофол|фентанил|морфин|тримеперидин|трамадол|кеторолак|парацетамол|метамизол|аспирин|ацетилсалицилов[а-яё]+|варфарин|гепарин|фондапаринукс|клопидогрел|тикагрелор|прасугрел|" +
        "метронидазол|доксициклин|цефтриаксон|цефотаксим|цефтазидим|цефепим|цефазолин|цефуроксим|амикацин|гентамицин|ванкомицин|линезолид|колистин|рифампицин|изониазид|этамбутол|пиразинамид|" +
        "метформин|инсулин|левотироксин|тиамазол|метотрексат|лефлуномид|сульфасалазин|гидроксихлорохин|азатиоприн|микофенолат|такролимус|пимекролимус|кальципотриол|ацитретин|" +
        "будесонид|флутиказон|беклометазон|сальбутамол|фенотерол|формотерол|салметерол|ипратропи[а-яё]+|тиотропи[а-яё]+|монтелукаст|амброксол|ацетилцистеин|" +
        "адреналин|эпинефрин|норадреналин|норэпинефрин|добутамин|допамин|атропин|амиодарон|дигоксин|верапамил|дилтиазем|нитроглицерин|изосорбид|фуросемид|торасемид|спиронолактон|эплеренон|индапамид|гидрохлоротиазид|" +
        "дифенгидрамин|хлоропирамин|цетиризин|лоратадин|дезлоратадин|фексофенадин|фамотидин|метоклопрамид|домперидон|лоперамид|месалазин|урсодезоксихолев[а-яё]+|" +
        "гидрокортизон|клобетазол|мометазон|метилпреднизолон|дексаметазон|преднизолон|циклофосфамид|цисплатин|карбоплатин|оксалиплатин|паклитаксел|доцетаксел|доксорубицин|фторурацил|капецитабин|гемцитабин|" +
        "габапентин|прегабалин|карбамазепин|вальпро[а-яё]+|ламотриджин|леветирацетам|топирамат|леводопа|сертралин|флуоксетин|эсциталопрам|венлафаксин|дулоксетин|амитриптилин|галоперидол|рисперидон|оланзапин|кветиапин" +
        ")[а-яё]{0,3}(?![А-Яа-яЁёA-Za-z])",
    RegexOption.IGNORE_CASE
)

private fun normalizeHeadingForCompare(s: String): String =
    s.lowercase().replace('ё', 'е').replace(Regex("[^а-яa-z0-9]+"), " ").trim()

private fun isMarkdownTableLine(line: String): Boolean =
    line.length >= 5 && line.startsWith("|") && line.endsWith("|") && line.count { it == '|' } >= 3

/**
 * Разбивает сверхдлинные монолитные строки (без переносов из исходных PDF)
 * на отдельные логические строки по точкам с запятой, маркерам списков и нумерованным пунктам.
 */
private fun expandLongUnbrokenLine(line: String): List<String> {
    if (line.length <= 260 || isMarkdownTableLine(line)) return listOf(line)
    val step1 = line
        .replace(Regex("\\s+([•▪●])\\s+"), "\n$1 ")
        .replace(Regex(";\\s+(?=[а-яa-z0-9«(])"), ";\n")
        .replace(Regex("(?<=[.;])\\s+(?=\\d{1,3}\\.\\s+[А-ЯЁ])"), "\n")
    return step1.lines().map { it.trim() }.filter { it.isNotEmpty() }
}

/**
 * Аккуратно собирает текст раздела в читаемые блоки для экрана смартфона:
 * - сохраняет структурированные таблицы (| col1 | col2 |) как отдельные блоки BlockKind.TABLE;
 * - склеивает только искусственные PDF-переносы посреди предложения;
 * - сохраняет переносы после «;» и «:», на границах абзацев и в списках;
 * - убирает случайный дубль заголовка главы в первой строке раздела.
 */
private fun formatSectionIntoBlocks(rawContent: String, sectionTitle: String = ""): List<FormattedBlock> {
    val rawLines = rawContent.lines().flatMap { rawLine ->
        val t = rawLine.trim()
        if (t.isEmpty()) listOf("") else expandLongUnbrokenLine(t)
    }
    val blocks = ArrayList<FormattedBlock>()
    val buf = StringBuilder()
    val tableBuf = ArrayList<String>()
    var lastLineEndedSentence = false

    fun flushTable() {
        if (tableBuf.size >= 2) {
            blocks.add(FormattedBlock(BlockKind.TABLE, tableBuf.joinToString("\n")))
        } else if (tableBuf.size == 1) {
            blocks.add(FormattedBlock(BlockKind.BODY, tableBuf[0]))
        }
        tableBuf.clear()
    }

    fun flushBuf() {
        val s = buf.toString().trim()
        if (s.isNotEmpty()) {
            val kind = when {
                s.all { it == '_' || it == '-' || it == '—' } && s.length >= 3 -> BlockKind.DIVIDER
                NOTE_CALLOUT_REGEX.containsMatchIn(s) -> BlockKind.NOTE_CALLOUT
                TABLE_OR_NOTE_REGEX.containsMatchIn(s) && s.length < 140 -> BlockKind.SUBHEADER
                NUMBERED_ITEM_REGEX.containsMatchIn(s) -> BlockKind.NUMBERED_POINT
                SUB_ITEM_REGEX.containsMatchIn(s) -> BlockKind.BULLET_POINT
                s.endsWith(":") && s.length <= 105 && !s.contains(". ") -> BlockKind.LIST_HEADER
                else -> BlockKind.BODY
            }
            blocks.add(FormattedBlock(kind, s))
        }
        buf.clear()
        lastLineEndedSentence = false
    }

    for (line in rawLines) {
        if (line.isEmpty()) {
            flushTable()
            flushBuf()
            continue
        }
        if (isMarkdownTableLine(line)) {
            flushBuf()
            tableBuf.add(line)
            continue
        } else if (tableBuf.isNotEmpty()) {
            flushTable()
        }

        if (line.startsWith("[IMG]")) {
            flushTable()
            flushBuf()
            val imgFile = line.removePrefix("[IMG]").trim()
            if (imgFile.isNotEmpty()) {
                blocks.add(FormattedBlock(BlockKind.IMAGE, imgFile))
            }
            continue
        }
        if (line.startsWith("[STEP]")) {
            flushTable()
            flushBuf()
            val stepBody = line.removePrefix("[STEP]").trim()
            if (stepBody.isNotEmpty()) {
                blocks.add(FormattedBlock(BlockKind.FLOW_STEP, stepBody))
            }
            continue
        }
        if (line == "[ARROW]") {
            flushTable()
            flushBuf()
            blocks.add(FormattedBlock(BlockKind.FLOW_ARROW, "↓"))
            continue
        }

        if (line.all { it == '_' || it == '-' || it == '—' } && line.length >= 3) {
            flushBuf()
            blocks.add(FormattedBlock(BlockKind.DIVIDER, ""))
            continue
        }

        val startsNewBlock = NUMBERED_ITEM_REGEX.containsMatchIn(line) ||
            SUB_ITEM_REGEX.containsMatchIn(line) ||
            NOTE_CALLOUT_REGEX.containsMatchIn(line) ||
            TABLE_OR_NOTE_REGEX.containsMatchIn(line) ||
            (lastLineEndedSentence && buf.length >= 160 && line.firstOrNull()?.isUpperCase() == true)

        if (startsNewBlock) {
            flushBuf()
            buf.append(line)
        } else if (buf.isEmpty()) {
            buf.append(line)
        } else {
            val prev = buf.toString()
            if (prev.endsWith("-") && !prev.endsWith(" -") && line.firstOrNull()?.isLowerCase() == true) {
                buf.setLength(buf.length - 1)
                buf.append(line)
            } else {
                buf.append(' ').append(line)
            }
        }

        if (line.endsWith(";") || line.endsWith(":")) {
            flushBuf()
        } else {
            lastLineEndedSentence = line.endsWith(".") && !TRAILING_ABBR_REGEX.containsMatchIn(line)
        }
    }
    flushTable()
    flushBuf()

    // Защита от дублирования заголовка главы в первом абзаце
    val normSecTitle = normalizeHeadingForCompare(sectionTitle)
    if (normSecTitle.length >= 4 && blocks.size > 1 && blocks.first().kind != BlockKind.TABLE) {
        val firstNorm = normalizeHeadingForCompare(blocks.first().text)
        if (firstNorm == normSecTitle || (firstNorm.length >= 4 && normSecTitle.startsWith(firstNorm) && firstNorm.length >= (normSecTitle.length * 0.75).toInt())) {
            blocks.removeAt(0)
        }
    }

    if (blocks.isEmpty()) {
        val fallback = rawContent.trim()
        return if (fallback.isEmpty()) emptyList() else listOf(FormattedBlock(BlockKind.BODY, fallback))
    }
    return blocks
}

private enum class BlockKind {
    SUBHEADER,
    NOTE_CALLOUT,
    LIST_HEADER,
    NUMBERED_POINT,
    BULLET_POINT,
    FLOW_STEP,
    FLOW_ARROW,
    IMAGE,
    TABLE,
    DIVIDER,
    BODY
}

private data class FormattedBlock(
    val kind: BlockKind,
    val text: String
)

private fun parseMarkdownTableRows(rawTable: String): List<List<String>> {
    val rows = ArrayList<List<String>>()
    for (line in rawTable.lines()) {
        val trimmed = line.trim()
        if (!isMarkdownTableLine(trimmed)) continue
        val inner = trimmed.substring(1, trimmed.length - 1)
        val cells = inner.split("|").map { it.trim() }
        // Пропускаем разделительную строку | --- | --- |
        if (cells.isNotEmpty() && cells.all { it.isEmpty() || MD_TABLE_SEP_CELL_REGEX.matches(it) }) {
            continue
        }
        if (cells.any { it.isNotEmpty() }) {
            rows.add(cells)
        }
    }
    if (rows.isEmpty()) return emptyList()
    val maxCols = rows.maxOf { it.size }
    return rows.map { r -> if (r.size < maxCols) r + List(maxCols - r.size) { "" } else r }
}

private fun buildFormattedAnnotatedText(
    block: FormattedBlock,
    query: String,
    accentColor: Color,
    highlightBg: Color,
    highlightFg: Color,
    requireAllTermsInBlock: Boolean = true
): AnnotatedString {
    val text = block.text
    return buildAnnotatedString {
        append(text)

        // 1. Выделение номера пункта или маркера списка
        NUMBERED_ITEM_REGEX.find(text)?.let { m ->
            addStyle(
                SpanStyle(color = accentColor, fontWeight = FontWeight.Bold),
                start = m.range.first,
                end = m.range.last + 1
            )
        } ?: SUB_ITEM_REGEX.find(text)?.let { m ->
            addStyle(
                SpanStyle(color = accentColor, fontWeight = FontWeight.Bold),
                start = m.range.first,
                end = m.range.last + 1
            )
        }

        // 1б. Полужирное выделение коротких ключевых меток до двоеточия (например, «Определение:», «Показания:»)
        if (block.kind == BlockKind.BODY || block.kind == BlockKind.NUMBERED_POINT || block.kind == BlockKind.NOTE_CALLOUT) {
            SHORT_COLON_LABEL_REGEX.find(text)?.let { m ->
                val g = m.groups[1]
                if (g != null) {
                    addStyle(
                        SpanStyle(fontWeight = FontWeight.SemiBold),
                        start = g.range.first,
                        end = g.range.last + 1
                    )
                }
            }
        }

        // 2. Мягкое выделение кодов МКБ-10 в тексте
        ICD_INLINE_REGEX.findAll(text).forEach { m ->
            addStyle(
                SpanStyle(color = accentColor, fontWeight = FontWeight.SemiBold),
                start = m.range.first,
                end = m.range.last + 1
            )
        }

        // 2б. Выделение лекарственных препаратов (МНН) курсивом
        DRUG_ITALIC_REGEX.findAll(text).forEach { m ->
            addStyle(
                SpanStyle(fontStyle = FontStyle.Italic),
                start = m.range.first,
                end = m.range.last + 1
            )
        }

        // 3. Подсветка поискового запроса поверх форматирования (все слова должны быть в одном абзаце)
        val cleanQuery = query.trim()
        if (cleanQuery.length >= 2) {
            val terms = ClinicalProtocolsRepository.extractSearchStems(cleanQuery)
            if (terms.isNotEmpty()) {
                val normText = text.lowercase().replace('ё', 'е')
                val shouldHighlight = !requireAllTermsInBlock || terms.size == 1 ||
                    ClinicalProtocolsRepository.paragraphContainsAllStems(text, terms)
                if (shouldHighlight) {
                    for (term in terms) {
                        var idx = normText.indexOf(term)
                        while (idx >= 0) {
                            if (idx == 0 || !normText[idx - 1].isLetterOrDigit()) {
                                var end = idx + term.length
                                while (end < normText.length && normText[end].isLetterOrDigit()) end++
                                addStyle(
                                    SpanStyle(
                                        background = highlightBg,
                                        color = highlightFg,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    start = idx,
                                    end = end
                                )
                                idx = normText.indexOf(term, end)
                            } else {
                                idx = normText.indexOf(term, idx + 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun loadRecentProtocolIds(context: Context): List<String> {
    val raw = context.getSharedPreferences(RECENT_PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_RECENT_IDS, "")
        .orEmpty()
    if (raw.isBlank()) return emptyList()
    return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(MAX_RECENT_PROTOCOLS)
}

private fun saveRecentProtocolId(context: Context, protocolId: String): List<String> {
    val current = loadRecentProtocolIds(context).toMutableList()
    current.remove(protocolId)
    current.add(0, protocolId)
    val trimmed = current.take(MAX_RECENT_PROTOCOLS)
    context.getSharedPreferences(RECENT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_RECENT_IDS, trimmed.joinToString(","))
        .apply()
    return trimmed
}

private const val MINZDRAV_STANDARDS_URL = "https://minzdrav.gov.by/ru/dlya-spetsialistov/standarty-obsledovaniya-i-lecheniya/index.php"
private const val DECREE_348_PDF_URL = "https://minzdrav.gov.by/upload/dadvfiles/CProtokol/КП диагностики и хирургического лечения пациентов с нейроишемической формой синдрома диабетической стопы 20.03.2013 № 348.pdf"

private fun resolveProtocolOfficialUrl(protocol: ClinicalProtocolSummary): Pair<String, Boolean> {
    val raw = protocol.sourceUrl.trim()
    if (raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true)) {
        return raw to true
    }
    if (protocol.id == "nb_63") {
        return DECREE_348_PDF_URL to true
    }
    return MINZDRAV_STANDARDS_URL to false
}

private fun openOfficialProtocolUrl(context: Context, rawUrl: String) {
    try {
        val encoded = Uri.encode(rawUrl, ":/?#[]@!$&'()*+,;=-._~%")
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(encoded)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "Не удалось открыть ссылку в браузере", Toast.LENGTH_SHORT).show()
    }
}

private fun copyTextWithToast(context: Context, label: String, text: String, toastText: String) {
    copyToClipboardAndMaybeBridge(context, label, text, toastText)
}

private fun highlightQueryInText(
    text: String,
    query: String,
    highlightBg: Color,
    highlightFg: Color
): AnnotatedString {
    val cleanQuery = query.trim()
    if (cleanQuery.length < 2) return AnnotatedString(text)
    val terms = Regex("[а-яА-ЯёЁa-zA-Z0-9]+")
        .findAll(cleanQuery.lowercase().replace('ё', 'е'))
        .map { ClinicalProtocolsRepository.stemRussianWord(it.value) }
        .filter { it.length >= 2 }
        .distinct()
        .toList()
    if (terms.isEmpty()) return AnnotatedString(text)

    val normText = text.lowercase().replace('ё', 'е')
    val ranges = ArrayList<IntRange>()
    for (term in terms) {
        var idx = normText.indexOf(term)
        while (idx >= 0) {
            var end = idx + term.length
            while (end < normText.length && normText[end].isLetterOrDigit()) {
                end++
            }
            ranges.add(idx until end)
            idx = normText.indexOf(term, end)
        }
    }
    if (ranges.isEmpty()) return AnnotatedString(text)

    ranges.sortBy { it.first }
    return buildAnnotatedString {
        append(text)
        var lastEnd = -1
        for (r in ranges) {
            val start = maxOf(r.first, lastEnd)
            val endExclusive = r.last + 1
            if (start < endExclusive) {
                addStyle(
                    SpanStyle(
                        background = highlightBg,
                        color = highlightFg,
                        fontWeight = FontWeight.SemiBold
                    ),
                    start = start,
                    end = endExclusive
                )
                lastEnd = endExclusive
            }
        }
    }
}

private sealed class ReaderRowItem(val key: String, val ownerSectionId: Long) {
    data class SectionHeader(val section: ProtocolSectionFull, val indexInToc: Int) :
        ReaderRowItem("sec_hdr_${section.id}", section.id)

    data class SectionBlock(val sectionId: Long, val blockIndex: Int, val block: FormattedBlock) :
        ReaderRowItem("sec_b_${sectionId}_$blockIndex", sectionId)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClinicalProtocolsScreen(
    state: ClinicalProtocolsUiState,
    onReturnToFavorites: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val repository = remember(context.applicationContext) {
        ClinicalProtocolsRepository(context.applicationContext)
    }

    var isInitializing by remember { mutableStateOf(true) }
    var initError by remember { mutableStateOf<String?>(null) }
    var specialties by remember { mutableStateOf<List<Pair<String, Int>>>(emptyList()) }
    var recentIds by remember { mutableStateOf(loadRecentProtocolIds(context)) }
    var recentProtocols by remember { mutableStateOf<List<ClinicalProtocolSummary>>(emptyList()) }

    LaunchedEffect(repository) {
        try {
            val loaded = withContext(Dispatchers.IO) {
                val cats = repository.getCategories()
                val meta = repository.getMeta()
                val total = meta["protocol_count"]?.toIntOrNull() ?: cats.sumOf { it.second }
                cats to total
            }
            specialties = loaded.first
            state.totalProtocolCount = loaded.second
            isInitializing = false
        } catch (e: Exception) {
            initError = e.message ?: "Не удалось открыть базу клинических протоколов"
            isInitializing = false
        }
    }

    LaunchedEffect(isInitializing, recentIds) {
        if (isInitializing || recentIds.isEmpty()) {
            recentProtocols = emptyList()
            return@LaunchedEffect
        }
        val fetched = withContext(Dispatchers.IO) {
            val byId = repository.listByIds(recentIds).associateBy { it.id }
            recentIds.mapNotNull { byId[it] }
        }
        recentProtocols = fetched
    }

    if (isInitializing) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator()
                Text(
                    text = "Подготовка базы клинических протоколов…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    if (initError != null) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                text = initError ?: "Ошибка загрузки базы",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }
        return
    }

    val opened = state.openedProtocol
    if (opened != null) {
        ClinicalProtocolReaderView(
            protocol = opened,
            repository = repository,
            state = state,
            onBack = {
                state.openedProtocol = null
                onReturnToFavorites?.invoke()
            }
        )
    } else {
        ClinicalProtocolsCatalogView(
            state = state,
            specialties = specialties,
            recentProtocols = recentProtocols,
            repository = repository,
            onOpenProtocol = { proto ->
                recentIds = saveRecentProtocolId(context, proto.id)
                state.openedProtocol = proto
            }
        )
    }
}

@Composable
private fun ClinicalProtocolsCatalogView(
    state: ClinicalProtocolsUiState,
    specialties: List<Pair<String, Int>>,
    recentProtocols: List<ClinicalProtocolSummary>,
    repository: ClinicalProtocolsRepository,
    onOpenProtocol: (ClinicalProtocolSummary) -> Unit
) {
    val context = LocalContext.current
    val compact = AppSettings.compactCards
    val cardScale = AppSettings.cardFontSize.cardTextScaleFactor

    var audienceFilter by remember { mutableStateOf(ProtocolAudienceFilter.ALL) }
    var protocols by remember { mutableStateOf<List<ClinicalProtocolSummary>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }

    val favoriteIds = remember(AppSettings.favoriteKeys.toList()) {
        AppSettings.favoriteKeys
            .filter { it.startsWith(PROTO_FAV_PREFIX) }
            .map { it.removePrefix(PROTO_FAV_PREFIX) }
    }

    val effectiveQuery = state.searchQuery.trim()
    val showSpecialtiesGrid = effectiveQuery.isBlank() &&
        !state.showFavoritesOnly &&
        state.selectedSpecialty == null

    LaunchedEffect(effectiveQuery, state.showFavoritesOnly, state.selectedSpecialty, favoriteIds) {
        if (showSpecialtiesGrid) {
            protocols = emptyList()
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        if (effectiveQuery.isNotBlank()) {
            delay(160)
        }
        val result = withContext(Dispatchers.IO) {
            when {
                effectiveQuery.isNotBlank() -> {
                    val catFilter = if (!state.showFavoritesOnly) state.selectedSpecialty else null
                    repository.smartSearch(effectiveQuery, categoryFilter = catFilter, limit = 60)
                }
                state.showFavoritesOnly -> {
                    repository.listByIds(favoriteIds)
                }
                state.selectedSpecialty != null -> {
                    repository.listByCategory(state.selectedSpecialty, limit = 500)
                }
                else -> {
                    repository.listByCategory(null, limit = 500)
                }
            }
        }
        protocols = result
        isSearching = false
    }

    val displayedProtocols = remember(protocols, audienceFilter) {
        when (audienceFilter) {
            ProtocolAudienceFilter.ALL -> protocols
            ProtocolAudienceFilter.ADULTS -> protocols.filter {
                it.audience.contains("Взрослые", ignoreCase = true) || it.audience == "Общий"
            }
            ProtocolAudienceFilter.CHILDREN -> protocols.filter {
                it.audience.contains("Дети", ignoreCase = true) || it.audience.contains("дет", ignoreCase = true)
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Умный поиск
        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            ModuleSearchBar(
                value = state.searchQuery,
                onValueChange = { state.searchQuery = it },
                placeholder = if (state.selectedSpecialty != null) {
                    "Поиск в разделе или код МКБ-10 (I21, E11)…"
                } else {
                    "Болезнь, синоним или МКБ-10 (ОИМ, пневмония, I21)…"
                }
            )
        }

        // Хлебная крошка для «Избранное» или выбранной специальности
        if (state.showFavoritesOnly) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .noRippleClickable { state.showFavoritesOnly = false }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Ко всем специальностям",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Избранные протоколы (${favoriteIds.size})",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 14.sp * cardScale,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Нажмите, чтобы вернуться к списку специальностей",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                        )
                    }
                }
            }
        } else if (state.selectedSpecialty != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .noRippleClickable { state.selectedSpecialty = null }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Все специальности",
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.selectedSpecialty.orEmpty(),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 14.sp * cardScale,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Нажмите, чтобы вернуться к списку всех специальностей",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f)
                        )
                    }
                    if (effectiveQuery.isNotBlank()) {
                        TextButton(
                            onClick = { state.selectedSpecialty = null },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Искать везде", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Счётчик найденных протоколов (кнопки Все / Взрослые / Дети убраны по запросу)
        if (!showSpecialtiesGrid && !isSearching) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Найдено: ${displayedProtocols.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Основной контент: каталог специальностей ИЛИ список протоколов
        if (showSpecialtiesGrid) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(0.dp),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 18.dp)
            ) {
                // Недавно открытые протоколы
                if (recentProtocols.isNotEmpty()) {
                    item(key = "recent_header") {
                        Text(
                            text = "Недавно открытые",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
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
                            recentProtocols.forEach { proto ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                    modifier = Modifier
                                        .width(230.dp)
                                        .noRippleClickable { onOpenProtocol(proto) }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = proto.category,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = proto.title,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontSize = 12.5.sp * cardScale,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "spec_hint") {
                    Text(
                        text = "Медицинские специальности (${specialties.size}):",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 8.dp)
                    )
                }
                itemsIndexed(specialties, key = { _, it -> it.first }) { index, (specialtyName, count) ->
                    ClinicalSheetSurface(
                        groupPosition = ClinicalGroupPosition.of(index, specialties.size),
                        onClick = { state.selectedSpecialty = specialtyName }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = if (compact) 11.dp else 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = specialtyName,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontSize = 15.sp * cardScale,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "$count",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        } else if (isSearching) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(32.dp))
            }
        } else if (displayedProtocols.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (state.showFavoritesOnly && effectiveQuery.isBlank()) {
                            "В избранном пока нет протоколов"
                        } else {
                            "По запросу ничего не найдено"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (state.showFavoritesOnly && effectiveQuery.isBlank()) {
                            "Нажмите на звёздочку рядом с нужным протоколом для быстрого доступа."
                        } else {
                            "Попробуйте ввести код МКБ-10 (например, I21, J18, E11) или название заболевания."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(0.dp),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 18.dp)
            ) {
                itemsIndexed(displayedProtocols, key = { _, it -> it.id }) { index, proto ->
                    val favKey = PROTO_FAV_PREFIX + proto.id
                    val isFav = AppSettings.isFavorite(favKey)
                    ProtocolSummaryCard(
                        protocol = proto,
                        highlightQuery = effectiveQuery,
                        isFavorite = isFav,
                        compact = compact,
                        cardScale = cardScale,
                        showSpecialtyBadge = state.selectedSpecialty == null,
                        groupPosition = ClinicalGroupPosition.of(index, displayedProtocols.size),
                        onToggleFavorite = { AppSettings.toggleFavorite(context, favKey) },
                        onClick = { onOpenProtocol(proto) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProtocolSummaryCard(
    protocol: ClinicalProtocolSummary,
    highlightQuery: String,
    isFavorite: Boolean,
    compact: Boolean,
    cardScale: Float,
    showSpecialtyBadge: Boolean,
    groupPosition: ClinicalGroupPosition = ClinicalGroupPosition.SINGLE,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit
) {
    val hlBg = MaterialTheme.colorScheme.primaryContainer
    val hlFg = MaterialTheme.colorScheme.onPrimaryContainer
    val titleAnnotated = remember(protocol.title, highlightQuery, hlBg, hlFg) {
        highlightQueryInText(protocol.title, highlightQuery, hlBg, hlFg)
    }

    ClinicalSheetSurface(
        groupPosition = groupPosition,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(if (compact) 11.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = titleAnnotated,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 14.5.sp * cardScale,
                        lineHeight = 19.5.sp * cardScale,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = "Избранное",
                        tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (showSpecialtyBadge) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = protocol.category,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
                if (protocol.audience.isNotBlank() && protocol.audience != "Общий") {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = protocol.audience,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
                if (protocol.sectionCount > 1) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = "Разделов: ${protocol.sectionCount}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            val metaParts = buildList {
                if (protocol.decreeNumber.isNotBlank() || protocol.decreeDate.isNotBlank()) {
                    val dec = buildString {
                        if (protocol.decreeDate.isNotBlank()) append("от ${protocol.decreeDate} ")
                        if (protocol.decreeNumber.isNotBlank()) append("№ ${protocol.decreeNumber}")
                    }.trim()
                    add("Постановление $dec")
                }
                if (protocol.icdSummary.isNotBlank()) {
                    add("МКБ-10: ${protocol.icdSummary}")
                }
            }
            if (metaParts.isNotEmpty()) {
                Text(
                    text = metaParts.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp * cardScale),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (protocol.matchReason.isNotBlank()) {
                Text(
                    text = "Совпадение: ${protocol.matchReason}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClinicalProtocolReaderView(
    protocol: ClinicalProtocolSummary,
    repository: ClinicalProtocolsRepository,
    state: ClinicalProtocolsUiState,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cardScale = (AppSettings.cardFontSize.cardTextScaleFactor + state.readerFontOffset).coerceIn(0.85f, 1.55f)
    val favKey = PROTO_FAV_PREFIX + protocol.id
    val isFavorite = AppSettings.isFavorite(favKey)

    var sections by remember(protocol.id) { mutableStateOf<List<ProtocolSectionFull>>(emptyList()) }
    var isLoading by remember(protocol.id) { mutableStateOf(true) }
    var showTocSheet by remember { mutableStateOf(false) }
    var showInDocSearch by remember(protocol.id) { mutableStateOf(false) }
    var isInlineTocExpanded by remember(protocol.id) { mutableStateOf(true) }
    var highlightedSectionId by remember(protocol.id) { mutableStateOf<Long?>(null) }
    var inDocQuery by remember(protocol.id) { mutableStateOf("") }
    var inDocHits by remember(protocol.id) { mutableStateOf<List<ProtocolSectionHit>>(emptyList()) }
    var activeHitIndex by remember(protocol.id) { mutableIntStateOf(0) }

    val listState = rememberLazyListState()

    LaunchedEffect(protocol.id) {
        isLoading = true
        sections = withContext(Dispatchers.IO) {
            repository.getAllProtocolSections(protocol.id)
        }
        isLoading = false
    }

    LaunchedEffect(protocol.id, inDocQuery) {
        val q = inDocQuery.trim()
        if (q.length < 2) {
            inDocHits = emptyList()
            activeHitIndex = 0
            return@LaunchedEffect
        }
        delay(180)
        inDocHits = withContext(Dispatchers.IO) {
            repository.searchWithinProtocol(protocol.id, q)
        }
        activeHitIndex = 0
    }

    val headerItemsOffset = 2
    val readerModel = remember(sections) {
        val rows = ArrayList<ReaderRowItem>(sections.size * 12)
        val sectionIdToRowIndex = HashMap<Long, Int>(sections.size)
        sections.forEachIndexed { tocIdx, sec ->
            sectionIdToRowIndex[sec.id] = headerItemsOffset + rows.size
            rows.add(ReaderRowItem.SectionHeader(sec, tocIdx))
            val blocks = formatSectionIntoBlocks(sec.content, sec.title)
            blocks.forEachIndexed { bIdx, blk ->
                rows.add(ReaderRowItem.SectionBlock(sec.id, bIdx, blk))
            }
        }
        rows to sectionIdToRowIndex
    }

    val readerRows = readerModel.first
    val sectionIdToRowIndex = readerModel.second
    val sectionById = remember(sections) { sections.associateBy { it.id } }

    // Точные индексы абзацев / строк таблиц / заголовков, где ВСЕ искомые слова присутствуют одновременно
    val inDocRowHits = remember(readerRows, inDocQuery) {
        val qStems = ClinicalProtocolsRepository.extractSearchStems(inDocQuery)
        if (qStems.isEmpty()) {
            emptyList()
        } else {
            val hits = ArrayList<Int>()
            readerRows.forEachIndexed { idx, row ->
                val matched = when (row) {
                    is ReaderRowItem.SectionHeader ->
                        ClinicalProtocolsRepository.paragraphContainsAllStems(row.section.title, qStems)
                    is ReaderRowItem.SectionBlock -> {
                        if (row.block.kind == BlockKind.TABLE) {
                            row.block.text.lines().any { line ->
                                ClinicalProtocolsRepository.paragraphContainsAllStems(line, qStems)
                            }
                        } else {
                            ClinicalProtocolsRepository.paragraphContainsAllStems(row.block.text, qStems)
                        }
                    }
                }
                if (matched) hits.add(headerItemsOffset + idx)
            }
            hits
        }
    }
    LaunchedEffect(inDocQuery, inDocRowHits) {
        activeHitIndex = 0
    }

    // Текущая видимая глава при прокрутке
    val currentSectionId by remember(readerRows) {
        derivedStateOf {
            val rowIdx = listState.firstVisibleItemIndex - headerItemsOffset
            if (rowIdx in readerRows.indices) readerRows[rowIdx].ownerSectionId else null
        }
    }
    val currentSection = currentSectionId?.let { sectionById[it] }
    val currentSectionIdx = remember(currentSection, sections) {
        if (currentSection == null) -1 else sections.indexOfFirst { it.id == currentSection.id }
    }

    fun jumpToSection(sectionId: Long) {
        val targetIndex = sectionIdToRowIndex[sectionId] ?: return
        showTocSheet = false
        highlightedSectionId = sectionId
        scope.launch {
            listState.animateScrollToItem(targetIndex)
            delay(1800)
            if (highlightedSectionId == sectionId) {
                highlightedSectionId = null
            }
        }
    }

    val hlBg = MaterialTheme.colorScheme.tertiaryContainer
    val hlFg = MaterialTheme.colorScheme.onTertiaryContainer

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Верхняя панель управления протоколом (2 просторные строки)
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Строка 1: Назад + полное название протокола/раздела + Избранное
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Назад к списку"
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentSection?.title ?: protocol.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = protocol.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { AppSettings.toggleFavorite(context, favKey) },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = "Избранное",
                                tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }

                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )

                    // Строка 2: Оглавление слева + Поиск / А- / А+ / Полный экран справа
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        FilledTonalButton(
                            onClick = { showTocSheet = true },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.List,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = when {
                                    sections.isEmpty() -> "Оглавление"
                                    currentSectionIdx >= 0 -> "Оглавление • ${currentSectionIdx + 1}/${sections.size}"
                                    else -> "Оглавление (${sections.size})"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    showInDocSearch = !showInDocSearch
                                    if (!showInDocSearch) inDocQuery = ""
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Поиск в протоколе",
                                    tint = if (showInDocSearch || inDocQuery.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            TextButton(
                                onClick = { state.readerFontOffset = (state.readerFontOffset - 0.08f).coerceAtLeast(-0.16f) },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                modifier = Modifier.defaultMinSize(minWidth = 36.dp, minHeight = 32.dp)
                            ) {
                                Text("А-", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            }
                            TextButton(
                                onClick = { state.readerFontOffset = (state.readerFontOffset + 0.08f).coerceAtMost(0.32f) },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                modifier = Modifier.defaultMinSize(minWidth = 36.dp, minHeight = 32.dp)
                            ) {
                                Text("А+", fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                            }
                            IconButton(
                                onClick = { state.isProtocolFullscreen = !state.isProtocolFullscreen },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = if (state.isProtocolFullscreen) Icons.Default.Close else Icons.Default.KeyboardArrowUp,
                                    contentDescription = if (state.isProtocolFullscreen) "Выйти из полного экрана" else "На весь экран",
                                    tint = if (state.isProtocolFullscreen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Выдвигающаяся строка локального поиска по открытому протоколу
                    AnimatedVisibility(visible = showInDocSearch) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = inDocQuery,
                                onValueChange = { inDocQuery = it },
                                placeholder = { Text("Поиск внутри протокола...", fontSize = 13.sp) },
                                singleLine = true,
                                trailingIcon = {
                                    if (inDocQuery.isNotEmpty()) {
                                        IconButton(onClick = { inDocQuery = "" }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Default.Clear, contentDescription = "Очистить", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Панель перехода между найденными абзацами внутри протокола
                    if (inDocRowHits.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val safeIdx = activeHitIndex.coerceIn(0, inDocRowHits.lastIndex)
                            Text(
                                text = "Найдено совпадений: ${inDocRowHits.size} (${safeIdx + 1}/${inDocRowHits.size})",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalIconButton(
                                onClick = {
                                    val prevIdx = if (activeHitIndex > 0) activeHitIndex - 1 else inDocRowHits.lastIndex
                                    activeHitIndex = prevIdx
                                    scope.launch { listState.animateScrollToItem(inDocRowHits[prevIdx]) }
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Предыдущее совпадение", modifier = Modifier.size(18.dp))
                            }
                            FilledTonalIconButton(
                                onClick = {
                                    val nextIdx = (activeHitIndex + 1) % inDocRowHits.size
                                    activeHitIndex = nextIdx
                                    scope.launch { listState.animateScrollToItem(inDocRowHits[nextIdx]) }
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Следующее совпадение", modifier = Modifier.size(18.dp))
                            }
                        }
                    } else if (showInDocSearch && inDocQuery.trim().length >= 2 && !isLoading) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        Text(
                            text = "Совпадений в одном абзаце не найдено",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                var containerHeightPx by remember { mutableIntStateOf(1) }
                var isDraggingThumb by remember { mutableStateOf(false) }
                var dragFraction by remember { mutableFloatStateOf(0f) }
                val totalItemsCount by remember {
                    derivedStateOf { listState.layoutInfo.totalItemsCount.coerceAtLeast(1) }
                }
                val scrollFraction by remember {
                    derivedStateOf {
                        val info = listState.layoutInfo
                        val total = info.totalItemsCount
                        if (total <= 1) 0f
                        else {
                            val vis = info.visibleItemsInfo.size.coerceAtLeast(1)
                            val maxIdx = (total - vis).coerceAtLeast(1)
                            (listState.firstVisibleItemIndex.toFloat() / maxIdx.toFloat()).coerceIn(0f, 1f)
                        }
                    }
                }
                val displayedFraction = if (isDraggingThumb) dragFraction else scrollFraction

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { containerHeightPx = it.height.coerceAtLeast(1) }
                ) {
                SelectionContainer {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 12.dp, end = 22.dp, top = 10.dp, bottom = 84.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Item 0: Паспорт протокола + поиск внутри документа
                        item(key = "proto_header") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = protocol.title,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontSize = 16.sp * cardScale,
                                                lineHeight = 22.sp * cardScale,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        val details = buildList {
                                            add("Специальность: ${protocol.category}")
                                            if (protocol.decreeDate.isNotBlank() || protocol.decreeNumber.isNotBlank()) {
                                                add("Постановление: ${protocol.decreeDate} № ${protocol.decreeNumber}".trim())
                                            }
                                            if (protocol.audience.isNotBlank()) add("Категория: ${protocol.audience}")
                                            if (protocol.icdSummary.isNotBlank()) add("МКБ-10: ${protocol.icdSummary}")
                                        }
                                        Text(
                                            text = details.joinToString("\n"),
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontSize = 12.5.sp * cardScale,
                                                lineHeight = 18.sp * cardScale
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        val (officialUrl, isDirectPdf) = remember(protocol.id, protocol.sourceUrl) {
                                            resolveProtocolOfficialUrl(protocol)
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                                        ) {
                                            FilledTonalButton(
                                                onClick = { openOfficialProtocolUrl(context, officialUrl) },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier.height(32.dp)
                                            ) {
                                                Text(
                                                    text = if (isDirectPdf) "Открыть на сайте МЗ РБ" else "Каталог МЗ РБ",
                                                    fontSize = 11.5.sp
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    val ref = buildString {
                                                        append(protocol.title)
                                                        if (protocol.decreeDate.isNotBlank() || protocol.decreeNumber.isNotBlank()) {
                                                            append("\nПостановление: ${protocol.decreeDate} № ${protocol.decreeNumber}".trim())
                                                        }
                                                        if (protocol.icdSummary.isNotBlank()) {
                                                            append("\nМКБ-10: ${protocol.icdSummary}")
                                                        }
                                                        if (isDirectPdf) {
                                                            append("\nИсточник: $officialUrl")
                                                        }
                                                    }
                                                    copyTextWithToast(context, "Реквизиты протокола", ref, "Реквизиты скопированы")
                                                },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier.height(32.dp)
                                            ) {
                                                Text("Копировать реквизиты", fontSize = 11.5.sp)
                                            }
                                        }
                                    }
                                }

                                ModuleSearchBar(
                                    value = inDocQuery,
                                    onValueChange = { inDocQuery = it },
                                    placeholder = "Поиск и подсветка внутри этого протокола…"
                                )

                                if (inDocHits.isNotEmpty()) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "Найдено в разделах (${inDocHits.size}) — нажмите для перехода:",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                            inDocHits.forEachIndexed { hitIdx, hit ->
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = MaterialTheme.colorScheme.surface,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .noRippleClickable {
                                                            activeHitIndex = hitIdx
                                                            jumpToSection(hit.sectionId)
                                                        }
                                                ) {
                                                    Column(modifier = Modifier.padding(9.dp)) {
                                                        Text(
                                                            text = hit.sectionTitle,
                                                            style = MaterialTheme.typography.labelMedium.copy(
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = MaterialTheme.colorScheme.primary
                                                            ),
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        if (hit.snippet.isNotBlank()) {
                                                            Text(
                                                                text = hit.snippet,
                                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp * cardScale),
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                maxLines = 3,
                                                                overflow = TextOverflow.Ellipsis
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

                        // Item 1: Встроенное «Содержание» с быстрыми ссылками-переходами
                        item(key = "proto_toc") {
                            IosAccordionCardCustomHeader(
                                expanded = isInlineTocExpanded,
                                onToggle = { isInlineTocExpanded = !isInlineTocExpanded },
                                compact = AppSettings.compactCards,
                                header = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.List,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = "Содержание (${sections.size})",
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontSize = 15.sp * cardScale,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Icon(
                                            imageVector = if (isInlineTocExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                            var topChapterNum = 0
                                            sections.forEach { sec ->
                                                val isSub = sec.level > 1
                                                if (!isSub) topChapterNum++
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = if (isSub) {
                                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
                                                    } else {
                                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                                    },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = if (isSub) 18.dp else 0.dp)
                                                        .noRippleClickable { jumpToSection(sec.id) }
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 10.dp, vertical = if (isSub) 6.dp else 8.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Text(
                                                            text = if (isSub) "└" else "$topChapterNum.",
                                                            style = MaterialTheme.typography.labelMedium.copy(
                                                                fontWeight = FontWeight.Bold,
                                                                color = MaterialTheme.colorScheme.primary
                                                            )
                                                        )
                                                        Text(
                                                            text = sec.title,
                                                            style = MaterialTheme.typography.bodySmall.copy(
                                                                fontSize = (if (isSub) 12.5f else 13.sp.value).sp * cardScale,
                                                                lineHeight = 17.5.sp * cardScale,
                                                                fontWeight = if (isSub) FontWeight.Normal else FontWeight.SemiBold
                                                            ),
                                                            color = if (isSub) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                        // Items 2..N: Полный дословный текст протокола с якорями глав, подсветкой и копированием
                        items(readerRows, key = { it.key }) { row ->
                            when (row) {
                                is ReaderRowItem.SectionHeader -> {
                                    val isSub = row.section.level > 1
                                    val isHighlighted = highlightedSectionId == row.section.id
                                    val bgColor by animateColorAsState(
                                        targetValue = when {
                                            isHighlighted -> MaterialTheme.colorScheme.primaryContainer
                                            isSub -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                            else -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                                        },
                                        label = "section_highlight"
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(if (isSub) 10.dp else 12.dp),
                                        color = bgColor,
                                        border = BorderStroke(
                                            width = if (isHighlighted) 1.5.dp else 1.dp,
                                            color = when {
                                                isHighlighted -> MaterialTheme.colorScheme.primary
                                                isSub -> MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                                                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                            }
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = if (isSub) 4.dp else 8.dp, start = if (isSub) 6.dp else 0.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 12.dp, end = 6.dp, top = if (isSub) 6.dp else 8.dp, bottom = if (isSub) 6.dp else 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = if (isSub) "▸ ${row.section.title}" else row.section.title,
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontSize = (if (isSub) 13.5f else 14.5f).sp * cardScale,
                                                    lineHeight = (if (isSub) 19f else 20f).sp * cardScale,
                                                    fontWeight = if (isSub) FontWeight.SemiBold else FontWeight.Bold
                                                ),
                                                color = if (isSub) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (row.section.content.isNotBlank()) {
                                                TextButton(
                                                    onClick = {
                                                        val copyPayload = "${protocol.title}\n${row.section.title}\n\n${row.section.content}"
                                                        copyTextWithToast(context, row.section.title, copyPayload, "Раздел скопирован в буфер")
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                    modifier = Modifier.height(30.dp)
                                                ) {
                                                    Text("Копировать", fontSize = 11.sp)
                                                }
                                            }
                                        }
                                    }
                                }

                                is ReaderRowItem.SectionBlock -> {
                                    val accent = MaterialTheme.colorScheme.primary
                                    val protoFont = AppSettings.appFontFamily.fontFamily
                                    if (row.block.kind == BlockKind.IMAGE) {
                                        ProtocolDiagramImage(assetFileName = row.block.text)
                                    } else if (row.block.kind == BlockKind.DIVIDER) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(vertical = 4.dp, horizontal = 4.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                        )
                                    } else if (row.block.kind == BlockKind.FLOW_ARROW) {
                                        Text(
                                            text = "↓",
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 18.sp * cardScale
                                            ),
                                            color = accent,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    } else if (row.block.kind == BlockKind.FLOW_STEP) {
                                        val stepLines = remember(row.block.text) {
                                            row.block.text.split(" || ").map { it.trim() }.filter { it.isNotEmpty() }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            tonalElevation = 1.dp,
                                            border = BorderStroke(1.2.dp, accent.copy(alpha = 0.45f)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 4.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                stepLines.forEach { sLine ->
                                                    val lineDisplay = remember(sLine, inDocQuery, accent, hlBg, hlFg) {
                                                        buildFormattedAnnotatedText(
                                                            FormattedBlock(BlockKind.BODY, sLine),
                                                            inDocQuery,
                                                            accent,
                                                            hlBg,
                                                            hlFg
                                                        )
                                                    }
                                                    Text(
                                                        text = lineDisplay,
                                                        style = MaterialTheme.typography.bodyMedium.copy(
                                                            fontFamily = protoFont,
                                                            fontSize = 13.5.sp * cardScale,
                                                            lineHeight = 20.sp * cardScale
                                                        ),
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    } else if (row.block.kind == BlockKind.TABLE) {
                                        ProtocolMarkdownTable(
                                            rawTable = row.block.text,
                                            inDocQuery = inDocQuery,
                                            cardScale = cardScale,
                                            protoFont = protoFont,
                                            accentColor = accent,
                                            highlightBg = hlBg,
                                            highlightFg = hlFg
                                        )
                                    } else {
                                        val displayText = remember(row.block, inDocQuery, accent, hlBg, hlFg) {
                                            buildFormattedAnnotatedText(row.block, inDocQuery, accent, hlBg, hlFg)
                                        }
                                        when (row.block.kind) {
                                            BlockKind.SUBHEADER -> {
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(top = 6.dp)
                                                ) {
                                                    Text(
                                                        text = displayText,
                                                        style = MaterialTheme.typography.titleSmall.copy(
                                                            fontFamily = protoFont,
                                                            fontSize = 13.5.sp * cardScale,
                                                            lineHeight = 19.sp * cardScale,
                                                            fontWeight = FontWeight.SemiBold
                                                        ),
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                                    )
                                                }
                                            }
                                            BlockKind.NOTE_CALLOUT -> {
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f),
                                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(top = 4.dp)
                                                ) {
                                                    Text(
                                                        text = displayText,
                                                        style = MaterialTheme.typography.bodyMedium.copy(
                                                            fontFamily = protoFont,
                                                            fontSize = 13.sp * cardScale,
                                                            lineHeight = 19.5.sp * cardScale
                                                        ),
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
                                                    )
                                                }
                                            }
                                            BlockKind.LIST_HEADER -> {
                                                Text(
                                                    text = displayText,
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        fontFamily = protoFont,
                                                        fontSize = 13.5.sp * cardScale,
                                                        lineHeight = 22.sp * cardScale,
                                                        fontWeight = FontWeight.SemiBold
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 4.dp, end = 4.dp, top = 10.dp, bottom = 3.dp)
                                                )
                                            }
                                            BlockKind.NUMBERED_POINT -> {
                                                Text(
                                                    text = displayText,
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        fontFamily = protoFont,
                                                        fontSize = 13.5.sp * cardScale,
                                                        lineHeight = 23.sp * cardScale
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 10.dp, end = 4.dp, top = 7.dp, bottom = 3.dp)
                                                )
                                            }
                                            BlockKind.BULLET_POINT -> {
                                                Text(
                                                    text = displayText,
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        fontFamily = protoFont,
                                                        fontSize = 13.5.sp * cardScale,
                                                        lineHeight = 22.5.sp * cardScale
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 20.dp, end = 4.dp, top = 3.dp, bottom = 3.dp)
                                                )
                                            }
                                            BlockKind.BODY -> {
                                                Text(
                                                    text = displayText,
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        fontFamily = protoFont,
                                                        fontSize = 13.5.sp * cardScale,
                                                        lineHeight = 23.sp * cardScale,
                                                        textIndent = TextIndent(firstLine = 22.sp * cardScale)
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 4.dp, end = 4.dp, top = 5.dp, bottom = 5.dp)
                                                )
                                            }
                                            BlockKind.TABLE, BlockKind.DIVIDER, BlockKind.FLOW_STEP, BlockKind.FLOW_ARROW, BlockKind.IMAGE -> {
                                                Text(
                                                    text = displayText,
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        fontFamily = protoFont,
                                                        fontSize = 13.5.sp * cardScale,
                                                        lineHeight = 22.sp * cardScale
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 4.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (totalItemsCount > 4) {
                    val density = androidx.compose.ui.platform.LocalDensity.current
                    val thumbHeightPx = with(density) { 46.dp.toPx() }
                    val trackPaddingPx = with(density) { 10.dp.toPx() }
                    val usableHeightPx = (containerHeightPx - thumbHeightPx - trackPaddingPx * 2f).coerceAtLeast(1f)
                    val thumbOffsetY = (trackPaddingPx + displayedFraction * usableHeightPx).roundToInt()

                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .width(28.dp)
                            .pointerInput(totalItemsCount, containerHeightPx) {
                                detectTapGestures { offset ->
                                    val f = ((offset.y - trackPaddingPx - thumbHeightPx / 2f) / usableHeightPx).coerceIn(0f, 1f)
                                    val target = (f * (totalItemsCount - 1)).roundToInt().coerceIn(0, totalItemsCount - 1)
                                    scope.launch { listState.scrollToItem(target) }
                                }
                            }
                            .pointerInput(totalItemsCount, containerHeightPx) {
                                detectVerticalDragGestures(
                                    onDragStart = { offset ->
                                        isDraggingThumb = true
                                        dragFraction = ((offset.y - trackPaddingPx - thumbHeightPx / 2f) / usableHeightPx).coerceIn(0f, 1f)
                                        val target = (dragFraction * (totalItemsCount - 1)).roundToInt().coerceIn(0, totalItemsCount - 1)
                                        scope.launch { listState.scrollToItem(target) }
                                    },
                                    onVerticalDrag = { change, _ ->
                                        change.consume()
                                        dragFraction = ((change.position.y - trackPaddingPx - thumbHeightPx / 2f) / usableHeightPx).coerceIn(0f, 1f)
                                        val target = (dragFraction * (totalItemsCount - 1)).roundToInt().coerceIn(0, totalItemsCount - 1)
                                        scope.launch { listState.scrollToItem(target) }
                                    },
                                    onDragEnd = { isDraggingThumb = false },
                                    onDragCancel = { isDraggingThumb = false }
                                )
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(end = 5.dp)
                                .offset { IntOffset(0, thumbOffsetY) }
                                .width(if (isDraggingThumb) 8.dp else 5.dp)
                                .height(46.dp)
                                .background(
                                    color = if (isDraggingThumb) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(4.dp)
                                )
                        )
                    }

                    if (isDraggingThumb) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(end = 34.dp)
                                .offset { IntOffset(0, (thumbOffsetY + thumbHeightPx / 4f).roundToInt()) }
                        ) {
                            Text(
                                text = "${(displayedFraction * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                }
            }
        }

    }

    // Выезжающая панель «Содержание» с подсветкой текущей главы и быстрыми переходами
    if (showTocSheet) {
        ModalBottomSheet(onDismissRequest = { showTocSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Содержание протокола (${sections.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    TextButton(
                        onClick = {
                            showTocSheet = false
                            scope.launch { listState.animateScrollToItem(0) }
                        }
                    ) {
                        Text("В начало")
                    }
                }
                HorizontalDivider()
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(sections, key = { _, sec -> "sheet_${sec.id}" }) { idx, sec ->
                        val isSub = sec.level > 1
                        val isCurrent = sec.id == currentSectionId
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = when {
                                isCurrent -> MaterialTheme.colorScheme.primaryContainer
                                isSub -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f)
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                            },
                            border = if (isCurrent) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = if (isSub) 18.dp else 0.dp)
                                .noRippleClickable { jumpToSection(sec.id) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = if (isSub) 8.dp else 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (isSub) "└" else "${sections.take(idx + 1).count { it.level <= 1 }}.",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                )
                                Text(
                                    text = sec.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = (if (isSub) 12.5f else 13.5f).sp * cardScale,
                                        fontWeight = if (isCurrent) FontWeight.Bold else if (isSub) FontWeight.Normal else FontWeight.SemiBold
                                    ),
                                    color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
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

@Composable
private fun ProtocolMarkdownTable(
    rawTable: String,
    inDocQuery: String,
    cardScale: Float,
    protoFont: FontFamily,
    accentColor: Color,
    highlightBg: Color,
    highlightFg: Color
) {
    val rows = remember(rawTable) { parseMarkdownTableRows(rawTable) }
    if (rows.isEmpty()) return
    val colCount = rows.first().size
    val colWidths = remember(rows) {
        (0 until colCount).map { col ->
            val lengths = rows.map { it.getOrElse(col) { "" }.length }.sorted()
            val p75 = lengths[(lengths.size * 3 / 4).coerceAtMost(lengths.lastIndex)]
            val maxL = lengths.last()
            val chosen = maxOf(p75, (maxL * 0.55f).toInt())
            when {
                chosen <= 8 -> 78.dp
                chosen <= 18 -> 122.dp
                chosen <= 42 -> 168.dp
                chosen <= 90 -> 215.dp
                else -> 250.dp
            }
        }
    }

    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    val headerBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f)
    val zebraBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.24f)
    val normalBg = MaterialTheme.colorScheme.surface

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = normalBg,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (colCount >= 3) {
                Text(
                    text = "Таблица ($colCount стлб. • проведите вправо →)",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
                HorizontalDivider(color = borderColor)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                Column(modifier = Modifier.width(IntrinsicSize.Max)) {
                    val queryTerms = remember(inDocQuery) {
                        ClinicalProtocolsRepository.extractSearchStems(inDocQuery)
                    }
                    rows.forEachIndexed { rowIdx, cells ->
                        val isHeader = rowIdx == 0
                        val rowMatches = queryTerms.isNotEmpty() && (
                            queryTerms.size == 1 ||
                                ClinicalProtocolsRepository.paragraphContainsAllStems(cells.joinToString(" "), queryTerms)
                        )
                        val rowBg = when {
                            isHeader -> headerBg
                            rowIdx % 2 == 0 -> zebraBg
                            else -> normalBg
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(rowBg)
                                .height(IntrinsicSize.Min)
                        ) {
                            cells.forEachIndexed { colIdx, cellText ->
                                val cellQuery = if (rowMatches) inDocQuery else ""
                                val cellDisplay = remember(cellText, cellQuery, accentColor, highlightBg, highlightFg) {
                                    buildFormattedAnnotatedText(
                                        block = FormattedBlock(BlockKind.BODY, cellText),
                                        query = cellQuery,
                                        accentColor = accentColor,
                                        highlightBg = highlightBg,
                                        highlightFg = highlightFg,
                                        requireAllTermsInBlock = false
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .width(colWidths[colIdx])
                                        .fillMaxHeight()
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = cellDisplay,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = protoFont,
                                            fontSize = (if (isHeader) 12.2f else 12.5f).sp * cardScale,
                                            lineHeight = 17.5.sp * cardScale,
                                            fontWeight = if (isHeader) FontWeight.SemiBold else FontWeight.Normal
                                        ),
                                        color = if (isHeader) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (colIdx < colCount - 1) {
                                    Box(
                                        modifier = Modifier
                                            .width(1.dp)
                                            .fillMaxHeight()
                                            .background(borderColor.copy(alpha = 0.6f))
                                    )
                                }
                            }
                        }
                        if (rowIdx < rows.lastIndex) {
                            HorizontalDivider(
                                thickness = if (isHeader) 1.2.dp else 0.7.dp,
                                color = borderColor
                            )
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun ProtocolDiagramImage(assetFileName: String) {
    val context = LocalContext.current
    var bitmap by remember(assetFileName) { mutableStateOf<ImageBitmap?>(null) }
    var loadFailed by remember(assetFileName) { mutableStateOf(false) }
    var showFullscreen by remember(assetFileName) { mutableStateOf(false) }

    LaunchedEffect(assetFileName) {
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open("protocol_diagrams/$assetFileName").use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()
        }
        if (loaded != null) {
            bitmap = loaded
            loadFailed = false
        } else {
            loadFailed = true
        }
    }

    val bmp = bitmap
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .noRippleClickable { if (bmp != null) showFullscreen = true }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = "Схема-алгоритм протокола",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(6.dp)
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Text(
                    text = "Схема из оригинала • нажмите для увеличения",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = Color(0xFF4A5568),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFF4F6F9))
                        .padding(vertical = 6.dp)
                )
            } else if (loadFailed) {
                Text(
                    text = "Не удалось загрузить схему ($assetFileName)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(12.dp)
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxWidth().height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                }
            }
        }
    }

    if (showFullscreen && bmp != null) {
        var scale by remember { mutableFloatStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }
        Dialog(
            onDismissRequest = { showFullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xF0121417))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = (scale * zoom).coerceIn(1f, 4.5f)
                                scale = newScale
                                if (newScale > 1.02f) {
                                    offset += pan
                                } else {
                                    offset = Offset.Zero
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp)
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                translationX = offset.x,
                                translationY = offset.y
                            )
                    ) {
                        Image(
                            bitmap = bmp,
                            contentDescription = "Увеличенная схема-алгоритм",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier.fillMaxWidth().padding(4.dp)
                        )
                    }
                }

                // Верхняя панель управления масштабом и закрытием
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (scale > 1.05f) {
                        FilledTonalButton(
                            onClick = {
                                scale = 1f
                                offset = Offset.Zero
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Text("100%", fontSize = 12.sp)
                        }
                    }
                    FilledTonalIconButton(onClick = { showFullscreen = false }) {
                        Icon(Icons.Default.Close, contentDescription = "Закрыть")
                    }
                }

                Text(
                    text = "Увеличение двумя пальцами • перемещение свайпом",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 14.dp)
                )
            }
        }
    }
}
