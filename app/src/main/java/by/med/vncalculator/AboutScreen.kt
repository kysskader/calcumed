package by.med.vncalculator

import androidx.compose.foundation.BorderStroke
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
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    var showAppFeatures by remember { mutableStateOf(false) }
    var showFaq by remember { mutableStateOf(false) }
    var expandedFaqIndex by remember { mutableStateOf<Int?>(0) }
    var expandedChangelogVersion by remember { mutableStateOf<String?>(appVersionName) }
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
            "Калькулятор ВН и ВКК: расчёт по двум датам и «+ дни», режим нескольких периодов с подсчётом непрерывного и суммарного стажа за 12 месяцев, отметки стыков и остаток дней до контрольных рубежей ВКК (10, 30, 60, 90, 120 дней).",
            "Справочник сроков ВН (Приказ № 1657): поиск по МКБ-10, диагнозу и операциям, избранное и быстрая сверка ориентировочных сроков прямо в калькуляторе.",
            "Динамическое наблюдение (Приказ № 1201 + клинические протоколы): кратность осмотров и обследований для взрослых и детей, номер приказа и пункт прямо на карточке, копирование карточки и переход к срокам ВН.",
            "Антибиотики и СКФ (Приказ № 522, Постановление № 93): подбор эмпирической и противогрибковой терапии, периоперационная профилактика (включая детский калькулятор ПАП), детерминанты резистентности, копирование назначения в один тап.",
            "Калькулятор СКФ и доз: расчёт дозировок для взрослых и детей, переключатель ХБП (CKD-EPI 2021 + рКК) / ОПП (формула Джеллиффа) с выводом стадий ХБП и ОПП.",
            "Гибкая настройка: выбор стартового экрана, отключение ненужных вкладок, сортировка списка препаратов (по алфавиту или по группам), светлая/тёмная тема, Material You и 9 цветовых акцентов, размеры шрифта интерфейса и карточек, компактный режим и кнопка «Поделиться». Полностью работает офлайн."
        )
    }

    val faqItems = remember {
        listOf(
            FaqItem(
                question = "Как работает калькулятор, несколько сроков, перерывы и срок за 12 месяцев?",
                answer = "В калькуляторе доступны режимы «2 даты» (с переключателями включения дня начала и окончания) и «+ дни» (расчёт даты окончания от выбранного количества дней). При включении переключателя «Несколько периодов» в верхней панели появляется кнопка «В случай» и карточка «Сводка по случаю ВН».\n\n" +
                        "• Непрерывно: суммирует дни текущего непрерывного случая ВН с учётом стыков между периодами. Между соседними периодами отображается отметка: «Непрерывно» (если следующий день идёт сразу за окончанием предыдущего), «Перерыв: N дн.» (если был перерыв — при перерыве цепочка непрерывного случая прерывается) или «Перехлёст: N дн.» (если даты пересекаются).\n" +
                        "• За 12 месяцев: показывает суммарную длительность всех добавленных в список периодов, чтобы было удобно ориентироваться в годовой суммарной нетрудоспособности.\n" +
                        "• Контрольные даты ВКК: автоматически рассчитываются от начала текущего непрерывного случая (10, 30, 60, 90, 120 дней) с подсветкой пройденных рубежей и остатком дней (включается/отключается в настройках)."
            ),
            FaqItem(
                question = "Как сравнить фактический срок с ориентировочными сроками по № 1657?",
                answer = "В разделе «Сроки ВН» (Приказ МЗ РБ № 1657) в каждой карточке рядом с условием указан ориентировочный срок в виде плашки со стрелкой. Нажмите на этот срок — приложение автоматически переключит вас на «Калькулятор» и откроет сверху карточку сверки по выбранному диагнозу/варианту.\n\n" +
                        "Карточка сравнивает текущий рассчитанный срок (в обычном режиме — дни текущего расчёта, в режиме нескольких периодов — дни непрерывного случая) с ориентировочным диапазоном/максимумом из Приказа № 1657: показывает, укладывается ли срок в норму, сколько дней осталось до максимума или на сколько дней он превышен. Сверку можно скрыть в самой карточке или полностью отключить в настройках раздела «Калькулятор»."
            ),
            FaqItem(
                question = "Какие графы есть в «Динамическом наблюдении» и в чём их суть?",
                answer = "Раздел объединяет требования Приказа МЗ РБ № 1201 и дополнения из клинических протоколов. В карточке записи представлены:\n\n" +
                        "• Код МКБ-10 и класс/категория: помогают быстро соотнести запись с диагнозом и главой справочника.\n" +
                        "• Группа населения («Взрослые», «Дети <18», «Взрослые и Дети»): указывает, на какую возрастную категорию распространяется правило.\n" +
                        "• Номер приказа и пункт: отображаются отдельной плашкой прямо в карточке (например, «Приказ МЗ РБ № 1201 • Прил. 1, п. 14» или номер клинического протокола), чтобы можно было быстро сослаться на нормативный документ; в копируемый текст карточки ссылка не включается.\n" +
                        "• Наблюдение и сроки учёта: главный блок — какой врач (или специалист) осуществляет диспансерное наблюдение, какова кратность осмотров и сроки нахождения на учёте.\n" +
                        "• Перечень и кратность обследований: обязательные лабораторные и инструментальные исследования и периодичность их выполнения.\n" +
                        "• Клинические протоколы (дополнения): уточняющие указания и дополнительные обследования по показаниям.\n" +
                        "• Действия в раскрытой карточке: кнопка «Скопировать» копирует структурированную карточку в буфер обмена, а «Сроки ВН № 1657» переводит к соответствующим ориентировочным срокам нетрудоспособности (если связь указана)."
            ),
            FaqItem(
                question = "Какие подразделы есть в «Антибиотиках и СКФ» и в чём их суть?",
                answer = "При нажатии на вкладку «Антибиотики и СКФ» открывается меню выбора из четырёх подразделов:\n\n" +
                        "1. Нозологии и микозы: подбор стартовой эмпирической терапии, альтернативных схем (в том числе при аллергии на бета-лактамы) и ступенчатого перехода с парентерального на пероральный приём по нозологиям, а также схемы противогрибковой терапии. Есть фильтры по возрасту и «Избранное», а готовое назначение можно скопировать.\n" +
                        "2. Периоперационная профилактика (ПАП): режимы предоперационной антибиотикопрофилактики по разделам хирургии (включая указания, когда профилактика не показана), копирование шаблона и свёрнутый по умолчанию расчёт ПАП для детей по весу и возрасту.\n" +
                        "3. Калькулятор СКФ: расчёт дозировок для взрослых и детей с учётом массы тела, возраста и функции почек. Поддерживает два режима оценки почек: «ХБП (CKD-EPI 2021)» (выводит стадию ХБП, рСКФ в мл/мин/1.73 м² и расчётный клиренс креатинина рКК в мл/мин с учётом веса и роста) и «ОПП (Джеллифф)» (оценивает стадию ОПП с предупреждениями при ОПП 1–3). Выбор препарата совмещён с поиском по полному названию, а сортировка (по алфавиту или по группам) настраивается в меню.\n" +
                        "4. Справочная информация: сводные памятки по ПАП, функции почек, ХБП и альбуминурии (А1–А3), печени, ступенчатому переходу и прокальцитонину, критериям EUCAST, правилам забора микробиологических посевов, нерациональным комбинациям/ошибкам, препаратам резерва и детерминантам резистентности (с живым поиском по всем разделам)."
            )
        )
    }

    val changelogEntries = remember(abxVersionLabel, dbVersionLabel) {
        listOf(
            AppChangelogEntry(
                version = "1.7.1",
                subtitle = "Текущая версия • Ссылки на приказы в № 1201, база v15.0 и точность расчётов",
                changes = listOf(
                    "Динамическое наблюдение (№ 1201): на каждой карточке теперь отображается номер приказа/постановления и пункт для быстрой ссылки при проверках (без включения в копируемый текст); добавлен поиск по номеру приказа и пункту.",
                    "База «Динамическое наблюдение» обновлена до v15.0: очищены лишние заголовочные 3-значные коды МКБ-10 в 17 записях (C38, C48, C69, D31, D07, D10, D30, D40, G25, K13, N87, I70, R56, K29, M40), уточнены коды C48.0 и M40.0–M40.5, пересобран индекс (1086 кодов).",
                    "Калькулятор СКФ и доз: исправлена формула Кокрофта–Голта (убрано повторное умножение на ППТ; при вводе роста отдельно выводится неиндексированная рСКФ с учётом ППТ), улучшен парсер почечной коррекции доз (ванкомицин, тобрамицин, цефиксим, нитрофурантоин, тейкопланин, фосфомицин и др.), сохранена единица «в сутки» и исправлены комбинированные и детские возрастные дозы.",
                    "Калькулятор ВН: исключён двойной учёт календарных дней при перехлёсте периодов, кнопка «В случай» не сдвигает даты при 0 дней.",
                    "Сохранение данных и навигация: введённые даты, периоды ВН и параметры СКФ сохраняются при переключении вкладок (в т.ч. при сверке с № 1657 и переходе в справку), исправлены счётчики «Избранное», кнопка «Назад» на стартовой вкладке и поиск по блоку препаратов резерва."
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

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                shadowElevation = 2.dp,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (showAppFeatures) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showAppFeatures = !showAppFeatures }
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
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
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = if (showAppFeatures) "Скрыть" else "Возможности",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Icon(
                                    imageVector = if (showAppFeatures) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = if (showAppFeatures) "Свернуть" else "Развернуть",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    Text(
                        "Офлайн-инструмент для расчёта листков нетрудоспособности (ВН), контрольных дат ВКК, динамического наблюдения и антибактериальной терапии / ПАП по нормативной базе Республики Беларусь.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Версия приложения: $appVersionName\nСправочник № 1657: $count1657 записей\nДинамическое наблюдение № 1201 + протоколы: $count1201 записей ($dbVersionLabel)\nАнтибиотики и ПАП (№ 522): $abxVersionLabel\nИзбранных записей: ${AppSettings.favoriteKeys.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }

                    ExpandableSettingsBlock(visible = showAppFeatures, animMode = animMode) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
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

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                shadowElevation = 2.dp,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (showFaq) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showFaq = !showFaq }
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = if (showFaq) "Скрыть" else "Открыть",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Icon(
                                    imageVector = if (showFaq) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = if (showFaq) "Свернуть" else "Развернуть",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    ExpandableSettingsBlock(visible = showFaq, animMode = animMode) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            faqItems.forEachIndexed { idx, faq ->
                                val isFaqExpanded = expandedFaqIndex == idx
                                if (idx > 0) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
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
                                        .padding(vertical = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                            color = if (isFaqExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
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
                                            modifier = Modifier.padding(bottom = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                shadowElevation = 2.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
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
                }
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                shadowElevation = 2.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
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
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 5,
                                            overflow = TextOverflow.Ellipsis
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

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                shadowElevation = 2.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "История обновлений",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    changelogEntries.forEachIndexed { index, entry ->
                        val isExpanded = expandedChangelogVersion == entry.version
                        if (index > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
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
                                .padding(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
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
}
