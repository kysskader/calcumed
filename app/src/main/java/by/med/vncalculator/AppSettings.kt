package by.med.vncalculator

import android.content.Context
import android.graphics.Typeface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import org.json.JSONArray
import org.json.JSONObject

enum class ThemeMode(val title: String) {
    SYSTEM("Системная"),
    LIGHT("Светлая"),
    DARK("Тёмная")
}

enum class AppFontFamily(
    val title: String,
    val previewSample: String,
    val fontFamily: FontFamily
) {
    TIMES_NEW_ROMAN("Times New Roman", "Клинический протокол • 120/80 мм рт. ст.", FontFamily.Serif),
    SYSTEM("Стандартный (Roboto)", "Клинический протокол • 120/80 мм рт. ст.", FontFamily.SansSerif),
    CONDENSED(
        "Компактный (Roboto Condensed)",
        "Клинический протокол • 120/80 мм рт. ст.",
        FontFamily(Typeface.create("sans-serif-condensed", Typeface.NORMAL))
    )
}

enum class DrugListSortMode(val title: String) {
    ALPHABETICAL("По алфавиту"),
    BY_GROUP("По группам")
}

enum class CalcViewMode(val title: String) {
    LIST("Список"),
    CARDS("Карточки")
}

enum class AccentColor(
    val title: String,
    val lightPrimary: Color,
    val lightOnPrimary: Color,
    val lightPrimaryContainer: Color,
    val lightOnPrimaryContainer: Color,
    val lightSecondaryContainer: Color,
    val lightOnSecondaryContainer: Color,
    val darkPrimary: Color,
    val darkOnPrimary: Color,
    val darkPrimaryContainer: Color,
    val darkOnPrimaryContainer: Color,
    val darkSecondaryContainer: Color,
    val darkOnSecondaryContainer: Color
) {
    SKY(
        title = "Спокойный голубой",
        lightPrimary = Color(0xFF2B6D94),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFD5E9F6),
        lightOnPrimaryContainer = Color(0xFF0E2C3E),
        lightSecondaryContainer = Color(0xFFE0ECF4),
        lightOnSecondaryContainer = Color(0xFF182D3B),
        darkPrimary = Color(0xFF5BA4CF),
        darkOnPrimary = Color(0xFF0B2435),
        darkPrimaryContainer = Color(0xFF1E4A66),
        darkOnPrimaryContainer = Color(0xFFD5E9F6),
        darkSecondaryContainer = Color(0xFF2D404F),
        darkOnSecondaryContainer = Color(0xFFE0ECF4)
    ),
    SLATE(
        title = "Серо-синий",
        lightPrimary = Color(0xFF4C627D),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFDCE4EE),
        lightOnPrimaryContainer = Color(0xFF162333),
        lightSecondaryContainer = Color(0xFFE3E9F0),
        lightOnSecondaryContainer = Color(0xFF1F2A37),
        darkPrimary = Color(0xFF7C93B0),
        darkOnPrimary = Color(0xFF142130),
        darkPrimaryContainer = Color(0xFF33455B),
        darkOnPrimaryContainer = Color(0xFFDCE4EE),
        darkSecondaryContainer = Color(0xFF3A4451),
        darkOnSecondaryContainer = Color(0xFFE3E9F0)
    ),
    TEAL(
        title = "Мягкий бирюзовый",
        lightPrimary = Color(0xFF24766E),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFD2EFEA),
        lightOnPrimaryContainer = Color(0xFF092F2B),
        lightSecondaryContainer = Color(0xFFDCEEEB),
        lightOnSecondaryContainer = Color(0xFF14302D),
        darkPrimary = Color(0xFF4DB6AC),
        darkOnPrimary = Color(0xFF082926),
        darkPrimaryContainer = Color(0xFF19524C),
        darkOnPrimaryContainer = Color(0xFFD2EFEA),
        darkSecondaryContainer = Color(0xFF2B4643),
        darkOnSecondaryContainer = Color(0xFFDCEEEB)
    ),
    SAGE(
        title = "Шалфейный",
        lightPrimary = Color(0xFF476F60),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFDCEBE4),
        lightOnPrimaryContainer = Color(0xFF132B22),
        lightSecondaryContainer = Color(0xFFE3EEE9),
        lightOnSecondaryContainer = Color(0xFF1C2E27),
        darkPrimary = Color(0xFF7FA998),
        darkOnPrimary = Color(0xFF112820),
        darkPrimaryContainer = Color(0xFF304E43),
        darkOnPrimaryContainer = Color(0xFFDCEBE4),
        darkSecondaryContainer = Color(0xFF374841),
        darkOnSecondaryContainer = Color(0xFFE3EEE9)
    ),
    EMERALD(
        title = "Приглушённый зелёный",
        lightPrimary = Color(0xFF2D7552),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFD4EFE0),
        lightOnPrimaryContainer = Color(0xFF0C2D1D),
        lightSecondaryContainer = Color(0xFFDFEFE6),
        lightOnSecondaryContainer = Color(0xFF162E22),
        darkPrimary = Color(0xFF5CB88A),
        darkOnPrimary = Color(0xFF0A2A1A),
        darkPrimaryContainer = Color(0xFF1E5239),
        darkOnPrimaryContainer = Color(0xFFD4EFE0),
        darkSecondaryContainer = Color(0xFF2E473B),
        darkOnSecondaryContainer = Color(0xFFDFEFE6)
    ),
    OLIVE(
        title = "Оливковый",
        lightPrimary = Color(0xFF5B6D37),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFE3EBD3),
        lightOnPrimaryContainer = Color(0xFF202B0D),
        lightSecondaryContainer = Color(0xFFE8EEDC),
        lightOnSecondaryContainer = Color(0xFF242D16),
        darkPrimary = Color(0xFF94A86B),
        darkOnPrimary = Color(0xFF212B0E),
        darkPrimaryContainer = Color(0xFF3E4D24),
        darkOnPrimaryContainer = Color(0xFFE3EBD3),
        darkSecondaryContainer = Color(0xFF404834),
        darkOnSecondaryContainer = Color(0xFFE8EEDC)
    ),
    SAND(
        title = "Тёплый песочный",
        lightPrimary = Color(0xFF826733),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFF3E9D6),
        lightOnPrimaryContainer = Color(0xFF31230B),
        lightSecondaryContainer = Color(0xFFF1EBDF),
        lightOnSecondaryContainer = Color(0xFF2E2516),
        darkPrimary = Color(0xFFC9A96E),
        darkOnPrimary = Color(0xFF33250B),
        darkPrimaryContainer = Color(0xFF5A4620),
        darkOnPrimaryContainer = Color(0xFFF3E9D6),
        darkSecondaryContainer = Color(0xFF4A4234),
        darkOnSecondaryContainer = Color(0xFFF1EBDF)
    ),
    AMBER(
        title = "Мягкий янтарь",
        lightPrimary = Color(0xFF8C6220),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFF5E7CE),
        lightOnPrimaryContainer = Color(0xFF362207),
        lightSecondaryContainer = Color(0xFFF2E9DA),
        lightOnSecondaryContainer = Color(0xFF302412),
        darkPrimary = Color(0xFFD4A359),
        darkOnPrimary = Color(0xFF382406),
        darkPrimaryContainer = Color(0xFF624314),
        darkOnPrimaryContainer = Color(0xFFF5E7CE),
        darkSecondaryContainer = Color(0xFF4D4130),
        darkOnSecondaryContainer = Color(0xFFF2E9DA)
    ),
    TERRACOTTA(
        title = "Терракотовый",
        lightPrimary = Color(0xFF94503C),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFF4DFD8),
        lightOnPrimaryContainer = Color(0xFF3B1910),
        lightSecondaryContainer = Color(0xFFF2E4DF),
        lightOnSecondaryContainer = Color(0xFF352019),
        darkPrimary = Color(0xFFCE836D),
        darkOnPrimary = Color(0xFF3D1A10),
        darkPrimaryContainer = Color(0xFF663526),
        darkOnPrimaryContainer = Color(0xFFF4DFD8),
        darkSecondaryContainer = Color(0xFF4E3B35),
        darkOnSecondaryContainer = Color(0xFFF2E4DF)
    ),
    ROSE(
        title = "Пыльная роза",
        lightPrimary = Color(0xFF8F4A58),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFF4DFE3),
        lightOnPrimaryContainer = Color(0xFF3B141D),
        lightSecondaryContainer = Color(0xFFF1E3E6),
        lightOnSecondaryContainer = Color(0xFF341E23),
        darkPrimary = Color(0xFFC97E8D),
        darkOnPrimary = Color(0xFF3D151F),
        darkPrimaryContainer = Color(0xFF63313C),
        darkOnPrimaryContainer = Color(0xFFF4DFE3),
        darkSecondaryContainer = Color(0xFF4D393E),
        darkOnSecondaryContainer = Color(0xFFF1E3E6)
    ),
    LAVENDER(
        title = "Лавандовый",
        lightPrimary = Color(0xFF62568B),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFE6E2F4),
        lightOnPrimaryContainer = Color(0xFF221B3A),
        lightSecondaryContainer = Color(0xFFEAE7F2),
        lightOnSecondaryContainer = Color(0xFF262136),
        darkPrimary = Color(0xFF9B8EC4),
        darkOnPrimary = Color(0xFF241C3D),
        darkPrimaryContainer = Color(0xFF433A63),
        darkOnPrimaryContainer = Color(0xFFE6E2F4),
        darkSecondaryContainer = Color(0xFF403C4F),
        darkOnSecondaryContainer = Color(0xFFEAE7F2)
    ),
    INDIGO(
        title = "Приглушённый индиго",
        lightPrimary = Color(0xFF4956A3),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFDFE3F8),
        lightOnPrimaryContainer = Color(0xFF161E4A),
        lightSecondaryContainer = Color(0xFFE5E7F5),
        lightOnSecondaryContainer = Color(0xFF1F243F),
        darkPrimary = Color(0xFF7E8CE0),
        darkOnPrimary = Color(0xFF171F4D),
        darkPrimaryContainer = Color(0xFF313B75),
        darkOnPrimaryContainer = Color(0xFFDFE3F8),
        darkSecondaryContainer = Color(0xFF3A3F57),
        darkOnSecondaryContainer = Color(0xFFE5E7F5)
    )
}

enum class AnimationMode(val title: String, val subtitle: String, val durationMs: Int) {
    OFF("Выкл", "Мгновенный отклик без переходов", 0),
    LIGHT("Лёгкие", "Быстрое и аккуратное раскрытие", 160),
    SMOOTH("Плавные", "Мягкая смена вкладок и прогресс-баров", 260)
}

enum class FontSizePreset(
    val title: String,
    val uiScaleFactor: Float,
    val cardTextScaleFactor: Float
) {
    STANDARD("Стандарт", 1.0f, 1.0f),
    MEDIUM("Средний", 1.08f, 1.12f),
    LARGE("Крупный", 1.16f, 1.24f)
}

data class VteScaleHistoryRecord(
    val timestampMs: Long,
    val scoreText: String,
    val riskTitle: String,
    val selectedIds: List<String>
)

enum class AppSection(
    val title: String,
    val shortLabel: String,
    val subtitle: String,
    val badge: String,
    val overview: String,
    val features: List<String>,
    val legalBasis: String
) {
    VN_CALC(
        title = "Калькулятор ВН",
        shortLabel = "Калькулятор",
        subtitle = "Расчёт дней ВН, ВКК и МРЭК",
        badge = "ВН",
        overview = "Быстрый расчёт длительности временной нетрудоспособности и контроль обязательных сроков направления на ВКК и МРЭК.",
        features = listOf(
            "Расчёт одного или нескольких периодов ВН с автоматическим объединением пересекающихся дат.",
            "Автоматический расчёт контрольных рубежей (10, 30, 60, 90, 105, 120, 150 дней) и остатка дней до них.",
            "Сверка текущей длительности случая с ориентировочными сроками по Приказу № 1657."
        ),
        legalBasis = "Постановление МЗ РБ № 104 от 24.12.2014; Постановление МЗ и Минтруда № 1/1 от 04.01.2018; Приказ МЗ РБ № 1657."
    ),
    ORDER_1657(
        title = "Сроки ВН (№ 1657)",
        shortLabel = "Сроки ВН",
        subtitle = "Ориентировочные сроки по МКБ-10",
        badge = "№ 1657",
        overview = "Справочник ориентировочных сроков временной нетрудоспособности по кодам МКБ-10 и диагнозам.",
        features = listOf(
            "Мгновенный поиск по коду МКБ-10 и названию заболевания.",
            "Избранные диагнозы для быстрого доступа на приёме.",
            "Переход в калькулятор ВН с карточкой сверки сроков."
        ),
        legalBasis = "Приказ МЗ РБ № 1657 (ориентировочные сроки временной нетрудоспособности)."
    ),
    VN_MEMO(
        title = "Памятка по ВН и ВКК",
        shortLabel = "Памятка ВН",
        subtitle = "Оформление ЛН, сроки ВКК и МРЭК",
        badge = "№ 1/1",
        overview = "Подробная и структурированная памятка для врача по правилам оформления листков нетрудоспособности, справок и работе с ВКК/МРЭК.",
        features = listOf(
            "Сроки единоличного продления, подпись заведующего отделением, пороги ВКК и МРЭК (включая туберкулёз и работающих инвалидов).",
            "Правила выдачи ЛН за прошедшее время, уход за ребёнком и взрослым, алкогольное опьянение и нарушение режима.",
            "Когда выдаётся справка вместо ЛН, выписка из стационара, исправления, дубликат и закрытие ЛН.",
            "Быстрый поиск по ключевым словам с цветовым выделением сроков и формулировок."
        ),
        legalBasis = "Постановление МЗ РБ и Минтруда от 04.01.2018 № 1/1; Постановление МЗ РБ от 24.12.2014 № 104."
    ),
    ORDER_1201(
        title = "Наблюдение (№ 1201)",
        shortLabel = "Наблюдение",
        subtitle = "Динамическое наблюдение по МКБ-10",
        badge = "№ 1201",
        overview = "Справочник динамического медицинского наблюдения взрослого и детского населения по кодам МКБ-10.",
        features = listOf(
            "Поиск по МКБ-10 и диагнозу с разделением на взрослых и детей.",
            "Кратность осмотров специалистов, обязательный минимум обследований и сроки наблюдения.",
            "Ссылки на номер приказа и пункт на каждой карточке, удобное копирование назначения и переход к срокам ВН № 1657."
        ),
        legalBasis = "Приказ МЗ РБ от 12.09.2022 № 1201 (Приложения 1 и 2) и профильные клинические протоколы."
    ),
    FAVORITES(
        title = "Избранное",
        shortLabel = "Избранное",
        subtitle = "Сохранённые записи со всех разделов",
        badge = "★",
        overview = "Единый раздел со всеми избранными клиническими протоколами, калькуляторами, сроками ВН, схемами наблюдения и антибиотикотерапии.",
        features = listOf(
            "Группировка сохранённых записей по разделам приложения.",
            "Быстрый поиск по всем избранным позициям.",
            "Прямой переход к записи и снятие отметки избранного в один тап."
        ),
        legalBasis = "Локальное хранилище устройства (данные не покидают телефон)."
    ),
    ONCO_389(
        title = "Онкология",
        shortLabel = "Онкология",
        subtitle = "Скрининг и диагностический минимум",
        badge = "№ 389",
        overview = "Справочник онкологического скрининга и диагностического минимума по 26 органам/локализациям при подозрении на ЗНО.",
        features = listOf(
            "Скрининг: диспансеризация (№ 173), 4 программы ранней диагностики (МЖ/BI-RADS, ПЖ/ПСА, ШМ/ПАП-ВПЧ, голова и шея/№ 572) и 9 «красных флагов» Формы 1-А.",
            "Диагностический минимум: 26 отдельных органов и локализаций (Постановления 2026 г. № 32, № 33, № 35, № 36, № 39 и № 60) с поиском по МКБ-10 и копированием."
        ),
        legalBasis = "Приказ МЗ РБ № 389 (2025); Постановления № 32, № 33, № 35, № 36, № 39 (2026); Постановление № 60 (2018); Приказы № 572 и № 1018; Постановление № 173."
    ),
    ANTIBIOTICS(
        title = "Антибиотики",
        shortLabel = "Антибиотики",
        subtitle = "Нозологии, профилактика и правила",
        badge = "№ 522",
        overview = "Офлайн-справочник рациональной антимикробной терапии, периоперационной профилактики и правил назначения антибиотиков.",
        features = listOf(
            "Схемы эмпирической терапии по нозологиям (препараты выбора, альтернативы, дозы и длительность).",
            "Периоперационная антибиотикопрофилактика перед хирургическими вмешательствами.",
            "Правила назначения препаратов резерва, ограничения и клиническая памятка."
        ),
        legalBasis = "Приказ МЗ РБ № 522 (рациональное применение антимикробных лекарственных препаратов)."
    ),
    DOSE_CALC(
        title = "Калькулятор СКФ и доз",
        shortLabel = "СКФ и дозы",
        subtitle = "CKD-EPI 2021, ОПП и подбор доз",
        badge = "СКФ",
        overview = "Калькулятор функции почек и автоматической коррекции доз антимикробных препаратов у взрослых и детей.",
        features = listOf(
            "Расчёт рСКФ по формуле CKD-EPI 2021 и деиндексированной рСКФ с учётом площади поверхности тела.",
            "Оценка острого повреждения почек (ОПП) по формуле Джеллиффа и стадирование.",
            "Автоматический подбор режима дозирования препаратов при снижении СКФ и педиатрический расчёт по массе тела."
        ),
        legalBasis = "Клинические рекомендации KDIGO (CKD-EPI 2021, ОПП); Приказ МЗ РБ № 522."
    ),
    VTE_SCALES(
        title = "Калькуляторы и шкалы",
        shortLabel = "Калькуляторы",
        subtitle = "64 расчёта и 4 шкалы ВТЭО",
        badge = "68",
        overview = "Единый офлайн-каталог медицинских калькуляторов по 10 специальностям и шкал ВТЭО/рисков.",
        features = listOf(
            "64 медицинских расчёта по 10 специальностям (нефрология с CKD-EPI 2021 и Джеллифф, ОРИТ/КОС/ИВЛ, ожоги, кардиология, гепатология, онкогематология, пульмонология, эндокринология, педиатрия, ревматология).",
            "Интерактивные шкалы ВТЭО и рисков: Caprini (39 факторов), Wells ТГВ/ТЭЛА и HAS-BLED с памятью последних расчётов.",
            "Подробная интерпретация результатов, методика расчёта, нормативные ссылки, избранное и копирование в один тап."
        ),
        legalBasis = "Клинические протоколы МЗ РБ (№ 93, № 522, № 100, № 118, № 17 и др.)."
    ),
    VTE_ANTICOAG(
        title = "Антикоагулянты и мост",
        shortLabel = "Антикоагул.",
        subtitle = "Дозы НМГ/ПОАК и отмена перед операцией",
        badge = "№ 17",
        overview = "Подбор профилактических и лечебных доз антикоагулянтов с учётом веса и СКФ, а также правила периоперационной отмены.",
        features = listOf(
            "Расчёт доз НМГ, фондапаринукса, НФГ и ПОАК с синхронизацией параметров пациента и рСКФ из «Калькулятора СКФ».",
            "Сроки отмены и возобновления антикоагулянтов и антиагрегантов при низком и высоком риске кровотечения, мост-терапия и нейроаксиальная анестезия.",
            "Прямой переход к оценке риска кровотечения по шкале HAS-BLED и правила переключения препаратов."
        ),
        legalBasis = "Постановление МЗ РБ № 17 от 22.03.2022 («ТГВ»); Постановление № 55 («ХЗВ»); Постановление № 57 («Анестезия»)."
    ),
    CLINICAL_PROTOCOLS(
        title = "Клинические протоколы",
        shortLabel = "Протоколы",
        subtitle = "Полные протоколы МЗ РБ по специальностям",
        badge = "МЗ РБ",
        overview = "Офлайн-библиотека полных текстов клинических протоколов МЗ РБ с разделением по специальностям, оглавлением и умным поиском.",
        features = listOf(
            "Разделение по 23 медицинским специальностям с фильтром по взрослому и детскому населению и списком избранного.",
            "Умный поиск по заболеванию, синонимам, аббревиатурам и кодам МКБ-10 (включая ввод кириллицей и защиту от опечаток).",
            "Полные дословные тексты с интерактивным содержанием, быстрыми переходами к главам и поиском внутри открытого протокола."
        ),
        legalBasis = "Официальный реестр клинических протоколов Министерства здравоохранения Республики Беларусь (minzdrav.gov.by)."
    ),
    ANESTHESIOLOGY(
        title = "Анестезиология",
        shortLabel = "Анестезия",
        subtitle = "Предоперационный осмотр и чек-листы (№ 57)",
        badge = "№ 57",
        overview = "Профильный экран анестезиолога-реаниматолога: предоперационные шкалы, дозы индукции / RSI, трудные ДП и экстренные чек-листы по Пост. № 57.",
        features = listOf(
            "12 профильных калькуляторов (ASA, МНОАР, RCRI, STOP-BANG, Москва-TD + EGRI, размеры ЭТТ, ОЦК/ABL, дозы индукции/RSI, Apfel, Альдретт).",
            "6 пошаговых чек-листов: RSI, трудная интубация/CICO, LAST, злокачественная гипертермия, ПОТР и предоперационное голодание.",
            "Прямой переход к тексту Постановления МЗ РБ № 57."
        ),
        legalBasis = "Постановление МЗ РБ № 57 от 19.04.2023 («Анестезиологическое обеспечение хирургических вмешательств»)."
    ),
    ICU_RESUSCITATION(
        title = "Реанимация (ОРИТ)",
        shortLabel = "ОРИТ",
        subtitle = "Интенсивная терапия и экстренные алгоритмы",
        badge = "№ 99/100",
        overview = "Профильный экран отделения реанимации и интенсивной терапии: инфузия, КЩС, ИВЛ, шкалы тяжести и ургентные алгоритмы по Пост. № 99 и № 100.",
        features = listOf(
            "22 профильных калькулятора (инфузомат, КЩС, баланс жидкости со степенями гипогидратации, электролиты, стартовые параметры ИВЛ, SOFA, APACHE II, SAPS II, ШКГ, FOUR, RASS, CAM-ICU, ДВС).",
            "8 пошаговых экстренных алгоритмов: СЛР/ACLS и ROSC, шок, анафилаксия, гиперкалиемия, гипонатриемия/ацидоз, эпистатус, массивная кровопотеря, ОПечН.",
            "Быстрый переход к текстам Постановлений МЗ РБ № 99 и № 100."
        ),
        legalBasis = "Постановление МЗ РБ № 99 от 23.08.2021; Постановление МЗ РБ № 100 от 13.06.2023."
    )
}

object AppSettings {
    private const val PREFS_NAME = "vn_calculator_prefs"
    private const val KEY_THEME = "theme_mode"
    private const val KEY_DYNAMIC = "dynamic_color"
    private const val KEY_ACCENT_COLOR = "accent_color"
    private const val KEY_INTERFACE_FONT_PRESET = "interface_font_size_preset"
    private const val KEY_CARD_FONT_PRESET = "card_font_size_preset"
    private const val KEY_APP_FONT_FAMILY = "protocol_font_family_v21"
    private const val KEY_ANIM = "animation_mode"
    private const val KEY_COMPACT = "compact_cards"
    private const val KEY_SMART_BACK = "smart_back_navigation"
    private const val KEY_MILESTONE_REMAINING = "show_milestone_remaining_days"
    private const val KEY_ENABLE_1657_COMPARISON = "enable_1657_comparison"
    private const val KEY_START_TAB_INDEX = "start_tab_index"
    private const val KEY_ENABLED_TABS = "enabled_tabs"
    private const val KEY_VTE_TAB_MIGRATED = "vte_tab_migrated_v18"
    private const val KEY_FAVORITES = "favorite_entries"
    private const val KEY_DRUG_LIST_SORT_MODE = "drug_list_sort_mode"
    private const val KEY_DEFAULT_VN_SUBMODE = "default_vn_submode"
    private const val KEY_PC_BRIDGE_CODE = "pc_bridge_code"
    private const val KEY_PC_BRIDGE_AUTO_COPY = "pc_bridge_auto_copy"
    private const val KEY_SHOW_OCR_FAB = "show_ocr_scanner_fab"
    private const val KEY_DEFAULT_OBS_SUBMODE = "default_obs_submode"
    private const val KEY_DEFAULT_ABX_SUBMODE = "default_abx_submode"
    private const val KEY_DEFAULT_VTE_SUBMODE = "default_vte_submode"
    private const val KEY_VTE_SCALE_HISTORY_PREFIX = "vte_scale_history_"
    private const val KEY_PINNED_SECTIONS = "pinned_sections_v18"
    private const val KEY_START_SECTION = "start_section_v18"
    private const val KEY_HAS_CHOSEN_WORK_PROFILE = "has_chosen_work_profile_v18"
    private const val KEY_CALC_VIEW_MODE = "calc_view_mode_v22"
    private const val KEY_SECTION_ORDER = "section_order_v22"
    private const val KEY_DISABLED_SECTIONS = "disabled_sections_v22"
    private const val KEY_HAS_ACCEPTED_LEGAL = "has_accepted_legal_v22"
    private const val KEY_LAST_SEEN_WHATS_NEW = "last_seen_whats_new_version"
    private const val KEY_AIR_SCREENS_MIGRATED = "air_screens_migrated_v22"

    var themeMode by mutableStateOf(ThemeMode.SYSTEM)
        private set

    var dynamicColor by mutableStateOf(true)
        private set

    var accentColor by mutableStateOf(AccentColor.SKY)
        private set

    var interfaceFontSize by mutableStateOf(FontSizePreset.STANDARD)
        private set

    var cardFontSize by mutableStateOf(FontSizePreset.STANDARD)
        private set

    var appFontFamily by mutableStateOf(AppFontFamily.TIMES_NEW_ROMAN)
        private set

    var animationMode by mutableStateOf(AnimationMode.LIGHT)
        private set

    var compactCards by mutableStateOf(false)
        private set

    var smartBackNavigation by mutableStateOf(true)
        private set

    var showMilestoneRemainingDays by mutableStateOf(true)
        private set

    var enable1657Comparison by mutableStateOf(true)
        private set

    var drugListSortMode by mutableStateOf(DrugListSortMode.ALPHABETICAL)
        private set

    var startTabIndex by mutableIntStateOf(0)
        private set

    val enabledTabs = mutableStateListOf(0, 1, 2, 3, 4)

    val favoriteKeys = mutableStateListOf<String>()

    var defaultVnSubMode by mutableStateOf(VnTabSubMode.ORDER_1657)
        private set

    var defaultObsSubMode by mutableStateOf(ObsTabSubMode.ORDER_1201)
        private set

    var defaultAbxSubMode by mutableStateOf(AbxSubMode.NOSOLOGIES)
        private set

    var defaultVteSubMode by mutableStateOf(VteSubMode.SCALES)
        private set

    val vteScaleHistory = mutableStateMapOf<VteScaleType, List<VteScaleHistoryRecord>>()

    val polyclinicPreset = listOf(
        AppSection.VN_CALC,
        AppSection.ORDER_1657,
        AppSection.ORDER_1201,
        AppSection.ONCO_389
    )

    val hospitalPreset = listOf(
        AppSection.VN_CALC,
        AppSection.ANTIBIOTICS,
        AppSection.DOSE_CALC,
        AppSection.VTE_ANTICOAG
    )

    val defaultPinnedSections = polyclinicPreset

    val pinnedSections = mutableStateListOf(
        AppSection.VN_CALC,
        AppSection.ORDER_1657,
        AppSection.ORDER_1201,
        AppSection.ONCO_389
    )

    val sectionOrder = mutableStateListOf<AppSection>().apply { addAll(AppSection.entries) }
    val disabledSections = mutableStateListOf<AppSection>()

    var calcViewMode by mutableStateOf(CalcViewMode.LIST)
        private set

    var hasAcceptedLegalDisclaimer by mutableStateOf(false)
        private set

    var lastSeenWhatsNewVersion by mutableStateOf("")
        private set

    var startSection by mutableStateOf(AppSection.VN_CALC)
        private set

    var hasChosenWorkProfile by mutableStateOf(false)
        private set

    var pcBridgeCode by mutableStateOf("")
        private set

    var pcBridgeAutoCopy by mutableStateOf(false)
        private set

    var showOcrScannerFab by mutableStateOf(true)
        private set

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedTheme = prefs.getString(KEY_THEME, ThemeMode.SYSTEM.name)
        themeMode = runCatching { ThemeMode.valueOf(savedTheme ?: "") }.getOrDefault(ThemeMode.SYSTEM)
        dynamicColor = prefs.getBoolean(KEY_DYNAMIC, true)
        val savedAccent = prefs.getString(KEY_ACCENT_COLOR, AccentColor.SKY.name)
        accentColor = when (savedAccent) {
            "BLUE" -> AccentColor.SKY
            "BURGUNDY" -> AccentColor.ROSE
            "PLUM" -> AccentColor.LAVENDER
            else -> runCatching { AccentColor.valueOf(savedAccent ?: "") }.getOrDefault(AccentColor.SKY)
        }

        val savedInterfaceFont = prefs.getString(KEY_INTERFACE_FONT_PRESET, FontSizePreset.STANDARD.name)
        interfaceFontSize = runCatching { FontSizePreset.valueOf(savedInterfaceFont ?: "") }.getOrDefault(FontSizePreset.STANDARD)

        val savedCardFont = prefs.getString(KEY_CARD_FONT_PRESET, FontSizePreset.STANDARD.name)
        cardFontSize = runCatching { FontSizePreset.valueOf(savedCardFont ?: "") }.getOrDefault(FontSizePreset.STANDARD)

        val savedFontFamily = prefs.getString(KEY_APP_FONT_FAMILY, AppFontFamily.TIMES_NEW_ROMAN.name)
        appFontFamily = when (savedFontFamily) {
            "MONOSPACE" -> AppFontFamily.CONDENSED
            else -> runCatching { AppFontFamily.valueOf(savedFontFamily ?: "") }.getOrDefault(AppFontFamily.TIMES_NEW_ROMAN)
        }

        val savedAnim = prefs.getString(KEY_ANIM, AnimationMode.LIGHT.name)
        animationMode = runCatching { AnimationMode.valueOf(savedAnim ?: "") }.getOrDefault(AnimationMode.LIGHT)
        compactCards = prefs.getBoolean(KEY_COMPACT, false)
        smartBackNavigation = prefs.getBoolean(KEY_SMART_BACK, true)
        showMilestoneRemainingDays = prefs.getBoolean(KEY_MILESTONE_REMAINING, true)
        enable1657Comparison = prefs.getBoolean(KEY_ENABLE_1657_COMPARISON, true)

        val savedDrugSort = prefs.getString(KEY_DRUG_LIST_SORT_MODE, DrugListSortMode.ALPHABETICAL.name)
        drugListSortMode = runCatching { DrugListSortMode.valueOf(savedDrugSort ?: "") }.getOrDefault(DrugListSortMode.ALPHABETICAL)

        val savedTabs = prefs.getStringSet(KEY_ENABLED_TABS, null)
            ?.mapNotNull { it.toIntOrNull() }
            ?.filter { it in 0..4 }
            ?.distinct()
            ?.sorted()
            ?.toMutableList()
        enabledTabs.clear()
        if (savedTabs.isNullOrEmpty()) {
            enabledTabs.addAll(listOf(0, 1, 2, 3, 4))
        } else {
            if (!prefs.getBoolean(KEY_VTE_TAB_MIGRATED, false) && 4 !in savedTabs) {
                savedTabs.add(4)
                prefs.edit()
                    .putStringSet(KEY_ENABLED_TABS, savedTabs.map { it.toString() }.toSet())
                    .putBoolean(KEY_VTE_TAB_MIGRATED, true)
                    .apply()
            }
            enabledTabs.addAll(savedTabs.sorted())
        }

        val savedStart = prefs.getInt(KEY_START_TAB_INDEX, 0).coerceIn(0, 4)
        startTabIndex = if (enabledTabs.contains(savedStart)) savedStart else enabledTabs.first()

        favoriteKeys.clear()
        val savedFavs = prefs.getStringSet(KEY_FAVORITES, emptySet()).orEmpty()
        favoriteKeys.addAll(savedFavs.sorted())

        val savedVnSub = prefs.getString(KEY_DEFAULT_VN_SUBMODE, VnTabSubMode.ORDER_1657.name)
        defaultVnSubMode = runCatching { VnTabSubMode.valueOf(savedVnSub ?: "") }.getOrDefault(VnTabSubMode.ORDER_1657)

        val savedObsSub = prefs.getString(KEY_DEFAULT_OBS_SUBMODE, ObsTabSubMode.ORDER_1201.name)
        defaultObsSubMode = runCatching { ObsTabSubMode.valueOf(savedObsSub ?: "") }.getOrDefault(ObsTabSubMode.ORDER_1201)

        val savedAbxSub = prefs.getString(KEY_DEFAULT_ABX_SUBMODE, AbxSubMode.NOSOLOGIES.name)
        defaultAbxSubMode = runCatching { AbxSubMode.valueOf(savedAbxSub ?: "") }.getOrDefault(AbxSubMode.NOSOLOGIES)

        val savedVteSub = prefs.getString(KEY_DEFAULT_VTE_SUBMODE, VteSubMode.SCALES.name)
        defaultVteSubMode = runCatching { VteSubMode.valueOf(savedVteSub ?: "") }.getOrDefault(VteSubMode.SCALES)

        vteScaleHistory.clear()
        VteScaleType.entries.forEach { scale ->
            val raw = prefs.getString("$KEY_VTE_SCALE_HISTORY_PREFIX${scale.name}", null)
            vteScaleHistory[scale] = parseScaleHistory(raw)
        }

        val savedPinnedRaw = prefs.getString(KEY_PINNED_SECTIONS, null)
        val parsedPinned = savedPinnedRaw
            ?.split(',')
            ?.mapNotNull { name -> runCatching { AppSection.valueOf(name.trim()) }.getOrNull() }
            ?.distinct()
            ?.take(4)
            .orEmpty()
        pinnedSections.clear()
        if (parsedPinned.isEmpty()) {
            pinnedSections.addAll(defaultPinnedSections)
        } else {
            pinnedSections.addAll(parsedPinned)
        }

        val savedStartSec = prefs.getString(KEY_START_SECTION, AppSection.VN_CALC.name)
        startSection = runCatching { AppSection.valueOf(savedStartSec ?: "") }.getOrDefault(AppSection.VN_CALC)

        hasChosenWorkProfile = prefs.getBoolean(KEY_HAS_CHOSEN_WORK_PROFILE, false)
        hasAcceptedLegalDisclaimer = prefs.getBoolean(KEY_HAS_ACCEPTED_LEGAL, false)
        lastSeenWhatsNewVersion = prefs.getString(KEY_LAST_SEEN_WHATS_NEW, "") ?: ""
        val savedCalcMode = prefs.getString(KEY_CALC_VIEW_MODE, CalcViewMode.LIST.name)
        calcViewMode = runCatching { CalcViewMode.valueOf(savedCalcMode ?: "") }.getOrDefault(CalcViewMode.LIST)

        val savedOrderRaw = prefs.getString(KEY_SECTION_ORDER, null)
        val parsedOrder = savedOrderRaw
            ?.split(',')
            ?.mapNotNull { name -> runCatching { AppSection.valueOf(name.trim()) }.getOrNull() }
            ?.distinct()
            .orEmpty()
        sectionOrder.clear()
        sectionOrder.addAll(parsedOrder)
        AppSection.entries.forEach { if (it !in sectionOrder) sectionOrder.add(it) }

        val savedDisabledRaw = prefs.getString(KEY_DISABLED_SECTIONS, null)
        disabledSections.clear()
        savedDisabledRaw
            ?.split(',')
            ?.mapNotNull { name -> runCatching { AppSection.valueOf(name.trim()) }.getOrNull() }
            ?.distinct()
            ?.forEach { disabledSections.add(it) }

        if (!prefs.getBoolean(KEY_AIR_SCREENS_MIGRATED, false)) {
            val isHospitalProfile = pinnedSections.any { it == AppSection.ANTIBIOTICS || it == AppSection.DOSE_CALC || it == AppSection.VTE_ANTICOAG }
            if (!isHospitalProfile) {
                listOf(AppSection.ANESTHESIOLOGY, AppSection.ICU_RESUSCITATION).forEach {
                    if (it !in disabledSections) disabledSections.add(it)
                }
            } else {
                disabledSections.remove(AppSection.ANESTHESIOLOGY)
                disabledSections.remove(AppSection.ICU_RESUSCITATION)
            }
            prefs.edit()
                .putString(KEY_DISABLED_SECTIONS, disabledSections.joinToString(",") { it.name })
                .putBoolean(KEY_AIR_SCREENS_MIGRATED, true)
                .apply()
        }

        pcBridgeCode = prefs.getString(KEY_PC_BRIDGE_CODE, "") ?: ""
        pcBridgeAutoCopy = prefs.getBoolean(KEY_PC_BRIDGE_AUTO_COPY, false)
        showOcrScannerFab = prefs.getBoolean(KEY_SHOW_OCR_FAB, true)
    }

    fun updateInterfaceFontSize(context: Context, preset: FontSizePreset) {
        interfaceFontSize = preset
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_INTERFACE_FONT_PRESET, preset.name)
            .apply()
    }

    fun updateCardFontSize(context: Context, preset: FontSizePreset) {
        cardFontSize = preset
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CARD_FONT_PRESET, preset.name)
            .apply()
    }

    fun updateAppFontFamily(context: Context, family: AppFontFamily) {
        appFontFamily = family
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_APP_FONT_FAMILY, family.name)
            .apply()
    }

    fun updateThemeMode(context: Context, mode: ThemeMode) {
        themeMode = mode
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putString(KEY_THEME, mode.name).apply()
    }

    fun updateDynamicColor(context: Context, enabled: Boolean) {
        dynamicColor = enabled
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_DYNAMIC, enabled).apply()
    }

    fun updateAccentColor(context: Context, accent: AccentColor) {
        accentColor = accent
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putString(KEY_ACCENT_COLOR, accent.name).apply()
        if (dynamicColor) {
            updateDynamicColor(context, false)
        }
    }

    fun updateAnimationMode(context: Context, mode: AnimationMode) {
        animationMode = mode
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putString(KEY_ANIM, mode.name).apply()
    }

    fun updateCompactCards(context: Context, compact: Boolean) {
        compactCards = compact
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_COMPACT, compact).apply()
    }

    fun updateSmartBackNavigation(context: Context, enabled: Boolean) {
        smartBackNavigation = enabled
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_SMART_BACK, enabled).apply()
    }

    fun updateShowMilestoneRemainingDays(context: Context, enabled: Boolean) {
        showMilestoneRemainingDays = enabled
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_MILESTONE_REMAINING, enabled).apply()
    }

    fun updateEnable1657Comparison(context: Context, enabled: Boolean) {
        enable1657Comparison = enabled
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_ENABLE_1657_COMPARISON, enabled).apply()
    }

    fun updateDrugListSortMode(context: Context, mode: DrugListSortMode) {
        drugListSortMode = mode
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DRUG_LIST_SORT_MODE, mode.name)
            .apply()
    }

    fun updatePcBridgeCode(context: Context, rawCode: String) {
        val clean = PcBridgeClient.normalizeCode(rawCode)
        pcBridgeCode = clean
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PC_BRIDGE_CODE, clean)
            .apply()
    }

    fun updatePcBridgeAutoCopy(context: Context, enabled: Boolean) {
        pcBridgeAutoCopy = enabled
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_PC_BRIDGE_AUTO_COPY, enabled)
            .apply()
    }

    fun updateShowOcrScannerFab(context: Context, enabled: Boolean) {
        showOcrScannerFab = enabled
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SHOW_OCR_FAB, enabled)
            .apply()
    }

    fun updateStartTabIndex(context: Context, index: Int) {
        if (!enabledTabs.contains(index)) return
        startTabIndex = index.coerceIn(0, 4)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putInt(KEY_START_TAB_INDEX, startTabIndex).apply()
    }

    fun isTabEnabled(index: Int): Boolean = enabledTabs.contains(index)

    fun setTabEnabled(context: Context, index: Int, enabled: Boolean) {
        if (index !in 0..4) return
        if (!enabled && enabledTabs.size <= 1 && enabledTabs.contains(index)) return
        val updated = enabledTabs.toMutableSet()
        if (enabled) updated.add(index) else updated.remove(index)
        val sorted = updated.sorted()
        enabledTabs.clear()
        enabledTabs.addAll(sorted)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_ENABLED_TABS, sorted.map { it.toString() }.toSet())
            .apply()
        if (!enabledTabs.contains(startTabIndex)) {
            updateStartTabIndex(context, enabledTabs.first())
        }
    }

    fun isFavorite(key: String): Boolean = favoriteKeys.contains(key)

    fun toggleFavorite(context: Context, key: String) {
        if (favoriteKeys.contains(key)) {
            favoriteKeys.remove(key)
        } else {
            favoriteKeys.add(key)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_FAVORITES, favoriteKeys.toSet())
            .apply()
    }

    fun updateDefaultVnSubMode(context: Context, mode: VnTabSubMode) {
        defaultVnSubMode = mode
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DEFAULT_VN_SUBMODE, mode.name)
            .apply()
    }

    fun updateDefaultObsSubMode(context: Context, mode: ObsTabSubMode) {
        defaultObsSubMode = mode
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DEFAULT_OBS_SUBMODE, mode.name)
            .apply()
    }

    fun updateDefaultAbxSubMode(context: Context, mode: AbxSubMode) {
        defaultAbxSubMode = mode
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DEFAULT_ABX_SUBMODE, mode.name)
            .apply()
    }

    fun updateDefaultVteSubMode(context: Context, mode: VteSubMode) {
        defaultVteSubMode = mode
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DEFAULT_VTE_SUBMODE, mode.name)
            .apply()
    }

    fun getVteScaleHistory(scale: VteScaleType): List<VteScaleHistoryRecord> =
        vteScaleHistory[scale].orEmpty()

    fun saveVteScaleHistory(
        context: Context,
        scale: VteScaleType,
        scoreText: String,
        riskTitle: String,
        selectedIds: List<String>
    ) {
        val sortedIds = selectedIds.distinct().sorted()
        val newRecord = VteScaleHistoryRecord(
            timestampMs = System.currentTimeMillis(),
            scoreText = scoreText,
            riskTitle = riskTitle,
            selectedIds = sortedIds
        )
        val existing = vteScaleHistory[scale].orEmpty()
        val deduped = existing.filterNot { it.selectedIds.sorted() == sortedIds }
        val updated = (listOf(newRecord) + deduped).take(3)
        vteScaleHistory[scale] = updated
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("$KEY_VTE_SCALE_HISTORY_PREFIX${scale.name}", serializeScaleHistory(updated))
            .apply()
    }

    private fun serializeScaleHistory(records: List<VteScaleHistoryRecord>): String {
        val arr = JSONArray()
        records.forEach { rec ->
            val obj = JSONObject()
            obj.put("ts", rec.timestampMs)
            obj.put("score", rec.scoreText)
            obj.put("risk", rec.riskTitle)
            val idsArr = JSONArray()
            rec.selectedIds.forEach { idsArr.put(it) }
            obj.put("ids", idsArr)
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun parseScaleHistory(raw: String?): List<VteScaleHistoryRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                val idsArr = obj.optJSONArray("ids") ?: JSONArray()
                val ids = List(idsArr.length()) { j -> idsArr.optString(j, "") }.filter { it.isNotBlank() }
                VteScaleHistoryRecord(
                    timestampMs = obj.optLong("ts", 0L),
                    scoreText = obj.optString("score", "0"),
                    riskTitle = obj.optString("risk", ""),
                    selectedIds = ids
                )
            }.take(3)
        }.getOrDefault(emptyList())
    }

    fun selectWorkProfile(context: Context, isHospital: Boolean) {
        val preset = if (isHospital) hospitalPreset else polyclinicPreset
        applyPinnedSections(context, preset)
        val airScreens = listOf(AppSection.ANESTHESIOLOGY, AppSection.ICU_RESUSCITATION)
        if (isHospital) {
            disabledSections.removeAll(airScreens)
        } else {
            airScreens.forEach { if (it !in disabledSections) disabledSections.add(it) }
        }
        hasChosenWorkProfile = true
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_HAS_CHOSEN_WORK_PROFILE, true)
            .putString(KEY_DISABLED_SECTIONS, disabledSections.joinToString(",") { it.name })
            .putBoolean(KEY_AIR_SCREENS_MIGRATED, true)
            .apply()
    }

    fun acceptLegalDisclaimer(context: Context) {
        hasAcceptedLegalDisclaimer = true
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_HAS_ACCEPTED_LEGAL, true)
            .apply()
    }

    fun markWhatsNewSeen(context: Context, version: String) {
        lastSeenWhatsNewVersion = version
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_SEEN_WHATS_NEW, version)
            .apply()
    }

    fun updateCalcViewMode(context: Context, mode: CalcViewMode) {
        calcViewMode = mode
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CALC_VIEW_MODE, mode.name)
            .apply()
    }

    fun updateSectionOrder(context: Context, order: List<AppSection>) {
        val clean = (order + AppSection.entries).distinct()
        sectionOrder.clear()
        sectionOrder.addAll(clean)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SECTION_ORDER, clean.joinToString(",") { it.name })
            .apply()
    }

    fun isSectionEnabled(section: AppSection): Boolean = section !in disabledSections

    fun setSectionEnabled(context: Context, section: AppSection, enabled: Boolean): Boolean {
        if (!enabled) {
            val enabledCount = AppSection.entries.count { it !in disabledSections }
            if (enabledCount <= 1) return false
            if (section !in disabledSections) disabledSections.add(section)
            if (section in pinnedSections && pinnedSections.size > 1) {
                pinnedSections.remove(section)
                applyPinnedSections(context, pinnedSections.toList())
            }
            if (startSection == section) {
                val fallback = pinnedSections.firstOrNull { it != section }
                    ?: AppSection.entries.firstOrNull { it !in disabledSections }
                    ?: AppSection.VN_CALC
                updateStartSection(context, fallback)
            }
        } else {
            disabledSections.remove(section)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DISABLED_SECTIONS, disabledSections.joinToString(",") { it.name })
            .apply()
        return true
    }

    fun updateStartSection(context: Context, section: AppSection) {
        startSection = section
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_START_SECTION, section.name)
            .apply()
    }

    fun applyPinnedSections(context: Context, sections: List<AppSection>) {
        val clean = sections.distinct().take(4)
        if (clean.isEmpty()) return
        pinnedSections.clear()
        pinnedSections.addAll(clean)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PINNED_SECTIONS, clean.joinToString(",") { it.name })
            .apply()
    }

    fun togglePinnedSection(context: Context, section: AppSection): Boolean {
        val current = pinnedSections.toMutableList()
        return if (section in current) {
            if (current.size <= 1) false
            else {
                current.remove(section)
                applyPinnedSections(context, current)
                true
            }
        } else {
            if (current.size >= 4) false
            else {
                current.add(section)
                applyPinnedSections(context, current)
                true
            }
        }
    }

    fun resetToDefaults(context: Context) {
        updateThemeMode(context, ThemeMode.SYSTEM)
        updateAccentColor(context, AccentColor.SKY)
        updateInterfaceFontSize(context, FontSizePreset.STANDARD)
        updateCardFontSize(context, FontSizePreset.STANDARD)
        updateDynamicColor(context, true)
        updateAnimationMode(context, AnimationMode.LIGHT)
        updateCompactCards(context, false)
        updateSmartBackNavigation(context, true)
        updateShowMilestoneRemainingDays(context, true)
        updateEnable1657Comparison(context, true)
        updateDrugListSortMode(context, DrugListSortMode.ALPHABETICAL)
        updateDefaultVnSubMode(context, VnTabSubMode.ORDER_1657)
        updateDefaultObsSubMode(context, ObsTabSubMode.ORDER_1201)
        updateDefaultAbxSubMode(context, AbxSubMode.NOSOLOGIES)
        updateDefaultVteSubMode(context, VteSubMode.SCALES)
        applyPinnedSections(context, defaultPinnedSections)
        updateStartSection(context, AppSection.VN_CALC)
        enabledTabs.clear()
        enabledTabs.addAll(listOf(0, 1, 2, 3, 4))
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_ENABLED_TABS, setOf("0", "1", "2", "3", "4"))
            .putBoolean(KEY_VTE_TAB_MIGRATED, true)
            .apply()
        updateStartTabIndex(context, 0)
    }
}
