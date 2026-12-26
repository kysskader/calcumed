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
    val hospitalizationWarning: Boolean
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
    gfr: Double?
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
    val needBroadEscalation = hasSepsis || needPseudo || riskEsbl || hasFn || (hasHap && riskPriorAbx)
    val severeAllergy = allergyMode == 2
    val hospitalizationWarning = !isHospital && (hasSepsis || hasCns || hasFn || hasHap || hasIai || riskIcu)

    val ceph3 = if (isPediatric) "цефотаксим" else "цефтриаксон"
    val ceph3DoseCns = if (isPediatric) {
        "цефотаксим в/в (расчёт по массе, мг/кг)"
    } else {
        "цефтриаксон 2 г в/в каждые 12 ч"
    }

    if (hospitalizationWarning) {
        firstLine.add("⚠ Требуется госпитализация! Выбранное состояние (сепсис / ЦНС / ФН / ВАП / живот / ОРИТ) не ведётся амбулаторно — ниже приведены стационарные схемы.")
    }

    if (selectedAreas.isNotEmpty()) {
        if (severeAllergy) {
            when {
                hasCns -> {
                    firstLine.add(
                        if (isPediatric) "ЦНС (тяж. аллергия, ребёнок): ванкомицин + азтреонам в/в (по массе тела); обязательна консультация клин. фармаколога / инфекциониста."
                        else "ЦНС (тяж. аллергия): ванкомицин + азтреонам в/в; обязательна консультация клин. фармаколога."
                    )
                    alternatives.add(
                        if (isPediatric) "Альтернатива (ЦНС): линезолид + азтреонам (или хлорамфеникол по чувствительности)."
                        else "Альтернатива (ЦНС): линезолид + азтреонам или моксифлоксацин / хлорамфеникол (по чувствительности)."
                    )
                }
                !isHospital && !hospitalizationWarning -> {
                    when {
                        hasUti -> {
                            firstLine.add(
                                if (isPediatric) "ИМП (тяж. аллергия, ребёнок, п/о): нитрофурантоин (по возрасту/весу, СКФ > 45) или фосфомицин."
                                else "ИМП / цистит (тяж. аллергия, п/о): фосфомицин 3 г однократно или нитрофурантоин (СКФ > 45)."
                            )
                            alternatives.add(
                                if (isPediatric) "Альтернатива: ко-тримоксазол (по посеву и возрасту) или аминогликозид под контролем врача."
                                else "Альтернатива: ципрофлоксацин / левофлоксацин (при пиелонефрите) или ко-тримоксазол (по посеву)."
                            )
                        }
                        hasGi -> {
                            firstLine.add(
                                if (isPediatric) "Кишечная инфекция (тяж. аллергия, ребёнок, п/о): при C. difficile — ванкомицин п/о (по весу); при бактериальной ОКИ — азитромицин."
                                else "Кишечная инфекция (тяж. аллергия, п/о): при C. difficile — ванкомицин п/о 125 мг 4 р/сут; при инвазивной ОКИ — азитромицин."
                            )
                            alternatives.add(
                                if (isPediatric) "Альтернатива: метронидазол (при C. difficile лёгкой степени) или ко-тримоксазол по посеву."
                                else "Альтернатива: фидаксомицин (при C. difficile) или ципрофлоксацин (при инвазивной ОКИ)."
                            )
                        }
                        else -> {
                            firstLine.add(
                                if (isPediatric) "База (тяж. аллергия, ребёнок, п/о): азитромицин / кларитромицин или клиндамицин (по массе тела)."
                                else "База (тяж. аллергия, п/о): левофлоксацин / моксифлоксацин (при респираторных/ЛОР/МВП) или клиндамицин (при коже/ЧЛХ)."
                            )
                            alternatives.add(
                                if (isPediatric) "Альтернатива: ко-тримоксазол (по возрасту) или доксициклин (только старше 8 лет)."
                                else "Альтернатива: азитромицин / кларитромицин, доксициклин 100 мг 2 р/сут или ко-тримоксазол."
                            )
                        }
                    }
                }
                else -> {
                    firstLine.add(
                        if (isPediatric) "База (тяж. аллергия, ребёнок, в/в): азтреонам ± аминогликозид (или клиндамицин / ванкомицин по очагу)."
                        else "База (тяж. аллергия на β-лактамы, в/в): левофлоксацин / моксифлоксацин или азтреонам ± аминогликозид."
                    )
                    alternatives.add(
                        if (isPediatric) "Альтернатива: тигециклин / фторхинолон (только по консилиуму при отсутствии вариантов) или клиндамицин + амикацин."
                        else "Альтернатива: тигециклин (при брюшной полости / коже, НЕ при бактериемии и ВАП) или клиндамицин + амикацин."
                    )
                }
            }
            if (needAnaerobe && (isHospital || hospitalizationWarning)) {
                firstLine.add("Анаэробное перекрытие: метронидазол в/в (или клиндамицин).")
            }
            incompatibilities.add("Тяжёлая аллергия на β-лактамы (анафилаксия / SCAR): все пенициллины, цефалоспорины и карбапенемы исключены до аллергообследования.")
            incompatibilities.addAll(db.crossAllergyRules)
        } else {
            if (!isHospital && !hospitalizationWarning) {
                // Ambulatory oral regimens — always 1st line + alternative
                when {
                    hasGi -> {
                        firstLine.add("Кишечная инфекция (амб.): регидратация; при C. difficile — ванкомицин п/о 125 мг 4 р/сут 10 дней (дети — мг/кг). Рутинные АБ при лёгкой ОКИ не показаны.")
                        alternatives.add("Альтернатива: фидаксомицин (при C. difficile) или азитромицин (при инвазивной диарее с лихорадкой/кровью).")
                    }
                    hasUti -> {
                        firstLine.add(
                            if (isPediatric) "ИМП (ребёнок, п/о): амоксициллин/клавуланат или цефиксим в суспензии (доза по весу)."
                            else "Неосложнённый цистит (п/о): фосфомицин 3 г однократно или нитрофурантоин (СКФ > 45)."
                        )
                        alternatives.add(
                            if (isPediatric) "Альтернатива: цефуроксим аксетил или ко-тримоксазол (по чувствительности)."
                            else "Альтернатива / пиелонефрит лёгкий: цефиксим 400 мг 1 р/сут, цефуроксим аксетил или ципрофлоксацин."
                        )
                    }
                    hasEnt -> {
                        firstLine.add(
                            if (isPediatric) "ЛОР / ЧЛХ (ребёнок, п/о): амоксициллин или амоксициллин/клавуланат (по весу); при ангине курс 10 дней."
                            else "ЛОР / ЧЛХ (взрослый, п/о): амоксициллин/клавуланат 875/125 мг 2 р/сут или амоксициллин (при ангине курс 10 дней)."
                        )
                        alternatives.add(
                            if (isPediatric) "Альтернатива: цефуроксим аксетил, цефиксим или кларитромицин / азитромицин."
                            else "Альтернатива: цефуроксим аксетил 500 мг 2 р/сут, кларитромицин / азитромицин или левофлоксацин (при синусите)."
                        )
                    }
                    hasCap -> {
                        firstLine.add(
                            if (isPediatric) "ВП нетяжёлая (ребёнок, п/о): амоксициллин или амоксициллин/клавуланат (по весу)."
                            else "ВП нетяжёлая (взрослый, п/о): амоксициллин 500–1000 мг 3 р/сут или амоксициллин/клавуланат 875/125 мг 2 р/сут."
                        )
                        alternatives.add(
                            if (isPediatric) "Альтернатива / атипичная флора: кларитромицин / азитромицин или цефуроксим аксетил."
                            else "Альтернатива / атипичная флора: кларитромицин / азитромицин, доксициклин 100 мг 2 р/сут или левофлоксацин."
                        )
                    }
                    hasGyn -> {
                        firstLine.add(
                            if (isPediatric) "Гинекология / ВЗОМТ (подросток): амоксициллин/клавуланат п/о + наблюдение гинеколога."
                            else "ВЗОМТ лёгкое (п/о): $ceph3 однократно + доксициклин 100 мг 2 р/сут ± метронидазол 500 мг 2 р/сут."
                        )
                        alternatives.add(
                            if (isPediatric) "Альтернатива: цефуроксим аксетил + макролид / метронидазол (по назначению гинеколога)."
                            else "Альтернатива: офлоксацин / левофлоксацин + метронидазол п/о или амоксициллин/клавуланат + доксициклин."
                        )
                    }
                    hasSsti -> {
                        firstLine.add(
                            if (isPediatric) "Кожа / мягкие ткани (ребёнок, п/о): амоксициллин/клавуланат или цефуроксим аксетил (по весу); при абсцессе — вскрытие."
                            else "Кожа / мягкие ткани (п/о): амоксициллин/клавуланат 875/125 мг 2 р/сут или цефалексин / цефуроксим аксетил; при абсцессе — вскрытие."
                        )
                        alternatives.add(
                            if (isPediatric) "Альтернатива: клиндамицин (по весу) или азитромицин (при лёгкой роже)."
                            else "Альтернатива: клиндамицин 300 мг 3 р/сут, доксициклин 100 мг 2 р/сут или ко-тримоксазол."
                        )
                    }
                    else -> {
                        firstLine.add("База (п/о): амоксициллин/клавуланат или цефуроксим аксетил в зависимости от локализации.")
                        alternatives.add("Альтернатива: азитромицин / кларитромицин или клиндамицин (по очагу).")
                    }
                }
            } else {
                // Hospital / IV regimens
                when {
                    hasCns -> {
                        if (needBroadEscalation) {
                            firstLine.add("ЦНС + ОРИТ / риск резистентности: меропенем в/в (взрослые: 2 г каждые 8 ч, продлённая инфузия 3–4 ч) + ванкомицин.")
                            alternatives.add("Альтернатива (ЦНС): цефепим в/в (или цефтазидим при P. aeruginosa) + ванкомицин; при тяж. аллергии — азтреонам + ванкомицин.")
                        } else {
                            firstLine.add("ЦНС: $ceph3DoseCns + ванкомицин (при риске резистентного пневмококка/MRSA).")
                            alternatives.add("Альтернатива (ЦНС): меропенем в/в; при возрасте > 50 лет, беременности или иммунодефиците добавить ампициллин (против Listeria).")
                        }
                        incompatibilities.add("Цефазолин, макролиды, клиндамицин и аминогликозиды плохо проникают через ГЭБ — НЕ применять при менингите!")
                    }
                    needBroadEscalation -> {
                        if (riskEsbl || hasSepsis) {
                            firstLine.add(
                                if (isPediatric) "ОРИТ / сепсис / БЛРС (ребёнок): меропенем в/в (по массе тела, продлённая инфузия 3–4 ч)."
                                else "ОРИТ / сепсис / БЛРС: меропенем 1–2 г в/в каждые 8 ч (продлённая инфузия 3–4 ч)."
                            )
                            if (needAnaerobe && !riskEsbl) {
                                firstLine.add("Равноценный старт (без риска БЛРС): пиперациллин/тазобактам 4,5 г в/в каждые 6 ч (продлённая инфузия).")
                            }
                        } else {
                            firstLine.add(
                                if (isPediatric) "Антисинегнойная база (ребёнок): пиперациллин/тазобактам или цефепим в/в (по массе тела)."
                                else "Антисинегнойная база: пиперациллин/тазобактам 4,5 г в/в каждые 6–8 ч (продлённая инфузия)."
                            )
                        }

                        if (needAnaerobe) {
                            alternatives.add(
                                if (isPediatric) "Альтернатива (2-я линия / резерв, ребёнок): цефепим + метронидазол в/в или имипенем/циластатин (по массе тела)."
                                else "Альтернатива (2-я линия / резерв): цефепим 2 г в/в каждые 8 ч + метронидазол 500 мг в/в каждые 8 ч."
                            )
                            alternatives.add(
                                if (isPediatric) "Дополнительно: цефоперазон/сульбактам (по массе тела) или эртапенем (только при БЛРС без риска P. aeruginosa)."
                                else "Дополнительно: имипенем/циластатин 500 мг в/в каждые 6 ч ИЛИ цефоперазон/сульбактам 2–4 г в/в каждые 12 ч (при БЛРС без риска P. aeruginosa — эртапенем)."
                            )
                        } else {
                            alternatives.add(
                                if (isPediatric) "Альтернатива (2-я линия / резерв, ребёнок): имипенем/циластатин или цефепим в/в (± амикацин)."
                                else "Альтернатива (2-я линия / резерв): имипенем/циластатин 500 мг в/в каждые 6 ч ИЛИ цефепим 2 г в/в каждые 8 ч ИЛИ цефоперазон/сульбактам (± амикацин)."
                            )
                        }

                        incompatibilities.add("Эртапенем НЕ активен против Pseudomonas aeruginosa и Acinetobacter spp. — не применять при ОРИТ, сепсисе или ВАП!")
                    }
                    hasIai || hasGyn -> {
                        firstLine.add(
                            if (isPediatric) "Живот / малый таз (ребёнок): $ceph3 в/в + метронидазол в/в."
                            else "Живот / малый таз: $ceph3 2 г в/в 1 р/сут + метронидазол 500 мг в/в каждые 8 ч."
                        )
                        alternatives.add(
                            if (isPediatric) "Альтернатива: амоксициллин/клавуланат в/в или пиперациллин/тазобактам (при тяжёлом течении, по весу)."
                            else "Альтернатива (2-я линия): амоксициллин/клавуланат 1,2 г в/в каждые 8 ч ИЛИ эртапенем 1 г 1 р/сут ИЛИ ципрофлоксацин/левофлоксацин + метронидазол."
                        )
                    }
                    hasCap -> {
                        firstLine.add(
                            if (isPediatric) "ВП (ребёнок, стационар): амоксициллин/клавуланат или $ceph3 в/в (± макролид по массе тела)."
                            else "ВП (стационар): амоксициллин/клавуланат 1,2 г в/в каждые 8 ч или $ceph3 1–2 г/сут ± макролид."
                        )
                        alternatives.add(
                            if (isPediatric) "Альтернатива: цефуроксим в/в + азитромицин / кларитромицин (по массе тела)."
                            else "Альтернатива (2-я линия): респираторный фторхинолон (левофлоксацин 500–750 мг 1 р/сут или моксифлоксацин 400 мг 1 р/сут в/в)."
                        )
                    }
                    hasUti -> {
                        firstLine.add(
                            if (isPediatric) "Пиелонефрит (ребёнок): $ceph3 в/в (по массе тела)."
                            else "Пиелонефрит / осложнённая ИМП: $ceph3 1–2 г/сут в/в."
                        )
                        alternatives.add(
                            if (isPediatric) "Альтернатива: цефепим в/в или аминогликозид (амикацин/гентамицин по весу и СКФ)."
                            else "Альтернатива (2-я линия): ципрофлоксацин / левофлоксацин в/в ИЛИ эртапенем 1 г/сут (при риске БЛРС) ИЛИ амикацин."
                        )
                    }
                    hasEnt -> {
                        firstLine.add(
                            if (isPediatric) "ЛОР / ЧЛХ (ребёнок, стационар): амоксициллин/клавуланат в/в."
                            else "ЛОР / ЧЛХ (стационар): амоксициллин/клавуланат 1,2 г в/в каждые 8 ч."
                        )
                        alternatives.add(
                            if (isPediatric) "Альтернатива: $ceph3 + клиндамицин / метронидазол (при абсцессе, флегмоне)."
                            else "Альтернатива (2-я линия): $ceph3 1–2 г/сут + метронидазол 500 мг каждые 8 ч ИЛИ клиндамицин 600 мг каждые 8 ч."
                        )
                    }
                    hasSsti -> {
                        firstLine.add(
                            if (isPediatric) "Кожа / кости / парапроктит (ребёнок): цефазолин или амоксициллин/клавуланат в/в (при парапроктите + метронидазол)."
                            else "Кожа / кости / парапроктит: амоксициллин/клавуланат 1,2 г в/в каждые 8 ч или $ceph3 + метронидазол."
                        )
                        alternatives.add(
                            if (isPediatric) "Альтернатива: клиндамицин в/в (при некротических процессах/абсцессе) или цефепим + метронидазол."
                            else "Альтернатива (2-я линия): клиндамицин 600 мг каждые 8 ч (при анаэробах/токсическом шоке) или цефазолин + метронидазол."
                        )
                    }
                    hasGi -> {
                        firstLine.add(
                            if (isPediatric) "Кишечная инфекция / C. difficile (ребёнок): при C. difficile — ванкомицин п/о (по весу); при инвазивной ОКИ — $ceph3 в/в."
                            else "Кишечная инфекция / C. difficile: при C. difficile — ванкомицин п/о 125 мг 4 р/сут; при тяжёлой инвазивной ОКИ — $ceph3 в/в."
                        )
                        alternatives.add(
                            if (isPediatric) "Альтернатива: азитромицин (при кампилобактериозе/шигеллёзе) или метронидазол (в дополнение при тяжёлом колите C. difficile)."
                            else "Альтернатива (2-я линия): фидаксомицин (при C. difficile) или азитромицин / ципрофлоксацин (при инвазивной ОКИ)."
                        )
                    }
                    else -> {
                        firstLine.add("База: амоксициллин/клавуланат или $ceph3 в/в в зависимости от очага и тяжести.")
                        alternatives.add("Альтернатива: пиперациллин/тазобактам или респираторный фторхинолон (у взрослых).")
                    }
                }
            }

            if (allergyMode == 1) {
                incompatibilities.add("Нетяжёлая сыпь на пенициллины: избегайте пенициллинов; цефалоспорины III–IV поколений и карбапенемы обычно переносимы под наблюдением.")
                incompatibilities.addAll(db.crossAllergyRules.drop(1))
            }
        }

        if (riskMrsa || (hasSsti && hasSepsis)) {
            firstLine.add(
                if (isPediatric) "Анти-MRSA (ребёнок): ванкомицин в/в (по массе тела, ТЛМ)."
                else "Анти-MRSA компонент: ванкомицин (нагрузка 25–30 мг/кг, далее 15 мг/кг каждые 12 ч)."
            )
            alternatives.add(
                if (isPediatric) "Альтернатива анти-MRSA (ребёнок): линезолид в/в/п/о (по возрасту и весу) или тейкопланин."
                else "Альтернатива анти-MRSA: линезолид 600 мг в/в/п/о каждые 12 ч (предпочтителен при пневмонии/ОПП) ИЛИ даптомицин (при коже/бактериемии, НЕ при пневмонии)."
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
        hospitalizationWarning = hospitalizationWarning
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

    val gfr = remember(doseCalcState.scrText, doseCalcState.ageText, doseCalcState.isFemale) {
        val cr = doseCalcState.scrText.replace(',', '.').toDoubleOrNull()
        val age = doseCalcState.ageText.replace(',', '.').toDoubleOrNull()
        if (cr != null && age != null && cr > 0) calculateCkdEpi2021(cr, age, doseCalcState.isFemale) else null
    }

    val egfrNote = remember(gfr, isPediatric) {
        if (isPediatric) {
            "У детей дозы рассчитываются на массу тела (мг/кг); коррекция по СКФ — по формуле Шварца."
        } else if (gfr != null) {
            "рСКФ ≈ ${gfr.toInt()} мл/мин/1,73 м²" + when {
                gfr < 30.0 -> " — ОБЯЗАТЕЛЬНА редукция доз!"
                gfr < 60.0 -> " — проверьте интервал/дозу ниже."
                else -> " — стандартные дозы."
            }
        } else {
            "СКФ не рассчитана — при ХБП/ОПП проверьте коррекцию в «СКФ и дозы»."
        }
    }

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
        gfr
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
            gfr = gfr
        )
    }

    val hasSelection = selectedAreas.isNotEmpty() || selectedGenotypes.isNotEmpty()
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
                    Text("Подбор схемы АБТ (№ 522)", fontWeight = FontWeight.Bold, fontSize = 16.sp * cardScale, color = primary)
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
                    ClinicalSegmentedTrack(
                        options = listOf("Взрослый", "Ребёнок"),
                        selectedIndex = if (isPediatric) 1 else 0,
                        onSelect = { isPediatric = it == 1 },
                        cardScale = cardScale
                    )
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

        // Card 3: Plain-language risks + collapsible Appendix 7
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showApp7 = !showApp7 }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val badge = if (selectedGenotypes.isNotEmpty()) " (${selectedGenotypes.size})" else ""
                        Text(
                            "Есть результат ПЦР / посева (Прил. 7)$badge",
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

        // Card 4: Beta-lactam allergy & renal function
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("4. Аллергия на β-лактамы и почки", fontWeight = FontWeight.Bold, fontSize = 13.5.sp * cardScale, color = primary)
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
                            Text("Коррекция по ПЦР / посеву (Прил. 7)", fontWeight = FontWeight.Bold, fontSize = 14.sp * cardScale, color = primary)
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

            // Bottom copy button
            item {
                OutlinedButton(
                    onClick = { copyAssignmentText(context, "Схема АБТ", copyText) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Скопировать всю схему", fontSize = 12.8.sp * cardScale)
                }
            }
        }
    }
}
