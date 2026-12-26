package by.med.vncalculator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrLabParserTest {

    @Test
    fun anonymizeOcrText_masksPiiAndPreservesClinicalHeaders() {
        val raw = """
            Тип отчета: Проба пациента
            Сведения о пациенте
            ФИО: Иванов Иван Иванович
            Петрова А. С.
            Дата рождения: 14.05.1978
            ИД пациента: 1234567A012PB3
            Телефон: +375 29 123-45-67
            Адрес проживания: г. Минск, ул. Ленина, 10
            pH 7.360
        """.trimIndent()

        val masked = anonymizeOcrText(raw)
        assertTrue(masked.contains("Проба пациента"))
        assertTrue(masked.contains("Сведения о пациенте"))
        assertFalse(masked.contains("Иванов"))
        assertFalse(masked.contains("Петрова"))
        assertFalse(masked.contains("14.05.1978"))
        assertFalse(masked.contains("1234567A012PB3"))
        assertFalse(masked.contains("123-45-67"))
        assertFalse(masked.contains("Ленина"))
        assertTrue(masked.contains("[ФИО скрыто]"))
        assertTrue(masked.contains("[ДР скрыта]"))
        assertTrue(masked.contains("[№ скрыт]"))
        assertTrue(masked.contains("[Тел. скрыт]"))
        assertTrue(masked.contains("[Адрес скрыт]"))
        assertTrue(masked.contains("pH 7.360"))
    }

    @Test
    fun summarizeDischargeForAnamnesis_extractsCoreAndExcludesLabs() {
        val raw = """
            --- Страница 1 ---
            Находился на лечении в хирургическом отделении с 10.11.2026 по 18.11.2026.
            Диагноз:
            Острый калькулёзный холецистит (K80.0).
            Выполнено: лапароскопическая холецистэктомия 11.11.2026.
            WBC 12.29 10^9/L
            HGB 96 g/L
            pH 7.360
            Рекомендации:
            Омепразол 20 мг 1 раз в день утром 14 дней.
        """.trimIndent()

        val summary = summarizeDischargeForAnamnesis(raw)
        assertTrue(summary.contains("Госпитализация:"))
        assertTrue(summary.contains("10.11.2026"))
        assertTrue(summary.contains("Диагноз:"))
        assertTrue(summary.contains("K80.0"))
        assertTrue(summary.contains("Вмешательства:"))
        assertTrue(summary.contains("холецистэктомия"))
        assertTrue(summary.contains("Терапия / рекомендации:"))
        assertTrue(summary.contains("Омепразол"))
        assertFalse(summary.contains("WBC"))
        assertFalse(summary.contains("HGB"))
        assertFalse(summary.contains("pH 7.360"))
    }

    @Test
    fun parseOcrLabText_parsesEdanAbgAndSysmexCbc() {
        val abg = """
            Температура 36.4
            FI02 40 %
            pH 7.360
            p02 71 mmHg
            pC02 30.0 mmHg
            Hct 30 %
            tHb(est),r 101 g/L
            s02(est),r 94
            Na+ 135 mmol/L
            K+ 3.1 mmol/L
            Ca++ 0.89 mmol/L
            CI- 106 mmol/L
            Glu 12.5 mmol/L
            Lac 6.15 mmol/L
            HCO3-act,r 16.6 mmol/L
            BE(ecf),r -8.9 mmol/L
            Референт.диапаз
            pH [7.350-7.450]
        """.trimIndent()
        val abgRes = parseOcrLabText(abg)
        assertTrue(abgRes.isLabSlip)
        val abgMap = abgRes.fields.associate { it.id to it.value }
        assertEquals("7.36", abgMap["ph"])
        assertEquals("71", abgMap["po2"])
        assertEquals("30", abgMap["pco2"])
        assertEquals("16.6", abgMap["hco3"])
        assertEquals("-8.9", abgMap["be"])
        assertEquals("135", abgMap["na"])
        assertEquals("3.1", abgMap["k"])
        assertEquals("6.15", abgMap["lactate"])

        val cbc = """
            WBC 12.29 + [10^9/L] 3.89 - 9.23)
            RBC 3.32 - 10^12/L] 3.90 5.60)
            HGB 96 g/L] 120 165
            HCT 30.0 - % 36.0 50.0
            PLT 44 * 10^9/L 150 400
            NEUT 9.60 * 10^9/L 1.78 6.04
            NEUT% 78.1 * 37.1 68.4
        """.trimIndent()
        val cbcRes = parseOcrLabText(cbc)
        assertTrue(cbcRes.isLabSlip)
        val cbcMap = cbcRes.fields.associate { it.id to it.value }
        assertEquals("12.29", cbcMap["wbc"])
        assertEquals("3.32", cbcMap["rbc"])
        assertEquals("96", cbcMap["hb"])
        assertEquals("30", cbcMap["hct"])
        assertEquals("44", cbcMap["plt"])
        assertEquals("9.6", cbcMap["neut"])
    }
}
