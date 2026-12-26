package by.med.vncalculator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrLabParserTest {

    @Test
    fun parseEdanAbgSlip_ignoresReferenceSectionAndHandlesZeroConfusion() {
        val sample = """
            Сведения о пациенте
            Температура 36.4 C
            FI02 40 %
            Газ крови
            pH 7.360
            p02 71 mmHg
            pC02 30.0 mmHg
            Оксиметрия
            Hct 30 %
            tHb(est),r 101 g/L
            s02(est),r 94 %
            Электролит
            Na+ 135 mmol/L
            K+ 3.1 mmol/L
            Ca++ 0.89 mmol/L
            Cl- 106 mmol/L
            Метаболит
            Glu 12.5 mmol/L
            Lac 6.15 mmol/L
            Попр.на темп.
            pH(T),r 7.369
            pC02(T),r 29.3 mmHg
            p02(T),r 69 mmHg
            Сост.кисл.осн.
            HC03-act,r 16.6 mmol/L
            BE(ecf),r -8.9 mmol/L
            Референт.диапаз
            pH [7.350-7.450]
            p02 [80-105] mmHg
            pC02 [35.0-45.0] mmHg
        """.trimIndent()

        val res = parseOcrLabText(sample)
        assertTrue(res.isLabSlip)
        val byId = res.fields.associateBy { it.id }
        assertEquals("7.36", byId["ph"]?.value)
        assertEquals("71", byId["po2"]?.value)
        assertEquals("30", byId["pco2"]?.value)
        assertEquals("16.6", byId["hco3"]?.value)
        assertEquals("-8.9", byId["be"]?.value)
        assertEquals("0.4", byId["fio2"]?.value)
        assertEquals("135", byId["na"]?.value)
        assertEquals("3.1", byId["k"]?.value)
        assertEquals("106", byId["cl"]?.value)
        assertEquals("0.89", byId["ca_ion"]?.value)
        assertEquals("12.5", byId["glucose"]?.value)
        assertEquals("6.15", byId["lactate"]?.value)
        assertEquals("101", byId["hb"]?.value)
        assertEquals("30", byId["hct"]?.value)
        assertEquals("94", byId["spo2"]?.value)
        assertEquals("36.4", byId["temp_c"]?.value)
    }

    @Test
    fun parseMindrayBiochemistry_handlesNoSpaceAfterParenAndDecimalCommas() {
        val sample = """
            АЛАТ(АЛАТ) 12 Ед/л
            Глюкоза(Глюкоза) 5,47 ммоль/л
            Мочевина(Мочевина) 33,7 ммоль/л
            Креатинин(Креатинин) 262,4 мкмоль/л
            Бил. общий(Бил. общий)13,7 мкмоль/л
            Бил. прям.(Бил. Прямой)5,00 мкмоль/л
            АСАТ(АСАТ) 25 Ед/л
            ЛДГ(ЛДГ) 635 Ед/л
            Кр. киназа(КК.) 48,6 Ед/л
            Общ. белок(Общ белок)52,5 г/л
            Альбумин(Альбумин) 22,5 г/л
            СРБ(СРБ) 41,0 мг/л
        """.trimIndent()

        val res = parseOcrLabText(sample)
        assertTrue(res.isLabSlip)
        val byId = res.fields.associateBy { it.id }
        assertEquals("262.4", byId["creatinine"]?.value)
        assertTrue(byId["creatinine"]?.isCreatinineUmol == true)
        assertEquals("33.7", byId["urea"]?.value)
        assertEquals("13.7", byId["bili_total"]?.value)
        assertEquals("5", byId["bili_direct"]?.value)
        assertEquals("12", byId["alt"]?.value)
        assertEquals("25", byId["ast"]?.value)
        assertEquals("52.5", byId["total_protein"]?.value)
        assertEquals("22.5", byId["albumin"]?.value)
        assertEquals("41", byId["crp"]?.value)
        assertEquals("635", byId["ldh"]?.value)
        assertEquals("48.6", byId["ck"]?.value)
    }

    @Test
    fun parseSysmexCbc_distinguishesAbsoluteNeutFromPercent() {
        val sample = """
            WBC 12.29 + [10^9/L] ( 3.89 - 9.23 )
            RBC 3.32 - [10^12/L] ( 3.90 - 5.60 )
            HGB 96 - [g/L] ( 120 - 165 )
            HCT 30.0 - [%] ( 36.0 - 50.0 )
            PLT 44 * [10^9/L] ( 150 - 400 )
            NEUT 9.60 * [10^9/L] ( 1.78 - 6.04 )
            NEUT% 78.1 * [%] ( 37.1 - 68.4 )
        """.trimIndent()

        val res = parseOcrLabText(sample)
        assertTrue(res.isLabSlip)
        val byId = res.fields.associateBy { it.id }
        assertEquals("12.29", byId["wbc"]?.value)
        assertEquals("3.32", byId["rbc"]?.value)
        assertEquals("96", byId["hb"]?.value)
        assertEquals("30", byId["hct"]?.value)
        assertEquals("44", byId["plt"]?.value)
        assertEquals("9.6", byId["neut"]?.value)
    }

    @Test
    fun parsePlainText_returnsTextMode() {
        val text = "Заключение УЗИ органов брюшной полости: печень не увеличена, контуры ровные, эхогенность обычная. Желчный пузырь без конкрементов."
        val res = parseOcrLabText(text)
        assertFalse(res.isLabSlip)
        assertTrue(res.fields.isEmpty())
    }

    @Test
    fun parseUsingSharedIndicatorsDictionaryAliases() {
        val dict = mapOf(
            "ggt" to SharedIndicatorDef("ggt", "ГГТ", "Е/л", aliases = listOf("ггт", "ггтп", "ggt")),
            "triglycerides" to SharedIndicatorDef("triglycerides", "Триглицериды", "ммоль/л", aliases = listOf("триглицериды", "тг", "tg")),
            "hr_bpm" to SharedIndicatorDef("hr_bpm", "ЧСС", "уд/мин", aliases = listOf("чсс", "пульс", "hr")),
            "sbp_mmhg" to SharedIndicatorDef("sbp_mmhg", "САД", "мм рт. ст.", aliases = listOf("сад", "sbp")),
            "weight_kg" to SharedIndicatorDef("weight_kg", "Масса тела", "кг", aliases = listOf("вес", "кг"))
        )
        val slip = """
            ГГТП 84 Ед/л
            Триглицериды 2,35 ммоль/л
            ЧСС 92 уд/мин
            САД 135 мм рт. ст.
        """.trimIndent()
        val res = parseOcrLabText(slip, dict)
        assertTrue(res.isLabSlip)
        val byKey = res.fields.associateBy { it.sharedKeys.firstOrNull() }
        assertEquals("84", byKey["ggt"]?.value)
        assertEquals("2.35", byKey["triglycerides"]?.value)
        assertEquals("92", byKey["hr_bpm"]?.value)
        assertEquals("135", byKey["sbp_mmhg"]?.value)

        // Bare unit alias "кг" must not falsely match inside plain text
        val prose = "Пациентка похудела на 3 кг за последний месяц."
        val proseRes = parseOcrLabText(prose, dict)
        assertFalse(proseRes.isLabSlip)
        assertTrue(proseRes.fields.isEmpty())
    }

    @Test
    fun cleanOcrPlainText_rejoinsHyphenationAndSoftBreaks() {
        val raw = """
            | Учебное пособие для 5 класса
            учреждений обра-
            зования, реализующих программы.

            | В двух частях |
            Часть 2
        """.trimIndent()
        val cleaned = cleanOcrPlainText(raw)
        assertTrue(cleaned.contains("Учебное пособие для 5 класса учреждений образования, реализующих программы."))
        assertTrue(cleaned.contains("\n\nВ двух частях Часть 2"))
        assertFalse(cleaned.contains("|"))
    }

    @Test
    fun normalizeGrayscaleIllumination_recoversTextUnderShadow() {
        val w = 120
        val h = 120
        val gray = IntArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            val inShadow = x < 60
            val bg = if (inShadow) 115 else 235
            val ink = if (inShadow) 45 else 90
            val isInk = (x in 20..22 && y in 40..60) || (x in 90..92 && y in 40..60)
            if (isInk) ink else bg
        }
        val norm = normalizeGrayscaleIllumination(gray, w, h)
        // Shadowed ink & bright ink both become crisp dark ink
        assertTrue("Expected shadowed ink < 40, got ${norm[50 * w + 21]}", norm[50 * w + 21] < 40)
        assertTrue("Expected bright ink < 40, got ${norm[50 * w + 91]}", norm[50 * w + 91] < 40)
        // Both shadowed paper & bright paper become clean white
        assertTrue("Expected shadowed paper > 245, got ${norm[20 * w + 20]}", norm[20 * w + 20] > 245)
        assertTrue("Expected bright paper > 245, got ${norm[20 * w + 90]}", norm[20 * w + 90] > 245)
    }

    @Test
    fun parseEdanAbgSlip_withCyrillicHomoglyphsAndDroppedSigns() {
        val sample = """
            рН 7.360
            рО2 71 mmHg
            рСО2 30.0 mmHg
            Нсt 30 %
            tНb(est),r 101 g/L
            К 3.1 mmol/L
            Са++ 0.89 mmol/L
            С1- 106 mmol/L
            НСО3-act,r 16.6 mmol/L
            ВЕ(ecf),r -8.9 mmol/L
        """.trimIndent()
        val res = parseOcrLabText(sample)
        assertTrue(res.isLabSlip)
        val byId = res.fields.associateBy { it.id }
        assertEquals("7.36", byId["ph"]?.value)
        assertEquals("71", byId["po2"]?.value)
        assertEquals("30", byId["pco2"]?.value)
        assertEquals("30", byId["hct"]?.value)
        assertEquals("101", byId["hb"]?.value)
        assertEquals("3.1", byId["k"]?.value)
        assertEquals("0.89", byId["ca_ion"]?.value)
        assertEquals("106", byId["cl"]?.value)
        assertEquals("16.6", byId["hco3"]?.value)
        assertEquals("-8.9", byId["be"]?.value)
    }

    @Test
    fun parseRealDeviceEdanThermalOcrOutput() {
        val sample = """
            Газ крови
            oi      73254
            p02     68 4 mmHg
            COZ     29.0 | mmHg
            Оксиметрия
            Het      2% 4%
            tHbeat)r 89    wn
            a02(est)r 92    *
            Электролит
            Nat     134 4 mmol/L
            к      30 + mmol/L
            Catt      0.82 § mmol/L ‚
            ci-       106    mmol/L -
            Са++(7.4),т 0.89    mmol/L -
            Попр.на Teun.
            pH(T),r    7.325
            рсо2(), 290 mmilg
            p02(T).r   68    mmHg
            Соет.киел. осн
            HCO3-stdr 16.2   mmol/L 1b
        """.trimIndent()
        val res = parseOcrLabText(sample)
        assertTrue(res.isLabSlip)
        val byId = res.fields.associateBy { it.id }
        assertEquals("7.325", byId["ph"]?.value)
        assertEquals("68", byId["po2"]?.value)
        assertEquals("29", byId["pco2"]?.value)
        assertEquals("89", byId["hb"]?.value)
        assertEquals("92", byId["spo2"]?.value)
        assertEquals("134", byId["na"]?.value)
        assertEquals("0.82", byId["ca_ion"]?.value)
        assertEquals("106", byId["cl"]?.value)
        assertEquals("16.2", byId["hco3"]?.value)
    }

    @Test
    fun parseHybridOcrText_mergesMlKitAbgAndTesseractRussian() {
        val mlKit = """
            pH 7.360
            pO2 71 mmHg
            pCO2 30.0 mmHg
            K+ 3.1 mmol/L
            Glu 12.5 mmol/L
            Lac 6.15 mmol/L
        """.trimIndent()
        val tesseractRus = """
            Креатинин(Креатинин) 262,4 мкмоль/л
            СРБ(СРБ) 41,0 мг/л
        """.trimIndent()

        val merged = parseHybridOcrText(mlKit, tesseractRus)
        assertTrue(merged.isLabSlip)
        val byId = merged.fields.associateBy { it.id }
        assertEquals("7.36", byId["ph"]?.value)
        assertEquals("3.1", byId["k"]?.value)
        assertEquals("12.5", byId["glucose"]?.value)
        assertEquals("6.15", byId["lactate"]?.value)
        assertEquals("262.4", byId["creatinine"]?.value)
        assertEquals("41", byId["crp"]?.value)
        assertTrue(merged.rawText.contains("pH 7.360"))

        val prose = parseHybridOcrText(
            latinText = "Pycckas litepatypa",
            cyrillicText = "Учебное пособие для 5 класса учреждений образования"
        )
        assertFalse(prose.isLabSlip)
        assertTrue(prose.rawText.contains("Учебное пособие"))

        // Even when Tesseract rus outputs more Cyrillic gibberish than Latin chars,
        // ABG slip with more ML Kit fields must display ML Kit's clean rawText
        val noisyAbg = parseHybridOcrText(
            latinText = "pH 7.360\npO2 71 mmHg\npCO2 30.0 mmHg",
            cyrillicText = "Сведения о пациенте Температура Пол Женский Газ крови Оксиметрия Электролит"
        )
        assertTrue(noisyAbg.isLabSlip)
        assertTrue(noisyAbg.rawText.contains("pH 7.360"))
    }
}
