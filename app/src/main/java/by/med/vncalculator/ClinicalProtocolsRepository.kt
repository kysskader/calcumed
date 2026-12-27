package by.med.vncalculator

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.BufferedInputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream
import kotlin.math.min

data class ClinicalProtocolSummary(
    val id: String,
    val title: String,
    val category: String,
    val decreeNumber: String,
    val decreeDate: String,
    val audience: String,
    val source: String,
    val sourceUrl: String,
    val icdSummary: String,
    val sectionCount: Int,
    val charCount: Int,
    val matchReason: String = "",
    val matchScore: Int = 0
)

data class ProtocolTocItem(
    val id: Long,
    val sectionOrder: Int,
    val level: Int,
    val title: String,
    val charLength: Int
)

data class ProtocolSectionFull(
    val id: Long,
    val sectionOrder: Int,
    val level: Int,
    val title: String,
    val content: String
)

data class ProtocolSectionHit(
    val sectionId: Long,
    val sectionOrder: Int,
    val sectionTitle: String,
    val snippet: String
)

/**
 * Ленивый офлайн-репозиторий для SQLite-базы клинических протоколов МЗ РБ
 * (assets/clinical_protocols.db.gz, FTS4 unicode61, Android API 26+).
 *
 * - Не загружает тексты в RAM при старте приложения.
 * - Поддерживает умный (недословный) поиск: МКБ-10 (включая кириллицу и диапазоны),
 *   медицинские синонимы/аббревиатуры, русский стемминг и защиту от опечаток.
 */
class ClinicalProtocolsRepository(private val context: Context) {

    companion object {
        private const val ASSET_GZ_NAME = "clinical_protocols.db.gz"
        private const val DB_FILE_NAME = "clinical_protocols.db"
        private const val EXPECTED_SCHEMA_VERSION = "20"

        private val CYR_TO_LAT_ICD = mapOf(
            'а' to 'A', 'в' to 'B', 'с' to 'C', 'е' to 'E', 'н' to 'H',
            'к' to 'K', 'м' to 'M', 'о' to 'O', 'р' to 'P', 'т' to 'T',
            'х' to 'X', 'и' to 'I', 'й' to 'I', 'ж' to 'J', 'д' to 'D',
            'г' to 'G', 'л' to 'L', 'п' to 'P', 'у' to 'U', 'ф' to 'F', 'з' to 'Z'
        )

        private val RU_SUFFIXES = listOf(
            "иями", "ями", "ами", "ого", "его", "ому", "ему", "ыми", "ими",
            "ией", "иях", "иям", "ием", "ость", "ение", "ание",
            "ой", "ей", "ий", "ый", "ая", "яя", "ое", "ее", "ые", "ие",
            "ом", "ем", "ам", "ям", "ах", "ях", "ов", "ев", "ии", "ию", "ия", "ью",
            "а", "я", "о", "е", "у", "ю", "ы", "и"
        )

        private val ICD_QUERY_REGEX = Regex("^([a-zа-я])(\\d{2}(?:\\.\\d{1,2})?)$")
        private val TOKEN_REGEX = Regex("[а-яa-z0-9]+")

        fun normalizeIcdQuery(raw: String): String? {
            val compact = raw.trim().lowercase().replace(Regex("\\s+"), "")
            val m = ICD_QUERY_REGEX.matchEntire(compact) ?: return null
            val first = m.groupValues[1][0]
            val latin = CYR_TO_LAT_ICD[first] ?: first.uppercaseChar()
            if (latin !in 'A'..'Z') return null
            return "$latin${m.groupValues[2]}"
        }

        fun stemRussianWord(word: String): String {
            val w = word.lowercase().replace('ё', 'е')
            if (w.length <= 4) return w
            for (suf in RU_SUFFIXES) {
                if (w.endsWith(suf) && w.length - suf.length >= 4) {
                    return w.dropLast(suf.length)
                }
            }
            return w
        }

        fun extractSearchStems(query: String): List<String> {
            return TOKEN_REGEX.findAll(query.lowercase().replace('ё', 'е'))
                .map { stemRussianWord(it.value) }
                .filter { it.length >= 2 }
                .distinct()
                .toList()
        }

        fun containsWordPrefix(normText: String, stem: String): Boolean {
            if (stem.isEmpty()) return false
            var idx = normText.indexOf(stem)
            while (idx >= 0) {
                if (idx == 0 || !normText[idx - 1].isLetterOrDigit()) {
                    return true
                }
                idx = normText.indexOf(stem, idx + 1)
            }
            return false
        }

        fun paragraphContainsAllStems(paragraph: String, stems: List<String>): Boolean {
            if (stems.isEmpty()) return false
            val norm = paragraph.lowercase().replace('ё', 'е')
            return stems.all { containsWordPrefix(norm, it) }
        }

        fun findMatchingParagraphs(content: String, stems: List<String>): List<String> {
            if (stems.isEmpty()) return emptyList()
            return content
                .split(Regex("\\r?\\n+"))
                .map { it.trim() }
                .filter { it.isNotBlank() && paragraphContainsAllStems(it, stems) }
        }

        fun buildParagraphSnippet(paragraph: String, stems: List<String>, maxLen: Int = 150): String {
            val clean = paragraph.replace(Regex("\\s+"), " ").trim()
            if (clean.length <= maxLen) return clean
            val norm = clean.lowercase().replace('ё', 'е')
            val firstIdx = stems.mapNotNull { st ->
                var idx = norm.indexOf(st)
                var found: Int? = null
                while (idx >= 0) {
                    if (idx == 0 || !norm[idx - 1].isLetterOrDigit()) {
                        found = idx
                        break
                    }
                    idx = norm.indexOf(st, idx + 1)
                }
                found
            }.minOrNull() ?: 0
            val start = (firstIdx - maxLen / 3).coerceAtLeast(0)
            val end = (start + maxLen).coerceAtMost(clean.length)
            val prefix = if (start > 0) "…" else ""
            val suffix = if (end < clean.length) "…" else ""
            return "$prefix${clean.substring(start, end).trim()}$suffix"
        }

        private fun levenshtein(a: String, b: String): Int {
            if (a == b) return 0
            if (a.isEmpty()) return b.length
            if (b.isEmpty()) return a.length
            val prev = IntArray(b.length + 1) { it }
            val curr = IntArray(b.length + 1)
            for (i in 1..a.length) {
                curr[0] = i
                for (j in 1..b.length) {
                    val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                    curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
                }
                System.arraycopy(curr, 0, prev, 0, prev.size)
            }
            return prev[b.length]
        }
    }

    @Volatile
    private var db: SQLiteDatabase? = null

    @Volatile
    private var cachedSynonymTerms: List<String>? = null

    private fun openDb(): SQLiteDatabase {
        db?.let { if (it.isOpen) return it }
        synchronized(this) {
            db?.let { if (it.isOpen) return it }
            val dbFile = ensureUnpacked()
            val opened = SQLiteDatabase.openDatabase(
                dbFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY
            )
            db = opened
            return opened
        }
    }

    private fun ensureUnpacked(): File {
        val dbFile = context.getDatabasePath(DB_FILE_NAME)
        val versionMarker = File(dbFile.parentFile, "$DB_FILE_NAME.ver")
        val needExtract = !dbFile.exists() ||
            dbFile.length() < 1_000_000L ||
            !versionMarker.exists() ||
            versionMarker.readText().trim() != EXPECTED_SCHEMA_VERSION

        if (needExtract) {
            dbFile.parentFile?.mkdirs()
            val tmpFile = File(dbFile.parentFile, "$DB_FILE_NAME.tmp")
            val assetStream: InputStream = try {
                context.assets.open(DB_FILE_NAME)
            } catch (_: FileNotFoundException) {
                context.assets.open(ASSET_GZ_NAME)
            }
            BufferedInputStream(assetStream, 65536).use { buffered ->
                buffered.mark(2)
                val b0 = buffered.read()
                val b1 = buffered.read()
                buffered.reset()
                val isGzip = (b0 == 0x1F && b1 == 0x8B)
                val source: InputStream = if (isGzip) GZIPInputStream(buffered, 65536) else buffered
                source.use { input ->
                    FileOutputStream(tmpFile).use { out ->
                        input.copyTo(out, 65536)
                    }
                }
            }
            if (dbFile.exists()) dbFile.delete()
            tmpFile.renameTo(dbFile)
            versionMarker.writeText(EXPECTED_SCHEMA_VERSION)
        }
        return dbFile
    }

    fun getMeta(): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        openDb().rawQuery("SELECT key, value FROM db_meta", null).use { c ->
            while (c.moveToNext()) {
                result[c.getString(0)] = c.getString(1)
            }
        }
        return result
    }

    fun getCategories(): List<Pair<String, Int>> {
        val list = ArrayList<Pair<String, Int>>()
        openDb().rawQuery(
            "SELECT category, COUNT(*) FROM protocols GROUP BY category ORDER BY category",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(c.getString(0) to c.getInt(1))
            }
        }
        return list
    }

    fun listByCategory(category: String?, limit: Int = 500): List<ClinicalProtocolSummary> {
        val sql = if (category.isNullOrBlank()) {
            "SELECT id, title, category, decree_number, decree_date, audience, source, source_url, icd_summary, section_count, char_count FROM protocols ORDER BY category, title LIMIT ?"
        } else {
            "SELECT id, title, category, decree_number, decree_date, audience, source, source_url, icd_summary, section_count, char_count FROM protocols WHERE category = ? ORDER BY title LIMIT ?"
        }
        val args = if (category.isNullOrBlank()) arrayOf(limit.toString()) else arrayOf(category, limit.toString())
        val out = ArrayList<ClinicalProtocolSummary>()
        openDb().rawQuery(sql, args).use { c ->
            while (c.moveToNext()) {
                out.add(readSummaryRow(c))
            }
        }
        return out
    }

    fun getProtocolSummary(id: String): ClinicalProtocolSummary? =
        listByIds(listOf(id)).firstOrNull()

    fun listByIds(ids: List<String>): List<ClinicalProtocolSummary> {
        if (ids.isEmpty()) return emptyList()
        val placeholders = ids.joinToString(",") { "?" }
        val out = ArrayList<ClinicalProtocolSummary>()
        openDb().rawQuery(
            "SELECT id, title, category, decree_number, decree_date, audience, source, source_url, icd_summary, section_count, char_count FROM protocols WHERE id IN ($placeholders) ORDER BY category, title",
            ids.toTypedArray()
        ).use { c ->
            while (c.moveToNext()) {
                out.add(readSummaryRow(c))
            }
        }
        return out
    }

    /** Загружает только содержание (TOC) протокола без чтения полных текстов глав. */
    fun getProtocolToc(protocolId: String): List<ProtocolTocItem> {
        val out = ArrayList<ProtocolTocItem>()
        openDb().rawQuery(
            "SELECT id, section_order, level, title, LENGTH(content) FROM protocol_sections WHERE protocol_id = ? ORDER BY section_order",
            arrayOf(protocolId)
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    ProtocolTocItem(
                        id = c.getLong(0),
                        sectionOrder = c.getInt(1),
                        level = c.getInt(2),
                        title = c.getString(3),
                        charLength = c.getInt(4)
                    )
                )
            }
        }
        return out
    }

    /** Лениво загружает дословный текст одного пункта содержания. */
    fun getSectionContent(sectionId: Long): ProtocolSectionFull? {
        openDb().rawQuery(
            "SELECT id, section_order, level, title, content FROM protocol_sections WHERE id = ?",
            arrayOf(sectionId.toString())
        ).use { c ->
            if (c.moveToFirst()) {
                return ProtocolSectionFull(
                    id = c.getLong(0),
                    sectionOrder = c.getInt(1),
                    level = c.getInt(2),
                    title = c.getString(3),
                    content = c.getString(4)
                )
            }
        }
        return null
    }

    /** Загружает все разделы протокола в строгом порядке оригинала (полный дословный текст). */
    fun getAllProtocolSections(protocolId: String): List<ProtocolSectionFull> {
        val out = ArrayList<ProtocolSectionFull>()
        openDb().rawQuery(
            "SELECT id, section_order, level, title, content FROM protocol_sections WHERE protocol_id = ? ORDER BY section_order",
            arrayOf(protocolId)
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    ProtocolSectionFull(
                        id = c.getLong(0),
                        sectionOrder = c.getInt(1),
                        level = c.getInt(2),
                        title = c.getString(3),
                        content = c.getString(4)
                    )
                )
            }
        }
        return out
    }

    /** Поиск внутри конкретного открытого протокола (возвращает главы, где все искомые слова есть в одном абзаце или заголовке). */
    fun searchWithinProtocol(protocolId: String, query: String): List<ProtocolSectionHit> {
        val stems = extractSearchStems(query)
        if (stems.isEmpty()) return emptyList()
        val ftsExpr = stems.joinToString(" ") { "$it*" }
        val out = ArrayList<ProtocolSectionHit>()
        try {
            openDb().rawQuery(
                """
                SELECT ps.id, ps.section_order, ps.title, ps.content
                FROM sections_fts sf
                JOIN protocol_sections ps ON ps.id = sf.docid
                WHERE ps.protocol_id = ? AND sections_fts MATCH ?
                ORDER BY ps.section_order
                LIMIT 100
                """.trimIndent(),
                arrayOf(protocolId, ftsExpr)
            ).use { c ->
                while (c.moveToNext()) {
                    val secId = c.getLong(0)
                    val secOrder = c.getInt(1)
                    val secTitle = c.getString(2) ?: ""
                    val secContent = c.getString(3) ?: ""
                    val titleMatches = paragraphContainsAllStems(secTitle, stems)
                    val matchedParas = findMatchingParagraphs(secContent, stems)
                    if (stems.size >= 2 && !titleMatches && matchedParas.isEmpty()) {
                        continue
                    }
                    val snippetSource = matchedParas.firstOrNull() ?: secTitle
                    out.add(
                        ProtocolSectionHit(
                            sectionId = secId,
                            sectionOrder = secOrder,
                            sectionTitle = secTitle,
                            snippet = buildParagraphSnippet(snippetSource, stems)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            // Fallback to simple LIKE if query has special characters
        }
        return out
    }

    /**
     * Умный (недословный) поиск по всей базе клинических протоколов:
     * 1) Распознавание кодов МКБ-10 (включая кириллицу, пробелы и 3-значные рубрики).
     * 2) Расширение через медицинский тезаурус (синонимы, аббревиатуры, народные названия + связанные МКБ-10).
     * 3) Защита от опечаток по словарю тезауруса (Левенштейн).
     * 4) FTS4 префиксный поиск по стеммам (падежи) в заголовках, содержании и тегах.
     * 5) Полнотекстовый поиск по главам (sections_fts) при необходимости.
     */
    fun smartSearch(query: String, categoryFilter: String? = null, limit: Int = 30): List<ClinicalProtocolSummary> {
        val qNorm = query.trim().lowercase().replace('ё', 'е').replace(Regex("\\s+"), " ")
        if (qNorm.isEmpty()) return listByCategory(categoryFilter, limit)

        val database = openDb()
        val scoreMap = HashMap<String, Int>()
        val reasonMap = HashMap<String, String>()

        fun addScore(pid: String, pts: Int, reason: String) {
            scoreMap[pid] = (scoreMap[pid] ?: 0) + pts
            val cur = reasonMap[pid]
            if (cur == null) {
                reasonMap[pid] = reason
            } else if (pts >= 60 && !cur.contains(reason)) {
                reasonMap[pid] = "$cur • $reason"
            }
        }

        // 1. Direct ICD-10 lookup
        val icd = normalizeIcdQuery(qNorm)
        if (icd != null) {
            val prefix = icd.substringBefore('.')
            database.rawQuery(
                "SELECT protocol_id, code, is_primary FROM protocol_icd_codes WHERE code = ? OR code_prefix = ?",
                arrayOf(icd, prefix)
            ).use { c ->
                while (c.moveToNext()) {
                    val pid = c.getString(0)
                    val code = c.getString(1)
                    val isPrim = c.getInt(2) == 1
                    val exactPts = if (code == icd) 150 else 90
                    val primPts = if (isPrim) 80 else 0
                    addScore(pid, exactPts + primPts, "МКБ-10 $code")
                }
            }
        }

        // 2. Medical thesaurus expansion
        val tokens = TOKEN_REGEX.findAll(qNorm).map { it.value }.toList()
        val expandedIcds = LinkedHashSet<String>()
        val expandedTerms = LinkedHashSet<String>()

        val synCandidates = ArrayList<String>()
        synCandidates.add(qNorm)
        if (tokens.size == 1) {
            tokens.filter { it.length >= 2 }.forEach { synCandidates.add(it) }
        }

        for (cand in synCandidates) {
            database.rawQuery(
                "SELECT expanded_terms, icd_prefixes FROM search_synonyms WHERE term = ? OR term LIKE ?",
                arrayOf(cand, "$cand%")
            ).use { c ->
                while (c.moveToNext()) {
                    c.getString(0).split(' ').filter { it.length >= 3 }.forEach { expandedTerms.add(it) }
                    c.getString(1).split(' ').filter { it.isNotBlank() }.forEach { expandedIcds.add(it) }
                }
            }
        }

        // 2b. Typo-tolerant fallback against synonym dictionary
        if (expandedIcds.isEmpty() && icd == null && qNorm.length >= 4) {
            val allSyns = cachedSynonymTerms ?: run {
                val list = ArrayList<String>()
                database.rawQuery("SELECT DISTINCT term FROM search_synonyms", null).use { c ->
                    while (c.moveToNext()) list.add(c.getString(0))
                }
                cachedSynonymTerms = list
                list
            }
            val maxDist = if (qNorm.length >= 7) 2 else 1
            val fuzzyMatches = allSyns
                .filter { kotlin.math.abs(it.length - qNorm.length) <= maxDist }
                .map { it to levenshtein(qNorm, it) }
                .filter { it.second <= maxDist }
                .sortedBy { it.second }
                .take(2)
            for ((matchedTerm, _) in fuzzyMatches) {
                database.rawQuery(
                    "SELECT expanded_terms, icd_prefixes FROM search_synonyms WHERE term = ?",
                    arrayOf(matchedTerm)
                ).use { c ->
                    while (c.moveToNext()) {
                        c.getString(0).split(' ').filter { it.length >= 3 }.forEach { expandedTerms.add(it) }
                        c.getString(1).split(' ').filter { it.isNotBlank() }.forEach { expandedIcds.add(it) }
                    }
                }
            }
        }

        if (expandedIcds.isNotEmpty()) {
            val placeholders = expandedIcds.joinToString(",") { "?" }
            database.rawQuery(
                "SELECT protocol_id, MAX(is_primary) FROM protocol_icd_codes WHERE code_prefix IN ($placeholders) GROUP BY protocol_id",
                expandedIcds.toTypedArray()
            ).use { c ->
                while (c.moveToNext()) {
                    val isPrim = c.getInt(1) == 1
                    addScore(c.getString(0), if (isPrim) 70 else 30, "синоним / МКБ-10")
                }
            }
        }

        // 3. FTS4 stemmed prefix search on protocols_fts
        val stems = extractSearchStems(qNorm)
        if (stems.isNotEmpty()) {
            val ftsQ = stems.joinToString(" ") { "$it*" }
            try {
                database.rawQuery(
                    "SELECT protocol_id, title FROM protocols_fts WHERE protocols_fts MATCH ? LIMIT 50",
                    arrayOf(ftsQ)
                ).use { c ->
                    while (c.moveToNext()) {
                        val pid = c.getString(0)
                        val title = c.getString(1) ?: ""
                        val inTitle = paragraphContainsAllStems(title, stems)
                        if (stems.size == 1) {
                            addScore(pid, if (inTitle) 130 else 65, if (inTitle) "название" else "содержание")
                        } else if (inTitle) {
                            addScore(pid, 130, "название")
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }

        // 4. Expanded terms OR search (single-word or exact multi-word thesaurus phrase)
        if (scoreMap.size < limit && expandedTerms.isNotEmpty() && (tokens.size == 1 || expandedIcds.isNotEmpty())) {
            val orQ = expandedTerms.take(8).joinToString(" OR ") { "${stemRussianWord(it)}*" }
            try {
                database.rawQuery(
                    "SELECT protocol_id FROM protocols_fts WHERE protocols_fts MATCH ? LIMIT 40",
                    arrayOf(orQ)
                ).use { c ->
                    while (c.moveToNext()) {
                        addScore(c.getString(0), 55, "тезаурус")
                    }
                }
            } catch (_: Exception) {
            }
        }

        // 4b. Paragraph-level full-text search in sections_fts
        if (scoreMap.size < limit && stems.isNotEmpty()) {
            val ftsQ = stems.joinToString(" ") { "$it*" }
            try {
                val seenPids = HashSet<String>()
                database.rawQuery(
                    """
                    SELECT ps.protocol_id, ps.title, ps.content
                    FROM sections_fts sf
                    JOIN protocol_sections ps ON ps.id = sf.docid
                    WHERE sections_fts MATCH ?
                    LIMIT 180
                    """.trimIndent(),
                    arrayOf(ftsQ)
                ).use { c ->
                    while (c.moveToNext()) {
                        val pid = c.getString(0)
                        if (pid in seenPids) continue
                        val secTitle = c.getString(1) ?: ""
                        val secContent = c.getString(2) ?: ""
                        val matches = stems.size == 1 ||
                                paragraphContainsAllStems(secTitle, stems) ||
                                findMatchingParagraphs(secContent, stems).isNotEmpty()
                        if (matches) {
                            seenPids.add(pid)
                            addScore(
                                pid,
                                if (stems.size >= 2) 50 else 25,
                                if (stems.size >= 2) "в одном абзаце" else "в тексте протокола"
                            )
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }

        if (scoreMap.isEmpty()) return emptyList()

        val rankedIds = scoreMap.entries
            .sortedByDescending { it.value }
            .take(limit * 2)
            .map { it.key }

        val placeholders = rankedIds.joinToString(",") { "?" }
        val byId = HashMap<String, ClinicalProtocolSummary>()
        database.rawQuery(
            "SELECT id, title, category, decree_number, decree_date, audience, source, source_url, icd_summary, section_count, char_count FROM protocols WHERE id IN ($placeholders)",
            rankedIds.toTypedArray()
        ).use { c ->
            while (c.moveToNext()) {
                val item = readSummaryRow(c)
                if (categoryFilter.isNullOrBlank() || item.category == categoryFilter) {
                    byId[item.id] = item.copy(
                        matchReason = reasonMap[item.id] ?: "",
                        matchScore = scoreMap[item.id] ?: 0
                    )
                }
            }
        }

        return rankedIds.mapNotNull { byId[it] }.take(limit)
    }

    private fun readSummaryRow(c: android.database.Cursor): ClinicalProtocolSummary {
        return ClinicalProtocolSummary(
            id = c.getString(0),
            title = c.getString(1),
            category = c.getString(2),
            decreeNumber = c.getString(3),
            decreeDate = c.getString(4),
            audience = c.getString(5),
            source = c.getString(6),
            sourceUrl = c.getString(7),
            icdSummary = c.getString(8),
            sectionCount = c.getInt(9),
            charCount = c.getInt(10)
        )
    }

    fun close() {
        db?.close()
        db = null
    }
}
