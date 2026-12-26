package by.med.vncalculator

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AntibioticBuilderScreen(
    doseCalcState: DoseCalculatorUiState,
    cardScale: Float,
    onClose: () -> Unit,
    onOpenDoseCalc: () -> Unit = {}
) {
    val context = LocalContext.current
    val primary = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error

    val locusOptions = listOf(
        "cap" to "Внебольничная пневмония",
        "hap" to "Нозокомиальная / ВАП",
        "iai" to "Интраабдоминальная",
        "uti" to "ИМП / пиелонефрит",
        "ssti" to "Кожа / мягкие ткани / парапроктит",
        "cns" to "ЦНС / менингит",
        "sepsis" to "Сепсис / септ. шок",
        "fn" to "Фебрильная нейтропения"
    )
    val selectedLoci = remember { mutableStateListOf<String>() }

    var riskPriorAbx by remember { mutableStateOf(false) }
    var riskIcu by remember { mutableStateOf(false) }
    var riskMrsa by remember { mutableStateOf(false) }
    var riskEsbl by remember { mutableStateOf(false) }
    var riskPseudomonas by remember { mutableStateOf(false) }
    var needSourceControl by remember { mutableStateOf(false) }
    var allergyMode by remember { mutableIntStateOf(0) } // 0 нет, 1 нетяж. сыпь, 2 анафилаксия/SCAR

    val hasSepsis = "sepsis" in selectedLoci || riskIcu
    val hasCns = "cns" in selectedLoci
    val hasIai = "iai" in selectedLoci
    val hasSsti = "ssti" in selectedLoci
    val hasHap = "hap" in selectedLoci
    val hasFn = "fn" in selectedLoci
    val hasCap = "cap" in selectedLoci
    val hasUti = "uti" in selectedLoci
    val needAnaerobe = hasIai || hasSsti
    val needPseudo = riskPseudomonas || hasHap || hasFn || (hasSepsis && riskPriorAbx)
    val severeAllergy = allergyMode == 2

    val egfrNote = remember(doseCalcState.renalCalcMode, doseCalcState.scrText, doseCalcState.ageText, doseCalcState.weightText, doseCalcState.isFemale) {
        val cr = doseCalcState.scrText.replace(',', '.').toDoubleOrNull()
        val age = doseCalcState.ageText.replace(',', '.').toDoubleOrNull()
        val gfr = if (cr != null && age != null && cr > 0) calculateCkdEpi2021(cr, age, doseCalcState.isFemale) else null
        if (gfr != null) {
            "рСКФ ≈ ${gfr.toInt()} мл/мин/1,73 м²" + when {
                gfr < 30.0 -> " — ОБЯЗАТЕЛЬНА редукция доз β-лактамов/фторхинолонов/аминогликозидов!"
                gfr < 50.0 -> " — проверьте интервал введения (особенно меропенем, цефепим, ванкомицин)!"
                else -> " — стандартные дозы."
            }
        } else "СКФ не рассчитана — при ХБП/ОПП проверьте коррекцию в «СКФ и дозы»."
    }

    val recommendations = mutableListOf<String>()
    val incompatibilities = mutableListOf<String>()
    val actions = mutableListOf<String>()

    if (selectedLoci.isNotEmpty()) {
        // Базовый каркас
        when {
            severeAllergy -> {
                if (hasCns) {
                    recommendations.add("База (тяж. аллергия + ЦНС): ванкомицин + азтреонам (или хлорамфеникол / фторхинолон по чувствительности); обязательна консультация клин. фармаколога.")
                } else {
                    recommendations.add("База (тяж. аллергия на β-лактамы): респираторный фторхинолон (левофлоксацин/моксифлоксацин) или азтреонам ± аминогликозид.")
                }
                if (needAnaerobe) recommendations.add("Анаэробное перекрытие: метронидазол 500 мг в/в каждые 8 ч (или клиндамицин).")
                incompatibilities.add("Все пенициллины, цефалоспорины и карбапенемы исключены из-за риска анафилаксии / SCAR (до аллергообследования).")
            }
            hasCns -> {
                if (needPseudo || riskEsbl) {
                    recommendations.add("База (ЦНС + риск резистентности): меропенем 2 г в/в каждые 8 ч (продлённая инфузия 3–4 ч после нагрузочной дозы).")
                } else {
                    recommendations.add("База (ЦНС): цефтриаксон 2 г в/в каждые 12 ч + ванкомицин (при риске резистентного пневмококка/MRSA).")
                }
                incompatibilities.add("Цефазолин, макролиды, клиндамицин и аминогликозиды плохо проникают через ГЭБ — НЕ применять при менингите!")
            }
            needPseudo || riskEsbl || hasFn || (hasHap && riskPriorAbx) -> {
                if (riskEsbl || hasSepsis) {
                    recommendations.add("База (широкий спектр / антисинегнойный): меропенем 1–2 г в/в каждые 8 ч (продлённая инфузия 3–4 ч).")
                } else {
                    recommendations.add("База (антисинегнойный): пиперациллин/тазобактам 4,5 г в/в каждые 6–8 ч ИЛИ цефепим 2 г в/в каждые 8 ч (продлённая инфузия).")
                    if (needAnaerobe) recommendations.add("К цефепиму обязательно добавить метронидазол 500 мг в/в каждые 8 ч (у цефепима нет анаэробной активности).")
                }
                incompatibilities.add("Эртапенем НЕ активен против Pseudomonas aeruginosa и Acinetobacter spp. — не применять при нозокомиальных инфекциях/ОРИТ!")
                if (needAnaerobe) {
                    incompatibilities.add("Дублирование спектра: НЕ добавляйте метронидазол к меропенему или пиперациллин/тазобактаму (они уже перекрывают анаэробы).")
                }
            }
            hasIai || (hasSsti && needAnaerobe) -> {
                recommendations.add("База (интраабдоминальная / парапроктит): цефтриаксон 2 г в/в 1 р/сут + метронидазол 500 мг в/в каждые 8 ч ИЛИ амоксициллин/клавуланат 1,2 г в/в каждые 8 ч.")
            }
            hasCap -> {
                if (hasSepsis) {
                    recommendations.add("База (тяжёлая ВП): цефтриаксон 2 г в/в 1 р/сут + азитромицин 500 мг в/в 1 р/сут (или левофлоксацин).")
                } else {
                    recommendations.add("База (ВП): амоксициллин/клавуланат 1,2 г в/в (или 875/125 мг п/о) ИЛИ цефтриаксон 1–2 г/сут ± макролид.")
                }
            }
            hasUti -> {
                recommendations.add("База (ИМП / пиелонефрит): цефтриаксон 1–2 г/сут в/в ИЛИ ципрофлоксацин / левофлоксацин (по локальным данным резистентности).")
            }
            else -> {
                recommendations.add("База: амоксициллин/клавуланат или цефазолин / цефтриаксон в зависимости от тяжести и очага.")
            }
        }

        if (riskMrsa || (hasSsti && hasSepsis)) {
            recommendations.add("Анти-MRSA компонент: ванкомицин (нагрузка 25–30 мг/кг, далее 15 мг/кг каждые 12 ч) ИЛИ линезолид 600 мг в/в/п/о каждые 12 ч (предпочтителен при пневмонии и ОПП).")
            incompatibilities.add("Ванкомицин действует ТОЛЬКО на Гр+ флору — не использовать в монотерапии при подозрении на Гр− или смешанную инфекцию.")
        }
        if (allergyMode == 1) {
            incompatibilities.add("При нетяжёлой сыпи на пенициллины избегайте пенициллинов; цефалоспорины 3–4 поколения и карбапенемы обычно переносимы с наблюдением.")
        }

        actions.add("Забор посевов (кровь × 2, моча/мокрота/отделяемое очага) ДО первой дозы антибиотика (не задерживать > 45–60 мин при шоке).")
        if (needSourceControl || hasIai || hasSsti) actions.add("Обязательный контроль очага (Source Control): дренирование, вскрытие абсцесса, удаление инфицированного катетера.")
        if (hasSepsis) actions.add("При сепсисе/ОРИТ: введение первой дозы в течение 1 часа + продлённая инфузия β-лактамов (3–4 ч).")
        actions.add("Переоценка схемы через 48–72 часа (результаты посевов, деэскалация и критерии IVOS).")
    }

    val copyText = buildString {
        append("Подбор эмпирической АБТ (ориентир по Приказу МЗ РБ № 522)\n")
        append("Локализации: ${selectedLoci.mapNotNull { k -> locusOptions.firstOrNull { it.first == k }?.second }.joinToString(", ")}\n")
        append("Почки: $egfrNote\n\n")
        if (recommendations.isNotEmpty()) append("Рекомендации:\n" + recommendations.joinToString("\n") { "• $it" } + "\n\n")
        if (incompatibilities.isNotEmpty()) append("Несовместимо / исключено:\n" + incompatibilities.joinToString("\n") { "• $it" })
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Подбор схемы АБТ (№ 522)", fontWeight = FontWeight.Bold, fontSize = 16.sp * cardScale, color = primary)
                    Text("Мультивыбор очагов, рисков, аллергии и СКФ", fontSize = 11.8.sp * cardScale, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.Close, contentDescription = "Закрыть подбор")
                }
            }
        }

        item {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("1. Локализация / синдром (можно несколько)", fontWeight = FontWeight.Bold, fontSize = 13.5.sp * cardScale, color = primary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        locusOptions.forEach { (key, title) ->
                            val sel = key in selectedLoci
                            FilterChip(
                                selected = sel,
                                onClick = { if (sel) selectedLoci.remove(key) else selectedLoci.add(key) },
                                label = { Text(title, fontSize = 11.8.sp * cardScale) }
                            )
                        }
                    }
                }
            }
        }

        item {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("2. Резистентность и факторы риска", fontWeight = FontWeight.Bold, fontSize = 13.5.sp * cardScale, color = primary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(selected = riskPriorAbx, onClick = { riskPriorAbx = !riskPriorAbx }, label = { Text("АБТ / стац. < 90 дн", fontSize = 11.5.sp * cardScale) })
                        FilterChip(selected = riskIcu, onClick = { riskIcu = !riskIcu }, label = { Text("ОРИТ / ИВЛ", fontSize = 11.5.sp * cardScale) })
                        FilterChip(selected = riskMrsa, onClick = { riskMrsa = !riskMrsa }, label = { Text("Риск MRSA", fontSize = 11.5.sp * cardScale) })
                        FilterChip(selected = riskEsbl, onClick = { riskEsbl = !riskEsbl }, label = { Text("Риск БЛРС (ESBL)", fontSize = 11.5.sp * cardScale) })
                        FilterChip(selected = riskPseudomonas, onClick = { riskPseudomonas = !riskPseudomonas }, label = { Text("Риск P. aeruginosa", fontSize = 11.5.sp * cardScale) })
                        FilterChip(selected = needSourceControl, onClick = { needSourceControl = !needSourceControl }, label = { Text("Нужна санация очага", fontSize = 11.5.sp * cardScale) })
                    }
                }
            }
        }

        item {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("3. Аллергия на β-лактамы и почки", fontWeight = FontWeight.Bold, fontSize = 13.5.sp * cardScale, color = primary)
                    ClinicalSegmentedTrack(
                        options = listOf("Нет", "Сыпь", "Анафилаксия"),
                        selectedIndex = allergyMode,
                        onSelect = { allergyMode = it },
                        cardScale = cardScale
                    )
                    Text(egfrNote, fontSize = 12.2.sp * cardScale, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = onOpenDoseCalc, contentPadding = PaddingValues(0.dp)) {
                        Text("Открыть расчёт СКФ и доз АБ →", fontSize = 12.2.sp * cardScale)
                    }
                }
            }
        }

        if (selectedLoci.isNotEmpty()) {
            item {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f), border = BorderStroke(1.dp, primary.copy(alpha = 0.35f))) {
                    Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Рекомендуемая эмпирическая схема", fontWeight = FontWeight.Bold, fontSize = 14.8.sp * cardScale, color = primary)
                        recommendations.forEach { r ->
                            Text("• $r", fontSize = 13.8.sp * cardScale, lineHeight = 20.sp * cardScale, color = MaterialTheme.colorScheme.onSurface)
                        }
                        if (actions.isNotEmpty()) {
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Text("Обязательные действия", fontWeight = FontWeight.Bold, fontSize = 12.8.sp * cardScale, color = primary)
                            actions.forEach { a ->
                                Text("• $a", fontSize = 13.sp * cardScale, lineHeight = 18.5.sp * cardScale)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Схема АБТ", copyText))
                                Toast.makeText(context, "Схема скопирована", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Скопировать схему", fontSize = 12.5.sp * cardScale)
                        }
                    }
                }
            }

            if (incompatibilities.isNotEmpty()) {
                item {
                    Surface(shape = RoundedCornerShape(16.dp), color = errorColor.copy(alpha = 0.08f), border = BorderStroke(0.9.dp, errorColor.copy(alpha = 0.35f))) {
                        Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = errorColor, modifier = Modifier.size(18.dp))
                                Text("Несовместимо / Не рекомендуется", fontWeight = FontWeight.Bold, fontSize = 14.sp * cardScale, color = errorColor)
                            }
                            incompatibilities.forEach { inc ->
                                Text("• $inc", fontSize = 13.2.sp * cardScale, lineHeight = 19.sp * cardScale, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }
        }
    }
}
