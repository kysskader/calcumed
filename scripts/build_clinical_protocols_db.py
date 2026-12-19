#!/usr/bin/env python3
"""
Сборщик офлайн SQLite-базы данных клинических протоколов МЗ РБ для приложения «КалькуМед».
- 100% дословное хранение текстов с разбивкой на тематическое содержание (Главы, Разделы, Приложения).
- Совместимость с Android API 26+ (FTS4 unicode61, без внешних зависимостей).
- Умный поиск: нормализация МКБ-10 (включая кириллицу), 120+ групп медицинских синонимов и аббревиатур,
  русский стемминг (префиксный поиск), приоритет по заголовку / основным МКБ-10 / содержанию.
"""

import gzip
import json
import os
import re
import shutil
import sqlite3
from datetime import datetime, timezone

SCRATCH = r"C:\Users\HOME\.gemini\antigravity\brain\b24388bc-8a93-4529-bf9b-778101a416f2\scratch"
OCR_SCRATCH = r"C:\Users\HOME\.gemini\antigravity\brain\bdc7a7b0-21a8-4fb6-89e1-cc7f9c75f822\scratch"
OCR_OVERRIDE_FILES = {
    "mz_a58ecbf12a5f": os.path.join(OCR_SCRATCH, "ocr_a58ecbf12a5f.txt"),
    "mz_1f560245870f": os.path.join(OCR_SCRATCH, "ocr_1f560245870f.txt"),
    "nb_63": os.path.join(OCR_SCRATCH, "ocr_nb_63.txt"),
    # 9 scan-only PDFs recovered via Windows Russian OCR (v15)
    "mz_65aac97d832f": os.path.join(OCR_SCRATCH, "ocr_mz_65aac97d832f.txt"),
    "mz_0dcdc1c727a8": os.path.join(OCR_SCRATCH, "ocr_mz_0dcdc1c727a8.txt"),
    "mz_55eaaa06a94d": os.path.join(OCR_SCRATCH, "ocr_mz_55eaaa06a94d.txt"),
    "mz_6a636e79a83e": os.path.join(OCR_SCRATCH, "ocr_mz_6a636e79a83e.txt"),
    "mz_b899a1cbe56e": os.path.join(OCR_SCRATCH, "ocr_mz_b899a1cbe56e.txt"),
    "mz_ddf5f1a37e9a": os.path.join(OCR_SCRATCH, "ocr_mz_ddf5f1a37e9a.txt"),
    "mz_dea9aa5c9f5e": os.path.join(OCR_SCRATCH, "ocr_mz_dea9aa5c9f5e.txt"),
    "mz_e854b57e7d0e": os.path.join(OCR_SCRATCH, "ocr_mz_e854b57e7d0e.txt"),
    "mz_f0eb3adb590d": os.path.join(OCR_SCRATCH, "ocr_mz_f0eb3adb590d.txt"),
}
SKIP_PROTOCOL_IDS = {"nb_62"}  # Duplicate of official Пост. МЗ РБ № 40 от 02.05.2025 (mz_b485d3929cba)
OLD_TABULAR_SECTIONS_CACHE = os.path.join(OCR_SCRATCH, "old_tabular_sections_cache.json")
PYMUPDF_TABLES_CACHE = os.path.join(OCR_SCRATCH, "pymupdf_tables_cache.json")
DIAGRAMS_MANIFEST = os.path.join(OCR_SCRATCH, "diagrams_manifest.json")
MERGED_JSON = os.path.join(SCRATCH, "all_protocols_merged.json")
PROJECT_DIR = r"C:\Projects\vncalculator2"
ASSETS_DIR = os.path.join(PROJECT_DIR, "app", "src", "main", "assets")
OUT_DB = os.path.join(SCRATCH, "clinical_protocols.db")
OUT_DB_GZ = os.path.join(ASSETS_DIR, "clinical_protocols.db.gz")

PUA_REPLACEMENTS = {
    "\uf061": "α",
    "\uf062": "β",
    "\uf064": "δ",
    "\uf067": "γ",
    "\uf06d": "μ",
    "\uf044": "Δ",
    "\uf049": "I",
    "\uf04e": "N",
    "\uf0ab": "↔",
    "\uf0ad": "↑",
    "\uf0af": "↓",
    "\uf068": "↑",
    "\uf069": "↓",
    "\uf06e": "↔",
    "\uf02d": "−",
    "\uf0b7": "•",
    "\uf03c": "<",
    "\uf03e": ">",
    "\uf03d": "=",
    "\uf02a": "*",
    "\uf0b3": "≥",
    "\uf0a3": "≤",
    "\uf0b1": "±",
    "\uf0b4": "×",
    "\uf0b0": "°",
    "\uf020": " ",
    "\uf03f": "≤",
    "\uf05b": "[",
    "\uf05d": "]",
    "\uf0e6": "(",
    "\uf0e7": "(",
    "\uf0e8": "(",
    "\uf0f6": ")",
    "\uf0f7": ")",
    "\uf0f8": ")",
    "\uf05f": "_",
    "\ufffd": "",
}
_PUA_TRANS = str.maketrans(PUA_REPLACEMENTS)
_RE_CTRL_AND_RESIDUAL_PUA = re.compile(r"[\x00-\x08\x0b\x0c\x0e-\x1f\u00ad\ue000-\uf8ff]")
_RE_UUID_LINE = re.compile(r"^\s*[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\s*$", re.I)
_RE_PAGE_NUM_LINE = re.compile(r"^\s*[-–—]?\s*\d{1,3}\s*[-–—]?\s*$")
_RE_TABLE_COL_NUMS = re.compile(r"^\s*1(?:\s+\d{1,2}){2,11}\s*$")
_RE_PRAVO_FOOTER = re.compile(r"^\s*Национальный правовой Интернет-портал Республики Беларусь.*$", re.I)
_RE_LONG_UNDERSCORES = re.compile(r"_{10,}")
_RE_ICD_EXTRACT = re.compile(r"\b([A-Z]\d{2}(?:\.\d{1,2})?)\b")
_RE_DUP_WORD = re.compile(r"\b([А-Яа-яЁё]{3,})\s+\1\b", re.I)
_RE_BOX_TOP = re.compile(r"^\s*[┌╔][─═┬╦┴╩┼╬]+[┐╗]\s*$")
_RE_BOX_BOT = re.compile(r"^\s*[└╚][─═┬╦┴╩┼╬]+[┘╝]\s*$")
_RE_BOX_MID = re.compile(r"^\s*[├╠][─═┬╦┴╩┼╬]+[┤╣]\s*$")
_RE_BOX_ARROW = re.compile(r"^\s*(?:[│|]\s*(?:\\/|V|v|▼|↓)?|(?:\\/|V|▼|↓)|[-─]+>|<[-─]+)\s*$")

def _convert_box_flowcharts(text: str) -> str:
    """Convert Unicode box-drawing ASCII flowcharts (e.g. Emergency Medicine Order 1030) into clean [STEP] cards and [ARROW] markers."""
    if "┌" not in text and "└" not in text:
        return text
    lines = text.splitlines()
    out = []
    in_box = False
    box_lines = []

    def flush_box():
        nonlocal box_lines
        cleaned = [ln.strip() for ln in box_lines if ln.strip()]
        if cleaned:
            # Join wrapped prose inside box, preserving numbered/sub-item lines
            merged = []
            for cl in cleaned:
                if re.match(r"^(?:\d+[\.\)]|[а-я]\)|[-–—•])", cl) or cl.endswith(":") or not merged:
                    merged.append(cl)
                elif merged[-1].endswith((";", ":", ".")):
                    merged.append(cl)
                else:
                    merged[-1] = merged[-1] + " " + cl
            out.append("[STEP] " + " || ".join(merged))
        box_lines = []

    for raw in lines:
        s = raw.strip()
        if _RE_BOX_TOP.match(s):
            if in_box:
                flush_box()
            in_box = True
            box_lines = []
            continue
        if _RE_BOX_BOT.match(s):
            if in_box:
                flush_box()
                in_box = False
            continue
        if _RE_BOX_MID.match(s):
            if in_box:
                flush_box()
            continue
        if in_box:
            # Strip box side borders │ and clean inner text
            inner = re.sub(r"[│┌┐└┘├┤┬┴┼─═]+", " ", s).strip()
            if inner:
                box_lines.append(inner)
            continue
        # Outside box: turn vertical connector arrows (│ / \/ / V) into clean [ARROW]
        if _RE_BOX_ARROW.match(s):
            if out and out[-1] != "[ARROW]" and out[-1].startswith("[STEP]"):
                out.append("[ARROW]")
            continue
        # Strip stray box characters on non-box lines
        if any(c in s for c in "┌┐└┘├┤┬┴┼─│"):
            cleaned_s = re.sub(r"[┌┐└┘├┤┬┴┼─│]+", " ", s).strip()
            if cleaned_s:
                out.append(cleaned_s)
        else:
            out.append(raw)

    if in_box:
        flush_box()
    return "\n".join(out)
_RE_COVER_GARBLE = re.compile(r"(?:«_\{?\}?f_»|U'_w|ЗА\s+ГАД\s+/|Mr-r\s+№|^\s*\.[A-Za-z]_\.\s*$)")
_RE_BEL_LETTERHEAD = re.compile(r"^\s*(?:МІНІСТЭРСТВА|МППСТЭРСТВА|М[IІШ]{1,2}[IІ]?[CС]ТЭР[CС]ТВА|MIHICTЭPCTBA|АХО\s*ВЫ\s+ЗДАРО[УЎ]Я|РЭСПУБЛ[ІIЖ][KК][ІI1]?\s*БЕЛАРУСЬ|ПАСТАНОВА|ЗАГАД|ЗА\s+ГАД|ЗАГД|г\.\s*М[іi]нск|г\.\s*MiHck)\s*$", re.I)
_RE_RUS_LETTERHEAD = re.compile(r"^\s*(?:МИНИСТЕРСТВО|ЗДРАВООХРАНЕНИЯ|РЕСПУБЛИ\s*КИ\s+БЕЛАРУСЬ|ПОСТАНОВЛЕНИЕ|ПРИКАЗ)\s*$", re.I)

def _is_ocr_noise_line(line: str) -> bool:
    s = line.strip()
    if not s:
        return False
    if _RE_COVER_GARBLE.search(s):
        return True
    # Short lines with heavy punctuation/symbol soup (e.g., handwritten date/signature OCR from MoH cover page)
    if 3 <= len(s) <= 75 and not s.startswith("|"):
        weird = sum(1 for c in s if c in "{}[]<>|\\'~`^;=$_")
        if weird >= 4 and weird / max(1, len(s.replace(" ", ""))) > 0.22:
            return True
    return False

# Compound Russian word prefixes where hyphen MUST be kept when rejoining line breaks
_COMPOUND_HYPHEN_PREFIXES = (
    "врач", "акушер", "медсестр", "личностно", "клинико", "лечебно", "санитарно",
    "инфекционно", "сердечно", "нервно", "опорно", "желудочно", "моче", "костно",
    "мягко", "верхне", "нижне", "средне", "остро", "хронически", "иммуно", "нейро",
    "кардио", "гастро", "бронхо", "уро", "нефро", "онко", "гемато", "эндо", "микро",
    "макро", "мини", "поли", "моно", "анти", "противо", "пост", "пре", "суб", "транс",
    "ультра", "рентгено", "электро", "эхо", "допплеро", "физио", "психо", "социально",
    "медико", "организационно", "информационно", "лабораторно", "инструментально",
    "дифференциально", "этио", "пато", "анатомо", "морфо", "био", "химио", "лучево",
    "радио", "видео", "теле", "альфа", "бета", "гамма", "дельта", "экспресс", "тест",
    "онлайн", "офлайн", "интернет", "нормативно", "функционально", "челюстно",
    "материально", "ауто", "алло", "ксено", "гомо", "гетеро", "эпи", "пери", "пара",
    "интра", "экстра", "ретро", "анте", "инфра", "супра", "гипо", "гипер", "нормо",
    "диз", "дис", "ре", "де", "вице", "экс", "кое", "пол", "по", "из", "под",
    "воспалительно", "дегенеративно", "дистрофически", "некротическ", "язвенно",
    "гнойно", "септико", "токсико", "аллергическ", "лимфо", "ангио", "тромбо",
    "геморрагическ", "ишемическ", "атеро", "артерио", "вено", "капилляро",
    "респираторно", "вентиляционно", "перфузионно", "метаболически", "эндокринно",
)

def _should_keep_hyphen(left: str, right: str) -> bool:
    l = left.lower()
    r = right.lower()
    if any(ch.isdigit() for ch in left) or (left.isupper() and len(left) <= 5):
        return True
    if l.endswith(("о", "е")) and len(l) >= 5 and len(r) >= 5:
        for p in _COMPOUND_HYPHEN_PREFIXES:
            if l.startswith(p):
                return True
    for p in ("врач", "акушер", "альфа", "бета", "гамма", "дельта", "экспресс", "тест", "онлайн", "офлайн", "интернет", "вице", "экс", "кое"):
        if l.startswith(p):
            return True
    if r in ("то", "либо", "нибудь", "таки", "ка", "де"):
        return True
    return False

def _fix_hyphenations(text: str) -> str:
    # 1. Fix hyphen at end of line: "меди-\nцинской" -> "медицинской", "врача-\nспециалиста" -> "врача-специалиста"
    def repl_nl(m):
        left, right = m.group(1), m.group(2)
        return f"{left}-{right}" if _should_keep_hyphen(left, right) else f"{left}{right}"
    text = re.sub(r"([А-Яа-яЁёA-Za-z0-9]{2,})-[ \t]*\n[ \t]*([а-яёa-z]{2,})", repl_nl, text)
    # 2. Fix inline broken hyphen with stray space: "диагно- стика" -> "диагностика" (but keep " — " dashes!)
    def repl_sp(m):
        left, right = m.group(1), m.group(2)
        return f"{left}-{right}" if _should_keep_hyphen(left, right) else f"{left}{right}"
    text = re.sub(r"([А-Яа-яЁёA-Za-z0-9]{2,})-[ \t]+([а-яёa-z]{2,})", repl_sp, text)
    return text

def _is_md_table_line(line: str) -> bool:
    s = line.strip()
    return len(s) >= 5 and s.startswith("|") and s.endswith("|") and s.count("|") >= 3

def _is_md_sep_line(line: str) -> bool:
    s = line.strip()
    if not _is_md_table_line(s):
        return False
    cells = [c.strip() for c in s[1:-1].split("|")]
    return all(not c or re.fullmatch(r":?-{2,}:?", c) for c in cells)

def _merge_split_markdown_tables(text: str) -> str:
    """Seamlessly merge consecutive multi-page Markdown tables separated only by blank lines or 'Продолжение/Окончание таблицы'."""
    if "| --- |" not in text:
        return text
    lines = text.splitlines()
    # Parse into alternating non-table and table segments
    segments = []
    i = 0
    while i < len(lines):
        if _is_md_table_line(lines[i]):
            t_lines = []
            while i < len(lines) and _is_md_table_line(lines[i]):
                t_lines.append(lines[i].strip())
                i += 1
            ncols = t_lines[0].count("|") - 1
            segments.append(["table", t_lines, ncols])
        else:
            o_lines = []
            while i < len(lines) and not _is_md_table_line(lines[i]):
                o_lines.append(lines[i])
                i += 1
            segments.append(["other", o_lines, 0])

    merged = []
    idx = 0
    while idx < len(segments):
        seg = segments[idx]
        if seg[0] == "table" and len(merged) >= 2 and merged[-1][0] == "other" and merged[-2][0] == "table":
            between = [l.strip() for l in merged[-1][1] if l.strip()]
            prev_tbl = merged[-2]
            is_page_break_bridge = (
                not between or (
                    len(between) <= 2 and all(
                        re.match(r"^(?:Продолжение|Окончание)\s+таблиц|\d{1,3}$", b, re.I) for b in between
                    )
                )
            )
            if prev_tbl[2] == seg[2] and is_page_break_bridge:
                # Merge seg's rows into prev_tbl, dropping duplicate separator and repeated header row
                prev_header = prev_tbl[1][0].lower()
                add_lines = seg[1]
                start_k = 0
                # Drop repeated header + separator if present
                if len(add_lines) >= 2 and _is_md_sep_line(add_lines[1]):
                    if add_lines[0].lower() == prev_header:
                        start_k = 2
                    else:
                        # Different first row on continuation page (data row treated as header by PDF splitter): keep row 0, skip separator row 1!
                        prev_tbl[1].append(add_lines[0])
                        start_k = 2
                for ln in add_lines[start_k:]:
                    if not _is_md_sep_line(ln):
                        prev_tbl[1].append(ln)
                merged.pop()  # remove the empty/bridge "other" segment
                idx += 1
                continue
        merged.append(seg)
        idx += 1

    out_lines = []
    for kind, seg_lines, _ in merged:
        out_lines.extend(seg_lines)
    return "\n".join(out_lines)

def _sanitize_markdown_tables(text: str) -> str:
    """Clean all Markdown tables across the DB:
    1) drop empty columns;
    2) merge wrapped 1-cell continuation rows into the previous row's cell;
    3) convert sparse/broken fake tables (>=60% 1-cell rows or <32% fill) back into clean readable text.
    """
    if "| --- |" not in text:
        return text
    lines = text.splitlines()
    out = []
    i = 0
    while i < len(lines):
        if not _is_md_table_line(lines[i]):
            out.append(lines[i])
            i += 1
            continue

        t_lines = []
        while i < len(lines) and _is_md_table_line(lines[i]):
            t_lines.append(lines[i].strip())
            i += 1

        rows = []
        for tl in t_lines:
            if _is_md_sep_line(tl):
                continue
            cells = [c.strip() for c in tl[1:-1].split("|")]
            if any(cells):
                rows.append(cells)

        if not rows:
            continue

        ncols = max(len(r) for r in rows)
        norm = [r + [""] * (ncols - len(r)) for r in rows]

        # 1. Drop completely empty columns
        keep_cols = [c for c in range(ncols) if any(r[c] for r in norm)]
        if len(keep_cols) < 2:
            for r in norm:
                joined = " ".join(c for c in r if c).strip()
                if joined:
                    out.append(joined)
            continue
        norm = [[r[c] for c in keep_cols] for r in norm]
        ncols = len(keep_cols)

        # 2. Merge 1-cell wrapped continuation rows into the previous data row
        compacted = [norm[0]]
        for r in norm[1:]:
            non_empty_idx = [c for c, val in enumerate(r) if val]
            if len(non_empty_idx) == 1 and len(compacted) >= 2:
                c = non_empty_idx[0]
                val = r[c]
                prev_val = compacted[-1][c]
                # Merge if previous row has text in same column and this looks like a wrapped continuation
                starts_cont = bool(val) and (val[0].islower() or val[0] in ",;).:–-")
                prev_open = bool(prev_val) and not prev_val.endswith((".", ";", ":"))
                if prev_val and (starts_cont or prev_open):
                    sep = "" if val[0] in ",;).:" or prev_val.endswith("(") else " "
                    compacted[-1][c] = (prev_val + sep + val).strip()
                    continue
            compacted.append(r)

        # 3. Detect broken/sparse fake tables (e.g. prose accidentally boxed into 3 empty columns) or fake preamble boxes
        data_rows = compacted[1:]
        if not data_rows:
            out.append(" ".join(c for c in compacted[0] if c).strip())
            continue

        hdr_first = (compacted[0][0] or "").strip().lower()
        is_fake_preamble = (
            ncols == 2
            and hdr_first.startswith(("на основании ", "в соответствии с ", "утверждено"))
        )
        if is_fake_preamble:
            for r in compacted:
                joined = " ".join(c for c in r if c).strip()
                if joined:
                    out.append(joined)
            continue

        one_cell_rows = sum(1 for r in data_rows if sum(1 for c in r if c) <= 1)
        avg_words_per_row = sum(len(" ".join(r).split()) for r in data_rows) / max(1, len(data_rows))

        # Only flatten genuinely broken 1-line-per-row prose artifacts (like 'Дополнительно (при' / 'наличии PiCCO)'),
        # NEVER flatten real multi-column clinical tables!
        is_broken_sparse = (
            len(compacted) >= 5
            and (one_cell_rows / len(data_rows)) >= 0.75
            and avg_words_per_row <= 6.5
        )
        if is_broken_sparse:
            # Flatten broken fake table into clean flowing prose
            buf = ""
            for r in compacted:
                piece = " ".join(c for c in r if c).strip()
                if not piece:
                    continue
                if not buf:
                    buf = piece
                elif piece[0] in ",;).:" or buf.endswith("("):
                    buf += piece
                elif piece[0].islower() or not buf.endswith((".", ";", ":")):
                    buf += " " + piece
                else:
                    out.append(buf)
                    buf = piece
            if buf:
                out.append(buf)
            continue

        # Emit clean sanitized Markdown table
        out.append("| " + " | ".join(compacted[0]) + " |")
        out.append("| " + " | ".join(["---"] * ncols) + " |")
        for r in compacted[1:]:
            out.append("| " + " | ".join(r) + " |")

    return "\n".join(out)

def clean_protocol_text(text: str) -> str:
    if not text:
        return ""
    text = text.translate(_PUA_TRANS)
    text = (
        text.replace("\u02c2", "<")
        .replace("\u02c3", ">")
        .replace("\u2212", "–")
        .replace("\u201c", "«")
        .replace("\u201d", "»")
        .replace("\u00b7", "•")
        .replace("\u0301", "")
    )
    text = re.sub(r"(?<!\w)\.N2\s*", "№ ", text)
    text = re.sub(r"(?<!\w)N2(?=\s*\d)", "№", text)
    text = _RE_CTRL_AND_RESIDUAL_PUA.sub("", text)
    text = _convert_box_flowcharts(text)
    text = _RE_LONG_UNDERSCORES.sub("_____", text)
    text = _fix_hyphenations(text)

    lines = text.splitlines()
    out_lines = []
    n = len(lines)
    prev_norm_line = ""
    for idx, line in enumerate(lines):
        if _RE_UUID_LINE.match(line):
            continue
        if _RE_TABLE_COL_NUMS.match(line):
            continue
        if _RE_PRAVO_FOOTER.match(line):
            continue
        if _is_ocr_noise_line(line):
            continue
        if _RE_BEL_LETTERHEAD.match(line):
            continue
        # Remove isolated standalone '+' lines from broken PDF math formulas (e.g. ASDAS)
        if line.strip() == "+":
            continue
        # Remove isolated standalone page numbers (surrounded by blank lines or at boundaries)
        if _RE_PAGE_NUM_LINE.match(line):
            prev_blank = (idx == 0) or (lines[idx - 1].strip() == "")
            next_blank = (idx == n - 1) or (lines[idx + 1].strip() == "")
            if prev_blank and next_blank:
                continue
        # Clean extra horizontal spaces and consecutive duplicate words
        cleaned_line = re.sub(r"[ \t]{2,}", " ", line.rstrip())
        # Normalize formula multiplication ' 0,07 x ' -> ' 0,07 × '
        cleaned_line = re.sub(r"(?<=\d)\s+[xх]\s+(?=[А-ЯЁA-Z])", " × ", cleaned_line)
        if not cleaned_line.lstrip().startswith(("|", "[STEP]", "[ARROW]")):
            cleaned_line = cleaned_line.replace("\\", "")
            cleaned_line = _RE_DUP_WORD.sub(r"\1", cleaned_line)
            # Skip consecutive verbatim duplicate non-empty lines (repeated PDF page headers)
            norm_l = cleaned_line.strip().lower()
            if norm_l and len(norm_l) >= 12 and norm_l == prev_norm_line:
                continue
            if norm_l:
                prev_norm_line = norm_l
        else:
            prev_norm_line = ""
        out_lines.append(cleaned_line)

    cleaned = "\n".join(out_lines)
    # Remove inline table column numbering sequences like " 1 2 3 4 5 6 " at line ends
    cleaned = re.sub(r"(?m)\s+1\s+2\s+3\s+4(?:\s+5)?(?:\s+6)?(?:\s+7)?\s*$", "", cleaned)
    # Merge multi-page tables that were split across PDF page breaks, then sanitize all tables
    cleaned = _merge_split_markdown_tables(cleaned)
    cleaned = _sanitize_markdown_tables(cleaned)
    # Collapse 3+ consecutive blank lines into 2
    cleaned = re.sub(r"\n{3,}", "\n\n", cleaned).strip()
    cleaned = _format_protocol_prose(cleaned)
    return cleaned


_RE_NUM_POINT_START = re.compile(r"^\d{1,3}\.(?:\d{1,2}\.)?\s+")
_RE_BULLET_START = re.compile(r"^(?:[•▪●–—\-*]|[а-яa-z]\))\s+")
_RE_HEADING_LINE = re.compile(
    r"^(?:ГЛАВА\s+\d+|Глава\s+\d+|РАЗДЕЛ\s+\d+|Раздел\s+\d+|Приложение(?:\s+\d+)?|Таблица\s+\d+|Алгоритм\s+\d+|Примечани[ея]\b|УТВЕРЖДЕНО\b|ПОСТАНОВЛЕНИЕ\b|ПРИКАЗ\b)",
    re.I,
)


def _format_protocol_prose(text: str) -> str:
    """Reflow artificial PDF line wraps, separate numbered points with blank lines,
    and format colon-introduced semicolon lists as clean bullet items — while
    strictly preserving Markdown tables, [IMG]/[STEP]/[ARROW] directives, and headings.
    """
    if not text:
        return text
    lines = text.splitlines()
    out = []
    i = 0
    n = len(lines)

    while i < n:
        ln = lines[i]
        s = ln.strip()

        # Pass through blank lines, Markdown tables, diagrams, flowchart steps, and dividers untouched
        if not s:
            if out and out[-1] != "":
                out.append("")
            i += 1
            continue

        if _is_md_table_line(s) or s.startswith(("[IMG]", "[STEP]", "[ARROW]", "___")):
            out.append(s)
            i += 1
            continue

        # Collect a contiguous prose block (until blank line, table, or special directive)
        block = []
        while i < n:
            cur = lines[i].strip()
            if not cur or _is_md_table_line(cur) or cur.startswith(("[IMG]", "[STEP]", "[ARROW]", "___")):
                break
            block.append(cur)
            i += 1

        # Step 1: Join artificial PDF line wraps inside this prose block
        merged_lines = []
        in_colon_list = False
        for b_ln in block:
            is_new_struct = (
                bool(_RE_NUM_POINT_START.match(b_ln))
                or bool(_RE_BULLET_START.match(b_ln))
                or bool(_RE_HEADING_LINE.match(b_ln))
            )
            if not merged_lines:
                merged_lines.append(b_ln)
                in_colon_list = b_ln.endswith(":")
                continue

            prev = merged_lines[-1]
            prev_is_heading = bool(_RE_HEADING_LINE.match(prev)) and len(prev) < 120
            prev_ends_colon = prev.endswith(":")
            prev_ends_semi = prev.endswith(";")
            prev_ends_hyphen = prev.endswith("-") and not prev.endswith(" -")
            prev_ends_open = prev.endswith((",", "(", "–", "—", "/", " и", " или", " в", " на", " с", " со", " к", " от", " по", " при", " для", " без", " из", " о", " об"))
            nxt_starts_lower = bool(b_ln) and b_ln[0].islower()
            prev_ends_period = prev.endswith((".", "!", "?")) and not re.search(
                r"(?:^|\s)(?:г|гг|др|т\.д|т\.п|см|им|ст|мл|мг|мкг|кг|сут|мин|ч|табл|капс|п|пп|рис|утв|ред|доп|в/в|в/м)\.$",
                prev,
                re.I,
            )

            # Never break wrapped table/appendix/chapter captions (e.g. "Таблица 1 Режимы..., используемые при лечении вирусно-\nбактериальных пневмоний...")
            if prev_is_heading and not is_new_struct and (prev_ends_hyphen or prev_ends_open or nxt_starts_lower):
                if prev_ends_hyphen:
                    lw = re.split(r"\s+", prev[:-1])[-1] if prev[:-1] else ""
                    rw = re.split(r"[\s.,;)]+", b_ln)[0]
                    merged_lines[-1] = (prev + b_ln) if _should_keep_hyphen(lw, rw) else (prev[:-1] + b_ln)
                else:
                    merged_lines[-1] = prev + " " + b_ln
            elif not is_new_struct and not prev_ends_semi and not prev_ends_colon and (prev_ends_hyphen or prev_ends_open or nxt_starts_lower):
                if prev_ends_hyphen:
                    lw = re.split(r"\s+", prev[:-1])[-1] if prev[:-1] else ""
                    rw = re.split(r"[\s.,;)]+", b_ln)[0]
                    merged_lines[-1] = (prev + b_ln) if _should_keep_hyphen(lw, rw) else (prev[:-1] + b_ln)
                else:
                    merged_lines[-1] = prev + " " + b_ln
                if merged_lines[-1].endswith(":"):
                    in_colon_list = True
            elif is_new_struct or prev_is_heading or prev_ends_colon or prev_ends_semi:
                merged_lines.append(b_ln)
                if prev_ends_colon:
                    in_colon_list = True
                elif is_new_struct and _RE_NUM_POINT_START.match(b_ln):
                    in_colon_list = b_ln.endswith(":")
                elif prev_ends_period and not prev_ends_semi:
                    in_colon_list = False
            elif prev_ends_period and b_ln[0].isupper() and len(prev) > 95:
                # Likely a new paragraph starting after a full sentence
                merged_lines.append(b_ln)
                if b_ln.endswith(":"):
                    in_colon_list = True
            else:
                # Reflow artificial PDF line break
                if prev_ends_hyphen:
                    lw = re.split(r"\s+", prev[:-1])[-1] if prev[:-1] else ""
                    rw = re.split(r"[\s.,;)]+", b_ln)[0]
                    merged_lines[-1] = (prev + b_ln) if _should_keep_hyphen(lw, rw) else (prev[:-1] + b_ln)
                else:
                    merged_lines[-1] = prev + " " + b_ln
                if merged_lines[-1].endswith(":"):
                    in_colon_list = True

        # Step 2: Expand inline semicolon lists after ':' and add clean bullets & spacing around numbered points
        in_list = False
        for m_ln in merged_lines:
            # Handle inline list: "Показания включают: пункт 1; пункт 2; пункт 3."
            if ":" in m_ln and m_ln.count(";") >= 2 and not _RE_HEADING_LINE.match(m_ln):
                c_pos = m_ln.find(":")
                head = m_ln[:c_pos + 1].strip()
                tail = m_ln[c_pos + 1:].strip()
                items = [it.strip() for it in tail.split(";") if it.strip()]
                if len(items) >= 2 and len(head) <= 220:
                    if _RE_NUM_POINT_START.match(head) and out and out[-1] != "":
                        out.append("")
                    out.append(head)
                    for idx_it, it in enumerate(items):
                        suffix = ";" if idx_it < len(items) - 1 else ""
                        if not _RE_BULLET_START.match(it) and not _RE_NUM_POINT_START.match(it):
                            out.append(f"• {it}{suffix}")
                        else:
                            out.append(f"{it}{suffix}")
                    in_list = False
                    continue

            if _RE_NUM_POINT_START.match(m_ln):
                if out and out[-1] != "":
                    out.append("")
                out.append(m_ln)
                in_list = m_ln.endswith(":")
            elif _RE_HEADING_LINE.match(m_ln):
                if out and out[-1] != "":
                    out.append("")
                out.append(m_ln)
                in_list = False
            elif m_ln.endswith(":"):
                if out and out[-1] != "":
                    out.append("")
                out.append(m_ln)
                in_list = True
            elif in_list:
                if _RE_BULLET_START.match(m_ln):
                    out.append(m_ln)
                elif m_ln.endswith(";") or (m_ln[0].islower() and len(m_ln) <= 320):
                    out.append(f"• {m_ln}")
                else:
                    # Closing item of list (ends with '.') or new sentence
                    if m_ln[0].islower():
                        out.append(f"• {m_ln}")
                        in_list = False
                    else:
                        if out and out[-1] != "":
                            out.append("")
                        out.append(m_ln)
                        in_list = False
                if m_ln.endswith(".") and not m_ln.endswith(";"):
                    in_list = False
            else:
                out.append(m_ln)

        if out and out[-1] != "":
            out.append("")

    # Split overly long monolithic prose paragraphs (>500 chars) cleanly at sentence boundaries
    _re_sent_split = re.compile(
        r"(?<!\bг)(?<!\bгг)(?<!\bдр)(?<!\bт\.д)(?<!\bт\.п)(?<!\bсм)(?<!\bим)(?<!\bст)"
        r"(?<!\bмл)(?<!\bмг)(?<!\bмкг)(?<!\bкг)(?<!\bсут)(?<!\bмин)(?<!\bч)"
        r"(?<!\bтабл)(?<!\bкапс)(?<!\bп)(?<!\bпп)(?<!\bрис)(?<!\bутв)(?<!\bред)(?<!\bдоп)"
        r"\.\s+(?=[А-ЯЁ«])"
    )
    final_out = []
    for line in out:
        if (
            len(line) > 500
            and not _is_md_table_line(line)
            and not line.startswith(("[IMG]", "[STEP]", "[ARROW]", "___", "•"))
            and not _RE_HEADING_LINE.match(line)
        ):
            parts = _re_sent_split.split(line)
            if len(parts) >= 2:
                # Re-attach trailing periods stripped by split (except last)
                sentences = [p + "." for p in parts[:-1]] + [parts[-1]]
                chunk = ""
                emitted = []
                for sent in sentences:
                    if not chunk:
                        chunk = sent
                    elif len(chunk) + 1 + len(sent) <= 440:
                        chunk = chunk + " " + sent
                    else:
                        emitted.append(chunk)
                        chunk = sent
                if chunk:
                    emitted.append(chunk)
                for e_idx, e_p in enumerate(emitted):
                    final_out.append(e_p)
                    if e_idx < len(emitted) - 1:
                        final_out.append("")
                continue
        final_out.append(line)

    res = "\n".join(final_out)
    res = re.sub(r"\n{3,}", "\n\n", res).strip()
    return res

# Known medical acronyms to keep uppercase when converting ALL-CAPS chapter headings to readable sentence case
_KEEP_UPPER_WORDS = {
    "МКБ", "МКБ-10", "МЗ", "РБ", "ВИЧ", "СПИД", "ХБП", "ОПП", "ОКС", "ОИМ", "ИБС", "АГ", "ХСН",
    "ОСН", "ТЭЛА", "ТГВ", "ВТЭО", "ХОБЛ", "БА", "ОРВИ", "ОРЗ", "ОРДС", "ЗНО", "СД", "СДС", "НИФ",
    "ЧКВ", "АКШ", "УЗИ", "КТ", "МРТ", "ЭКГ", "ЭЭГ", "ЭХОКГ", "ПЦР", "ИФА", "ОАК", "ОАМ", "БАК",
    "ДНК", "РНК", "ВРТ", "ИППП", "БСК", "ЦНС", "ЖКТ", "ЧМТ", "ОНМК", "ТИА", "ДЦП", "ВПС", "ФП",
    "НМГ", "НФГ", "ПОАК", "НПВП", "ГКС", "АБ", "ЛС", "ЛП", "МНН", "ПСА", "ВПЧ", "ПАП", "ГЭРБ", "НЯК",
    "СРК", "ВЗК", "СКВ", "АФС", "РА", "ДГПЖ", "ИМП", "ТБ", "МЛУ", "ШЛУ", "КП", "ВН", "ВКК", "МРЭК",
    "РНПЦ", "ГУ", "УЗ", "ГУО", "БГМУ", "КРБС", "АКМП", "ГКМП", "ДКМП", "ЛАГ", "ИБЛ", "ИЛФ",
    "ПРК", "ПР", "ЭКО", "ИКСИ", "АД", "ГБП", "ГБН", "ГРБН", "НСГ", "СМП", "ИВЛ", "ОЗ", "КОС",
    "ЧСС", "ЧДД", "ОЦК", "ДВС", "КТГ", "ПИТ", "ОРИТ", "ИМТ", "СКФ", "СОЭ", "СРБ", "АЛТ", "АСТ",
    "МНО", "АЧТВ", "ФНО", "РФ", "АНЦА", "ЖТ", "ФЖ", "СВТ", "СССУ", "ХВН", "ПТФС", "ЗПА", "ОКИ",
    "ВБИ", "ВАП", "ДКА", "ТТГ", "ХГЧ", "ФСГ", "ЛГ", "АФП", "ПМСП", "ЦРБ", "ИТТ", "СЗП", "ОАЭ", "КСВП",
    "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "COVID-19", "SARS-CoV-2", "BI-RADS", "TNM",
    "ЗТГК", "ОКН", "ТЖ", "УГ", "ОА", "ОХ", "ОП", "АП", "ПТ", "ИТ",
    "ЭВЛК", "РЧА", "ЖКК", "ДПК", "ЯБЖ", "ЯБДПК", "ЭРХПГ", "ЭПСТ", "УЗДГ", "ЛХЭ", "ПХО", "ВХО", "ЧТХС", "ГВЗ",
}

def format_readable_title(title: str) -> str:
    """Convert shouting ALL-CAPS headings like 'ГЛАВА 2 ДИАГНОСТИКА И ЛЕЧЕНИЕ ПСОРИАЗА' into clean readable titles."""
    t = re.sub(r"\s+", " ", (title or "").strip())
    if not t:
        return "Раздел"
    # Insert dot after 'ГЛАВА N ' if missing
    t = re.sub(r"^(ГЛАВА\s+\d+)\s+(?=[А-ЯЁA-Z«\"(])", r"\1. ", t, flags=re.I)
    letters = [c for c in t if c.isalpha()]
    if letters and sum(1 for c in letters if c.isupper()) / len(letters) > 0.78 and len(letters) > 8:
        words = t.split(" ")
        res = []
        for idx, w in enumerate(words):
            core = re.sub(r"^[^А-ЯЁA-Z0-9-]+|[^А-ЯЁA-Z0-9-]+$", "", w)
            if core in _KEEP_UPPER_WORDS or re.search(r"[A-Z]\d{2}", w) or re.fullmatch(r"[A-Z]\d{2}(?:\.\d+)?(?:-[A-Z]?\d{2}(?:\.\d+)?)?", core):
                res.append(w)
            elif idx == 0:
                res.append(w.capitalize())
            elif idx > 0 and res[-1].endswith("."):
                res.append(w.capitalize())
            else:
                # Preserve parenthesized single-letter antigen/group codes like РЕЗУС(D) -> резус(D)
                w_low = re.sub(r"\(([A-Za-zА-Яа-я])\)", lambda m: f"({m.group(1).upper()})", w.lower())
                res.append(w_low)
        t = " ".join(res)
    else:
        # Even for mixed-case titles, restore uppercase on known medical acronyms
        def _fix_acr(m):
            w = m.group(0)
            return w.upper() if w.upper() in _KEEP_UPPER_WORDS else w
        t = re.sub(r"\b[а-яёa-z]{2,6}\b", _fix_acr, t)
        t = re.sub(r"резус\(([a-z])\)", lambda m: f"резус({m.group(1).upper()})", t, flags=re.I)
    return t

# Specificity & title-based primary specialty classifier (ensures urology, ENT, orthopedics, oncology etc. are never buried in Surgery)
_SPECIALTY_SPECIFICITY = {
    "Паллиативная помощь": 100,
    "Трансплантация органов и тканей": 95,
    "Урология": 92,
    "Офтальмология": 92,
    "Оториноларингология": 92,
    "Стоматология": 92,
    "Травматология и ортопедия": 90,
    "Новообразования (онкология)": 90,
    "Акушерство и гинекология": 88,
    "Заболевания перинатального периода": 88,
    "Дерматовенерология": 86,
    "Психиатрия и наркология": 86,
    "Эндокринология и нарушения обмена веществ": 85,
    "Нефрология": 85,
    "Гематология": 84,
    "Аллергология и иммунология": 84,
    "Ревматология": 84,
    "Гастроэнтерология": 82,
    "Пульмонология и фтизиатрия": 82,
    "Неврология и нейрохирургия": 82,
    "Болезни системы кровообращения": 82,
    "Анестезиология и реаниматология": 80,
    "Инфекционные заболевания": 60,
    "Хирургия": 40,
}

_SPECIALTY_TITLE_RULES = [
    (r"паллиативн", "Паллиативная помощь"),
    (r"трансплантац|аллогенн\w+\s+аорт", "Трансплантация органов и тканей"),
    (r"злокачественн|онкологич|новообразовани[яей]|предраков|меланом|лимфом|лейкоз|миелом", "Новообразования (онкология)"),
    (r"эректильн|уретры|простат|предстательн|урологич|мочеполовой|мочекамен|недержани\w+\s+мочи|гипоспади|крипторхизм|варикоцел|гидроцел|мочевыделительн\w+\s+систем|мочевого\s+пузыря", "Урология"),
    (r"оториноларинголог|риносинусит|синусит|отит|тонзиллит|фарингит|ларингит|гортан|носоглотк|тугоухост|аденоид", "Оториноларингология"),
    (r"офтальмолог|катаракт|глауком|сетчатк|роговиц|глазн", "Офтальмология"),
    (r"стоматолог|зубн|кариес|пульпит|периодонт|пародонт|челюст|полости\s+рта|прикус", "Стоматология"),
    (r"эндопротез|перелом|ортопедич|деформаци\w+\s+позвоноч|сколиоз|остеогенез|травм\w+\s+костей|костей\s+скелета|опорно-двигательн", "Травматология и ортопедия"),
    (r"акушер|гинеколог|беременн|родоразрешен|родов|бесплоди|резус-иммунизац|прерыван\w+\s+беременн|рубцом\s+матки|пренатальн", "Акушерство и гинекология"),
    (r"дерматовенерол|дерматит|псориаз|экзем|сифилис|передаваемыми\s+половым\s+путем|лишай|витилиг|акне|розацеа", "Дерматовенерология"),
    (r"психич|психиатр|нарколог|шизофрен|депрес|биполярн|деменц|зависимост|аутизм", "Психиатрия и наркология"),
    (r"анестез|реанимац|интенсивн\w+\s+терап|дистресс-синдром|сепсис", "Анестезиология и реаниматология"),
    (r"почек|почечн|нефролог|гломерулонефрит|пиелонефрит|гемолитико-уремич", "Нефрология"),
    (r"эндокринолог|сахарн\w+\s+диабет|щитовидн|гипофиз|надпочечник|ожирен", "Эндокринология и нарушения обмена веществ"),
    (r"аллерголог|иммунодефицит|анафилакс|крапивниц|иммунолог", "Аллергология и иммунология"),
    (r"гематолог|анеми|гемофил|тромбоцитопен|коагулопат", "Гематология"),
    (r"ревматолог|артрит|артроз|волчанк|склеродерм|васкулит|спондилит|подагр|остеопороз|антифосфолипидн", "Ревматология"),
    (r"кардиолог|ишемическ\w+\s+болезн|инфаркт|гипертенз|аритм|фибрилляц|кардиомиопат|аневризм|хроническ\w+\s+заболеваниями\s+вен|тромбоэмбол|тромбоз\w*\s+глубоких|транспозиц\w+\s+магистральн", "Болезни системы кровообращения"),
    (r"невролог|инсульт|эпилепс|мигрен|паркинсон|рассеянн\w+\s+склероз|черепно-мозгов|спинного\s+мозга|менингит", "Неврология и нейрохирургия"),
    (r"пульмонолог|фтизиатр|астм|хобл|пневмон|туберкулез|микобактериоз|муковисцидоз|легких|плевр", "Пульмонология и фтизиатрия"),
    (r"гастроэнтеролог|гастрит|язвенн\w+\s+болезн|панкреатит|холецистит|гепатит|цирроз|пищевод|кишечник|колит|болезн\w+\s+крона|рефлюксн", "Гастроэнтерология"),
    (r"вич-инфекц|инфекционн|гепатит\s+[bc]|маляр|корь|коклюш|грипп|коронавирус|covid", "Инфекционные заболевания"),
]

_PEDIATRIC_RECLASSIFY_IDS = {
    "mz_febfe40579f3",  # Лучевая диагностика заболеваний головного мозга у детей
    "mz_a5151d37a700",  # Фенилкетонурия
    "mz_799fb4a046cf",  # Профилактика геморрагической болезни у новорожденных детей
    "mz_a9d5f82ef14c",  # Оказание медицинской помощи в неонатологии
}

def resolve_primary_category(doc) -> str:
    if doc.get("id") in _PEDIATRIC_RECLASSIFY_IDS:
        return "Педиатрия"
    title = (doc.get("title") or "").lower().replace("ё", "е")
    cats = list(doc.get("categories") or [])

    # Острая хирургическая патология и профильная хирургия — строго в «Хирургия» (не в «Гастроэнтерология»!)
    if not re.search(r"злокачественн|онкологич", title):
        if re.search(
            r"диабетической стопы|хирургической инфекцией кожи|термической травмой|общехирургич|"
            r"эндовенозной лазерной|атрезией пищевода|огнестрельными ранами|пиоторакс|абсцесса легкого|"
            r"остр\w+\s+аппендицит|остр\w+\s+кишечн\w+\s+непроходимост|инвагинаци\w+|"
            r"ущемленн\w+\s+грыж|перфоративн\w+\s+язв|остр\w+\s+холецистит|остр\w+\s+панкреатит|"
            r"желудочно-кишечн\w+\s+кровотечен|травм\w+\s+органов\s+брюшной|травм\w+\s+живот|травм\w+\s+грудн\w+\s+клетк|инородн\w+\s+тел|"
            r"прямой кишки|парапроктит|геморро|анальн\w+\s+трещин",
            title,
        ):
            return "Хирургия"

    for pat, target in _SPECIALTY_TITLE_RULES:
        if re.search(pat, title):
            return target

    valid_cats = [c for c in cats if "NotebookLM" not in c]
    if valid_cats:
        valid_cats.sort(key=lambda c: _SPECIALTY_SPECIFICITY.get(c, 50), reverse=True)
        return valid_cats[0]
    return "Клинические протоколы"

# Logical sub-chapter detection inside chapters (Диагноз level=1 -> Общие данные / Диагностика / Лечение / Наблюдение level=2)
_SUBCHAPTER_PATTERNS = [
    (re.compile(r"^(?:\d{1,3}\.\s+)?(Классификаци[яи]|Этиологи[яи]|Общая\s+характеристика|Клиническая\s+картина)\b", re.I), "Общие данные и классификация", 1),
    (re.compile(r"^(?:\d{1,3}\.\s+)?(Обязательн\w+\s+диагностическ\w+|Диагностические\s+(?:мероприятия|исследования|критерии)|Критерии\s+диагност\w*|Лабораторн\w+\s+и\s+инструментальн\w+\s+диагностик\w*|Диагностика(?:\s+пациент|\s+заболеван|\s*:|\s*$))", re.I), "Диагностика", 2),
    (re.compile(r"^(?:\d{1,3}\.\s+)?(Дополнительн\w+\s+диагностическ\w+)\b", re.I), "Дополнительная диагностика", 3),
    (re.compile(r"^(?:\d{1,3}\.\s+)?(Дифференциальн\w+\s+диагностик\w+)\b", re.I), "Дифференциальная диагностика", 3),
    (re.compile(r"^(?:\d{1,3}\.\s+)?(?:Местн\w+\s+лечени\w+|Системн\w+\s+лечени\w+|Консервативн\w+\s+лечени\w+|Хирургическ\w+\s+лечени\w+|Медикаментозн\w+\s+(?:лечени\w+|терапи\w+)|Немедикаментозн\w+\s+лечени\w+|Амбулаторн\w+\s+лечени\w+|Стационарн\w+\s+лечени\w+|Этиотропн\w+\s+(?:лечени\w+|терапи\w+)|Патогенетическ\w+\s+(?:лечени\w+|терапи\w+)|Симптоматическ\w+\s+(?:лечени\w+|терапи\w+)|Обязательн\w+\s+лечебн\w+|Лечебн\w+\s+мероприяти\w+|С\s+целью\s+(?:местного\s+|системного\s+)?лечени\w+|Принципы\s+лечени\w+|Тактика\s+лечени\w+|Фармакотерапи\w+|Антибактериальн\w+\s+терапи\w+|Базисн\w+\s+терапи\w+|Интенсивн\w+\s+терапи\w+|Медицинск\w+\s+помощ\w*|Лечение(?:\s+пациент|\s+заболеван|\s+включает|\s+проводит|\s*:|\s*$))", re.I), "Лечение", 4),
    (re.compile(r"^(?:\d{1,3}\.\s+)?(Показания\s+(?:к|для)\s+госпитализации|Критерии\s+выписки)\b", re.I), "Госпитализация и ведение", 5),
    (re.compile(r"^(?:\d{1,3}\.\s+)?(Медицинск\w+\s+профилактик\w+|Диспансерн\w+\s+наблюдени\w+|Медицинск\w+\s+наблюдени\w+|Медицинск\w+\s+реабилитац\w+)\b", re.I), "Наблюдение и профилактика", 6),
]

def _extract_appendix_subtitle(content: str) -> str:
    """Extract clean human-readable title of an Appendix after boilerplate 'к клиническому протоколу «...»'."""
    if not content:
        return ""
    lines = [l.strip() for l in content.splitlines()]
    # Skip boilerplate header lines: 'к клиническому протоколу «...»', 'к Постановлению...', 'УТВЕРЖДЕНО'
    i = 0
    n = len(lines)
    in_boilerplate = False
    while i < n and i < 18:
        s = lines[i]
        if not s:
            if in_boilerplate:
                in_boilerplate = False
            i += 1
            continue
        low = s.lower()
        if low.startswith(("к клиническому протоколу", "к постановлению", "к приказу", "приложение", "утверждено", "форма", "разработчики", "государственное учреждение образования", "учреждение образования", "учреждение здравоохранения")):
            in_boilerplate = True
            i += 1
            continue
        if in_boilerplate:
            # Continue skipping quoted protocol title lines belonging to 'к клиническому протоколу «...»'
            i += 1
            if "»" in s or '"' in s:
                in_boilerplate = False
            continue
        break

    # Now look at the first meaningful title line(s)
    title_parts = []
    while i < n and len(title_parts) < 2:
        s = lines[i]
        if not s:
            if title_parts:
                break
            i += 1
            continue
        if _is_md_table_line(s) or s.startswith(("[IMG]", "[STEP]", "___", "•")):
            break
        if _RE_NUM_POINT_START.match(s):
            break
        if re.fullmatch(r"Таблица\s+\d+\.?", s, re.I):
            # If the appendix immediately starts with 'Таблица 1', peek at the table's caption right below it
            i += 1
            continue
        if len(s) > 165 or s.endswith(";"):
            break
        title_parts.append(s)
        i += 1
        if len(" ".join(title_parts)) >= 45:
            break

    sub = re.sub(r"\s+", " ", " ".join(title_parts)).strip(" .:—–-")
    if len(sub) < 6 or sub.lower().startswith(("примечан", "1.", "№")):
        return ""
    if len(sub) > 105:
        sub = sub[:102].rsplit(" ", 1)[0].rstrip(" ,;:-") + "…"
    return format_readable_title(sub)


def _resplit_hidden_chapters(sections):
    """Fix any broken bare 'глава' section titles and split unsplit 'ГЛАВА N ...' headers left inside section bodies."""
    repaired = []
    re_ch_line = re.compile(r"^((?:ГЛАВА|Глава)\s+\d+\b[^\n]{0,210})$")
    for sec in sections:
        title = (sec.get("title") or "").strip()
        content = (sec.get("content") or "").strip()
        # If a broken bare 'глава' section exists, merge it back into previous section so re-split recovers it cleanly
        if re.fullmatch(r"глава\.?", title, re.I) and repaired:
            repaired[-1]["content"] = (repaired[-1]["content"] + "\n\n" + content).strip()
            continue
        repaired.append({"order": len(repaired), "level": sec.get("level", 1), "title": title, "content": content})

    final_secs = []
    for sec in repaired:
        lines = sec["content"].splitlines()
        hits = []
        for idx, ln in enumerate(lines):
            s = ln.strip()
            if not s or _is_md_table_line(s):
                continue
            if re_ch_line.match(s) and not s.endswith((",", ";")):
                # Grab optional continuation title line if ALL-CAPS or short heading
                t_parts = [s]
                skip_until = idx + 1
                is_bare = bool(re.fullmatch(r"ГЛАВА\s+\d+\.?", s, re.I))
                for k in range(idx + 1, min(idx + 4, len(lines))):
                    nxt = lines[k].strip()
                    if not nxt:
                        continue
                    if _is_md_table_line(nxt) or _RE_NUM_POINT_START.match(nxt) or len(nxt) > 160:
                        break
                    if (nxt == nxt.upper() and any(ch.isalpha() for ch in nxt)) or (is_bare and len(t_parts) == 1):
                        t_parts.append(nxt)
                        skip_until = k + 1
                    else:
                        break
                hits.append((idx, skip_until, " ".join(t_parts)))

        if not hits:
            final_secs.append(sec)
            continue

        pre = "\n".join(lines[:hits[0][0]]).strip()
        if pre:
            final_secs.append({"order": len(final_secs), "level": 1, "title": sec["title"], "content": pre})
        for h_i, (s_i, body_i, lbl) in enumerate(hits):
            e_i = hits[h_i + 1][0] if h_i + 1 < len(hits) else len(lines)
            chunk = "\n".join(lines[body_i:e_i]).strip()
            if chunk:
                final_secs.append({"order": len(final_secs), "level": 1, "title": lbl, "content": chunk})
    return final_secs


def build_hierarchical_sections(cleaned_sections):
    """Build clean flat TOC (level=1 chapters & appendices with descriptive titles — no auto-generated sub-chapters)."""
    cleaned_sections = _resplit_hidden_chapters(cleaned_sections)
    # Merge tiny dangling L1 stub sections (<120 chars) into the prev section so TOC has no broken links
    merged_l1 = []
    i = 0
    while i < len(cleaned_sections):
        sec = cleaned_sections[i]
        ct = (sec.get("content") or "").strip()
        if len(ct) < 120 and len(cleaned_sections) > 1:
            if merged_l1 and not sec["title"].lower().startswith("общие"):
                merged_l1[-1]["content"] = (merged_l1[-1]["content"] + "\n\n" + sec["title"] + "\n" + ct).strip()
                i += 1
                continue
        merged_l1.append(dict(sec))
        i += 1

    result = []
    for sec in merged_l1:
        raw_title = format_readable_title(sec["title"])
        base_title = raw_title
        title = raw_title
        content = sec["content"]
        t_low = title.lower()

        # Enrich bare 'Приложение' / 'Приложение N' (or noisy 'Приложение N к клиническому протоколу...') with actual title
        m_app = re.match(r"^(Приложение(?:\s+\d+)?)\b(.*)$", title, re.I)
        if m_app:
            app_prefix = m_app.group(1).strip()
            app_rest = m_app.group(2).strip()
            base_title = app_prefix
            if not app_rest or app_rest.lower().startswith(("к клиническому", "к постановлению", "к приказу")):
                sub = _extract_appendix_subtitle(content)
                if sub:
                    title = f"{app_prefix}. {sub}"
                else:
                    title = app_prefix

        # Add helpful note for graphic-only diagram/algorithm appendices that had no text layer in the PDF
        if t_low.startswith("приложение") and 20 <= len(content) <= 260 and re.search(r"алгоритм|схем[аы]|рисунок|график", content, re.I):
            content = content.rstrip() + "\n\nПримечание: графическая схема-алгоритм из оригинала PDF доступна по кнопке «Открыть на сайте МЗ РБ» вверху протокола."

        # Split large Algorithm chapters (Order 1030) by 'Алгоритм N ...' into clean level=1 TOC entries
        if len(content) > 10000 and content.count("Алгоритм ") >= 3:
            alg_lines = content.splitlines()
            alg_hits = []
            for a_idx, a_line in enumerate(alg_lines):
                am = re.match(r"^(Алгоритм\s+\d+\.?\s*[^\n]{0,120})$", a_line.strip())
                if am and not a_line.strip().startswith(("|", "[STEP]")):
                    alg_hits.append((a_idx, am.group(1).strip().rstrip(".")))
            if len(alg_hits) >= 3:
                intro = "\n".join(alg_lines[:alg_hits[0][0]]).strip()
                if intro:
                    result.append({"order": len(result), "level": 1, "title": title, "_base_title": base_title, "content": intro})
                for h_i, (s_idx, a_lbl) in enumerate(alg_hits):
                    e_idx = alg_hits[h_i + 1][0] if h_i + 1 < len(alg_hits) else len(alg_lines)
                    chunk = "\n".join(alg_lines[s_idx + 1:e_idx]).strip()
                    if chunk:
                        result.append({"order": len(result), "level": 1, "title": a_lbl, "_base_title": a_lbl, "content": chunk})
                continue

        result.append({"order": len(result), "level": 1, "title": title, "_base_title": base_title, "content": content})
    return result

def _norm_heading(s: str) -> str:
    s = s.lower().replace("ё", "е")
    s = re.sub(r"[^а-яa-z0-9]+", " ", s).strip()
    return s

def strip_leading_duplicate_title(section_title: str, content: str) -> str:
    """Remove leading 1..5 lines of section content if they duplicate section_title."""
    if not section_title or not content:
        return content
    norm_title = _norm_heading(section_title)
    if len(norm_title) < 4:
        return content
    lines = content.splitlines()
    non_empty_indices = [i for i, l in enumerate(lines) if l.strip()]
    if not non_empty_indices:
        return content

    acc_norm = ""
    matched_end_idx = -1
    for count, line_idx in enumerate(non_empty_indices[:6]):
        ln = _norm_heading(lines[line_idx])
        if not ln:
            continue
        cand = (acc_norm + " " + ln).strip() if acc_norm else ln
        if cand == norm_title:
            matched_end_idx = line_idx
            break
        elif norm_title.startswith(cand + " "):
            acc_norm = cand
            matched_end_idx = line_idx
        elif count == 0 and ln.startswith(norm_title + " "):
            # First line has title + extra text; don't drop the whole line
            break
        else:
            # If we already matched "глава N" alone and next line doesn't match, don't strip partial unless full match
            if acc_norm != norm_title:
                matched_end_idx = -1
            break

    # Only strip if we matched the full title OR matched at least 75% of the title
    if matched_end_idx >= 0:
        final_acc = _norm_heading(" ".join(lines[i] for i in non_empty_indices if i <= matched_end_idx))
        if final_acc == norm_title or (len(final_acc) >= 0.75 * len(norm_title) and norm_title.startswith(final_acc)):
            rest = "\n".join(lines[matched_end_idx + 1:]).strip()
            if rest:
                return rest
    return content

def split_ocr_text_into_sections(raw_text: str):
    """Clean minor OCR quirks and split recovered Russian OCR text into chapters."""
    text = raw_text.replace("<<", "«").replace(">>", "»")
    # Fix common Russian OCR 'З.' -> '3.', 'ГЛАВА З' -> 'ГЛАВА 3', bare 'ГЛАВА\nОБЩИЕ ПОЛОЖЕНИЯ' -> 'ГЛАВА 1', 'Ell.7' -> 'E11.7'
    text = re.sub(r"(?m)^З\.\s+", "3. ", text)
    text = re.sub(r"(?m)^(ГЛАВА|Глава|ПРИЛОЖЕНИЕ|Приложение)\s+З\b", r"\1 3", text)
    text = re.sub(r"(?m)^(ГЛАВА|Глава)\s*\n+\s*(ОБЩИЕ\s+ПОЛОЖЕНИЯ)", r"\1 1\n\2", text)
    text = re.sub(r"\bEll\.(\d)\b", r"E11.\1", text)
    text = re.sub(r"\bЕ\s*(\d{2}\.\d)\b", r"E\1", text)
    text = clean_protocol_text(text)

    lines = text.splitlines()
    markers = []
    for i, line in enumerate(lines):
        s = line.strip()
        if s.startswith("|"):
            continue
        if re.match(r"^(?:(?:ГЛАВА|Глава)\s+\d+|(?:ПРИЛОЖЕНИЕ|Приложение)(?:\s+\d+)?)\b", s) and len(s) <= 220 and not s.endswith((",", ";")):
            # Build chapter title from this line + up to 2 heading lines (uppercase OR short title lines before numbered point)
            title_parts = [s]
            is_bare_chapter = bool(re.fullmatch(r"ГЛАВА\s+\d+\.?", s, re.I))
            for k in range(i + 1, min(i + 4, len(lines))):
                nxt = lines[k].strip()
                if not nxt:
                    continue
                if nxt.startswith("|") or re.match(r"^\d+[\.\)]\s", nxt) or len(nxt) > 160:
                    break
                if nxt == nxt.upper() and any(ch.isalpha() for ch in nxt):
                    title_parts.append(nxt)
                elif is_bare_chapter and len(title_parts) == 1 and not nxt.endswith(";"):
                    title_parts.append(nxt)
                    break
                else:
                    break
            markers.append((i, " ".join(title_parts)))

    if len(markers) < 2:
        return [{"order": 0, "level": 1, "title": "Полный текст протокола", "content": text}]

    secs = []
    if markers[0][0] > 0:
        pre = "\n".join(lines[:markers[0][0]]).strip()
        if pre:
            secs.append({"order": 0, "level": 1, "title": "Общие положения и реквизиты", "content": pre})
    for m_i, (start_i, lbl) in enumerate(markers):
        end_i = markers[m_i + 1][0] if m_i + 1 < len(markers) else len(lines)
        chunk = "\n".join(lines[start_i:end_i]).strip()
        if chunk:
            secs.append({"order": len(secs), "level": 1, "title": lbl, "content": chunk})
    return secs

# --- Богатый медицинский тезаурус: (термины/синонимы/сокращения, связанные рубрики МКБ-10) ---
MEDICAL_SYNONYM_GROUPS = [
    # Кардиология и БСК
    (["инфаркт", "инфаркт миокарда", "оим", "окс", "острый коронарный синдром", "сердечный приступ", "некроз миокарда"], ["I21", "I22", "I20", "I24"]),
    (["стенокардия", "ибс", "ишемическая болезнь сердца", "грудная жаба", "коронарная болезнь"], ["I20", "I25"]),
    (["гипертония", "гипертензия", "артериальная гипертензия", "аг", "высокое давление", "гипертоническая болезнь", "гипертонический криз"], ["I10", "I11", "I12", "I13", "I15"]),
    (["хсн", "сердечная недостаточность", "хроническая сердечная недостаточность", "острая сердечная недостаточность", "осн", "отек легких"], ["I50"]),
    (["аритмия", "фибрилляция предсердий", "фп", "мерцательная аритмия", "трепетание предсердий", "тахикардия", "брадикардия", "экстрасистолия", "блокада сердца"], ["I47", "I48", "I49", "I44", "I45"]),
    (["кардиомиопатия", "акмп", "гкмп", "дкмп", "аритмогенная кардиомиопатия"], ["I42"]),
    (["миокардит", "перикардит", "эндокардит", "инфекционный эндокардит"], ["I30", "I31", "I33", "I40"]),
    (["тэла", "тромбоэмболия легочной артерии", "легочная эмболия", "втэо", "тгв", "тромбоз глубоких вен", "флеботромбоз", "варикоз", "хронические заболевания вен"], ["I26", "I80", "I82", "I83", "I87"]),
    (["атеросклероз", "дислипидемия", "гиперхолестеринемия", "холестерин", "облитерирующий атеросклероз"], ["I70", "E78"]),
    (["порок сердца", "клапанный порок", "стеноз аортального клапана", "митральная недостаточность", "впс"], ["I34", "I35", "Q20", "Q21", "Q22", "Q23", "Q24"]),
    (["легочная гипертензия", "лаг", "легочная артериальная гипертензия"], ["I27"]),

    # Пульмонология и фтизиатрия
    (["пневмония", "воспаление легких", "внебольничная пневмония", "внутрибольничная пневмония", "нозокомиальная пневмония"], ["J12", "J13", "J14", "J15", "J16", "J18"]),
    (["хобл", "хроническая обструктивная болезнь легких", "хронический бронхит", "эмфизема"], ["J44", "J41", "J42", "J43"]),
    (["астма", "бронхиальная астма", "ба", "астматический статус", "удушье"], ["J45", "J46"]),
    (["бронхит", "острый бронхит", "трахеит", "орви", "орз", "простуда", "грипп"], ["J06", "J09", "J10", "J11", "J20", "J21"]),
    (["туберкулез", "тб", "туберкулез легких", "фтизиатрия", "млу тб", "шлу тб"], ["A15", "A16", "A17", "A18", "A19"]),
    (["саркоидоз", "интерстициальные болезни легких", "ибл", "идиопатический легочный фиброз", "илф", "плеврит", "пневмоторакс"], ["D86", "J84", "J90", "J93"]),
    (["муковисцидоз", "кистозный фиброз"], ["E84"]),

    # Неврология и нейрохирургия
    (["инсульт", "онмк", "ишемический инсульт", "геморрагический инсульт", "инфаркт мозга", "кровоизлияние в мозг", "тиа", "транзиторная ишемическая атака", "цвб"], ["I60", "I61", "I62", "I63", "I64", "G45"]),
    (["эпилепсия", "судороги", "эпилептический статус", "припадок"], ["G40", "G41"]),
    (["мигрень", "головная боль", "цефалгия", "кластерная головная боль"], ["G43", "G44"]),
    (["рассеянный склероз", "рс", "демиелинизирующие заболевания"], ["G35"]),
    (["паркинсон", "болезнь паркинсона", "паркинсонизм", "тремор"], ["G20", "G21"]),
    (["остеохондроз", "дорсопатия", "боль в спине", "радикулит", "радикулопатия", "люмбалгия", "ишиас", "грыжа диска", "позвоночник"], ["M42", "M50", "M51", "M53", "M54"]),
    (["менингит", "энцефалит", "миелит", "полинейропатия", "гиен барре", "миастения", "неврит", "невралгия тройничного нерва"], ["G00", "G03", "G04", "G50", "G61", "G62", "G70"]),
    (["чмт", "черепно мозговая травма", "сотрясение мозга", "ушиб мозга", "субдуральная гематома", "эпидуральная гематома"], ["S06"]),
    (["деменция", "альцгеймер", "болезнь альцгеймера", "когнитивные нарушения"], ["F00", "F01", "F03", "G30"]),

    # Эндокринология
    (["сахарный диабет", "сд", "сд1", "сд2", "диабет", "гипергликемия", "гипогликемия", "кетоацидоз", "дкa", "диабетическая стопа", "диабетическая кома"], ["E10", "E11", "E12", "E13", "E14"]),
    (["щитовидная железа", "гипотиреоз", "гипертиреоз", "тиреотоксикоз", "тиреоидит", "зоб", "базедова болезнь", "грейвс", "узловой зоб"], ["E01", "E02", "E03", "E04", "E05", "E06"]),
    (["ожирение", "метаболический синдром", "лишний вес"], ["E66"]),
    (["надпочечники", "надпочечниковая недостаточность", "аддисон", "кушинг", "феохромоцитома", "гиперальдостеронизм"], ["E24", "E26", "E27"]),
    (["остеопороз", "гиперпаратиреоз", "гипопаратиреоз", "дефицит витамина д"], ["M80", "M81", "E20", "E21"]),
    (["акромегалия", "пролактинома", "гипопитуитаризм", "несахарный диабет", "гипофиз"], ["E22", "E23"]),

    # Гастроэнтерология
    (["гастрит", "дуоденит", "язва", "язвенная болезнь", "язва желудка", "язва дпк", "хеликобактер", "диспепсия", "гэрб", "рефлюкс", "эзофагит"], ["K21", "K25", "K26", "K27", "K29", "K30"]),
    (["панкреатит", "острый панкреатит", "хронический панкреатит", "поджелудочная железа"], ["K85", "K86"]),
    (["холецистит", "жкб", "желчнокаменная болезнь", "камни в желчном", "холангит", "желчный пузырь"], ["K80", "K81", "K82", "K83"]),
    (["гепатит", "цирроз", "цирроз печени", "печеночная недостаточность", "жировой гепатоз", "нажбп", "печень"], ["B15", "B16", "B17", "B18", "K70", "K72", "K73", "K74", "K75", "K76"]),
    (["колит", "няк", "язвенный колит", "болезнь крона", "взк", "срк", "синдром раздраженного кишечника", "целиакия", "дивертикулярная болезнь"], ["K50", "K51", "K57", "K58", "K90"]),
    (["геморрой", "анальная трещина", "парапроктит", "свищ прямой кишки", "копчиковый ход"], ["K60", "K61", "K64", "L05"]),

    # Нефрология и урология
    (["хбп", "хроническая болезнь почек", "хпн", "опп", "острое повреждение почек", "почечная недостаточность", "диализ", "гемодиализ"], ["N17", "N18", "N19"]),
    (["пиелонефрит", "гломерулонефрит", "нефротический синдром", "интерстициальный нефрит"], ["N00", "N03", "N04", "N10", "N11", "N12"]),
    (["цистит", "уретрит", "имп", "инфекция мочевыводящих путей"], ["N30", "N34", "N39"]),
    (["мкб", "мочекаменная болезнь", "камни в почках", "почечная колика", "уролитиаз"], ["N20", "N21", "N23"]),
    (["простатит", "дгпж", "аденома простаты", "гиперплазия предстательной железы", "эректильная дисфункция"], ["N40", "N41", "N48"]),

    # Ревматология
    (["артрит", "ревматоидный артрит", "ра", "подагра", "подагрический артрит", "реактивный артрит", "псориатический артрит"], ["M05", "M06", "M02", "M07", "M10"]),
    (["артроз", "остеоартроз", "остеоартрит", "гонартроз", "коксартроз"], ["M15", "M16", "M17", "M19"]),
    (["спондилит", "анкилозирующий спондилит", "болезнь бехтерева", "спондилоартрит"], ["M45", "M46"]),
    (["скв", "системная красная волчанка", "волчанка", "склеродермия", "дерматомиозит", "полимиозит", "васкулит", "шегрен", "афс", "антифосфолипидный синдром"], ["M30", "M31", "M32", "M33", "M34", "M35", "D68"]),

    # Гематология
    (["анемия", "железодефицитная анемия", "жда", "в12 дефицитная анемия", "гемолитическая анемия", "апластическая анемия", "низкий гемоглобин"], ["D50", "D51", "D52", "D59", "D61", "D64"]),
    (["тромбоцитопения", "итп", "идиопатическая тромбоцитопеническая пурпура", "гемофилия", "виллебранд", "коагулопатия", "тромбофилия", "двс"], ["D65", "D66", "D67", "D68", "D69"]),
    (["лейкоз", "лейкемия", "омл", "олл", "хмл", "хлл", "лимфома", "ходжкин", "миелома", "множественная миелома", "мдс", "полицитемия"], ["C81", "C82", "C83", "C85", "C90", "C91", "C92", "D45", "D46"]),

    # Онкология (ЗНО)
    (["рак", "зно", "злокачественное новообразование", "опухоль", "онкология", "карцинома", "саркома", "метастазы", "химиотерапия"], ["C00", "C15", "C16", "C18", "C20", "C34", "C50", "C53", "C61", "C64", "C73"]),
    (["рак молочной железы", "рмж", "рак груди", "опухоль молочной железы"], ["C50"]),
    (["рак легкого", "рак легких", "опухоль легкого", "рак бронхов"], ["C34"]),
    (["рак желудка", "рак пищевода", "рак кишки", "колоректальный рак", "рак ободочной кишки", "рак прямой кишки", "рак печени", "рак поджелудочной"], ["C15", "C16", "C18", "C19", "C20", "C22", "C25"]),
    (["рак простаты", "рак предстательной железы", "рак почки", "рак мочевого пузыря"], ["C61", "C64", "C67"]),
    (["рак шейки матки", "ршм", "рак эндометрия", "рак матки", "рак яичников"], ["C53", "C54", "C56"]),
    (["меланома", "рак кожи", "базалиома", "плоскоклеточный рак кожи"], ["C43", "C44"]),
    (["рак щитовидной железы", "опухоль мозга", "глиобластома", "глиома"], ["C73", "C71"]),

    # Хирургия, травматология и ортопедия
    (["аппендицит", "острый аппендицит", "перитонит", "острый живот", "кишечная непроходимость", "ущемленная грыжа", "грыжа", "желудочно кишечное кровотечение", "жкк"], ["K35", "K40", "K42", "K43", "K56", "K65", "K92"]),
    (["ожог", "ожоги", "термическая травма", "отморожение"], ["T20", "T21", "T22", "T23", "T24", "T25", "T29", "T30", "T31", "T33", "T34"]),
    (["перелом", "вывих", "травма", "политравма", "разрыв связок", "мениск", "эндопротезирование", "сколиоз", "плоскостопие"], ["S42", "S52", "S62", "S72", "S82", "S92", "T07", "M41"]),
    (["пролежни", "трофическая язва", "гангрена", "абсцесс", "флегмона", "рожа", "фурункул", "карбункул", "остеомиелит", "панариций"], ["L89", "L02", "L03", "A46", "M86"]),

    # Инфекционные заболевания
    (["вич", "спид", "антиретровирусная терапия", "арт"], ["B20", "B21", "B22", "B23", "B24"]),
    (["ковид", "covid", "коронавирус", "sars cov 2"], ["U07"]),
    (["кишечная инфекция", "оки", "сальмонеллез", "дизентерия", "шигеллез", "ротавирус", "норовирус", "отравление", "гастроэнтерит"], ["A02", "A03", "A04", "A08", "A09"]),
    (["боррелиоз", "болезнь лайма", "клещевой энцефалит", "укус клеща", "бешенство", "столбняк", "ботулизм", "лептоспироз"], ["A69", "A84", "A82", "A35", "A05", "A27"]),
    (["корь", "краснуха", "ветрянка", "ветряная оспа", "паротит", "свинка", "коклюш", "скарлатина", "дифтерия", "герпес", "опоясывающий лишай", "мононуклеоз"], ["B05", "B06", "B01", "B26", "A37", "A38", "A36", "B00", "B02", "B27"]),
    (["сепсис", "септический шок", "бактериемия", "менингококковая инфекция"], ["A39", "A40", "A41"]),

    # Акушерство и гинекология
    (["беременность", "роды", "кесарево сечение", "преэклампсия", "эклампсия", "гестоз", "кровотечение послеродовое", "выкидыш", "аборт", "прерывание беременности", "внематочная беременность"], ["O00", "O03", "O04", "O14", "O15", "O42", "O60", "O72", "O80", "O82"]),
    (["бесплодие", "эко", "врт", "эндометриоз", "миома матки", "киста яичника", "спкя", "кольпит", "вагинит", "вульвовагинит", "климакс", "менопауза"], ["N76", "N80", "N83", "N95", "N97", "D25"]),

    # Аллергология и иммунология
    (["аллергия", "анафилаксия", "анафилактический шок", "отек квинке", "ангиоотек", "крапивница", "поллиноз", "аллергический ринит", "иммунодефицит", "пид"], ["T78", "L50", "J30", "D80", "D81", "D82", "D83", "D84"]),

    # Дерматовенерология
    (["дерматит", "атопический дерматит", "экзема", "псориаз", "акне", "угри", "розацеа", "витилиго", "алопеция", "чесотка", "микоз", "грибок", "кандидоз", "пузырчатка", "эпидермолиз"], ["L20", "L23", "L30", "L40", "L70", "L71", "L80", "B35", "B37", "B86", "L10", "Q81"]),
    (["сифилис", "гонорея", "хламидиоз", "трихомониаз", "иппп", "зппп"], ["A50", "A51", "A52", "A53", "A54", "A56", "A59"]),

    # ЛОР и Офтальмология
    (["отит", "средний отит", "наружный отит", "тугоухость", "синусит", "гайморит", "фронтит", "ринит", "тонзиллит", "ангина", "фарингит", "ларингит", "аденоиды", "носовое кровотечение"], ["H60", "H65", "H66", "H90", "J01", "J02", "J03", "J04", "J32", "J35", "R04"]),
    (["глаукома", "катаракта", "конъюнктивит", "кератит", "увеит", "отслойка сетчатки", "ретинопатия", "миопия", "близорукость", "косоглазие"], ["H10", "H16", "H20", "H25", "H26", "H33", "H35", "H40", "H52"]),

    # Психиатрия и наркология
    (["депрессия", "биполярное расстройство", "бар", "тревога", "тревожное расстройство", "панические атаки", "окр", "птср", "невроз", "бессонница"], ["F31", "F32", "F33", "F40", "F41", "F42", "F43", "F51"]),
    (["шизофрения", "психоз", "бред", "галлюцинации", "аутизм", "рас", "сдвг", "анорексия", "булимия"], ["F20", "F23", "F25", "F50", "F84", "F90"]),
    (["алкоголизм", "запой", "белая горячка", "делирий", "наркомания", "зависимость", "абстиненция", "отравление алкоголем"], ["F10", "F11", "F12", "F14", "F15", "F19"]),

    # Анестезиология, реанимация, паллиативная помощь, стоматология
    (["реанимация", "слр", "остановка сердца", "шок", "кома", "интенсивная терапия", "ивл", "анестезия", "наркоз", "отравление", "интоксикация", "токсичность анестетиков"], ["I46", "R57", "R40", "T36", "T40", "T41", "T42", "T50", "J96"]),
    (["паллиативная помощь", "обезболивание", "хроническая боль", "опиоиды", "хоспис"], ["Z51", "R52"]),
    (["кариес", "пульпит", "периодонтит", "гингивит", "пародонтит", "стоматит", "зуб", "зубы", "стоматология", "челюсть", "флюс", "периостит", "альвеолит", "прикус"], ["K02", "K04", "K05", "K07", "K08", "K10", "K12"]),
    (["трансплантация", "пересадка почки", "пересадка печени", "пересадка сердца", "отторжение трансплантата", "иммуносупрессия"], ["Z94", "T86"]),
    (["неонатология", "новорожденный", "недоношенный", "желтуха новорожденных", "асфиксия", "рдс", "респираторный дистресс"], ["P07", "P21", "P22", "P59", "P36"]),
]

CYR_TO_LAT = str.maketrans({
    "А": "A", "В": "B", "С": "C", "Е": "E", "Н": "H",
    "К": "K", "М": "M", "О": "O", "Р": "P", "Т": "T", "Х": "X",
    "И": "I", "Й": "I", "Ж": "J", "Д": "D", "Г": "G", "Л": "L",
    "Н": "H", "П": "P", "С": "C", "У": "U", "Ф": "F", "З": "Z",
    "а": "A", "в": "B", "с": "C", "е": "E", "н": "H",
    "к": "K", "м": "M", "о": "O", "р": "P", "т": "T", "х": "X",
    "и": "I", "й": "I", "ж": "J", "д": "D", "г": "G", "л": "L",
    "п": "P", "у": "U", "ф": "F", "з": "Z",
})

def clean_title_and_meta(doc):
    # Fix known minor metadata artifacts on NB docs
    title = re.sub(r"\s+", " ", doc["title"]).strip()
    dec_date = doc.get("decree_date", "")
    dec_num = doc.get("decree_number", "")
    if dec_num in ("2435-", "2435", "2435-XII", "1446", "1331", "360"):
        dec_date = ""
        dec_num = ""
    # Fix nb_75 which is actually cardiology decree № 59 (06.06.2017)
    if doc["id"] == "nb_75" and "кардиолог" not in title.lower():
        if "артериальной гипертензи" in doc["sections"][0]["content"][:5000].lower() or "ишемической болезни сердца" in doc["sections"][0]["content"][:5000].lower():
            title = "Клинические протоколы диагностики и лечения заболеваний системы кровообращения (Постановление МЗ РБ от 06.06.2017 № 59)"
            doc["categories"] = ["Болезни системы кровообращения"]
            dec_date = "06.06.2017"
            dec_num = "59"
    if doc["id"] == "nb_62":
        title = "Клинический протокол «Диагностика, лечение и медицинская реабилитация пациентов с термической травмой и ее последствиями»"
    if doc["id"] == "nb_54":
        title = "Клинический протокол (Постановление МЗ РБ № 572)"
    if doc["id"] == "nb_73":
        title = "Клинические протоколы диагностики и лечения дерматовенерологических заболеваний (Приказ МЗ РБ от 26.12.2011 № 1245)"
        dec_date = "26.12.2011"
        dec_num = "1245"
    if doc["id"] == "nb_77":
        title = "Клинические протоколы диагностики и лечения неврологических заболеваний (взрослое население)"
    if doc["id"] == "nb_83":
        title = "Приказ МЗ РБ от 11.06.2024 № 842 «Об организации паллиативной медицинской помощи взрослому населению»"
        doc["categories"] = ["Паллиативная помощь"]
        dec_date = "11.06.2024"
        dec_num = "842"
    doc["title"] = title
    doc["decree_date"] = dec_date
    doc["decree_number"] = dec_num

    # Enhance TOC for single-section protocols that use Приложение / Таблица N structure
    if len(doc["sections"]) == 1 and doc["char_count"] > 4000:
        full_text = doc["sections"][0]["content"]
        lines = full_text.splitlines()
        markers = []
        for idx, line in enumerate(lines):
            s = line.strip()
            if re.fullmatch(r"(Приложение(?:\s+\d+)?|Таблица\s+\d+\.?)", s, re.I):
                # Grab short descriptive next line if available
                nxt = ""
                for k in range(idx + 1, min(idx + 4, len(lines))):
                    cand = lines[k].strip()
                    if cand:
                        nxt = cand[:80]
                        break
                label = f"{s}: {nxt}" if nxt and not nxt.lower().startswith("таблица") else s
                markers.append((idx, label))
        if len(markers) >= 2:
            new_secs = []
            if markers[0][0] > 0:
                pre = "\n".join(lines[:markers[0][0]]).strip()
                if pre:
                    new_secs.append({"order": 0, "level": 1, "title": "Общие положения и реквизиты", "content": pre})
            for m_i, (l_idx, lbl) in enumerate(markers):
                end_idx = markers[m_i + 1][0] if m_i + 1 < len(markers) else len(lines)
                chunk = "\n".join(lines[l_idx:end_idx]).strip()
                if chunk:
                    new_secs.append({"order": len(new_secs), "level": 1, "title": lbl, "content": chunk})
            if len(new_secs) >= 2:
                doc["sections"] = new_secs
    return doc

def extract_primary_icds(doc):
    """Codes appearing in title or first 2 sections (preamble / General Provisions)."""
    head_text = doc["title"] + "\n" + "\n".join(s["content"][:8000] for s in doc["sections"][:2])
    found = set()
    for code in doc["icd_codes"]:
        if code in head_text or code.split(".")[0] in head_text:
            found.add(code)
    return found

def build_keywords_for_doc(doc, primary_icds):
    """Attach matching synonym group terms to protocol for instant smart FTS recall."""
    doc_icds_3 = set(c.split(".")[0] for c in doc["icd_codes"])
    primary_3 = set(c.split(".")[0] for c in primary_icds)
    title_low = (doc["title"] + " " + " ".join(s["title"] for s in doc["sections"][:15])).lower().replace("ё", "е")
    extra_terms = set()
    for terms, icd_prefixes in MEDICAL_SYNONYM_GROUPS:
        # Match by primary ICD or title keyword
        icd_hit = bool(primary_3 & set(icd_prefixes))
        term_hit = any((len(t) >= 4 and t in title_low) for t in terms)
        if icd_hit or term_hit:
            for t in terms:
                extra_terms.add(t)
    return " ".join(sorted(extra_terms))

def build_database():
    print(f"Loading merged protocols from {MERGED_JSON}...")
    with open(MERGED_JSON, "r", encoding="utf-8") as f:
        docs = json.load(f)
    print(f"Loaded {len(docs)} protocols.")

    if os.path.exists(OUT_DB):
        os.remove(OUT_DB)

    conn = sqlite3.connect(OUT_DB)
    conn.execute("PRAGMA page_size = 4096;")
    conn.execute("PRAGMA journal_mode = OFF;")
    conn.execute("PRAGMA synchronous = OFF;")
    conn.execute("PRAGMA temp_store = MEMORY;")

    cur = conn.cursor()

    # Schema
    cur.executescript("""
    CREATE TABLE db_meta (
        key TEXT PRIMARY KEY,
        value TEXT NOT NULL
    );

    CREATE TABLE protocols (
        id TEXT PRIMARY KEY,
        title TEXT NOT NULL,
        category TEXT NOT NULL,
        categories_json TEXT NOT NULL,
        decree_number TEXT NOT NULL DEFAULT '',
        decree_date TEXT NOT NULL DEFAULT '',
        audience TEXT NOT NULL DEFAULT 'Общий',
        source TEXT NOT NULL,
        source_url TEXT NOT NULL DEFAULT '',
        icd_summary TEXT NOT NULL DEFAULT '',
        section_count INTEGER NOT NULL DEFAULT 0,
        char_count INTEGER NOT NULL DEFAULT 0,
        search_keywords TEXT NOT NULL DEFAULT ''
    );

    CREATE TABLE protocol_sections (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        protocol_id TEXT NOT NULL,
        section_order INTEGER NOT NULL,
        level INTEGER NOT NULL DEFAULT 1,
        title TEXT NOT NULL,
        content TEXT NOT NULL,
        FOREIGN KEY (protocol_id) REFERENCES protocols(id)
    );

    CREATE TABLE protocol_icd_codes (
        protocol_id TEXT NOT NULL,
        code TEXT NOT NULL,
        code_prefix TEXT NOT NULL,
        is_primary INTEGER NOT NULL DEFAULT 0,
        PRIMARY KEY (protocol_id, code)
    );

    CREATE TABLE search_synonyms (
        term TEXT NOT NULL,
        group_id INTEGER NOT NULL,
        expanded_terms TEXT NOT NULL,
        icd_prefixes TEXT NOT NULL
    );

    -- FTS4 (unicode61) — 100% supported on Android API 26+ (Android 8+)
    CREATE VIRTUAL TABLE protocols_fts USING fts4(
        protocol_id,
        title,
        category,
        decree_info,
        icd_codes,
        toc_titles,
        search_keywords,
        tokenize=unicode61
    );

    -- External-content FTS4 table: avoids duplicating 28 MB of full text in DB!
    CREATE VIRTUAL TABLE sections_fts USING fts4(
        content="protocol_sections",
        title,
        content,
        tokenize=unicode61
    );
    """)

    # Populate synonyms
    syn_rows = []
    for gid, (terms, icds) in enumerate(MEDICAL_SYNONYM_GROUPS, 1):
        exp = " ".join(terms)
        icd_str = " ".join(icds)
        for t in terms:
            syn_rows.append((t.lower().replace("ё", "е"), gid, exp, icd_str))
    cur.executemany("INSERT INTO search_synonyms (term, group_id, expanded_terms, icd_prefixes) VALUES (?, ?, ?, ?)", syn_rows)

    total_sections = 0
    total_icd_rows = 0
    total_chars = 0

    # Load PyMuPDF-extracted structured tables cache (300 PDFs, 2,688 tables)
    tables_cache = {}
    if os.path.exists(PYMUPDF_TABLES_CACHE):
        print(f"Loading extracted PDF tables from {PYMUPDF_TABLES_CACHE}...")
        with open(PYMUPDF_TABLES_CACHE, "r", encoding="utf-8") as f_tc:
            tables_cache = json.load(f_tc)
        print(f"Loaded structured tables for {len(tables_cache)} protocols.")

    # Load structured nosology chapters for old multi-page tabular orders (v15)
    old_tabular_cache = {}
    if os.path.exists(OLD_TABULAR_SECTIONS_CACHE):
        print(f"Loading old tabular nosology sections from {OLD_TABULAR_SECTIONS_CACHE}...")
        with open(OLD_TABULAR_SECTIONS_CACHE, "r", encoding="utf-8") as f_ot:
            old_tabular_cache = json.load(f_ot)
        print(f"Loaded structured nosology sections for {len(old_tabular_cache)} old tabular orders.")

    # Load rendered diagram images manifest (Order 1030 algorithms + 36 graphic-only appendices)
    diagrams_manifest = {"order_1030_algorithms": {}, "graphic_appendices": {}}
    if os.path.exists(DIAGRAMS_MANIFEST):
        with open(DIAGRAMS_MANIFEST, "r", encoding="utf-8") as f_dm:
            diagrams_manifest = json.load(f_dm)
        print(f"Loaded diagrams manifest: {len(diagrams_manifest.get('order_1030_algorithms', {}))} Order 1030 algs, {len(diagrams_manifest.get('graphic_appendices', {}))} graphic appendices.")

    tables_applied = 0
    inserted_protocols = 0
    for doc in docs:
        pid = doc["id"]
        if pid in SKIP_PROTOCOL_IDS:
            print(f"Skipping duplicate protocol {pid}...")
            continue
        inserted_protocols += 1
        # Replace scan/garbled PDFs with freshly OCR'd clean Russian text
        if pid in OCR_OVERRIDE_FILES and os.path.exists(OCR_OVERRIDE_FILES[pid]):
            with open(OCR_OVERRIDE_FILES[pid], "r", encoding="utf-8") as f_ocr:
                ocr_raw = f_ocr.read()
            new_secs = split_ocr_text_into_sections(ocr_raw)
            doc["sections"] = new_secs
            doc["char_count"] = sum(len(s["content"]) for s in new_secs)
            found_icds = sorted(set(doc.get("icd_codes", [])) | set(_RE_ICD_EXTRACT.findall("\n".join(s["content"] for s in new_secs))))
            doc["icd_codes"] = found_icds
        elif pid in old_tabular_cache and len(old_tabular_cache[pid]) >= 3:
            new_secs = old_tabular_cache[pid]
            doc["sections"] = new_secs
            doc["char_count"] = sum(len(s["content"]) for s in new_secs)
            found_icds = sorted(set(doc.get("icd_codes", [])) | set(_RE_ICD_EXTRACT.findall("\n".join(s["title"] + " " + s["content"] for s in new_secs))))
            doc["icd_codes"] = found_icds
        elif pid in tables_cache:
            tc_text = tables_cache[pid].get("text", "")
            old_len = sum(len(s.get("content", "")) for s in doc.get("sections", []))
            if len(tc_text) >= int(old_len * 0.70) and "|" in tc_text:
                new_secs = split_ocr_text_into_sections(tc_text)
                doc["sections"] = new_secs
                doc["char_count"] = sum(len(s["content"]) for s in new_secs)
                tables_applied += 1

        doc = clean_title_and_meta(doc)

        # Clean PUA/Symbol/Wingdings chars, UUID artifacts, and leading duplicate section headings across ALL 412 protocols
        cleaned_sections = []
        for s in doc["sections"]:
            clean_title = clean_protocol_text(s.get("title", "")).replace("\n", " ").strip()
            clean_content = clean_protocol_text(s.get("content", ""))
            clean_content = strip_leading_duplicate_title(clean_title, clean_content)
            if clean_content or clean_title:
                cleaned_sections.append({
                    "order": len(cleaned_sections),
                    "level": s.get("level", 1),
                    "title": clean_title or "Раздел",
                    "content": clean_content,
                })
        # Clean bloated decree preambles (e.g. Decree № 50 where 14 KB of repealed old protocol tables sit before УТВЕРЖДЕНО / ГЛАВА 1)
        if len(cleaned_sections) >= 2:
            s0 = cleaned_sections[0]
            if s0["title"].lower().startswith("общие") and len(s0["content"]) > 3500:
                c0 = s0["content"]
                utv_matches = list(re.finditer(r"(?m)^\s*УТВЕРЖДЕНО\b", c0))
                if utv_matches:
                    tail = c0[utv_matches[-1].start():].strip()
                    if 40 <= len(tail) <= 2500:
                        s0["content"] = tail
                elif re.search(r"признать утративш|внести изменени", c0, re.I):
                    # Keep only the clean opening decree citation lines
                    head_lines = [l for l in c0.splitlines() if l.strip()][:12]
                    s0["content"] = "\n".join(head_lines).strip()

        doc["sections"] = build_hierarchical_sections(cleaned_sections)

        # Embed rendered diagram images ([IMG] filename) for Order 1030 algorithms, graphic appendices & embedded chapter diagrams
        o1030_map = diagrams_manifest.get("order_1030_algorithms", {})
        app_img_map = diagrams_manifest.get("graphic_appendices", {})
        sec_img_map = diagrams_manifest.get("section_diagrams", {})
        for sec in doc["sections"]:
            if pid == "mz_ea9d49df2285":
                m_alg = re.match(r"^Алгоритм\s+(\d+)\b", sec["title"])
                if m_alg and m_alg.group(1) in o1030_map:
                    imgs = o1030_map[m_alg.group(1)]
                    img_lines = "\n".join(f"[IMG] {fn}" for fn in imgs)
                    sec["content"] = img_lines
            else:
                g_key = f"{pid}::{sec['title'].lower()}"
                g_key_base = f"{pid}::{sec.get('_base_title', sec['title']).lower()}"
                matched_app = app_img_map.get(g_key) or app_img_map.get(g_key_base)
                matched_sec = sec_img_map.get(g_key) or sec_img_map.get(g_key_base)
                if matched_app:
                    imgs = matched_app
                    img_lines = "\n".join(f"[IMG] {fn}" for fn in imgs)
                    base_ct = re.sub(r"\n*Примечание:\s*графическая схема-алгоритм[^\n]*", "", sec["content"]).strip()
                    sec["content"] = (base_ct + "\n\n" + img_lines).strip() if base_ct else img_lines
                elif matched_sec:
                    imgs = matched_sec
                    img_lines = "\n".join(f"[IMG] {fn}" for fn in imgs)
                    sec["content"] = (sec["content"].rstrip() + "\n\n" + img_lines).strip() if sec["content"].strip() else img_lines

        main_cat = resolve_primary_category(doc)
        cats = list(dict.fromkeys([main_cat] + [c for c in (doc.get("categories") or []) if "NotebookLM" not in c]))
        primary_icds = extract_primary_icds(doc)
        keywords = build_keywords_for_doc(doc, primary_icds)

        # Build concise ICD summary for UI cards (prefer ranges + top primary 3-char codes)
        ranges = doc.get("icd_ranges", [])
        if ranges:
            icd_summary = ", ".join(ranges[:8])
        else:
            p3 = sorted(set(c.split(".")[0] for c in (primary_icds or doc["icd_codes"])))
            icd_summary = ", ".join(p3[:10])
            if len(p3) > 10:
                icd_summary += f" (+{len(p3) - 10})"

        sections = doc["sections"]
        char_count = sum(len(s["content"]) for s in sections)
        total_chars += char_count

        cur.execute("""
            INSERT INTO protocols (
                id, title, category, categories_json, decree_number, decree_date,
                audience, source, source_url, icd_summary, section_count, char_count, search_keywords
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """, (
            pid,
            doc["title"],
            main_cat,
            json.dumps(cats, ensure_ascii=False),
            doc.get("decree_number", ""),
            doc.get("decree_date", ""),
            doc.get("audience", "Общий"),
            doc.get("source", "minzdrav.gov.by"),
            doc.get("source_url", ""),
            icd_summary,
            len(sections),
            char_count,
            keywords,
        ))

        toc_titles_list = []
        for s in sections:
            cur.execute("""
                INSERT INTO protocol_sections (protocol_id, section_order, level, title, content)
                VALUES (?, ?, ?, ?, ?)
            """, (pid, s["order"], s.get("level", 1), s["title"], s["content"]))
            sec_id = cur.lastrowid
            toc_titles_list.append(s["title"])
            total_sections += 1

        # Insert ICD codes
        icd_rows = []
        for c in doc["icd_codes"]:
            prefix = c.split(".")[0]
            is_prim = 1 if c in primary_icds else 0
            icd_rows.append((pid, c, prefix, is_prim))
        if icd_rows:
            cur.executemany(
                "INSERT OR IGNORE INTO protocol_icd_codes (protocol_id, code, code_prefix, is_primary) VALUES (?, ?, ?, ?)",
                icd_rows,
            )
            total_icd_rows += len(icd_rows)

        # Insert protocol FTS row
        decree_info = f"{doc.get('decree_date', '')} {doc.get('decree_number', '')}".strip()
        cur.execute("""
            INSERT INTO protocols_fts (protocol_id, title, category, decree_info, icd_codes, toc_titles, search_keywords)
            VALUES (?, ?, ?, ?, ?, ?, ?)
        """, (
            pid,
            doc["title"].replace("ё", "е").replace("Ё", "Е"),
            " ".join(cats).replace("ё", "е").replace("Ё", "Е"),
            decree_info,
            " ".join(doc["icd_codes"]),
            " | ".join(toc_titles_list).replace("ё", "е").replace("Ё", "Е"),
            keywords,
        ))

    # Indexes for fast queries
    cur.executescript("""
    CREATE INDEX idx_protocols_category ON protocols(category);
    CREATE INDEX idx_protocols_audience ON protocols(audience);
    CREATE INDEX idx_sections_proto_order ON protocol_sections(protocol_id, section_order);
    CREATE INDEX idx_icd_code ON protocol_icd_codes(code);
    CREATE INDEX idx_icd_prefix ON protocol_icd_codes(code_prefix);
    CREATE INDEX idx_icd_proto ON protocol_icd_codes(protocol_id);
    CREATE INDEX idx_syn_term ON search_synonyms(term);
    """)

    meta = {
        "schema_version": "16",
        "built_at_utc": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "protocol_count": str(inserted_protocols),
        "section_count": str(total_sections),
        "icd_row_count": str(total_icd_rows),
        "synonym_count": str(len(syn_rows)),
        "total_chars": str(total_chars),
    }
    cur.executemany("INSERT INTO db_meta (key, value) VALUES (?, ?)", list(meta.items()))

    conn.commit()
    print("Rebuilding & optimizing FTS4 indexes and running VACUUM...")
    conn.execute("INSERT INTO sections_fts(sections_fts) VALUES('rebuild');")
    conn.execute("INSERT INTO protocols_fts(protocols_fts) VALUES('optimize');")
    conn.execute("INSERT INTO sections_fts(sections_fts) VALUES('optimize');")
    conn.commit()
    conn.execute("VACUUM;")
    conn.close()

    raw_mb = os.path.getsize(OUT_DB) / 1024 / 1024
    print(f"Uncompressed SQLite DB: {OUT_DB} ({raw_mb:.2f} MB)")

    os.makedirs(ASSETS_DIR, exist_ok=True)
    print(f"Compressing to {OUT_DB_GZ} (gzip level 9)...")
    with open(OUT_DB, "rb") as f_in, gzip.open(OUT_DB_GZ, "wb", compresslevel=9) as f_out:
        shutil.copyfileobj(f_in, f_out)

    gz_mb = os.path.getsize(OUT_DB_GZ) / 1024 / 1024
    print(f"DONE! Compressed DB in assets: {OUT_DB_GZ} ({gz_mb:.2f} MB)")
    print(f"Stats: protocols={len(docs)}, sections={total_sections}, icd_rows={total_icd_rows}, synonyms={len(syn_rows)}, chars={total_chars:,}")

if __name__ == "__main__":
    build_database()
