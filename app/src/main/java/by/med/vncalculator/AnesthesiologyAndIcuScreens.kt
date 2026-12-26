package by.med.vncalculator

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class AirChecklistItem(
    val id: String,
    val title: String,
    val badge: String,
    val steps: List<String>,
    val calcLinks: List<Pair<String, String>> = emptyList()
)

private val ANESTHESIA_CALC_IDS = listOf(
    "asa_physical_status",
    "mnoar_anesthesia_risk",
    "rcri_cardiac_risk",
    "stop_bang_osa",
    "preop_fasting_and_meds_post57",
    "difficult_airway_score",
    "ett_and_guedel_sizes",
    "blood_volume_and_abl",
    "anesthesia_induction_doses",
    "ponv_apfel_post57",
    "nonverbal_pain_scale_post57",
    "modified_aldrete_score"
)

private val ICU_CALC_IDS = listOf(
    "infusomat_calculator",
    "abg_interpret",
    "fluid_icu_balance",
    "fluid_water_deficit",
    "fluid_dehydration_pct",
    "sodium_deficit_hyponatremia",
    "potassium_deficit_kcl",
    "fluid_bolus_shock_dehydration",
    "ivl_pbw_vt_peep",
    "driving_pressure_ivl",
    "sofa_score",
    "news2_score",
    "apache2",
    "saps2",
    "gcs_adult",
    "four_adult",
    "rass_sedation_scale",
    "cam_icu_delirium",
    "map_and_cpp",
    "dic_sic_stage1",
    "dic_isth_stage2",
    "body_weight_and_anthropometry"
)

private val ANESTHESIA_CHECKLISTS = listOf(
    AirChecklistItem(
        id = "rsi",
        title = "Быстрая последовательная индукция (RSI)",
        badge = "№ 57, гл. 8",
        steps = listOf(
            "Подготовка: проверить аспиратор, ЭТТ (вкл. на размер меньше), стилет, ларингоскоп, резервную маску/ларингеальную маску, в/в доступ и вазопрессоры.",
            "Преоксигенация: 100% O₂ через плотно прижатую маску 3–5 мин (цель EtO₂ > 85–90%) или 8 глубоких вдохов.",
            "Положение: приподнятое изголовье / «позиция принюхивания» (при ожирении — ramped position).",
            "Введение препаратов: фиксированная доза гипнотика + быстрый миорелаксант (сукцинилхолин 1–1,5 мг/кг или рокуроний 1,0–1,2 мг/кг). Без ручной вентиляции маской до интубации (если SpO₂ сохраняется).",
            "Интубация: через 45–60 с, немедленное раздувание манжеты и подтверждение по капнографии (EtCO₂ ≥ 4–6 кривых) и аускультации."
        ),
        calcLinks = listOf(
            "anesthesia_induction_doses" to "Дозы индукции / RSI",
            "ett_and_guedel_sizes" to "Размеры ЭТТ"
        )
    ),
    AirChecklistItem(
        id = "difficult_airway",
        title = "Трудная интубация и алгоритм CICO",
        badge = "№ 57, гл. 10",
        steps = listOf(
            "План A (интубация): не более 2–3 попыток оптимальным методом (видеоларингоскопия, буж, смена клинка/позиции). Между попытками — оксигенация.",
            "План B (поддержание оксигенации): установить надгортанный воздуховод (ларингеальная маска 2-го поколения), оценить вентиляцию и EtCO₂.",
            "План C (масочная вентиляция): вентиляция в 4 руки с оро-/назофарингеальным воздуховодом; если не удаётся — вызвать помощь, полная миорелаксация.",
            "План D (CICO — невозможно интубировать, невозможно оксигенировать): экстренная коникотомия (крикотиреотомия) с подтверждением проходимости."
        ),
        calcLinks = listOf(
            "difficult_airway_score" to "Москва-TD + EGRI",
            "ett_and_guedel_sizes" to "Размеры ЭТТ и воздуховодов"
        )
    ),
    AirChecklistItem(
        id = "last",
        title = "Системная токсичность местных анестетиков (LAST)",
        badge = "Экстренно",
        steps = listOf(
            "Признаки: звон в ушах, металлический привкус, возбуждение, судороги, затем брадикардия, аритмия, асистолия.",
            "Немедленно прекратить введение местного анестетика, позвать помощь, обеспечить 100% O₂ и проходимость ДП.",
            "Судороги: бензодиазепин (избегать больших доз пропофола при нестабильной гемодинамике).",
            "Липидная эмульсия 20%: болюс 1,5 мл/кг в/в за 1 мин, затем инфузия 0,25 мл/кг/мин (удвоить при сохранении гипотонии).",
            "При СЛР: сниженные дозы адреналина (≤ 1 мкг/кг), избегать вазопрессина, лидокаина и блокаторов Ca²⁺ каналов."
        ),
        calcLinks = listOf("lipid_rescue_last" to "LAST (липиды 20%)")
    ),
    AirChecklistItem(
        id = "mh",
        title = "Злокачественная гипертермия",
        badge = "Экстренно",
        steps = listOf(
            "Ранние признаки: необъяснимый быстрый рост EtCO₂, тахикардия, ригидность жевательных мышц/генерализованная ригидность, гипертермия (поздний признак).",
            "Отменить ингаляционные анестетики и сукцинилхолин, перейти на 100% O₂ с высоким потоком (≥ 10 л/мин), сменить контур/абсорбер, гипервентиляция.",
            "Дантролен: 2,5 мг/кг в/в быстро, повторять каждые 5 мин до купирования признаков (макс. до 10 мг/кг).",
            "Коррекция: активное охлаждение (цель ~38 °C), бикарбонат Na⁺ при ацидозе, лечение гиперкалиемии, контроль КФК, лактата, диуреза (профилактика миоглобинурии)."
        ),
        calcLinks = listOf("abg_interpret" to "КЩС и газы крови", "potassium_deficit_kcl" to "Дефицит K⁺")
    ),
    AirChecklistItem(
        id = "ponv",
        title = "Профилактика и лечение ПОТР",
        badge = "№ 57, гл. 7",
        steps = listOf(
            "Оцените риск по Apfel (пол, некурящий, ПОТР/укачивание в анамнезе, п/о опиоиды).",
            "0–1 фактор (низкий): наблюдение или 1 препарат по показаниям.",
            "2 фактора (умеренный): 2 препарата из разных классов (напр. дексаметазон 4–8 мг на индукции + ондансетрон 4 мг в конце операции).",
            "3–4 фактора (высокий): 3–4 меры (ТВА пропофолом, отказ от N₂O, минимизация опиоидов + комбинированная фармакопрофилактика).",
            "Спасательная терапия при уже возникшей ПОТР: препарат другого класса (не повторять использованный в первые 6 ч)."
        ),
        calcLinks = listOf("ponv_apfel_post57" to "Риск ПОТР (Apfel)")
    ),
    AirChecklistItem(
        id = "fasting",
        title = "Предоперационное голодание и отмена препаратов",
        badge = "№ 57, гл. 3",
        steps = listOf(
            "Прозрачные жидкости: не менее 2 часов до индукции.",
            "Грудное молоко: 4 часа. Детские смеси / лёгкая нежирная пища: 6 часов. Жирная / жареная / мясная пища: 8 часов.",
            "Бета-блокаторы, статины, большинство антигипертензивных — продолжать (утром с глотком воды).",
            "иАПФ / БРА — часто отменяют в день операции (риск рефрактерной гипотонии).",
            "Антикоагулянты и антиагреганты — строго по срокам отмены (раздел «Антикоагулянты и мост»)."
        ),
        calcLinks = listOf("preop_fasting_and_meds_post57" to "Голодание и препараты")
    )
)

private val ICU_CHECKLISTS = listOf(
    AirChecklistItem(
        id = "acls_rosc",
        title = "СЛР (ACLS) и постреанимационный период (ROSC)",
        badge = "№ 99, гл. 3",
        steps = listOf(
            "Непрерывные компрессии: глубина 5–6 см, частота 100–120/мин, полное расправление, смена каждые 2 мин.",
            "Дефибрилляционный ритм (ФЖ / ЖТ без пульса): разряд → немедленно 2 мин СЛР → адреналин 1 мг после 3-го разряда и далее каждые 3–5 мин; амиодарон 300 мг (повторно 150 мг).",
            "Недефибрилляционный ритм (асистолия / ЭМД): адреналин 1 мг в/в как можно раньше, каждые 3–5 мин + поиск обратимых причин (4Г / 4Т).",
            "После ROSC: SpO₂ 94–98%, нормокапния (PaCO₂ 35–45), САД ≥ 65 мм рт. ст., ЭКГ 12 отведений (решение о ЧКВ), нормогликемия, предотвращение лихорадки (≤ 37,7 °C)."
        ),
        calcLinks = listOf(
            "infusomat_calculator" to "Инфузомат",
            "therapeutic_hypothermia_cold_saline" to "Охлажд. р-р (4 °C)",
            "pediatric_cpr_emergency_calc" to "Детская СЛР"
        )
    ),
    AirChecklistItem(
        id = "shock",
        title = "Интенсивная терапия шока",
        badge = "№ 100, гл. 3",
        steps = listOf(
            "Оценить тип шока (гиповолемический, септический, кардиогенный, обструктивный, анафилактический) + 2 крупных в/в доступа, мониторинг АД/ЧСС/SpO₂/диуреза.",
            "Септический шок: болюс сбалансированного кристаллоида (ориентир до 30 мл/кг за 3 ч при отсутствии перегрузки), посевы, антибиотик в 1-й час, лактат.",
            "Целевое САД ≥ 65 мм рт. ст.: при рефрактерной гипотонии — норадреналин (1-я линия), при необходимости вазопрессин / адреналин.",
            "Кардиогенный шок: осторожные малые болюсы (или без них), инотропная поддержка (добутамин) + вазопрессор, ЭхоКГ, реваскуляризация при ОКС."
        ),
        calcLinks = listOf(
            "fluid_bolus_shock_dehydration" to "Болюс при шоке",
            "infusomat_calculator" to "Инфузомат",
            "sofa_score" to "SOFA"
        )
    ),
    AirChecklistItem(
        id = "anaphylaxis",
        title = "Анафилаксия и анафилактический шок",
        badge = "№ 99, гл. 6",
        steps = listOf(
            "Устранить триггер, положение лёжа с приподнятыми ногами (при одышке — полусидя), позвать помощь, 100% O₂.",
            "Адреналин в/м (наружная поверхность бедра): взрослым 0,3–0,5 мг (0,3–0,5 мл 0,1% р-ра), детям 0,01 мг/кг (макс. 0,3–0,5 мг). Повтор каждые 5–15 мин.",
            "Инфузия кристаллоидов: взрослым 500–1000 мл быстро (детям 10–20 мл/кг).",
            "После стабилизации: ГКС и антигистаминные как вспомогательная терапия (НЕ заменяют адреналин!), наблюдение минимум 6–24 ч (риск двухфазной реакции)."
        ),
        calcLinks = listOf("anaphylaxis_epinephrine_fluid" to "Анафилаксия (АШ)")
    ),
    AirChecklistItem(
        id = "hyperkalemia",
        title = "Гиперкалиемия (экстренная коррекция)",
        badge = "№ 100, гл. 14",
        steps = listOf(
            "Защита миокарда (при изменениях ЭКГ или K⁺ ≥ 6,0–6,5 ммоль/л): кальция глюконат 10% 10–30 мл в/в за 2–5 мин (повтор при сохранении ЭКГ-изменений).",
            "Сдвиг K⁺ внутрь клеток: инсулин короткий 10 ЕД в/в + глюкоза 25–40 г (напр. 40% 60–100 мл), ингаляционно сальбутамол 10–20 мг, бикарбонат Na⁺ при тяжёлом метаболическом ацидозе.",
            "Выведение K⁺: петлевой диуретик (фуросемид) при сохранном диурезе, катиониты / слабительные, при рефрактерности или анурии — гемодиализ.",
            "Обязательный контроль глюкозы крови (риск гипогликемии через 1–4 ч) и повторный K⁺/ЭКГ."
        ),
        calcLinks = listOf("abg_interpret" to "КЩС и газы крови", "potassium_deficit_kcl" to "Электролиты K⁺")
    ),
    AirChecklistItem(
        id = "hyponatremia_acidosis",
        title = "Гипонатриемия и метаболический ацидоз",
        badge = "№ 100, гл. 11, 21",
        steps = listOf(
            "Тяжёлая симптомная гипонатриемия (судороги, кома): 3% NaCl 100–150 мл в/в за 20 мин (при необходимости повторить 1–2 раза до купирования симптомов).",
            "Лимит скорости подъёма Na⁺: не более 8–10 ммоль/л за 24 ч (высокий риск осмотической демиелинизации!).",
            "Метаболический ацидоз: прежде всего устранить причину (шок, гипоксия, кетоацидоз, сепсис). Бикарбонат Na⁺ рассматривают при тяжёлой ацидемии (обычно pH < 7,1–7,15) под контролем КЩС и K⁺."
        ),
        calcLinks = listOf(
            "sodium_deficit_hyponatremia" to "Дефицит Na⁺",
            "abg_interpret" to "КЩС и газы крови"
        )
    ),
    AirChecklistItem(
        id = "status_epilepticus",
        title = "Эпилептический статус",
        badge = "Экстренно",
        steps = listOf(
            "0–5 мин: ABCDE, проходимость ДП, 100% O₂, в/в доступ, немедленно измерить глюкозу (при гипогликемии — декстроза + тиамин).",
            "5–20 мин (1-я линия): бензодиазепин в/в (диазепам 0,15–0,2 мг/кг или лоразепам 4 мг, макс. 1 повтор через 5 мин).",
            "20–40 мин (2-я линия): вальпроат / леветирацетам / фенитоин (фосфенитоин) в/в в нагрузочной дозе.",
            "> 40 мин (рефрактерный): интубация, ИВЛ, непрерывная седация (пропофол / мидазолам / тиопентал), ЭЭГ-контроль."
        ),
        calcLinks = listOf("gcs_adult" to "ШКГ", "infusomat_calculator" to "Инфузомат")
    ),
    AirChecklistItem(
        id = "massive_bleeding",
        title = "Массивная кровопотеря и ДВС",
        badge = "№ 99 / № 100",
        steps = listOf(
            "Остановка источника кровотечения (хирургический/эндоскопический/интервенционный гемостаз).",
            "Транексамовая кислота: 1 г в/в за 10 мин (в первые 3 ч), затем 1 г за 8 ч.",
            "Реанимация по контролю повреждений: соотношение эритроциты : СЗП : тромбоциты ≈ 1 : 1 : 1 при продолжающемся массивном кровотечении.",
            "Цели: фибриноген ≥ 1,5–2,0 г/л (криопреципитат), t° ≥ 36 °C (активное согревание), pH ≥ 7,2, iCa²⁺ ≥ 1,0–1,1 ммоль/л."
        ),
        calcLinks = listOf(
            "blood_volume_and_abl" to "ОЦК и ABL",
            "dic_sic_stage1" to "SIC (ДВС 1)",
            "dic_isth_stage2" to "ISTH (явный ДВС)"
        )
    ),
    AirChecklistItem(
        id = "acute_liver_failure",
        title = "Острая печёночная недостаточность",
        badge = "№ 100, гл. 2",
        steps = listOf(
            "Исключить токсическую причину (парацетамол → N-ацетилцистеин), вирусный гепатит, ишемию, аутоиммунный гепатит.",
            "Защита от отёка мозга (при энцефалопатии III–IV ст.): изголовье 30°, нормокапния, целевой Na⁺ 145–155 ммоль/л, нормотермия, минимизация седации.",
            "Контроль гипогликемии (инфузия глюкозы), коагулопатии (переливать СЗП только при активном кровотечении/инвазии, не по одному МНО), ранняя консультация трансплантолога."
        ),
        calcLinks = listOf("child_pugh_score" to "Чайлд-Пью", "meld_na_score" to "MELD-Na", "gcs_adult" to "ШКГ")
    )
)

@Composable
fun AnesthesiologyScreen(
    resetToken: Int,
    cardScale: Float,
    onOpenCalculator: (String) -> Unit,
    onOpenProtocolById: (String) -> Unit
) {
    var tabIndex by remember { mutableIntStateOf(0) }
    var expandedChecklistId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(resetToken) {
        if (resetToken > 0) {
            tabIndex = 0
            expandedChecklistId = null
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ClinicalSegmentedTrack(
            options = listOf("Калькуляторы", "Чек-листы (№ 57)"),
            selectedIndex = tabIndex,
            onSelect = { tabIndex = it },
            cardScale = cardScale,
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 2.dp)
        )
        if (tabIndex == 0) {
            ProfileCalculatorsGrid(
                calculatorIds = ANESTHESIA_CALC_IDS,
                onOpenCalculator = onOpenCalculator,
                cardScale = cardScale
            )
        } else {
            AirChecklistsList(
                items = ANESTHESIA_CHECKLISTS,
                expandedId = expandedChecklistId,
                onToggle = { id -> expandedChecklistId = if (expandedChecklistId == id) null else id },
                protocolButtons = listOf("mz_9ff40b6e75d5" to "Открыть Постановление МЗ РБ № 57 (Анестезия)"),
                cardScale = cardScale,
                onOpenCalculator = onOpenCalculator,
                onOpenProtocolById = onOpenProtocolById
            )
        }
    }
}

@Composable
fun IcuResuscitationScreen(
    resetToken: Int,
    cardScale: Float,
    onOpenCalculator: (String) -> Unit,
    onOpenProtocolById: (String) -> Unit
) {
    var tabIndex by remember { mutableIntStateOf(0) }
    var expandedChecklistId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(resetToken) {
        if (resetToken > 0) {
            tabIndex = 0
            expandedChecklistId = null
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ClinicalSegmentedTrack(
            options = listOf("Калькуляторы", "Экстренные (№ 99, 100)"),
            selectedIndex = tabIndex,
            onSelect = { tabIndex = it },
            cardScale = cardScale,
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 2.dp)
        )
        if (tabIndex == 0) {
            ProfileCalculatorsGrid(
                calculatorIds = ICU_CALC_IDS,
                onOpenCalculator = onOpenCalculator,
                cardScale = cardScale
            )
        } else {
            AirChecklistsList(
                items = ICU_CHECKLISTS,
                expandedId = expandedChecklistId,
                onToggle = { id -> expandedChecklistId = if (expandedChecklistId == id) null else id },
                protocolButtons = listOf(
                    "mz_199cdf2d19a2" to "Пост. МЗ РБ № 99 (Критические состояния)",
                    "mz_038a30b36971" to "Пост. МЗ РБ № 100 (Интенсивная терапия)"
                ),
                cardScale = cardScale,
                onOpenCalculator = onOpenCalculator,
                onOpenProtocolById = onOpenProtocolById
            )
        }
    }
}

@Composable
private fun AirChecklistsList(
    items: List<AirChecklistItem>,
    expandedId: String?,
    onToggle: (String) -> Unit,
    protocolButtons: List<Pair<String, String>>,
    cardScale: Float,
    onOpenCalculator: (String) -> Unit,
    onOpenProtocolById: (String) -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(protocolButtons, key = { "proto_${it.first}" }) { (pid, label) ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(0.8.dp, primary.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenProtocolById(pid) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Description, contentDescription = null, tint = primary, modifier = Modifier.size(18.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp * cardScale),
                        fontWeight = FontWeight.SemiBold,
                        color = primary,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(Icons.Default.ArrowForward, contentDescription = null, tint = primary, modifier = Modifier.size(16.dp))
                }
            }
        }

        items(items, key = { it.id }) { item ->
            val isExpanded = expandedId == item.id
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    0.8.dp,
                    if (isExpanded) primary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggle(item.id) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp * cardScale),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = item.badge,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                                color = primary
                            )
                        }
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = if (isExpanded) primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    AnimatedVisibility(
                        visible = isExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            item.steps.forEachIndexed { idx, step ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text(
                                        text = "${idx + 1}.",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp * cardScale),
                                        fontWeight = FontWeight.Bold,
                                        color = primary
                                    )
                                    Text(
                                        text = step,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 13.5.sp * cardScale,
                                            lineHeight = 19.5.sp * cardScale
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            if (item.calcLinks.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    item.calcLinks.take(3).forEach { (calcId, label) ->
                                        AssistChip(
                                            onClick = { onOpenCalculator(calcId) },
                                            label = {
                                                Text(
                                                    text = label,
                                                    fontSize = 11.5.sp * cardScale,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            modifier = Modifier.weight(1f, fill = false)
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
