package by.med.vncalculator

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val ABX_AREA_OPTIONS: List<Pair<String, String>> = listOf(
    "cap" to "Внебольничная пневмония / Лёгкие",
    "hap" to "Нозокомиальная пневмония / ВАП",
    "ent" to "ЛОР / ЧЛХ (синусит, отит, ангина)",
    "iai" to "Живот / хирургия (перитонит, холецистит)",
    "uti" to "Мочевыводящие пути (цистит, пиелонефрит)",
    "gyn" to "Малый таз / гинекология (ВЗОМТ)",
    "ssti" to "Кожа, мягкие ткани, кости, парапроктит",
    "cns" to "ЦНС / менингит",
    "sepsis" to "Сепсис / септический шок",
    "fn" to "Фебрильная нейтропения",
    "gi" to "Кишечная инфекция / C. difficile"
)

internal data class AbxResistanceSummary(
    val genotype: String,
    val label: String,
    val possibleAbx: List<String>,
    val resistantTo: List<String>,
    val note: String
)

internal data class AbxSimplifiedResult(
    val firstLine: List<String>,
    val alternatives: List<String>,
    val resistance: List<AbxResistanceSummary>,
    val renalHints: List<Pair<String, String>>,
    val reserveDrugs: List<String>,
    val incompatibilities: List<String>,
    val actions: List<String>,
    val hospitalizationWarning: Boolean,
    val reserveIsPrimary: Boolean
)

private fun drugBaseStem(rawName: String): String =
    rawName.substringBefore("(").trim().lowercase()

private fun friendlyGenotypeLabel(genotype: String): String = when {
    genotype.equals("vanA", ignoreCase = true) -> "VRE — vanA (устойчив к ванкомицину и тейкопланину)"
    genotype.equals("vanB", ignoreCase = true) -> "VRE — vanB (устойчив к ванкомицину)"
    genotype.contains("mecA", ignoreCase = true) -> "MRSA — mecA/mecC (устойчив к β-лактамам)"
    genotype.equals("ampC", ignoreCase = true) -> "AmpC (устойчив к пенициллинам и цеф. III)"
    genotype.contains("CTX-M", ignoreCase = true) || genotype.contains("ESBL", ignoreCase = true) ->
        "БЛРС / ESBL (устойчив к цефтриаксону)"
    genotype.equals("KPC", ignoreCase = true) -> "KPC — карбапенемаза"
    genotype.contains("OXA-48", ignoreCase = true) -> "OXA-48 — карбапенемаза"
    genotype.contains("NDM", ignoreCase = true) -> "NDM / VIM / IMP — металло-β-лактамаза"
    else -> genotype
}

private fun fmtMgPerKg(mgPerKg: Double, weightKg: Double?, maxMg: Double? = null): String {
    if (weightKg == null || weightKg !in 1.0..300.0) return ""
    val calc = (mgPerKg * weightKg).coerceAtMost(maxMg ?: Double.MAX_VALUE)
    return " (≈ ${formatGramOrMg(calc)})"
}

internal fun buildSimplifiedAbxRegimen(
    db: AntibioticsKnowledgeBase,
    selectedAreas: List<String>,
    isPediatric: Boolean,
    isHospital: Boolean,
    riskIcu: Boolean,
    riskPriorAbx: Boolean,
    riskMrsa: Boolean,
    riskEsbl: Boolean,
    riskPseudo: Boolean,
    needSourceControl: Boolean,
    selectedGenotypes: List<String>,
    allergyMode: Int,
    gfr: Double?,
    useReservePrimary: Boolean = false,
    weightKg: Double? = null
): AbxSimplifiedResult {
    val firstLine = mutableListOf<String>()
    val alternatives = mutableListOf<String>()
    val incompatibilities = mutableListOf<String>()
    val actions = mutableListOf<String>()

    val hasCap = "cap" in selectedAreas
    val hasHap = "hap" in selectedAreas
    val hasEnt = "ent" in selectedAreas
    val hasIai = "iai" in selectedAreas
    val hasUti = "uti" in selectedAreas
    val hasGyn = "gyn" in selectedAreas
    val hasSsti = "ssti" in selectedAreas
    val hasCns = "cns" in selectedAreas
    val hasSepsis = "sepsis" in selectedAreas || riskIcu
    val hasFn = "fn" in selectedAreas
    val hasGi = "gi" in selectedAreas

    val needAnaerobe = hasIai || hasGyn || hasSsti
    val needPseudo = riskPseudo || hasHap || hasFn || (hasSepsis && riskPriorAbx)
    val hasAnyResistance = riskPriorAbx || riskMrsa || riskEsbl || riskPseudo || selectedGenotypes.isNotEmpty()
    val autoReservePrimary = hasSepsis || (selectedAreas.size >= 2 && hasAnyResistance)
    val effectiveReservePrimary = useReservePrimary || autoReservePrimary
    val needBroadEscalation = effectiveReservePrimary || needPseudo || riskEsbl || hasFn || (hasHap && riskPriorAbx)
    val severeAllergy = allergyMode == 2
    val hospitalizationWarning = !isHospital && (hasSepsis || hasCns || hasFn || hasHap || hasIai || riskIcu)

    val ceph3 = if (isPediatric) "цефотаксим 50 мг/кг${fmtMgPerKg(50.0, weightKg, 2000.0)} в/в каждые 6–8 ч (макс. 12 г/сут)" else "цефтриаксон 2 г в/в 1 р/сут"
    val ceph3Cns = if (isPediatric) "цефотаксим 50–75 мг/кг${fmtMgPerKg(50.0, weightKg, 3000.0)} в/в каждые 6 ч (макс. 12 г/сут)" else "цефтриаксон 2 г в/в каждые 12 ч"
    val metroIv = if (isPediatric) "метронидазол 7,5 мг/кг${fmtMgPerKg(7.5, weightKg, 500.0)} в/в каждые 8 ч" else "метронидазол 500 мг в/в каждые 8 ч"
    val vancIv = if (isPediatric) "ванкомицин 15 мг/кг${fmtMgPerKg(15.0, weightKg, 1000.0)} в/в каждые 6–8 ч (ТЛМ)" else "ванкомицин 25–30 мг/кг${fmtMgPerKg(25.0, weightKg, 3000.0)} нагрузка, далее 15 мг/кг${fmtMgPerKg(15.0, weightKg, 2000.0)} в/в каждые 12 ч"
    val linezolidDose = if (isPediatric) "линезолид 10 мг/кг${fmtMgPerKg(10.0, weightKg, 600.0)} в/в или п/о каждые 8 ч (< 12 лет) / каждые 12 ч (≥ 12 лет)" else "линезолид 600 мг в/в или п/о каждые 12 ч"
    val aztreonamIv = if (isPediatric) "азтреонам 30 мг/кг${fmtMgPerKg(30.0, weightKg, 2000.0)} в/в каждые 6–8 ч" else "азтреонам 1–2 г в/в каждые 8 ч"
    val amikacinIv = "амикацин 15 мг/кг${fmtMgPerKg(15.0, weightKg, 1500.0)} в/в 1 р/сут"
    val meroIv = if (isPediatric) "меропенем 20 мг/кг${fmtMgPerKg(20.0, weightKg, 1000.0)} в/в каждые 8 ч (при менингите/сепсисе 40 мг/кг${fmtMgPerKg(40.0, weightKg, 2000.0)} каждые 8 ч)" else "меропенем 1–2 г в/в каждые 8 ч (продлённая инфузия 3–4 ч)"
    val imipenemIv = if (isPediatric) "имипенем/циластатин 15–25 мг/кг${fmtMgPerKg(15.0, weightKg, 500.0)} в/в каждые 6 ч" else "имипенем/циластатин 500 мг в/в каждые 6 ч"
    val piptazoIv = if (isPediatric) "пиперациллин/тазобактам 100 мг/кг${fmtMgPerKg(100.0, weightKg, 4000.0)} (по пиперациллину) в/в каждые 6–8 ч" else "пиперациллин/тазобактам 4,5 г в/в каждые 6–8 ч (продлённая инфузия)"
    val cefepimeIv = if (isPediatric) "цефепим 50 мг/кг${fmtMgPerKg(50.0, weightKg, 2000.0)} в/в каждые 8–12 ч" else "цефепим 2 г в/в каждые 8 ч (продлённая инфузия)"
    val cefoperazoneSulbIv = if (isPediatric) "цефоперазон/сульбактам 40–80 мг/кг/сут${fmtMgPerKg(40.0, weightKg, 4000.0)} в/в в 2–3 введения" else "цефоперазон/сульбактам 2–4 г в/в каждые 12 ч"
    val amoxiclavIv = if (isPediatric) "амоксициллин/клавуланат 25–30 мг/кг${fmtMgPerKg(25.0, weightKg, 1200.0)} в/в каждые 8 ч" else "амоксициллин/клавуланат 1,2 г в/в каждые 8 ч"
    val amoxiclavPo = if (isPediatric) "амоксициллин/клавуланат 45–90 мг/кг/сут${fmtMgPerKg(45.0, weightKg, 2000.0)} п/о в 2–3 приёма" else "амоксициллин/клавуланат 875/125 мг п/о 2 р/сут"
    val clindaIv = if (isPediatric) "клиндамицин 10–13 мг/кг${fmtMgPerKg(10.0, weightKg, 600.0)} в/в каждые 8 ч" else "клиндамицин 600 мг в/в каждые 8 ч"
    val clindaPo = if (isPediatric) "клиндамицин 10 мг/кг${fmtMgPerKg(10.0, weightKg, 300.0)} п/о каждые 8 ч" else "клиндамицин 300 мг п/о 3 р/сут"
    val azithroPo = if (isPediatric) "азитромицин 10 мг/кг${fmtMgPerKg(10.0, weightKg, 500.0)} п/о 1 р/сут (3–5 дней)" else "азитромицин 500 мг п/о 1 р/сут (3 дня)"
    val clarithroPo = if (isPediatric) "кларитромицин 15 мг/кг/сут${fmtMgPerKg(15.0, weightKg, 1000.0)} п/о в 2 приёма" else "кларитромицин 500 мг п/о 2 р/сут"
    val cefuroximePo = if (isPediatric) "цефуроксим аксетил 20–30 мг/кг/сут${fmtMgPerKg(20.0, weightKg, 1000.0)} п/о в 2 приёма" else "цефуроксим аксетил 500 мг п/о 2 р/сут"
    val cefiximePo = if (isPediatric) "цефиксим 8 мг/кг/сут${fmtMgPerKg(8.0, weightKg, 400.0)} п/о в 1–2 приёма" else "цефиксим 400 мг п/о 1 р/сут"
    val vancPo = if (isPediatric) "ванкомицин 10 мг/кг${fmtMgPerKg(10.0, weightKg, 125.0)} п/о 4 р/сут 10 дней" else "ванкомицин 125 мг п/о 4 р/сут 10 дней"

    val reserveHintLine = if (needAnaerobe) {
        "Резерв (Прил. 4): $meroIv ИЛИ $piptazoIv ИЛИ $imipenemIv."
    } else {
        "Резерв (Прил. 4): $meroIv ИЛИ $cefepimeIv ИЛИ $imipenemIv."
    }

    if (hospitalizationWarning) {
        firstLine.add("⚠ Требуется госпитализация! Выбранное состояние (сепсис / ЦНС / ФН / ВАП / живот / ОРИТ) не ведётся амбулаторно — ниже приведены стационарные схемы.")
    }

    if (selectedAreas.isNotEmpty()) {
        if (severeAllergy) {
            when {
                hasCns -> {
                    firstLine.add("ЦНС (тяж. аллергия): $vancIv + $aztreonamIv; обязательна консультация клин. фармаколога / инфекциониста.")
                    alternatives.add(
                        if (isPediatric) "Альтернатива (ЦНС): $linezolidDose + $aztreonamIv (или хлорамфеникол 25 мг/кг в/в каждые 6 ч по чувствительности)."
                        else "Альтернатива (ЦНС): $linezolidDose + $aztreonamIv ИЛИ моксифлоксацин 400 мг в/в 1 р/сут (по чувствительности)."
                    )
                }
                !isHospital && !hospitalizationWarning -> {
                    when {
                        hasUti -> {
                            firstLine.add(
                                if (isPediatric) "ИМП (тяж. аллергия, ребёнок, п/о): нитрофурантоин 5–7 мг/кг/сут п/о в 4 приёма (СКФ > 45)."
                                else "ИМП / цистит (тяж. аллергия, п/о): фосфомицин 3 г п/о однократно ИЛИ нитрофурантоин 100 мг п/о 2–4 р/сут 5–7 дней (СКФ > 45)."
                            )
                            alternatives.add(
                                if (isPediatric) "Альтернатива: ко-тримоксазол 8–10 мг/кг/сут (по триметоприму) п/о в 2 приёма (по посеву)."
                                else "Альтернатива: ципрофлоксацин 500 мг п/о 2 р/сут (при пиелонефрите) ИЛИ ко-тримоксазол 960 мг п/о 2 р/сут (по посеву)."
                            )
                        }
                        hasGi -> {
                            firstLine.add("Кишечная инфекция (тяж. аллергия, п/о): при C. difficile — $vancPo; при бактериальной ОКИ — $azithroPo.")
                            alternatives.add(
                                if (isPediatric) "Альтернатива: $metroIv (или п/о 7,5 мг/кг каждые 8 ч при C. difficile лёгкой степени) или ко-тримоксазол 8 мг/кг/сут п/о в 2 приёма."
                                else "Альтернатива: фидаксомицин 200 мг п/о 2 р/сут 10 дней (при C. difficile) ИЛИ ципрофлоксацин 500 мг п/о 2 р/сут (при инвазивной ОКИ)."
                            )
                        }
                        else -> {
                            firstLine.add(
                                if (isPediatric) "База (тяж. аллергия, ребёнок, п/о): $azithroPo ИЛИ $clindaPo."
                                else "База (тяж. аллергия, п/о): левофлоксацин 500–750 мг п/о 1 р/сут ИЛИ моксифлоксацин 400 мг п/о 1 р/сут (при коже/ЧЛХ — $clindaPo)."
                            )
                            alternatives.add(
                                if (isPediatric) "Альтернатива: $clarithroPo ИЛИ ко-тримоксазол 8 мг/кг/сут п/о в 2 приёма."
                                else "Альтернатива: $clarithroPo ИЛИ доксициклин 100 мг п/о 2 р/сут ИЛИ ко-тримоксазол 960 мг п/о 2 р/сут."
                            )
                        }
                    }
                }
                else -> {
                    firstLine.add(
                        if (isPediatric) "База (тяж. аллергия, ребёнок, в/в): $aztreonamIv ± $amikacinIv (при коже/анаэробах — $clindaIv)."
                        else "База (тяж. аллергия на β-лактамы, в/в): левофлоксацин 500–750 мг в/в 1 р/сут ИЛИ $aztreonamIv ± $amikacinIv."
                    )
                    alternatives.add(
                        if (isPediatric) "Альтернатива: $clindaIv + $amikacinIv (при тяжёлом течении — тигециклин/фторхинолон по консилиуму)."
                        else "Альтернатива: тигециклин 100 мг нагрузка, далее 50 мг в/в каждые 12 ч (живот/кожа, НЕ при бактериемии/ВАП) ИЛИ $clindaIv + $amikacinIv."
                    )
                }
            }
            if (needAnaerobe && (isHospital || hospitalizationWarning)) {
                firstLine.add("Анаэробное перекрытие: $metroIv (или $clindaIv).")
            }
            incompatibilities.add("Тяжёлая аллергия на β-лактамы (анафилаксия / SCAR): все пенициллины, цефалоспорины и карбапенемы исключены до аллергообследования.")
            incompatibilities.addAll(db.crossAllergyRules)
        } else {
            if (!isHospital && !hospitalizationWarning) {
                // Ambulatory oral regimens — always 1st line + alternative (with reserve note)
                when {
                    hasGi -> {
                        firstLine.add("Кишечная инфекция (амб.): регидратация; при C. difficile — $vancPo. Рутинные АБ при лёгкой ОКИ не показаны.")
                        alternatives.add(
                            if (isPediatric) "Альтернатива: $azithroPo (при инвазивной диарее с лихорадкой/кровью). При тяжёлом течении — стационар."
                            else "Альтернатива: фидаксомицин 200 мг п/о 2 р/сут 10 дней (при C. difficile) ИЛИ $azithroPo (при инвазивной ОКИ)."
                        )
                    }
                    hasUti -> {
                        firstLine.add(
                            if (isPediatric) "ИМП (ребёнок, п/о): $amoxiclavPo ИЛИ $cefiximePo."
                            else "Неосложнённый цистит (п/о): фосфомицин 3 г п/о однократно ИЛИ нитрофурантоин 100 мг п/о 2–4 р/сут 5–7 дней (СКФ > 45)."
                        )
                        alternatives.add(
                            if (isPediatric) "Альтернатива: $cefuroximePo ИЛИ ко-тримоксазол 8 мг/кг/сут п/о в 2 приёма."
                            else "Альтернатива / пиелонефрит лёгкий: $cefiximePo ИЛИ $cefuroximePo ИЛИ ципрофлоксацин 500 мг п/о 2 р/сут."
                        )
                    }
                    hasEnt -> {
                        firstLine.add(
                            if (isPediatric) "ЛОР / ЧЛХ (ребёнок, п/о): амоксициллин 45–90 мг/кг/сут п/о в 2–3 приёма ИЛИ $amoxiclavPo (при ангине 10 дней)."
                            else "ЛОР / ЧЛХ (взрослый, п/о): $amoxiclavPo ИЛИ амоксициллин 500–1000 мг п/о 3 р/сут (при ангине 10 дней)."
                        )
                        alternatives.add(
                            if (isPediatric) "Альтернатива: $cefuroximePo ИЛИ $clarithroPo / $azithroPo."
                            else "Альтернатива: $cefuroximePo ИЛИ $clarithroPo / $azithroPo ИЛИ левофлоксацин 500 мг п/о 1 р/сут (при синусите)."
                        )
                    }
                    hasCap -> {
                        firstLine.add(
                            if (isPediatric) "ВП нетяжёлая (ребёнок, п/о): амоксициллин 45–90 мг/кг/сут п/о в 2–3 приёма ИЛИ $amoxiclavPo."
                            else "ВП нетяжёлая (взрослый, п/о): амоксициллин 500–1000 мг п/о 3 р/сут ИЛИ $amoxiclavPo."
                        )
                        alternatives.add(
                            if (isPediatric) "Альтернатива / атипичная флора: $clarithroPo / $azithroPo ИЛИ $cefuroximePo."
                            else "Альтернатива / атипичная флора: $clarithroPo / $azithroPo ИЛИ доксициклин 100 мг п/о 2 р/сут ИЛИ левофлоксацин 500–750 мг п/о 1 р/сут."
                        )
                    }
                    hasGyn -> {
                        firstLine.add(
                            if (isPediatric) "Гинекология / ВЗОМТ (подросток): $amoxiclavPo + наблюдение гинеколога."
                            else "ВЗОМТ лёгкое (п/о): $ceph3 однократно + доксициклин 100 мг п/о 2 р/сут 14 дней ± метронидазол 500 мг п/о 2 р/сут."
                        )
                        alternatives.add(
                            if (isPediatric) "Альтернатива: $cefuroximePo + $azithroPo / метронидазол 7,5 мг/кг п/о каждые 8 ч."
                            else "Альтернатива: левофлоксацин 500 мг п/о 1 р/сут + метронидазол 500 мг п/о 2 р/сут ИЛИ $amoxiclavPo + доксициклин 100 мг п/о 2 р/сут."
                        )
                    }
                    hasSsti -> {
                        firstLine.add(
                            if (isPediatric) "Кожа / мягкие ткани (ребёнок, п/о): $amoxiclavPo ИЛИ $cefuroximePo (при абсцессе — вскрытие)."
                            else "Кожа / мягкие ткани (п/о): $amoxiclavPo ИЛИ $cefuroximePo (при абсцессе — вскрытие)."
                        )
                        alternatives.add(
                            if (isPediatric) "Альтернатива: $clindaPo ИЛИ $azithroPo (при лёгкой роже)."
                            else "Альтернатива: $clindaPo ИЛИ доксициклин 100 мг п/о 2 р/сут ИЛИ ко-тримоксазол 960 мг п/о 2 р/сут."
                        )
                    }
                    else -> {
                        firstLine.add("База (п/о): $amoxiclavPo ИЛИ $cefuroximePo.")
                        alternatives.add("Альтернатива: $azithroPo ИЛИ $clindaPo.")
                    }
                }
                if (effectiveReservePrimary) {
                    alternatives.add("При госпитализации — $reserveHintLine")
                }
            } else {
                // Hospital / IV regimens
                when {
                    hasCns -> {
                        if (needBroadEscalation) {
                            firstLine.add("ЦНС + ОРИТ / резерв: $meroIv + $vancIv.")
                            alternatives.add("Альтернатива (ЦНС): $cefepimeIv (или цефтазидим 2 г в/в каждые 8 ч при P. aeruginosa) + $vancIv; при тяж. аллергии — $aztreonamIv + $vancIv.")
                        } else {
                            firstLine.add("ЦНС: $ceph3Cns + $vancIv.")
                            alternatives.add(
                                if (isPediatric) "Альтернатива / резерв (ЦНС): $meroIv (при риске Listeria у новорождённых — + ампициллин 50 мг/кг в/в каждые 6 ч)."
                                else "Альтернатива / резерв (ЦНС): $meroIv (при возрасте > 50 лет, беременности или иммунодефиците добавить ампициллин 2 г в/в каждые 4 ч против Listeria)."
                            )
                        }
                        incompatibilities.add("Цефазолин, макролиды, клиндамицин и аминогликозиды плохо проникают через ГЭБ — НЕ применять при менингите!")
                    }
                    needBroadEscalation -> {
                        if (riskEsbl || hasSepsis || effectiveReservePrimary) {
                            firstLine.add("Схема с резервом (Прил. 4): $meroIv.")
                            if (needAnaerobe && !riskEsbl) {
                                firstLine.add("Равноценный старт (без риска БЛРС): $piptazoIv.")
                            }
                        } else {
                            firstLine.add("Антисинегнойная база: $piptazoIv.")
                        }

                        if (needAnaerobe) {
                            alternatives.add("Альтернатива (2-я линия / резерв): $cefepimeIv + $metroIv.")
                            alternatives.add("Дополнительно: $imipenemIv ИЛИ $cefoperazoneSulbIv" +
                                (if (!isPediatric) " (при БЛРС без риска P. aeruginosa — эртапенем 1 г в/в 1 р/сут)." else "."))
                        } else {
                            alternatives.add("Альтернатива (2-я линия / резерв): $imipenemIv ИЛИ $cefepimeIv ИЛИ $cefoperazoneSulbIv (± $amikacinIv).")
                        }

                        incompatibilities.add("Эртапенем НЕ активен против Pseudomonas aeruginosa и Acinetobacter spp. — не применять при ОРИТ, сепсисе или ВАП!")
                    }
                    hasIai || hasGyn -> {
                        firstLine.add("Живот / малый таз: $ceph3 + $metroIv.")
                        alternatives.add(
                            if (isPediatric) "Альтернатива: $amoxiclavIv. $reserveHintLine"
                            else "Альтернатива (2-я линия): $amoxiclavIv ИЛИ эртапенем 1 г в/в 1 р/сут ИЛИ ципрофлоксацин 400 мг в/в каждые 12 ч + $metroIv. $reserveHintLine"
                        )
                    }
                    hasCap -> {
                        firstLine.add(
                            if (isPediatric) "ВП (ребёнок, стационар): $amoxiclavIv ИЛИ $ceph3 (± $azithroPo)."
                            else "ВП (стационар): $amoxiclavIv ИЛИ $ceph3 (± $azithroPo)."
                        )
                        alternatives.add(
                            if (isPediatric) "Альтернатива: цефуроксим 25–50 мг/кг в/в каждые 8 ч + $clarithroPo. $reserveHintLine"
                            else "Альтернатива (2-я линия): левофлоксацин 500–750 мг в/в 1 р/сут ИЛИ моксифлоксацин 400 мг в/в 1 р/сут. $reserveHintLine"
                        )
                    }
                    hasUti -> {
                        firstLine.add("Пиелонефрит / осложнённая ИМП: $ceph3.")
                        alternatives.add(
                            if (isPediatric) "Альтернатива: $cefepimeIv ИЛИ $amikacinIv. $reserveHintLine"
                            else "Альтернатива (2-я линия): ципрофлоксацин 400 мг в/в каждые 12 ч / левофлоксацин 500–750 мг в/в 1 р/сут ИЛИ эртапенем 1 г в/в 1 р/сут ИЛИ $amikacinIv. $reserveHintLine"
                        )
                    }
                    hasEnt -> {
                        firstLine.add("ЛОР / ЧЛХ (стационар): $amoxiclavIv.")
                        alternatives.add("Альтернатива (2-я линия): $ceph3 + $metroIv ИЛИ $clindaIv. $reserveHintLine")
                    }
                    hasSsti -> {
                        firstLine.add(
                            if (isPediatric) "Кожа / кости / парапроктит (ребёнок): цефазолин 25–35 мг/кг в/в каждые 8 ч ИЛИ $amoxiclavIv (при парапроктите + $metroIv)."
                            else "Кожа / кости / парапроктит: $amoxiclavIv ИЛИ $ceph3 + $metroIv."
                        )
                        alternatives.add(
                            if (isPediatric) "Альтернатива: $clindaIv (при некротических процессах/абсцессе). $reserveHintLine"
                            else "Альтернатива (2-я линия): $clindaIv ИЛИ цефазолин 1–2 г в/в каждые 8 ч + $metroIv. $reserveHintLine"
                        )
                    }
                    hasGi -> {
                        firstLine.add("Кишечная инфекция / C. difficile: при C. difficile — $vancPo; при тяжёлой инвазивной ОКИ — $ceph3.")
                        alternatives.add(
                            if (isPediatric) "Альтернатива: $azithroPo ИЛИ $metroIv (при тяжёлом колите C. difficile). $reserveHintLine"
                            else "Альтернатива (2-я линия): фидаксомицин 200 мг п/о 2 р/сут 10 дней (при C. difficile) ИЛИ $azithroPo / ципрофлоксацин 400 мг в/в каждые 12 ч. $reserveHintLine"
                        )
                    }
                    else -> {
                        firstLine.add("База: $amoxiclavIv ИЛИ $ceph3.")
                        alternatives.add("Альтернатива: $piptazoIv. $reserveHintLine")
                    }
                }
            }

            if (allergyMode == 1) {
                incompatibilities.add("Нетяжёлая сыпь на пенициллины: избегайте пенициллинов; цефалоспорины III–IV поколений и карбапенемы обычно переносимы под наблюдением.")
                incompatibilities.addAll(db.crossAllergyRules.drop(1))
            }
        }

        if (riskMrsa || (hasSsti && hasSepsis)) {
            firstLine.add("Анти-MRSA компонент: $vancIv.")
            alternatives.add(
                if (isPediatric) "Альтернатива анти-MRSA (ребёнок): $linezolidDose ИЛИ тейкопланин 10 мг/кг в/в 1 р/сут."
                else "Альтернатива анти-MRSA: $linezolidDose (предпочтителен при пневмонии/ОПП) ИЛИ даптомицин 6–8 мг/кг${fmtMgPerKg(6.0, weightKg, 1000.0)} в/в 1 р/сут (кожа/бактериемия, НЕ при пневмонии)."
            )
            incompatibilities.add("Ванкомицин действует ТОЛЬКО на Гр+ флору — не использовать в монотерапии при подозрении на Гр− или смешанную инфекцию.")
        }

        if (isPediatric) {
            firstLine.add("Педиатрия (Приказ МЗ РБ № 251): все дозы рассчитываются на массу тела (мг/кг); у детей приоритет у цефотаксима (цефтриаксон — только через врачебный консилиум).")
        }
    }

    // Appendix 7 resistance correction
    val resistanceSummaries = db.resistanceApp7.entries
        .filter { it.genotype in selectedGenotypes }
        .map { r ->
            AbxResistanceSummary(
                genotype = r.genotype,
                label = friendlyGenotypeLabel(r.genotype),
                possibleAbx = r.possibleAbx,
                resistantTo = r.resistantTo,
                note = r.note
            )
        }

    resistanceSummaries.forEach { r ->
        incompatibilities.add("${r.label}: неэффективны — ${r.resistantTo.joinToString(", ")}.")
    }

    val combinedLower = (firstLine + alternatives + resistanceSummaries.flatMap { it.possibleAbx })
        .joinToString("\n").lowercase()

    // Targeted, non-false-positive safety notes
    if ("цефтриаксон" in combinedLower) {
        incompatibilities.add("Цефтриаксон нельзя вводить в одной инфузионной системе с растворами, содержащими кальций (Рингер, Хартман) — риск преципитации.")
    }
    if (needAnaerobe && listOf("меропенем", "имипенем", "пиперациллин/тазобактам").any { it in combinedLower }) {
        incompatibilities.add("Памятка: к меропенему, имипенему или пиперациллин/тазобактаму НЕ добавляйте метронидазол — анаэробы уже перекрыты.")
    }
    if (selectedAreas.size >= 2 && !severeAllergy) {
        incompatibilities.add("Памятка: при сочетании нескольких очагов не назначайте два β-лактама одновременно — выберите одну перекрывающую схему.")
    }

    // Reserve drugs (Appendix 4)
    val reserveDrugs = db.reserveAntibiotics.filter { raw ->
        val stem = drugBaseStem(raw)
        (stem.length >= 4 && stem in combinedLower) ||
            (stem.contains("колистиметат") && "колистин" in combinedLower)
    }.distinct()

    // Renal dose hints (adult only when eGFR < 60)
    val renalHints = if (!isPediatric && gfr != null && gfr < 60.0) {
        val seen = mutableSetOf<String>()
        db.drugs.mapNotNull { drug ->
            val stem = drugBaseStem(drug.name)
            if (stem.length < 4 || stem !in combinedLower || !seen.add(drug.name)) return@mapNotNull null
            val matched = extractMatchedRenalRegimen(drug.renalAdjustment, gfr) ?: return@mapNotNull null
            drug.name to matched
        }.take(8)
    } else emptyList()

    // Mandatory actions
    actions.add("Забор посевов (кровь × 2, моча/мокрота/отделяемое очага) ДО первой дозы АБ (не задерживать > 45–60 мин при шоке).")
    if (needSourceControl || hasIai || hasSsti || hasGyn) {
        actions.add("Контроль очага (Source Control): дренирование, вскрытие абсцесса, удаление инфицированного катетера.")
    }
    if (hasSepsis && (isHospital || hospitalizationWarning)) {
        actions.add("При сепсисе / ОРИТ: первая доза в течение 1 часа + продлённая инфузия β-лактамов (3–4 ч).")
    }
    if (reserveDrugs.isNotEmpty()) {
        actions.add("Препараты резерва (Приложение 4): требуется согласование по п. 2 Приказа МЗ РБ № 522.")
    }
    actions.add("Переоценка схемы через 48–72 часа (посевы, деэскалация и критерии IVOS).")

    return AbxSimplifiedResult(
        firstLine = firstLine,
        alternatives = alternatives,
        resistance = resistanceSummaries,
        renalHints = renalHints,
        reserveDrugs = reserveDrugs,
        incompatibilities = incompatibilities.distinct(),
        actions = actions,
        hospitalizationWarning = hospitalizationWarning,
        reserveIsPrimary = effectiveReservePrimary
    )
}

internal fun formatSimplifiedAbxCopyText(
    result: AbxSimplifiedResult,
    selectedAreas: List<String>,
    isPediatric: Boolean,
    isHospital: Boolean,
    allergyMode: Int,
    egfrNote: String
): String = buildString {
    append("Подбор схемы АБТ (Приказ МЗ РБ № 522)\n")
    append("Профиль: ${if (isPediatric) "Ребёнок" else "Взрослый"} • ${if (isHospital) "Стационар" else "Амбулаторно"}\n")
    if (result.reserveIsPrimary) append("Режим: Схема с резервом (Прил. 4) — основная\n")
    val areaNames = selectedAreas.mapNotNull { key -> ABX_AREA_OPTIONS.firstOrNull { it.first == key }?.second }
    if (areaNames.isNotEmpty()) append("Области: ${areaNames.joinToString(", ")}\n")
    val allergyLabel = when (allergyMode) {
        1 -> "Нетяжёлая сыпь"
        2 -> "Анафилаксия / SCAR"
        else -> "Нет"
    }
    append("Аллергия на β-лактамы: $allergyLabel\n")
    append("Почки: $egfrNote\n")

    if (result.firstLine.isNotEmpty()) {
        append("\nСхема выбора (1-я линия):\n")
        result.firstLine.forEach { append("• $it\n") }
    }
    if (result.alternatives.isNotEmpty()) {
        append("\nАльтернативные схемы (2-я линия / резерв):\n")
        result.alternatives.forEach { append("• $it\n") }
    }
    if (result.resistance.isNotEmpty()) {
        append("\nКоррекция по ПЦР / посеву (Прил. 7):\n")
        result.resistance.forEach { r ->
            append("• ${r.label}: возможны — ${r.possibleAbx.joinToString(", ")}\n")
            if (r.note.isNotBlank()) append("  Примечание: ${r.note}\n")
        }
    }
    if (result.renalHints.isNotEmpty()) {
        append("\nКоррекция доз при СКФ < 60:\n")
        result.renalHints.forEach { (name, regimen) -> append("• $name: $regimen\n") }
    }
    if (result.reserveDrugs.isNotEmpty()) {
        append("\nПрепараты резерва (Прил. 4): ${result.reserveDrugs.joinToString(", ")}\n")
    }
    if (result.incompatibilities.isNotEmpty()) {
        append("\nНесовместимо / Исключено / Аллергия:\n")
        result.incompatibilities.forEach { append("• $it\n") }
    }
    if (result.actions.isNotEmpty()) {
        append("\nОбязательные действия:\n")
        result.actions.forEach { append("• $it\n") }
    }
}.trimEnd()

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
    val db = VnCalculatorEngine.antibioticsDb

    if (db == null) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("База Приказа № 522 не загружена", fontWeight = FontWeight.Bold, fontSize = 15.sp * cardScale, color = errorColor)
                OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
                    Text("Закрыть")
                }
            }
        }
        return
    }

    var isPediatric by remember { mutableStateOf(false) }
    var isHospital by remember { mutableStateOf(true) }
    val selectedAreas = remember { mutableStateListOf<String>() }

    var riskIcu by remember { mutableStateOf(false) }
    var riskPriorAbx by remember { mutableStateOf(false) }
    var riskMrsa by remember { mutableStateOf(false) }
    var riskEsbl by remember { mutableStateOf(false) }
    var riskPseudo by remember { mutableStateOf(false) }
    var needSourceControl by remember { mutableStateOf(false) }

    var showApp7 by remember { mutableStateOf(false) }
    val selectedGenotypes = remember { mutableStateListOf<String>() }
    var allergyMode by remember { mutableIntStateOf(0) } // 0 нет, 1 сыпь, 2 анафилаксия
    var showInlineGfrCalc by remember { mutableStateOf(false) }

    val autoReserveRecommended = ("sepsis" in selectedAreas || riskIcu) ||
        (selectedAreas.size >= 2 && (riskPriorAbx || riskMrsa || riskEsbl || riskPseudo || selectedGenotypes.isNotEmpty()))
    var useReservePrimary by remember { mutableStateOf(false) }
    LaunchedEffect(autoReserveRecommended) {
        useReservePrimary = autoReserveRecommended
    }

    val gfr = remember(isPediatric, showInlineGfrCalc, doseCalcState.scrText, doseCalcState.ageText, doseCalcState.heightText, doseCalcState.isFemale) {
        if (!showInlineGfrCalc) return@remember null
        val cr = doseCalcState.scrText.replace(',', '.').toDoubleOrNull()
        if (isPediatric) {
            val h = doseCalcState.heightText.replace(',', '.').toDoubleOrNull()
            calculateBedsideSchwartzGfr(heightCm = h, scrMicromolPerL = cr)
        } else {
            val age = doseCalcState.ageText.replace(',', '.').toDoubleOrNull()
            if (cr != null && age != null && cr > 0) calculateCkdEpi2021(cr, age, doseCalcState.isFemale) else null
        }
    }

    val egfrNote = remember(gfr, isPediatric) {
        if (gfr != null) {
            val formula = if (isPediatric) "Шварц" else "CKD-EPI 2021"
            "рСКФ ($formula) ≈ ${gfr.toInt()} мл/мин/1,73 м²" + when {
                gfr < 30.0 -> " — ОБЯЗАТЕЛЬНА редукция доз!"
                gfr < 60.0 -> " — проверьте интервал/дозу ниже."
                else -> " — стандартные дозы."
            }
        } else if (isPediatric) {
            "У детей дозы на массу тела (мг/кг); включите «Калькулятор СКФ» ниже для расчёта по Шварцу."
        } else {
            "СКФ не рассчитана — включите «Калькулятор СКФ» ниже для подбора коррекции доз."
        }
    }

    val weightKg = doseCalcState.weightText.replace(',', '.').toDoubleOrNull()
    val result = remember(
        db,
        selectedAreas.toList(),
        isPediatric,
        isHospital,
        riskIcu,
        riskPriorAbx,
        riskMrsa,
        riskEsbl,
        riskPseudo,
        needSourceControl,
        selectedGenotypes.toList(),
        allergyMode,
        gfr,
        useReservePrimary,
        weightKg
    ) {
        buildSimplifiedAbxRegimen(
            db = db,
            selectedAreas = selectedAreas.toList(),
            isPediatric = isPediatric,
            isHospital = isHospital,
            riskIcu = riskIcu,
            riskPriorAbx = riskPriorAbx,
            riskMrsa = riskMrsa,
            riskEsbl = riskEsbl,
            riskPseudo = riskPseudo,
            needSourceControl = needSourceControl,
            selectedGenotypes = selectedGenotypes.toList(),
            allergyMode = allergyMode,
            gfr = gfr,
            useReservePrimary = useReservePrimary,
            weightKg = weightKg
        )
    }

    val hasSelection = selectedAreas.isNotEmpty() || selectedGenotypes.isNotEmpty()
    val matchedNosologies = remember(db.nosologies, selectedAreas.toList(), isPediatric) {
        if (selectedAreas.isEmpty()) emptyList()
        else {
            val areaKeywords = mapOf(
                "ent" to listOf("лор", "отит", "синусит", "тонзиллит", "фарингит", "ангин"),
                "cap" to listOf("пневмон", "бронхит", "дыхат", "респиратор"),
                "uti" to listOf("моче", "цистит", "пиелонефр", "имп"),
                "iai" to listOf("абдомин", "перитон", "холецист", "панкреат", "аппенд", "брюш", "кишеч"),
                "ssti" to listOf("кожи", "мягких", "флегмон", "рожа", "абсцесс", "парапрокт", "ране"),
                "bone" to listOf("остеомиел", "артрит", "кост", "сустав"),
                "cns" to listOf("менинг", "энцефал", "цнс"),
                "gyn" to listOf("гинекол", "эндометр", "сальпинг", "малого таза", "акушер"),
                "sepsis" to listOf("сепсис", "септич", "бактерием"),
                "febrile" to listOf("нейтропен", "фебриль"),
                "endo" to listOf("эндокард", "катетер", "авф")
            )
            val kws = selectedAreas.flatMap { areaKeywords[it].orEmpty() }
            db.nosologies.filter { n ->
                val hay = "${n.category} ${n.name}".lowercase()
                kws.any { it in hay }
            }.take(8)
        }
    }

    val copyText = remember(result, selectedAreas.toList(), isPediatric, isHospital, allergyMode, egfrNote) {
        formatSimplifiedAbxCopyText(result, selectedAreas.toList(), isPediatric, isHospital, allergyMode, egfrNote)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Подбор схемы АБТ", fontWeight = FontWeight.Bold, fontSize = 16.sp * cardScale, color = primary)
                    Text(
                        "Быстрый выбор по области, профилю, рискам и СКФ",
                        fontSize = 11.8.sp * cardScale,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.Close, contentDescription = "Закрыть подбор")
                }
            }
        }

        // Card 1: Patient profile
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("1. Профиль пациента", fontWeight = FontWeight.Bold, fontSize = 13.5.sp * cardScale, color = primary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(modifier = Modifier.weight(1.45f)) {
                            ClinicalSegmentedTrack(
                                options = listOf("Взрослый", "Ребёнок"),
                                selectedIndex = if (isPediatric) 1 else 0,
                                onSelect = { isPediatric = it == 1 },
                                cardScale = cardScale
                            )
                        }
                        IosLabeledDecimalInputField(
                            label = "Вес (кг)",
                            value = doseCalcState.weightText,
                            onValueChange = { doseCalcState.weightText = it },
                            placeholder = "75",
                            cardScale = cardScale,
                            modifier = Modifier.weight(0.75f)
                        )
                    }
                    ClinicalSegmentedTrack(
                        options = listOf("Амбулаторно", "Стационар"),
                        selectedIndex = if (isHospital) 1 else 0,
                        onSelect = { isHospital = it == 1 },
                        cardScale = cardScale
                    )
                }
            }
        }

        // Card 2: Unified clinical areas
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("2. Область / синдром (можно несколько)", fontWeight = FontWeight.Bold, fontSize = 13.5.sp * cardScale, color = primary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ABX_AREA_OPTIONS.forEach { (key, title) ->
                            val sel = key in selectedAreas
                            FilterChip(
                                selected = sel,
                                onClick = { if (sel) selectedAreas.remove(key) else selectedAreas.add(key) },
                                label = { Text(title, fontSize = 11.6.sp * cardScale) }
                            )
                        }
                    }
                }
            }
        }

        // Card 3: Plain-language risks + Reserve Switch + collapsible Appendix 7
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("3. Резистентность и факторы риска", fontWeight = FontWeight.Bold, fontSize = 13.5.sp * cardScale, color = primary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(selected = riskIcu, onClick = { riskIcu = !riskIcu }, label = { Text("ОРИТ / сепсис", fontSize = 11.5.sp * cardScale) })
                        FilterChip(selected = riskPriorAbx, onClick = { riskPriorAbx = !riskPriorAbx }, label = { Text("Больничная / АБТ < 90 дн", fontSize = 11.5.sp * cardScale) })
                        FilterChip(selected = riskMrsa, onClick = { riskMrsa = !riskMrsa }, label = { Text("Риск MRSA", fontSize = 11.5.sp * cardScale) })
                        FilterChip(selected = riskEsbl, onClick = { riskEsbl = !riskEsbl }, label = { Text("Риск БЛРС (устойчив к цефтриаксону)", fontSize = 11.5.sp * cardScale) })
                        FilterChip(selected = riskPseudo, onClick = { riskPseudo = !riskPseudo }, label = { Text("Риск синегнойной палочки", fontSize = 11.5.sp * cardScale) })
                        FilterChip(selected = needSourceControl, onClick = { needSourceControl = !needSourceControl }, label = { Text("Нужна санация очага", fontSize = 11.5.sp * cardScale) })
                    }

                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                "Схема с резервом — основная",
                                fontSize = 12.5.sp * cardScale,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                if (autoReserveRecommended) "Включено автоматически (сепсис или сочетание областей + резистентность)"
                                else "Когда выключено — резерв показан ниже в альтернативах",
                                fontSize = 11.sp * cardScale,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = useReservePrimary, onCheckedChange = { useReservePrimary = it })
                    }

                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showApp7 = !showApp7 }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val badge = if (selectedGenotypes.isNotEmpty()) " (${selectedGenotypes.size})" else ""
                        Text(
                            "Есть результат ПЦР / посева$badge",
                            fontSize = 12.2.sp * cardScale,
                            fontWeight = FontWeight.Medium,
                            color = primary
                        )
                        Icon(
                            imageVector = if (showApp7) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = if (showApp7) "Свернуть" else "Раскрыть",
                            tint = primary
                        )
                    }
                    AnimatedVisibility(visible = showApp7) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            db.resistanceApp7.entries.forEach { entry ->
                                val sel = entry.genotype in selectedGenotypes
                                FilterChip(
                                    selected = sel,
                                    onClick = {
                                        if (sel) selectedGenotypes.remove(entry.genotype) else selectedGenotypes.add(entry.genotype)
                                    },
                                    label = { Text(friendlyGenotypeLabel(entry.genotype), fontSize = 11.3.sp * cardScale) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Card 4: Beta-lactam allergy & embedded eGFR calculator
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("4. Аллергия на β-лактамы и почки", fontWeight = FontWeight.Bold, fontSize = 13.5.sp * cardScale, color = primary)
                    ClinicalSegmentedTrack(
                        options = listOf("Нет", "Сыпь", "Анафилаксия"),
                        selectedIndex = allergyMode,
                        onSelect = { allergyMode = it },
                        cardScale = cardScale
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Калькулятор СКФ (встроенный)",
                            fontSize = 12.5.sp * cardScale,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Switch(checked = showInlineGfrCalc, onCheckedChange = { showInlineGfrCalc = it })
                    }
                    AnimatedVisibility(visible = showInlineGfrCalc) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (isPediatric) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    IosLabeledDecimalInputField(
                                        label = "Креатинин (мкмоль/л)",
                                        value = doseCalcState.scrText,
                                        onValueChange = { doseCalcState.scrText = it },
                                        placeholder = "например 50",
                                        cardScale = cardScale,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IosLabeledDecimalInputField(
                                        label = "Рост (см)",
                                        value = doseCalcState.heightText,
                                        onValueChange = { doseCalcState.heightText = it },
                                        placeholder = "например 120",
                                        cardScale = cardScale,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    IosLabeledDecimalInputField(
                                        label = "Креатинин (мкмоль/л)",
                                        value = doseCalcState.scrText,
                                        onValueChange = { doseCalcState.scrText = it },
                                        placeholder = "например 95",
                                        cardScale = cardScale,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IosLabeledDecimalInputField(
                                        label = "Возраст (лет)",
                                        value = doseCalcState.ageText,
                                        onValueChange = { doseCalcState.ageText = it },
                                        placeholder = "например 55",
                                        cardScale = cardScale,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                ClinicalSegmentedTrack(
                                    options = listOf("Мужской", "Женский"),
                                    selectedIndex = if (doseCalcState.isFemale) 1 else 0,
                                    onSelect = { doseCalcState.isFemale = it == 1 },
                                    cardScale = cardScale
                                )
                            }
                        }
                    }
                    Text(egfrNote, fontSize = 12.2.sp * cardScale, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = onOpenDoseCalc, contentPadding = PaddingValues(0.dp)) {
                        Text("Открыть полный калькулятор «СКФ и дозы» →", fontSize = 12.2.sp * cardScale)
                    }
                }
            }
        }

        if (hasSelection) {
            // Result 1: First-line + Alternatives
            if (result.firstLine.isNotEmpty() || result.alternatives.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (result.hospitalizationWarning) errorColor.copy(alpha = 0.08f)
                        else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                        border = BorderStroke(
                            1.dp,
                            if (result.hospitalizationWarning) errorColor.copy(alpha = 0.45f)
                            else primary.copy(alpha = 0.35f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val accent = if (result.hospitalizationWarning) errorColor else primary
                            if (result.firstLine.isNotEmpty()) {
                                Text("Схема выбора (1-я линия)", fontWeight = FontWeight.Bold, fontSize = 14.5.sp * cardScale, color = accent)
                                FormattedClinicalLines(result.firstLine.joinToString("\n"), cardScale, accent)
                            }
                            if (result.firstLine.isNotEmpty() && result.alternatives.isNotEmpty()) {
                                HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                            }
                            if (result.alternatives.isNotEmpty()) {
                                Text("Альтернативные схемы (2-я линия / резерв)", fontWeight = FontWeight.Bold, fontSize = 13.8.sp * cardScale, color = primary)
                                FormattedClinicalLines(result.alternatives.joinToString("\n"), cardScale, primary)
                            }
                        }
                    }
                }
            }

            // Result 2: Appendix 7 correction
            if (result.resistance.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f),
                        border = BorderStroke(0.9.dp, primary.copy(alpha = 0.35f))
                    ) {
                        Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Коррекция по ПЦР / посеву", fontWeight = FontWeight.Bold, fontSize = 14.sp * cardScale, color = primary)
                            val lines = buildList {
                                result.resistance.forEach { r ->
                                    add("${r.label}: возможны — ${r.possibleAbx.joinToString(", ")}")
                                    if (r.note.isNotBlank()) add("Примечание: ${r.note}")
                                }
                            }
                            FormattedClinicalLines(lines.joinToString("\n"), cardScale, primary)
                        }
                    }
                }
            }

            // Result 3: Renal hints
            if (result.renalHints.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(0.9.dp, primary.copy(alpha = 0.35f))
                    ) {
                        Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "Коррекция доз при СКФ ${gfr?.toInt() ?: "< 60"} мл/мин",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp * cardScale,
                                color = primary
                            )
                            FormattedClinicalLines(
                                result.renalHints.joinToString("\n") { (name, regimen) -> "$name: $regimen" },
                                cardScale,
                                primary
                            )
                        }
                    }
                }
            }

            // Result 4: Reserve drugs
            if (result.reserveDrugs.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.32f),
                        border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f))
                    ) {
                        Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "Препараты резерва (Приложение 4)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp * cardScale,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            FormattedClinicalLines(
                                "Упомянуты: ${result.reserveDrugs.joinToString(", ")}\n${db.reserveRule}",
                                cardScale,
                                MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
            }

            // Result 5: Incompatibilities / Allergy
            if (result.incompatibilities.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = errorColor.copy(alpha = 0.08f),
                        border = BorderStroke(0.9.dp, errorColor.copy(alpha = 0.35f))
                    ) {
                        Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = errorColor, modifier = Modifier.size(18.dp))
                                Text(
                                    "Несовместимо / Исключено / Аллергия",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp * cardScale,
                                    color = errorColor
                                )
                            }
                            FormattedClinicalLines(result.incompatibilities.joinToString("\n"), cardScale, errorColor)
                        }
                    }
                }
            }

            // Result 6: Mandatory actions
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                ) {
                    Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Обязательные действия", fontWeight = FontWeight.Bold, fontSize = 13.5.sp * cardScale, color = primary)
                        FormattedClinicalLines(result.actions.joinToString("\n"), cardScale, primary)
                    }
                }
            }

            // Result 6b: Matching nosologies from clinical protocols (antibiotics_522.json)
            if (matchedNosologies.isNotEmpty()) {
                item {
                    var nosologiesExpanded by remember { mutableStateOf(false) }
                    IosAccordionCard(
                        title = "Схемы из клинических протоколов (${matchedNosologies.size})",
                        expanded = nosologiesExpanded,
                        onToggle = { nosologiesExpanded = !nosologiesExpanded },
                        animMode = AppSettings.animationMode,
                        cardScale = cardScale,
                        compact = true
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            matchedNosologies.forEach { n ->
                                val firstVar = n.variants.firstOrNull()
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(n.name, fontWeight = FontWeight.SemiBold, fontSize = 12.6.sp * cardScale, color = primary)
                                        if (firstVar != null && firstVar.empiricalFirstLine.isNotBlank()) {
                                            Text("1-я линия: ${firstVar.empiricalFirstLine}", fontSize = 12.sp * cardScale, color = MaterialTheme.colorScheme.onSurface)
                                        }
                                        if (firstVar != null && firstVar.betaLactamAllergyOrAlternative.isNotBlank()) {
                                            Text("Альтернатива: ${firstVar.betaLactamAllergyOrAlternative}", fontSize = 11.6.sp * cardScale, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom copy button
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { copyAssignmentText(context, "Схема АБТ", copyText) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Скопировать всю схему", fontSize = 12.8.sp * cardScale)
                    }
                    Text(
                        text = DOSE_DOCTOR_DISCLAIMER,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp * cardScale),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
