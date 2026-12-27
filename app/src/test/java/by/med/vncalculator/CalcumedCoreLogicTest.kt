package by.med.vncalculator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CalcumedCoreLogicTest {

    @Test
    fun bedsideSchwartz_calculatesPediatricGfrAccurately() {
        val gfr1 = calculateBedsideSchwartzGfr(heightCm = 120.0, scrMicromolPerL = 60.0)
        assertNotNull(gfr1)
        assertEquals(73.0, gfr1!!, 0.01)

        val gfr2 = calculateBedsideSchwartzGfr(heightCm = 100.0, scrMicromolPerL = 100.0)
        assertNotNull(gfr2)
        assertEquals(36.5, gfr2!!, 0.01)

        assertNull(calculateBedsideSchwartzGfr(heightCm = null, scrMicromolPerL = 60.0))
        assertNull(calculateBedsideSchwartzGfr(heightCm = 120.0, scrMicromolPerL = null))
        assertNull(calculateBedsideSchwartzGfr(heightCm = 120.0, scrMicromolPerL = 0.0))
    }

    @Test
    fun cockcroftGault_doesNotDoubleCountHeightBsa() {
        val withoutHeight = calculateCockcroftGaultCrCl(
            scrMicromolPerL = 95.0,
            ageYears = 35.0,
            weightKg = 100.0,
            heightCm = null,
            isFemale = false
        )
        val withHeight = calculateCockcroftGaultCrCl(
            scrMicromolPerL = 95.0,
            ageYears = 35.0,
            weightKg = 100.0,
            heightCm = 190.0,
            isFemale = false
        )
        assertNotNull(withoutHeight)
        assertEquals(withoutHeight!!, withHeight!!, 0.001)
        // ((140 - 35) * 100 * 1.0) / (0.814 * 95) = 135.78
        assertEquals(135.78, withoutHeight, 0.1)
    }

    @Test
    fun ckdEpi2021_andDeindexedGfr_areClinicallyConsistent() {
        val gfr = calculateCkdEpi2021(scrMicromolPerL = 95.0, ageYears = 35.0, isFemale = false)
        assertNotNull(gfr)
        assertTrue(gfr!! in 85.0..95.0)

        val deindexed = calculateDeindexedGfr(gfrPer173 = gfr, weightKg = 100.0, heightCm = 190.0)
        assertNotNull(deindexed)
        assertTrue(deindexed!! > gfr)
    }

    @Test
    fun extractMatchedRenalRegimen_vancomycinDoesNotMatchLoadingDoseRange() {
        val vancRenal = """
            • Нагрузочная доза полная (15–20 мг/кг)
            • далее: КК 31–50 — 1 г каждые 12 ч
            • КК 16–30 — 1 г каждые 24 ч
            • КК 6–15 — 0,5 г каждые 24 ч
            • КК < 5 — 0,5 г каждые 48 ч (контроль остаточной концентрации 15–20 мг/л)
        """.trimIndent()

        val at18 = extractMatchedRenalRegimen(vancRenal, 18.0)
        assertNotNull(at18)
        assertTrue("Expected 1 г каждые 24 ч, got: $at18", at18!!.contains("1 г каждые 24 ч"))

        // Fractional boundary between 6-15 and 16-30 falls safely to stricter band (6-15)
        val at155 = extractMatchedRenalRegimen(vancRenal, 15.5)
        assertNotNull(at155)
        assertTrue("Expected 0.5 г каждые 24 ч, got: $at155", at155!!.contains("0.5 г каждые 24 ч"))

        // Exact boundary 5.0 between < 5 and 6-15 falls safely to < 5
        val at5 = extractMatchedRenalRegimen(vancRenal, 5.0)
        assertNotNull(at5)
        assertTrue("Expected 0.5 г каждые 48 ч, got: $at5", at5!!.contains("0.5 г каждые 48 ч"))
    }

    @Test
    fun extractMatchedRenalRegimen_handlesTobramycinCefiximeNitrofurantoinLevofloxacin() {
        // Tobramycin: '24–48 ч' must NOT match as GFR 35
        val tobraRenal = "Увеличение интервала до 24–48 ч и снижение дозы по КК/СКФ и ТЛМ"
        assertNull(extractMatchedRenalRegimen(tobraRenal, 35.0))

        // Cefixime: GFR 20.0 (gap between < 20 and 21–60) must match stricter < 20
        val cefiximeRenal = "КК 21–60: 300 мг/сут; КК < 20: 200 мг/сут"
        assertEquals("200 мг/сут", extractMatchedRenalRegimen(cefiximeRenal, 20.0))
        assertEquals("300 мг/сут", extractMatchedRenalRegimen(cefiximeRenal, 35.0))

        // Nitrofurantoin: '< 30–45 мл/мин' must trigger at both 15 and 35, not at 60
        val nitroRenal = "ПРОТИВОПОКАЗАНЫ при КК / СКФ < 30–45 мл/мин (не создают концентрации в моче, риск полинейропатии!)"
        assertNotNull(extractMatchedRenalRegimen(nitroRenal, 15.0))
        assertNotNull(extractMatchedRenalRegimen(nitroRenal, 35.0))
        assertNull(extractMatchedRenalRegimen(nitroRenal, 60.0))

        // Levofloxacin: GFR 8 must NOT silently pick TB-only regimen ('при ТБ')
        val levoRenal = """
            • КК 20–49: 500 мг нагрузка, далее 250 мг 1 р/сут
            • КК 10–19: 500 мг нагрузка, далее 125–250 мг каждые 24–48 ч
            • КК < 30 при ТБ — 750–1000 мг 3 раза в неделю
        """.trimIndent()
        assertNull(extractMatchedRenalRegimen(levoRenal, 8.0))
        assertTrue(extractMatchedRenalRegimen(levoRenal, 15.0)!!.contains("125–250"))

        // Teicoplanin & Fosfomycin: em-dash separator ' — 33 %' or ' — 20–30 %' must NOT confuse '< 30' / '< 10'
        val teicoRenal = "• Снижение дозы с 4-х суток терапии: КК 30–80 — 50 % дозы каждые 24 ч\n• КК < 30 — 33 % дозы каждые 24 ч"
        assertTrue(extractMatchedRenalRegimen(teicoRenal, 32.0)!!.contains("50 %"))
        assertTrue(extractMatchedRenalRegimen(teicoRenal, 25.0)!!.contains("33 %"))

        val fosfoRenal = "• В/в форма: КК 30–40 — 70 % суточной дозы\n• КК 20–30 — 60 %\n• КК 10–20 — 40 %\n• КК < 10 — 20–30 %"
        assertTrue(extractMatchedRenalRegimen(fosfoRenal, 15.0)!!.contains("40 %"))
        assertTrue(extractMatchedRenalRegimen(fosfoRenal, 8.0)!!.contains("20–30 %"))
    }

    @Test
    fun buildExactCalculatedDoseLine_warnsOnLowGfrWhenNoNumericRuleMatches() {
        val tobra = DrugCalculatorEntry(
            id = "tobramycin",
            name = "Тобрамицин",
            atcCode = "J01GB01",
            group = "Аминогликозиды",
            isReserve = false,
            formsAvailable = "р-р",
            adultStandardDose = "3–5 мг/кг/сут в 1 введение",
            pediatricDosing = "10 мг/кг/сут",
            renalAdjustment = "Увеличение интервала до 24–48 ч и снижение дозы по КК/СКФ и ТЛМ",
            hepaticAdjustment = "Не требуется",
            pregnancyLactation = "Не рекомендуется",
            administration = "в/в",
            warningsAndInteractions = ""
        )
        val line = buildExactCalculatedDoseLine(
            drug = tobra,
            isChild = false,
            weightKg = 75.0,
            ageYears = 60.0,
            gfrValue = 18.0,
            hasRenalInput = true,
            renalMode = RenalCalcMode.CKD
        )
        assertTrue("Expected renal adjustment warning, got: $line", line.contains("требуется коррекция/контроль"))
        assertTrue(line.contains("24–48"))
    }

    @Test
    fun multiplyMgPerKg_preservesPerDayAndHandlesCombinedRatios() {
        val daily = multiplyMgPerKg("30–50 мг/кг/сут в 2–3 приема", 10.0)
        assertEquals("300–500 мг/сут в 2–3 приема", daily)

        val single = multiplyMgPerKg("15 мг/кг каждые 12 ч", 20.0)
        assertEquals("300 мг каждые 12 ч", single)

        val combo = multiplyMgPerKg("20/5–40/10 мг/кг/сут в 3 приема", 10.0)
        assertEquals("200/50–400/100 мг/сут в 3 приема", combo)
    }

    @Test
    fun pickPediatricClauseForAge_respectsMonthsLowerBound() {
        val meropenemPed = """
            • < 3 мес: 20 мг/кг каждые 8–12 ч
            • 3 мес–11 лет (< 50 кг): 10–20 мг/кг каждые 8 ч
            • ≥ 50 кг: взрослые дозы
        """.trimIndent()

        val infant = pickPediatricClauseForAge(meropenemPed, 0.08) // ~1 мес
        assertTrue("Expected < 3 мес clause, got: $infant", infant.contains("20 мг/кг каждые 8–12 ч"))

        val child = pickPediatricClauseForAge(meropenemPed, 3.0)
        assertTrue("Expected 3 мес–11 лет clause, got: $child", child.contains("10–20 мг/кг каждые 8 ч"))
    }

    @Test
    fun vnCalculatorEngine_mergesOverlappingAndNestedPeriodsWithoutDoubleCounting() {
        val p1 = SickLeavePeriod(
            id = 1,
            startDate = LocalDate.of(2026, 1, 1),
            endDate = LocalDate.of(2026, 1, 10)
        )
        val p2 = SickLeavePeriod(
            id = 2,
            startDate = LocalDate.of(2026, 1, 5),
            endDate = LocalDate.of(2026, 1, 15)
        )
        assertEquals(15, VnCalculatorEngine.calculateTotalUniqueDays(listOf(p1, p2)))
        val lastCase = VnCalculatorEngine.calculateLastContinuousCase(listOf(p1, p2))
        assertEquals(LocalDate.of(2026, 1, 1) to 15, lastCase)

        // With gap before next period
        val p3 = SickLeavePeriod(
            id = 3,
            startDate = LocalDate.of(2026, 1, 20),
            endDate = LocalDate.of(2026, 1, 25)
        )
        assertEquals(21, VnCalculatorEngine.calculateTotalUniqueDays(listOf(p1, p2, p3)))
        assertEquals(LocalDate.of(2026, 1, 20) to 6, VnCalculatorEngine.calculateLastContinuousCase(listOf(p1, p2, p3)))
    }

    @Test
    fun vnCalculatorEngine_milestonesAndEndDateAreExact() {
        val start = LocalDate.of(2026, 3, 1)
        assertEquals(LocalDate.of(2026, 3, 10), VnCalculatorEngine.calculateEndDate(start, 10))
        val milestones = VnCalculatorEngine.calculateMilestones(start)
        assertEquals(listOf(10, 30, 60, 90, 120), milestones.map { it.dayNumber })
        assertTrue(milestones.last().isLimitReached)
    }

    @Test
    fun appUpdater_versionComparisonWorks() {
        assertTrue(AppUpdater.isNewerVersion("2.0", "1.7.1"))
        assertTrue(AppUpdater.isNewerVersion("1.8", "1.7"))
        assertTrue(AppUpdater.isNewerVersion("v1.7.1", "1.7"))
        assertFalse(AppUpdater.isNewerVersion("1.7", "1.7"))
        assertFalse(AppUpdater.isNewerVersion("1.6", "1.7"))
    }

    @Test
    fun appUpdater_managedForceUpdateTagsWork() {
        assertTrue(AppUpdater.isMandatoryRelease("[FORCE]\nКритическое обновление приказов", "2.0"))
        assertTrue(AppUpdater.isMandatoryRelease("MIN_VERSION: 2.1\nВажное обновление", "2.0"))
        assertFalse(AppUpdater.isMandatoryRelease("MIN_VERSION: 2.0\nВажное обновление", "2.0"))
        assertFalse(AppUpdater.isMandatoryRelease("Обычное обновление интерфейса", "2.0"))

        val cleaned = AppUpdater.stripControlTags("[FORCE]\nMIN_VERSION: 2.1\n• Обновлена база № 1201")
        assertEquals("• Обновлена база № 1201", cleaned)
    }

    @Test
    fun dispensaryEntry_clipboardTextExcludesRegulatoryRef() {
        val entry = DispensaryEntry(
            populationType = "Взрослые",
            chapter = "Класс II",
            icdCode = "C00",
            diagnosis = "Тестовый диагноз",
            shortObserver = "Онколог",
            specialistsAndTerm = "Онколог — 1 раз в год",
            mandatoryExams = listOf("ОАК"),
            regulatoryRef = "Приказ МЗ РБ № 1201 • Прил. 1, п. 1"
        )
        val clip = entry.toClipboardText()
        assertFalse(clip.contains("Приказ МЗ РБ № 1201"))
        assertFalse(clip.contains("Прил. 1, п. 1"))
        assertTrue(clip.contains("Тестовый диагноз"))
    }

    @Test
    fun icd10Query_matchesLatinCyrillicAndRanges() {
        assertTrue(matchesIcd10Query(listOf("K35.0–K35.9"), "K35.3"))
        assertTrue(matchesIcd10Query(listOf("K35.0–K35.9"), "К35.3")) // Cyrillic К
        assertTrue(matchesIcd10Query(listOf("S52"), "s52.5"))
        assertTrue(matchesIcd10Query(listOf("C00–C14"), "С05")) // Cyrillic С
        assertTrue(matchesIcd10Query(listOf("M54"), "М54.2")) // Cyrillic М
        assertFalse(matchesIcd10Query(listOf("K35.0–K35.9"), "K40"))
    }

    @Test
    fun clinicalProtocolsSearch_matchesAllWordsInSameParagraphOnly() {
        val stems = ClinicalProtocolsRepository.extractSearchStems("лечение гипертензии")
        assertEquals(2, stems.size)

        val sameParagraph = "Для лечения артериальной гипертензии назначаются ингибиторы АПФ."
        val otherParagraph = "Лечение проводится в амбулаторных условиях.\n\nФакторы риска гипертензии включают курение."

        assertTrue(ClinicalProtocolsRepository.paragraphContainsAllStems(sameParagraph, stems))
        assertTrue(ClinicalProtocolsRepository.findMatchingParagraphs(otherParagraph, stems).isEmpty())
        assertEquals(1, ClinicalProtocolsRepository.findMatchingParagraphs(sameParagraph, stems).size)

        // Word-start boundary check: 'астм' must not match inside 'пластмасса'
        val astmaStems = ClinicalProtocolsRepository.extractSearchStems("астма")
        assertFalse(ClinicalProtocolsRepository.paragraphContainsAllStems("изделие из пластмассы", astmaStems))
        assertTrue(ClinicalProtocolsRepository.paragraphContainsAllStems("бронхиальная астма", astmaStems))
    }

    @Test
    fun medicalCalculators_keyFormulasAndConvertersAreAccurate() {
        val ckd = MedicalCalculatorsEngine.evaluateMedicalCalculator(
            "ckd_epi_creatinine",
            mapOf("age_years" to "50", "sex" to "male", "creatinine_value" to "88.4", "creatinine_unit" to "umol_L")
        )
        assertNotNull(ckd)
        assertTrue("Expected eGFR ~88-96, got ${ckd!!.primaryValue}", ckd.primaryValue.replace(',', '.').toDouble() in 85.0..98.0)

        val park = MedicalCalculatorsEngine.evaluateMedicalCalculator(
            "parkland_baxter_burns",
            mapOf("weight_kg" to "70", "burn_area_pct" to "20", "age_over_50" to "false", "inhalation_or_electro" to "true")
        )
        assertEquals("5600", park?.primaryValue)

        val qtc = MedicalCalculatorsEngine.evaluateMedicalCalculator(
            "qtc_bazett_framingham_fridericia",
            mapOf("qt_ms" to "400", "rr_sec" to "1.0")
        )
        assertEquals("400", qtc?.primaryValue)

        val pf = MedicalCalculatorsEngine.evaluateMedicalCalculator(
            "respiratory_index_pf_ratio",
            mapOf("pao2_mmhg" to "80", "fio2_frac" to "0.5")
        )
        assertEquals("160", pf?.primaryValue)

        val ca = MedicalCalculatorsEngine.evaluateMedicalCalculator(
            "albumin_corrected_calcium",
            mapOf("ca_total_mmol" to "2.0", "albumin_g_l" to "30")
        )
        assertEquals("2,20", ca?.primaryValue)

        val map = MedicalCalculatorsEngine.evaluateMedicalCalculator(
            "map_and_cpp",
            mapOf("sbp" to "120", "dbp" to "60")
        )
        assertEquals("80", map?.primaryValue)

        val si = MedicalCalculatorsEngine.evaluateMedicalCalculator(
            "shock_index_algover",
            mapOf("hr" to "120", "sbp" to "80")
        )
        assertEquals("1,50", si?.primaryValue)

        val convCr = MedicalCalculatorsEngine.convertMedicalUnit("creatinine_conv", 88.4, true).first
        assertEquals(1.0, convCr, 0.01)
        val convBili = MedicalCalculatorsEngine.convertMedicalUnit("bilirubin_conv", 17.1, true).first
        assertEquals(1.0, convBili, 0.01)
        val convUrea = MedicalCalculatorsEngine.convertMedicalUnit("urea_bun_conv", 10.0, true).first
        assertEquals(28.0, convUrea, 0.01)
        val convGlu = MedicalCalculatorsEngine.convertMedicalUnit("glucose_conv", 5.5, true).first
        assertEquals(99.1, convGlu, 0.2)
        val convChol = MedicalCalculatorsEngine.convertMedicalUnit("cholesterol_conv", 5.0, true).first
        assertEquals(193.35, convChol, 0.2)
        val convCa = MedicalCalculatorsEngine.convertMedicalUnit("calcium_conv", 2.5, true).first
        assertEquals(10.02, convCa, 0.05)
    }

    @Test
    fun dispensary173_filtersByAgeAndSexAccurately() {
        val sampleData = Dispensary173Data(
            title = "Диспансеризация",
            legalRef = "Пост. № 173",
            periodicityRules = listOf(
                Dispensary173PeriodicityRule("age_18_39", "18–39 лет", "1 раз в 3 года", "1 рабочий день"),
                Dispensary173PeriodicityRule("age_40_pre_pension", "40+", "1 раз в год", "1 рабочий день"),
                Dispensary173PeriodicityRule("pension_and_5y_before", "Пенсионный", "1 раз в год", "2 рабочих дня")
            ),
            physicalAndRiskForm2u = emptyList(),
            notes = emptyList(),
            exams = listOf(
                Dispensary173Exam("oak", "ОАК", 18, 120, "all", "1 раз в 3 года", "1 раз в год", "", ""),
                Dispensary173Exam("iop", "ВГД", 40, 120, "all", "", "1 раз в год", "", ""),
                Dispensary173Exam("mammography", "Маммография", 49, 58, "female", "", "1 раз в 3 года", "", ""),
                Dispensary173Exam("psa", "ПСА", 50, 65, "male", "", "1 раз в 2 года", "", "")
            )
        )
        val woman54 = buildDispensary173Plan(sampleData, ageYears = 54, isFemale = true)
        assertEquals("2 рабочих дня", woman54.workdays)
        assertTrue(woman54.exams.any { it.exam.id == "mammography" })
        assertTrue(woman54.exams.any { it.exam.id == "iop" })
        assertFalse(woman54.exams.any { it.exam.id == "psa" })

        val man55 = buildDispensary173Plan(sampleData, ageYears = 55, isFemale = false)
        assertEquals("1 рабочий день", man55.workdays)
        assertTrue(man55.exams.any { it.exam.id == "psa" })
        assertFalse(man55.exams.any { it.exam.id == "mammography" })
    }

    @Test
    fun vteDrugDose_enforcesRenalContraindicationsAndWeightDosing() {
        val riva = VteDrugEntry(
            id = "rivaroxaban", name = "Ривароксабан", group = "ПОАК",
            prophylactic = "10 мг", therapeutic = "15 мг 2 р/сут",
            renalCutoffs = "КК < 15 противопоказан", minCrClAvoid = 15, reduceCrCl = 30, legalRef = "Пост. № 17"
        )
        val blocked = calculateVteDrugDose(riva, isTherapeutic = true, weightKg = 80.0, ageYears = 65.0, crClMlMin = 12.0)
        assertTrue(blocked.isContraindicated)

        val enox = VteDrugEntry(
            id = "enoxaparin", name = "Эноксапарин", group = "НМГ",
            prophylactic = "40 мг", therapeutic = "1 мг/кг 2 р/сут",
            renalCutoffs = "КК 15–30: 1 р/сут", minCrClAvoid = 15, reduceCrCl = 30, legalRef = "Пост. № 17"
        )
        val renalAdj = calculateVteDrugDose(enox, isTherapeutic = true, weightKg = 80.0, ageYears = 65.0, crClMlMin = 24.0)
        assertFalse(renalAdj.isContraindicated)
        assertTrue(renalAdj.headline.contains("80 мг") && renalAdj.headline.contains("1 раз в сутки"))
        assertNotNull(renalAdj.warning)
    }

    @Test
    fun matchesIcd10Query_supportsRangesExactAndCyrillicLookalikes() {
        assertTrue(matchesIcd10Query(listOf("S00–T88"), "S72"))
        assertTrue(matchesIcd10Query(listOf("S00–T88"), "S52.5"))
        assertTrue(matchesIcd10Query(listOf("O00–O99", "Z34–Z39"), "О80")) // Cyrillic О
        assertTrue(matchesIcd10Query(listOf("A00–R99", "U07.1–U07.2"), "J06.9"))
        assertTrue(matchesIcd10Query(listOf("T90–T98"), "T91.1"))
        assertFalse(matchesIcd10Query(listOf("T90–T98"), "S72"))
        assertFalse(matchesIcd10Query(listOf("Z02.3"), "Z76.3"))
    }

    @Test
    fun buildDispensary173ChecklistText_includesPatientExamsAndRecommendations() {
        val sampleData = Dispensary173Data(
            title = "Диспансеризация",
            legalRef = "Пост. № 173",
            periodicityRules = listOf(
                Dispensary173PeriodicityRule("age_40_pre_pension", "40 лет и старше", "1 раз в год", "1 рабочий день")
            ),
            physicalAndRiskForm2u = listOf("Анкетирование по форме 2/у-ДВ"),
            notes = listOf("Обязательная оценка факторов риска ХНИЗ"),
            exams = listOf(
                Dispensary173Exam("oak", "ОАК", 18, 120, "all", "1 раз в 3 года", "1 раз в год", "Натощак", "Пост. № 173")
            )
        )
        val plan = buildDispensary173Plan(sampleData, ageYears = 45, isFemale = true)
        val text = buildDispensary173ChecklistText(sampleData, plan, ageYears = 45, isFemale = true)
        assertTrue(text.contains("45 лет"))
        assertTrue(text.contains("Женский"))
        assertTrue(text.contains("1. ОАК — 1 раз в год (Натощак)"))
        assertTrue(text.contains("Анкетирование по форме 2/у-ДВ"))
        assertTrue(text.contains("Обязательная оценка факторов риска ХНИЗ"))
    }

    @Test
    fun medicalCalculatorsV29_keySuitesAndVisibleIfWork() {
        val ckd = MedicalCalculatorsEngine.evaluateMedicalCalculator(
            "gfr_and_ccr_calculator",
            mapOf("tab_mode" to "stable_ckd_epi", "age_years" to "50", "sex" to "male", "creatinine_umol_l" to "88.4")
        )
        assertNotNull(ckd)
        assertTrue(ckd!!.primaryValue.replace(',', '.').toDouble() in 85.0..98.0)

        val aki = MedicalCalculatorsEngine.evaluateMedicalCalculator(
            "gfr_and_ccr_calculator",
            mapOf("tab_mode" to "aki_jelliffe", "age_years" to "60", "sex" to "female", "creatinine_umol_l" to "176.8")
        )
        assertNotNull(aki)
        assertTrue(aki!!.details.contains("Jelliffe"))

        val caprini = MedicalCalculatorsEngine.evaluateMedicalCalculator(
            "caprini_vte_score",
            mapOf("c2_age61" to "true", "c2_major" to "true", "c2_cancer" to "true")
        )
        assertEquals("6", caprini?.primaryValue)

        val hasBled = MedicalCalculatorsEngine.evaluateMedicalCalculator(
            "has_bled_score",
            mapOf("h_htn" to "true", "e_age" to "true", "s_stroke" to "true")
        )
        assertEquals("3", hasBled?.primaryValue)
        assertTrue(hasBled?.isWarning == true)

        val wellsPe = MedicalCalculatorsEngine.evaluateMedicalCalculator(
            "wells_dvt_and_pe",
            mapOf("tab_mode" to "wells_pe", "pe_dvt_signs" to "true", "pe_hr_gt_100" to "true")
        )
        assertEquals("4,5", wellsPe?.primaryValue)

        val grace = MedicalCalculatorsEngine.evaluateMedicalCalculator(
            "grace_acs_score",
            mapOf("age_years" to "65", "hr" to "100", "sbp" to "110", "creatinine_mg_dl" to "1.1", "killip" to "2", "st_deviation" to "true")
        )
        assertNotNull(grace)
        assertTrue(grace!!.primaryValue.toInt() > 140)

        assertTrue(MedicalCalculatorsEngine.evaluateVisibleIf("tab_mode != 'rehberg_tareev'", mapOf("tab_mode" to "stable_ckd_epi")))
        assertFalse(MedicalCalculatorsEngine.evaluateVisibleIf("tab_mode != 'rehberg_tareev'", mapOf("tab_mode" to "rehberg_tareev")))
        assertTrue(MedicalCalculatorsEngine.evaluateVisibleIf("(tab_mode == 'abg_interpret' && !chronic_resp)", mapOf("tab_mode" to "abg_interpret", "chronic_resp" to "false")))
    }

    @Test
    fun antibioticsJson_containsParaproctitis() {
        val file = java.io.File("src/main/assets/antibiotics_522.json")
        val content = if (file.exists()) file.readText() else java.io.File("app/src/main/assets/antibiotics_522.json").readText()
        assertTrue("Expected парапроктит in antibiotics_522.json", content.lowercase().contains("парапроктит"))
    }

    @Test
    fun sharedIndicators_unitConversionsAutoBmiStaleAndConflictsWork() {
        val creatGroup = UnitGroupDef(
            id = "creatinine",
            name = "Креатинин",
            baseUnitKey = "umol_L",
            units = listOf(
                UnitOptionDef("umol_L", "мкмоль/л", 1.0, 1),
                UnitOptionDef("mg_dL", "мг/дл", 88.4, 2)
            )
        )
        val bilGroup = UnitGroupDef(
            id = "bilirubin",
            name = "Билирубин",
            baseUnitKey = "umol_L",
            units = listOf(
                UnitOptionDef("umol_L", "мкмоль/л", 1.0, 1),
                UnitOptionDef("mg_dL", "мг/дл", 17.1, 2)
            )
        )
        val albGroup = UnitGroupDef(
            id = "albumin",
            name = "Альбумин",
            baseUnitKey = "g_L",
            units = listOf(
                UnitOptionDef("g_L", "г/л", 1.0, 1),
                UnitOptionDef("g_dL", "г/дл", 10.0, 2)
            )
        )
        val heightGroup = UnitGroupDef(
            id = "length_height",
            name = "Рост",
            baseUnitKey = "cm",
            units = listOf(
                UnitOptionDef("cm", "см", 1.0, 1),
                UnitOptionDef("m", "м", 100.0, 2)
            )
        )
        val rrHrGroup = UnitGroupDef(
            id = "cardiac_rr_hr",
            name = "RR / ЧСС",
            baseUnitKey = "rr_sec",
            units = listOf(
                UnitOptionDef("rr_sec", "RR (сек)", 1.0, 2),
                UnitOptionDef("hr_bpm", "ЧСС (уд/мин)", 1.0, 0, isReciprocal60 = true)
            )
        )

        assertEquals(1.0, creatGroup.convert(88.4, "umol_L", "mg_dL"), 0.01)
        assertEquals(88.4, creatGroup.convert(1.0, "mg_dL", "umol_L"), 0.1)
        assertEquals(1.0, bilGroup.convert(17.1, "umol_L", "mg_dL"), 0.01)
        assertEquals(4.0, albGroup.convert(40.0, "g_L", "g_dL"), 0.01)
        assertEquals(1.8, heightGroup.convert(180.0, "cm", "m"), 0.01)
        assertEquals(60.0, rrHrGroup.convert(1.0, "rr_sec", "hr_bpm"), 0.1)

        val db = MedicalCalculatorsDb(
            version = "2.9",
            specialties = emptyList(),
            formulas = emptyList(),
            converters = emptyList(),
            unitGroups = mapOf("creatinine" to creatGroup, "length_height" to heightGroup),
            sharedIndicators = mapOf(
                "creatinine_serum" to SharedIndicatorDef("creatinine_serum", "Креатинин", "мкмоль/л", "creatinine"),
                "height_cm" to SharedIndicatorDef("height_cm", "Рост", "см", "length_height"),
                "weight_kg" to SharedIndicatorDef("weight_kg", "Масса тела", "кг", "")
            )
        )

        val state = SharedIndicatorsState()
        val t0 = 1_000_000L
        state.setIndicator("creatinine_serum", "1.0", "mg_dL", IndicatorSource.MANUAL, db, nowMs = t0)
        assertEquals("88.4", state.getDisplayValue("creatinine_serum", "umol_L", db))
        assertEquals("1", state.getDisplayValue("creatinine_serum", "mg_dL", db))

        // Auto-BMI
        state.setIndicator("weight_kg", "81", "кг", IndicatorSource.MANUAL, db, nowMs = t0)
        state.setIndicator("height_cm", "180", "cm", IndicatorSource.MANUAL, db, nowMs = t0)
        assertEquals("25", state.getDisplayValue("bmi", null, db))
        assertEquals(IndicatorSource.CALCULATOR, state.entries["bmi"]?.source)

        // Stale after 2h
        assertFalse(state.isStale(t0 + SharedIndicatorsState.STALE_THRESHOLD_MS - 1))
        assertTrue(state.isStale(t0 + SharedIndicatorsState.STALE_THRESHOLD_MS + 1))

        // Manual override conflict detection
        val conflicts = state.checkIncomingConflicts(mapOf("creatinine_serum" to ("120" to "umol_L")), db)
        assertEquals(1, conflicts.size)
        assertEquals("creatinine_serum", conflicts.first().key)

        // Clear all
        state.clearAll()
        assertTrue(state.entries.isEmpty())
    }

    @Test
    fun splitCalculators_zeroTabsAndHandlersWork() {
        val file = java.io.File("src/main/assets/medical_calculators.json")
        val content = if (file.exists()) file.readText() else java.io.File("app/src/main/assets/medical_calculators.json").readText()
        assertFalse("Expected zero remaining tabs arrays", content.contains("\"tabs\":"))

        assertEquals("4,5", MedicalCalculatorsEngine.evaluateMedicalCalculator("wells_pe", mapOf("pe_dvt_signs" to "true", "pe_hr_gt_100" to "true"))?.primaryValue)
        assertEquals("2", MedicalCalculatorsEngine.evaluateMedicalCalculator("wells_dvt", mapOf("active_cancer" to "true", "dvt_tenderness" to "true"))?.primaryValue)
        assertNotNull(MedicalCalculatorsEngine.evaluateMedicalCalculator("ckd_epi_mdrd", mapOf("age_years" to "50", "sex" to "male", "creatinine_umol_l" to "88.4")))
        assertNotNull(MedicalCalculatorsEngine.evaluateMedicalCalculator("dic_sic_stage1", mapOf("platelets" to "90", "inr" to "1.5", "sofa_total" to "2")))
        assertNotNull(MedicalCalculatorsEngine.evaluateMedicalCalculator("dic_isth_stage2", mapOf("platelets" to "40", "fibrin_marker_level" to "2", "pt_prolongation_sec" to "4", "fibrinogen" to "0.8")))

        val icuOff = MedicalCalculatorsEngine.evaluateMedicalCalculator(
            "fluid_icu_balance",
            mapOf("weight_kg" to "70", "base_profile" to "icu_adult", "diuresis_ml" to "1500", "has_gi_losses" to "false", "gastric_loss_ml" to "1000")
        )
        val icuOn = MedicalCalculatorsEngine.evaluateMedicalCalculator(
            "fluid_icu_balance",
            mapOf("weight_kg" to "70", "base_profile" to "icu_adult", "diuresis_ml" to "1500", "has_gi_losses" to "true", "gastric_loss_ml" to "1000")
        )
        assertNotNull(icuOff); assertNotNull(icuOn)
        assertTrue(icuOn!!.primaryValue.toInt() > icuOff!!.primaryValue.toInt())

        assertNotNull(MedicalCalculatorsEngine.evaluateMedicalCalculator("fluid_water_deficit", mapOf("deficit_method" to "na_plasma", "weight_kg" to "70", "sex" to "male", "na_plasma" to "154")))
        assertNotNull(MedicalCalculatorsEngine.evaluateMedicalCalculator("fluid_water_deficit", mapOf("deficit_method" to "ht_randall", "weight_kg" to "70", "sex" to "male", "ht" to "55")))
    }

    @Test
    fun calculatorRefinements_surgeryDiarrheaAgeAndBackStackWork() {
        val file = java.io.File("src/main/assets/medical_calculators.json")
        val content = if (file.exists()) file.readText() else java.io.File("app/src/main/assets/medical_calculators.json").readText()
        assertTrue("Expected surgery specialty", content.contains("\"id\": \"surgery\""))
        assertTrue("Expected Russian norepinephrine preset label", content.contains("Норэпинефрин (норадреналин)"))
        assertFalse("Expected no backtick leaks in JSON", content.contains("`stable_ckd_epi`"))

        // Elderly age (>65) triggers note and lower base rate
        val young = MedicalCalculatorsEngine.evaluateMedicalCalculator(
            "fluid_phys_requirement",
            mapOf("weight_kg" to "80", "base_profile" to "icu_adult", "age_years" to "40")
        )
        val elderly = MedicalCalculatorsEngine.evaluateMedicalCalculator(
            "fluid_phys_requirement",
            mapOf("weight_kg" to "80", "base_profile" to "icu_adult", "age_years" to "72")
        )
        assertNotNull(young); assertNotNull(elderly)
        assertTrue(elderly!!.primaryValue.toInt() < young!!.primaryValue.toInt())
        assertTrue(elderly.details.contains("65 лет"))

        // Diarrhea level enum adds 800 ml for moderate
        val noDiarrhea = MedicalCalculatorsEngine.evaluateMedicalCalculator(
            "fluid_icu_balance",
            mapOf("weight_kg" to "70", "base_profile" to "icu_adult", "diuresis_ml" to "1500", "has_gi_losses" to "true", "diarrhea_level" to "none")
        )
        val modDiarrhea = MedicalCalculatorsEngine.evaluateMedicalCalculator(
            "fluid_icu_balance",
            mapOf("weight_kg" to "70", "base_profile" to "icu_adult", "diuresis_ml" to "1500", "has_gi_losses" to "true", "diarrhea_level" to "moderate")
        )
        assertEquals(800, modDiarrhea!!.primaryValue.toInt() - noDiarrhea!!.primaryValue.toInt())

        // Back stack pops previous calculator before exiting to list
        val uiState = MedicalCalculatorsUiState()
        uiState.openCalculator("wells_pe")
        uiState.openCalculator("wells_dvt", fromRelated = true)
        assertEquals("wells_dvt", uiState.activeCalculatorId)
        uiState.navigateBack()
        assertEquals("wells_pe", uiState.activeCalculatorId)
        uiState.navigateBack()
        assertNull(uiState.activeCalculatorId)

        // Infusomat percent mode (0.2% x 4 ml / 50 ml = 0.16 mg/ml)
        val infPct = MedicalCalculatorsEngine.evaluateMedicalCalculator(
            "infusomat_calculator",
            mapOf(
                "direction" to "dose_to_rate",
                "prep_mode" to "from_percent",
                "stock_conc_pct" to "0.2",
                "ampoule_volume_ml" to "4",
                "final_volume_ml" to "50",
                "weight_kg" to "80",
                "dose_unit" to "mcg_kg_min",
                "dose_value" to "0.1"
            )
        )
        assertNotNull(infPct)
        assertTrue("Expected 0,160 мг/мл in details, got: ${infPct!!.details}", infPct.details.contains("0,160"))
        assertEquals("3,00", infPct.primaryValue)
    }

    @Test
    fun testUfhDosingAndTitrationModes() {
        // Start mode (no aPTT yet)
        val start = MedicalCalculatorsEngine.evaluateMedicalCalculator(
            "ufh_dosing_and_titration",
            mapOf(
                "pathology_mode" to "acs_cardio",
                "weight_kg" to "75",
                "syringe_ufh_iu" to "25000",
                "syringe_vol_ml" to "20",
                "aptt_input_mode" to "none_start_only"
            )
        )
        assertNotNull(start)
        assertEquals("900 ЕД/ч", start!!.primaryValue)
        assertTrue(start.details.contains("1. Болюс в/в: 4000 ЕД"))
        assertTrue(start.details.contains("2. Инфузомат: 900 ЕД/ч"))

        // Titration mode (R = 45/32 = 1.406 -> +40 U/kg bolus = 3000 U, +2 U/kg/h = +150 U/h)
        // Current speed = 0.7 ml/h * 1250 U/ml = 875 U/h -> new = 1025 U/h (0.8 ml/h)
        val titr = MedicalCalculatorsEngine.evaluateMedicalCalculator(
            "ufh_dosing_and_titration",
            mapOf(
                "pathology_mode" to "acs_cardio",
                "weight_kg" to "75",
                "syringe_ufh_iu" to "25000",
                "syringe_vol_ml" to "20",
                "aptt_input_mode" to "patient_and_control",
                "aptt_patient_sec" to "45",
                "aptt_control_sec" to "32",
                "current_rate_value" to "0.7",
                "current_rate_unit" to "ml_h"
            )
        )
        assertNotNull(titr)
        assertEquals("1025 ЕД/ч", titr!!.primaryValue)
        assertTrue(titr.isWarning)
        assertTrue("Expected repeat bolus 3000 ЕД, got: ${titr.details}", titr.details.contains("3000 ЕД"))
        assertTrue("Expected new speed 1025 ЕД/ч, got: ${titr.details}", titr.details.contains("1025 ЕД/ч"))
    }

    @Test
    fun testV22OverhaulCalculators() {
        // Water deficit Randall guards against negative when Ht <= norm
        val wdLow = MedicalCalculatorsEngine.evaluateMedicalCalculator(
            "fluid_water_deficit",
            mapOf("deficit_method" to "ht_randall", "weight_kg" to "75", "sex" to "male", "ht" to "22")
        )
        assertNotNull(wdLow)
        assertEquals("0", wdLow!!.primaryValue)

        // Dehydration % by weights: 75 -> 67.5 kg = 10% = 7500 ml
        val deh = MedicalCalculatorsEngine.evaluateMedicalCalculator(
            "fluid_dehydration_pct",
            mapOf("calc_mode" to "by_weights", "patient_group" to "adult", "weight_before_kg" to "75", "weight_now_kg" to "67.5")
        )
        assertNotNull(deh)
        assertEquals("7500", deh!!.primaryValue)
        assertTrue(deh.unit.contains("10,0%"))

        // Potassium deficit includes ml/h for both 7.5% and 4% KCl
        val kDef = MedicalCalculatorsEngine.evaluateMedicalCalculator(
            "potassium_deficit_kcl",
            mapOf("k_actual" to "2.5", "k_target" to "4.0", "weight_kg" to "70", "access_type" to "peripheral")
        )
        assertNotNull(kDef)
        assertTrue(kDef!!.details.contains("мл/ч"))

        // Full 17-parameter SAPS II computes score and mortality %
        val saps = MedicalCalculatorsEngine.evaluateMedicalCalculator(
            "saps2",
            mapOf("age_years" to "60", "gcs" to "15", "hr" to "85", "sbp" to "120", "temp_c" to "36.8", "admission_type" to "medical")
        )
        assertNotNull(saps)
        assertEquals("18", saps!!.primaryValue) // age 60 (+12) + medical (+6)
        assertTrue(saps.interpretation.contains("%"))

        // Unified Wells supports both DVT and PE modes
        val wDvt = MedicalCalculatorsEngine.evaluateMedicalCalculator(
            "wells_dvt",
            mapOf("wells_mode" to "dvt", "dvt_entire_leg_swollen" to "true", "dvt_calf_diff_3cm" to "true")
        )
        assertNotNull(wDvt)
        assertEquals("2", wDvt!!.primaryValue)
        val wPe = MedicalCalculatorsEngine.evaluateMedicalCalculator(
            "wells_dvt",
            mapOf("wells_mode" to "pe", "pe_dvt_signs" to "true", "pe_hr_gt_100" to "true")
        )
        assertNotNull(wPe)
        assertEquals("4,5", wPe!!.primaryValue)

        // Integrated ABG bicarbonate correction when pH < 7.15
        val abg = MedicalCalculatorsEngine.evaluateMedicalCalculator(
            "abg_interpret",
            mapOf("ph" to "7.10", "paco2_mmhg" to "30", "hco3_mmol" to "9", "be_mmol" to "-18", "weight_kg" to "70")
        )
        assertNotNull(abg)
        assertTrue(abg!!.details.contains("NaHCO₃"))
    }

    @Test
    fun testAll103CalculatorsLiveExecution() {
        val cases = listOf<Pair<String, Map<String, String>>>(
            "ckd_epi_mdrd" to mapOf("age_years" to "55", "sex" to "male", "creatinine_umol_l" to "90", "has_kidney_damage_markers" to "false", "weight_kg" to "75", "height_cm" to "175"),
            "aki_jelliffe" to mapOf("age_years" to "55", "sex" to "male", "creatinine_umol_l" to "90", "weight_kg" to "75", "height_cm" to "175"),
            "rehberg_tareev" to mapOf("urine_creatinine" to "10", "serum_creatinine" to "10", "urine_volume_ml" to "1500", "collection_minutes" to "1440"),
            "renal_maintenance_dose_post93" to mapOf("patient_ccr" to "45", "loading_dose_mg" to "1000", "normal_ccr" to "100"),
            "neurogenic_bladder_qol" to mapOf("q1" to "0", "q2" to "0", "q3" to "0", "q4" to "0", "q5" to "0", "q6" to "0", "q7" to "0", "q8" to "0"),
            "fluid_phys_requirement" to mapOf("weight_kg" to "75", "age_years" to "55", "base_profile" to "icu_adult", "age_band" to "m1_y1", "temp_c" to "36.6"),
            "fluid_icu_balance" to mapOf("weight_kg" to "75", "age_years" to "55", "diuresis_ml" to "1500", "base_profile" to "icu_adult", "age_band" to "m1_y1", "has_fever" to "false", "temp_c" to "36.6", "rr_min" to "18", "sweating_level" to "none", "unhumidified_ivl" to "false", "has_gi_losses" to "false", "gastric_loss_ml" to "0", "small_bowel_loss_ml" to "0", "diarrhea_level" to "none", "bile_loss_ml" to "0", "pancreatic_loss_ml" to "0", "other_losses_ml" to "0", "has_third_space" to "false", "third_space_level" to "none", "has_actual_intake" to "false", "actual_intake_ml" to "2000", "endogenous_water_ml" to "300"),
            "fluid_water_deficit" to mapOf("deficit_method" to "ht_randall", "weight_kg" to "75", "sex" to "male", "ht" to "48", "na_plasma" to "148"),
            "fluid_dehydration_pct" to mapOf("calc_mode" to "by_weights", "patient_group" to "adult", "weight_before_kg" to "75", "weight_now_kg" to "67.5", "weight_kg" to "75", "dehydration_pct" to "7"),
            "sodium_deficit_hyponatremia" to mapOf("weight_kg" to "75", "sex" to "male", "na_target" to "125", "na_current" to "120"),
            "abg_interpret" to mapOf("ph" to "7.3", "paco2_mmhg" to "30", "hco3_mmol" to "14", "be_mmol" to "-10", "pao2_mmhg" to "85", "fio2_frac" to "0.21", "lactate" to "1.8", "weight_kg" to "75", "na" to "138", "cl" to "100", "albumin_g_l" to "40", "course" to "unknown"),
            "anion_gap" to mapOf("hco3_mmol" to "14", "na" to "138", "cl" to "100", "albumin_g_l" to "40"),
            "plasma_osmolarity_and_gap" to mapOf("na" to "138", "k" to "10", "glucose" to "18", "urea" to "10", "measured_osm" to "10"),
            "body_weight_and_anthropometry" to mapOf("height_cm" to "175", "weight_kg" to "75", "sex" to "male", "adj_factor" to "0.4"),
            "ufh_dosing_and_titration" to mapOf("pathology_mode" to "vte_post43", "weight_kg" to "75", "age_years" to "55", "syringe_ufh_iu" to "25000", "syringe_vol_ml" to "50", "tlt_drug" to "alteplase", "aptt_input_mode" to "none_start_only", "aptt_patient_sec" to "45", "aptt_control_sec" to "32", "aptt_ratio_direct" to "10", "current_rate_value" to "10", "current_rate_unit" to "ml_h"),
            "burn_shock_prognosis" to mapOf("weight_kg" to "75", "age_years" to "35", "area_input_mode" to "direct", "direct_tbsa_pct" to "20", "age_group_lb" to "adult", "palm_sup" to "0", "palm_deep" to "0", "w_head_pct" to "0", "w_ant_trunk_pct" to "0", "w_post_trunk_pct" to "0", "w_arm_r_pct" to "0", "w_arm_l_pct" to "0", "w_leg_r_pct" to "0", "w_leg_l_pct" to "0", "w_perineum_pct" to "0", "lb_head_f" to "0", "lb_neck_f" to "0", "lb_trunk_ant_f" to "0", "lb_trunk_post_f" to "0", "lb_buttocks_f" to "0", "lb_gen_f" to "0", "lb_arms_f" to "0", "lb_thighs_f" to "0", "lb_legs_f" to "0", "lb_feet_f" to "0", "deep_burn_pct" to "0", "inhalation_severity" to "0", "electro_burn" to "false", "aggravating_factors_count" to "0"),
            "burn_post_shock" to mapOf("weight_kg" to "75", "deep_burn_pct" to "0", "superficial_post_shock_pct" to "0"),
            "burn_energy_adult" to mapOf("sex" to "male", "weight_kg" to "75", "height_cm" to "175", "age_years" to "55", "burn_pct" to "10", "calories_intake" to "10", "temp_c" to "37.0", "days_post_burn" to "1"),
            "burn_energy_pediatric" to mapOf("sex" to "male", "weight_kg" to "75", "height_cm" to "175", "age_years" to "55", "stress_factor" to "1.3"),
            "qtc_bazett_framingham_fridericia" to mapOf("qt_ms" to "10", "rr_sec" to "10"),
            "lv_mass_and_index" to mapOf("ivsd_cm" to "10", "lvidd_cm" to "10", "pwd_cm" to "10", "height_m" to "1.75", "bsa_m2" to "10"),
            "cornell_voltage_and_product" to mapOf("sv3_mm" to "10", "ravl_mm" to "10", "qrs_ms" to "90"),
            "abi_ankle_brachial_index" to mapOf("ankle_sbp" to "110", "brachial_sbp" to "130"),
            "meld_and_meld_lt" to mapOf("creatinine_mg_dl" to "1.1", "bilirubin_mg_dl" to "10", "inr" to "1.2"),
            "maddrey_discriminant_function" to mapOf("pt_patient_sec" to "10", "pt_control_sec" to "10", "bilirubin_umol_l" to "20"),
            "lille_model" to mapOf("age_years" to "55", "albumin_g_l" to "38", "bili_day0_umol_l" to "10", "bili_day7_umol_l" to "10", "creatinine_umol_l" to "10", "pt_sec" to "15"),
            "liver_fibrosis_fib4_nfs" to mapOf("ast" to "45", "alt" to "38", "bmi" to "26", "age_years" to "55", "platelets" to "180", "dm_or_ifg" to "false", "albumin_g_dl" to "10"),
            "liver_steatosis_hsi_fli" to mapOf("ast" to "45", "alt" to "38", "bmi" to "26", "sex" to "male", "dm_or_ifg" to "false", "tg_mg_dl" to "10", "ggt" to "10", "waist_cm" to "92"),
            "liver_ald_vs_nafld_ani" to mapOf("ast" to "45", "alt" to "38", "bmi" to "26", "sex" to "male", "mcv" to "92"),
            "albi_score_hcc" to mapOf("bilirubin_umol_l" to "20", "albumin_g_l" to "38"),
            "cama_sarcopenia_arm" to mapOf("arm_circ_cm" to "28", "triceps_fold_mm" to "10", "sex" to "male"),
            "bsa_mosteller_and_dubois" to mapOf("height_cm" to "175", "weight_kg" to "75"),
            "vwf_dose_calculation" to mapOf("weight_kg" to "75", "target_vwf_pct" to "10", "baseline_vwf_pct" to "10", "age_under_6" to "false", "inhibitor_bu" to "10"),
            "hemophilia_recovery_in_vivo" to mapOf("activity_after_pct" to "10", "activity_before_pct" to "10", "dose_iu_per_kg" to "10"),
            "dic_sic_stage1" to mapOf("platelets" to "180", "inr" to "1.2", "sofa_total" to "10"),
            "dic_isth_stage2" to mapOf("platelets" to "180", "has_underlying_disorder" to "true", "fibrin_marker_level" to "0", "pt_input_mode" to "diff_sec", "pt_prolongation_sec" to "0", "pt_patient_sec" to "10", "pt_control_sec" to "14", "fibrinogen" to "2.5", "clinical_phenotype" to "unspecified"),
            "smoking_index_pack_years" to mapOf("cigs_per_day" to "10", "smoking_years" to "10"),
            "respiratory_index_pf_ratio" to mapOf("pao2_mmhg" to "85", "fio2_frac" to "0.21"),
            "acq5_asthma_control" to mapOf("q1" to "10", "q2" to "10", "q3" to "10", "q4" to "10", "q5" to "10"),
            "insulin_start_sd1" to mapOf("weight_kg" to "75", "dose_per_kg" to "10"),
            "albumin_corrected_calcium" to mapOf("ca_total_mmol" to "10", "albumin_g_l" to "38"),
            "albumin_dose_pediatrics" to mapOf("albumin_g_l" to "38", "weight_kg" to "75"),
            "rbc_transfusion_preterm" to mapOf("weight_kg" to "75", "hb_target" to "120", "hb_actual" to "10", "ht_target" to "10", "ht_actual" to "10", "ht_transf" to "10"),
            "das28_rheumatoid_arthritis" to mapOf("tjc28" to "10", "sjc28" to "10", "esr_mm_h" to "20", "vas_mm" to "10"),
            "sdai_pmr" to mapOf("vas_patient_cm" to "10", "vas_doctor_cm" to "10", "morning_stiffness_min" to "10", "arm_elevation" to "10", "esr_mm_h" to "20"),
            "pasi_psoriasis_index" to mapOf("head_e" to "0", "head_i" to "0", "head_s" to "0", "head_area" to "0", "arms_e" to "0", "arms_i" to "0", "arms_s" to "0", "arms_area" to "0", "trunk_e" to "0", "trunk_i" to "0", "trunk_s" to "0", "trunk_area" to "0", "legs_e" to "0", "legs_i" to "0", "legs_s" to "0", "legs_area" to "0"),
            "map_and_cpp" to mapOf("sbp" to "120", "dbp" to "80", "icp" to "10"),
            "shock_index_algover" to mapOf("hr" to "90", "sbp" to "120"),
            "infusomat_calculator" to mapOf("direction" to "dose_to_rate", "drug_preset_id" to "norepinephrine", "prep_mode" to "from_percent", "drug_amount" to "8", "stock_conc_pct" to "0.2", "ampoule_volume_ml" to "4", "final_volume_ml" to "50", "weight_kg" to "75", "dose_unit" to "mcg_kg_min", "dose_value" to "0.1", "rate_ml_h_input" to "2.0"),
            "driving_pressure_ivl" to mapOf("pplat" to "10", "peep" to "10"),
            "lipid_rescue_last" to mapOf("weight_kg" to "75"),
            "anaphylaxis_epinephrine_fluid" to mapOf("weight_kg" to "75", "age_years" to "55"),
            "fluid_bolus_shock_dehydration" to mapOf("patient_group" to "adult", "weight_kg" to "70", "clinical_context" to "septic_hypovolemic"),
            "pediatric_cpr_emergency_calc" to mapOf("weight_kg" to "75", "age_years" to "55"),
            "therapeutic_hypothermia_cold_saline" to mapOf("weight_kg" to "75"),
            "cha2ds2_vasc" to mapOf("chf_lv_dysf" to "false", "hypertension" to "false", "age_band" to "lt_65", "diabetes" to "false", "stroke_tia_te" to "false", "vascular_disease" to "false", "is_female" to "false"),
            "revised_geneva_pe" to mapOf("prior_vte" to "false", "hr_band" to "lt_75", "surgery_or_fracture_1m" to "false", "hemoptysis" to "false", "active_cancer" to "false", "unilateral_leg_pain" to "false", "leg_palpation_pain_or_edema" to "false", "age_gt_65" to "false"),
            "pesi_spesi_pe" to mapOf("age_years" to "55", "is_male" to "false", "cancer" to "false", "chf" to "false", "chronic_lung" to "false", "hr_ge_110" to "false", "sbp_lt_100" to "false", "rr_ge_30" to "false", "temp_lt_36" to "false", "altered_mental" to "false", "spo2_lt_90" to "false", "hemodynamic_instability" to "false", "rv_dysfunction" to "false", "troponin_elevated" to "false"),
            "padua_vte_score" to mapOf("active_cancer" to "false", "prior_vte" to "false", "immobilization_3d" to "false", "thrombophilia" to "false", "trauma_or_surgery_1m" to "false", "age_gt_70" to "false", "hf_or_rf" to "false", "ami_or_stroke" to "false", "acute_infection_or_rheum" to "false", "obesity_bmi_30" to "false", "hrt_or_oc" to "false"),
            "improve_bleeding_score" to mapOf("gfr_band" to "ge_60", "age_band" to "le_40", "is_male" to "false", "active_cancer" to "false", "rheum_disease" to "false", "cvc" to "false", "in_icu" to "false", "inr_gt_1_5" to "false", "platelets_lt_50" to "false", "prior_bleed_3m" to "false", "active_gi_ulcer" to "false"),
            "khorana_vte_score" to mapOf("cancer_site" to "other", "platelets" to "180", "hb_g_l" to "125", "esa_used" to "false", "wbc" to "9", "bmi" to "26"),
            "four_ts_hit" to mapOf("thrombocytopenia" to "0", "timing" to "0", "thrombosis" to "0", "other_causes" to "0"),
            "sofa_score" to mapOf("pao2_mmhg" to "85", "fio2_frac" to "0.21", "resp_support" to "false", "platelets" to "180", "bilirubin_umol_l" to "20", "cardio_grade" to "0", "gcs" to "15", "creatinine_umol_l" to "10", "urine_output_ml_day" to "1500", "baseline_sofa" to "0"),
            "news2_score" to mapOf("rr" to "18", "spo2_scale" to "scale_1", "spo2" to "96", "on_oxygen" to "false", "sbp" to "120", "hr" to "90", "consciousness" to "A", "temp_c" to "37.2"),
            "gcs_adult" to mapOf("patient_age_group" to "adult", "gcs_eye" to "4", "verbal_intubated" to "false", "gcs_verbal" to "5", "gcs_motor" to "6"),
            "four_adult" to mapOf("four_eye" to "4", "four_motor" to "4", "four_brainstem" to "4", "four_resp" to "4"),
            "rass_sedation_scale" to mapOf("rass_level" to "0"),
            "aki_staging_post_93" to mapOf("scr_baseline" to "80", "scr_current" to "130", "rise_within_48h" to "true", "urine_ml_kg_h" to "0.6", "urine_hours" to "6", "rrt_initiated" to "false", "urea_mmol_l" to "10", "k_mmol_l" to "10", "be_mmol_l" to "10", "refractory_edema" to "false"),
            "corrected_sodium_hyperglycemia" to mapOf("na_measured" to "132", "glucose" to "18"),
            "potassium_deficit_kcl" to mapOf("k_actual" to "2.8", "k_target" to "4.0", "weight_kg" to "75", "include_daily_maint" to "false", "access_type" to "peripheral", "urgent_ecg_changes" to "false"),
            "asa_physical_status" to mapOf("asa_class" to "1", "is_emergency" to "false", "surgery_grade" to "medium"),
            "rcri_cardiac_risk" to mapOf("high_risk_surgery" to "false", "ihd" to "false", "chf" to "false", "stroke_tia" to "false", "renal_dysfunction" to "false", "insulin_dm" to "false", "low_mets" to "false"),
            "stop_bang_osa" to mapOf("snoring" to "false", "tired" to "false", "observed" to "false", "pressure" to "false", "bmi_gt_35" to "false", "age_gt_50" to "false", "neck_gt_40" to "false", "is_male" to "false"),
            "difficult_airway_score" to mapOf("mallampati" to "1", "mouth_opening_lt_4" to "false", "tmd_band" to "gt_6_5", "neck_mobility_band" to "gt_90", "jaw_protrusion_absent" to "false", "weight_band" to "lt_90", "clinical_anomaly" to "false", "osa_or_snoring" to "false", "prior_difficult_intubation" to "none", "full_stomach_or_dmv" to "false"),
            "ett_and_guedel_sizes" to mapOf("patient_group" to "child", "age_years" to "5", "weight_kg" to "20"),
            "mnoar_anesthesia_risk" to mapOf("patient_state" to "0.5", "surgery_volume" to "1.0", "anesthesia_type" to "1.5", "is_emergency" to "false"),
            "modified_aldrete_score" to mapOf("activity" to "2", "respiration" to "2", "consciousness" to "2", "circulation" to "2", "spo2" to "2", "pain_nrs" to "10", "setting" to "ward_transfer"),
            "ponv_apfel_post57" to mapOf("female" to "false", "nonsmoker" to "false", "history_ponv_motion" to "false", "postop_opioids" to "false", "high_risk_surgery" to "false", "age_lt_60" to "false"),
            "nonverbal_pain_scale_post57" to mapOf("face" to "0", "body" to "0", "is_intubated" to "true", "vent_tolerance" to "0", "vocalization" to "0", "muscle_tension" to "0"),
            "preop_fasting_and_meds_post57" to mapOf("solid_hours" to "8", "clear_liquid_hours" to "3", "is_emergency" to "false", "bleed_risk" to "moderate_high", "med_class" to "none", "inr" to "1.2", "gfr" to "10", "has_dm_decomp" to "false"),
            "grace_acs_score" to mapOf("age_years" to "55", "hr" to "90", "sbp" to "120", "creatinine_mg_dl" to "1.1", "killip" to "1", "cardiac_arrest" to "false", "st_deviation" to "false", "elevated_markers" to "false"),
            "timi_ua_nstemi" to mapOf("age_ge_65" to "false", "cad_rf_ge_3" to "false", "known_cad_50" to "false", "aspirin_7d" to "false", "severe_angina_24h" to "false", "st_deviation" to "false", "elevated_markers" to "false"),
            "nihss_adult" to mapOf("nihss_age_group" to "adults", "i1a" to "0", "i1b" to "0", "i1c" to "0", "i2" to "0", "i3" to "0", "i4" to "0", "i5l" to "0", "i5r" to "0", "i6l" to "0", "i6r" to "0", "i7" to "0", "i8" to "0", "i9" to "0", "i10" to "0", "i11" to "0"),
            "mrs_rankin_scale" to mapOf("mrs_grade" to "0", "context" to "pre_stroke"),
            "aspects_pc_aspects" to mapOf("mode" to "anterior", "a_c" to "false", "a_l" to "false", "a_ic" to "false", "a_i" to "false", "a_m1" to "false", "a_m2" to "false", "a_m3" to "false", "a_m4" to "false", "a_m5" to "false", "a_m6" to "false", "p_t_l" to "false", "p_t_r" to "false", "p_ol_l" to "false", "p_ol_r" to "false", "p_c_l" to "false", "p_c_r" to "false", "p_midbrain" to "false", "p_pons" to "false"),
            "abcd2_tia_score" to mapOf("age_gt_60" to "false", "bp_high" to "false", "clinical" to "0", "duration" to "0", "diabetes" to "false"),
            "has_bled_score" to mapOf("h_htn" to "false", "a_renal" to "false", "a_liver" to "false", "s_stroke" to "false", "b_bleed" to "false", "l_inr" to "false", "e_age" to "false", "d_drugs" to "false", "d_alcohol" to "false"),
            "ich_score" to mapOf("gcs" to "15", "vol_mode" to "direct", "ich_volume_ml" to "15", "a_cm" to "3", "b_cm" to "2", "c_slices_eff" to "4", "slice_thick_cm" to "0.5", "ivh" to "false", "infratentorial" to "false", "age_ge_80" to "false"),
            "ais_thrombolysis_and_antithrombotic" to mapOf("weight_kg" to "75", "drug" to "alteplase", "infarct_size_cm" to "lt_2", "nihss" to "6", "glucose_mmol" to "10"),
            "ica_stenosis_nascet_ecst" to mapOf("a_residual_mm" to "2", "b_distal_mm" to "5", "c_bulb_mm" to "8"),
            "pediatric_stroke_anticoag_post127" to mapOf("drug_mode" to "enoxaparin", "weight_kg" to "75", "age_months" to "60", "anti_xa" to "10", "aptt_sec" to "10", "inr" to "1.2", "liver_dysf" to "false"),
            "anc_absolute_neutrophils" to mapOf("wbc" to "4.5", "segs_pct" to "50", "bands_pct" to "4", "platelets" to "180", "hb_g_l" to "125", "creatinine_umol" to "95", "weight_kg" to "75", "age_years" to "55", "sex" to "male", "bilirubin_umol" to "18", "alt_ul" to "10", "ast_ul" to "10"),
            "mascc_febrile_neutropenia" to mapOf("burden" to "5", "no_hypotension" to "true", "no_copd" to "true", "solid_or_no_fungal" to "true", "no_dehydration" to "true", "outpatient_onset" to "true", "age_lt_60" to "true"),
            "anticoagulant_reversal_antidotes" to mapOf("anticoag" to "warfarin", "weight_kg" to "75", "inr" to "3.5", "ufh_dose_iu" to "5000", "lmwh_dose_mg" to "80", "hours_since_dose" to "1.0"),
            "caprini_vte_score" to mapOf("c1_age41" to "false", "c1_minor" to "false", "c1_prev_major" to "false", "c1_varicose" to "false", "c1_ibd" to "false", "c1_swollen" to "false", "c1_bmi" to "false", "c1_mi" to "false", "c1_chf" to "false", "c1_sepsis" to "false", "c1_pneumonia" to "false", "c1_copd" to "false", "c1_bed" to "false", "c1_ocp" to "false", "c1_preg" to "false", "c1_obstetric" to "false", "c1_other" to "false", "c2_age61" to "false", "c2_arthroscopy" to "false", "c2_major" to "false", "c2_laparoscopy" to "false", "c2_cancer" to "false", "c2_bed72" to "false", "c2_cast" to "false", "c2_cvc" to "false", "c3_age75" to "false", "c3_vte" to "false", "c3_family_vte" to "false", "c3_leiden" to "false", "c3_prothrombin" to "false", "c3_lupus" to "false", "c3_acl" to "false", "c3_homocysteine" to "false", "c3_hit" to "false", "c3_thromb" to "false", "c5_stroke" to "false", "c5_arthro" to "false", "c5_hip_fx" to "false", "c5_trauma" to "false"),
            "wells_dvt" to mapOf("wells_mode" to "dvt", "prior_vte" to "false", "active_cancer" to "false", "immobilization_or_surgery" to "false", "dvt_paralysis_cast" to "false", "dvt_tenderness" to "false", "dvt_entire_leg_swollen" to "false", "dvt_calf_diff_3cm" to "false", "dvt_pitting_edema" to "false", "dvt_collateral_veins" to "false", "dvt_alt_diagnosis" to "false", "pe_dvt_signs" to "false", "pe_most_likely" to "false", "pe_hr_gt_100" to "false", "pe_hemoptysis" to "false"),
            "child_pugh_score" to mapOf("bilirubin_umol_l" to "25", "albumin_g_l" to "36", "inr" to "1.2", "ascites" to "1", "encephalopathy" to "1"),
            "meld_na_score" to mapOf("creatinine_mg_dl" to "1.0", "bilirubin_mg_dl" to "1.5", "inr" to "1.2", "na_mmol_l" to "135", "dialysis_twice_week" to "false"),
            "blood_volume_and_abl" to mapOf("weight_kg" to "70", "patient_group" to "adult_male", "ht_initial" to "40", "ht_target" to "24"),
            "apache2" to mapOf("age_years" to "55", "gcs" to "15", "temp_c" to "36.8", "map_mmhg" to "85", "hr" to "85", "rr" to "16", "oxy_band" to "norm", "ph" to "7.4", "sodium" to "140", "potassium" to "4.0", "creatinine_umol" to "85", "has_aki" to "false", "ht" to "40", "wbc" to "8", "chronic_health" to "none"),
            "saps2" to mapOf("age_years" to "60", "gcs" to "15", "hr" to "85", "sbp" to "120", "temp_c" to "36.8", "pao2_fio2_vent" to "none", "urine_l_day" to "ge_1", "urea_mmol" to "6", "wbc" to "8", "potassium" to "4.0", "sodium" to "140", "hco3" to "24", "bilirubin_umol" to "12", "chronic_disease" to "none", "admission_type" to "medical"),
            "karnofsky_kps" to mapOf("kps_score" to "90"),
            "ecog_performance_status" to mapOf("ecog_score" to "0")
        )
        val failures = mutableListOf<String>()
        for ((id, inputs) in cases) {
            val out = MedicalCalculatorsEngine.evaluateMedicalCalculator(id, inputs)
            if (out == null) {
                failures.add("$id -> NULL")
            } else {
                if (out.primaryValue.isBlank() || out.primaryValue.contains("NaN") || out.primaryValue.contains("Infinity")) {
                    failures.add("$id -> BAD primaryValue: ${out.primaryValue}")
                }
                if (out.interpretation.isBlank()) {
                    failures.add("$id -> BLANK interpretation")
                }
                if (out.details.isBlank()) {
                    failures.add("$id -> BLANK details")
                }
            }
        }
        assertTrue("Failed calculators (${failures.size}/${cases.size}):\n" + failures.joinToString("\n"), failures.isEmpty())

        // Extra spot-checks for items 1-10
        val anti = MedicalCalculatorsEngine.evaluateMedicalCalculator("anticoagulant_reversal_antidotes", mapOf("anticoag" to "warfarin", "weight_kg" to "80", "inr" to "5.0"))!!
        assertTrue(anti.details.contains("Препарат:") && anti.details.contains("Дозировка:") && anti.details.contains("Способ введения:"))
        val cap = MedicalCalculatorsEngine.evaluateMedicalCalculator("caprini_vte_score", mapOf("c1_age41" to "true", "c2_major" to "true", "c5_stroke" to "true"))!!
        assertEquals("8", cap.primaryValue)
        val fbOver = MedicalCalculatorsEngine.evaluateMedicalCalculator("fluid_icu_balance", mapOf("weight_kg" to "70", "diuresis_ml" to "1000", "has_actual_intake" to "true", "actual_intake_ml" to "4500"))!!
        assertTrue("Expected Гипергидратация, got ${fbOver.interpretation}", fbOver.interpretation.contains("Гипергидратация"))
        val fbUnder = MedicalCalculatorsEngine.evaluateMedicalCalculator("fluid_icu_balance", mapOf("weight_kg" to "70", "diuresis_ml" to "2500", "has_actual_intake" to "true", "actual_intake_ml" to "1000"))!!
        assertTrue("Expected Гипогидратация, got ${fbUnder.interpretation}", fbUnder.interpretation.contains("Гипогидратация"))

        // Diuresis: anuria (0 ml) and polyuria (4000 ml)
        val fbAnuria = MedicalCalculatorsEngine.evaluateMedicalCalculator("fluid_icu_balance", mapOf("weight_kg" to "75", "diuresis_ml" to "0"))!!
        assertEquals("450", fbAnuria.primaryValue) // 750 perspiration - 300 endogenous
        assertTrue(fbAnuria.details.contains("Анурия"))
        val fbPoly = MedicalCalculatorsEngine.evaluateMedicalCalculator("fluid_icu_balance", mapOf("weight_kg" to "75", "diuresis_ml" to "4000"))!!
        assertEquals("4450", fbPoly.primaryValue) // 4000 + 750 - 300
        assertTrue(fbPoly.details.contains("Полиурия"))

        // ANC toggle hides extra chemo clearance lines when false
        val ancOff = MedicalCalculatorsEngine.evaluateMedicalCalculator("anc_absolute_neutrophils", mapOf("wbc" to "4.5", "segs_pct" to "50", "bands_pct" to "4", "show_chemo_clearance" to "false", "platelets" to "50"))!!
        assertFalse(ancOff.details.contains("Тромбоциты:"))
        val ancOn = MedicalCalculatorsEngine.evaluateMedicalCalculator("anc_absolute_neutrophils", mapOf("wbc" to "4.5", "segs_pct" to "50", "bands_pct" to "4", "show_chemo_clearance" to "true", "platelets" to "50"))!!
        assertTrue(ancOn.details.contains("Тромбоциты:"))

        // Hypohydration degrees in fluid_icu_balance (Post. No 100)
        val fbDeg1 = MedicalCalculatorsEngine.evaluateMedicalCalculator("fluid_icu_balance", mapOf("weight_kg" to "70", "diuresis_ml" to "2500", "has_actual_intake" to "true", "actual_intake_ml" to "1000"))!!
        assertTrue("Expected I степень, got ${fbDeg1.interpretation}", fbDeg1.interpretation.contains("I степень"))
        val fbDeg2 = MedicalCalculatorsEngine.evaluateMedicalCalculator("fluid_icu_balance", mapOf("weight_kg" to "70", "diuresis_ml" to "4000", "has_actual_intake" to "true", "actual_intake_ml" to "500"))!!
        assertTrue("Expected II степень, got ${fbDeg2.interpretation}", fbDeg2.interpretation.contains("II степень"))
        val fbDeg3 = MedicalCalculatorsEngine.evaluateMedicalCalculator("fluid_icu_balance", mapOf("weight_kg" to "60", "diuresis_ml" to "7000", "has_actual_intake" to "true", "actual_intake_ml" to "500"))!!
        assertTrue("Expected III степень, got ${fbDeg3.interpretation}", fbDeg3.interpretation.contains("III степень"))

        // Merged ECOG + Karnofsky
        val ecog1 = MedicalCalculatorsEngine.evaluateMedicalCalculator("ecog_karnofsky_status", mapOf("scale_mode" to "ecog", "ecog_grade" to "1"))!!
        assertEquals("ECOG 1", ecog1.primaryValue)
        assertTrue(ecog1.unit.contains("70–80%"))
        val kps80 = MedicalCalculatorsEngine.evaluateMedicalCalculator("ecog_karnofsky_status", mapOf("scale_mode" to "kps", "kps_score" to "80"))!!
        assertEquals("80%", kps80.primaryValue)
        assertTrue(kps80.unit.contains("ECOG 1"))

        // 5 anesthesia/ICU calculators
        val mnoar = MedicalCalculatorsEngine.evaluateMedicalCalculator("mnoar_anesthesia_risk", mapOf("patient_status" to "2.0", "surgery_volume" to "1.5", "anesthesia_type" to "2.0", "is_emergency" to "true"))!!
        assertEquals("6,5", mnoar.primaryValue)
        val abl = MedicalCalculatorsEngine.evaluateMedicalCalculator("blood_volume_and_abl", mapOf("patient_group" to "male", "weight_kg" to "80", "ht_initial" to "42", "ht_min" to "24"))!!
        assertTrue(abl.primaryValue.toInt() > 2500)
        val ind = MedicalCalculatorsEngine.evaluateMedicalCalculator("anesthesia_induction_doses", mapOf("weight_kg" to "75", "height_cm" to "175", "sex" to "male", "induction_mode" to "rsi"))!!
        assertTrue(ind.details.contains("Рокуроний") && ind.details.contains("Сукцинилхолин"))
        val camPos = MedicalCalculatorsEngine.evaluateMedicalCalculator("cam_icu_delirium", mapOf("rass_level" to "ge_minus3", "f1_fluctuation" to "true", "f2_inattention" to "true", "f3_altered_loc" to "true"))!!
        assertEquals("CAM-ICU (+)", camPos.primaryValue)
        val camComa = MedicalCalculatorsEngine.evaluateMedicalCalculator("cam_icu_delirium", mapOf("rass_level" to "minus4_5"))!!
        assertEquals("Неоценимо", camComa.primaryValue)
        val ivl = MedicalCalculatorsEngine.evaluateMedicalCalculator("ivl_pbw_vt_peep", mapOf("sex" to "male", "height_cm" to "175", "vent_mode" to "ards_protective", "fio2_pct" to "60"))!!
        assertTrue(ivl.primaryValue.toInt() in 400..440)
        assertTrue(ivl.details.contains("PEEP"))

        // Stage 1: Oxygenation indices & transfusion calculators
        val oxy = MedicalCalculatorsEngine.evaluateMedicalCalculator("oxygenation_indices_icu", mapOf("pao2_mmhg" to "75", "fio2_pct" to "50", "spo2_pct" to "93", "paco2_mmhg" to "40", "age_years" to "60", "rr_min" to "22", "vt_ml" to "450"))!!
        assertEquals("150", oxy.primaryValue)
        assertTrue(oxy.details.contains("S/F") && oxy.details.contains("A-a") && oxy.details.contains("Тобина"))

        val rbc = MedicalCalculatorsEngine.evaluateMedicalCalculator("transfusion_rbc_hb_gain", mapOf("weight_kg" to "70", "hb_initial" to "65", "rbc_doses" to "2"))!!
        assertTrue(rbc.primaryValue.contains("20"))
        assertTrue(rbc.isWarning)

        val cci = MedicalCalculatorsEngine.evaluateMedicalCalculator("transfusion_platelets_cci_mtp", mapOf("mode" to "cci_ppr", "weight_kg" to "75", "height_cm" to "175", "plt_before" to "12", "plt_after" to "42", "plt_dose_e11" to "3.0"))!!
        assertTrue(cci.unit.contains("CCI"))
        val mtp = MedicalCalculatorsEngine.evaluateMedicalCalculator("transfusion_platelets_cci_mtp", mapOf("mode" to "mtp_abc", "abc_penetrating" to "true", "abc_sbp_lt_90" to "true"))!!
        assertEquals("2", mtp.primaryValue)
        assertTrue(mtp.isWarning)

        // Ensure zero AirAssistant mentions in medical_calculators.json
        val file = java.io.File("src/main/assets/medical_calculators.json")
        val jsonText = if (file.exists()) file.readText() else java.io.File("app/src/main/assets/medical_calculators.json").readText()
        assertFalse("Found AirAssistant reference in medical_calculators.json", jsonText.lowercase().contains("airassistant"))

        // Stage 2: Local anesthetics max dose (LAST), caudal block Armitage, updated Pediatric CPR (Post. No 118)
        val laMax = MedicalCalculatorsEngine.evaluateMedicalCalculator("local_anesthetics_max_dose", mapOf("weight_kg" to "70", "drug_1" to "ropivacaine", "has_risk_reduction" to "false"))!!
        assertEquals("210 мг", laMax.primaryValue)
        val laTox = MedicalCalculatorsEngine.evaluateMedicalCalculator("local_anesthetics_max_dose", mapOf("weight_kg" to "70", "drug_1" to "ropivacaine", "dose_1_mg" to "250"))!!
        assertTrue(laTox.isWarning)
        val caudal = MedicalCalculatorsEngine.evaluateMedicalCalculator("caudal_block_armitage", mapOf("weight_kg" to "15", "block_level" to "lumbar", "drug" to "ropivacaine_02"))!!
        assertEquals("15,0", caudal.primaryValue)
        val pedCpr = MedicalCalculatorsEngine.evaluateMedicalCalculator("pediatric_cpr_emergency_calc", mapOf("weight_kg" to "20"))!!
        assertEquals("80 Дж", pedCpr.primaryValue) // 4 J/kg per Post. No 118
        assertTrue(pedCpr.details.contains("1:10 000"))
        assertTrue(pedCpr.details.contains("50 мкг/кг"))
        assertTrue(pedCpr.interpretation.contains("118"))
    }

    @Test
    fun antibioticBuilder_simplifiedCoversProfileAllergyResistanceAndRenal() {
        val sampleDb = AntibioticsKnowledgeBase(
            version = "test",
            reserveRule = "Согласование по п. 2 Приказа МЗ РБ № 522.",
            reserveAntibiotics = listOf("Меропенем", "Цефтазидим/авибактам", "Линезолид"),
            organizationalRules = emptyList(),
            stepDownCriteria = emptyList(),
            respDurationRules = "",
            respClinicalStabilityRequired = "",
            efficacyEvaluationWindow = "",
            procalcitoninGuidance = emptyList(),
            eucastS = "",
            eucastI = "",
            eucastR = "",
            microbiologyRules = MicrobiologyRulesData("", "", "", "", "", ""),
            nosologies = emptyList(),
            antifungals = emptyList(),
            pap = PapReferenceData("", "", "", "", "", emptyList(), emptyList(), emptyList(), emptyList(), null),
            drugs = listOf(
                DrugCalculatorEntry(
                    id = "meropenem",
                    name = "Меропенем",
                    atcCode = "J01DH02",
                    group = "Карбапенемы",
                    isReserve = true,
                    formsAvailable = "",
                    adultStandardDose = "1 г каждые 8 ч",
                    pediatricDosing = "",
                    renalAdjustment = "• КК 26–50: 1 г каждые 12 ч\n• КК 10–25: 0,5 г каждые 12 ч",
                    hepaticAdjustment = "",
                    pregnancyLactation = "",
                    administration = "",
                    warningsAndInteractions = ""
                )
            ),
            renalHepaticSummary = RenalHepaticSummaryData("", "", emptyList(), emptyList(), "", emptyList(), "", emptyList()),
            forbiddenCombinations = listOf(
                "Цефтриаксон + Растворы, содержащие кальций" to "Риск преципитации"
            ),
            crossAllergyRules = listOf(
                "Правило 1: тяжёлая аллергия на пенициллины",
                "Правило 2: перекрёстная аллергия с цефалоспоринами",
                "Правило 3: азтреонам безопасен"
            ),
            typicalPrescribingErrors = emptyList(),
            resistanceApp7 = ResistanceApp7Data(
                source = "Приложение 7",
                generalNote = "",
                entries = listOf(
                    ResistanceDeterminantEntry(
                        groupLabel = "Грамотрицательные",
                        genotype = "KPC",
                        mechanism = "Карбапенемаза",
                        resistantTo = listOf("Карбапенемы", "Цефалоспорины"),
                        possibleAbx = listOf("Цефтазидим/авибактам", "Аминогликозиды"),
                        note = ""
                    )
                )
            )
        )

        // Pediatric hospital IAI prioritizes cefotaxime (Order 251)
        val pedIai = buildSimplifiedAbxRegimen(
            db = sampleDb,
            selectedAreas = listOf("iai"),
            isPediatric = true,
            isHospital = true,
            riskIcu = false,
            riskPriorAbx = false,
            riskMrsa = false,
            riskEsbl = false,
            riskPseudo = false,
            needSourceControl = true,
            selectedGenotypes = emptyList(),
            allergyMode = 0,
            gfr = 20.0
        )
        assertTrue(pedIai.firstLine.any { it.contains("цефотаксим", ignoreCase = true) })
        assertTrue(pedIai.firstLine.any { it.contains("251") })
        assertTrue(pedIai.alternatives.isNotEmpty())
        assertTrue(pedIai.renalHints.isEmpty()) // pediatric skips adult CKD-EPI hints

        // Screenshot scenario: Adult Hospital IAI + GYN + ICU/Sepsis must escalate to carbapenem/pip-tazo,
        // provide alternatives, and NOT trigger false-positive "amoxiclav + metronidazole" warning
        val icuIaiGyn = buildSimplifiedAbxRegimen(
            db = sampleDb,
            selectedAreas = listOf("iai", "gyn"),
            isPediatric = false,
            isHospital = true,
            riskIcu = true,
            riskPriorAbx = false,
            riskMrsa = false,
            riskEsbl = false,
            riskPseudo = false,
            needSourceControl = false,
            selectedGenotypes = emptyList(),
            allergyMode = 0,
            gfr = null
        )
        assertTrue(icuIaiGyn.firstLine.any { it.contains("меропенем", ignoreCase = true) || it.contains("пиперациллин/тазобактам", ignoreCase = true) })
        assertFalse(icuIaiGyn.firstLine.any { it.contains("амоксициллин/клавуланат", ignoreCase = true) })
        assertTrue(icuIaiGyn.alternatives.any { it.contains("цефепим", ignoreCase = true) || it.contains("имипенем", ignoreCase = true) })
        assertFalse(icuIaiGyn.incompatibilities.any { it.contains("Амоксициллин/клавуланат или Пиперациллин/тазобактам + Метронидазол") })

        // Ambulatory sepsis triggers hospitalization warning
        val ambSepsis = buildSimplifiedAbxRegimen(
            db = sampleDb,
            selectedAreas = listOf("sepsis"),
            isPediatric = false,
            isHospital = false,
            riskIcu = false,
            riskPriorAbx = false,
            riskMrsa = false,
            riskEsbl = false,
            riskPseudo = false,
            needSourceControl = false,
            selectedGenotypes = emptyList(),
            allergyMode = 0,
            gfr = 85.0
        )
        assertTrue(ambSepsis.hospitalizationWarning)
        assertTrue(ambSepsis.alternatives.isNotEmpty())

        // Adult ESBL + KPC + GFR 20 triggers reserve drugs, renal hint, App 7 resistance
        val adultEsbl = buildSimplifiedAbxRegimen(
            db = sampleDb,
            selectedAreas = listOf("iai"),
            isPediatric = false,
            isHospital = true,
            riskIcu = true,
            riskPriorAbx = false,
            riskMrsa = false,
            riskEsbl = true,
            riskPseudo = false,
            needSourceControl = true,
            selectedGenotypes = listOf("KPC"),
            allergyMode = 0,
            gfr = 20.0
        )
        assertTrue(adultEsbl.reserveDrugs.contains("Меропенем"))
        assertTrue(adultEsbl.reserveDrugs.contains("Цефтазидим/авибактам"))
        assertEquals(1, adultEsbl.renalHints.size)
        assertTrue(adultEsbl.renalHints[0].second.contains("0.5 г"))
        assertTrue(adultEsbl.incompatibilities.any { it.contains("KPC") && it.contains("Карбапенемы") })

        // Severe allergy excludes standard beta-lactams and adds cross-allergy rules
        val allergy = buildSimplifiedAbxRegimen(
            db = sampleDb,
            selectedAreas = listOf("cap"),
            isPediatric = false,
            isHospital = true,
            riskIcu = false,
            riskPriorAbx = false,
            riskMrsa = false,
            riskEsbl = false,
            riskPseudo = false,
            needSourceControl = false,
            selectedGenotypes = emptyList(),
            allergyMode = 2,
            gfr = 85.0
        )
        assertTrue(allergy.incompatibilities.any { it.contains("Правило 1") })
        assertTrue(allergy.alternatives.isNotEmpty())
        assertTrue(allergy.renalHints.isEmpty())

        // Manual reserve switch puts reserve regimen in firstLine even without sepsis/ICU
        val manualReserve = buildSimplifiedAbxRegimen(
            db = sampleDb,
            selectedAreas = listOf("iai"),
            isPediatric = false,
            isHospital = true,
            riskIcu = false,
            riskPriorAbx = false,
            riskMrsa = false,
            riskEsbl = false,
            riskPseudo = false,
            needSourceControl = false,
            selectedGenotypes = emptyList(),
            allergyMode = 0,
            gfr = 85.0,
            useReservePrimary = true
        )
        assertTrue(manualReserve.reserveIsPrimary)
        assertTrue(manualReserve.firstLine.any { it.contains("меропенем", ignoreCase = true) })

        // Combined pathology (2+ areas) + resistance automatically promotes reserve to primary
        val comboAutoReserve = buildSimplifiedAbxRegimen(
            db = sampleDb,
            selectedAreas = listOf("cap", "uti"),
            isPediatric = false,
            isHospital = true,
            riskIcu = false,
            riskPriorAbx = true,
            riskMrsa = false,
            riskEsbl = false,
            riskPseudo = false,
            needSourceControl = false,
            selectedGenotypes = emptyList(),
            allergyMode = 0,
            gfr = 85.0,
            useReservePrimary = false
        )
        assertTrue(comboAutoReserve.reserveIsPrimary)
        assertTrue(comboAutoReserve.firstLine.any { it.contains("меропенем", ignoreCase = true) })

        // Pediatric weight calculation converts mg/kg to mg/g
        val pedWeight = buildSimplifiedAbxRegimen(
            db = sampleDb,
            selectedAreas = listOf("iai"),
            isPediatric = true,
            isHospital = true,
            riskIcu = false,
            riskPriorAbx = false,
            riskMrsa = false,
            riskEsbl = false,
            riskPseudo = false,
            needSourceControl = false,
            selectedGenotypes = emptyList(),
            allergyMode = 0,
            gfr = null,
            useReservePrimary = false,
            weightKg = 20.0
        )
        assertTrue(pedWeight.firstLine.any { it.contains("1 г (1000 мг)") })
    }
}
