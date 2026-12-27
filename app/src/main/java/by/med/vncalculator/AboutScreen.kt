package by.med.vncalculator

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private data class AppChangelogEntry(
    val version: String,
    val subtitle: String,
    val changes: List<String>
)

private data class FaqItem(
    val question: String,
    val answer: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutAndAuthorPage(
    appVersionName: String,
    channelUrl: String,
    count1657: Int,
    count1201: Int,
    onBack: () -> Unit,
    onOpenWhatsNew: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    var showAppFeatures by remember { mutableStateOf(false) }
    var showFaq by remember { mutableStateOf(false) }
    var showChangelog by remember { mutableStateOf(false) }
    var expandedFaqIndex by remember { mutableStateOf<Int?>(0) }
    var expandedChangelogVersion by remember { mutableStateOf<String?>(null) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateResult by remember { mutableStateOf<UpdateCheckResult?>(null) }
    val animMode = AppSettings.animationMode
    val dbVersionLabel = if (VnCalculatorEngine.dispensaryVersion.isNotBlank()) "v${VnCalculatorEngine.dispensaryVersion}" else "актуальная"
    val abxVersionLabel = VnCalculatorEngine.antibioticsDb?.version?.takeIf { it.isNotBlank() }?.let { "v$it" } ?: "v6.0"

    val triggerUpdateCheck: () -> Unit = {
        if (!isCheckingUpdate) {
            isCheckingUpdate = true
            scope.launch {
                updateResult = AppUpdater.checkForUpdates(
                    currentVersion = appVersionName,
                    telegramUrl = channelUrl
                )
                isCheckingUpdate = false
            }
        }
    }

    val appFeatures = remember {
        listOf(
            "Офлайн OCR-сканер (PaddleOCR v5): распознавание бланков КЩС, ОАК, биохимии и выписок на русском и английском 100% офлайн, многостраничная очередь («+ Стр.» из камеры или галереи), авто-поворот 90°/180°/270°, авто-обезличивание ПДн (ФИО, ДР, телефоны, адреса, № карты), вкладка «Выжимка» без анализов и отправка выделенного фрагмента на ПК.",
            "110 медицинских калькуляторов и шкал: режимы «Список» и «Карточки», новый «Инфузомат» (поиск A–Z, концентрации в %, автоподстановка доз), баланс жидкости с диурезом, 39-факторный Caprini, полный SAPS II, APACHE II, SOFA, объединённый Карновский/ECOG и общая оперативная память показателей (без сохранения на диск).",
            "Анестезиология и ОРИТ (Реанимация): «Единый предоперационный осмотр» (взрослые, дети, ожирение), «Быстрый ввод параметров» в ОРИТ, копирование всей сводки в 1 тап, ургентные алгоритмы и расчёты местных анестетиков.",
            "Антибиотики и СКФ: упрощённый подбор схемы АБТ (11 клинических областей, учёт веса и детских доз, 6 факторов риска, учёт посевов/ПЦР, 1-я линия + альтернативы, тумблер резервных схем, встроенный расчёт СКФ), периоперационная профилактика и калькулятор СКФ/ОПП.",
            "Онкология, Антикоагулянты и мост, Избранное: «Диагностический минимум» на первой вкладке Онкологии и 7 профильных шкал; 11 шкал ВТЭО/кровотечений и расчёт доз НМГ/ПОАК в Антикоагулянтах; единый раздел «Избранное» со всех экранов.",
            "Калькулятор ВН/ВКК, Сроки ВН, Памятка ВН и Наблюдение: несколько периодов ВН, контроль рубежей ВКК/МРЭК, сверка ориентировочных сроков и динамическое наблюдение взрослых и детей.",
            "Клинические протоколы МЗ РБ и «Мост на ПК»: полные тексты протоколов с быстрой прокруткой, схемами приложений и умным поиском; передача текста на компьютер через «Мост на ПК».",
            "Гибкая настройка: drag-and-drop порядок экранов, отключение ненужных разделов, профили «Поликлиника» и «Стационар», свайп-вкладки, темы, акценты и шрифты. Полностью работает офлайн."
        )
    }

    val faqItems = remember {
        listOf(
            FaqItem(
                question = "Как устроена навигация по разделам, профили работы и перетаскивание?",
                answer = "В приложении собраны 13 модулей: «Калькулятор ВН», «Сроки ВН», «Памятка по ВН и ВКК», «Наблюдение», «Избранное», «Онкология», «Антибиотики», «Калькулятор СКФ и доз», «Калькуляторы и шкалы», «Антикоагулянты и мост», «Клинические протоколы», «Анестезиология» и «Реанимация (ОРИТ)».\n\n" +
                        "• В нижней панели закреплены до 4 главных разделов. Потяните нижнюю панель вверх (или нажмите на полоску-ручку) — вслед за ней плавно откроется сетка всех разделов.\n" +
                        "• В раскрытой панели короткое нажатие открывает раздел, удержание и перетаскивание переносит раздел в любой из 4 слотов нижней панели (или меняет их порядок), а кнопка «i» на карточке показывает подробную справку и нормативную базу раздела.\n" +
                        "• Панель настроек открывается только по кнопке (случайный свайп от края отключён). В настройках доступны два готовых профиля («Поликлиника» и «Стационар»), drag-and-drop порядок, отключение экранов и умная кнопка «Назад»."
            ),
            FaqItem(
                question = "Как работает офлайн OCR-сканер и «Мост на ПК»?",
                answer = "Сканер работает на 100% офлайн (PaddleOCR v5) и доступен через плавающую кнопку камеры на клинических экранах и кнопку камеры в шапке настроек.\n\n" +
                        "• Многостраничный скан: кнопка «+ Стр.» (выбор «Камера» или «Галерея») собирает очередь страниц, после чего все они распознаются за раз с индикацией прогресса.\n" +
                        "• Авто-поворот и обработка: EXIF-ориентация для фото из галереи и автоматическая правка поворота 90°/180°/270° по уверенности модели.\n" +
                        "• Безопасность и выжимка: тумблер «Авто-обезличивание» (вкл. по умолчанию) маскирует ФИО, инициалы, ДР, телефоны, адреса и номера карт; вкладка «Выжимка» выделяет сроки госпитализации, диагноз, вмешательства и терапию без анализов.\n" +
                        "• Выделение без клавиатуры: во вкладках «Выжимка» и «Текст» по умолчанию включён режим выделения пальцем (правка — кнопкой «Править»). Кнопки «Копировать» и «На ПК» отправляют выделенный фрагмент или весь текст. Снимки и показатели не сохраняются на диск."
            ),
            FaqItem(
                question = "Как работает «Калькулятор ВН», несколько периодов, перехлёсты и контроль ВКК/МРЭК?",
                answer = "В калькуляторе доступны режимы «2 даты» (с переключателями включения дня начала и окончания) и «+ дни» (расчёт даты окончания от выбранного количества дней). При включении переключателя «Несколько периодов» появляется кнопка «В случай» и карточка «Сводка по случаю ВН».\n\n" +
                        "• Непрерывно: суммирует уникальные дни текущего непрерывного случая ВН без двойного учёта при пересечении дат. Между соседними периодами отображается отметка: «Непрерывно», «Перерыв: N дн.» (разрывает непрерывную цепочку) или «Перехлёст: N дн.» (пересекающиеся интервалы объединяются автоматически).\n" +
                        "• За 12 месяцев: показывает суммарную длительность всех уникальных дней добавленных периодов.\n" +
                        "• Контрольные даты ВКК и МРЭК: автоматически рассчитываются от начала текущего непрерывного случая (10, 30, 60, 90, 105, 120, 150 дней) с подсветкой пройденных рубежей и остатком дней (включается/отключается в настройках)."
            ),
            FaqItem(
                question = "Как пользоваться «Сроками ВН (№ 1657)» и «Памяткой по ВН и ВКК»?",
                answer = "• Сроки ВН (Приказ МЗ РБ № 1657): быстрый поиск по МКБ-10, диагнозам и операциям, избранное. Нажмите на плашку с ориентировочным сроком — откроется «Калькулятор ВН» с карточкой сверки фактической длительности с нормой по № 1657 (укладывается ли срок, сколько дней осталось до максимума или на сколько он превышен).\n\n" +
                        "• Памятка по ВН и ВКК (Постановления № 1/1 и № 104): 7 структурированных разделов (сроки единоличного продления, подпись заведующего отделением, пороги ВКК и МРЭК, выдача за прошедшее время, уход за ребёнком и взрослым, нарушение режима и неявка на приём по п. 6 Пост. № 1/1, справка вместо ЛН, исправления и дубликат) с быстрым поиском и цветовым выделением сроков и формулировок."
            ),
            FaqItem(
                question = "Какие графы есть в «Динамическом наблюдении (№ 1201)»?",
                answer = "Раздел объединяет требования Приказа МЗ РБ № 1201 (Приложения 1 и 2) и дополнения из клинических протоколов (база v15.0). В карточке записи представлены:\n\n" +
                        "• Код МКБ-10, класс и группа населения («Взрослые», «Дети <18», «Взрослые и Дети»).\n" +
                        "• Номер приказа и пункт: отображаются отдельной плашкой прямо в карточке (например, «Приказ МЗ РБ № 1201 • Прил. 1, п. 14» или ссылка на клинический протокол); в копируемый текст карточки ссылка не включается.\n" +
                        "• Наблюдение и сроки учёта: какой специалист наблюдает пациента, кратность осмотров и сроки диспансерного учёта.\n" +
                        "• Перечень обязательных обследований и дополнения из клинических протоколов по показаниям.\n" +
                        "• Действия в раскрытой карточке: «Скопировать» и переход к «Срокам ВН № 1657» (если связь указана)."
            ),
            FaqItem(
                question = "Как устроен раздел «Онкология»?",
                answer = "Онкология (Приказ № 389, Постановления 2026 г. № 32, № 33, № 35, № 36, № 39, № 60, Приказы № 572 и № 1018): 3 вкладки — «Диагностический минимум» (26 отдельных органов и локализаций с фильтром, поиском по МКБ-10 и копированием), «Скрининг» (диспансеризация, 4 программы: МЖ/BI-RADS, ПЖ/ПСА, ШМ/ПАП-ВПЧ, голова и шея, 9 «красных флагов» Формы 1-А) и «Калькуляторы» (7 профильных шкал, включая АЧН с допуском к ХМТ и объединённую шкалу Карновского/ECOG)."
            ),
            FaqItem(
                question = "Какие подразделы есть в «Антибиотиках (№ 522)» и как работает «Калькулятор СКФ и доз»?",
                answer = "В разделе «Антибиотики» доступны три подраздела:\n" +
                        "1. Нозологии: стартовая эмпирическая и противогрибковая терапия, альтернативы (включая аллергию на бета-лактамы), ступенчатый переход, фильтры по возрасту, «Избранное» и копирование назначения в один тап.\n" +
                        "2. Профилактика: периоперационная антибиотикопрофилактика по разделам хирургии (включая ситуации, когда профилактика не показана) и сворачиваемый детский расчёт по весу и возрасту.\n" +
                        "3. Правила: сводные памятки по профилактике, функции почек (ХБП, ОПП, альбуминурия А1–А3) и печени, прокальцитонину, критериям EUCAST, правилам забора посевов, ошибкам, детерминантам резистентности и препаратам резерва.\n\n" +
                        "Отдельный раздел «Калькулятор СКФ и доз» рассчитывает рСКФ по CKD-EPI 2021 (с выводом деиндексированной рСКФ при вводе роста и веса) и оценивает ОПП по формуле Джеллиффа, автоматически корректируя дозировки для взрослых и рассчитывая педиатрические дозы. Параметры пациента и рСКФ синхронизируются с разделом «Антикоагулянты и мост»."
            ),
            FaqItem(
                question = "Как работают «Шкалы ВТЭО и риски» и «Антикоагулянты и мост»?",
                answer = "• Шкалы ВТЭО и риски: полная шкала Caprini (все 39 факторов риска), Wells для ТГВ (Приложение 3 Постановления № 17), Wells для ТЭЛА и HAS-BLED (с памяткой по абсолютным и относительным противопоказаниям к антикоагулянтам). По каждой шкале можно сохранить до 3 последних расчётов и мгновенно их восстановить.\n\n" +
                        "• Антикоагулянты и мост (Постановления № 17, № 55, № 57): вкладка «Дозы НМГ / ПОАК» подбирает профилактические и лечебные дозы (эноксапарин, далтепарин, надропарин, фондапаринукс, НФГ, ривароксабан, апиксабан, дабигатран, варфарин) с учётом веса, возраста и рСКФ (CKD-EPI 2021). Вкладка «Отмена и мост» содержит сроки периоперационной отмены и возобновления антикоагулянтов/антиагрегантов, правила мост-терапии, нейроаксиальной анестезии и прямой переход к шкале HAS-BLED."
            ),
            FaqItem(
                question = "Как работают офлайн-режим и обновления приложения?",
                answer = "Все медицинские справочники, приказы МЗ РБ и калькуляторы встроены прямо в приложение и работают на 100% без интернета.\n\n" +
                        "При наличии подключения «Калькумед» проверяет наличие новых версий (также доступна кнопка проверки обновлений на этом экране). При выходе критически важных изменений приказов МЗ РБ или расчётных формул отображается экран обязательного обновления со ссылкой на скачивание актуальной версии."
            )
        )
    }

    val changelogEntries = remember(abxVersionLabel, dbVersionLabel) {
        listOf(
            AppChangelogEntry(
                version = "2.2",
                subtitle = "Текущая версия • Офлайн OCR-сканер, 110 калькуляторов, Анестезиология и ОРИТ",
                changes = listOf(
                    "Офлайн OCR-сканер (PaddleOCR v5): распознавание бланков КЩС, ОАК, биохимии и выписок (русский + английский), многостраничная очередь («+ Стр.» из камеры/галереи), авто-поворот 90°/180°/270°, авто-обезличивание ПДн, вкладка «Выжимка» без анализов и отправка выделенного фрагмента на ПК.",
                    "110 калькуляторов и шкал: режимы «Список/Карточки», новый «Инфузомат» (поиск A–Z, концентрации в %, автоподстановка доз), баланс жидкости с диурезом, 39-факторный Caprini, полный SAPS II, APACHE II, SOFA, объединённый Карновский/ECOG и общая оперативная память показателей.",
                    "Новые разделы «Анестезиология» («Единый предоперационный осмотр») и «Реанимация (ОРИТ)» («Быстрый ввод параметров») с копированием всей сводки в 1 тап, ургентными алгоритмами и расчётами местных анестетиков.",
                    "Упрощённый подбор антибиотиков (Приказ № 522): 11 клинических областей, учёт веса и детских доз, 6 факторов риска, учёт посевов/ПЦР, всегда 2 блока (1-я линия и альтернативы), тумблер резерва и встроенный расчёт СКФ. Из справки убрана лишняя панель IVOS.",
                    "Новое «Избранное», профильные вкладки калькуляторов в Онкологии и Антикоагулянтах, быстрая прокрутка протоколов, 5 восстановленных схем приложений, drag-and-drop порядок экранов, свайп-вкладки, экран «Что нового в v2.2» и чистые заголовки без номеров приказов."
                )
            ),
            AppChangelogEntry(
                version = "2.1",
                subtitle = "Клинические протоколы МЗ РБ, 64 калькулятора и новый дизайн",
                changes = listOf(
                    "Раздел «Клинические протоколы МЗ РБ»: 411 протоколов офлайн с таблицами, схемами, закладками, оглавлением, поиском слов в одном абзаце и выбором шрифта чтения (по умолчанию Times New Roman).",
                    "Раздел «Калькуляторы и шкалы»: 64 клинических калькулятора по 10 специальностям + 4 шкалы ВТЭО и рисков кровотечений в одном экране.",
                    "Обновлённый модуль «Онкология» (скрининг + раздельные диагностические минимумы по органам и локализациям) и уточнённая «Памятка ВН и ВКК» (включая порядок при госпитализации по тому же или другому заболеванию по Пост. № 1/1).",
                    "Новое оформление «Клинический инструмент»: шрифт IBM Plex Sans с табличными цифрами, сгруппированные секции без теней, приборные табло расчётов, акцентная нижняя панель и единая плавная анимация аккордеонов.",
                    "Сохранение открытого раздела при повороте экрана, обновлённый раздел «О приложении» со ссылкой на calcumed.xyz и полный текст заметок об обновлении."
                )
            ),
            AppChangelogEntry(
                version = "2.0",
                subtitle = "Новые клинические модули, вытягиваемая навигация и профили работы",
                changes = listOf(
                    "Новая навигация (10 модулей): единая вытягиваемая свайпом вверх нижняя панель с перетаскиванием (drag-and-drop) любых 4 разделов, стартовой подсказкой, кнопкой информации «i» на каждой карточке и двумя профилями работы («Поликлиника» и «Стационар») с выбором при первом запуске.",
                    "Новый модуль «Памятка по ВН и ВКК» (Постановления № 1/1 и № 104): 7 структурированных разделов с цветовым выделением сроков и формулировок (включая уточнение п. 6 Пост. № 1/1 по неявке на приём).",
                    "Новый модуль «Диспансеризация» (Постановление № 173 от 16.12.2024): автоматический подбор объёма и кратности обследований по возрасту и полу, форма 2/у-ДВ и копирование готового чек-листа.",
                    "Новый модуль «Онконастороженность»: Приказ № 389 (сроки и скрининги МЖ/ПЖ/ШМ), 9 локализаций «красных флагов» (Форма 1-А), а также клинические протоколы Постановления № 60, Постановления № 35 (2026) по молочной железе и Приказа № 1018.",
                    "Новые модули «Шкалы ВТЭО и риски» и «Антикоагулянты и мост» (Постановления № 17, № 55, № 57): полная шкала Caprini (39 факторов), Wells ТГВ/ТЭЛА, HAS-BLED с памятью на 3 последних расчёта; расчёт доз НМГ/ПОАК с синхронизацией рСКФ (CKD-EPI 2021) и периоперационная отмена со ссылкой на HAS-BLED.",
                    "Динамическое наблюдение (№ 1201): база обновлена до v15.0 (очищены лишние 3-значные коды МКБ-10 в 17 записях, 1086 кодов), на каждой карточке выводится номер приказа и пункт (без включения в копирование).",
                    "Калькулятор СКФ и ВН: убран расчёт по Кокрофт–Голту (оставлен CKD-EPI 2021 и деиндексированная рСКФ), улучшен парсер почечных и педиатрических доз, исключён двойной учёт дней ВН при перехлёсте периодов, данные сохраняются при переключении разделов.",
                    "Обновления и интерфейс: расшифрованы лишние сокращения во всём приложении, убрано сокращение «ПАП», добавлено управляемое обязательное обновление для критических изменений приказов."
                )
            ),
            AppChangelogEntry(
                version = "1.7",
                subtitle = "Обновлённый дизайн, ХБП v6.0 и сортировка препаратов",
                changes = listOf(
                    "Все экраны приложения приведены к единому современному стилю карточек, полей ввода, фильтров и строки поиска.",
                    "База антибиотиков обновлена до v6.0: уточнены правила стадирования ХБП (маркеры повреждения при рСКФ ≥ 60), добавлены категории альбуминурии А1–А3 (с суточной экскрецией), диагностические оговорки и увеличен шрифт в «Справочной информации».",
                    "Раздел переименован в «Антибиотики и СКФ», подраздел — в «Калькулятор СКФ», добавлена быстрая ссылка из блока ХБП в справку.",
                    "В настройках добавлен выбор отображения списка препаратов в калькуляторе СКФ: «По алфавиту» или «По группам».",
                    "В блоке ОПП добавлено напоминание о неизменности нагрузочной дозы и коррекции поддерживающей дозы."
                )
            ),
            AppChangelogEntry(
                version = "1.6b",
                subtitle = "Точная настройка калькулятора доз и поиска",
                changes = listOf(
                    "В блоке ХБП (CKD-EPI 2021) скорректирована ширина поля рСКФ и единица измерения (мл/мин/1.73м2), выровнены поля «Креатинин» и «рСКФ» / «рКК».",
                    "Для ОПП (Джеллифф) возвращено подробное описание стадии, поле обозначено как рКК, а описание и предупреждение при ОПП 1–3 объединены в единое красное выделение.",
                    "Исправлен поиск во вкладке «Справочная информация» с автоматическим раскрытием найденных разделов.",
                    "Детский расчёт антибиотикопрофилактики по умолчанию свёрнут для более компактного экрана."
                )
            ),
            AppChangelogEntry(
                version = "1.6",
                subtitle = "Кнопка «Поделиться», раздельные шрифты и CKD-EPI 2021",
                changes = listOf(
                    "Добавлена кнопка «Поделиться» в верхней части настроек рядом с заголовком.",
                    "В калькуляторе доз для ХБП внедрена формула CKD-EPI 2021 с выводом стадии ХБП, рСКФ (мл/мин/1.73 м2) и рКК (мл/мин) с учётом роста и веса.",
                    "Поиск по полному наименованию препарата объединён с выпадающим списком.",
                    "Разделён выбор размера шрифта для интерфейса и содержимого карточек."
                )
            ),
            AppChangelogEntry(
                version = "1.5",
                subtitle = "Цветовые акценты и удобство настроек",
                changes = listOf(
                    "Добавлены 9 спокойных цветовых акцентов для светлой и тёмной тем (Синий, Терракотовый, Изумрудный, Индиго, Бордовый, Графитовый, Янтарный, Сливовый, Оливковый).",
                    "Выбор цветов, анимаций и отображаемых экранов оформлен компактными раскрывающимися списками.",
                    "Настройки экранов вынесены в отдельный раздел «Экраны» с возможностью отключать ненужные вкладки.",
                    "В калькуляторе дата окончания по умолчанию теперь «сегодня», дата начала — на 5 дней раньше, а в режиме «+ дни» итоговая дата стала крупной.",
                    "Переработан экран «О приложении»: добавлен раскрывающийся список всех возможностей приложения и проверка обновлений."
                )
            ),
            AppChangelogEntry(
                version = "1.4",
                subtitle = "Постановление № 93 и сверка сроков",
                changes = listOf(
                    "База антибиотиков и ПАП обновлена до $abxVersionLabel: добавлены схемы по Постановлению МЗ РБ № 93 (КАИК ЦВК, инфекции АВФ/протеза, ПД-перитонит).",
                    "В калькулятор доз добавлен переключатель ХБП (CKD-EPI) / ОПП (формула Джеллиффа) с автоматическим выводом стадий ХБП С1–С5 и ОПП 1–3.",
                    "Добавлена сверка сроков ВН по № 1657 прямо в калькуляторе (переход по нажатию на срок в справочнике, отключается в настройках).",
                    "Добавлен выбор стартового экрана, раздел переименован в «Динамическое наблюдение».",
                    "Обновлена адаптивная иконка приложения и добавлен аккуратный экран загрузки (Splash Screen) для светлой и тёмной тем."
                )
            ),
            AppChangelogEntry(
                version = "1.3",
                subtitle = "Полировка интерфейса и навигации",
                changes = listOf(
                    "Добавлен экран «О приложении и автор».",
                    "Тёмная тема стала мягче для глаз (графитовая палитра вместо глубокого чёрного).",
                    "Добавлено плавное выезжающее меню подразделов «Антибиотики», фильтр «Избранное» в нозологиях и сворачиваемый детский расчёт ПАП."
                )
            ),
            AppChangelogEntry(
                version = "1.2",
                subtitle = "Антибиотики, ПАП и калькулятор доз",
                changes = listOf(
                    "Добавлена вкладка «Антибиотики и ПАП» по Приказу МЗ РБ № 522 и клиническим протоколам РБ.",
                    "Внедрены калькулятор доз для взрослых и детей, периоперационная профилактика, противогрибковая терапия и справочник детерминант резистентности.",
                    "Добавлено копирование готового назначения в буфер обмена в один тап."
                )
            ),
            AppChangelogEntry(
                version = "1.1",
                subtitle = "Наблюдение, периоды ВН и персонализация",
                changes = listOf(
                    "Добавлен справочник наблюдения по Приказу № 1201 и клиническим протоколам ($dbVersionLabel).",
                    "В калькулятор добавлен режим нескольких периодов с отметками стыков, остатком дней до рубежей ВКК и подсчётом стажа за 12 месяцев.",
                    "Появились «Избранное», настройки размера шрифта, компактный режим карточек и умная кнопка «Назад»."
                )
            ),
            AppChangelogEntry(
                version = "1.0",
                subtitle = "Первый релиз",
                changes = listOf(
                    "Калькулятор листков нетрудоспособности в режимах «2 даты» и «+ дни».",
                    "Автоматический расчёт контрольных дат ВКК (10, 30, 60, 90, 120 дней).",
                    "Офлайн-справочник ориентировочных сроков ВН по Приказу МЗ РБ № 1657."
                )
            )
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                title = {
                    Text("О приложении и автор", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(scrollState)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Автор",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Давыдов Юрий Васильевич",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Врач-хирург • Сморгонь",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Приложение создаю своими силами в свободное время.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(2.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://calcumed.xyz")))
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Web-версия КалькуМед",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "calcumed.xyz",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    textDecoration = TextDecoration.Underline
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Открыть calcumed.xyz",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Если «Калькумед» помогает в ежедневной работе, буду рад обратной связи.",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { AppUpdater.openTelegramChannel(context, channelUrl) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Страница «Калькумед» в Telegram",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = channelUrl,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textDecoration = TextDecoration.Underline,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Открыть Telegram",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            val featuresBorder = rememberIosCardBorderColor(showAppFeatures, MaterialTheme.colorScheme.primary, animMode)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = rememberClinicalRowContainerColor(showAppFeatures, MaterialTheme.colorScheme.primary, animMode),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                border = BorderStroke(1.dp, featuresBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showAppFeatures = !showAppFeatures }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Калькумед",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Icon(
                                imageVector = if (showAppFeatures) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = if (showAppFeatures) "Свернуть" else "Развернуть",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    Text(
                        "Офлайн-инструмент для врача: расчёт ВН и ВКК, 110 калькуляторов (включая Инфузомат), Анестезиология и ОРИТ, подбор антибиотиков, Онкология, Антикоагулянты, клинические протоколы МЗ РБ и офлайн OCR-сканер бланков.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Версия приложения: $appVersionName\nРазделов: ${AppSection.entries.size} • Калькуляторов и шкал: ${VnCalculatorEngine.medicalCalculatorsDb?.formulas?.size ?: 89}\nКлинические протоколы МЗ РБ: 409\nСправочник № 1657: $count1657 записей\nДинамическое наблюдение № 1201 + протоколы: $count1201 записей ($dbVersionLabel)\nАнтибиотики и ПАП (№ 522): $abxVersionLabel\nИзбранных записей: ${AppSettings.favoriteKeys.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    }

                    ExpandableSettingsBlock(visible = showAppFeatures, animMode = animMode) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Text(
                                text = "Все возможности приложения:",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            appFeatures.forEach { feature ->
                                Text(
                                    text = "• $feature",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            val faqBorder = rememberIosCardBorderColor(showFaq, MaterialTheme.colorScheme.primary, animMode)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = rememberClinicalRowContainerColor(showFaq, MaterialTheme.colorScheme.primary, animMode),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                border = BorderStroke(1.dp, faqBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showFaq = !showFaq }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "FAQ — как устроены разделы",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            imageVector = if (showFaq) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = if (showFaq) "Свернуть" else "Развернуть",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    ExpandableSettingsBlock(visible = showFaq, animMode = animMode) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            faqItems.forEachIndexed { idx, faq ->
                                val isFaqExpanded = expandedFaqIndex == idx
                                if (idx > 0) {
                                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            expandedFaqIndex = if (isFaqExpanded) null else idx
                                        }
                                        .padding(top = 8.dp, bottom = 8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = faq.question,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                                        )
                                        Icon(
                                            imageVector = if (isFaqExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                            contentDescription = if (isFaqExpanded) "Свернуть" else "Развернуть",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    ExpandableSettingsBlock(visible = isFaqExpanded, animMode = animMode) {
                                        Text(
                                            text = faq.answer,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            var showLegalCard by remember { mutableStateOf(false) }
            var showFullLegalDialog by remember { mutableStateOf(false) }
            var showPrivacyDialog by remember { mutableStateOf(false) }
            var showRegulationsCard by remember { mutableStateOf(false) }
            val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current

            if (showFullLegalDialog) {
                LegalTextDialog("Правовая информация и дисклеймер", LegalTexts.FULL_LEGAL_DISCLAIMER) { showFullLegalDialog = false }
            }
            if (showPrivacyDialog) {
                LegalTextDialog("Политика конфиденциальности", LegalTexts.PRIVACY_POLICY) { showPrivacyDialog = false }
            }

            // Правовая информация и дисклеймер (#7)
            val legalBorder = rememberIosCardBorderColor(showLegalCard, MaterialTheme.colorScheme.primary, animMode)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = rememberClinicalRowContainerColor(showLegalCard, MaterialTheme.colorScheme.primary, animMode),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                border = BorderStroke(1.dp, legalBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showLegalCard = !showLegalCard }
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Правовая информация и дисклеймер",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Icon(
                            imageVector = if (showLegalCard) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = if (showLegalCard) "Свернуть" else "Развернуть",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    ExpandableSettingsBlock(visible = showLegalCard, animMode = animMode) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(LegalTexts.SHORT_LEGAL_SUMMARY, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { showFullLegalDialog = true },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) { Text("Полный текст", fontSize = 12.sp, maxLines = 1) }
                                OutlinedButton(
                                    onClick = { showPrivacyDialog = true },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) { Text("Политика", fontSize = 12.sp, maxLines = 1) }
                            }
                            TextButton(
                                onClick = { runCatching { uriHandler.openUri(LegalTexts.PRIVACY_POLICY_URL) } },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "Политика конфиденциальности на сайте (calcumed.xyz/privacy.html) ↗",
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }
                }
            }

            // Нормативная база и ссылки (#12)
            val regBorder = rememberIosCardBorderColor(showRegulationsCard, MaterialTheme.colorScheme.primary, animMode)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = rememberClinicalRowContainerColor(showRegulationsCard, MaterialTheme.colorScheme.primary, animMode),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                border = BorderStroke(1.dp, regBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showRegulationsCard = !showRegulationsCard }
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Нормативная база и ссылки",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Icon(
                            imageVector = if (showRegulationsCard) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = if (showRegulationsCard) "Свернуть" else "Развернуть",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    ExpandableSettingsBlock(visible = showRegulationsCard, animMode = animMode) {
                        val links = listOf(
                            "Пост. МЗ и Минтруда № 1/1 (оформление ЛН и справок)" to "https://minzdrav.gov.by/upload/lcfiles/%D0%BF%D0%BE%D1%81%D1%82%D0%B0%D0%BD%D0%BE%D0%B2%D0%BB%D0%B5%D0%BD%D0%B8%D0%B5_%D0%9C%D0%97_%D0%9C%D0%A2%D0%A1_2018_1-1.pdf",
                            "Пост. МЗ РБ № 104 (экспертиза ВН)" to "https://minzdrav.gov.by/upload/lcfiles/%D0%BF%D0%BE%D1%81%D1%82%D0%B0%D0%BD%D0%BE%D0%B2%D0%BB%D0%B5%D0%BD%D0%B8%D0%B5_%D0%9C%D0%97_2014_104.pdf",
                            "Приказ МЗ РБ № 1657 (ориентировочные сроки ВН)" to "https://bymed.top/docs/by-regulatory/%D0%BE%D1%80%D0%B8%D0%B5%D0%BD%D1%82%D0%B8%D1%80%D0%BE%D0%B2%D0%BE%D1%87%D0%BD%D1%8B%D0%B5-%D1%81%D1%80%D0%BE%D0%BA%D0%B8-%D0%B2%D0%BD-2536",
                            "Приказ МЗ РБ № 1201 (динамическое наблюдение)" to "https://minzdrav.gov.by/upload/lcfiles/%D0%BF%D1%80%D0%B8%D0%BA%D0%B0%D0%B7_%D0%9C%D0%97_2022_1201.pdf",
                            "Пост. МЗ РБ № 173 (диспансеризация населения)" to "https://minzdrav.gov.by/upload/lcfiles/%D0%BF%D0%BE%D1%81%D1%82%D0%B0%D0%BD%D0%BE%D0%B2%D0%BB%D0%B5%D0%BD%D0%B8%D0%B5_%D0%9C%D0%97_2024_173.pdf",
                            "Приказ МЗ РБ № 389 (раннее выявление ЗНО)" to "https://bymed.top/docs/by-regulatory/protocols/%D0%B4%D0%B8%D0%B0%D0%B3%D0%BD%D0%BE%D1%81%D1%82%D0%B8%D0%BA%D0%B0-%D0%BE%D0%BD%D0%BA%D0%BE%D0%BB%D0%BE%D0%B3%D0%B8%D1%8F-2579",
                            "Пост. МЗ РБ № 60 (онконастороженность / колопроктология)" to "https://minzdrav.gov.by/upload/lcfiles/%D0%BF%D0%BE%D1%81%D1%82%D0%B0%D0%BD%D0%BE%D0%B2%D0%BB%D0%B5%D0%BD%D0%B8%D0%B5_%D0%9C%D0%97_2018_60.pdf",
                            "Приказ МЗ РБ № 522 (антибактериальная терапия и ПАП)" to "https://www.grsmu.by/files/file/university/cafedry/anesteziologii-reanimatologii/files/metod-anestez-antibakt-therapy-2026.pdf",
                            "Пост. МЗ РБ № 93 (ХБП и ОПП)" to "https://minzdrav.gov.by/upload/dadvfiles/CProtokol/%D0%9A%D0%9F%20%D0%94%D0%B8%D0%B0%D0%B3%D0%BD%D0%BE%D1%81%D1%82%D0%B8%D0%BA%D0%B0%20%D0%B8%20%D0%BB%D0%B5%D1%87%D0%B5%D0%BD%D0%B8%D0%B5%20%D0%BF%D0%B0%D1%86%D0%B8%D0%B5%D0%BD%D1%82%D0%BE%D0%B2%20%D1%81%20%D0%BE%D1%81%D1%82%D1%80%D1%8B%D0%BC%20%D0%BF%D0%BE%D1%87%D0%B5%D1%87%D0%BD%D1%8B%D0%BC%20%D0%BF%D0%BE%D0%B2%D1%80%D0%B5%D0%B6%D0%B4%D0%B5%D0%BD%D0%B8%D0%B5%D0%BC%C2%BB_02.08.2021_%E2%84%96%2093.pdf",
                            "Пост. МЗ РБ № 17 (антикоагулянты и ВТЭО)" to "https://minzdrav.gov.by/upload/lcfiles/%D0%BF%D0%BE%D1%81%D1%82%D0%B0%D0%BD%D0%BE%D0%B2%D0%BB%D0%B5%D0%BD%D0%B8%D0%B5_%D0%9C%D0%97_2022_17.pdf",
                            "Пост. МЗ РБ № 55 и № 57 (периоперационная тактика и анестезия)" to "https://minzdrav.gov.by/upload/lcfiles/%D0%BF%D0%BE%D1%81%D1%82%D0%B0%D0%BD%D0%BE%D0%B2%D0%BB%D0%B5%D0%BD%D0%B8%D0%B5_%D0%9C%D0%97_2023_57.pdf"
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Ссылки на официальные источники (кроме клинических протоколов — ссылки на них указаны в карточках каждого протокола):",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            links.forEachIndexed { idx, (label, url) ->
                                if (idx > 0) HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { runCatching { uriHandler.openUri(url) } }
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    Text("↗", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Проверка обновлений",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "v$appVersionName",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onOpenWhatsNew,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Что нового в v$WHATS_NEW_VERSION (слайды)",
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Button(
                        onClick = triggerUpdateCheck,
                        enabled = !isCheckingUpdate,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isCheckingUpdate) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Проверяем...")
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Проверить версию")
                        }
                    }

                    when (val res = updateResult) {
                        null -> Unit
                        is UpdateCheckResult.UpToDate -> {
                            Text(
                                text = "Установлена актуальная версия (${res.currentVersion}).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        is UpdateCheckResult.Error -> {
                            Text(
                                text = "Не удалось проверить обновление: ${res.message}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        is UpdateCheckResult.UpdateAvailable -> {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Доступна версия ${res.latestVersion}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (res.releaseName.isNotBlank() && res.releaseName != res.latestVersion) {
                                        Text(
                                            text = res.releaseName,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    if (res.releaseNotes.isNotBlank()) {
                                        Text(
                                            text = res.releaseNotes,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Button(
                                        onClick = { AppUpdater.openTelegramChannel(context, res.telegramUrl) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Перейти в Telegram")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            IosAccordionCard(
                title = "История обновлений",
                expanded = showChangelog,
                onToggle = { showChangelog = !showChangelog },
                animMode = animMode,
                titleColor = MaterialTheme.colorScheme.primary
            ) {
                changelogEntries.forEachIndexed { index, entry ->
                    val isExpanded = expandedChangelogVersion == entry.version
                    if (index > 0) {
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                expandedChangelogVersion = if (isExpanded) null else entry.version
                            }
                            .padding(top = 6.dp, bottom = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Версия ${entry.version}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (entry.version == appVersionName) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = entry.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = if (isExpanded) "Свернуть" else "Развернуть",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        ExpandableSettingsBlock(visible = isExpanded, animMode = animMode) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                entry.changes.forEach { change ->
                                    Text(
                                        text = "• $change",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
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
