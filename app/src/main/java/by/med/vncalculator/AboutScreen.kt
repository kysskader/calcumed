package by.med.vncalculator

import androidx.compose.foundation.clickable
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
    var expandedChangelogVersion by remember { mutableStateOf<String?>(appVersionName) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateResult by remember { mutableStateOf<UpdateCheckResult?>(null) }
    val animMode = AppSettings.animationMode
    val dbVersionLabel = if (VnCalculatorEngine.dispensaryVersion.isNotBlank()) "v${VnCalculatorEngine.dispensaryVersion}" else "актуальная"
    val abxVersionLabel = VnCalculatorEngine.antibioticsDb?.version?.takeIf { it.isNotBlank() }?.let { "v$it" } ?: "v5.0"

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
            "Динамическое наблюдение (Приказ № 1201 + клинические протоколы): кратность осмотров и обследований для взрослых и детей, копирование карточки и переход к срокам ВН.",
            "Антибиотики и ПАП (Приказ № 522, Постановление № 93): подбор эмпирической и противогрибковой терапии, периоперационная профилактика (включая детский калькулятор ПАП), детерминанты резистентности, копирование назначения в один тап.",
            "Калькулятор доз и функции почек: расчёт доз для взрослых и детей, переключатель ХБП (CKD-EPI 2021 + рКК) / ОПП (формула Джеллиффа) с выводом стадий ХБП и ОПП.",
            "Гибкая настройка: выбор стартового экрана, отключение ненужных вкладок, светлая/тёмная тема, Material You и 9 цветовых акцентов, размеры шрифта интерфейса и карточек, компактный режим и кнопка «Поделиться». Полностью работает офлайн."
        )
    }

    val changelogEntries = remember(abxVersionLabel, dbVersionLabel) {
        listOf(
            AppChangelogEntry(
                version = "1.6",
                subtitle = "Текущая версия • Кнопка «Поделиться» и обновление калькулятора доз",
                changes = listOf(
                    "Добавлена кнопка «Поделиться» в верхней части настроек рядом с заголовком.",
                    "В калькуляторе доз для ХБП внедрена формула CKD-EPI 2021 с выводом стадии ХБП, рСКФ (мл/мин/1.73 м2) и рКК (мл/мин) с учётом роста и веса.",
                    "Для ОПП (Джеллифф) добавлены предупреждения для стадий ОПП 1–2 и ОПП 3, а выбор препарата объединён с поиском по полному наименованию.",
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
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Если «Калькумед» помогает в ежедневной работе, буду рад обратной связи.",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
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
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Страница «Калькумед» в Telegram",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = channelUrl,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    textDecoration = TextDecoration.Underline,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Открыть Telegram",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showAppFeatures = !showAppFeatures }
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (showAppFeatures) "Скрыть" else "Возможности",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Icon(
                                imageVector = if (showAppFeatures) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = if (showAppFeatures) "Свернуть" else "Развернуть",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        "Офлайн-инструмент для расчёта листков нетрудоспособности (ВН), контрольных дат ВКК, динамического наблюдения и антибактериальной терапии / ПАП по нормативной базе Республики Беларусь.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    Text(
                        "Версия приложения: $appVersionName\nСправочник № 1657: $count1657 записей\nДинамическое наблюдение № 1201 + протоколы: $count1201 записей ($dbVersionLabel)\nАнтибиотики и ПАП (№ 522): $abxVersionLabel\nИзбранных записей: ${AppSettings.favoriteKeys.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    val featuresBlock: @Composable () -> Unit = {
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

                    ExpandableSettingsBlock(visible = showAppFeatures, animMode = animMode) {
                        featuresBlock()
                    }
                }
            }

            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Автор", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text("Давыдов Юрий Васильевич", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Text("Врач-хирург • Сморгонь", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                        Text(
                            text = "Текущая: $appVersionName",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Button(
                        onClick = triggerUpdateCheck,
                        enabled = !isCheckingUpdate,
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
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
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
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    if (res.releaseName.isNotBlank() && res.releaseName != res.latestVersion) {
                                        Text(
                                            text = res.releaseName,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    if (res.releaseNotes.isNotBlank()) {
                                        Text(
                                            text = res.releaseNotes,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            maxLines = 5,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Button(
                                        onClick = { AppUpdater.openTelegramChannel(context, res.telegramUrl) },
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

            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("История обновлений", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    changelogEntries.forEachIndexed { index, entry ->
                        val isExpanded = expandedChangelogVersion == entry.version
                        if (index > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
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
