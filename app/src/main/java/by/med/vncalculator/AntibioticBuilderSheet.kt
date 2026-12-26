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
    val recommendations: List<String>,
    val resistance: List<AbxResistanceSummary>,
    val renalHints: List<Pair<String, String>>,
    val reserveDrugs: List<String>,
    val incompatibilities: List<String>,
    val actions: List<String>,
    val hospitalizationWarning: Boolean
)

private val BETA_LACTAM_STEMS = listOf(
    "пенициллин", "амоксициллин", "ампициллин", "пиперациллин",
    "цефазолин", "цефуроксим", "цефотаксим", "цефтриаксон", "цефтазидим",
    "цефепим", "цефоперазон", "цефтаролин", "цефтобипрол", "цефидерокол",
    "меропенем", "имипенем", "дорипенем", "эртапенем", "карбапенем"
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

private fun matchesForbiddenCombo(combo: String, combinedLower: String, hasMultipleAreas: Boolean): Boolean {
    val c = combo.lowercase()
    return when {
        c.contains("карбапенем") -> listOf("меропенем", "имипенем", "дорипенем", "эртапенем").any { it in combinedLower }
        c.contains("амоксициллин/клавуланат") || c.contains("пиперациллин/тазобактам") ->
            "амоксициллин/клавуланат" in combinedLower || "амоксиклав" in combinedLower || "пиперациллин/тазобактам" in combinedLower
        c.contains("два бета-лактама") ->
            hasMultipleAreas && BETA_LACTAM_STEMS.any { it in combinedLower }
        c.contains("линезолид") -> "линезолид" in combinedLower
        c.contains("ванкомицин") -> "ванкомицин" in combinedLower
        c.contains("флуконазол") -> "флуконазол" in combinedLower
        c.contains("вориконазол") -> "вориконазол" in combinedLower
        c.contains("цефтриаксон") -> "цефтриаксон" in combinedLower
        else -> false
    }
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
    val recommendations = mutableListOf<String>()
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
    val severeAllergy = allergyMode == 2
    val hospitalizationWarning = !isHospital && (hasSepsis || hasCns || hasFn || hasHap || hasIai || riskIcu)

    val ceph3 = if (isPediatric) "цефотаксим" else "цефтриаксон"
    val ceph3DoseCns = if (isPediatric) {
        "цефотаксим в/в (расчёт по массе, мг/кг)"
    } else {
        "цефтриаксон 2 г в/в каждые 12 ч"
    }

    if (hospitalizationWarning) {
        recommendations.add("⚠ Требуется госпитализация! Выбранное состояние (сепсис / ЦНС / ФН / ВАП / живот / ОРИТ) не ведётся амбулаторно.")
    }

    if (selectedAreas.isNotEmpty()) {
        if (severeAllergy) {
            when {
                hasCns -> recommendations.add(
                    if (isPediatric) "ЦНС (тяж. аллергия, ребёнок): ванкомицин + азтреонам (или хлорамфеникол по чувствительности); обязательна консультация клин. фармаколога / инфекциониста."
                    else "ЦНС (тяж. аллергия): ванкомицин + азтреонам (или хлорамфеникол / фторхинолон по чувствительности); обязательна консультация клин. фармаколога."
                )
                !isHospital && !hospitalizationWarning -> {
                    if (hasUti) recommendations.add("ИМП / цистит (тяж. аллергия, п/о): фосфомицин 3 г однократно или нитрофурантоин (у детей — по возрасту и весу, СКФ > 45).")
                    else if (hasGi) recommendations.add("Кишечная инфекция (п/о): при C. difficile — ванкомицин п/о или фидаксомицин; при бактериальной — по посеву / макролид (у детей).")
                    else recommendations.add(
                        if (isPediatric) "База (тяж. аллергия, ребёнок, п/о): макролид (азитромицин/кларитромицин) или клиндамицин по массе тела."
                        else "База (тяж. аллергия, п/о): азитромицин/кларитромицин, клиндамицин или респираторный фторхинолон (левофлоксацин/моксифлоксацин)."
                    )
                }
                else -> recommendations.add(
                    if (isPediatric) "База (тяж. аллергия, ребёнок, в/в): азтреонам ± аминогликозид (или клиндамицин/ванкомицин по очагу); фторхинолоны — только при отсутствии альтернатив по консилиуму."
                    else "База (тяж. аллергия на β-лактамы, в/в): левофлоксацин/моксифлоксацин или азтреонам ± аминогликозид."
                )
            }
            if (needAnaerobe && isHospital) {
                recommendations.add("Анаэробное перекрытие: метронидазол в/в (или клиндамицин).")
            }
            incompatibilities.add("Тяжёлая аллергия на β-лактамы (анафилаксия / SCAR): все пенициллины, цефалоспорины и карбапенемы исключены до аллергообследования.")
            incompatibilities.addAll(db.crossAllergyRules)
        } else {
            if (!isHospital && !hospitalizationWarning) {
                // Ambulatory oral regimens
                when {
                    hasGi -> recommendations.add("Кишечная инфекция (амб.): регидратация; при C. difficile — ванкомицин п/о 125 мг 4 р/сут 10 дней (дети — мг/кг). Рутинные АБ при лёгкой ОКИ не показаны.")
                    hasUti -> recommendations.add(
                        if (isPediatric) "ИМП (ребёнок, п/о): амоксициллин/клавуланат или цефиксим / цефуроксим аксетил в суспензии (доза по весу)."
                        else "Неосложнённый цистит (п/о): фосфомицин 3 г однократно или нитрофурантоин (СКФ > 45); пиелонефрит лёгкий — цефиксим / цефуроксим аксетил п/о (или ципрофлоксацин по показаниям)."
                    )
                    hasEnt -> recommendations.add(
                        if (isPediatric) "ЛОР / ЧЛХ (ребёнок, п/о): амоксициллин или амоксициллин/клавуланат (доза по весу); при ангине курс 10 дней."
                        else "ЛОР / ЧЛХ (взрослый, п/о): амоксициллин/клавуланат 875/125 мг 2 р/сут или амоксициллин (при ангине курс 10 дней)."
                    )
                    hasCap -> recommendations.add(
                        if (isPediatric) "ВП нетяжёлая (ребёнок, п/о): амоксициллин или амоксициллин/клавуланат (по массе тела); при атипичной флоре — макролид."
                        else "ВП нетяжёлая (взрослый, п/о): амоксициллин 500–1000 мг 3 р/сут или амоксициллин/клавуланат 875/125 мг 2 р/сут ± макролид."
                    )
                    hasGyn -> recommendations.add(
                        if (isPediatric) "Гинекология / ВЗОМТ (подросток): амоксициллин/клавуланат п/о + наблюдение гинеколога."
                        else "ВЗОМТ лёгкое (п/о): $ceph3 однократно + доксициклин 100 мг 2 р/сут ± метронидазол 500 мг 2 р/сут."
                    )
                    hasSsti -> recommendations.add(
                        if (isPediatric) "Кожа / мягкие ткани (ребёнок, п/о): цефуроксим аксетил или амоксициллин/клавуланат (по весу); при абсцессе — вскрытие."
                        else "Кожа / мягкие ткани (п/о): амоксициллин/клавуланат 875/125 мг 2 р/сут или цефалексин/цефуроксим аксетил; при абсцессе — вскрытие."
                    )
                    else -> recommendations.add("База (п/о): амоксициллин/клавуланат или цефуроксим аксетил в зависимости от локализации.")
                }
            } else {
                // Hospital / IV regimens
                when {
                    hasCns -> {
                        if (needPseudo || riskEsbl) {
                            recommendations.add("ЦНС + риск резистентности: меропенем в/в (взрослые: 2 г каждые 8 ч, продлённая инфузия 3–4 ч).")
                        } else {
                            recommendations.add("ЦНС: $ceph3DoseCns + ванкомицин (при риске резистентного пневмококка/MRSA).")
                        }
                        incompatibilities.add("Цефазолин, макролиды, клиндамицин и аминогликозиды плохо проникают через ГЭБ — НЕ применять при менингите!")
                    }
                    needPseudo || riskEsbl || hasFn || (hasHap && riskPriorAbx) -> {
                        if (riskEsbl || hasSepsis) {
                            recommendations.add(
                                if (isPediatric) "Широкий спектр / БЛРС (ребёнок): меропенем в/в (по массе тела, продлённая инфузия 3–4 ч)."
                                else "Широкий спектр / БЛРС: меропенем 1–2 г в/в каждые 8 ч (продлённая инфузия 3–4 ч)."
                            )
                        } else {
                            recommendations.add(
                                if (isPediatric) "Антисинегнойная база (ребёнок): пиперациллин/тазобактам или цефепим в/в (по массе тела)."
                                else "Антисинегнойная база: пиперациллин/тазобактам 4,5 г в/в каждые 6–8 ч ИЛИ цефепим 2 г в/в каждые 8 ч (продлённая инфузия)."
                            )
                            if (needAnaerobe) {
                                recommendations.add("К цефепиму обязательно добавить метронидазол (у цефепима нет анаэробной активности).")
                            }
                        }
                        incompatibilities.add("Эртапенем НЕ активен против Pseudomonas aeruginosa и Acinetobacter spp. — не применять при нозокомиальных инфекциях/ОРИТ!")
                        if (needAnaerobe) {
                            incompatibilities.add("Дублирование спектра: НЕ добавляйте метронидазол к меропенему или пиперациллин/тазобактаму (они уже перекрывают анаэробы).")
                        }
                    }
                    hasIai || hasGyn -> {
                        recommendations.add(
                            if (isPediatric) "Живот / малый таз (ребёнок): $ceph3 в/в + метронидазол в/в ИЛИ амоксициллин/клавуланат в/в (по весу)."
                            else "Живот / малый таз: $ceph3 2 г в/в 1 р/сут + метронидазол 500 мг в/в каждые 8 ч ИЛИ амоксициллин/клавуланат 1,2 г в/в каждые 8 ч."
                        )
                    }
                    hasCap -> {
                        if (hasSepsis) {
                            recommendations.add(
                                if (isPediatric) "Тяжёлая ВП (ребёнок): $ceph3 в/в + макролид (азитромицин/кларитромицин) по массе тела."
                                else "Тяжёлая ВП: $ceph3 2 г в/в 1 р/сут + азитромицин 500 мг в/в 1 р/сут (или левофлоксацин)."
                            )
                        } else {
                            recommendations.add(
                                if (isPediatric) "ВП (ребёнок, стационар): ампициллин или амоксициллин/клавуланат в/в, либо $ceph3 в/в ± макролид."
                                else "ВП (стационар): амоксициллин/клавуланат 1,2 г в/в каждые 8 ч ИЛИ $ceph3 1–2 г/сут ± макролид."
                            )
                        }
                    }
                    hasUti -> recommendations.add(
                        if (isPediatric) "Пиелонефрит (ребёнок): $ceph3 в/в (альтернатива — аминогликозид по массе тела и СКФ)."
                        else "Пиелонефрит / осложнённая ИМП: $ceph3 1–2 г/сут в/в ИЛИ ципрофлоксацин / левофлоксацин."
                    )
                    hasEnt -> recommendations.add(
                        if (isPediatric) "ЛОР / ЧЛХ (ребёнок, стационар): амоксициллин/клавуланат в/в или $ceph3 + клиндамицин/метронидазол при абсцессе."
                        else "ЛОР / ЧЛХ (стационар): амоксициллин/клавуланат 1,2 г в/в каждые 8 ч или $ceph3 + метронидазол при абсцессе."
                    )
                    hasSsti -> recommendations.add(
                        if (isPediatric) "Кожа / кости / парапроктит (ребёнок): цефазолин / амоксициллин/клавуланат в/в (при парапроктите + метронидазол)."
                        else "Кожа / кости / парапроктит: амоксициллин/клавуланат 1,2 г в/в каждые 8 ч ИЛИ $ceph3 + метронидазол (при парапроктите/флегмоне)."
                    )
                    hasGi -> recommendations.add(
                        if (isPediatric) "Кишечная инфекция / C. difficile (ребёнок): при C. difficile — ванкомицин п/о (по весу); при инвазивной ОКИ — $ceph3 или азитромицин."
                        else "Кишечная инфекция / C. difficile: при C. difficile — ванкомицин п/о 125 мг 4 р/сут (или фидаксомицин); при тяжёлой инвазивной ОКИ — $ceph3 в/в."
                    )
                    else -> recommendations.add("База: амоксициллин/клавуланат или $ceph3 в/в в зависимости от очага и тяжести.")
                }
            }

            if (allergyMode == 1) {
                incompatibilities.add("Нетяжёлая сыпь на пенициллины: избегайте пенициллинов; цефалоспорины III–IV поколений и карбапенемы обычно переносимы под наблюдением.")
                incompatibilities.addAll(db.crossAllergyRules.drop(1))
            }
        }

        if (riskMrsa || (hasSsti && hasSepsis)) {
            recommendations.add(
                if (isPediatric) "Анти-MRSA (ребёнок): ванкомицин в/в (по массе тела, ТЛМ) ИЛИ линезолид в/в/п/о (по возрасту и весу)."
                else "Анти-MRSA компонент: ванкомицин (нагрузка 25–30 мг/кг, далее 15 мг/кг каждые 12 ч) ИЛИ линезолид 600 мг в/в/п/о каждые 12 ч."
            )
            incompatibilities.add("Ванкомицин действует ТОЛЬКО на Гр+ флору — не использовать в монотерапии при подозрении на Гр− или смешанную инфекцию.")
        }

        if (isPediatric) {
            recommendations.add("Педиатрия (Приказ МЗ РБ № 251): все дозы рассчитываются на массу тела (мг/кг); у детей приоритет у цефотаксима (цефтриаксон — только через врачебный консилиум).")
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

    val combinedLower = (recommendations + resistanceSummaries.flatMap { it.possibleAbx })
        .joinToString("\n").lowercase()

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

    // Forbidden combinations from antibiotics_522.json
    val hasMultipleAreas = selectedAreas.size >= 2 || resistanceSummaries.isNotEmpty()
    db.forbiddenCombinations.forEach { (combo, reason) ->
        if (matchesForbiddenCombo(combo, combinedLower, hasMultipleAreas)) {
            incompatibilities.add("$combo: $reason")
        }
    }

    // Mandatory actions
    actions.add("Забор посевов (кровь × 2, моча/мокрота/отделяемое очага) ДО первой дозы АБ (не задерживать > 45–60 мин при шоке).")
    if (needSourceControl || hasIai || hasSsti) {
        actions.add("Контроль очага (Source Control): дренирование, вскрытие абсцесса, удаление инфицированного катетера.")
    }
    if (hasSepsis && isHospital) {
        actions.add("При сепсисе / ОРИТ: первая доза в течение 1 часа + продлённая инфузия β-лактамов (3–4 ч).")
    }
    if (reserveDrugs.isNotEmpty()) {
        actions.add("Препараты резерва (Приложение 4): требуется согласование по п. 2 Приказа МЗ РБ № 522.")
    }
    actions.add("Переоценка схемы через 48–72 часа (посевы, деэскалация и критерии IVOS).")

    return AbxSimplifiedResult(
        recommendations = recommendations,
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

    if (result.recommendations.isNotEmpty()) {
        append("\nРекомендуемая схема:\n")
        result.recommendations.forEach { append("• $it\n") }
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
            // Result 1: Recommended empirical regimen
            if (result.recommendations.isNotEmpty()) {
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
                            Text(
                                "Рекомендуемая схема",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.8.sp * cardScale,
                                color = if (result.hospitalizationWarning) errorColor else primary
                            )
                            FormattedClinicalLines(
                                result.recommendations.joinToString("\n"),
                                cardScale,
                                if (result.hospitalizationWarning) errorColor else primary
                            )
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
