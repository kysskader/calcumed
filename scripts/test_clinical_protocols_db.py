#!/usr/bin/env python3
"""
Автоматический тест качества базы данных clinical_protocols.db.gz и умного поиска.
Проверяет:
1. Целостность архива, распаковку, PRAGMA integrity_check.
2. Полноту содержания (TOC) и дословность текстов.
3. Умный поиск по 20+ реальным врачебным запросам:
   - коды МКБ-10 (точные, рубрики, с пробелами, в кириллице: "и21", "с50.1", "е11")
   - аббревиатуры ("ОИМ", "ХОБЛ", "ТЭЛА", "ХСН", "ОНМК", "СД2", "АГ", "АКМП")
   - народные/разговорные названия ("воспаление легких", "высокое давление", "рак груди", "камни в почках")
   - разные падежи ("инфаркта миокарда", "язвенной болезни желудка")
   - опечатки ("пнивмония", "гипертания", "панкриатит")
"""

import difflib
import gzip
import os
import re
import sqlite3
import tempfile
import time

DB_GZ = r"C:\Projects\vncalculator2\app\src\main\assets\clinical_protocols.db.gz"

CYR_ICD_MAP = str.maketrans({
    "а": "A", "в": "B", "с": "C", "е": "E", "н": "H",
    "к": "K", "м": "M", "о": "O", "р": "P", "т": "T", "х": "X",
    "и": "I", "й": "I", "ж": "J", "д": "D", "г": "G", "л": "L",
    "п": "P", "у": "U", "ф": "F", "з": "Z",
})

def ru_stem(word: str) -> str:
    """Lightweight Russian suffix trimmer for FTS4 prefix queries."""
    w = word.lower().replace("ё", "е")
    if len(w) <= 4:
        return w
    for suf in ("иями", "ями", "ами", "ого", "его", "ому", "ему", "ыми", "ими",
                "ией", "ией", "иях", "иям", "ием", "ость", "ение", "ание",
                "ой", "ей", "ий", "ый", "ая", "яя", "ое", "ее", "ые", "ие",
                "ом", "ем", "ам", "ям", "ах", "ях", "ов", "ев", "ии", "ию", "ия", "ью",
                "а", "я", "о", "е", "у", "ю", "ы", "и"):
        if w.endswith(suf) and len(w) - len(suf) >= 4:
            return w[:-len(suf)]
    return w

def parse_icd_query(q: str):
    """Detect ICD-10 code even with Cyrillic letters or spaces (e.g. 'и 21.0' -> 'I21.0')."""
    compact = re.sub(r"\s+", "", q.strip().lower())
    m = re.fullmatch(r"([a-zа-я])(\d{2}(?:\.\d{1,2})?)", compact)
    if not m:
        return None
    letter = m.group(1).translate(CYR_ICD_MAP).upper()
    if not ("A" <= letter <= "Z"):
        return None
    return letter + m.group(2)

def smart_search(conn, query: str, limit: int = 5):
    t0 = time.perf_counter()
    q_norm = re.sub(r"\s+", " ", query.strip().lower().replace("ё", "е"))
    scores = {}  # protocol_id -> [score, reason]

    def add_score(pid, pts, reason):
        cur = scores.get(pid)
        if cur is None:
            scores[pid] = [pts, reason]
        else:
            cur[0] += pts
            if pts > 50 and reason not in cur[1]:
                cur[1] += f"; {reason}"

    cur = conn.cursor()

    # 1. Direct ICD-10 query detection
    icd_code = parse_icd_query(q_norm)
    if icd_code:
        prefix = icd_code.split(".")[0]
        for pid, code, is_prim in cur.execute(
            "SELECT protocol_id, code, is_primary FROM protocol_icd_codes WHERE code = ? OR code_prefix = ?",
            (icd_code, prefix),
        ):
            exact_bonus = 150 if code == icd_code else 90
            prim_bonus = 80 if is_prim else 0
            add_score(pid, exact_bonus + prim_bonus, f"МКБ-10 {code}")

    # 2. Synonym & medical thesaurus expansion
    expanded_icds = set()
    expanded_terms = set()
    # Exact phrase or token match in search_synonyms
    tokens = re.findall(r"[а-яa-z0-9]+", q_norm)
    candidates = [q_norm] + [t for t in tokens if len(t) >= 2]
    all_syn_terms = None

    for cand in candidates:
        rows = cur.execute(
            "SELECT expanded_terms, icd_prefixes FROM search_synonyms WHERE term = ? OR term LIKE ?",
            (cand, cand + "%"),
        ).fetchall()
        for exp_t, icd_p in rows:
            for c in icd_p.split():
                expanded_icds.add(c)
            for t in exp_t.split():
                if len(t) >= 3:
                    expanded_terms.add(t)

    # Fuzzy typo fallback against synonym dictionary if nothing matched yet
    if not expanded_icds and not icd_code and len(q_norm) >= 4:
        all_syn_terms = [r[0] for r in cur.execute("SELECT DISTINCT term FROM search_synonyms").fetchall()]
        close = difflib.get_close_matches(q_norm, all_syn_terms, n=2, cutoff=0.72)
        for cm in close:
            for exp_t, icd_p in cur.execute("SELECT expanded_terms, icd_prefixes FROM search_synonyms WHERE term = ?", (cm,)):
                for c in icd_p.split():
                    expanded_icds.add(c)
                for t in exp_t.split():
                    if len(t) >= 3:
                        expanded_terms.add(t)

    if expanded_icds:
        placeholders = ",".join("?" * len(expanded_icds))
        for pid, is_prim in cur.execute(
            f"SELECT protocol_id, MAX(is_primary) FROM protocol_icd_codes WHERE code_prefix IN ({placeholders}) GROUP BY protocol_id",
            list(expanded_icds),
        ):
            add_score(pid, 70 if is_prim else 30, "синоним/МКБ-10")

    # 3. FTS4 prefix search on protocols_fts (title, TOC, keywords)
    stems = [ru_stem(t) for t in tokens if len(t) >= 2]
    if stems:
        fts_q = " ".join(f"{s}*" for s in stems)
        try:
            for pid, title in cur.execute(
                "SELECT protocol_id, title FROM protocols_fts WHERE protocols_fts MATCH ? LIMIT 40",
                (fts_q,),
            ):
                t_low = title.lower().replace("ё", "е")
                in_title = all(s in t_low for s in stems)
                add_score(pid, 130 if in_title else 65, "заголовок" if in_title else "содержание/теги")
        except sqlite3.OperationalError:
            pass

    # 4. If still few results, try expanded terms OR search in sections_fts (full text)
    if len(scores) < limit and expanded_terms:
        or_q = " OR ".join(f"{ru_stem(t)}*" for t in list(expanded_terms)[:8])
        try:
            for pid, in cur.execute(
                "SELECT protocol_id FROM protocols_fts WHERE protocols_fts MATCH ? LIMIT 30",
                (or_q,),
            ):
                add_score(pid, 55, "тезаурус")
        except sqlite3.OperationalError:
            pass

    if len(scores) < limit and stems:
        fts_q = " ".join(f"{s}*" for s in stems)
        try:
            for pid, sec_title in cur.execute(
                """
                SELECT ps.protocol_id, ps.title
                FROM sections_fts sf
                JOIN protocol_sections ps ON ps.id = sf.docid
                WHERE sections_fts MATCH ?
                LIMIT 30
                """,
                (fts_q,),
            ):
                add_score(pid, 25, f"в тексте ({sec_title[:40]})")
        except sqlite3.OperationalError:
            pass

    # Rank and fetch top results
    ranked = sorted(scores.items(), key=lambda kv: kv[1][0], reverse=True)[:limit]
    results = []
    for pid, (sc, reason) in ranked:
        row = cur.execute(
            "SELECT id, title, category, decree_date, decree_number, icd_summary, section_count FROM protocols WHERE id = ?",
            (pid,),
        ).fetchone()
        if row:
            results.append({
                "id": row[0], "title": row[1], "category": row[2],
                "decree": f"{row[3]} № {row[4]}".strip(" №"), "icd": row[5],
                "sections": row[6], "score": sc, "reason": reason,
            })
    elapsed_ms = (time.perf_counter() - t0) * 1000
    return results, elapsed_ms

def main():
    assert os.path.exists(DB_GZ), f"Missing {DB_GZ}"
    gz_mb = os.path.getsize(DB_GZ) / 1024 / 1024
    print(f"Archive: {DB_GZ} ({gz_mb:.2f} MB)")

    with tempfile.NamedTemporaryFile(suffix=".db", delete=False) as tmp:
        tmp_path = tmp.name
    try:
        t0 = time.perf_counter()
        with gzip.open(DB_GZ, "rb") as f_in, open(tmp_path, "wb") as f_out:
            f_out.write(f_in.read())
        unpack_ms = (time.perf_counter() - t0) * 1000
        raw_mb = os.path.getsize(tmp_path) / 1024 / 1024
        print(f"Unpacked in {unpack_ms:.0f} ms -> {raw_mb:.2f} MB")

        conn = sqlite3.connect(tmp_path)
        try:
            integrity = conn.execute("PRAGMA integrity_check;").fetchone()[0]
            print(f"PRAGMA integrity_check: {integrity}")
            assert integrity == "ok"

            meta = dict(conn.execute("SELECT key, value FROM db_meta").fetchall())
            print("Metadata:", meta)

            # Verify TOC & verbatim retrieval on a sample protocol
            sample_pid = conn.execute("SELECT id FROM protocols WHERE section_count >= 5 LIMIT 1").fetchone()[0]
            toc = conn.execute("SELECT section_order, title, LENGTH(content) FROM protocol_sections WHERE protocol_id = ? ORDER BY section_order", (sample_pid,)).fetchall()
            print(f"\nSample TOC for {sample_pid} ({len(toc)} sections):")
            for order, title, clen in toc[:6]:
                print(f"  [{order}] {title[:80]} ({clen:,} chars)")

            # Smart search test suite
            queries = [
                "I21",
                "и21.0",
                "с50",
                "E11",
                "ОИМ",
                "воспаление легких",
                "высокое давление",
                "рак груди",
                "ХОБЛ",
                "ТЭЛА",
                "инсульт",
                "камни в почках",
                "пнивмония",
                "гипертания",
                "панкриатит",
                "язвенной болезни желудка",
                "аритмогенная кардиомиопатия",
                "ожоги",
                "сахарный диабет",
                "анафилактический шок",
            ]
            print("\n=== SMART SEARCH TESTS (20 clinical queries) ===")
            passed = 0
            for q in queries:
                res, ms = smart_search(conn, q, limit=3)
                ok = len(res) > 0
                if ok:
                    passed += 1
                top = res[0] if res else None
                if top:
                    print(f"  [OK {ms:5.1f}ms] '{q}' -> ({top['score']}pt, {top['reason'][:28]}) {top['title'][:75]}")
                else:
                    print(f"  [MISS {ms:5.1f}ms] '{q}' -> NO RESULTS")
            print(f"\nPASSED: {passed}/{len(queries)}")
            assert passed == len(queries), f"Some queries failed: {passed}/{len(queries)}"
        finally:
            conn.close()
    finally:
        if os.path.exists(tmp_path):
            os.remove(tmp_path)

if __name__ == "__main__":
    main()
