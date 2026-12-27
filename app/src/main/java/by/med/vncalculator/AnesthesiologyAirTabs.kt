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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.max
import kotlin.math.pow

private fun fmtAir(v: Double, digits: Int): String = String.format(Locale("ru"), "%.${digits}f", v)

private fun pediatricVitalNorms(ageYears: Double): Triple<String, String, String> = when {
    ageYears < 1.0 / 12.0 -> Triple("ЧСС 100–160 • ЧД 30–60 • САД 65–85", "< 60 мм рт. ст.", "Miller 0 / 1")
    ageYears < 1.0 -> Triple("ЧСС 90–150 • ЧД 25–40 • САД 75–100", "< 70 мм рт. ст.", "Miller 1 / Mac 1")
    ageYears <= 5.0 -> Triple("ЧСС 80–130 • ЧД 20–30 • САД 85–110", "< ${70 + (2 * ageYears).toInt()} мм рт. ст.", "Mac 2 / Miller 2")
    ageYears <= 10.0 -> Triple("ЧСС 70–110 • ЧД 16–22 • САД 95–120", "< ${70 + (2 * ageYears).toInt()} мм рт. ст.", "Mac 2–3")
    else -> Triple("ЧСС 60–100 • ЧД 12–18 • САД 105–130", "< 90 мм рт. ст.", "Mac 3–4")
}

private fun pediatricLmaAndBlade(weightKg: Double): Pair<String, String> = when {
    weightKg < 5.0 -> "LMA/i-gel № 1 (до 4 мл)" to "Прямой Miller 0 (недонош. 00) или 1"
    weightKg < 10.0 -> "LMA/i-gel № 1,5 (до 7 мл)" to "Прямой Miller 1 или Mac 1"
    weightKg < 20.0 -> "LMA/i-gel № 2 (до 10 мл)" to "Mac 2 (или Miller 2)"
    weightKg < 30.0 -> "LMA/i-gel № 2,5 (до 14 мл)" to "Mac 2"
    weightKg < 50.0 -> "LMA/i-gel № 3 (до 20 мл)" to "Mac 3"
    weightKg <= 70.0 -> "LMA/i-gel № 4 (до 30 мл)" to "Mac 3"
    else -> "LMA/i-gel № 5 (до 40 мл)" to "Mac 3–4"
}

private fun hollidaySegar421(w: Double): Double = when {
    w <= 10.0 -> w * 4.0
    w <= 20.0 -> 40.0 + (w - 10.0) * 2.0
    else -> 60.0 + (w - 20.0) * 1.0
}

@Composable
private fun AirSummaryAccordion(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    cardScale: Float,
    content: @Composable ColumnScope.() -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            0.8.dp,
            if (expanded) primary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle() }
                    .padding(horizontal = 13.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp * cardScale, color = MaterialTheme.colorScheme.onSurface)
                    if (subtitle.isNotBlank()) {
                        Text(subtitle, fontSize = 11.5.sp * cardScale, color = primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = if (expanded) primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 13.dp, end = 13.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    content = content
                )
            }
        }
    }
}

@Composable
internal fun FormattedClinicalLines(
    text: String,
    cardScale: Float,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    val primary = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val err = MaterialTheme.colorScheme.error
    val tert = MaterialTheme.colorScheme.tertiary
    val lines = remember(text) { text.lines().map { it.trim() }.filter { it.isNotEmpty() } }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        lines.forEach { raw ->
            val clean = raw.removePrefix("•").trim()
            val colonIdx = clean.indexOf(':')
            val isLabeled = colonIdx in 2..40 && !clean.substring(0, colonIdx).contains("http")
            val styled = if (isLabeled) {
                buildAnnotatedString {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold, color = accentColor))
                    append(clean.substring(0, colonIdx + 1))
                    pop()
                    append(" ")
                    append(formatClinicalText(clean.substring(colonIdx + 1).trim(), primary, muted, err, tert))
                }
            } else {
                formatClinicalText(clean, primary, muted, err, tert)
            }
            Text(
                text = styled,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.2.sp * cardScale,
                    lineHeight = 20.5.sp * cardScale
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun AirMetricPill(label: String, value: String, cardScale: Float, isAlert: Boolean = false) {
    val accent = if (isAlert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = if (isAlert) 0.12f else 0.09f),
        border = BorderStroke(0.7.dp, accent.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, fontSize = 11.2.sp * cardScale, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontSize = 12.6.sp * cardScale, fontWeight = FontWeight.Bold, color = accent)
        }
    }
}

@Composable
private fun AirCompactNumField(label: String, value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    IosLabeledDecimalInputField(
        label = label,
        value = value,
        onValueChange = { s -> onValueChange(s.filter { it.isDigit() || it == '.' || it == ',' || it == '-' }) },
        modifier = modifier
    )
}

@Composable
private fun AirCompactCheckRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, cardScale: Float) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(label, fontSize = 13.2.sp * cardScale, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun AirLabeledIosSelect(
    label: String,
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    cardScale: Float
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedPair = options.firstOrNull { it.first == selectedKey } ?: options.firstOrNull()
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, fontSize = 11.8.sp * cardScale, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PreopUnifiedAssessmentTab(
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
    var pltText by remember { mutableStateOf("") }
    var isPregnant by remember { mutableStateOf(false) }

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

    // Базовая терапия (отмена/продолжение)
    var medSglt2 by remember { mutableStateOf(false) }
    var medGlp1 by remember { mutableStateOf(false) }
    var medAcei by remember { mutableStateOf(false) }
    var medBeta by remember { mutableStateOf(false) }
    var medMetformin by remember { mutableStateOf(false) }
    var medSteroid by remember { mutableStateOf(false) }

    var expandedBlock by remember { mutableStateOf<String?>("airway") }

    val age = ageText.replace(',', '.').toDoubleOrNull()
    val weight = weightText.replace(',', '.').toDoubleOrNull()
    val height = heightText.replace(',', '.').toDoubleOrNull()
    val hb = hbText.replace(',', '.').toDoubleOrNull()
    val ht = htText.replace(',', '.').toDoubleOrNull() ?: hb?.let { it * 0.3 }
    val cr = crText.replace(',', '.').toDoubleOrNull()
    val plt = pltText.replace(',', '.').toDoubleOrNull()
    val isChild = age != null && age < 18.0

    val bmi = if (weight != null && height != null && height > 0) weight / (height / 100.0).pow(2) else null
    val ibw = if (height != null && height > 0) max(30.0, (if (isFemale) 45.5 else 50.0) + 0.91 * (height - 152.4)) else null
    val lbw = if (weight != null && bmi != null && bmi > 0) {
        if (isFemale) (9270.0 * weight) / (8780.0 + 244.0 * bmi)
        else (9270.0 * weight) / (6680.0 + 216.0 * bmi)
    } else weight
    val abw = if (weight != null && ibw != null && weight > ibw) ibw + 0.4 * (weight - ibw) else weight
    val isObese = bmi != null && bmi >= 30.0

    val crCl = if (!isChild && age != null && weight != null && cr != null && cr > 0) {
        val k = if (isFemale) 0.85 else 1.0
        ((140.0 - age) * weight * k) / (0.814 * cr)
    } else null

    val ebvK = when {
        age != null && age < 1.0 / 12.0 -> 85.0
        age != null && age < 1.0 -> 80.0
        age != null && age < 14.0 -> 75.0
        isFemale -> 65.0
        else -> 70.0
    }
    val bv = if (weight != null) weight * ebvK else null
    val abl = if (bv != null && ht != null && ht > 24.0) bv * (ht - 24.0) / ((ht + 24.0) / 2.0) else null
    val maint421 = weight?.let { hollidaySegar421(it) }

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

    val alerts = buildList {
        if (difficultRisk) add("Риск трудных ДП (Mallampati $mallampati / ограничение рта или шеи) — подготовьте видеоларингоскоп и ЛМА.")
        if (plt != null && plt < 50.0) add("Критическая тромбоцитопения (${fmtAir(plt, 0)}×10⁹/л) — нейроаксиальный блок ПРОТИВОПОКАЗАН!")
        else if (plt != null && plt < 75.0 && (isPregnant || isFemale)) add("Пограничные тромбоциты (${fmtAir(plt, 0)}×10⁹/л) — высокий риск спинальной гематомы; предпочтите однократную СМА иглой pencil-point.")
        if (medSglt2) add("иНГЛТ-2: отмена за 3–4 дня (72–96 ч) — риск эугликемического кетоацидоза!")
        if (medGlp1) add("аГПП-1: риск аспирации (полный желудок) — еженедельные отмена за 7 дн, ежедневные — в день операции / RSI.")
        if (!isChild && stopBang >= 5) add("Высокий риск ОАС (STOP-BANG $stopBang/8) — осторожность с опиоидами, мониторинг SpO₂.")
        if (!isChild && rcriScore >= 2) add("Повышенный кардиальный риск (RCRI $rcriScore) — < 4 METs: ЭхоКГ/тропонин, не начинать β-блокаторы в день операции.")
        if (suxAllergy) add("Сукцинилхолин исключён — при RSI используйте рокуроний 1,0–1,2 мг/кг.")
        if (weight != null && weight >= 120.0) add("Вес ≥ 120 кг: доза цефазолина для ПАП увеличивается с 2,0 г до 3,0 г в/в!")
    }

    val airwayText = if (isChild && age != null) {
        val uncuffed = (age / 4.0 + 4.0).coerceAtMost(8.0)
        val cuffed = (age / 4.0 + 3.5).coerceAtMost(if (isFemale) 7.5 else 8.0)
        val depthOral = if (age >= 2.0) age / 2.0 + 12.0 else cuffed * 3.0
        val (lma, blade) = pediatricLmaAndBlade(weight ?: 15.0)
        val (vitals, hypo, _) = pediatricVitalNorms(age)
        "Режим: Педиатрический (${fmtAir(age, if (age < 2) 1 else 0)} лет)\n" +
            "ЭТТ без манжеты: ${fmtAir(uncuffed - 0.5, 1)} / ${fmtAir(uncuffed, 1)} / ${fmtAir(uncuffed + 0.5, 1)} мм\n" +
            "ЭТТ с манжетой: ${fmtAir(cuffed - 0.5, 1)} / ${fmtAir(cuffed, 1)} / ${fmtAir(cuffed + 0.5, 1)} мм\n" +
            "Глубина фиксации: ~${fmtAir(depthOral, 1)} см (орально) • $lma\n" +
            "Клинок ларингоскопа: $blade\n" +
            "Нормы по возрасту: $vitals\nПорог гипотензии: САД $hypo"
    } else {
        val ett = if (isFemale) "7,0–7,5 мм" else "7,5–8,0 мм"
        val (lma, blade) = pediatricLmaAndBlade(weight ?: 75.0)
        "ЭТТ (ориентир): $ett • $lma • Клинок: $blade\n" +
            "Оценка ТДП: Mallampati $mallampati${if (difficultRisk) " — ПОВЫШЕННЫЙ РИСК" else " — стандартный риск"}\n" +
            "При затруднении: план A (≤ 3 попыток) → план B (ЛМА 2 пок.) → план C (4 руки) → план D (CICO)."
    }

    val drugsText = if (weight == null) {
        "Укажите массу тела пациента выше для расчёта доз индукции и антибиотикопрофилактики."
    } else {
        val wProp = if (isObese && lbw != null) lbw else weight
        val wMaint = if (isObese && abw != null) abw else weight
        val wRoc = if (isObese && ibw != null) ibw else weight
        val cefDose = if (weight >= 120.0) "3,0 г в/в (вес ≥ 120 кг!)" else if (isChild) "${fmtAir(minOf(weight * 30.0, 2000.0), 0)} мг (30 мг/кг)" else "2,0 г в/в"
        val scalarNote = if (isObese) " [Ожирение: ИМТ ${fmtAir(bmi!!, 1)} → LBW ${fmtAir(wProp, 1)} / IBW ${fmtAir(wRoc, 1)} / ABW ${fmtAir(wMaint, 1)} кг]" else ""
        "Пропофол индукция (LBW): ${fmtAir(wProp * 1.5, 0)}–${fmtAir(wProp * 2.5, 0)} мг (пожилые 1–1,5 мг/кг)$scalarNote\n" +
            "Пропофол поддержание (ABW): ${fmtAir(wMaint * 4.0, 0)}–${fmtAir(wMaint * 8.0, 0)} мг/ч\n" +
            "Фентанил (LBW): ${fmtAir(wProp * 1.5, 0)}–${fmtAir(wProp * 3.0, 0)} мкг\n" +
            "Кетамин (альтернатива при шоке): ${fmtAir(wProp * 1.0, 0)}–${fmtAir(wProp * 2.0, 0)} мг\n" +
            "Рокуроний (IBW): ${fmtAir(wRoc * 0.6, 0)} мг (RSI 1,2 мг/кг: ${fmtAir(wRoc * 1.2, 0)} мг)\n" +
            (if (!suxAllergy) "Суксаметоний (TBW): ${fmtAir(minOf(weight * 1.5, 200.0), 0)} мг (макс. 150–200 мг)\n" else "") +
            "Сугаммадекс (ABW): ${fmtAir(wMaint * 2.0, 0)}–${fmtAir(wMaint * 4.0, 0)} мг (CICO 16 мг/кг: ${fmtAir(wMaint * 16.0, 0)} мг)\n" +
            "Цефазолин ПАП (за 30–60 мин до разреза): $cefDose; повтор через 4 ч или при кровопотере > 1500 мл."
    }

    val fluidText = buildString {
        if (maint421 != null) append("Базовая потребность (правило 4–2–1): ${fmtAir(maint421, 0)} мл/ч\n")
        if (isChild && weight != null) {
            append("3-е пространство: малая ${fmtAir(weight * 1.5, 0)} • средняя ${fmtAir(weight * 4.0, 0)} • обширная ${fmtAir(weight * 8.0, 0)} мл/ч\n")
            append("Голодание: прозрачные жидкости — взрослые 2 ч (Пост. № 57), дети 1 ч (ESAIC) / 2 ч по локальному протоколу; твёрдая пища и молоко ≥ 6 ч (Пост. № 57, п. 32). При длительном > 4 ч — 50% / 25% / 25%.\n")
        }
        if (bv != null) append("ОЦК (${fmtAir(ebvK, 0)} мл/кг): ${fmtAir(bv, 0)} мл")
        if (abl != null) append(" • ABL (до Ht 24%): ${fmtAir(abl, 0)} мл")
        if (bv != null) append("\n")
        if (crCl != null) append("Клиренс креатинина (Cockcroft–Gault): ${fmtAir(crCl, 0)} мл/мин\n")
        if (isChild && weight != null && hb != null && hb < 90.0) {
            val vol = weight * (90.0 - hb) * 0.4
            append("Ориентир трансфузии ЭВ (до Hb 90 г/л): ~${fmtAir(vol, 0)} мл")
        }
    }.ifBlank { "Укажите вес, рост и Hb/Ht для расчёта ОЦК, ABL и инфузионной программы." }

    val medsText = buildList {
        add("ASA: $asaClass${if (isEmergency) "E" else ""} • МНОАР: ${fmtAir(mnoarScore, 1)} б. ($mnoarGrade)")
        if (!isChild) add("STOP-BANG: $stopBang/8 • RCRI (Ли): $rcriScore/6")
        if (plt != null) add("Тромбоциты: ${fmtAir(plt, 0)}×10⁹/л → ${if (plt >= 75) "нейроаксиальный блок безопасен" else if (plt >= 50) "погранично (риск гематомы)" else "нейроаксиальный блок ПРОТИВОПОКАЗАН"}")
        if (medSglt2) add("• иНГЛТ-2: отмена за 3–4 дня (кетоацидоз).")
        if (medGlp1) add("• аГПП-1: еженедельные за 7 дн, ежедневные — в день опер. (УЗИ желудка / RSI).")
        if (medAcei) add("• иАПФ/БРА: при АГ пропустить за 24 ч; при ХСН с низкой ФВ — продолжить.")
        if (medBeta) add("• β-блокаторы: ПРОДОЛЖИТЬ (включая утро операции).")
        if (medMetformin) add("• Метформин: при СКФ ≥ 60 — в день опер.; СКФ 30–59 или контраст — за 48 ч.")
        if (medSteroid) add("• ГКС (> 5 мг преднизолона > 3 нед): продолжить + стресс-доза гидрокортизона 25–100 мг в/в.")
    }.joinToString("\n")

    val fullSummary = buildString {
        append("Предоперационный осмотр (Пост. МЗ РБ № 57)\n")
        append("Пол: ${if (isFemale) "Женский" else "Мужской"}")
        age?.let { append(" • Возраст: ${fmtAir(it, if (it < 2) 1 else 0)} лет") }
        weight?.let { append(" • Вес: ${fmtAir(it, 1)} кг") }
        height?.let { append(" • Рост: ${fmtAir(it, 0)} см") }
        bmi?.let { append(" • ИМТ: ${fmtAir(it, 1)}") }
        append("\n")
        append("Профиль: ${if (isChild) "Ребёнок (< 18 лет)" else "Взрослый"}")
        if (isPregnant) append(" • Акушерство")
        append("\n")
        append("ASA $asaClass${if (isEmergency) "E" else ""} • МНОАР ${fmtAir(mnoarScore, 1)} б. ($mnoarGrade)")
        if (!isChild) append(" • STOP-BANG $stopBang/8 • RCRI $rcriScore/6")
        append("\n")
        if (alerts.isNotEmpty()) {
            append("\nТревоги:\n")
            alerts.forEach { append("• $it\n") }
        }
        append("\nДыхательные пути и мониторинг:\n$airwayText\n")
        append("\nПрепараты, дозы и ПАП:\n$drugsText\n")
        append("\nИнфузия, ОЦК и допустимая кровопотеря:\n$fluidText\n")
        append("\nРиски, нейроаксиальный блок и отмена терапии:\n$medsText")
    }.trim()

    val primary = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error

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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Пациент и анализы", fontWeight = FontWeight.Bold, fontSize = 14.sp * cardScale, color = primary)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        ) {
                            Text(
                                text = if (isChild) "Ребёнок (< 18 лет)" else "Взрослый",
                                fontSize = 11.sp * cardScale,
                                fontWeight = FontWeight.SemiBold,
                                color = primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    ClinicalSegmentedTrack(
                        options = listOf("Мужской", "Женский"),
                        selectedIndex = if (isFemale) 1 else 0,
                        onSelect = { idx ->
                            val fem = idx == 1
                            isFemale = fem
                            if (!fem) isPregnant = false
                            sharedState.setIndicator("sex", if (fem) "female" else "male", "", IndicatorSource.MANUAL, db)
                        },
                        cardScale = cardScale
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AirCompactNumField("Возраст, лет", ageText, {
                            ageText = it
                            if (it.isNotBlank()) sharedState.setIndicator("age_years", it, "лет", IndicatorSource.MANUAL, db)
                        }, Modifier.weight(1f))
                        AirCompactNumField("Вес, кг", weightText, {
                            weightText = it
                            if (it.isNotBlank()) sharedState.setIndicator("weight_kg", it, "кг", IndicatorSource.MANUAL, db)
                        }, Modifier.weight(1f))
                        AirCompactNumField("Рост, см", heightText, {
                            heightText = it
                            if (it.isNotBlank()) sharedState.setIndicator("height_cm", it, "см", IndicatorSource.MANUAL, db)
                        }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AirCompactNumField("Hb, г/л", hbText, { hbText = it }, Modifier.weight(1f))
                        AirCompactNumField("Ht, %", htText, { htText = it }, Modifier.weight(1f))
                        AirCompactNumField("Cr, мкмоль/л", crText, {
                            crText = it
                            if (it.isNotBlank()) sharedState.setIndicator("creatinine_serum", it, "umol_L", IndicatorSource.MANUAL, db)
                        }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        AirCompactNumField("Тромбоциты (×10⁹/л)", pltText, { pltText = it }, Modifier.weight(1f))
                        if (isFemale && !isChild) {
                            FilterChip(selected = isPregnant, onClick = { isPregnant = !isPregnant }, label = { Text("Акушерство", fontSize = 11.5.sp * cardScale) })
                        }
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
                    Text("ASA и МНОАР", fontWeight = FontWeight.Bold, fontSize = 14.sp * cardScale, color = primary)
                    AirLabeledIosSelect("Класс ASA", listOf("I" to "ASA I — здоров", "II" to "ASA II — лёгкое заболевание", "III" to "ASA III — тяжёлое", "IV" to "ASA IV — угроза жизни", "V" to "ASA V — критический"), asaClass, { asaClass = it }, cardScale)
                    AirLabeledIosSelect("Объём операции", listOf("0.5" to "0,5 — малая", "1.0" to "1,0 — средняя", "1.5" to "1,5 — обширная", "2.0" to "2,0 — сложная/кардио/нейро"), surgVolume, { surgVolume = it }, cardScale)
                    AirLabeledIosSelect("Характер анестезии", listOf("0.5" to "0,5 — местная", "1.0" to "1,0 — регионарная/СА/ЭА", "1.5" to "1,5 — общая в/в без релакс.", "2.0" to "2,0 — ЭТН / комбинированная", "2.5" to "2,5 — с ИК / однолёг. ИВЛ"), anesthType, { anesthType = it }, cardScale)
                    AirCompactCheckRow("Экстренная операция (+1 балл, E)", isEmergency, { isEmergency = it }, cardScale)
                }
            }
        }

        if (!isChild) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("STOP-BANG ($stopBang/8) • RCRI ($rcriScore/6)", fontWeight = FontWeight.Bold, fontSize = 14.sp * cardScale, color = primary)
                        AirCompactCheckRow("S — громкий храп", sbSnore, { sbSnore = it }, cardScale)
                        AirCompactCheckRow("T — усталость / сонливость днём", sbTired, { sbTired = it }, cardScale)
                        AirCompactCheckRow("O — остановки дыхания во сне", sbObserved, { sbObserved = it }, cardScale)
                        AirCompactCheckRow("P — АГ / лечение гипертонии", sbPressure, { sbPressure = it }, cardScale)
                        AirCompactCheckRow("N — окружность шеи > 40 см", sbNeckGt40, { sbNeckGt40 = it }, cardScale)
                        Text("Авто: B (ИМТ>35): ${if (sbBmi) "+" else "−"} • A (>50): ${if (sbAge) "+" else "−"} • G (муж.): ${if (sbMale) "+" else "−"}", fontSize = 11.8.sp * cardScale, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilterChip(selected = rcriIhd, onClick = { rcriIhd = !rcriIhd }, label = { Text("ИБС / ИМ", fontSize = 11.5.sp * cardScale) })
                            FilterChip(selected = rcriHf, onClick = { rcriHf = !rcriHf }, label = { Text("ХСН", fontSize = 11.5.sp * cardScale) })
                            FilterChip(selected = rcriCva, onClick = { rcriCva = !rcriCva }, label = { Text("ОНМК / ТИА", fontSize = 11.5.sp * cardScale) })
                            FilterChip(selected = rcriDm, onClick = { rcriDm = !rcriDm }, label = { Text("СД + инсулин", fontSize = 11.5.sp * cardScale) })
                            FilterChip(selected = rcriCr, onClick = { rcriCr = !rcriCr }, label = { Text("Cr > 176", fontSize = 11.5.sp * cardScale) })
                            FilterChip(selected = rcriHighSurg, onClick = { rcriHighSurg = !rcriHighSurg }, label = { Text("Выс. риск опер.", fontSize = 11.5.sp * cardScale) })
                        }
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
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Дыхательные пути и базовая терапия", fontWeight = FontWeight.Bold, fontSize = 14.sp * cardScale, color = primary)
                    AirLabeledIosSelect("Mallampati", listOf("I" to "I — виден полностью зев и язычок", "II" to "II — частично язычок", "III" to "III — основание язычка", "IV" to "IV — только твёрдое нёбо"), mallampati, { mallampati = it }, cardScale)
                    AirCompactCheckRow("Ограничено открывание рта (< 3–4 см)", mouthLimited, { mouthLimited = it }, cardScale)
                    AirCompactCheckRow("Ограничена подвижность шеи", neckLimited, { neckLimited = it }, cardScale)
                    AirCompactCheckRow("Аллергия / противопоказания к сукцинилхолину", suxAllergy, { suxAllergy = it }, cardScale)
                    Text("Принимаемые препараты:", fontSize = 12.sp * cardScale, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(selected = medSglt2, onClick = { medSglt2 = !medSglt2 }, label = { Text("иНГЛТ-2", fontSize = 11.5.sp * cardScale) })
                        FilterChip(selected = medGlp1, onClick = { medGlp1 = !medGlp1 }, label = { Text("аГПП-1", fontSize = 11.5.sp * cardScale) })
                        FilterChip(selected = medAcei, onClick = { medAcei = !medAcei }, label = { Text("иАПФ/БРА", fontSize = 11.5.sp * cardScale) })
                        FilterChip(selected = medBeta, onClick = { medBeta = !medBeta }, label = { Text("β-блокаторы", fontSize = 11.5.sp * cardScale) })
                        FilterChip(selected = medMetformin, onClick = { medMetformin = !medMetformin }, label = { Text("Метформин", fontSize = 11.5.sp * cardScale) })
                        FilterChip(selected = medSteroid, onClick = { medSteroid = !medSteroid }, label = { Text("ГКС > 5 мг", fontSize = 11.5.sp * cardScale) })
                    }
                }
            }
        }

        // Всегда открытая сводка тревог и ключевых цифр
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                border = BorderStroke(1.dp, primary.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Сводка тревог и ключевых цифр", fontWeight = FontWeight.Bold, fontSize = 15.sp * cardScale, color = primary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AirMetricPill("ASA", "$asaClass${if (isEmergency) "E" else ""}", cardScale, isAlert = asaClass in listOf("IV", "V"))
                        AirMetricPill("МНОАР", "${fmtAir(mnoarScore, 1)} б. ($mnoarGrade)", cardScale, isAlert = mnoarScore >= 5.5)
                        if (!isChild) {
                            AirMetricPill("STOP-BANG", "$stopBang/8", cardScale, isAlert = stopBang >= 5)
                            AirMetricPill("RCRI", "$rcriScore/6", cardScale, isAlert = rcriScore >= 2)
                        } else {
                            AirMetricPill("Профиль", "Ребёнок", cardScale)
                        }
                        bmi?.let { AirMetricPill("ИМТ", fmtAir(it, 1), cardScale, isAlert = it >= 35.0) }
                        abl?.let { AirMetricPill("ABL", "${fmtAir(it, 0)} мл", cardScale) }
                    }
                    alerts.forEach { a ->
                        Surface(shape = RoundedCornerShape(10.dp), color = errorColor.copy(alpha = 0.10f), border = BorderStroke(0.6.dp, errorColor.copy(alpha = 0.3f))) {
                            Row(modifier = Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = errorColor, modifier = Modifier.size(16.dp))
                                Text(a, fontSize = 12.6.sp * cardScale, color = errorColor)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { onOpenProtocolById("mz_9ff40b6e75d5") }) {
                            Text("Протокол", fontSize = 12.5.sp * cardScale)
                        }
                    }
                }
            }
        }

        // 4 iOS-аккордеона
        item {
            AirSummaryAccordion(
                title = "Дыхательные пути и мониторинг",
                subtitle = if (isChild) "ЭТТ ±0,5 • LMA • клинок • возрастные нормы" else "ЭТТ • LMA • Mallampati $mallampati",
                expanded = expandedBlock == "airway",
                onToggle = { expandedBlock = if (expandedBlock == "airway") null else "airway" },
                cardScale = cardScale
            ) {
                FormattedClinicalLines(airwayText, cardScale, primary)
            }
        }
        item {
            AirSummaryAccordion(
                title = "Препараты, дозы и ПАП",
                subtitle = if (isObese) "Матрица ожирения (LBW / IBW / ABW / TBW)" else "Индукция и цефазолин ПАП",
                expanded = expandedBlock == "drugs",
                onToggle = { expandedBlock = if (expandedBlock == "drugs") null else "drugs" },
                cardScale = cardScale
            ) {
                FormattedClinicalLines(drugsText, cardScale, primary)
            }
        }
        item {
            AirSummaryAccordion(
                title = "Инфузия, ОЦК и допустимая кровопотеря",
                subtitle = maint421?.let { "4–2–1: ${fmtAir(it, 0)} мл/ч" + (abl?.let { a -> " • ABL: ${fmtAir(a, 0)} мл" } ?: "") } ?: "Введите вес и Hb/Ht",
                expanded = expandedBlock == "fluid",
                onToggle = { expandedBlock = if (expandedBlock == "fluid") null else "fluid" },
                cardScale = cardScale
            ) {
                FormattedClinicalLines(fluidText, cardScale, primary)
            }
        }
        item {
            AirSummaryAccordion(
                title = "Риски, нейроаксиальный блок и отмена терапии",
                subtitle = "ASA/МНОАР • тромбоциты • базовая терапия",
                expanded = expandedBlock == "risks",
                onToggle = { expandedBlock = if (expandedBlock == "risks") null else "risks" },
                cardScale = cardScale
            ) {
                FormattedClinicalLines(medsText, cardScale, primary)
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Предоперационный осмотр", fullSummary))
                        Toast.makeText(context, "Вся сводка осмотра скопирована", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Скопировать всю сводку осмотра", fontSize = 13.5.sp * cardScale, fontWeight = FontWeight.SemiBold)
                }
                TextButton(
                    onClick = { onOpenProtocolById("mz_9ff40b6e75d5") },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Открыть клинический протокол (Постановление МЗ РБ № 57) →",
                        fontSize = 12.sp * cardScale
                    )
                }
                Text(
                    text = DOSE_DOCTOR_DISCLAIMER,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp * cardScale),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AirSummaryAccordion(
                    title = "Справка: поля ввода и формулы",
                    subtitle = "Расшифровка сокращений и методика расчётов",
                    expanded = expandedBlock == "help",
                    onToggle = { expandedBlock = if (expandedBlock == "help") null else "help" },
                    cardScale = cardScale
                ) {
                    FormattedClinicalLines(
                        "Поля ввода:\n" +
                            "• Возраст, пол, вес (кг), рост (см) — базовые антропометрические данные (синхронизируются с общей памятью расчётов).\n" +
                            "• ASA I–V / МНОАР — классы физического статуса и операционно-анестезиологического риска.\n" +
                            "• Mallampati, трудные ДП — оценка риска трудной интубации/вентиляции.\n" +
                            "• Тромбоциты и антикоагулянты — оценка возможности нейроаксиальной блокады.\n\n" +
                            "Формулы:\n" +
                            "• ИМТ = вес (кг) / рост (м)².\n" +
                            "• ОЦК: ~70 мл/кг (мужчины), ~65 мл/кг (женщины), 75–80 мл/кг (дети).\n" +
                            "• Допустимая кровопотеря (ABL) = ОЦК × (Hct_исх − Hct_доп) / Hct_исх.\n" +
                            "• Голодание: 6 ч твёрдая пища, 4 ч грудное молоко, 2 ч прозрачные жидкости.",
                        cardScale,
                        primary
                    )
                }
            }
        }
    }
}

class IcuQuickInputUiState {
    var initializedFromShared by mutableStateOf(false)
    var isFemale by mutableStateOf(false)
    var ageText by mutableStateOf("")
    var weightText by mutableStateOf("75")
    var heightText by mutableStateOf("175")
    var sbpText by mutableStateOf("")
    var dbpText by mutableStateOf("")
    var hrText by mutableStateOf("")
    var rrText by mutableStateOf("")
    var spo2Text by mutableStateOf("")
    var pao2Text by mutableStateOf("")
    var fio2Text by mutableStateOf("40")
    var tempText by mutableStateOf("36.8")
    var gcsText by mutableStateOf("15")
    var rassText by mutableStateOf("0")
    var diuText by mutableStateOf("")
    var crText by mutableStateOf("")
    var hbText by mutableStateOf("")
    var naText by mutableStateOf("")
    var kText by mutableStateOf("")
    var lacText by mutableStateOf("")
    var phText by mutableStateOf("")
    var hco3Text by mutableStateOf("")
    var showAbgCalc by mutableStateOf(false)
    var paco2Text by mutableStateOf("")
    var beText by mutableStateOf("")
    var clText by mutableStateOf("")
    var expandedBlock by mutableStateOf<String?>("ivl")

    fun syncInitialFromShared(sharedState: SharedIndicatorsState) {
        if (initializedFromShared) return
        initializedFromShared = true
        sharedState.entries["sex"]?.rawValue?.let { isFemale = it == "female" }
        sharedState.entries["age_years"]?.rawValue?.takeIf { it.isNotBlank() }?.let { ageText = it }
        sharedState.entries["weight_kg"]?.rawValue?.takeIf { it.isNotBlank() }?.let { weightText = it }
        sharedState.entries["height_cm"]?.rawValue?.takeIf { it.isNotBlank() }?.let { heightText = it }
        sharedState.entries["creatinine_serum"]?.rawValue?.takeIf { it.isNotBlank() }?.let { crText = it }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun IcuQuickInputTab(
    cardScale: Float,
    sharedState: SharedIndicatorsState,
    state: IcuQuickInputUiState = remember { IcuQuickInputUiState() },
    onOpenCalculator: (String) -> Unit,
    onOpenProtocolById: (String) -> Unit
) {
    val context = LocalContext.current
    val db = VnCalculatorEngine.medicalCalculatorsDb
    LaunchedEffect(Unit) { state.syncInitialFromShared(sharedState) }

    var isFemale by state::isFemale
    var ageText by state::ageText
    var weightText by state::weightText
    var heightText by state::heightText
    var sbpText by state::sbpText
    var dbpText by state::dbpText
    var hrText by state::hrText
    var rrText by state::rrText
    var spo2Text by state::spo2Text
    var pao2Text by state::pao2Text
    var fio2Text by state::fio2Text
    var tempText by state::tempText
    var gcsText by state::gcsText
    var rassText by state::rassText
    var diuText by state::diuText
    var crText by state::crText
    var hbText by state::hbText
    var naText by state::naText
    var kText by state::kText
    var lacText by state::lacText
    var phText by state::phText
    var hco3Text by state::hco3Text
    var showAbgCalc by state::showAbgCalc
    var paco2Text by state::paco2Text
    var beText by state::beText
    var clText by state::clText
    var expandedBlock by state::expandedBlock

    val age = ageText.replace(',', '.').toDoubleOrNull()
    val w = weightText.replace(',', '.').toDoubleOrNull()?.coerceIn(2.0, 250.0) ?: 75.0
    val h = heightText.replace(',', '.').toDoubleOrNull()?.coerceIn(45.0, 220.0) ?: 175.0
    val isChild = age != null && age < 18.0

    val sbp = sbpText.replace(',', '.').toDoubleOrNull()
    val dbp = dbpText.replace(',', '.').toDoubleOrNull()
    val hr = hrText.replace(',', '.').toDoubleOrNull()
    val rr = rrText.replace(',', '.').toDoubleOrNull()
    val spo2 = spo2Text.replace(',', '.').toDoubleOrNull()
    val pao2 = pao2Text.replace(',', '.').toDoubleOrNull()
    val fio2Pct = (fio2Text.replace(',', '.').toDoubleOrNull() ?: 40.0).coerceIn(21.0, 100.0)
    val temp = tempText.replace(',', '.').toDoubleOrNull()
    val gcs = gcsText.replace(',', '.').toIntOrNull()?.coerceIn(3, 15)
    val rass = rassText.replace(',', '.').toIntOrNull()?.coerceIn(-5, 4)
    val diu = diuText.replace(',', '.').toDoubleOrNull()
    val cr = crText.replace(',', '.').toDoubleOrNull()
    val hb = hbText.replace(',', '.').toDoubleOrNull()
    val na = naText.replace(',', '.').toDoubleOrNull()
    val k = kText.replace(',', '.').toDoubleOrNull()
    val lac = lacText.replace(',', '.').toDoubleOrNull()
    val ph = phText.replace(',', '.').toDoubleOrNull()
    val hco3 = hco3Text.replace(',', '.').toDoubleOrNull()
    val paco2 = paco2Text.replace(',', '.').toDoubleOrNull()
    val be = beText.replace(',', '.').toDoubleOrNull()
    val cl = clText.replace(',', '.').toDoubleOrNull()

    val map = if (sbp != null && dbp != null) (sbp + 2.0 * dbp) / 3.0 else null
    val shockIdx = if (hr != null && sbp != null && sbp > 0) hr / sbp else null
    val pf = if (pao2 != null) pao2 / (fio2Pct / 100.0) else null
    val sf = if (spo2 != null) spo2 / (fio2Pct / 100.0) else null
    val useActualWeightForVt = isChild || h < 152.0
    val pbw = if (useActualWeightForVt) w else max(35.0, (if (isFemale) 45.5 else 50.0) + 0.91 * (h - 152.4))
    val diuMlKgH = if (diu != null && w > 0) diu / 24.0 / w else null
    val crCl = if (!isChild && age != null && age < 130.0 && cr != null && cr > 0) {
        ((140.0 - age) * w * (if (isFemale) 0.85 else 1.0)) / (0.814 * cr)
    } else null
    val pedSchwartzGfr = if (isChild && cr != null && cr > 0) (36.5 * h) / cr else null

    val peep = when {
        fio2Pct <= 30 -> "5"
        fio2Pct <= 40 -> "5–8"
        fio2Pct <= 50 -> "8–10"
        fio2Pct <= 60 -> "10"
        fio2Pct <= 70 -> "10–14"
        fio2Pct <= 80 -> "14"
        fio2Pct <= 90 -> "14–18"
        else -> "18–24"
    }

    val alerts = buildList {
        if (map != null && map < 65.0 && !isChild) {
            add("Гипотензия: САД ${fmtAir(map, 0)} мм рт. ст. (< 65)\n• Болюс сбалансированного кристаллоида ${fmtAir(w * 10, 0)}–${fmtAir(w * 20, 0)} мл (10–20 мл/кг) под контролем ответа.\n• При рефрактерности — норадреналин 0,05–0,5 мкг/кг/мин (${fmtAir(w * 0.05, 1)}–${fmtAir(w * 0.5, 1)} мкг/мин), цель САД ≥ 65 мм рт. ст.")
        }
        if (shockIdx != null && shockIdx > 1.0) {
            add("Шок-индекс ${fmtAir(shockIdx, 2)} (> 1,0)\n• Высокий риск гиповолемии / кровопотери: 2 венозных доступа, группа крови/кросс-матч, лактат, FAST-УЗИ.")
        }
        if (pf != null && pf <= 200.0) {
            add("Гипоксемия: P/F = ${fmtAir(pf, 0)} (${if (pf <= 100) "тяжёлый ОРДС" else "умеренный ОРДС"})\n• Протективная ИВЛ: Vt 6 мл/кг = ${fmtAir(pbw * 6, 0)} мл, PEEP $peep см H₂O, Pplat ≤ 30, ΔP < 15 см H₂O; при P/F < 150 — прон-позиция.")
        }
        if (lac != null && lac > 2.0) {
            add("Гиперлактатемия: ${fmtAir(lac, 1)} ммоль/л${if (lac >= 4.0) " (тяжёлая гипоперфузия)" else ""}\n• Оценка перфузии и источника сепсиса/ишемии, контроль лактата в динамике через 2–4 ч (цель — клиренс ≥ 10–20%).")
        }
        if (k != null && k >= 5.5) {
            add("Гиперкалиемия K⁺ = ${fmtAir(k, 1)} ммоль/л\n• ЭКГ-мониторинг; при K⁺ ≥ 6,0 или изменениях ЭКГ: кальция глюконат 10% 10 мл в/в за 2–3 мин, затем инсулин 10 ЕД + глюкоза 40% 60 мл (или 10% 250 мл) в/в, сальбутамол небулайзер.")
        } else if (k != null && k < 3.0) {
            add("Гипокалиемия K⁺ = ${fmtAir(k, 1)} ммоль/л\n• ЭКГ-мониторинг; восполнение KCl (макс. скорость в периферию 10 ммоль/ч, в ЦВК 20 ммоль/ч), проверить и восполнить Mg²⁺.")
        }
        if (na != null && (na < 130.0 || na > 150.0)) {
            add("Диснатриемия Na⁺ = ${fmtAir(na, 0)} ммоль/л\n• Темп коррекции не быстрее 8–10 ммоль/л за 24 ч (профилактика осмотической демиелинизации / отёка мозга), контроль Na⁺ каждые 4–6 ч.")
        }
        if (ph != null && ph < 7.25) {
            add("Выраженная ацидемия: pH ${fmtAir(ph, 2)}\n• Оценить PaCO₂ и анионную разницу (лактат, кетоны, ОПП); NaHCO₃ показан только при тяжёлом метаболическом ацидозе (pH < 7,1–7,15) и адекватной вентиляции.")
        }
        if (diuMlKgH != null && diuMlKgH < 0.5) {
            add("Олигурия: ${fmtAir(diuMlKgH, 2)} мл/кг/ч (< 0,5)\n• Исключить обструкцию катетера, оценить волемию и САД, отменить нефротоксины, пересчитать дозы антибиотиков по СКФ.")
        }
        if (hb != null && hb < 70.0) {
            add("Тяжёлая анемия: Hb ${fmtAir(hb, 0)} г/л\n• Рассмотреть трансфузию эритроцитной массы (порог < 70 г/л, при ОКС/активном кровотечении < 80–90 г/л), поиск источника кровопотери.")
        }
        if (gcs != null && gcs <= 8) {
            add("Угнетение сознания: ШКГ $gcs (≤ 8)\n• Показана защита дыхательных путей (интубация трахеи), контроль гликемии, КТ головного мозга по показаниям.")
        }
    }

    val keyLine = buildList {
        map?.let { add("САД ${fmtAir(it, 0)}") }
        shockIdx?.let { add("ШИ ${fmtAir(it, 2)}") }
        pf?.let { add("P/F ${fmtAir(it, 0)}") }
        diuMlKgH?.let { add("Диурез ${fmtAir(it, 2)} мл/кг/ч") }
        crCl?.let { add("CrCl ${fmtAir(it, 0)}") }
        pedSchwartzGfr?.let { add("рСКФ ${fmtAir(it, 0)}") }
    }.joinToString(" • ").ifBlank { "Введите показатели выше — ключевые индексы рассчитаются автоматически." }

    val ivlSummaryText = (if (useActualWeightForVt) "Масса для расчёта Vt: ${fmtAir(pbw, 1)} кг\n" else "Должная масса (PBW): ${fmtAir(pbw, 1)} кг\n") +
        "Целевой Vt: 4 мл/кг = ${fmtAir(pbw * 4, 0)} • 6 мл/кг = ${fmtAir(pbw * 6, 0)} • 8 мл/кг = ${fmtAir(pbw * 8, 0)} мл\n" +
        "PEEP по ARDSNet (FiO₂ ${fmtAir(fio2Pct, 0)}%): $peep см H₂O\n" +
        (pf?.let { "Индекс P/F: ${fmtAir(it, 0)} мм рт. ст.\n" } ?: "") +
        (sf?.let { "Индекс S/F: ${fmtAir(it, 0)}\n" } ?: "") +
        "Цели безопасности: Pplat ≤ 30, ΔP < 15 см H₂O."

    val pedsHemoLine = if (isChild && age != null) {
        val (vitals, hypo, _) = pediatricVitalNorms(age)
        "Нормы для возраста: $vitals\nПорог гипотензии: САД $hypo\n"
    } else ""
    val hemoSummaryText = pedsHemoLine +
        "Норадреналин (1-я линия): 0,05–0,5 мкг/кг/мин (${fmtAir(w * 0.05, 1)}–${fmtAir(w * 0.5, 1)} мкг/мин)\n" +
        "Септический шок: болюс сбалансированного кристаллоида (ориентир до 30 мл/кг), посевы, антибиотик в 1-й час, контроль лактата."

    val renalSummaryText = "Базовая потребность: " + (if (isChild) "${fmtAir(hollidaySegar421(w), 0)} мл/ч (правило 4–2–1)" else "${fmtAir(w * 25.0, 0)} мл/сут (25 мл/кг)") + "\n" +
        (diuMlKgH?.let { "Диурез: ${fmtAir(it, 2)} мл/кг/ч (${if (it < 0.5) "олигурия!" else if (diu!! > 3000) "полиурия" else "норма"})\n" } ?: "") +
        (crCl?.let { "Клиренс креатинина (CG): ${fmtAir(it, 0)} мл/мин\n" } ?: "") +
        (pedSchwartzGfr?.let { "рСКФ (Schwartz): ${fmtAir(it, 0)} мл/мин/1,73 м²\n" } ?: "") +
        "Коррекция Na⁺: не быстрее 8–10 ммоль/л/сут.\n" +
        "Гиперкалиемия (≥ 6,0 или ЭКГ): глюконат Ca²⁺ 10% + инсулин/глюкоза."

    val sedationSummaryText = "Оптимальная цель: поверхностная седация RASS 0..−1 (оценка через 15 мин, 1 ч, далее каждые 4–6 ч).\n" +
        "Фентанил (инфузия): ${fmtAir(w * 0.5, 0)}–${fmtAir(w * 2.0, 0)} мкг/ч (0,5–2,0 мкг/кг/ч)\n" +
        "Пропофол: ${fmtAir(w * 0.5, 1)}–${fmtAir(w * 3.0, 1)} мг/ч • Дексмедетомидин: ${fmtAir(w * 0.2, 0)}–${fmtAir(w * 0.7, 0)} мкг/ч\n" +
        "Делирий: скрининг CAM-ICU 2 раза в смену (при RASS ≥ −3); избегать бензодиазепинов."

    val abgSummaryText = if (!showAbgCalc) "" else if (ph != null && paco2 != null && hco3 != null && paco2 > 0 && hco3 > 0) {
        buildString {
            val phCalc = 6.10 + kotlin.math.log10(hco3 / (0.03 * paco2))
            if (kotlin.math.abs(ph - phCalc) > 0.05) {
                append("⚠ Расхождение бланка КЩС: pH расч. = ${fmtAir(phCalc, 2)} (|Δ| > 0,05) — проверьте ввод.\n")
            }
            val primaryDisorder = when {
                ph < 7.35 && hco3 < 22 -> "Метаболический ацидоз"
                ph < 7.35 && paco2 > 45 -> "Респираторный ацидоз"
                ph > 7.45 && hco3 > 26 -> "Метаболический алкалоз"
                ph > 7.45 && paco2 < 35 -> "Респираторный алкалоз"
                else -> "pH в норме / компенсированное нарушение"
            }
            append("Первичное нарушение: $primaryDisorder (pH расч. ${fmtAir(phCalc, 2)}).\n")
            if (ph < 7.35 && hco3 < 22) {
                val exp = 1.5 * hco3 + 8.0
                append("Формула Винтера (ожид. PaCO₂): ${fmtAir(exp - 2, 0)}–${fmtAir(exp + 2, 0)} мм рт. ст.\n")
            }
            if (na != null && cl != null) {
                val ag = na - (cl + hco3)
                append("Анионная разница (АП): ${fmtAir(ag, 1)} ммоль/л (${if (ag > 12) "повышенная" else "нормальная"}).\n")
            }
            pf?.let {
                val ards = when { it < 100 -> "тяжёлая гипоксемия / ОРДС"; it < 200 -> "умеренный ОРДС"; it < 300 -> "лёгкая гипоксемия"; else -> "норма" }
                append("Респираторный индекс PaO₂/FiO₂: ${fmtAir(it, 0)} мм рт. ст. ($ards).\n")
            }
            if (pao2 != null) {
                val pAlv = (fio2Pct / 100.0) * 713.0 - (paco2 / 0.8)
                val aa = pAlv - pao2
                append("A–a градиент: ${fmtAir(aa, 0)} мм рт. ст.\n")
            }
            if (ph < 7.15 && hco3 < 22 && be != null && be < -5) {
                val mmol = 0.3 * w * kotlin.math.abs(be)
                append("NaHCO₃ (при pH < 7,15): ${fmtAir(mmol, 0)} ммоль (8,4%: ${fmtAir(mmol, 0)} мл; 4%: ${fmtAir(mmol * 2.1, 0)} мл) — ½ дозы в/в медленно под контролем КЩС и K⁺.")
            }
        }.trim()
    } else {
        "Введите pH, PaCO₂ и HCO₃⁻ для интерпретации КЩС и расчёта респираторного индекса."
    }

    val fullSummary = buildString {
        append("Быстрая оценка ОРИТ (Пост. МЗ РБ № 99, № 100)\n")
        append("Пол: ${if (isFemale) "Женский" else "Мужской"}")
        age?.let { append(" • Возраст: ${fmtAir(it, if (it < 2) 1 else 0)} лет") }
        append(" • Вес: ${fmtAir(w, 1)} кг • Рост: ${fmtAir(h, 0)} см\n")
        append("$keyLine\n")
        if (alerts.isNotEmpty()) {
            append("\nТревоги:\n")
            alerts.forEach { append("• $it\n") }
        }
        append("\nИВЛ и оксигенация:\n$ivlSummaryText\n")
        if (showAbgCalc && abgSummaryText.isNotBlank()) append("\nКЩС и газы крови:\n$abgSummaryText\n")
        append("\nГемодинамика и шок:\n$hemoSummaryText\n")
        append("\nИнфузия, электролиты и почки:\n$renalSummaryText\n")
        append("\nСедация и неврология:\n$sedationSummaryText")
    }.trim()

    val primary = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error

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
                    Text("Пациент", fontWeight = FontWeight.Bold, fontSize = 14.sp * cardScale, color = primary)
                    ClinicalSegmentedTrack(
                        options = listOf("Мужской", "Женский"),
                        selectedIndex = if (isFemale) 1 else 0,
                        onSelect = { idx ->
                            val fem = idx == 1
                            isFemale = fem
                            sharedState.setIndicator("sex", if (fem) "female" else "male", "", IndicatorSource.MANUAL, db)
                        },
                        cardScale = cardScale
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AirCompactNumField("Возраст, лет", ageText, {
                            ageText = it; if (it.isNotBlank()) sharedState.setIndicator("age_years", it, "лет", IndicatorSource.MANUAL, db)
                        }, Modifier.weight(1f))
                        AirCompactNumField("Вес, кг", weightText, {
                            weightText = it; if (it.isNotBlank()) sharedState.setIndicator("weight_kg", it, "кг", IndicatorSource.MANUAL, db)
                        }, Modifier.weight(1f))
                        AirCompactNumField("Рост, см", heightText, {
                            heightText = it; if (it.isNotBlank()) sharedState.setIndicator("height_cm", it, "см", IndicatorSource.MANUAL, db)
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
                    Text("Витальные параметры и ИВЛ", fontWeight = FontWeight.Bold, fontSize = 14.sp * cardScale, color = primary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AirCompactNumField("САД", sbpText, { sbpText = it }, Modifier.weight(1f))
                        AirCompactNumField("ДАД", dbpText, { dbpText = it }, Modifier.weight(1f))
                        AirCompactNumField("ЧСС", hrText, { hrText = it }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AirCompactNumField("ЧД", rrText, { rrText = it }, Modifier.weight(1f))
                        AirCompactNumField("SpO₂, %", spo2Text, { spo2Text = it }, Modifier.weight(1f))
                        AirCompactNumField("T°, °C", tempText, { tempText = it }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AirCompactNumField("PaO₂", pao2Text, { pao2Text = it }, Modifier.weight(1f))
                        AirCompactNumField("FiO₂, %", fio2Text, { fio2Text = it }, Modifier.weight(1f))
                        AirCompactNumField("ШКГ", gcsText, { gcsText = it }, Modifier.weight(1f))
                        AirCompactNumField("RASS", rassText, { rassText = it }, Modifier.weight(1f))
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
                    Text("Лаборатория и диурез", fontWeight = FontWeight.Bold, fontSize = 14.sp * cardScale, color = primary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AirCompactNumField("Диурез, мл/сут", diuText, { diuText = it }, Modifier.weight(1f))
                        AirCompactNumField("Cr, мкмоль/л", crText, {
                            crText = it; if (it.isNotBlank()) sharedState.setIndicator("creatinine_serum", it, "umol_L", IndicatorSource.MANUAL, db)
                        }, Modifier.weight(1f))
                        AirCompactNumField("Hb, г/л", hbText, { hbText = it }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AirCompactNumField("Na⁺", naText, { naText = it }, Modifier.weight(1f))
                        AirCompactNumField("K⁺", kText, { kText = it }, Modifier.weight(1f))
                        AirCompactNumField("Лактат", lacText, { lacText = it }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AirCompactNumField("pH", phText, { phText = it }, Modifier.weight(1f))
                        AirCompactNumField("HCO₃⁻", hco3Text, { hco3Text = it }, Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Расчёт КЩС и газов крови (опционально)",
                            fontSize = 12.6.sp * cardScale,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(checked = showAbgCalc, onCheckedChange = { showAbgCalc = it })
                    }
                    if (showAbgCalc) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AirCompactNumField("PaCO₂", paco2Text, { paco2Text = it }, Modifier.weight(1f))
                            AirCompactNumField("BE", beText, { beText = it }, Modifier.weight(1f))
                            AirCompactNumField("Cl⁻", clText, { clText = it }, Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                border = BorderStroke(1.dp, primary.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Сводка тревог и ключевых цифр ОРИТ", fontWeight = FontWeight.Bold, fontSize = 15.sp * cardScale, color = primary)
                    if (map == null && shockIdx == null && pf == null && diuMlKgH == null && crCl == null) {
                        Text(keyLine, fontSize = 13.sp * cardScale, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            map?.let { AirMetricPill("САД", fmtAir(it, 0), cardScale, isAlert = it < 65.0 && !isChild) }
                            shockIdx?.let { AirMetricPill("ШИ", fmtAir(it, 2), cardScale, isAlert = it > 1.0) }
                            pf?.let { AirMetricPill("P/F", fmtAir(it, 0), cardScale, isAlert = it <= 200.0) }
                            diuMlKgH?.let { AirMetricPill("Диурез", "${fmtAir(it, 2)} мл/кг/ч", cardScale, isAlert = it < 0.5) }
                            crCl?.let { AirMetricPill("CrCl", "${fmtAir(it, 0)} мл/мин", cardScale, isAlert = it < 50.0) }
                        }
                    }
                    alerts.forEach { a ->
                        Surface(shape = RoundedCornerShape(10.dp), color = errorColor.copy(alpha = 0.10f), border = BorderStroke(0.6.dp, errorColor.copy(alpha = 0.3f))) {
                            Row(modifier = Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = errorColor, modifier = Modifier.size(16.dp))
                                Text(a, fontSize = 12.6.sp * cardScale, color = errorColor)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { onOpenProtocolById("mz_038a30b36971") }) { Text("Протокол", fontSize = 12.sp * cardScale) }
                    }
                }
            }
        }

        item {
            AirSummaryAccordion(
                title = "ИВЛ и оксигенация",
                subtitle = "PBW ${fmtAir(pbw, 1)} кг • Vt 6 мл/кг = ${fmtAir(pbw * 6, 0)} мл • PEEP $peep",
                expanded = expandedBlock == "ivl",
                onToggle = { expandedBlock = if (expandedBlock == "ivl") null else "ivl" },
                cardScale = cardScale
            ) {
                FormattedClinicalLines(ivlSummaryText, cardScale, primary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(onClick = { onOpenCalculator("ivl_pbw_vt_peep") }, label = { Text("Параметры ИВЛ", fontSize = 11.5.sp * cardScale) })
                    AssistChip(onClick = { onOpenCalculator("oxygenation_indices_icu") }, label = { Text("Оксигенация", fontSize = 11.5.sp * cardScale) })
                }
            }
        }

        if (showAbgCalc) {
            item {
                AirSummaryAccordion(
                    title = "КЩС и газы крови",
                    subtitle = pf?.let { "Респ. индекс P/F ${fmtAir(it, 0)}" } ?: "Интерпретация КЩС, АП и A–a градиент",
                    expanded = expandedBlock == "abg",
                    onToggle = { expandedBlock = if (expandedBlock == "abg") null else "abg" },
                    cardScale = cardScale
                ) {
                    FormattedClinicalLines(abgSummaryText, cardScale, primary)
                    AssistChip(
                        onClick = { onOpenCalculator("abg_interpret") },
                        label = { Text("Открыть полный КЩС", fontSize = 11.5.sp * cardScale) }
                    )
                }
            }
        }

        item {
            AirSummaryAccordion(
                title = "Гемодинамика и шок",
                subtitle = (map?.let { "САД ${fmtAir(it, 0)}" } ?: "Целевое САД ≥ 65 мм рт. ст.") + (shockIdx?.let { " • ШИ ${fmtAir(it, 2)}" } ?: ""),
                expanded = expandedBlock == "hemo",
                onToggle = { expandedBlock = if (expandedBlock == "hemo") null else "hemo" },
                cardScale = cardScale
            ) {
                FormattedClinicalLines(hemoSummaryText, cardScale, primary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(onClick = { onOpenCalculator("infusomat_calculator") }, label = { Text("Инфузомат", fontSize = 11.5.sp * cardScale) })
                    AssistChip(onClick = { onOpenCalculator("fluid_bolus_shock_dehydration") }, label = { Text("Болюс при шоке", fontSize = 11.5.sp * cardScale) })
                }
            }
        }

        item {
            AirSummaryAccordion(
                title = "Инфузия, электролиты и почки",
                subtitle = if (isChild) "4–2–1: ${fmtAir(hollidaySegar421(w), 0)} мл/ч" else "База: ${fmtAir(w * 25.0, 0)} мл/сут" + (diuMlKgH?.let { " • ${fmtAir(it, 2)} мл/кг/ч" } ?: ""),
                expanded = expandedBlock == "renal",
                onToggle = { expandedBlock = if (expandedBlock == "renal") null else "renal" },
                cardScale = cardScale
            ) {
                FormattedClinicalLines(renalSummaryText, cardScale, primary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(onClick = { onOpenCalculator("fluid_icu_balance") }, label = { Text("Баланс", fontSize = 11.5.sp * cardScale) })
                    AssistChip(onClick = { onOpenCalculator("abg_interpret") }, label = { Text("КЩС", fontSize = 11.5.sp * cardScale) })
                    AssistChip(onClick = { onOpenCalculator("potassium_deficit_kcl") }, label = { Text("K⁺ / Na⁺", fontSize = 11.5.sp * cardScale) })
                }
            }
        }

        item {
            AirSummaryAccordion(
                title = "Седация и неврология",
                subtitle = "ШКГ ${gcs ?: "—"} • RASS ${rass ?: "—"} • мониторинг каждые 4–6 ч",
                expanded = expandedBlock == "sedation",
                onToggle = { expandedBlock = if (expandedBlock == "sedation") null else "sedation" },
                cardScale = cardScale
            ) {
                FormattedClinicalLines(sedationSummaryText, cardScale, primary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(onClick = { onOpenCalculator("rass_sedation_scale") }, label = { Text("RASS", fontSize = 11.5.sp * cardScale) })
                    AssistChip(onClick = { onOpenCalculator("cam_icu_delirium") }, label = { Text("CAM-ICU", fontSize = 11.5.sp * cardScale) })
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Сводка ОРИТ", fullSummary))
                        Toast.makeText(context, "Вся сводка ОРИТ скопирована", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Скопировать всю сводку ОРИТ", fontSize = 13.5.sp * cardScale, fontWeight = FontWeight.SemiBold)
                }
                Text(
                    text = DOSE_DOCTOR_DISCLAIMER,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp * cardScale),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AirSummaryAccordion(
                    title = "Справка: поля ввода и формулы",
                    subtitle = "Расшифровка сокращений и методика расчётов",
                    expanded = expandedBlock == "help",
                    onToggle = { expandedBlock = if (expandedBlock == "help") null else "help" },
                    cardScale = cardScale
                ) {
                    FormattedClinicalLines(
                        "Поля ввода:\n" +
                            "• САД/ДАД — систолическое и диастолическое АД (мм рт. ст.); ЧСС — частота пульса (/мин); ЧД — частота дыхания (/мин).\n" +
                            "• SpO₂ — сатурация (%), PaO₂ — парциальное напряжение O₂ (мм рт. ст.), FiO₂ — доля O₂ (%).\n" +
                            "• ШКГ (GCS 3–15), RASS (−5..+4), диурез (мл/сут), Cr (мкмоль/л), Hb (г/л), Na⁺/K⁺/Cl⁻/HCO₃⁻/лактат (ммоль/л), pH, PaCO₂ (мм рт. ст.), BE.\n\n" +
                            "Формулы:\n" +
                            "• САД средн. = (САД + 2×ДАД) / 3; Шок-индекс = ЧСС / САД.\n" +
                            "• Респираторный индекс = PaO₂ / FiO₂; S/F = SpO₂ / FiO₂.\n" +
                            "• PBW (Devine) у взрослых: 50 + 0,91×(рост−152,4) [муж] / 45,5 + 0,91×(рост−152,4) [жен]; у детей/росте < 152 см используется факт. масса тела.\n" +
                            "• Диурез = (мл/сут) / 24 / вес (мл/кг/ч); норма ≥ 0,5 мл/кг/ч.\n" +
                            "• CrCl (Кокрофт–Голт, взрослые) и рСКФ (Schwartz = 36,5×рост/Cr, дети).\n" +
                            "• Базовая потребность: 25 мл/кг/сут (взрослые) или правило 4–2–1 (дети).\n" +
                            "• КЩС: pH расч. = 6,10 + lg(HCO₃⁻ / (0,03×PaCO₂)); Винтер = 1,5×HCO₃⁻ + 8 ± 2; АП = Na⁺ − (Cl⁻ + HCO₃⁻); A–a = (FiO₂×713 − PaCO₂/0,8) − PaO₂.",
                        cardScale,
                        primary
                    )
                }
            }
        }
    }
}
