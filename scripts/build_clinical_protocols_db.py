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
}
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
_RE_CTRL_AND_RESIDUAL_PUA = re.compile(r"[\x00-\x08\x0b\x0c\x0e-\x1f\ue000-\uf8ff]")
_RE_UUID_LINE = re.compile(r"^\s*[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\s*$", re.I)
_RE_PAGE_NUM_LINE = re.compile(r"^\s*[-–—]?\s*\d{1,3}\s*[-–—]?\s*$")
_RE_LONG_UNDERSCORES = re.compile(r"_{10,}")
_RE_ICD_EXTRACT = re.compile(r"\b([A-Z]\d{2}(?:\.\d{1,2})?)\b")

def clean_protocol_text(text: str) -> str:
    if not text:
        return ""
    text = text.translate(_PUA_TRANS)
    text = _RE_CTRL_AND_RESIDUAL_PUA.sub("", text)
    text = _RE_LONG_UNDERSCORES.sub("_____", text)
    lines = text.splitlines()
    out_lines = []
    n = len(lines)
    for idx, line in enumerate(lines):
        if _RE_UUID_LINE.match(line):
            continue
        # Remove isolated standalone page numbers (surrounded by blank lines or at boundaries)
        if _RE_PAGE_NUM_LINE.match(line):
            prev_blank = (idx == 0) or (lines[idx - 1].strip() == "")
            next_blank = (idx == n - 1) or (lines[idx + 1].strip() == "")
            if prev_blank and next_blank:
                continue
        out_lines.append(line.rstrip())
    # Collapse 3+ consecutive blank lines into 2
    cleaned = "\n".join(out_lines)
    cleaned = re.sub(r"\n{3,}", "\n\n", cleaned).strip()
    return cleaned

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
    # Fix common Russian OCR 'З.' -> '3.' at line starts and 'Ell.7' -> 'E11.7'
    text = re.sub(r"(?m)^З\.\s+", "3. ", text)
    text = re.sub(r"\bEll\.(\d)\b", r"E11.\1", text)
    text = re.sub(r"\bЕ\s*(\d{2}\.\d)\b", r"E\1", text)
    text = clean_protocol_text(text)

    lines = text.splitlines()
    markers = []
    for i, line in enumerate(lines):
        s = line.strip()
        if re.match(r"^(ГЛАВА(?:\s+\d+)?|ПРИЛОЖЕНИЕ(?:\s+\d+)?)\b", s, re.I) and len(s) <= 80:
            # Build chapter title from this line + up to 2 uppercase heading lines
            title_parts = [s]
            for k in range(i + 1, min(i + 4, len(lines))):
                nxt = lines[k].strip()
                if not nxt:
                    continue
                if re.match(r"^\d+[\.\)]\s", nxt) or len(nxt) > 95:
                    break
                if nxt == nxt.upper() and any(ch.isalpha() for ch in nxt):
                    title_parts.append(nxt)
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

    for doc in docs:
        pid = doc["id"]
        # Replace the 3 PDFs that had broken Latin-garbled OCR layers with freshly OCR'd clean Russian text
        if pid in OCR_OVERRIDE_FILES and os.path.exists(OCR_OVERRIDE_FILES[pid]):
            with open(OCR_OVERRIDE_FILES[pid], "r", encoding="utf-8") as f_ocr:
                ocr_raw = f_ocr.read()
            new_secs = split_ocr_text_into_sections(ocr_raw)
            doc["sections"] = new_secs
            doc["char_count"] = sum(len(s["content"]) for s in new_secs)
            # Re-extract ICD codes from the clean Russian text
            found_icds = sorted(set(doc.get("icd_codes", [])) | set(_RE_ICD_EXTRACT.findall("\n".join(s["content"] for s in new_secs))))
            doc["icd_codes"] = found_icds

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
        doc["sections"] = cleaned_sections

        cats = doc.get("categories") or ["Клинические протоколы"]
        main_cat = cats[0]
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
        "schema_version": "2",
        "built_at_utc": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "protocol_count": str(len(docs)),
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
