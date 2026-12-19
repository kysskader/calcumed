package by.med.vncalculator

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class VteSubMode(val title: String) {
    SCALES("Шкалы ВТЭО и кровотечений"),
    DOSES("Дозы НМГ / ПОАК (с учётом СКФ)"),
    PERIOP("Периоперационная отмена и мост-терапия")
}

enum class VteScaleType(val title: String, val purpose: String) {
    CAPRINI(
        "Caprini",
        "Оценка риска венозных тромбоэмболических осложнений (ВТЭО) у хирургических и стационарных пациентов для выбора профилактики."
    ),
    WELLS_DVT(
        "Wells ТГВ",
        "Оценка клинической вероятности тромбоза глубоких вен нижних конечностей (Приложение 3 Постановления МЗ РБ № 17)."
    ),
    WELLS_PE(
        "Wells ТЭЛА",
        "Оценка клинической вероятности тромбоэмболии лёгочной артерии (ТЭЛА) для выбора тактики диагностики."
    ),
    HAS_BLED(
        "HAS-BLED",
        "Оценка риска больших кровотечений при назначении и контроле антикоагулянтной терапии."
    )
}

private data class ScaleCriterion(
    val id: String,
    val label: String,
    val points: Double
)

private val CAPRINI_CRITERIA = listOf(
    // +1 балл (17 критериев)
    ScaleCriterion("c1_age41", "Возраст 41–60 лет", 1.0),
    ScaleCriterion("c1_minor", "Малое хирургическое вмешательство (< 45 минут)", 1.0),
    ScaleCriterion("c1_prev_major", "Обширная операция в анамнезе (< 1 месяца)", 1.0),
    ScaleCriterion("c1_varicose", "Варикозные вены нижних конечностей", 1.0),
    ScaleCriterion("c1_ibd", "Воспалительные заболевания кишечника в анамнезе", 1.0),
    ScaleCriterion("c1_swollen", "Отёки нижних конечностей в настоящее время", 1.0),
    ScaleCriterion("c1_bmi", "Индекс массы тела (ИМТ) > 25 кг/м²", 1.0),
    ScaleCriterion("c1_mi", "Острый инфаркт миокарда (< 1 месяца)", 1.0),
    ScaleCriterion("c1_chf", "Хроническая сердечная недостаточность (< 1 месяца)", 1.0),
    ScaleCriterion("c1_sepsis", "Сепсис (< 1 месяца)", 1.0),
    ScaleCriterion("c1_pneumonia", "Тяжёлое заболевание лёгких, включая пневмонию (< 1 месяца)", 1.0),
    ScaleCriterion("c1_copd", "Нарушение функции лёгких (ХОБЛ)", 1.0),
    ScaleCriterion("c1_bed", "Терапевтический пациент на постельном режиме", 1.0),
    ScaleCriterion("c1_ocp", "Приём оральных контрацептивов или заместительной гормональной терапии (женщины)", 1.0),
    ScaleCriterion("c1_preg", "Беременность или послеродовый период (< 1 месяца, женщины)", 1.0),
    ScaleCriterion("c1_obstetric", "Осложнённый акушерский анамнез (привычное невынашивание, преэклампсия и др.)", 1.0),
    ScaleCriterion("c1_other", "Другие факторы риска (дополнительный фактор +1 балл)", 1.0),
    // +2 балла (8 критериев)
    ScaleCriterion("c2_age61", "Возраст 61–74 лет", 2.0),
    ScaleCriterion("c2_arthroscopy", "Артроскопическая хирургия", 2.0),
    ScaleCriterion("c2_major", "Обширная открытая операция (> 45 минут)", 2.0),
    ScaleCriterion("c2_laparoscopy", "Лапароскопическая операция (> 45 минут)", 2.0),
    ScaleCriterion("c2_cancer", "Злокачественное новообразование (активное или в анамнезе)", 2.0),
    ScaleCriterion("c2_bed72", "Постельный режим > 72 часов", 2.0),
    ScaleCriterion("c2_cast", "Иммобилизация конечности (гипс / ортез < 1 месяца)", 2.0),
    ScaleCriterion("c2_cvc", "Центральный венозный катетер", 2.0),
    // +3 балла (10 критериев)
    ScaleCriterion("c3_age75", "Возраст ≥ 75 лет", 3.0),
    ScaleCriterion("c3_vte", "ТГВ / ТЭЛА в анамнезе", 3.0),
    ScaleCriterion("c3_family_vte", "Семейный анамнез тромбозов (ВТЭО у родственников)", 3.0),
    ScaleCriterion("c3_leiden", "Мутация фактора V Лейдена", 3.0),
    ScaleCriterion("c3_prothrombin", "Мутация протромбина G20210A", 3.0),
    ScaleCriterion("c3_lupus", "Волчаночный антикоагулянт", 3.0),
    ScaleCriterion("c3_acl", "Антитела к кардиолипину (антифосфолипидный синдром)", 3.0),
    ScaleCriterion("c3_homocysteine", "Повышенный гомоцистеин сыворотки", 3.0),
    ScaleCriterion("c3_hit", "Гепарин-индуцированная тромбоцитопения в анамнезе", 3.0),
    ScaleCriterion("c3_thromb", "Другие врождённые или приобретённые тромбофилии", 3.0),
    // +5 баллов (4 критерия)
    ScaleCriterion("c5_stroke", "Инсульт (< 1 месяца)", 5.0),
    ScaleCriterion("c5_arthro", "Плановое эндопротезирование тазобедренного или коленного сустава", 5.0),
    ScaleCriterion("c5_hip_fx", "Перелом бедра, таза или голени (< 1 месяца)", 5.0),
    ScaleCriterion("c5_trauma", "Острая травма спинного мозга / паралич (< 1 месяца)", 5.0)
)

// Точно по Приложению 3 к Постановлению МЗ РБ от 22.03.2022 № 17
private val WELLS_DVT_CRITERIA = listOf(
    ScaleCriterion("wd1", "Активный рак (в настоящее время или в предыдущие 6 месяцев)", 1.0),
    ScaleCriterion("wd2", "Плегия, глубокий парез или недавняя гипсовая иммобилизация нижней конечности", 1.0),
    ScaleCriterion("wd3", "Постельный режим ≥ 3 суток или полостная операция ≤ 4 месяцев", 1.0),
    ScaleCriterion("wd4", "Болезненность при пальпации по ходу глубоких вен", 1.0),
    ScaleCriterion("wd5", "Отёк всей нижней конечности", 1.0),
    ScaleCriterion("wd6", "Разница диаметра голеней > 3 см (на 10 см ниже бугристости большеберцовой кости)", 1.0),
    ScaleCriterion("wd7", "Отёк с ямкой на больной нижней конечности", 1.0),
    ScaleCriterion("wd8", "Расширенные коллатеральные поверхностные вены (не варикоз)", 1.0),
    ScaleCriterion("wd9", "ТГВ или ТЭЛА в анамнезе", 1.0),
    ScaleCriterion("wd10", "Альтернативный диагноз не менее вероятен, чем ТГВ", -2.0)
)

private val WELLS_PE_CRITERIA = listOf(
    ScaleCriterion("wp1", "Клинические признаки ТГВ (отёк, болезненность по ходу глубоких вен)", 3.0),
    ScaleCriterion("wp2", "Альтернативный диагноз менее вероятен, чем ТЭЛА", 3.0),
    ScaleCriterion("wp3", "Частота сердечных сокращений (ЧСС) > 100 в минуту", 1.5),
    ScaleCriterion("wp4", "Иммобилизация ≥ 3 суток или операция в предыдущие 4 недели", 1.5),
    ScaleCriterion("wp5", "ТГВ или ТЭЛА в анамнезе", 1.5),
    ScaleCriterion("wp6", "Кровохарканье", 1.0),
    ScaleCriterion("wp7", "Онкологическое заболевание (активное или лечение < 6 месяцев)", 1.0)
)

private val HAS_BLED_CRITERIA = listOf(
    ScaleCriterion("hb_h", "Гипертензия (неконтролируемая, систолическое АД > 160 мм рт. ст.)", 1.0),
    ScaleCriterion("hb_r", "Нарушение функции почек (диализ, трансплантация, креатинин > 200 мкмоль/л)", 1.0),
    ScaleCriterion("hb_l", "Нарушение функции печени (цирроз, билирубин ×2, АЛТ/АСТ ×3)", 1.0),
    ScaleCriterion("hb_s", "Инсульт в анамнезе", 1.0),
    ScaleCriterion("hb_b", "Кровотечение в анамнезе или предрасположенность (анемия)", 1.0),
    ScaleCriterion("hb_lab", "Лабильное МНО (время в целевом диапазоне < 60 % на варфарине)", 1.0),
    ScaleCriterion("hb_e", "Возраст > 65 лет", 1.0),
    ScaleCriterion("hb_d", "Приём НПВС или антиагрегантов", 1.0),
    ScaleCriterion("hb_a", "Злоупотребление алкоголем (≥ 8 доз в неделю)", 1.0)
)

@Stable
class VteUiState {
    var selectedScale by mutableStateOf(VteScaleType.CAPRINI)
    val selectedCriteria = mutableStateMapOf<String, Boolean>()
    var isTherapeutic by mutableStateOf(false)
    var selectedDrugId by mutableStateOf("enoxaparin")
    var periopCategory by mutableStateOf("Все")
    var periopSearch by mutableStateOf("")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VteAnticoagulantsTab(
    subMode: VteSubMode,
    vteState: VteUiState,
    doseCalcState: DoseCalculatorUiState,
    onOpenHasBled: () -> Unit = {}
) {
    val db = VnCalculatorEngine.vteDb
    val cardScale = AppSettings.cardFontSize.cardTextScaleFactor
    val compact = AppSettings.compactCards

    if (db == null) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            Text("Справочник vte_anticoagulants.json не найден.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    when (subMode) {
        VteSubMode.SCALES -> VteScalesSection(db = db, state = vteState, cardScale = cardScale, compact = compact)
        VteSubMode.DOSES -> VteDosesSection(db = db, vteState = vteState, doseCalcState = doseCalcState, cardScale = cardScale, compact = compact)
        VteSubMode.PERIOP -> VtePerioperativeSection(
            db = db,
            state = vteState,
            cardScale = cardScale,
            compact = compact,
            onOpenHasBled = onOpenHasBled
        )
    }
}

@Composable
private fun VteScalesSection(
    db: VteAnticoagulantsDb,
    state: VteUiState,
    cardScale: Float,
    compact: Boolean
) {
    val criteria = when (state.selectedScale) {
        VteScaleType.CAPRINI -> CAPRINI_CRITERIA
        VteScaleType.WELLS_DVT -> WELLS_DVT_CRITERIA
        VteScaleType.WELLS_PE -> WELLS_PE_CRITERIA
        VteScaleType.HAS_BLED -> HAS_BLED_CRITERIA
    }
    val score = criteria.sumOf { if (state.selectedCriteria[it.id] == true) it.points else 0.0 }
    val scoreStr = formatDoseNumber(score)

    val (riskTitle, riskAdvice, isHighRisk) = when (state.selectedScale) {
        VteScaleType.CAPRINI -> when {
            score >= 5.0 -> Triple(
                "Высокий риск ВТЭО",
                "Фармакопрофилактика НМГ / фондапаринукс / НФГ + механическая профилактика (компрессионный трикотаж или перемежающаяся пневмокомпрессия); при онкохирургии и эндопротезировании — продлённая профилактика.",
                true
            )
            score >= 3.0 -> Triple(
                "Умеренный риск ВТЭО",
                "Рекомендуется фармакопрофилактика (НМГ или НФГ) и/или эластическая компрессия нижних конечностей.",
                false
            )
            score >= 2.0 -> Triple(
                "Низкий риск ВТЭО",
                "Ранняя активизация + механическая профилактика (эластическая компрессия).",
                false
            )
            else -> Triple(
                "Очень низкий риск ВТЭО",
                "Специфическая фармакопрофилактика не требуется — ранняя активизация.",
                false
            )
        }
        VteScaleType.WELLS_DVT -> when {
            score >= 3.0 -> Triple(
                "Высокая вероятность ТГВ",
                "По пункту 18 Постановления № 17: D-димер НЕ определяется — сразу выполняется УЗДС вен нижних конечностей; при обоснованном подозрении антикоагулянтная терапия назначается до верификации (пункт 28).",
                true
            )
            score >= 1.0 -> Triple(
                "Средняя вероятность ТГВ",
                "По пункту 18 Постановления № 17: показано УЗДС вен; при невозможности выполнить УЗДС в течение 6 часов — количественный D-димер.",
                false
            )
            else -> Triple(
                "Низкая вероятность ТГВ",
                "По пункту 18 Постановления № 17: при отсутствии клиники ТГВ D-димер не определяется; при наличии симптомов и недоступности УЗДС в 6 часов — D-димер.",
                false
            )
        }
        VteScaleType.WELLS_PE -> when {
            score > 6.0 -> Triple(
                "Высокая вероятность ТЭЛА",
                "Экстренная КТ-ангиопульмонография, оценка гемодинамики, при отсутствии противопоказаний — немедленное начало антикоагуляции.",
                true
            )
            score >= 2.0 -> Triple(
                "Умеренная вероятность ТЭЛА",
                "Количественный D-димер (высокочувствительный) или КТ-ангиопульмонография.",
                false
            )
            else -> Triple(
                "Низкая вероятность ТЭЛА",
                "Количественный D-димер; при отрицательном результате ТЭЛА маловероятна.",
                false
            )
        }
        VteScaleType.HAS_BLED -> when {
            score >= 3.0 -> Triple(
                "Высокий риск кровотечений",
                "Не является абсолютным противопоказанием к антикоагулянтной терапии, но требует коррекции модифицируемых факторов (АД, отмена НПВС, контроль МНО) и более частого контроля (не реже 1 раза в 6 месяцев, пункт 45 Постановления № 17).",
                true
            )
            else -> Triple(
                "Низкий / умеренный риск кровотечений",
                "Стандартный мониторинг гемоглобина, функции почек, АЛТ и АСТ не реже 1 раза в год (пункт 45 Постановления № 17).",
                false
            )
        }
    }

    val titleStyle = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp * cardScale, lineHeight = 19.sp * cardScale)
    val bodyStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp * cardScale, lineHeight = 17.sp * cardScale)
    val context = LocalContext.current
    val animMode = AppSettings.animationMode
    val scaleHistory = AppSettings.vteScaleHistory[state.selectedScale].orEmpty()
    val timeFmt = remember { SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()) }

    Column(
        modifier = Modifier.fillMaxSize().padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 12.dp)
        ) {
            items(VteScaleType.entries) { scale ->
                ModulePillToggle(
                    text = scale.title,
                    selected = state.selectedScale == scale,
                    onClick = { state.selectedScale = scale },
                    cardScale = cardScale
                )
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
        ) {
            Text(
                text = state.selectedScale.purpose,
                style = bodyStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(if (compact) 7.dp else 9.dp),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp)
        ) {
            item(key = "scale_result") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (isHighRisk) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                    border = BorderStroke(
                        1.dp,
                        if (isHighRisk) MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.fillMaxWidth()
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f).padding(end = 4.dp)
                            ) {
                                Surface(
                                    color = if (isHighRisk) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(
                                        text = "$scoreStr б.",
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp * cardScale),
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isHighRisk) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                                Text(
                                    text = riskTitle,
                                    style = titleStyle.copy(fontSize = 15.5.sp * cardScale),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isHighRisk) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.primary
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        val selectedIds = criteria.filter { state.selectedCriteria[it.id] == true }.map { it.id }
                                        AppSettings.saveVteScaleHistory(
                                            context = context,
                                            scale = state.selectedScale,
                                            scoreText = scoreStr,
                                            riskTitle = "$riskTitle ($scoreStr б.)",
                                            selectedIds = selectedIds
                                        )
                                        Toast.makeText(context, "Расчёт сохранён (${state.selectedScale.title})", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Сохранить расчёт",
                                        tint = if (isHighRisk) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { criteria.forEach { state.selectedCriteria.remove(it.id) } },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Сбросить",
                                        tint = if (isHighRisk) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = riskAdvice,
                            style = bodyStyle,
                            color = if (isHighRisk) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (scaleHistory.isNotEmpty()) {
                item(key = "scale_history_${state.selectedScale.name}") {
                    var historyExpanded by remember(state.selectedScale) { mutableStateOf(false) }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().noRippleClickable { historyExpanded = !historyExpanded },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Последние расчёты (${scaleHistory.size}/3)",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp * cardScale),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Icon(
                                    imageVector = if (historyExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val historyBody: @Composable () -> Unit = {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                    scaleHistory.forEachIndexed { idx, rec ->
                                        val timeLabel = if (rec.timestampMs > 0L) timeFmt.format(Date(rec.timestampMs)) else ""
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .noRippleClickable {
                                                    criteria.forEach { state.selectedCriteria.remove(it.id) }
                                                    rec.selectedIds.forEach { id -> state.selectedCriteria[id] = true }
                                                    Toast.makeText(context, "Восстановлен расчёт (${rec.scoreText} б.)", Toast.LENGTH_SHORT).show()
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(
                                                        text = rec.riskTitle,
                                                        style = bodyStyle,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${idx + 1}. $timeLabel • пунктов: ${rec.selectedIds.size} (нажмите для загрузки)",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Surface(
                                                    color = MaterialTheme.colorScheme.primaryContainer,
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    Text(
                                                        text = "${rec.scoreText} б.",
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale),
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (animMode == AnimationMode.OFF) {
                                if (historyExpanded) historyBody()
                            } else {
                                AnimatedVisibility(
                                    visible = historyExpanded,
                                    enter = expandVertically(tween(animMode.durationMs, easing = FastOutSlowInEasing)) + fadeIn(tween(animMode.durationMs)),
                                    exit = shrinkVertically(tween((animMode.durationMs * 0.85f).toInt(), easing = FastOutSlowInEasing)) + fadeOut(tween((animMode.durationMs * 0.85f).toInt()))
                                ) { historyBody() }
                            }
                        }
                    }
                }
            }

            if (state.selectedScale == VteScaleType.CAPRINI) {
                val capriniGroups = listOf(
                    1.0 to "Факторы риска — +1 балл",
                    2.0 to "Факторы риска — +2 балла",
                    3.0 to "Факторы риска — +3 балла",
                    5.0 to "Факторы риска — +5 баллов"
                )
                capriniGroups.forEach { (pts, groupTitle) ->
                    val groupItems = CAPRINI_CRITERIA.filter { it.points == pts }
                    val selectedCount = groupItems.count { state.selectedCriteria[it.id] == true }
                    item(key = "caprini_hdr_${pts.toInt()}") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 6.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = groupTitle,
                                style = titleStyle,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (selectedCount > 0) {
                                Text(
                                    text = "Выбрано: $selectedCount",
                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    items(groupItems, key = { it.id }) { item ->
                        val checked = state.selectedCriteria[item.id] == true
                        ScaleCriterionRow(
                            item = item,
                            checked = checked,
                            onToggle = { state.selectedCriteria[item.id] = it },
                            bodyStyle = bodyStyle,
                            cardScale = cardScale
                        )
                    }
                }
            } else {
                items(criteria, key = { it.id }) { item ->
                    val checked = state.selectedCriteria[item.id] == true
                    ScaleCriterionRow(
                        item = item,
                        checked = checked,
                        onToggle = { state.selectedCriteria[item.id] = it },
                        bodyStyle = bodyStyle,
                        cardScale = cardScale
                    )
                }
            }

            if (state.selectedScale == VteScaleType.HAS_BLED && db.contraindicationsAkt17.isNotEmpty()) {
                item(key = "akt_contra_17") {
                    var contraExpanded by remember { mutableStateOf(false) }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().noRippleClickable { contraExpanded = !contraExpanded },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Противопоказания к АКТ (Пост. МЗ РБ № 17, п. 31)",
                                    style = titleStyle,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.weight(1f).padding(end = 6.dp)
                                )
                                Icon(
                                    imageVector = if (contraExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                            val contraBody: @Composable () -> Unit = {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.error.copy(alpha = 0.25f))
                                    db.contraindicationsAkt17.forEach { c ->
                                        Text("• $c", style = bodyStyle, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                            if (animMode == AnimationMode.OFF) {
                                if (contraExpanded) contraBody()
                            } else {
                                AnimatedVisibility(
                                    visible = contraExpanded,
                                    enter = expandVertically(tween(animMode.durationMs, easing = FastOutSlowInEasing)) + fadeIn(tween(animMode.durationMs)),
                                    exit = shrinkVertically(tween((animMode.durationMs * 0.85f).toInt(), easing = FastOutSlowInEasing)) + fadeOut(tween((animMode.durationMs * 0.85f).toInt()))
                                ) { contraBody() }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScaleCriterionRow(
    item: ScaleCriterion,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
    bodyStyle: androidx.compose.ui.text.TextStyle,
    cardScale: Float
) {
    val ptsLabel = if (item.points > 0) "+${formatDoseNumber(item.points)}" else formatDoseNumber(item.points)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (checked) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .noRippleClickable { onToggle(!checked) }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = onToggle
            )
            Text(
                text = item.label,
                style = bodyStyle,
                fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
            )
            Surface(
                color = when {
                    item.points < 0 -> MaterialTheme.colorScheme.tertiaryContainer
                    checked -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.primaryContainer
                },
                shape = RoundedCornerShape(9.dp)
            ) {
                Text(
                    text = ptsLabel,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp * cardScale),
                    fontWeight = FontWeight.ExtraBold,
                    color = when {
                        item.points < 0 -> MaterialTheme.colorScheme.onTertiaryContainer
                        checked -> MaterialTheme.colorScheme.onPrimary
                        else -> MaterialTheme.colorScheme.onPrimaryContainer
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VteDosesSection(
    db: VteAnticoagulantsDb,
    vteState: VteUiState,
    doseCalcState: DoseCalculatorUiState,
    cardScale: Float,
    compact: Boolean
) {
    val context = LocalContext.current
    val animMode = AppSettings.animationMode
    var drugDropdownExpanded by remember { mutableStateOf(false) }
    var showRulesBlock by remember { mutableStateOf(false) }

    val weightKg = doseCalcState.weightText.replace(',', '.').toDoubleOrNull()?.coerceIn(20.0, 250.0)
    val ageYears = doseCalcState.ageText.replace(',', '.').toDoubleOrNull()?.coerceIn(18.0, 120.0)
    val scrVal = doseCalcState.scrText.replace(',', '.').toDoubleOrNull()

    val ckdEpiGfr = remember(scrVal, ageYears, doseCalcState.isFemale) {
        if (scrVal != null && ageYears != null) {
            calculateCkdEpi2021(
                scrMicromolPerL = scrVal,
                ageYears = ageYears,
                isFemale = doseCalcState.isFemale
            )
        } else null
    }
    val manualGfr = doseCalcState.gfrManualText.replace(',', '.').toDoubleOrNull()?.coerceIn(1.0, 250.0)
    val effectiveCrCl = ckdEpiGfr ?: manualGfr

    val selectedDrug = db.drugs.firstOrNull { it.id == vteState.selectedDrugId } ?: db.drugs.firstOrNull()

    val titleStyle = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp * cardScale, lineHeight = 20.sp * cardScale)
    val bodyStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp * cardScale, lineHeight = 17.5.sp * cardScale)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 9.dp else 12.dp),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 16.dp)
    ) {
        item(key = "vte_patient_card") {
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ModulePillToggle(
                            text = "Профилактика",
                            selected = !vteState.isTherapeutic,
                            onClick = { vteState.isTherapeutic = false },
                            cardScale = cardScale,
                            modifier = Modifier.weight(1f)
                        )
                        ModulePillToggle(
                            text = "Лечение ТГВ",
                            selected = vteState.isTherapeutic,
                            onClick = { vteState.isTherapeutic = true },
                            cardScale = cardScale,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        VteCompactNumberField(
                            label = "Вес (кг)",
                            value = doseCalcState.weightText,
                            onValueChange = { doseCalcState.weightText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                            cardScale = cardScale,
                            modifier = Modifier.weight(1f)
                        )
                        VteCompactNumberField(
                            label = "Возраст",
                            value = doseCalcState.ageText,
                            onValueChange = { doseCalcState.ageText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                            cardScale = cardScale,
                            modifier = Modifier.weight(1f)
                        )
                        ModulePillToggle(
                            text = "М",
                            selected = !doseCalcState.isFemale,
                            onClick = { doseCalcState.isFemale = false },
                            cardScale = cardScale
                        )
                        ModulePillToggle(
                            text = "Ж",
                            selected = doseCalcState.isFemale,
                            onClick = { doseCalcState.isFemale = true },
                            cardScale = cardScale
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VteCompactNumberField(
                            label = "Креатинин (мкмоль/л)",
                            value = doseCalcState.scrText,
                            onValueChange = {
                                doseCalcState.scrText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }
                                if (doseCalcState.scrText.isNotBlank()) {
                                    val s = doseCalcState.scrText.replace(',', '.').toDoubleOrNull()
                                    val a = doseCalcState.ageText.replace(',', '.').toDoubleOrNull()
                                    if (s != null && a != null) {
                                        calculateCkdEpi2021(s, a, doseCalcState.isFemale)?.let { g ->
                                            doseCalcState.gfrManualText = String.format(Locale.US, "%.1f", g)
                                            doseCalcState.isGfrAutoFilled = true
                                        }
                                    }
                                } else if (doseCalcState.isGfrAutoFilled) {
                                    doseCalcState.gfrManualText = ""
                                    doseCalcState.isGfrAutoFilled = false
                                }
                            },
                            cardScale = cardScale,
                            modifier = Modifier.weight(1f)
                        )
                        VteCompactNumberField(
                            label = "рСКФ (мл/мин)",
                            value = if (ckdEpiGfr != null) formatDoseNumber(ckdEpiGfr) else doseCalcState.gfrManualText,
                            onValueChange = {
                                doseCalcState.gfrManualText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }
                                doseCalcState.isGfrAutoFilled = false
                                doseCalcState.scrText = ""
                            },
                            cardScale = cardScale,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (effectiveCrCl != null) {
                        val renalInfo = if (ckdEpiGfr != null) {
                            "рСКФ (CKD-EPI 2021): ${formatDoseNumber(ckdEpiGfr)} мл/мин/1.73 м²"
                        } else {
                            "Введённая рСКФ: ${formatDoseNumber(effectiveCrCl)} мл/мин"
                        }
                        Text(
                            text = "$renalInfo (синхронизировано с «Калькулятором СКФ»)",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    ExposedDropdownMenuBox(
                        expanded = drugDropdownExpanded,
                        onExpandedChange = { drugDropdownExpanded = !drugDropdownExpanded }
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                1.dp,
                                if (drugDropdownExpanded) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .heightIn(min = 46.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = selectedDrug?.name ?: "Выберите препарат",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.5.sp * cardScale),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Icon(
                                    imageVector = if (drugDropdownExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        ExposedDropdownMenu(
                            expanded = drugDropdownExpanded,
                            onDismissRequest = { drugDropdownExpanded = false }
                        ) {
                            db.drugs.sortedBy { it.name.lowercase() }.forEachIndexed { idx, d ->
                                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = d.name,
                                            fontWeight = if (d.id == vteState.selectedDrugId) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        vteState.selectedDrugId = d.id
                                        drugDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (selectedDrug != null) {
            item(key = "vte_dose_result") {
                val calc = calculateVteDrugDose(
                    drug = selectedDrug,
                    isTherapeutic = vteState.isTherapeutic,
                    weightKg = weightKg,
                    ageYears = ageYears,
                    crClMlMin = effectiveCrCl
                )

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    shadowElevation = 2.dp,
                    border = BorderStroke(
                        1.dp,
                        if (calc.isContraindicated) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Text(selectedDrug.name, style = titleStyle, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                        Text(selectedDrug.group, style = bodyStyle, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)

                        Surface(
                            color = if (calc.isContraindicated) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (calc.isContraindicated) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = calc.headline,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp * cardScale, lineHeight = 19.sp * cardScale),
                                    fontWeight = FontWeight.Bold,
                                    color = if (calc.isContraindicated) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
                                )
                                if (calc.warning != null) {
                                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp).padding(top = 2.dp))
                                        Text(
                                            text = calc.warning,
                                            style = bodyStyle,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (calc.isContraindicated) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)) { append("Профилактика: ") }
                                append(selectedDrug.prophylactic)
                            },
                            style = bodyStyle
                        )
                        Text(
                            buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)) { append("Лечение ТГВ: ") }
                                append(selectedDrug.therapeutic)
                            },
                            style = bodyStyle
                        )
                        Text(
                            buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)) { append("Почечная функция: ") }
                                append(selectedDrug.renalCutoffs)
                            },
                            style = bodyStyle
                        )
                        Text(
                            text = selectedDrug.legalRef,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Button(
                            onClick = {
                                val modeLabel = if (vteState.isTherapeutic) "Лечение ТГВ" else "Профилактика ВТЭО"
                                val clip = "Антикоагулянт ($modeLabel): ${selectedDrug.name}\n${calc.headline}"
                                copyAssignmentText(context, selectedDrug.name, clip)
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Скопировать схему")
                        }
                    }
                }
            }
        }

        item(key = "vte_switching_duration") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                shadowElevation = 2.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().noRippleClickable { showRulesBlock = !showRulesBlock },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Переключение АК (пп. 46–49) и длительность (Прил. 4 Пост. № 17)",
                            style = titleStyle,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Icon(
                            imageVector = if (showRulesBlock) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val rulesBody: @Composable () -> Unit = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Text("Правила переключения:", style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                            db.switchingRules17.forEach { Text("• $it", style = bodyStyle) }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Text("Длительность лечения ТГВ (Прил. 4):", style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp * cardScale), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
                            db.duration17App4.forEach { Text("• $it", style = bodyStyle) }
                        }
                    }
                    if (animMode == AnimationMode.OFF) {
                        if (showRulesBlock) rulesBody()
                    } else {
                        AnimatedVisibility(
                            visible = showRulesBlock,
                            enter = expandVertically(tween(animMode.durationMs, easing = FastOutSlowInEasing)) + fadeIn(tween(animMode.durationMs)),
                            exit = shrinkVertically(tween((animMode.durationMs * 0.85f).toInt(), easing = FastOutSlowInEasing)) + fadeOut(tween((animMode.durationMs * 0.85f).toInt()))
                        ) { rulesBody() }
                    }
                }
            }
        }
    }
}

@Composable
private fun VtePerioperativeSection(
    db: VteAnticoagulantsDb,
    state: VteUiState,
    cardScale: Float,
    compact: Boolean,
    onOpenHasBled: () -> Unit
) {
    val categories = listOf("Все", "Антикоагулянты", "Антиагреганты")
    val filtered = remember(db.perioperative, state.periopCategory, state.periopSearch) {
        val q = state.periopSearch.trim().lowercase()
        db.perioperative.filter { item ->
            val catOk = state.periopCategory == "Все" || item.category == state.periopCategory
            val qOk = q.isBlank() ||
                    item.drug.lowercase().contains(q) ||
                    item.lowRisk.lowercase().contains(q) ||
                    item.highRisk.lowercase().contains(q) ||
                    item.bridging.lowercase().contains(q) ||
                    item.neuraxial.lowercase().contains(q)
            catOk && qOk
        }
    }

    val titleStyle = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp * cardScale, lineHeight = 20.sp * cardScale)
    val bodyStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp * cardScale, lineHeight = 17.5.sp * cardScale)
    val animMode = AppSettings.animationMode
    val hasSearch = state.periopSearch.isNotBlank()

    Column(
        modifier = Modifier.fillMaxSize().padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            ModuleSearchBar(
                value = state.periopSearch,
                onValueChange = { state.periopSearch = it },
                placeholder = "Поиск: варфарин, ривароксабан, клопидогрел, спинальная..."
            )
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 12.dp)
        ) {
            items(categories) { cat ->
                ModulePillToggle(
                    text = cat,
                    selected = state.periopCategory == cat,
                    onClick = { state.periopCategory = cat },
                    cardScale = cardScale
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .noRippleClickable { onOpenHasBled() }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Рассчитать риск кровотечения (HAS-BLED)",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp * cardScale),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Открыть калькулятор шкалы кровотечений",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp)
        ) {
            items(filtered, key = { it.drug }) { item ->
                var expanded by remember(item.drug, hasSearch) { mutableStateOf(hasSearch) }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    shadowElevation = 2.dp,
                    border = BorderStroke(
                        1.dp,
                        if (expanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(if (compact) 11.dp else 14.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().noRippleClickable { expanded = !expanded },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.drug,
                                style = titleStyle,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f).padding(end = 6.dp)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        text = item.category,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        val periopBody: @Composable () -> Unit = {
                            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text(
                                            buildAnnotatedString {
                                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)) { append("Низкий риск кровотечения: ") }
                                                append(item.lowRisk)
                                            },
                                            style = bodyStyle
                                        )
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                        Text(
                                            buildAnnotatedString {
                                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)) { append("Средний / высокий риск: ") }
                                                append(item.highRisk)
                                            },
                                            style = bodyStyle
                                        )
                                    }
                                }

                                Text(
                                    buildAnnotatedString {
                                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)) { append("Мост-терапия и возобновление: ") }
                                        append(item.bridging)
                                    },
                                    style = bodyStyle
                                )
                                Text(
                                    buildAnnotatedString {
                                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)) { append("Нейроаксиальная анестезия: ") }
                                        append(item.neuraxial)
                                    },
                                    style = bodyStyle
                                )
                                Text(
                                    text = item.legalRef,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (animMode == AnimationMode.OFF) {
                            if (expanded) periopBody()
                        } else {
                            AnimatedVisibility(
                                visible = expanded,
                                enter = expandVertically(tween(animMode.durationMs, easing = FastOutSlowInEasing)) + fadeIn(tween(animMode.durationMs)),
                                exit = shrinkVertically(tween((animMode.durationMs * 0.85f).toInt(), easing = FastOutSlowInEasing)) + fadeOut(tween((animMode.durationMs * 0.85f).toInt()))
                            ) { periopBody() }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VteCompactNumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    cardScale: Float,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp * cardScale),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(
                if (isFocused) 1.5.dp else 1.dp,
                if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            ),
            modifier = Modifier.fillMaxWidth().height(42.dp)
        ) {
            Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 14.5.sp * cardScale,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth().onFocusChanged { isFocused = it.isFocused }
                )
            }
        }
    }
}
