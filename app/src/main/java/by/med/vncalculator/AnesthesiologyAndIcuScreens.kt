package by.med.vncalculator

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.max
import kotlin.math.pow

private data class AirChecklistItem(
    val id: String,
    val title: String,
    val badge: String,
    val steps: List<String>,
    val traps: List<String> = emptyList(),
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
    "oxygenation_indices_icu",
    "ivl_pbw_vt_peep",
    "driving_pressure_ivl",
    "fluid_icu_balance",
    "fluid_water_deficit",
    "fluid_dehydration_pct",
    "sodium_deficit_hyponatremia",
    "potassium_deficit_kcl",
    "fluid_bolus_shock_dehydration",
    "transfusion_rbc_hb_gain",
    "transfusion_platelets_cci_mtp",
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
            "Подготовка: проверить аспиратор, ЭТТ (вкл. на размер меньше), стилет, ларингоскоп, резервную маску/ЛМА, в/в доступ и вазопрессоры.",
            "Преоксигенация: 100% O₂ через плотно прижатую маску 3–5 мин (цель EtO₂ > 85–90%) или 8 глубоких вдохов.",
            "Положение: приподнятое изголовье / «позиция принюхивания» (при ожирении — ramped position).",
            "Препараты: фиксированная доза гипнотика + быстрый миорелаксант (сукцинилхолин 1–1,5 мг/кг или рокуроний 1,0–1,2 мг/кг). Без ручной вентиляции маской до интубации (если SpO₂ сохраняется).",
            "Интубация: через 45–60 с, немедленное раздувание манжеты и подтверждение по капнографии (EtCO₂ ≥ 4–6 кривых) и аускультации."
        ),
        traps = listOf(
            "Избыточная вентиляция маской раздувает желудок и повышает риск регургитации.",
            "Сукцинилхолин противопоказан при гиперкалиемии, ожогах > 24 ч, тяжёлых нейромышечных болезнях, иммобилизации."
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
            "План B (поддержание оксигенации): установить надгортанный воздуховод (ЛМА 2-го поколения), оценить вентиляцию и EtCO₂.",
            "План C (масочная вентиляция): вентиляция в 4 руки с оро-/назофарингеальным воздуховодом; если не удаётся — вызвать помощь, полная миорелаксация.",
            "План D (CICO — невозможно интубировать, невозможно оксигенировать): экстренная коникотомия (крикотиреотомия) с подтверждением проходимости."
        ),
        traps = listOf(
            "Затягивание повторных попыток интубации ведёт к отёку гортани и быстрой потере вентиляции.",
            "Пациенты умирают не от отсутствия трубки, а от отсутствия оксигенации."
        ),
        calcLinks = listOf(
            "difficult_airway_score" to "Москва-TD + EGRI",
            "ett_and_guedel_sizes" to "Размеры ЭТТ"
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
        traps = listOf(
            "Высокие дозы адреналина (1 мг) снижают эффективность липидной терапии.",
            "Лидокаин для купирования аритмии усиливает кардиотоксичность."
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
            "Коррекция: активное охлаждение (цель ~38 °C), бикарбонат Na⁺ при ацидозе, лечение гиперкалиемии, контроль КФК, лактата, диуреза."
        ),
        traps = listOf(
            "Не ждите подъёма температуры тела — первым и самым надёжным сигналом является резкий рост EtCO₂ и тахикардия.",
            "Не применяйте блокаторы кальциевых каналов вместе с дантроленом (риск гиперкалиемии и коллапса)."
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
            "2 фактора (умеренный): 2 препарата из разных классов (дексаметазон 4–8 мг на индукции + ондансетрон 4 мг в конце операции).",
            "3–4 фактора (высокий): 3–4 меры (ТВА пропофолом, отказ от N₂O, минимизация опиоидов + комбинированная профилактика).",
            "Спасательная терапия при уже возникшей ПОТР: препарат другого класса (не повторять использованный в первые 6 ч)."
        ),
        traps = listOf(
            "Повторное введение того же антиэметика (например, ондансетрона) в первые 6 часов неэффективно."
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
        traps = listOf(
            "Даже при соблюдении голодания у пациентов с гастропарезом, беременностью, травмой и приёмом аГПП-1 желудок может оставаться полным."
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
            "После ROSC: SpO₂ 94–98%, нормокапния (PaCO₂ 35–45), САД ≥ 65 мм рт. ст., ЭКГ 12 отведений (решение о ЧКВ), нормогликемия, профилактика лихорадки (≤ 37,7 °C)."
        ),
        traps = listOf(
            "Паузы в компрессиях для проверки пульса и гипервентиляция резко снижают коронарную перфузию и выживаемость.",
            "Не давайте 100% O₂ без контроля после ROSC — гипероксия (SpO₂ 100%) ухудшает неврологический исход."
        ),
        calcLinks = listOf(
            "infusomat_calculator" to "Инфузомат",
            "therapeutic_hypothermia_cold_saline" to "Охлажд. р-р",
            "pediatric_cpr_emergency_calc" to "Детская СЛР"
        )
    ),
    AirChecklistItem(
        id = "pe_strat",
        title = "ТЭЛА — стратификация риска и тактика",
        badge = "Экстренно • № 17 / № 99",
        steps = listOf(
            "Высокий риск (шок, САД < 90 мм рт. ст. ≥ 15 мин): системный тромболизис (альтеплаза 100 мг за 2 ч) + НФГ; при противопоказаниях — хирургическая/катетерная эмболэктомия.",
            "Промежуточно-высокий риск (нормотензия + дисфункция ПЖ + тропонин/BNP): антикоагуляция (НМГ/НФГ), наблюдение в ОРИТ, спасательный тромболизис при ухудшении.",
            "Промежуточно-низкий риск (нормотензия + 1 критерий): НМГ/ПОАК в стационаре.",
            "Низкий риск (sPESI = 0): НМГ или ПОАК, возможна ранняя выписка."
        ),
        traps = listOf(
            "Абсолютные противопоказания к тромболизису: недавняя операция < 3 нед, инсульт < 3 мес, активное кровотечение, тяжёлая травма, внутричерепная патология.",
            "Избегайте массивной инфузии при острой правожелудочковой недостаточности — это перерастягивает ПЖ и ухудшает выброс ЛЖ."
        ),
        calcLinks = listOf("wells_dvt" to "Wells (ТГВ/ТЭЛА)", "pesi_spesi_pe" to "PESI / sPESI")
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
        traps = listOf(
            "Нормальное АД на фоне тахикардии, холодной кожи и лактата > 2 ммоль/л не исключает компенсированный шок.",
            "Не откладывайте вазопрессор до окончания «литра жидкости» при угрожающем САД < 55 мм рт. ст."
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
        traps = listOf(
            "ГКС и антигистаминные НЕ купируют бронхоспазм и гипотонию — задержка адреналина главная причина летальности.",
            "Не переводите пациента вертикально сразу после стабилизации (риск синдрома пустого желудочка)."
        ),
        calcLinks = listOf("anaphylaxis_epinephrine_fluid" to "Анафилаксия (АШ)")
    ),
    AirChecklistItem(
        id = "ahtr",
        title = "Острая гемолитическая трансфузионная реакция",
        badge = "Трансфузия • Экстренно",
        steps = listOf(
            "Заподозрить: лихорадка, озноб, боль в пояснице/груди, гемоглобинурия (моча «мясных помоев»), гипотензия, ДВС — во время или в первые 24 ч после трансфузии.",
            "Немедленно (1 мин): СТОП трансфузии, сохранить пакет и систему, поддерживать в/в доступ (0,9% NaCl), O₂, мониторинг.",
            "Первые 15 мин: кристаллоиды 1–2 л в/в, при гипотонии — адреналин / вазопрессоры; при адекватном АД — фуросемид 40–80 мг в/в (поддержка диуреза > 100 мл/ч).",
            "Лаборатория: повторная группа/резус, проба Кумбса, гаптоглобин, ЛДГ, свободный Hb, коагулограмма, креатинин, K⁺. При ОПП — гидратация, при анурии — ЗПТ. Сообщить трансфузиологу."
        ),
        traps = listOf(
            "Лихорадка без видимого гемолиза не исключает реакцию — у пациента под наркозом первыми признаками могут быть только гипотензия и кровоточивость."
        ),
        calcLinks = listOf("transfusion_rbc_hb_gain" to "Прирост Hb", "dic_isth_stage2" to "ISTH (ДВС)")
    ),
    AirChecklistItem(
        id = "trali_taco",
        title = "TRALI / TACO — дифференциация реакций",
        badge = "Трансфузия • Экстренно",
        steps = listOf(
            "Сходство: острая одышка, гипоксемия и двусторонние инфильтраты на РГ ОГК в течение 6–12 ч после трансфузии.",
            "TACO (перегрузка объёмом): гипертензия, тахикардия, набухание шейных вен, высокий BNP/NT-proBNP, положительный гидробаланс. Тактика: СТОП трансфузии, O₂, диуретики (фуросемид), нитраты, возвышенное положение.",
            "TRALI (острое повреждение лёгких): нормо- или гипотензия, лихорадка, лейкопения, отсутствие перегрузки. Тактика: СТОП трансфузии, протективная ИВЛ (6 мл/кг PBW) / HFNC, вазопрессоры при гипотонии."
        ),
        traps = listOf(
            "Диуретики при TRALI могут резко обрушить АД и ухудшить перфузию.",
            "Дополнительно обязательно исключите анафилаксию и бактериальную контаминацию."
        ),
        calcLinks = listOf("ivl_pbw_vt_peep" to "Параметры ИВЛ", "fluid_icu_balance" to "Баланс жидкости")
    ),
    AirChecklistItem(
        id = "tls",
        title = "Синдром лизиса опухоли (СЛО)",
        badge = "Экстренно • Онкогематология",
        steps = listOf(
            "Критерии (Cairo–Bishop): гиперурикемия, гиперкалиемия, гиперфосфатемия, гипокальциемия (часто с ростом креатинина / ОПП, судорогами, аритмией).",
            "Агрессивная гидратация: 2–3 л/м²/сут (целевой диурез 80–100 мл/м²/ч) сбалансированными кристаллоидами / 0,9% NaCl без K⁺.",
            "Снижение мочевой кислоты: аллопуринол (профилактика) или расбуриказа (при высоком риске / установленном СЛО).",
            "Электролиты каждые 4–6 ч: коррекция гиперкалиемии, при анурии / рефрактерных сдвигах — ранний гемодиализ."
        ),
        traps = listOf(
            "Бессимптомную гипокальциемию не корригируют в/в кальцием (риск выпадения фосфата кальция в почках) — только при тетании/судорогах/удлинении QT.",
            "Ощелачивание мочи рутинно не рекомендуется из-за риска осаждения фосфатов."
        ),
        calcLinks = listOf("bsa_mosteller_and_dubois" to "ППТ (BSA)", "potassium_deficit_kcl" to "Электролиты K⁺")
    ),
    AirChecklistItem(
        id = "hyperkalemia",
        title = "Гиперкалиемия (экстренная коррекция)",
        badge = "№ 100, гл. 14",
        steps = listOf(
            "Защита миокарда (при изменениях ЭКГ или K⁺ ≥ 6,0–6,5 ммоль/л): кальция глюконат 10% 10–30 мл в/в за 2–5 мин (повтор при сохранении ЭКГ-изменений).",
            "Сдвиг K⁺ внутрь клеток: инсулин короткий 10 ЕД в/в + глюкоза 25–40 г (40% 60–100 мл), ингаляционно сальбутамол 10–20 мг, бикарбонат Na⁺ при тяжёлом метаболическом ацидозе.",
            "Выведение K⁺: петлевой диуретик (фуросемид) при сохранном диурезе, катиониты, при рефрактерности или анурии — гемодиализ.",
            "Обязательный контроль глюкозы крови (риск гипогликемии через 1–4 ч) и повторный K⁺/ЭКГ."
        ),
        traps = listOf(
            "Кальций защищает миокард, но НЕ снижает уровень калия в крови.",
            "Инсулин без достаточной глюкозы (особенно при ОПП/ХБП) часто вызывает отсроченную тяжёлую гипогликемию."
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
            "Метаболический ацидоз: устранить причину (шок, гипоксия, кетоацидоз, сепсис). Бикарбонат Na⁺ рассматривают при тяжёлой ацидемии (pH < 7,1–7,15) под контролем КЩС и K⁺."
        ),
        traps = listOf(
            "Быстрый подъём Na⁺ при хронической гипонатриемии (> 10 ммоль/л/сут) грозит необратимой осмотической демиелинизацией моста.",
            "Инфузия бикарбоната при гипокалиемии может вызвать опасный сдвиг K⁺ внутрь клеток и аритмию."
        ),
        calcLinks = listOf("sodium_deficit_hyponatremia" to "Дефицит Na⁺", "abg_interpret" to "КЩС и газы крови")
    ),
    AirChecklistItem(
        id = "status_epilepticus",
        title = "Эпилептический статус",
        badge = "Экстренно",
        steps = listOf(
            "0–5 мин: ABCDE, проходимость ДП, 100% O₂, в/в доступ, немедленно измерить глюкозу (при гипогликемии — декстроза + тиамин).",
            "5–20 мин (1-я линия): бензодиазепин в/в (диазепам 0,15–0,2 мг/кг или лоразепам 4 мг, макс. 1 повтор через 5 мин).",
            "20–40 мин (2-я линия): вальпроат / леветирацетам / фенитоин в/в в нагрузочной дозе.",
            "> 40 мин (рефрактерный): интубация, ИВЛ, непрерывная седация (пропофол / мидазолам / тиопентал), ЭЭГ-контроль."
        ),
        traps = listOf(
            "Недостаточная доза бензодиазепина на 1-м шаге — самая частая причина перехода статуса в рефрактерный.",
            "Не забудьте про тиамин перед глюкозой у пациентов с риском алкоголизма/дефицита питания."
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
        traps = listOf(
            "«Смертельная триада» (гипотермия + ацидоз + коагулопатия) замыкается при переливании холодных растворов и задержке согревания.",
            "Транексамовая кислота, введённая позже 3 часов от начала травмы, может увеличивать летальность."
        ),
        calcLinks = listOf(
            "transfusion_platelets_cci_mtp" to "МТП (ABC)",
            "blood_volume_and_abl" to "ОЦК и ABL",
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
            "Контроль гипогликемии (инфузия глюкозы), коагулопатии (СЗП только при активном кровотечении/инвазии), ранняя консультация трансплантолога."
        ),
        traps = listOf(
            "Не корригируйте высокое МНО плазмой «для красоты» — это маскирует динамику функции печени и может перегрузить объёмом."
        ),
        calcLinks = listOf("child_pugh_score" to "Чайлд-Пью", "meld_na_score" to "MELD-Na", "gcs_adult" to "ШКГ")
    )
)

@Composable
fun AnesthesiologyScreen(
    resetToken: Int,
    cardScale: Float,
    sharedState: SharedIndicatorsState,
    onOpenCalculator: (String) -> Unit,
    onOpenProtocolById: (String) -> Unit
) {
    val tabs = listOf("Осмотр", "Калькуляторы", "Чек-листы")
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { tabs.size })
    val scope = rememberCoroutineScope()
    var expandedChecklistId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(resetToken) {
        if (resetToken > 0) {
            expandedChecklistId = null
            if (AppSettings.animationMode == AnimationMode.OFF) pagerState.scrollToPage(0)
            else pagerState.animateScrollToPage(0)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ClinicalSegmentedTrack(
            options = tabs,
            selectedIndex = pagerState.currentPage,
            pagerPosition = pagerState.currentPage + pagerState.currentPageOffsetFraction,
            onSelect = { idx ->
                scope.launch {
                    if (AppSettings.animationMode == AnimationMode.OFF) pagerState.scrollToPage(idx)
                    else pagerState.animateScrollToPage(idx)
                }
            },
            cardScale = cardScale,
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 2.dp)
        )
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) { page ->
            when (page) {
                0 -> PreopUnifiedAssessmentTab(
                    cardScale = cardScale,
                    sharedState = sharedState,
                    onOpenProtocolById = onOpenProtocolById
                )
                1 -> ProfileCalculatorsGrid(
                    calculatorIds = ANESTHESIA_CALC_IDS,
                    onOpenCalculator = onOpenCalculator,
                    cardScale = cardScale
                )
                else -> AirChecklistsList(
                    items = ANESTHESIA_CHECKLISTS,
                    expandedId = expandedChecklistId,
                    onToggle = { id -> expandedChecklistId = if (expandedChecklistId == id) null else id },
                    protocolButtons = listOf("mz_9ff40b6e75d5" to "Постановление МЗ РБ № 57 (Анестезия)"),
                    cardScale = cardScale,
                    onOpenCalculator = onOpenCalculator,
                    onOpenProtocolById = onOpenProtocolById
                )
            }
        }
    }
}

@Composable
fun IcuResuscitationScreen(
    resetToken: Int,
    cardScale: Float,
    sharedState: SharedIndicatorsState,
    onOpenCalculator: (String) -> Unit,
    onOpenProtocolById: (String) -> Unit
) {
    val tabs = listOf("Анальгоседация", "Калькуляторы", "Экстренные")
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { tabs.size })
    val scope = rememberCoroutineScope()
    var expandedChecklistId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(resetToken) {
        if (resetToken > 0) {
            expandedChecklistId = null
            if (AppSettings.animationMode == AnimationMode.OFF) pagerState.scrollToPage(0)
            else pagerState.animateScrollToPage(0)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ClinicalSegmentedTrack(
            options = tabs,
            selectedIndex = pagerState.currentPage,
            pagerPosition = pagerState.currentPage + pagerState.currentPageOffsetFraction,
            onSelect = { idx ->
                scope.launch {
                    if (AppSettings.animationMode == AnimationMode.OFF) pagerState.scrollToPage(idx)
                    else pagerState.animateScrollToPage(idx)
                }
            },
            cardScale = cardScale,
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 2.dp)
        )
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) { page ->
            when (page) {
                0 -> IcuAnalgosedationTab(
                    cardScale = cardScale,
                    sharedState = sharedState,
                    onOpenCalculator = onOpenCalculator,
                    onOpenProtocolById = onOpenProtocolById
                )
                1 -> ProfileCalculatorsGrid(
                    calculatorIds = ICU_CALC_IDS,
                    onOpenCalculator = onOpenCalculator,
                    cardScale = cardScale
                )
                else -> AirChecklistsList(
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PreopUnifiedAssessmentTab(
    cardScale: Float,
    sharedState: SharedIndicatorsState,
    onOpenProtocolById: (String) -> Unit
) {
    val context = LocalContext.current
    val db = VnCalculatorEngine.medicalCalculatorsDb
    var isFemale by remember { mutableStateOf(sharedState.entries["sex"]?.rawValue == "female") }
    var ageText by remember { mutableStateOf(sharedState.entries["age_years"]?.rawValue ?: "") }
    var weightText by remember { mutableStateOf(sharedState.entries["weight_kg"]?.rawValue ?: "") }
    var heightText by remember { mutableStateOf(sharedState.entries["height_cm"]?.rawValue ?: "") }
    var hbText by remember { mutableStateOf("") }
    var htText by remember { mutableStateOf("") }
    var crText by remember { mutableStateOf(sharedState.entries["creatinine_serum"]?.rawValue ?: "") }

    var asaClass by remember { mutableStateOf("I") }
    var surgVolume by remember { mutableStateOf("1.0") }
    var anesthType by remember { mutableStateOf("2.0") }
    var isEmergency by remember { mutableStateOf(false) }

    var sbSnore by remember { mutableStateOf(false) }
    var sbTired by remember { mutableStateOf(false) }
    var sbObserved by remember { mutableStateOf(false) }
    var sbPressure by remember { mutableStateOf(false) }
    var sbNeckGt40 by remember { mutableStateOf(false) }

    var mallampati by remember { mutableStateOf("I") }
    var mouthLimited by remember { mutableStateOf(false) }
    var neckLimited by remember { mutableStateOf(false) }

    var rcriIhd by remember { mutableStateOf(false) }
    var rcriHf by remember { mutableStateOf(false) }
    var rcriCva by remember { mutableStateOf(false) }
    var rcriDm by remember { mutableStateOf(false) }
    var rcriCr by remember { mutableStateOf(false) }
    var rcriHighSurg by remember { mutableStateOf(false) }
    var suxAllergy by remember { mutableStateOf(false) }

    var resultTab by remember { mutableIntStateOf(0) }

    val age = ageText.replace(',', '.').toDoubleOrNull()
    val weight = weightText.replace(',', '.').toDoubleOrNull()
    val height = heightText.replace(',', '.').toDoubleOrNull()
    val hb = hbText.replace(',', '.').toDoubleOrNull()
    val ht = htText.replace(',', '.').toDoubleOrNull() ?: hb?.let { it * 0.3 }
    val cr = crText.replace(',', '.').toDoubleOrNull()

    val bmi = if (weight != null && height != null && height > 0) weight / (height / 100.0).pow(2) else null
    val ibw = if (height != null && height > 0) max(30.0, (if (isFemale) 45.5 else 50.0) + 0.91 * (height - 152.4)) else null
    val effW = if (weight != null && ibw != null && bmi != null && bmi >= 30.0) ibw + 0.4 * (weight - ibw) else weight
    val crCl = if (age != null && weight != null && cr != null && cr > 0) {
        val k = if (isFemale) 0.85 else 1.0
        ((140.0 - age) * weight * k) / (0.814 * cr)
    } else null
    val bv = if (weight != null) weight * (if (isFemale) 65.0 else 70.0) else null
    val abl = if (bv != null && ht != null && ht > 24.0) bv * (ht - 24.0) / ((ht + 24.0) / 2.0) else null

    val asaStatePts = when (asaClass) { "I" -> 0.5; "II" -> 1.0; "III" -> 2.0; "IV" -> 4.0; else -> 6.0 }
    val mnoarScore = asaStatePts + (surgVolume.toDoubleOrNull() ?: 1.0) + (anesthType.toDoubleOrNull() ?: 2.0) + (if (isEmergency) 1.0 else 0.0)
    val mnoarGrade = when {
        mnoarScore <= 1.5 -> "I ст."
        mnoarScore <= 3.0 -> "II ст."
        mnoarScore <= 5.0 -> "III ст."
        mnoarScore <= 8.0 -> "IV ст."
        else -> "V ст."
    }

    val sbBmi = (bmi ?: 0.0) > 35.0
    val sbAge = (age ?: 0.0) > 50.0
    val sbMale = !isFemale
    val stopBang = listOf(sbSnore, sbTired, sbObserved, sbPressure, sbBmi, sbAge, sbNeckGt40, sbMale).count { it }
    val rcriScore = listOf(rcriIhd, rcriHf, rcriCva, rcriDm, rcriCr || ((cr ?: 0.0) > 176.0), rcriHighSurg).count { it }

    val difficultRisk = mallampati in listOf("III", "IV") || mouthLimited || neckLimited || sbNeckGt40
    val primary = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error

    val summaryText = buildString {
        append("Предоперационный осмотр (Пост. МЗ РБ № 57)\n")
        append("Пол: ${if (isFemale) "Ж" else "М"}")
        age?.let { append(", ${fmt1(it, 0)} лет") }
        weight?.let { append(", вес ${fmt1(it, 1)} кг") }
        height?.let { append(", рост ${fmt1(it, 0)} см") }
        bmi?.let { append(" (ИМТ ${fmt1(it, 1)})") }
        append("\n")
        append("ASA $asaClass${if (isEmergency) "E" else ""} • МНОАР ${fmt1(mnoarScore, 1)} б. ($mnoarGrade)\n")
        append("STOP-BANG: $stopBang/8 • RCRI (Ли): $rcriScore/6\n")
        append("Mallampati $mallampati${if (difficultRisk) " — риск трудных ДП!" else ""}\n")
        abl?.let { append("ОЦК ~${fmt1(bv ?: 0.0, 0)} мл • ABL (до Ht 24%) ~${fmt1(it, 0)} мл\n") }
        crCl?.let { append("Клиренс креатинина (CG): ${fmt1(it, 0)} мл/мин\n") }
        effW?.let {
            append("Дозы индукции: пропофол ${fmt1(it * 1.5, 0)}–${fmt1(it * 2.5, 0)} мг, фентанил ${fmt1(it * 1.5, 0)}–${fmt1(it * 3.0, 0)} мкг, рокуроний ${fmt1(it * 0.6, 0)} мг (RSI ${fmt1(it * 1.2, 0)} мг)")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Пациент и анализы", fontWeight = FontWeight.Bold, fontSize = 14.sp * cardScale, color = primary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModulePillToggle("Мужской", !isFemale, {
                            isFemale = false
                            sharedState.setIndicator("sex", "male", "", IndicatorSource.MANUAL, db)
                        }, cardScale, modifier = Modifier.weight(1f))
                        ModulePillToggle("Женский", isFemale, {
                            isFemale = true
                            sharedState.setIndicator("sex", "female", "", IndicatorSource.MANUAL, db)
                        }, cardScale, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CompactNumField("Возраст, лет", ageText, {
                            ageText = it
                            if (it.isNotBlank()) sharedState.setIndicator("age_years", it, "лет", IndicatorSource.MANUAL, db)
                        }, Modifier.weight(1f))
                        CompactNumField("Вес, кг", weightText, {
                            weightText = it
                            if (it.isNotBlank()) sharedState.setIndicator("weight_kg", it, "кг", IndicatorSource.MANUAL, db)
                        }, Modifier.weight(1f))
                        CompactNumField("Рост, см", heightText, {
                            heightText = it
                            if (it.isNotBlank()) sharedState.setIndicator("height_cm", it, "см", IndicatorSource.MANUAL, db)
                        }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CompactNumField("Hb, г/л", hbText, { hbText = it }, Modifier.weight(1f))
                        CompactNumField("Ht, % (авто)", htText, { htText = it }, Modifier.weight(1f))
                        CompactNumField("Cr, мкмоль/л", crText, {
                            crText = it
                            if (it.isNotBlank()) sharedState.setIndicator("creatinine_serum", it, "umol_L", IndicatorSource.MANUAL, db)
                        }, Modifier.weight(1f))
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ASA и МНОАР (Пост. № 57)", fontWeight = FontWeight.Bold, fontSize = 14.sp * cardScale, color = primary)
                    LabeledIosSelect(
                        label = "Класс ASA",
                        options = listOf("I" to "ASA I — здоров", "II" to "ASA II — лёгкое заболевание", "III" to "ASA III — тяжёлое заболевание", "IV" to "ASA IV — угроза жизни", "V" to "ASA V — критический"),
                        selectedKey = asaClass,
                        onSelect = { asaClass = it },
                        cardScale = cardScale
                    )
                    LabeledIosSelect(
                        label = "Объём операции",
                        options = listOf("0.5" to "0,5 — малая", "1.0" to "1,0 — средняя", "1.5" to "1,5 — обширная", "2.0" to "2,0 — сложная/кардио/нейро"),
                        selectedKey = surgVolume,
                        onSelect = { surgVolume = it },
                        cardScale = cardScale
                    )
                    LabeledIosSelect(
                        label = "Характер анестезии",
                        options = listOf("0.5" to "0,5 — местная", "1.0" to "1,0 — регионарная/СА/ЭА", "1.5" to "1,5 — общая в/в без релакс.", "2.0" to "2,0 — ЭТН / комбинированная", "2.5" to "2,5 — с ИК / однолёг. ИВЛ"),
                        selectedKey = anesthType,
                        onSelect = { anesthType = it },
                        cardScale = cardScale
                    )
                    CompactCheckRow("Экстренная операция (+1 балл, E)", isEmergency, { isEmergency = it }, cardScale)
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("STOP-BANG (апноэ сна): $stopBang / 8", fontWeight = FontWeight.Bold, fontSize = 14.sp * cardScale, color = primary)
                    CompactCheckRow("S — громкий храп", sbSnore, { sbSnore = it }, cardScale)
                    CompactCheckRow("T — усталость / сонливость днём", sbTired, { sbTired = it }, cardScale)
                    CompactCheckRow("O — остановки дыхания во сне", sbObserved, { sbObserved = it }, cardScale)
                    CompactCheckRow("P — АГ / лечение гипертонии", sbPressure, { sbPressure = it }, cardScale)
                    CompactCheckRow("N — окружность шеи > 40 см", sbNeckGt40, { sbNeckGt40 = it }, cardScale)
                    Text(
                        text = "Авто из анкеты: B (ИМТ>35): ${if (sbBmi) "+" else "−"} • A (>50 лет): ${if (sbAge) "+" else "−"} • G (муж.): ${if (sbMale) "+" else "−"}",
                        fontSize = 12.sp * cardScale,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Трудные ДП и RCRI (индекс Ли: $rcriScore/6)", fontWeight = FontWeight.Bold, fontSize = 14.sp * cardScale, color = primary)
                    LabeledIosSelect(
                        label = "Mallampati",
                        options = listOf("I" to "I — виден полностью зев и язычок", "II" to "II — частично язычок", "III" to "III — только основание язычка", "IV" to "IV — только твёрдое нёбо"),
                        selectedKey = mallampati,
                        onSelect = { mallampati = it },
                        cardScale = cardScale
                    )
                    CompactCheckRow("Ограничено открывание рта (< 3–4 см)", mouthLimited, { mouthLimited = it }, cardScale)
                    CompactCheckRow("Ограничена подвижность шеи", neckLimited, { neckLimited = it }, cardScale)
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(selected = rcriIhd, onClick = { rcriIhd = !rcriIhd }, label = { Text("ИБС / ИМ", fontSize = 11.5.sp * cardScale) })
                        FilterChip(selected = rcriHf, onClick = { rcriHf = !rcriHf }, label = { Text("ХСН", fontSize = 11.5.sp * cardScale) })
                        FilterChip(selected = rcriCva, onClick = { rcriCva = !rcriCva }, label = { Text("ОНМК / ТИА", fontSize = 11.5.sp * cardScale) })
                        FilterChip(selected = rcriDm, onClick = { rcriDm = !rcriDm }, label = { Text("СД + инсулин", fontSize = 11.5.sp * cardScale) })
                        FilterChip(selected = rcriCr, onClick = { rcriCr = !rcriCr }, label = { Text("Cr > 176", fontSize = 11.5.sp * cardScale) })
                        FilterChip(selected = rcriHighSurg, onClick = { rcriHighSurg = !rcriHighSurg }, label = { Text("Высокий риск опер.", fontSize = 11.5.sp * cardScale) })
                    }
                    CompactCheckRow("Аллергия / противопоказания к сукцинилхолину", suxAllergy, { suxAllergy = it }, cardScale)
                }
            }
        }

        item {
            val warnings = buildList {
                if (difficultRisk) add("Повышенный риск трудных дыхательных путей — подготовьте видеоларингоскоп и ЛМА.")
                if (stopBang >= 5) add("Высокий риск обструктивного апноэ сна (STOP-BANG $stopBang/8) — осторожность с опиоидами.")
                if (rcriScore >= 2) add("Повышенный кардиальный риск (RCRI $rcriScore) — контроль тропонина/ЭКГ и гемодинамики.")
                if (suxAllergy) add("Сукцинилхолин исключён — для RSI используйте рокуроний 1,0–1,2 мг/кг.")
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                border = BorderStroke(1.dp, primary.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Итоги предоперационного осмотра", fontWeight = FontWeight.Bold, fontSize = 15.sp * cardScale, color = primary)
                    warnings.forEach { w ->
                        Surface(shape = RoundedCornerShape(10.dp), color = errorColor.copy(alpha = 0.10f), border = BorderStroke(0.6.dp, errorColor.copy(alpha = 0.3f))) {
                            Row(modifier = Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = errorColor, modifier = Modifier.size(16.dp))
                                Text(w, fontSize = 12.5.sp * cardScale, color = errorColor)
                            }
                        }
                    }
                    ClinicalSegmentedTrack(
                        options = listOf("Дых. пути", "Препараты", "Риски"),
                        selectedIndex = resultTab,
                        onSelect = { resultTab = it },
                        cardScale = cardScale
                    )
                    val resText = when (resultTab) {
                        0 -> buildString {
                            val ett = if (isFemale) "7,0–7,5 мм" else "7,5–8,0 мм"
                            val lma = when { weight == null -> "укажите вес"; weight < 50 -> "№ 3"; weight <= 70 -> "№ 4"; else -> "№ 5" }
                            val guedel = if (isFemale) "№ 3–4 (90–100 мм)" else "№ 4–5 (100–110 мм)"
                            append("ЭТТ (ориентир): $ett\n")
                            append("ЛМА: $lma\n")
                            append("Воздуховод Guedel: $guedel\n")
                            append("Оценка ТДП: Mallampati $mallampati${if (difficultRisk) " — ПОВЫШЕННЫЙ РИСК (подготовить резерв!)" else " — стандартный риск"}")
                        }
                        1 -> if (effW == null) {
                            "Укажите массу тела пациента выше для расчёта доз индукции."
                        } else buildString {
                            val wNote = if ((bmi ?: 0.0) >= 30.0) " (расчёт по AdjBW ${fmt1(effW, 1)} кг)" else ""
                            append("Пропофол: ${fmt1(effW * 1.5, 0)}–${fmt1(effW * 2.5, 0)} мг (пожилые: ${fmt1(effW * 1.0, 0)}–${fmt1(effW * 1.5, 0)} мг)$wNote\n")
                            append("Кетамин (при гипотонии/шоке): ${fmt1(effW * 1.0, 0)}–${fmt1(effW * 2.0, 0)} мг\n")
                            append("Фентанил: ${fmt1(effW * 1.5, 0)}–${fmt1(effW * 3.0, 0)} мкг\n")
                            append("Рокуроний: ${fmt1(effW * 0.6, 0)} мг (RSI: ${fmt1(effW * 1.2, 0)} мг)\n")
                            if (!suxAllergy && weight != null) append("Сукцинилхолин: ${fmt1(weight * 1.0, 0)}–${fmt1(weight * 1.5, 0)} мг")
                        }
                        else -> buildString {
                            append("ASA: $asaClass${if (isEmergency) "E" else ""} • МНОАР: ${fmt1(mnoarScore, 1)} б. ($mnoarGrade)\n")
                            append("STOP-BANG: $stopBang/8 • RCRI: $rcriScore/6\n")
                            bmi?.let { append("ИМТ: ${fmt1(it, 1)} кг/м²") }
                            ibw?.let { append(" • IBW: ${fmt1(it, 1)} кг") }
                            if (bmi != null || ibw != null) append("\n")
                            bv?.let { append("ОЦК: ${fmt1(it, 0)} мл") }
                            abl?.let { append(" • Допустимая кровопотеря (ABL): ${fmt1(it, 0)} мл") }
                            if (bv != null) append("\n")
                            crCl?.let { append("Клиренс креатинина (Cockcroft–Gault): ${fmt1(it, 0)} мл/мин") }
                        }
                    }
                    Text(resText, fontSize = 14.sp * cardScale, lineHeight = 20.5.sp * cardScale, color = MaterialTheme.colorScheme.onSurface)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Предоперационный осмотр", summaryText))
                                Toast.makeText(context, "Заключение скопировано", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Скопировать", fontSize = 12.5.sp * cardScale)
                        }
                        TextButton(onClick = { onOpenProtocolById("mz_9ff40b6e75d5") }) {
                            Text("Пост. № 57", fontSize = 12.5.sp * cardScale)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IcuAnalgosedationTab(
    cardScale: Float,
    sharedState: SharedIndicatorsState,
    onOpenCalculator: (String) -> Unit,
    onOpenProtocolById: (String) -> Unit
) {
    val db = VnCalculatorEngine.medicalCalculatorsDb
    var onVent by remember { mutableStateOf(true) }
    var painLevel by remember { mutableIntStateOf(1) } // 0 лёгкая, 1 умеренная, 2 выраженная
    var deepSedation by remember { mutableStateOf(false) }
    var weightText by remember { mutableStateOf(sharedState.entries["weight_kg"]?.rawValue ?: "75") }
    var hasAki by remember { mutableStateOf(false) }
    var hasLiver by remember { mutableStateOf(false) }
    var hasShock by remember { mutableStateOf(false) }
    var hasDelirium by remember { mutableStateOf(false) }
    var isProlonged by remember { mutableStateOf(false) }
    var hasLowPlt by remember { mutableStateOf(false) }
    var outTab by remember { mutableIntStateOf(0) }

    val w = weightText.replace(',', '.').toDoubleOrNull()?.coerceIn(10.0, 220.0) ?: 75.0
    val primary = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error

    val warnings = buildList {
        if (!onVent && deepSedation) add("Без ИВЛ глубокая седация опасна — высокий риск остановки дыхания и аспирации (Пост. № 99, п. 56)!")
        if (hasAki) add("При ОПП/ХБП избегайте морфина и НПВП — предпочтителен фентанил.")
        if (hasShock) add("При гипотонии/шоке избегайте болюсов пропофола — используйте дексмедетомидин осторожно или титрованный кетамин/фентанил.")
        if (hasDelirium) add("При делирии избегайте бензодиазепинов (мидазолама) — они усугубляют делирий!")
        if (isProlonged) add("При седации > 48 ч оценивайте триглицериды (пропофол) и кумуляцию мидазолама; проводите ежедневный тест пробуждения.")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Параметры пациента ОРИТ (Пост. № 99, гл. 5)", fontWeight = FontWeight.Bold, fontSize = 14.sp * cardScale, color = primary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModulePillToggle("На ИВЛ", onVent, { onVent = true }, cardScale, Modifier.weight(1f))
                        ModulePillToggle("Без ИВЛ", !onVent, { onVent = false }, cardScale, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModulePillToggle("Поверхн. RASS 0..−2", !deepSedation, { deepSedation = false }, cardScale, Modifier.weight(1f))
                        ModulePillToggle("Глубокая −3..−5", deepSedation, { deepSedation = true }, cardScale, Modifier.weight(1f))
                    }
                    ClinicalSegmentedTrack(
                        options = listOf("Лёгкая боль", "Умеренная", "Выраженная"),
                        selectedIndex = painLevel,
                        onSelect = { painLevel = it },
                        cardScale = cardScale
                    )
                    CompactNumField("Масса тела, кг", weightText, {
                        weightText = it
                        if (it.isNotBlank()) sharedState.setIndicator("weight_kg", it, "кг", IndicatorSource.MANUAL, db)
                    }, Modifier.fillMaxWidth())
                    Text("Особенности пациента:", fontSize = 12.sp * cardScale, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(selected = hasAki, onClick = { hasAki = !hasAki }, label = { Text("ОПП / ХБП", fontSize = 11.5.sp * cardScale) })
                        FilterChip(selected = hasLiver, onClick = { hasLiver = !hasLiver }, label = { Text("Печёночная нед.", fontSize = 11.5.sp * cardScale) })
                        FilterChip(selected = hasShock, onClick = { hasShock = !hasShock }, label = { Text("Шок / гипотония", fontSize = 11.5.sp * cardScale) })
                        FilterChip(selected = hasDelirium, onClick = { hasDelirium = !hasDelirium }, label = { Text("Делирий", fontSize = 11.5.sp * cardScale) })
                        FilterChip(selected = isProlonged, onClick = { isProlonged = !isProlonged }, label = { Text("> 48 ч", fontSize = 11.5.sp * cardScale) })
                        FilterChip(selected = hasLowPlt, onClick = { hasLowPlt = !hasLowPlt }, label = { Text("Тромбоцитопения", fontSize = 11.5.sp * cardScale) })
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                border = BorderStroke(1.dp, primary.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    warnings.forEach { wTxt ->
                        Surface(shape = RoundedCornerShape(10.dp), color = errorColor.copy(alpha = 0.10f), border = BorderStroke(0.6.dp, errorColor.copy(alpha = 0.3f))) {
                            Row(modifier = Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = errorColor, modifier = Modifier.size(16.dp))
                                Text(wTxt, fontSize = 12.5.sp * cardScale, color = errorColor)
                            }
                        }
                    }
                    ClinicalSegmentedTrack(
                        options = listOf("Анальгезия", "Седация", "Делирий"),
                        selectedIndex = outTab,
                        onSelect = { outTab = it },
                        cardScale = cardScale
                    )
                    val txt = when (outTab) {
                        0 -> buildString {
                            val fentLo = fmt1(w * 0.5, 0)
                            val fentHi = fmt1(w * 2.0, 0)
                            if (painLevel == 0) {
                                append("• Неопиоидная основа: парацетамол 1 г в/в каждые 6–8 ч")
                                if (hasLiver) append(" (снизить макс. дозу до 2 г/сут при печёночной недостаточности!)")
                                append(".\n")
                                if (!hasAki && !hasLowPlt) append("• По показаниям: НПВП коротким курсом.\n")
                                else append("• НПВП не рекомендуются (${if (hasAki) "ОПП/ХБП" else "тромбоцитопения"}).\n")
                            } else {
                                append("• Препарат выбора (мультимодальная основа): фентанил в/в инфузия ${fentLo}–${fentHi} мкг/ч (0,5–2,0 мкг/кг/ч) с титрацией по боли.\n")
                                if (!hasAki) append("• Альтернатива: морфин 2–5 мг в/в каждые 4 ч (осторожно при пожилом возрасте).\n")
                                else append("• Морфин НЕ рекомендован при ОПП/ХБП (кумуляция активных метаболитов).\n")
                                append("• База: парацетамол 1 г каждые 6–8 ч${if (hasLiver) " (ограничить при печёночной нед.!)" else ""}.")
                            }
                            if (painLevel == 2 && hasShock) {
                                append("\n• При выраженной боли и шоке рассмотрите субанестетический кетамин 0,1–0,3 мг/кг/ч.")
                            }
                        }
                        1 -> buildString {
                            if (hasDelirium || (!deepSedation && onVent)) {
                                append("• Выбор 1-й линии (RASS 0..−1): дексмедетомидин 0,2–0,7 (до 1,4) мкг/кг/ч (${fmt1(w * 0.2, 0)}–${fmt1(w * 0.7, 0)} мкг/ч) без нагрузочного болюса при нестабильности.\n")
                            }
                            if (!hasShock) {
                                append("• Пропофол: ${fmt1(w * 0.5, 1)}–${fmt1(w * 3.0, 1)} мг/ч (0,5–3,0 мг/кг/ч, контроль АД и триглицеридов > 48 ч).\n")
                            } else {
                                append("• Пропофол — крайне осторожно при шоке (выраженная вазодилатация и гипотония).\n")
                            }
                            if (deepSedation && onVent && !hasDelirium) {
                                append("• При необходимости глубокой седации: мидазолам 0,02–0,1 мг/кг/ч (${fmt1(w * 0.02, 1)}–${fmt1(w * 0.1, 1)} мг/ч)${if (isProlonged || hasAki) " — осторожно, риск кумуляции!" else ""}.\n")
                            }
                            append("• Мониторинг по Пост. № 99: RASS через 15 мин, через 1 ч, далее каждые 4–6 ч + АД, ЭКГ, SpO₂, ЧСС, ЧД, кашлевой рефлекс.")
                        }
                        else -> buildString {
                            append("• Скрининг: CAM-ICU 2 раза в смену (при RASS ≥ −3; не оценивать при RASS −4/−5).\n")
                            append("• Профилактика (ABCDEF): адекватная анальгезия, лёгкая седация, устранение гипоксии/инфекции/задержки мочи, отмена бензодиазепинов, нормализация сна, ранняя мобилизация.\n")
                            append("• При гиперактивном делирии с угрозой безопасности: коррекция причин + дексмедетомидин (на ИВЛ) или короткий курс антипсихотика по показаниям под контролем QT.")
                        }
                    }
                    Text(txt, fontSize = 14.sp * cardScale, lineHeight = 20.5.sp * cardScale, color = MaterialTheme.colorScheme.onSurface)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(onClick = { onOpenCalculator("rass_sedation_scale") }, label = { Text("RASS", fontSize = 11.5.sp * cardScale) })
                        AssistChip(onClick = { onOpenCalculator("cam_icu_delirium") }, label = { Text("CAM-ICU", fontSize = 11.5.sp * cardScale) })
                        AssistChip(onClick = { onOpenCalculator("infusomat_calculator") }, label = { Text("Инфузомат", fontSize = 11.5.sp * cardScale) })
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { onOpenProtocolById("mz_199cdf2d19a2") }) { Text("№ 99", fontSize = 12.sp * cardScale) }
                    }
                }
            }
        }
    }
}

@Composable
private fun LabeledIosSelect(
    label: String,
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    cardScale: Float
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedPair = options.firstOrNull { it.first == selectedKey } ?: options.firstOrNull()
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = label,
            fontSize = 11.8.sp * cardScale,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        IosInlineDropdownSelector(
            items = options,
            selectedItem = selectedPair,
            itemLabel = { it.second },
            onSelect = {
                onSelect(it.first)
                expanded = false
            },
            expanded = expanded,
            onExpandedChange = { expanded = it },
            cardScale = cardScale,
            itemKey = { it.first }
        )
    }
}

@Composable
private fun CompactNumField(label: String, value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { s -> onValueChange(s.filter { it.isDigit() || it == '.' || it == ',' }) },
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.sp) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    )
}

@Composable
private fun CompactCheckRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, cardScale: Float) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange, modifier = Modifier.size(22.dp))
        Text(label, fontSize = 13.sp * cardScale, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
    }
}

private fun fmt1(v: Double, digits: Int): String = String.format(Locale("ru"), "%.${digits}f", v)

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
    val errorColor = MaterialTheme.colorScheme.error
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
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = primary, modifier = Modifier.size(16.dp))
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
                            if (item.traps.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = errorColor.copy(alpha = 0.08f),
                                    border = BorderStroke(0.7.dp, errorColor.copy(alpha = 0.3f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Default.Warning, contentDescription = null, tint = errorColor, modifier = Modifier.size(16.dp))
                                            Text("Ловушки", fontWeight = FontWeight.Bold, fontSize = 12.5.sp * cardScale, color = errorColor)
                                        }
                                        item.traps.forEach { t ->
                                            Text("• $t", fontSize = 12.8.sp * cardScale, lineHeight = 18.sp * cardScale, color = MaterialTheme.colorScheme.onSurface)
                                        }
                                    }
                                }
                            }
                            if (item.calcLinks.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 2.dp),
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
