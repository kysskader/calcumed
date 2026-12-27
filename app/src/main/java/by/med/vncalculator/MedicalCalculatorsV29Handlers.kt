package by.med.vncalculator

import kotlin.math.*

/**
 * Расчётные модули для новых и объединённых калькуляторов из medical_calculators_v2.9.json (56 шт.).
 * Вызывается из [MedicalCalculatorsEngine.calculate] при отсутствии обработчика в базовом списке.
 */
internal object MedicalCalculatorsV29Handlers {

    private data class UfhTitrStep(
        val reBolus: Double,
        val deltaIuH: Double,
        val pauseMin: Int,
        val interp: String,
        val warn: Boolean,
        val nextCheck: String
    )

    private fun fmt(v: Double, digits: Int = 1): String {
        if (!v.isFinite()) return "—"
        return String.format(java.util.Locale.US, "%.${digits}f", v).replace('.', ',')
    }

    private fun fmtInt(v: Double): String = if (!v.isFinite()) "—" else v.roundToInt().toString()

    private val SPLIT_ALIASES: Map<String, Pair<String, String>> = mapOf(
        "ckd_epi_mdrd" to ("gfr_and_ccr_calculator" to "stable_ckd_epi"),
        "aki_jelliffe" to ("gfr_and_ccr_calculator" to "aki_jelliffe"),
        "rehberg_tareev" to ("gfr_and_ccr_calculator" to "rehberg_tareev"),
        "abg_interpret" to ("acid_base_suite" to "abg_interpret"),
        "anion_gap" to ("acid_base_suite" to "anion_gap"),
        "acid_base_correction" to ("acid_base_suite" to "correction"),
        "burn_shock_prognosis" to ("burn_management_suite" to "shock_and_prognosis"),
        "burn_post_shock" to ("burn_management_suite" to "post_shock"),
        "burn_energy_adult" to ("burn_energy_needs" to "adult_toronto_hb"),
        "burn_energy_pediatric" to ("burn_energy_needs" to "pediatric_schofield"),
        "liver_fibrosis_fib4_nfs" to ("liver_steatosis_fibrosis_panel" to "fibrosis"),
        "liver_steatosis_hsi_fli" to ("liver_steatosis_fibrosis_panel" to "steatosis"),
        "liver_ald_vs_nafld_ani" to ("liver_steatosis_fibrosis_panel" to "ald_vs_nafld"),
        "dic_sic_stage1" to ("dic_and_sic_suite" to "stage1_sic"),
        "dic_isth_stage2" to ("dic_and_sic_suite" to "stage2_isth"),
        "gcs_adult" to ("coma_scales_gcs_four" to "gcs_adult"),
        "gcs_pediatric" to ("coma_scales_gcs_four" to "gcs_pediatric"),
        "four_adult" to ("coma_scales_gcs_four" to "four_adult"),
        "nihss_adult" to ("nihss_universal" to "adults"),
        "nihss_ped_2_18" to ("nihss_universal" to "ped_2_18"),
        "nihss_ped_4m_2y" to ("nihss_universal" to "ped_4m_2y"),
        "wells_pe" to ("wells_dvt_and_pe" to "wells_pe"),
        "wells_dvt" to ("wells_dvt_and_pe" to "wells_dvt"),
        "apache2" to ("apache2_and_saps2" to "apache2"),
        "saps2" to ("apache2_and_saps2" to "saps2"),
        "fluid_phys_requirement" to ("fluid_balance_and_losses" to "phys_req_only"),
        "fluid_dehydration_pct" to ("fluid_balance_and_losses" to "dehydration_percent"),
    )

    fun calculate(calcId: String, rawVals: Map<String, String>): MedicalCalcOutput? {
        // Handle split fluid calculators with quick toggles / method switch
        if (calcId == "fluid_water_deficit") {
            val method = rawVals["deficit_method"]?.takeIf { it.isNotBlank() } ?: "ht_randall"
            val tab = if (method == "na_plasma") "water_deficit_sodium" else "water_deficit_randall"
            return calculate("fluid_balance_and_losses", rawVals + ("tab_mode" to tab))
        }
        if (calcId == "fluid_icu_balance") {
            val hasFever = rawVals["has_fever"]?.lowercase() in setOf("true", "1", "да", "yes")
            val hasGi = rawVals["has_gi_losses"]?.lowercase() in setOf("true", "1", "да", "yes")
            val hasThird = rawVals["has_third_space"]?.lowercase() in setOf("true", "1", "да", "yes")
            val hasIntake = rawVals["has_actual_intake"]?.lowercase() in setOf("true", "1", "да", "yes")
            val adjusted = rawVals.toMutableMap().apply {
                this["tab_mode"] = "icu_balance_and_losses"
                if (!hasFever) {
                    this["temp_c"] = "36.6"
                    this["rr_min"] = "16"
                    this["sweating_level"] = "none"
                }
                if (!hasGi) {
                    listOf("gastric_loss_ml", "small_bowel_loss_ml", "diarrhea_loss_ml", "bile_loss_ml", "pancreatic_loss_ml", "polyuria_excess_ml", "other_losses_ml").forEach {
                        this[it] = "0"
                    }
                    this["diarrhea_level"] = "none"
                }
                if (!hasThird) {
                    this["third_space_level"] = "none"
                }
                if (!hasIntake) {
                    remove("actual_intake_ml")
                    this["hidden_volume_ml"] = "0"
                }
            }
            return calculate("fluid_balance_and_losses", adjusted)
        }

        val alias = SPLIT_ALIASES[calcId]
        val effectiveId = alias?.first ?: calcId
        val vals = if (alias != null) rawVals + ("tab_mode" to alias.second) else rawVals

        fun d(k: String, def: Double? = null): Double? {
            val raw = vals[k]?.trim()?.replace(',', '.')
            if (raw.isNullOrBlank()) return def
            return raw.toDoubleOrNull() ?: def
        }
        fun req(k: String): Double? = vals[k]?.trim()?.replace(',', '.')?.toDoubleOrNull()
        fun s(k: String, def: String = ""): String = vals[k]?.takeIf { it.isNotBlank() } ?: def
        fun b(k: String): Boolean {
            val v = vals[k]?.lowercase()?.trim() ?: return false
            return v == "true" || v == "1" || v == "да" || v == "yes"
        }
        fun i(k: String, def: Int = 0): Int = s(k, "").replace(',', '.').toDoubleOrNull()?.toInt() ?: def

        return when (effectiveId) {
            "gfr_and_ccr_calculator" -> {
                val tab = s("tab_mode", "stable_ckd_epi")
                val age = req("age_years")
                val isFemale = s("sex", "male") == "female"
                val scrUmol = req("creatinine_umol_l")
                when (tab) {
                    "stable_ckd_epi" -> {
                        if (age == null || scrUmol == null || age <= 0 || scrUmol <= 0) return null
                        val ckd = calculateCkdEpi2021(scrUmol, age, isFemale) ?: return null
                        val scrMg = scrUmol / 88.4
                        val mdrd = 175.0 * scrMg.pow(-1.154) * age.pow(-0.203) * (if (isFemale) 0.742 else 1.0)
                        val w = d("weight_kg"); val h = d("height_cm")
                        val bsa = calculateBsaDuBois(w, h)
                        val deidxVal = calculateDeindexedGfr(ckd, w, h)
                        val deidx = if (bsa != null && deidxVal != null) {
                            "\nППТ (ДюБуа): ${fmt(bsa, 2)} м² • Деиндексированная рСКФ: ${fmt(deidxVal, 1)} мл/мин"
                        } else ""
                        val markers = b("has_kidney_damage_markers")
                        val stage = when {
                            ckd >= 90 -> if (markers) "ХБП С1 (≥ 90)" else "Норма (≥ 90; без маркеров — не ХБП)"
                            ckd >= 60 -> if (markers) "ХБП С2 (60–89)" else "Незначительное снижение (60–89)"
                            ckd >= 45 -> "ХБП С3а (45–59)"
                            ckd >= 30 -> "ХБП С3б (30–44)"
                            ckd >= 15 -> "ХБП С4 (15–29)"
                            else -> "ХБП С5 (< 15)"
                        }
                        MedicalCalcOutput(
                            primaryValue = fmt(ckd, 1),
                            unit = "мл/мин/1,73 м²",
                            details = "CKD-EPI 2021 (совпадает с «СКФ и дозы») • SCr = ${fmt(scrMg, 2)} мг/дл\nMDRD (справочно): ${fmt(mdrd, 1)} мл/мин/1,73 м²$deidx",
                            interpretation = stage,
                            isWarning = ckd < 45
                        )
                    }
                    "aki_jelliffe" -> {
                        if (age == null || scrUmol == null || age <= 0 || scrUmol <= 0) return null
                        val w = d("weight_kg"); val h = d("height_cm")
                        val ccr = calculateJelliffeAki(scrUmol, age, w, h, isFemale) ?: return null
                        val bsa = calculateBsaDuBois(w, h)
                        val extra = if (bsa != null) "\nППТ (ДюБуа): ${fmt(bsa, 2)} м² (учтена в формуле)" else ""
                        MedicalCalcOutput(
                            primaryValue = fmt(ccr, 1),
                            unit = "мл/мин",
                            details = "Jelliffe (1973, совпадает с «СКФ и дозы») для нестационарного SCr (ОПП)$extra",
                            interpretation = if (ccr < 30) "Выраженное снижение СКФ — требуется коррекция доз ЛС" else if (ccr < 60) "Умеренное снижение СКФ" else "Сохранена (≥ 60 мл/мин)",
                            isWarning = ccr < 30
                        )
                    }
                    else -> {
                        val uc = req("urine_creatinine") ?: return null
                        val sc = req("serum_creatinine") ?: return null
                        val vol = req("urine_volume_ml") ?: return null
                        val mins = d("collection_minutes", 1440.0) ?: 1440.0
                        if (sc <= 0 || mins <= 0) return null
                        val uRatio = uc / sc
                        val minuteDiuresis = vol / mins
                        val ccr = uRatio * minuteDiuresis
                        MedicalCalcOutput(
                            primaryValue = fmt(ccr, 1),
                            unit = "мл/мин",
                            details = "Минутный диурез: ${fmt(minuteDiuresis, 2)} мл/мин • U/P = ${fmt(uRatio, 1)}",
                            interpretation = when {
                                ccr < 15 -> "Терминальное снижение (< 15 мл/мин)"
                                ccr < 30 -> "Выраженное снижение (15–29 мл/мин)"
                                ccr < 60 -> "Умеренное снижение (30–59 мл/мин)"
                                else -> "Норма / незначительное снижение (≥ 60 мл/мин)"
                            },
                            isWarning = ccr < 30
                        )
                    }
                }
            }

            "fluid_balance_and_losses" -> {
                val tab = s("tab_mode", "icu_balance_and_losses")
                val w = (if (tab == "dehydration_percent" && s("calc_mode", "by_percent") == "by_weights") {
                    d("weight_before_kg") ?: d("weight_kg")
                } else {
                    req("weight_kg")
                }) ?: return null
                if (w <= 0) return null
                val isFemale = s("sex", "male") == "female"
                val ageYears = d("age_years")
                val elderlyCaution = ageYears != null && ageYears > 65.0 && s("base_profile", "icu_adult") == "icu_adult"
                fun basePhys(): Double = when (s("base_profile", "icu_adult")) {
                    "icu_restrictive" -> 20.0 * w
                    "post40_100_adult" -> 35.0 * w
                    "post40_100_child" -> when (s("age_band", "y2_5")) {
                        "m1_y1" -> 120.0 * w
                        "y1_2" -> 100.0 * w
                        "y2_5" -> 80.0 * w
                        "y5_10" -> 60.0 * w
                        else -> 50.0 * w
                    }
                    "peds_holliday_segar" -> when {
                        w <= 10 -> w * 100.0
                        w <= 20 -> 1000.0 + (w - 10.0) * 50.0
                        else -> 1500.0 + (w - 20.0) * 20.0
                    }
                    else -> (if (elderlyCaution) 22.5 else 25.0) * w
                }
                val elderlyNote = if (elderlyCaution) "\nПоправка возраст > 65 лет: осторожная база 22,5 мл/кг/сут" else ""
                when (tab) {
                    "icu_balance_and_losses", "phys_req_only" -> {
                        val base = basePhys()
                        val t = d("temp_c", 36.6) ?: 36.6
                        val isPost = s("base_profile").startsWith("post40")
                        val feverAdd = if (isPost) max(0.0, t - 37.0) * 10.0 * w else max(0.0, t - 37.5) * 3.0 * w
                        val ivlAdd = if (b("unhumidified_ivl")) 900.0 else 0.0
                        val rr = d("rr_min", 16.0) ?: 16.0
                        val rrAdd = max(0.0, rr - 20.0) * 50.0
                        val sweatAdd = when (s("sweating_level", "none")) {
                            "moderate" -> 500.0; "marked" -> 1000.0; "profuse" -> 2000.0; else -> 0.0
                        }
                        if (tab == "phys_req_only") {
                            val total = base + feverAdd
                            return MedicalCalcOutput(
                                primaryValue = fmtInt(total),
                                unit = "мл/сут",
                                details = "База: ${fmtInt(base)} мл • Лихорадка: +${fmtInt(feverAdd)} мл$elderlyNote",
                                interpretation = "Суточная физиологическая потребность в жидкости"
                            )
                        }
                        val diuresis = d("diuresis_ml", 0.0) ?: 0.0
                        val diarrheaByLevel = when (s("diarrhea_level", "none")) {
                            "mild" -> 400.0
                            "moderate" -> 800.0
                            "severe" -> 1500.0
                            else -> d("diarrhea_loss_ml", 0.0) ?: 0.0
                        }
                        val path = (d("gastric_loss_ml", 0.0) ?: 0.0) +
                            (d("small_bowel_loss_ml", 0.0) ?: 0.0) +
                            diarrheaByLevel +
                            (d("bile_loss_ml", 0.0) ?: 0.0) +
                            (d("pancreatic_loss_ml", 0.0) ?: 0.0) +
                            (d("other_losses_ml", 0.0) ?: 0.0)
                        val thirdSpace = when (s("third_space_level", "none")) {
                            "ileus_1_2" -> 1000.0; "ileus_3_peritonitis" -> 2000.0; else -> 0.0
                        }
                        val perspiration = 10.0 * w
                        val insensible = perspiration + feverAdd + ivlAdd + rrAdd + sweatAdd
                        val totalOut = diuresis + path + thirdSpace + insensible
                        val endo = d("endogenous_water_ml", 300.0) ?: 300.0
                        val needIntake = max(0.0, totalOut - endo)
                        val diuStatus = when {
                            diuresis < 100.0 -> "Анурия (${fmtInt(diuresis)} мл/сут — ограничить жидкость, риск отёка лёгких!)"
                            diuresis < 500.0 -> "Олигурия (${fmtInt(diuresis)} мл/сут — оценить ОПП/гиповолемию)"
                            diuresis > 3000.0 -> "Полиурия (${fmtInt(diuresis)} мл/сут — восполнять потери, контроль Na⁺/K⁺ и глюкозы)"
                            else -> "Диурез: ${fmtInt(diuresis)} мл/сут (норма)"
                        }
                        val diuWarn = diuresis < 500.0 || diuresis > 3000.0
                        val actual = d("actual_intake_ml")
                        val (interpTxt, warnFlag, balSection) = if (actual != null) {
                            val bal = actual + endo - totalOut
                            val sign = if (bal >= 0) "+" else ""
                            when {
                                bal < -500 -> {
                                    val defMl = abs(bal)
                                    val defPct = if (w > 0) (defMl / (w * 1000.0)) * 100.0 else 0.0
                                    val (deg, degAdvice) = when {
                                        defPct > 10.0 || defMl >= 6000.0 -> "III степень (тяжёлая)" to
                                            "Экстренное восполнение 1–2 периферических вен или ЦВК: сбалансированные кристаллоиды (Рингер-лактат / Хартман), контроль КОС, Na⁺/K⁺/Cl⁻, лактата, креатинина, почасового диуреза и гемодинамики."
                                        defPct >= 5.0 || defMl >= 2500.0 -> "II степень (средняя)" to
                                            "Активная инфузия сбалансированных кристаллоидов в сочетании с энтеральной регидратацией (при отсутствии противопоказаний), контроль электролитов, КОС и почасового диуреза."
                                        else -> "I степень (лёгкая)" to
                                            "Восполнение дефицита кристаллоидами и/или энтерально под контролем диуреза, АД и ЧСС."
                                    }
                                    Triple(
                                        "Гипогидратация — $deg (дефицит ${fmtInt(defMl)} мл / ${fmt(defPct, 1)}% МТ)",
                                        true,
                                        "\nФактический баланс: $sign${fmtInt(bal)} мл/сут ($deg, ${fmt(defPct, 1)}% массы тела)\nТактика: $degAdvice"
                                    )
                                }
                                bal > 1000 -> Triple(
                                    "Гипергидратация / перегрузка ($sign${fmtInt(bal)} мл/сут)",
                                    true,
                                    "\nФактический баланс: $sign${fmtInt(bal)} мл/сут — ограничить инфузию, оценить показания к диуретикам (фуросемид), контроль отёков и лёгких."
                                )
                                else -> Triple(
                                    "Сбалансированный гидробаланс ($sign${fmtInt(bal)} мл/сут)",
                                    diuWarn,
                                    "\nФактический баланс: $sign${fmtInt(bal)} мл/сут — продолжить текущую тактику."
                                )
                            }
                        } else Triple(
                            when {
                                diuresis < 100.0 -> "Анурия — строго ограничить инфузию (восполнять только потери + перспирацию)!"
                                diuresis < 500.0 -> "Олигурия — оценить причину ОПП и не допускать перегрузки"
                                diuresis > 3000.0 -> "Полиурия — расчётная потребность повышена"
                                else -> "Расчётная потребность во введении (за вычетом эндогенной воды ${fmtInt(endo)} мл)"
                            },
                            diuWarn,
                            ""
                        )
                        val corrAdd = feverAdd + ivlAdd + rrAdd + sweatAdd
                        val corrLine = if (corrAdd > 0) " + поправки (T°/ЧД/пот/ИВЛ): +${fmtInt(corrAdd)} мл" else ""
                        MedicalCalcOutput(
                            primaryValue = fmtInt(needIntake),
                            unit = "мл/сут",
                            details = "$diuStatus\nПерспирация (10 мл/кг): ${fmtInt(perspiration)} мл$corrLine\nПат. потери и 3-е простр.: ${fmtInt(path + thirdSpace)} мл\nВсего выведено: ${fmtInt(totalOut)} мл • Эндогенная вода: −${fmtInt(endo)} мл$elderlyNote$balSection",
                            interpretation = interpTxt,
                            isWarning = warnFlag
                        )
                    }
                    "water_deficit_randall" -> {
                        val ht = req("ht") ?: return null
                        if (ht <= 0) return null
                        val htNorm = if (isFemale) 40.0 else 45.0
                        if (ht <= htNorm) {
                            MedicalCalcOutput(
                                primaryValue = "0",
                                unit = "мл",
                                details = "Ht факт.: ${fmt(ht, 1)}% ≤ Ht нормы (${fmtInt(htNorm)}%).\nФормула Рендала применима ТОЛЬКО при гемоконцентрации (Ht > ${fmtInt(htNorm)}%) без кровотечения/анемии.\nИспользуйте расчёт по Na⁺ плазмы или по % потери массы тела.",
                                interpretation = "Дефицита воды по гематокриту нет",
                                isWarning = false
                            )
                        } else {
                            val def = 0.2 * w * (1.0 - htNorm / ht) * 1000.0
                            MedicalCalcOutput(
                                primaryValue = fmtInt(def),
                                unit = "мл",
                                details = "Ht нормы: ${fmtInt(htNorm)}% • Ht факт.: ${fmt(ht, 1)}%\nВосполнить 50% расчётного дефицита (${fmtInt(def * 0.5)} мл) в первые 12–24 ч с контролем Ht и диуреза.",
                                interpretation = "Дефицит жидкости (гемоконцентрация)",
                                isWarning = def > 2000
                            )
                        }
                    }
                    "water_deficit_sodium" -> {
                        val na = req("na_plasma") ?: return null
                        val coeff = if (isFemale) 0.5 else 0.6
                        val tbw = w * coeff
                        val defL = max(0.0, tbw * (na / 140.0 - 1.0))
                        val defMl = defL * 1000.0
                        MedicalCalcOutput(
                            primaryValue = fmtInt(defMl),
                            unit = "мл",
                            details = if (defMl > 0) "Общая вода (TBW): ${fmt(tbw, 1)} л (коэф. ${fmt(coeff, 1)}) • Цель Na⁺: 140 ммоль/л\n50% объёма (${fmtInt(defMl * 0.5)} мл) восполнить за 12–24 ч (5% глюкоза / 0,45% NaCl / энтеральная вода).\nСнижать Na⁺ ≤ 0,5 ммоль/л/ч и ≤ 8–10 ммоль/л за 24 ч!"
                            else "Na⁺ факт.: ${fmt(na, 1)} ммоль/л ≤ 140 ммоль/л — свободный дефицит воды отсутствует.",
                            interpretation = if (defL > 0) "Дефицит свободной воды (гипернатриемия)" else "Дефицита свободной воды нет",
                            isWarning = na >= 155
                        )
                    }
                    "dehydration_percent" -> {
                        val mode = s("calc_mode", "by_percent")
                        val isChild = s("patient_group", "adult") == "child"
                        val (baseW, pct, defMl) = if (mode == "by_weights") {
                            val wb = req("weight_before_kg") ?: return null
                            val wn = req("weight_now_kg") ?: return null
                            if (wb <= 0) return null
                            val lossKg = max(0.0, wb - wn)
                            Triple(wb, (lossKg / wb) * 100.0, lossKg * 1000.0)
                        } else {
                            val p = req("dehydration_pct") ?: return null
                            Triple(w, max(0.0, p), max(0.0, w * p * 10.0))
                        }
                        val (deg, tactic, warn) = when {
                            pct < 5.0 -> Triple(
                                "I степень (лёгкий эксикоз, < 5%)",
                                "1. Оральная регидратация (дробное выпаивание ОРС) за 4–6 ч.\n2. Прибавить к суточной физиологической потребности и текущим потерям.",
                                false
                            )
                            pct <= 10.0 -> Triple(
                                "II степень (среднетяжёлый эксикоз, 5–10%)",
                                "1. Комбинированная регидратация: ~${fmtInt(defMl * 0.5)} мл энтерально (при отсутствии неукротимой рвоты) + ~${fmtInt(defMl * 0.5)} мл в/в кристаллоидами.\n2. При рвоте/отказе от питья — весь объём парентерально.",
                                true
                            )
                            else -> Triple(
                                "III степень (тяжёлый эксикоз, > 10% — риск шока!)",
                                "1. Экстренный болюс кристаллоидов в/в: ${fmtInt(if (isChild) baseW * 20.0 else min(baseW * 30.0, 2000.0))} мл.\n2. Далее восполнить оставшийся дефицит + физиологическую потребность под контролем диуреза и гемодинамики.",
                                true
                            )
                        }
                        MedicalCalcOutput(
                            primaryValue = fmtInt(defMl),
                            unit = "мл (${fmt(pct, 1)}%)",
                            details = "Исходная масса: ${fmt(baseW, 1)} кг • Потеря: ${fmt(pct, 1)}%\n$tactic",
                            interpretation = deg,
                            isWarning = warn
                        )
                    }
                    else -> {
                        val actual = req("actual_intake_ml") ?: return null
                        val diuresis = d("diuresis_ml", 0.0) ?: 0.0
                        val bal = actual - diuresis
                        MedicalCalcOutput(
                            primaryValue = (if (bal > 0) "+" else "") + fmtInt(bal),
                            unit = "мл/сут",
                            details = "Введено (V1): ${fmtInt(actual)} мл • Выведено (V2): ${fmtInt(diuresis)} мл",
                            interpretation = when {
                                bal > 1000 -> "Положительный баланс (риск гипергидратации)"
                                bal < -1000 -> "Отрицательный баланс"
                                else -> "Сбалансированно"
                            },
                            isWarning = bal > 1500
                        )
                    }
                }
            }

            "acid_base_suite" -> {
                val tab = s("tab_mode", "abg_interpret")
                when (tab) {
                    "abg_interpret" -> {
                        val ph = req("ph") ?: return null
                        val paco2 = req("paco2_mmhg") ?: return null
                        val hco3 = req("hco3_mmol") ?: return null
                        if (paco2 <= 0 || hco3 <= 0) return null
                        val phCalc = 6.10 + log10(hco3 / (0.03 * paco2))
                        val consistent = abs(ph - phCalc) <= 0.08
                        val hPlus = 24.0 * paco2 / hco3
                        val course = s("course", "unknown")
                        val primary = when {
                            ph < 7.35 && hco3 < 22 -> "Метаболический ацидоз"
                            ph < 7.35 && paco2 > 45 -> "Респираторный ацидоз"
                            ph > 7.45 && hco3 > 26 -> "Метаболический алкалоз"
                            ph > 7.45 && paco2 < 35 -> "Респираторный алкалоз"
                            else -> "pH в норме / компенсированное нарушение"
                        }
                        val comp = when {
                            ph < 7.35 && hco3 < 22 -> {
                                val exp = 1.5 * hco3 + 8.0
                                "Компенсация (Винтер): ожидаемое PaCO₂ ${fmt(exp - 2, 1)}–${fmt(exp + 2, 1)} мм рт. ст."
                            }
                            ph > 7.45 && hco3 > 26 -> {
                                val exp = 0.7 * (hco3 - 24.0) + 40.0
                                "Компенсация: ожидаемое PaCO₂ ${fmt(exp - 5, 1)}–${fmt(exp + 5, 1)} мм рт. ст."
                            }
                            ph < 7.35 && paco2 > 45 -> {
                                val dp = (paco2 - 40.0) / 10.0
                                val exp = if (course == "chronic") 24.0 + 3.5 * dp else 24.0 + 1.0 * dp
                                "Компенсация (${if (course == "chronic") "хрон." else "остр."}): ожидаемое HCO₃⁻ ≈ ${fmt(exp, 1)} ммоль/л"
                            }
                            ph > 7.45 && paco2 < 35 -> {
                                val dp = (40.0 - paco2) / 10.0
                                val exp = if (course == "chronic") 24.0 - 4.5 * dp else 24.0 - 2.0 * dp
                                "Компенсация (${if (course == "chronic") "хрон." else "остр."}): ожидаемое HCO₃⁻ ≈ ${fmt(exp, 1)} ммоль/л"
                            }
                            else -> "Проверка Хендерсона–Хассельбаха: ${if (consistent) "бланк согласован" else "НЕСОГЛАСОВАН (перепроверьте анализ!)"}"
                        }
                        val lines = mutableListOf(
                            "1. [H⁺] = ${fmt(hPlus, 1)} нмоль/л • расч. pH = ${fmt(phCalc, 2)} (${if (consistent) "ок" else "проверьте бланк!"})",
                            "2. $comp"
                        )
                        val na = d("na"); val cl = d("cl"); val alb = d("albumin_g_l", 40.0) ?: 40.0
                        if (na != null && cl != null) {
                            val ag = na - (cl + hco3)
                            val agCorr = ag + 0.25 * (40.0 - alb)
                            val agType = if (agCorr > 12) "повышенный АП (лактат/кетоны/уремия/токсины)" else "нормальный АП"
                            lines.add("3. АП: ${fmt(ag, 1)} • скорр. на альбумин: ${fmt(agCorr, 1)} ммоль/л ($agType)")
                        }
                        val pao2 = d("pao2_mmhg"); val fio2 = d("fio2_frac", 0.21) ?: 0.21
                        if (pao2 != null && fio2 > 0) {
                            val pf = pao2 / fio2
                            val ards = when { pf < 100 -> "тяжёлая гипоксемия / ОРДС"; pf < 200 -> "умеренная"; pf < 300 -> "лёгкая"; else -> "норма" }
                            lines.add("4. Респираторный индекс PaO₂/FiO₂: ${fmtInt(pf)} мм рт. ст. ($ards)")
                        }
                        val lac = d("lactate")
                        if (lac != null) {
                            val lacTxt = when { lac > 4 -> "ВЫСОКИЙ риск (шок/гипоперфузия!)"; lac >= 2 -> "серая зона (2–4)"; else -> "норма" }
                            lines.add("Лактат: ${fmt(lac, 1)} ммоль/л ($lacTxt)")
                        }
                        val be = d("be_mmol"); val w = d("weight_kg", 75.0) ?: 75.0
                        if (ph < 7.15 && hco3 < 22 && be != null && be < -5) {
                            val mmol = 0.3 * w * abs(be)
                            lines.add("Коррекция NaHCO₃ (при pH < 7,15): ${fmtInt(mmol)} ммоль (8,4%: ${fmtInt(mmol)} мл; 4%: ${fmtInt(mmol * 2.1)} мл). Ввести ½ дозы в/в медленно под контролем КЩС и K⁺!")
                        } else if (ph < 7.35 && hco3 < 22) {
                            lines.add("Коррекция NaHCO₃ рутинно НЕ показана (pH ≥ 7,15) — устраняйте причину ацидоза.")
                        }
                        MedicalCalcOutput(
                            primaryValue = fmt(ph, 2),
                            unit = "pH (расч. ${fmt(phCalc, 2)})",
                            details = lines.joinToString("\n"),
                            interpretation = primary,
                            isWarning = ph < 7.25 || ph > 7.55 || !consistent
                        )
                    }
                    "anion_gap" -> {
                        val na = req("na") ?: return null
                        val cl = req("cl") ?: return null
                        val hco3 = req("hco3_mmol") ?: return null
                        val alb = d("albumin_g_l", 40.0) ?: 40.0
                        val ag = na - (cl + hco3)
                        val agCorr = ag + 0.25 * (40.0 - alb)
                        MedicalCalcOutput(
                            primaryValue = fmt(agCorr, 1),
                            unit = "ммоль/л",
                            details = "АП (без поправки): ${fmt(ag, 1)} ммоль/л • Альбумин: ${fmt(alb, 0)} г/л",
                            interpretation = when {
                                agCorr > 12 -> "Повышенный АП (лактат, кетоны, уремия, токсины)"
                                agCorr < 3 -> "Сниженный АП (гипоальбуминемия, парапротеинемия)"
                                else -> "Нормальный АП (8–12 ммоль/л)"
                            },
                            isWarning = agCorr > 16
                        )
                    }
                    else -> {
                        val w = req("weight_kg") ?: return null
                        val agent = s("correction_agent", "nahco3_acidosis")
                        when (agent) {
                            "nahco3_acidosis" -> {
                                val be = req("be_abs") ?: return null
                                val mmol = 0.3 * w * be
                                val ml4 = mmol * 2.1
                                val ml84 = mmol
                                MedicalCalcOutput(
                                    primaryValue = fmtInt(mmol),
                                    unit = "ммоль NaHCO₃",
                                    details = "4% р-р: ${fmtInt(ml4)} мл • 8,4% р-р: ${fmtInt(ml84)} мл (ориентир 50% за 1–2 ч под контролем КЩС)",
                                    interpretation = "Формула: 0,3 × масса × |BE|"
                                )
                            }
                            "nacl_hypochloremia" -> {
                                val cl = req("cl") ?: return null
                                val def = max(0.0, 100.0 - cl) * 0.2 * w
                                MedicalCalcOutput(
                                    primaryValue = fmtInt(def),
                                    unit = "ммоль Cl⁻",
                                    details = "Эквивалентно ~${fmtInt(def / 0.154)} мл NaCl 0,9%",
                                    interpretation = "Целевой Cl⁻ 100 ммоль/л (формула: 0,2 × вес × (100 − Cl))"
                                )
                            }
                            else -> {
                                val be = req("be_excess") ?: return null
                                val hcl = 0.2 * w * be
                                MedicalCalcOutput(
                                    primaryValue = fmt(hcl, 1),
                                    unit = "ммоль HCl",
                                    details = "0,1 М HCl: ${fmtInt(hcl * 10.0)} мл (только в ЦВК, медленно!)",
                                    interpretation = "Тяжёлый метаболический алкалоз (после коррекции K⁺ и Cl⁻)",
                                    isWarning = true
                                )
                            }
                        }
                    }
                }
            }

            "body_weight_and_anthropometry" -> {
                val h = req("height_cm") ?: return null
                val w = req("weight_kg") ?: return null
                if (h <= 0 || w <= 0) return null
                val isFemale = s("sex", "male") == "female"
                val hm = h / 100.0
                val bmi = w / (hm * hm)
                val bsa = sqrt(h * w / 3600.0)
                val pbw = (if (isFemale) 45.5 else 50.0) + 0.9055 * (h - 152.4)
                val adjF = d("adj_factor", 0.4) ?: 0.4
                val adjBw = pbw + adjF * (w - pbw)
                val lorentz = h - 100.0 - (h - 150.0) / (if (isFemale) 2.5 else 4.0)
                val vt6 = pbw * 6.0; val vt8 = pbw * 8.0
                val cat = when {
                    bmi < 18.5 -> "Дефицит массы тела"
                    bmi < 25 -> "Нормальная масса тела"
                    bmi < 30 -> "Избыточная масса тела"
                    bmi < 35 -> "Ожирение I ст."
                    bmi < 40 -> "Ожирение II ст."
                    else -> "Ожирение III ст."
                }
                MedicalCalcOutput(
                    primaryValue = fmt(bmi, 1),
                    unit = "кг/м² (ИМТ)",
                    details = "ППТ (Мостеллер): ${fmt(bsa, 2)} м²\nIBW / PBW (Devine/ARDSNet): ${fmt(pbw, 1)} кг\nAdjBW (${fmt(adjF, 2)}): ${fmt(adjBw, 1)} кг • Лоренц: ${fmt(lorentz, 1)} кг\nБезопасный ДО (6–8 мл/кг PBW): ${fmtInt(vt6)}–${fmtInt(vt8)} мл",
                    interpretation = cat,
                    isWarning = bmi >= 30 || bmi < 18.5
                )
            }

            "ufh_dosing_and_titration" -> {
                val w = req("weight_kg") ?: return null
                if (w <= 0) return null
                val syrIu = d("syringe_ufh_iu", 25000.0) ?: 25000.0
                val syrVol = d("syringe_vol_ml", 50.0) ?: 50.0
                val conc = if (syrVol > 0) syrIu / syrVol else 500.0
                val mode = s("pathology_mode", "vte_post43")
                val (bolus, startRate) = when (mode) {
                    "vte_post43" -> min(5000.0, 80.0 * w) to (18.0 * w)
                    "vte_post_tlt_post43" -> 0.0 to (18.0 * w)
                    "acs_cardio" -> min(4000.0, 60.0 * w) to min(1000.0, 12.0 * w)
                    "vte_hematology_sec" -> min(5000.0, 80.0 * w) to min(1250.0, 18.0 * w)
                    "dic_hypercoag" -> 0.0 to (10.0 * w)
                    "pediatric_thrombosis" -> (75.0 * w) to (if ((d("age_years", 5.0) ?: 5.0) < 1.0) 28.0 * w else 20.0 * w)
                    else -> min(5000.0, 80.0 * w) to (18.0 * w)
                }
                val startMlH = startRate / conc
                val apttMode = s("aptt_input_mode", "none_start_only")
                var ratio: Double? = null
                if (apttMode == "patient_and_control") {
                    val p = d("aptt_patient_sec"); val c = d("aptt_control_sec", 32.0) ?: 32.0
                    if (p != null && c > 0) ratio = p / c
                } else if (apttMode == "ratio_direct") {
                    ratio = d("aptt_ratio_direct")
                } else if (apttMode == "seconds_direct") {
                    val p = d("aptt_patient_sec")
                    if (p != null) ratio = p / 32.0
                }
                if (apttMode == "none_start_only" || ratio == null) {
                    val checkH = if (mode == "dic_hypercoag") "4" else "6"
                    val step1 = if (bolus > 0) "1. Болюс в/в: ${fmtInt(bolus)} ЕД (${fmt(bolus / conc, 1)} мл)"
                    else "1. Нагрузочный болюс не требуется"
                    val step2 = "2. Инфузомат: ${fmtInt(startRate)} ЕД/ч (${fmt(startMlH, 1)} мл/ч)"
                    val step3 = "3. Контроль АЧТВ через $checkH ч"
                    MedicalCalcOutput(
                        primaryValue = "${fmtInt(startRate)} ЕД/ч",
                        unit = "(${fmt(startMlH, 1)} мл/ч)",
                        details = "Конц. в шприце: ${fmtInt(conc)} ЕД/мл\n$step1\n$step2\n$step3",
                        interpretation = "Стартовый режим НФГ — контроль АЧТВ через $checkH ч",
                        isWarning = false
                    )
                } else {
                    val curRateRaw = d("current_rate_value")
                    val curUnit = s("current_rate_unit", "ml_h")
                    val curIuH = curRateRaw?.takeIf { it > 0 }?.let { raw ->
                        if (curUnit == "ml_h") raw * conc else raw
                    }
                    val (reBolus, deltaIuH, pauseMin, interp, warn, nextCheck) = when {
                        ratio < 1.2 -> UfhTitrStep(min(5000.0, 80.0 * w), 4.0 * w, 0, "Недостаточная антикоагуляция (R < 1,2) — болюс и повысить скорость", true, "через 6 ч")
                        ratio < 1.5 -> UfhTitrStep(min(5000.0, 40.0 * w), 2.0 * w, 0, "Ниже целевого окна (R 1,2–1,49) — болюс и повысить скорость", true, "через 6 ч")
                        ratio <= 2.3 -> UfhTitrStep(0.0, 0.0, 0, "Целевой диапазон АЧТВ (R 1,5–2,3) — оставить без изменений", false, "через 12–24 ч")
                        ratio <= 3.0 -> UfhTitrStep(0.0, -2.0 * w, 0, "Выше целевого окна (R 2,31–3,0) — снизить скорость", true, "через 6 ч")
                        else -> UfhTitrStep(0.0, -3.0 * w, 60, "Передозировка / риск кровотечения (R > 3,0) — СТОП на 1 час!", true, "через 6 ч")
                    }
                    val newIuH = curIuH?.let { max(0.0, it + deltaIuH) }
                    val newMlH = newIuH?.div(conc)
                    val deltaSign = if (deltaIuH > 0) "+" else "−"
                    val step1 = when {
                        pauseMin > 0 -> "1. Остановить инфузию на $pauseMin мин"
                        reBolus > 0 -> "1. Повторный болюс в/в: ${fmtInt(reBolus)} ЕД (${fmt(reBolus / conc, 1)} мл)"
                        else -> "1. Повторный болюс не нужен"
                    }
                    val step2 = when {
                        newIuH != null && curIuH != null && deltaIuH != 0.0 ->
                            "2. Скорость: ${fmtInt(curIuH)} → ${fmtInt(newIuH)} ЕД/ч (${fmt(curIuH / conc, 1)} → ${fmt(newMlH!!, 1)} мл/ч; Δ $deltaSign${fmtInt(abs(deltaIuH))} ЕД/ч)"
                        newIuH != null ->
                            "2. Скорость оставить прежней: ${fmtInt(newIuH)} ЕД/ч (${fmt(newMlH!!, 1)} мл/ч)"
                        deltaIuH == 0.0 ->
                            "2. Скорость инфузии оставить без изменений"
                        else ->
                            "2. Изменить скорость: $deltaSign${fmtInt(abs(deltaIuH))} ЕД/ч ($deltaSign${fmt(abs(deltaIuH) / conc, 2)} мл/ч). Укажите текущую скорость для точного итога."
                    }
                    val step3 = "3. Повторный контроль АЧТВ $nextCheck"
                    val (pVal, pUnit) = when {
                        newIuH != null -> "${fmtInt(newIuH)} ЕД/ч" to "(${fmt(newMlH!!, 1)} мл/ч)"
                        deltaIuH == 0.0 -> "Без изменений" to "R(АЧТВ) = ${fmt(ratio, 2)}"
                        else -> "$deltaSign${fmtInt(abs(deltaIuH))} ЕД/ч" to "($deltaSign${fmt(abs(deltaIuH) / conc, 2)} мл/ч)"
                    }
                    MedicalCalcOutput(
                        primaryValue = pVal,
                        unit = pUnit,
                        details = "R(АЧТВ) = ${fmt(ratio, 2)} • Конц.: ${fmtInt(conc)} ЕД/мл\n$step1\n$step2\n$step3",
                        interpretation = interp,
                        isWarning = warn
                    )
                }
            }

            "burn_management_suite" -> {
                val tab = s("tab_mode", "shock_and_prognosis")
                val w = d("weight_kg", 75.0) ?: 75.0
                val age = d("age_years", 35.0) ?: 35.0
                val tbsa = when (s("area_input_mode", "direct")) {
                    "palm_rule" -> (d("palm_sup", 0.0) ?: 0.0) + (d("palm_deep", 0.0) ?: 0.0)
                    "wallace_9" -> (d("w_head_pct", 0.0) ?: 0.0) + (d("w_ant_trunk_pct", 0.0) ?: 0.0) +
                        (d("w_post_trunk_pct", 0.0) ?: 0.0) + (d("w_arm_r_pct", 0.0) ?: 0.0) +
                        (d("w_arm_l_pct", 0.0) ?: 0.0) + (d("w_leg_r_pct", 0.0) ?: 0.0) +
                        (d("w_leg_l_pct", 0.0) ?: 0.0) + (d("w_perineum_pct", 0.0) ?: 0.0)
                    else -> d("direct_tbsa_pct", 20.0) ?: 20.0
                }
                val deep = d("deep_burn_pct", 0.0) ?: 0.0
                val sup = if (tab == "post_shock") (d("superficial_post_shock_pct", 0.0) ?: 0.0) else max(0.0, tbsa - deep)
                val inh = s("inhalation_severity", "0").toDoubleOrNull() ?: 0.0
                val eff = min(tbsa, 50.0)
                if (tab == "post_shock") {
                    val vol = 2000.0 + (sup + 3.0 * deep) * 100.0
                    return MedicalCalcOutput(
                        primaryValue = fmtInt(vol),
                        unit = "мл/сут",
                        details = "Поверхностные: ${fmt(sup, 1)}% • Глубокие: ${fmt(deep, 1)}%",
                        interpretation = "Ориентировочная суточная потребность в периоде токсемии"
                    )
                }
                val factor = if (inh > 0 || b("electro_burn")) 1.15 else 1.0
                val ageDiv = if (age > 50) 1.75 else 1.0
                val parkland = 4.0 * w * eff * factor / ageDiv
                val frank = sup + 3.0 * deep + inh
                val baux = age + tbsa + (if (inh > 0) 17.0 else 0.0)
                val prog = when {
                    frank < 30 -> "Благоприятный"
                    frank <= 60 -> "Относительно благоприятный"
                    frank <= 90 -> "Сомнительный"
                    else -> "Неблагоприятный"
                }
                MedicalCalcOutput(
                    primaryValue = fmtInt(parkland),
                    unit = "мл / 24 ч",
                    details = "TBSA: ${fmt(tbsa, 1)}% (eff ${fmt(eff, 1)}%) • 50% за 8 ч: ${fmtInt(parkland / 2)} мл • 50% за 16 ч: ${fmtInt(parkland / 2)} мл\nИндекс Франка: ${fmt(frank, 1)} ($prog) • rBaux: ${fmt(baux, 0)}",
                    interpretation = "Ожоговый шок (Паркланд, кристаллоиды)",
                    isWarning = frank > 60 || tbsa >= 20
                )
            }

            "burn_energy_needs" -> {
                val tab = s("tab_mode", "adult_toronto_hb")
                val w = req("weight_kg") ?: return null
                val h = req("height_cm") ?: return null
                val age = req("age_years") ?: return null
                val isMale = s("sex", "male") == "male"
                if (tab == "adult_toronto_hb") {
                    val bmr = if (isMale) 66.5 + 13.75 * w + 5.0 * h - 6.76 * age else 655.1 + 9.56 * w + 1.85 * h - 4.68 * age
                    val burn = d("burn_pct", 20.0) ?: 20.0
                    val calIn = d("calories_intake", bmr) ?: bmr
                    val t = d("temp_c", 37.0) ?: 37.0
                    val days = d("days_post_burn", 1.0) ?: 1.0
                    val toronto = -4343.0 + 10.5 * burn + 0.23 * calIn + 0.84 * bmr + 114.0 * t - 4.5 * days
                    MedicalCalcOutput(
                        primaryValue = fmtInt(max(bmr, toronto)),
                        unit = "ккал/сут",
                        details = "Торонто: ${fmtInt(toronto)} ккал/сут • Харрис–Бенедикт (ОО): ${fmtInt(bmr)} ккал/сут",
                        interpretation = "Расчётная энергетическая потребность (взрослые)"
                    )
                } else {
                    val hm = h / 100.0
                    val bmr = when {
                        age < 3 -> if (isMale) 0.167 * w + 1517.4 * hm - 617.6 else 16.252 * w + 1023.2 * hm - 413.5
                        age < 10 -> if (isMale) 19.59 * w + 130.3 * hm + 414.9 else 16.969 * w + 161.8 * hm + 371.2
                        else -> if (isMale) 16.25 * w + 137.2 * hm + 515.5 else 8.365 * w + 465.0 * hm + 200.0
                    }
                    val sf = d("stress_factor", 1.3) ?: 1.3
                    MedicalCalcOutput(
                        primaryValue = fmtInt(bmr * sf),
                        unit = "ккал/сут",
                        details = "Шофилд (ОО): ${fmtInt(bmr)} ккал/сут • Стресс-фактор: ${fmt(sf, 2)}",
                        interpretation = "Педиатрическая энергопотребность"
                    )
                }
            }

            "abi_ankle_brachial_index" -> {
                val ankle = req("ankle_sbp") ?: return null
                val br = req("brachial_sbp") ?: return null
                if (br <= 0) return null
                val abi = ankle / br
                val interp = when {
                    abi > 1.4 -> "Некомпрессируемые артерии (кальциноз / медиасклероз)"
                    abi >= 0.91 -> "Норма (0,91–1,40)"
                    abi >= 0.7 -> "Лёгкое поражение артерий (ЗПА)"
                    abi >= 0.4 -> "Умеренное поражение артерий"
                    else -> "Критическая ишемия конечности (< 0,40)"
                }
                MedicalCalcOutput(fmt(abi, 2), "ЛПИ", "САД лодыжка / САД плечо = ${fmtInt(ankle)} / ${fmtInt(br)}", interp, abi < 0.7 || abi > 1.4)
            }

            "liver_steatosis_fibrosis_panel" -> {
                val tab = s("tab_mode", "fibrosis")
                val ast = req("ast") ?: return null
                val alt = req("alt") ?: return null
                if (alt <= 0) return null
                when (tab) {
                    "fibrosis" -> {
                        val age = req("age_years") ?: return null
                        val plt = req("platelets") ?: return null
                        if (plt <= 0) return null
                        val fib4 = (age * ast) / (plt * sqrt(alt))
                        val bmi = d("bmi"); val alb = d("albumin_g_dl"); val dm = if (b("dm_or_ifg")) 1.0 else 0.0
                        val nfsText = if (bmi != null && alb != null) {
                            val nfs = -1.675 + 0.037 * age + 0.094 * bmi + 1.13 * dm + 0.99 * (ast / alt) - 0.013 * plt - 0.66 * alb
                            "\nNFS: ${fmt(nfs, 2)}"
                        } else ""
                        MedicalCalcOutput(
                            primaryValue = fmt(fib4, 2),
                            unit = "FIB-4",
                            details = "Возраст × АсАТ / (Tr × √АлАТ)$nfsText",
                            interpretation = when {
                                fib4 < 1.3 -> "Низкий риск выраженного фиброза (< 1,30)"
                                fib4 <= 2.67 -> "Неопределённый риск — требуется эластография"
                                else -> "Высокий риск фиброза F3–F4 (> 2,67)"
                            },
                            isWarning = fib4 > 2.67
                        )
                    }
                    "steatosis" -> {
                        val bmi = req("bmi") ?: return null
                        val isFem = s("sex", "male") == "female"
                        val hsi = 8.0 * (alt / ast) + bmi + (if (b("dm_or_ifg")) 2.0 else 0.0) + (if (isFem) 2.0 else 0.0)
                        val tg = d("tg_mg_dl"); val ggt = d("ggt"); val waist = d("waist_cm")
                        val fliText = if (tg != null && ggt != null && waist != null && tg > 0 && ggt > 0) {
                            val y = 0.953 * ln(tg) + 0.139 * bmi + 0.718 * ln(ggt) + 0.053 * waist - 15.745
                            "\nFLI: ${fmt(exp(y) / (1.0 + exp(y)) * 100.0, 1)}"
                        } else ""
                        MedicalCalcOutput(fmt(hsi, 1), "HSI", "8 × (АлАТ/АсАТ) + ИМТ + СД + пол$fliText", if (hsi > 36) "Высокая вероятность стеатоза (> 36)" else if (hsi < 30) "Стеатоз маловероятен (< 30)" else "Серая зона (30–36)", hsi > 36)
                    }
                    else -> {
                        val ratio = ast / alt
                        val mcv = d("mcv", 90.0) ?: 90.0
                        val bmi = d("bmi", 25.0) ?: 25.0
                        val isFem = s("sex", "male") == "female"
                        val ani = -58.5 + 0.637 * mcv + 3.91 * ratio - 0.406 * bmi + (if (!isFem) 6.35 else 0.0)
                        MedicalCalcOutput(fmt(ani, 1), "ANI", "АсАТ/АлАТ = ${fmt(ratio, 2)} • MCV = ${fmt(mcv, 0)} фл", if (ani > 0) "Вероятнее алкогольная болезнь печени (АБП)" else "Вероятнее НАЖБП / МАЖБП")
                    }
                }
            }

            "dic_and_sic_suite" -> {
                val tab = s("tab_mode", "stage1_sic")
                val plt = req("platelets") ?: return null
                if (tab == "stage1_sic") {
                    val inr = req("inr") ?: return null
                    val sofa = d("sofa_total", 0.0) ?: 0.0
                    val pPts = when { plt < 100 -> 2; plt < 150 -> 1; else -> 0 }
                    val iPts = when { inr > 1.4 -> 2; inr > 1.2 -> 1; else -> 0 }
                    val sPts = when { sofa >= 2 -> 2; sofa >= 1 -> 1; else -> 0 }
                    val tot = pPts + iPts + sPts
                    MedicalCalcOutput("$tot", "баллов (SIC)", "Tr: +$pPts • МНО: +$iPts • SOFA: +$sPts", if (tot >= 4) "Критерии сепсис-индуцированной коагулопатии (SIC ≥ 4)!" else "SIC не подтверждён (< 4)", tot >= 4)
                } else {
                    val pPts = when { plt < 50 -> 2; plt <= 100 -> 1; else -> 0 }
                    val fm = i("fibrin_marker_level", 0)
                    val ptDiff = if (s("pt_input_mode") == "patient_and_control") {
                        (d("pt_patient_sec", 14.0) ?: 14.0) - (d("pt_control_sec", 14.0) ?: 14.0)
                    } else (d("pt_prolongation_sec", 0.0) ?: 0.0)
                    val ptPts = when { ptDiff > 6 -> 2; ptDiff >= 3 -> 1; else -> 0 }
                    val fib = d("fibrinogen", 2.5) ?: 2.5
                    val fPts = if (fib < 1.0) 1 else 0
                    val tot = pPts + fm + ptPts + fPts
                    MedicalCalcOutput("$tot", "баллов (ISTH)", "Tr: +$pPts • Фибрин: +$fm • ΔПТВ: +$ptPts • Фибриноген: +$fPts", if (tot >= 5) "Явный ДВС-синдром (Overt DIC ≥ 5)!" else "Нет явного ДВС (< 5)", tot >= 5)
                }
            }

            "infusomat_calculator" -> {
                val w = d("weight_kg", 70.0) ?: 70.0
                val finalVol = req("final_volume_ml") ?: return null
                if (finalVol <= 0) return null
                val mgTotal = if (s("prep_mode", "from_amount") == "from_percent") {
                    (req("stock_conc_pct") ?: return null) * 10.0 * (req("ampoule_volume_ml") ?: return null)
                } else (req("drug_amount") ?: return null)
                val concMgMl = mgTotal / finalVol
                val unit = s("dose_unit", "mcg_kg_min")
                val dir = s("direction", "dose_to_rate")
                if (dir == "dose_to_rate") {
                    val dose = req("dose_value") ?: return null
                    val rate = when (unit) {
                        "mcg_kg_min" -> (dose * w * 60.0) / (concMgMl * 1000.0)
                        "mcg_kg_h" -> (dose * w) / (concMgMl * 1000.0)
                        "mg_kg_h" -> (dose * w) / concMgMl
                        "mcg_min" -> (dose * 60.0) / (concMgMl * 1000.0)
                        "mg_min" -> (dose * 60.0) / concMgMl
                        "mg_h", "U_h" -> dose / concMgMl
                        "U_kg_h" -> (dose * w) / concMgMl
                        "U_min" -> (dose * 60.0) / concMgMl
                        else -> dose / concMgMl
                    }
                    MedicalCalcOutput(fmt(rate, 2), "мл/ч", "Конц.: ${fmt(concMgMl, 3)} мг/мл (${fmt(concMgMl / 10.0, 3)}%) • ${fmt(rate / 60.0, 2)} мл/мин", "Скорость инфузомата")
                } else {
                    val rate = req("rate_ml_h_input") ?: return null
                    val dose = when (unit) {
                        "mcg_kg_min" -> (rate * concMgMl * 1000.0) / (w * 60.0)
                        "mcg_kg_h" -> (rate * concMgMl * 1000.0) / w
                        "mg_kg_h" -> (rate * concMgMl) / w
                        "mcg_min" -> (rate * concMgMl * 1000.0) / 60.0
                        "mg_min", "U_min" -> (rate * concMgMl) / 60.0
                        "U_kg_h" -> (rate * concMgMl) / w
                        else -> rate * concMgMl
                    }
                    MedicalCalcOutput(fmt(dose, 3), unit, "Конц.: ${fmt(concMgMl, 3)} мг/мл • Скорость: ${fmt(rate, 1)} мл/ч", "Текущая доза инфузии")
                }
            }

            "cha2ds2_vasc" -> {
                val agePts = when (s("age_band", "lt_65")) { "ge_75" -> 2; "age_65_74" -> 1; else -> 0 }
                val va = (if (b("chf_lv_dysf")) 1 else 0) + (if (b("hypertension")) 1 else 0) + agePts +
                    (if (b("diabetes")) 1 else 0) + (if (b("stroke_tia_te")) 2 else 0) + (if (b("vascular_disease")) 1 else 0)
                val vasc = va + (if (b("is_female")) 1 else 0)
                val interp = when {
                    va >= 2 -> "Высокий риск инсульта — показаны антикоагулянты (ПОАК предпочтительны)"
                    va == 1 -> "Умеренный риск — рассмотреть антикоагулянты (ОАК)"
                    else -> "Низкий риск — антикоагулянты обычно не требуются"
                }
                MedicalCalcOutput("$vasc", "баллов", "CHA₂DS₂-VA (без пола): $va б.", interp, va >= 2)
            }

            "revised_geneva_pe" -> {
                val hrO = when (s("hr_band", "lt_75")) { "ge_95" -> 5; "hr_75_94" -> 3; else -> 0 }
                val hrS = when (s("hr_band", "lt_75")) { "ge_95" -> 2; "hr_75_94" -> 1; else -> 0 }
                val orig = (if (b("prior_vte")) 3 else 0) + hrO + (if (b("surgery_or_fracture_1m")) 2 else 0) +
                    (if (b("hemoptysis")) 2 else 0) + (if (b("active_cancer")) 2 else 0) + (if (b("unilateral_leg_pain")) 3 else 0) +
                    (if (b("leg_palpation_pain_or_edema")) 4 else 0) + (if (b("age_gt_65")) 1 else 0)
                val simp = (if (b("prior_vte")) 1 else 0) + hrS + (if (b("surgery_or_fracture_1m")) 1 else 0) +
                    (if (b("hemoptysis")) 1 else 0) + (if (b("active_cancer")) 1 else 0) + (if (b("unilateral_leg_pain")) 1 else 0) +
                    (if (b("leg_palpation_pain_or_edema")) 1 else 0) + (if (b("age_gt_65")) 1 else 0)
                val p = when { orig >= 11 -> "Высокая вероятность ТЭЛА"; orig >= 4 -> "Промежуточная вероятность ТЭЛА"; else -> "Низкая вероятность ТЭЛА" }
                MedicalCalcOutput("$orig", "б. (ориг.)", "Упрощённая Geneva: $simp б.", p, orig >= 11)
            }

            "pesi_spesi_pe" -> {
                val age = req("age_years") ?: return null
                val pesi = age.toInt() + (if (b("is_male")) 10 else 0) + (if (b("cancer")) 30 else 0) +
                    (if (b("chf")) 10 else 0) + (if (b("chronic_lung")) 10 else 0) + (if (b("hr_ge_110")) 20 else 0) +
                    (if (b("sbp_lt_100")) 30 else 0) + (if (b("rr_ge_30")) 20 else 0) + (if (b("temp_lt_36")) 20 else 0) +
                    (if (b("altered_mental")) 60 else 0) + (if (b("spo2_lt_90")) 20 else 0)
                val spesi = (if (age > 80) 1 else 0) + (if (b("cancer")) 1 else 0) + (if (b("chf") || b("chronic_lung")) 1 else 0) +
                    (if (b("hr_ge_110")) 1 else 0) + (if (b("sbp_lt_100")) 1 else 0) + (if (b("spo2_lt_90")) 1 else 0)
                val cls = when { pesi <= 65 -> "I (очень низкий)"; pesi <= 85 -> "II (низкий)"; pesi <= 105 -> "III (промежуточный)"; pesi <= 125 -> "IV (высокий)"; else -> "V (очень высокий)" }
                MedicalCalcOutput("$pesi", "PESI (класс $cls)", "sPESI: $spesi б. (${if (spesi == 0) "низкий риск" else "повышенный риск"})", if (b("hemodynamic_instability")) "ВЫСОКИЙ риск ранней смерти (шок / гипотензия)!" else "Класс тяжести ТЭЛА", spesi > 0 || b("hemodynamic_instability"))
            }

            "padua_vte_score" -> {
                val tot = (if (b("active_cancer")) 3 else 0) + (if (b("prior_vte")) 3 else 0) + (if (b("immobilization_3d")) 3 else 0) +
                    (if (b("thrombophilia")) 3 else 0) + (if (b("trauma_or_surgery_1m")) 2 else 0) + (if (b("age_gt_70")) 2 else 0) +
                    (if (b("hf_or_rf")) 1 else 0) + (if (b("ami_or_stroke")) 1 else 0) + (if (b("acute_infection_or_rheum")) 1 else 0) +
                    (if (b("obesity_bmi_30")) 1 else 0) + (if (b("hrt_or_oc")) 1 else 0)
                MedicalCalcOutput("$tot", "баллов", "Возраст > 70 лет = +2 б.", if (tot >= 4) "Высокий риск ВТЭО (≥ 4) — показана профилактика" else "Низкий риск ВТЭО (< 4)", tot >= 4)
            }

            "improve_bleeding_score" -> {
                val gfr = when (s("gfr_band", "ge_60")) { "lt_30" -> 2.5; "gfr_30_59" -> 1.0; else -> 0.0 }
                val age = when (s("age_band", "le_40")) { "ge_85" -> 3.5; "age_41_84" -> 1.5; else -> 0.0 }
                val tot = gfr + age + (if (b("is_male")) 1.0 else 0.0) + (if (b("active_cancer")) 2.0 else 0.0) +
                    (if (b("rheum_disease")) 2.0 else 0.0) + (if (b("cvc")) 2.0 else 0.0) + (if (b("in_icu")) 2.5 else 0.0) +
                    (if (b("inr_gt_1_5")) 2.5 else 0.0) + (if (b("platelets_lt_50")) 4.0 else 0.0) +
                    (if (b("prior_bleed_3m")) 4.0 else 0.0) + (if (b("active_gi_ulcer")) 4.5 else 0.0)
                MedicalCalcOutput(fmt(tot, 1), "баллов", "Порог высокого риска: ≥ 7,0 баллов", if (tot >= 7.0) "Высокий риск кровотечений — предпочтительна мех. профилактика" else "Низкий риск кровотечений", tot >= 7.0)
            }

            "khorana_vte_score" -> {
                val site = when (s("cancer_site", "other")) { "very_high" -> 2; "high" -> 1; else -> 0 }
                val plt = if ((d("platelets", 0.0) ?: 0.0) >= 350) 1 else 0
                val hb = if ((d("hb_g_l", 120.0) ?: 120.0) < 100 || b("esa_used")) 1 else 0
                val wbc = if ((d("wbc", 7.0) ?: 7.0) > 11) 1 else 0
                val bmi = if ((d("bmi", 25.0) ?: 25.0) >= 35) 1 else 0
                val tot = site + plt + hb + wbc + bmi
                val interp = when { tot >= 3 -> "Высокий риск ВТЭО (≥ 3)"; tot >= 1 -> "Промежуточный риск ВТЭО (1–2)"; else -> "Низкий риск ВТЭО (0)" }
                MedicalCalcOutput("$tot", "баллов", "Опухоль: +$site • Tr: +$plt • Hb/ЭПО: +$hb • WBC: +$wbc • ИМТ: +$bmi", interp, tot >= 2)
            }

            "four_ts_hit" -> {
                val tot = i("thrombocytopenia") + i("timing") + i("thrombosis") + i("other_causes")
                val interp = when { tot >= 6 -> "Высокая вероятность ГИТ II (6–8)"; tot >= 4 -> "Промежуточная вероятность ГИТ II (4–5)"; else -> "Низкая вероятность ГИТ II (0–3)" }
                MedicalCalcOutput("$tot", "баллов", "Сумма 4 критериев (0–8)", interp, tot >= 4)
            }

            "sofa_score" -> {
                val pao2 = d("pao2_mmhg")
                val fio2 = d("fio2_frac", 0.21) ?: 0.21
                val pf = if (pao2 != null && fio2 > 0) pao2 / fio2 else (d("pf_ratio", 450.0) ?: 450.0)
                val sup = b("resp_support")
                val r = when { pf < 100 && sup -> 4; pf < 200 && sup -> 3; pf < 300 -> 2; pf < 400 -> 1; else -> 0 }
                val plt = d("platelets", 200.0) ?: 200.0
                val c = when { plt < 20 -> 4; plt < 50 -> 3; plt < 100 -> 2; plt < 150 -> 1; else -> 0 }
                val bil = d("bilirubin_umol_l", 10.0) ?: 10.0
                val l = when { bil >= 204 -> 4; bil >= 102 -> 3; bil >= 33 -> 2; bil >= 20 -> 1; else -> 0 }
                val cv = i("cardio_grade")
                val gcs = d("gcs", 15.0) ?: 15.0
                val n = when { gcs < 6 -> 4; gcs <= 9 -> 3; gcs <= 12 -> 2; gcs <= 14 -> 1; else -> 0 }
                val cr = d("creatinine_umol_l", 80.0) ?: 80.0
                val uo = d("urine_output_ml_day", 1500.0) ?: 1500.0
                val renCr = when { cr >= 440 -> 4; cr >= 300 -> 3; cr >= 171 -> 2; cr >= 110 -> 1; else -> 0 }
                val renUo = when { uo < 200 -> 4; uo < 500 -> 3; else -> 0 }
                val k = max(renCr, renUo)
                val tot = r + c + l + cv + n + k
                val base = d("baseline_sofa", 0.0)?.toInt() ?: 0
                val delta = tot - base
                val rec = when {
                    delta >= 2 -> "Прирост ΔSOFA ≥ 2 подтверждает органную дисфункцию (критерий сепсиса Sepsis-3): посевы до АБ, лактат, старт АБ в 1-й час, инфузия 30 мл/кг кристаллоидов при гипотензии."
                    tot >= 2 -> "Есть исходная органная дисфункция — оценить динамику ΔSOFA относительно базового уровня."
                    else -> "Органной дисфункции по критериям Sepsis-3 не выявлено — продолжить наблюдение."
                }
                MedicalCalcOutput("$tot", "баллов (ΔSOFA = $delta)", "Дых:$r • Коаг:$c • Печ:$l • Гем:$cv • ЦНС:$n • Поч:$k\n$rec", if (delta >= 2) "Прирост ΔSOFA ≥ 2 — органная дисфункция / сепсис!" else "Органная дисфункция по Sepsis-3", delta >= 2)
            }

            "qsofa_score" -> {
                val tot = (if (b("rr_ge_22")) 1 else 0) + (if (b("altered_mental_status")) 1 else 0) + (if (b("sbp_le_100")) 1 else 0)
                MedicalCalcOutput("$tot", "баллов (из 3)", "ЧД≥22 • Сознание • САД≤100", if (tot >= 2) "Высокий риск сепсиса / неблагоприятного исхода (≥ 2)!" else "Низкий риск по qSOFA (< 2)", tot >= 2)
            }

            "news2_score" -> {
                val rr = req("rr") ?: return null
                val spo2 = req("spo2") ?: return null
                val sbp = req("sbp") ?: return null
                val hr = req("hr") ?: return null
                val t = req("temp_c") ?: return null
                val rrP = when { rr <= 8 || rr >= 25 -> 3; rr >= 21 -> 2; rr <= 11 -> 1; else -> 0 }
                val spP = if (s("spo2_scale", "scale_1") == "scale_1") {
                    when { spo2 <= 91 -> 3; spo2 <= 93 -> 2; spo2 <= 95 -> 1; else -> 0 }
                } else {
                    when { spo2 <= 83 || (b("on_oxygen") && spo2 >= 97) -> 3; spo2 <= 85 || (b("on_oxygen") && spo2 >= 95) -> 2; spo2 <= 87 || (b("on_oxygen") && spo2 >= 93) -> 1; else -> 0 }
                }
                val o2P = if (b("on_oxygen")) 2 else 0
                val sbpP = when { sbp <= 90 || sbp >= 220 -> 3; sbp <= 100 -> 2; sbp <= 110 -> 1; else -> 0 }
                val hrP = when { hr <= 40 || hr >= 131 -> 3; hr >= 111 -> 2; hr <= 50 || hr >= 91 -> 1; else -> 0 }
                val cP = if (s("consciousness", "A") == "A") 0 else 3
                val tP = when { t <= 35.0 -> 3; t >= 39.1 -> 2; t <= 36.0 || t >= 38.1 -> 1; else -> 0 }
                val tot = rrP + spP + o2P + sbpP + hrP + cP + tP
                val (risk, rec) = when {
                    tot >= 7 -> "ВЫСОКИЙ риск (≥ 7)" to "Экстренный вызов реаниматолога (ОРИТ), непрерывный мониторинг, газы крови/лактат, кислородотерапия."
                    tot >= 5 -> "СРЕДНИЙ риск (5–6)" to "Срочный осмотр врача в течение 1 часа, исключить сепсис/ТЭЛА/гипоксию, повторная оценка каждые 1 ч."
                    else -> "Низкий риск (0–4)" to "Плановый мониторинг каждые 4–6 ч (при 3 б. по одному параметру — срочная оценка врачом)."
                }
                MedicalCalcOutput("$tot", "баллов (NEWS2)", "ЧД:$rrP SpO₂:$spP O₂:$o2P САД:$sbpP ЧСС:$hrP ACVPU:$cP t°:$tP\n$rec", risk, tot >= 5)
            }

            "coma_scales_gcs_four" -> {
                val tab = s("tab_mode", "gcs_adult")
                if (tab == "four_adult") {
                    val tot = i("four_eye", 4) + i("four_motor", 4) + i("four_brainstem", 4) + i("four_resp", 4)
                    MedicalCalcOutput("$tot", "баллов (FOUR, 0–16)", "Глаза + Движения + Ствол + Дыхание", if (tot <= 8) "Тяжёлое угнетение сознания / кома" else "Умеренное/лёгкое угнетение или ясное", tot <= 8)
                } else {
                    val isChild = s("patient_age_group", if (tab == "gcs_pediatric") "child" else "adult") == "child"
                    val intub = !isChild && b("verbal_intubated")
                    val e = i("gcs_eye", 4); val m = i("gcs_motor", 6); val v = if (intub) 0 else i("gcs_verbal", 5)
                    val tot = e + v + m
                    val lbl = if (intub) "${tot}T" else "$tot"
                    val interp = when { tot <= 8 -> "Кома (тяжёлое поражение ЦНС)"; tot <= 12 -> "Оглушение / сопор (умеренное)"; tot < 15 -> "Лёгкое оглушение"; else -> "Ясное сознание" }
                    val ageTag = if (isChild) "ребёнок" else "взрослый"
                    val rec = when {
                        tot <= 8 -> "Рассмотреть интубацию трахеи для защиты дыхательных путей, КТ головы, вызов ОРИТ."
                        tot <= 12 -> "Частый неврологический контроль, КТ головы при травме/очаговой симптоматике."
                        else -> "Динамическое наблюдение."
                    }
                    MedicalCalcOutput(lbl, "баллов (ШКГ, $ageTag)", "E$e + V${if (intub) "T" else "$v"} + M$m\n$rec", interp, tot <= 8)
                }
            }

            "rass_sedation_scale" -> {
                val lvl = i("rass_level", 0)
                val desc = when (lvl) {
                    4 -> "Агрессивен, опасен для персонала"
                    3 -> "Крайне возбуждён, вырывает трубки/катетеры"
                    2 -> "Выраженная ажитация, частые нецеленаправленные движения"
                    1 -> "Беспокоен, тревожен, но движения неагрессивные"
                    0 -> "Бодрствует, спокоен"
                    -1 -> "Сонлив, пробуждается на голос >10 с"
                    -2 -> "Лёгкая седация, зрительный контакт <10 с"
                    -3 -> "Умеренная седация, движение/открывание глаз на голос"
                    -4 -> "Глубокая седация, реакция только на физическую стимуляцию"
                    else -> "Не пробуждается"
                }
                MedicalCalcOutput(if (lvl > 0) "+$lvl" else "$lvl", "RASS", "Целевая поверхностная седация: −1 … +1", desc, lvl >= 3 || lvl <= -4)
            }

            "aki_staging_post_93" -> {
                val base = req("scr_baseline") ?: return null
                val cur = req("scr_current") ?: return null
                if (base <= 0) return null
                val ratio = cur / base
                val diff = cur - base
                val stCr = when {
                    b("rrt_initiated") || ratio >= 3.0 || cur >= 353.6 -> 3
                    ratio >= 2.0 -> 2
                    ratio >= 1.5 || (b("rise_within_48h") && diff >= 26.5) -> 1
                    else -> 0
                }
                val uo = d("urine_ml_kg_h"); val hrs = d("urine_hours")
                val stUo = if (uo != null && hrs != null) when {
                    (uo < 0.3 && hrs >= 24) || (uo == 0.0 && hrs >= 12) -> 3
                    uo < 0.5 && hrs >= 12 -> 2
                    uo < 0.5 && hrs >= 6 -> 1
                    else -> 0
                } else 0
                val st = max(stCr, stUo)
                MedicalCalcOutput(if (st == 0) "Нет ОПП" else "Стадия $st", "KDIGO", "Кратность SCr: ×${fmt(ratio, 2)} • ΔSCr: ${fmt(diff, 1)} мкмоль/л", if (st >= 2) "Тяжёлое ОПП — пересмотреть нефротоксичные ЛС и дозы!" else if (st == 1) "Начальное ОПП — контроль диуреза и SCr" else "Критерии ОПП не достигнуты", st >= 2)
            }

            "corrected_sodium_hyperglycemia" -> {
                val na = req("na_measured") ?: return null
                val glu = req("glucose") ?: return null
                val dGlu = max(0.0, (glu - 5.55) / 5.55)
                val katz = na + 1.6 * dGlu
                val hillier = na + 2.4 * dGlu
                MedicalCalcOutput(fmt(katz, 1), "ммоль/л (Katz)", "Hillier (при >22,2 ммоль/л): ${fmt(hillier, 1)} ммоль/л", "Скорректированный Na⁺ при гипергликемии", katz > 145 || katz < 130)
            }

            "potassium_deficit_kcl" -> {
                val kAct = req("k_actual") ?: return null
                val kTgt = d("k_target", 4.0) ?: 4.0
                val w = req("weight_kg") ?: return null
                val def = max(0.0, kTgt - kAct) * 0.4 * w
                val maint = if (b("include_daily_maint")) 0.85 * w else 0.0
                val total = def + maint
                val ml75 = total
                val ml4 = total / 0.54
                val isCvc = s("access_type") == "cvc"
                val maxMmolH = if (isCvc) 20.0 else 10.0
                val minHours = if (total > 0) total / maxMmolH else 0.0
                val minDilVolL = if (!isCvc && total > 0) total / 40.0 else 0.0
                val rateInfo = if (isCvc) {
                    "Макс. скорость (ЦВК, ЭКГ-монитор): 20 ммоль/ч (${fmt(20.0, 0)} мл/ч KCl 7,5% или ${fmt(20.0 / 0.54, 1)} мл/ч KCl 4%)."
                } else {
                    "Макс. скорость (периферия): 10 ммоль/ч (${fmt(10.0, 0)} мл/ч KCl 7,5% или ${fmt(10.0 / 0.54, 1)} мл/ч KCl 4%; развести до ≤ 40 ммоль/л — минимум ${fmt(minDilVolL, 1)} л)."
                }
                val interp = when {
                    kAct < 2.5 -> "Тяжёлая гипокалиемия — риск ФЖ/ЖТ, немедленный ЭКГ-монитор!"
                    kAct < 3.0 || b("urgent_ecg_changes") -> "Умеренная/выраженная гипокалиемия — ЭКГ-контроль!"
                    kAct < 3.5 -> "Лёгкая гипокалиемия"
                    else -> "Нормокалиемия (расчёт поддерживающей дозы)"
                }
                MedicalCalcOutput(
                    primaryValue = fmt(total, 1),
                    unit = "ммоль K⁺",
                    details = "Ввести в/в: KCl 7,5% — ${fmt(ml75, 1)} мл ИЛИ KCl 4% — ${fmt(ml4, 1)} мл\n$rateInfo\nМинимальная длительность инфузии: ~${fmt(minHours, 1)} ч.",
                    interpretation = interp,
                    isWarning = kAct < 3.0 || b("urgent_ecg_changes")
                )
            }

            "asa_physical_status" -> {
                val c = s("asa_class", "1"); val e = if (b("is_emergency")) "E" else ""
                val lbl = when (c) {
                    "1" -> "Здоровый пациент"
                    "2" -> "Лёгкое системное заболевание"
                    "3" -> "Тяжёлое системное заболевание"
                    "4" -> "Тяжёлое заболевание с угрозой жизни"
                    "5" -> "Агональный пациент (операция для спасения)"
                    else -> "Смерть мозга (донор органов)"
                }
                MedicalCalcOutput("ASA $c$e", "класс", "Категория операции: ${s("surgery_grade", "medium")}", lbl, c.toInt() >= 3)
            }

            "rcri_cardiac_risk" -> {
                val tot = (if (b("high_risk_surgery")) 1 else 0) + (if (b("ihd")) 1 else 0) + (if (b("chf")) 1 else 0) +
                    (if (b("stroke_tia")) 1 else 0) + (if (b("renal_dysfunction")) 1 else 0) + (if (b("insulin_dm")) 1 else 0)
                val risk = when { tot == 0 -> "0,4%"; tot == 1 -> "0,9%"; tot == 2 -> "6,6%"; else -> "> 11%" }
                MedicalCalcOutput("$tot", "баллов (RCRI)", "Риск ИМ / СС-смерти: $risk", if (tot >= 2) "Повышенный периоперационный кардиальный риск" else "Низкий кардиальный риск", tot >= 2)
            }

            "stop_bang_osa" -> {
                val tot = (if (b("snoring")) 1 else 0) + (if (b("tired")) 1 else 0) + (if (b("observed")) 1 else 0) +
                    (if (b("pressure")) 1 else 0) + (if (b("bmi_gt_35")) 1 else 0) + (if (b("age_gt_50")) 1 else 0) +
                    (if (b("neck_gt_40")) 1 else 0) + (if (b("is_male")) 1 else 0)
                val risk = when { tot >= 5 -> "Высокий риск СОАС"; tot >= 3 -> "Средний риск СОАС"; else -> "Низкий риск СОАС" }
                MedicalCalcOutput("$tot", "баллов (0–8)", "Сумма STOP-BANG", risk, tot >= 5)
            }

            "difficult_airway_score" -> {
                val mal = i("mallampati", 1)
                val mTd = (when (mal) { 3 -> 1; 4 -> 2; else -> 0 }) +
                    (if (b("mouth_opening_lt_4")) 1 else 0) +
                    (if (s("neck_mobility_band") != "gt_90") 1 else 0) +
                    (if (b("clinical_anomaly")) 1 else 0) +
                    (if (b("jaw_protrusion_absent")) 1 else 0) +
                    (if (b("osa_or_snoring") || s("prior_difficult_intubation") != "none") 1 else 0) +
                    (if (s("tmd_band") == "lt_6_0") 1 else 0)
                val egri = (if (b("mouth_opening_lt_4")) 1 else 0) +
                    (when (s("tmd_band")) { "lt_6_0" -> 2; "cm_6_0_6_5" -> 1; else -> 0 }) +
                    (if (mal >= 3) 1 else 0) +
                    (when (s("neck_mobility_band")) { "lt_80" -> 2; "deg_80_90" -> 1; else -> 0 }) +
                    (if (b("jaw_protrusion_absent")) 1 else 0) +
                    (when (s("weight_band")) { "gt_110" -> 2; "kg_90_110" -> 1; else -> 0 }) +
                    (when (s("prior_difficult_intubation")) { "confirmed" -> 2; "suspected" -> 1; else -> 0 })
                MedicalCalcOutput("$mTd", "б. (Москва-TD)", "El-Ganzouri (EGRI): $egri б.", if (mTd >= 3 || egri >= 4) "ПРОГНОЗИРУЕМЫЕ ТРУДНЫЕ ДП — подготовить видеоларингоскоп/план B!" else "Низкий риск трудной интубации", mTd >= 3 || egri >= 4)
            }

            "ett_and_guedel_sizes" -> {
                when (s("patient_group", "child")) {
                    "adult_male" -> MedicalCalcOutput("7,5–8,5", "мм (ID ЭТТ)", "Глубина фиксации: 22–23 см", "Взрослый мужчина")
                    "adult_female" -> MedicalCalcOutput("7,0–7,5", "мм (ID ЭТТ)", "Глубина фиксации: 20–21 см", "Взрослая женщина")
                    "neonate_infant" -> MedicalCalcOutput("3,0–3,5", "мм (ID ЭТТ)", "Глубина: ~9–11 см", "Новорождённый / грудной")
                    else -> {
                        val age = d("age_years", 5.0) ?: 5.0
                        val unc = age / 4.0 + 4.0
                        val cuf = age / 4.0 + 3.5
                        MedicalCalcOutput(fmt(cuf, 1), "мм (с манжетой)", "Без манжеты: ${fmt(unc, 1)} мм • Глубина (рот): ${fmt(age / 2.0 + 12.0, 1)} см", "Ребёнок (${fmt(age, 0)} лет)")
                    }
                }
            }

            "mnoar_anesthesia_risk" -> {
                val stateScore = s("patient_status", s("patient_state", "0.5")).toDoubleOrNull() ?: 0.5
                val surgScore = s("surgery_volume", "1.0").toDoubleOrNull() ?: 1.0
                val anesthScore = s("anesthesia_type", "1.5").toDoubleOrNull() ?: 1.5
                val emergAdd = if (b("is_emergency")) 1.0 else 0.0
                val tot = stateScore + surgScore + anesthScore + emergAdd
                val (cls, advice) = when {
                    tot <= 1.5 -> "I степень (незначительный)" to "Стандартный периоперационный мониторинг."
                    tot <= 3.0 -> "II степень (умеренный)" to "Плановая подготовка, коррекция сопутствующих заболеваний."
                    tot <= 5.0 -> "III степень (значительный)" to "Расширенный мониторинг, оценка необходимости наблюдения в ОРИТ."
                    tot <= 8.0 -> "IV степень (высокий)" to "Инвазивный мониторинг, резерв компонентов крови, послеоперационное ведение в ОРИТ."
                    else -> "V степень (чрезвычайно высокий)" to "Операция по жизненным показаниям, полная реанимационная готовность и ОРИТ."
                }
                val modeTxt = if (b("is_emergency")) "Экстренное вмешательство (+1,0 б.)" else "Плановое вмешательство"
                MedicalCalcOutput(
                    primaryValue = fmt(tot, 1),
                    unit = "баллов (МНОАР)",
                    details = "$modeTxt\nСостояние: ${fmt(stateScore, 1)} • Операция: ${fmt(surgScore, 1)} • Анестезия: ${fmt(anesthScore, 1)}\nТактика: $advice",
                    interpretation = "Риск: $cls",
                    isWarning = tot >= 3.5
                )
            }

            "modified_aldrete_score" -> {
                val tot = i("activity", 2) + i("respiration", 2) + i("consciousness", 2) + i("circulation", 2) + i("spo2", 2)
                MedicalCalcOutput("$tot", "баллов (из 10)", "Порог перевода из палаты пробуждения: ≥ 9 баллов", if (tot >= 9) "Критерий перевода выполнен" else "Требуется продолжить наблюдение в ОРИТ/палате пробуждения", tot < 9)
            }

            "ponv_apfel_post57" -> {
                val apfel = (if (b("female")) 1 else 0) + (if (b("nonsmoker")) 1 else 0) + (if (b("history_ponv_motion")) 1 else 0) + (if (b("postop_opioids")) 1 else 0)
                val p57 = apfel + (if (b("high_risk_surgery")) 1 else 0) + (if (b("age_lt_60")) 1 else 0)
                val pct = listOf("10%", "21%", "39%", "61%", "79%")[apfel.coerceIn(0, 4)]
                MedicalCalcOutput("$apfel", "б. Apfel-4 (~$pct)", "Расширенная оценка (0–6 факторов): $p57", if (apfel >= 3) "Высокий риск ПОТР — комбинированная профилактика" else if (apfel == 2) "Умеренный риск ПОТР" else "Низкий риск ПОТР", apfel >= 3)
            }

            "nonverbal_pain_scale_post57" -> {
                val mid = if (b("is_intubated")) i("vent_tolerance") else i("vocalization")
                val tot = i("face") + i("body") + mid + i("muscle_tension")
                MedicalCalcOutput("$tot", "баллов (0–8)", "Лицо + Движения + ${if (b("is_intubated")) "ИВЛ" else "Звуки"} + Тонус", if (tot >= 3) "Боль требует анальгезии (≥ 3)" else "Боль минимальная / отсутствует", tot >= 3)
            }

            "preop_fasting_and_meds_post57" -> {
                val solid = d("solid_hours", 8.0) ?: 8.0
                val liq = d("clear_liquid_hours", 3.0) ?: 3.0
                val fastOk = solid >= 6.0 && liq >= 2.0
                val med = s("med_class", "none")
                val medNote = when (med) {
                    "warfarin" -> "Варфарин: отмена за 2–5 сут по МНО (мост НМГ при высоком риске ВТЭО/ФП/мех. клапане)"
                    "rivaroxaban" -> "Ривароксабан: −2–3 сут (зависит от риска кровотечения и СКФ)"
                    "dabigatran" -> "Дабигатран: −2–4 сут (при СКФ <50 — до 4 сут)"
                    "clopidogrel_ticagrelor" -> "Клопидогрел/тикагрелор: обычно −5 сут (согласовать с кардиологом)"
                    "acei_arb" -> "иАПФ/БРА: обычно пропустить утром в день операции"
                    "beta_blocker" -> "β-блокатор: продолжить!"
                    "asa" -> "АСК: продолжить при высоком СС-риске (кроме нейрохирургии)"
                    else -> "Оценить совместимость терапии в день операции"
                }
                MedicalCalcOutput(if (b("is_emergency")) "Экстренно" else if (fastOk) "Голод соблюдён" else "Риск аспирации!", "контроль", "Твёрдая пища: ${fmt(solid, 1)} ч (≥6) • Прозр. жидкость: ${fmt(liq, 1)} ч (≥2)\n$medNote", if (!fastOk && !b("is_emergency")) "Недостаточное время голодания!" else "Готовность по режиму голодания", !fastOk && !b("is_emergency"))
            }

            "grace_acs_score" -> {
                val age = req("age_years") ?: return null
                val hr = req("hr") ?: return null
                val sbp = req("sbp") ?: return null
                val cr = req("creatinine_mg_dl") ?: return null
                val aP = when { age < 30 -> 0; age < 40 -> 8; age < 50 -> 25; age < 60 -> 41; age < 70 -> 58; age < 80 -> 75; age < 90 -> 91; else -> 100 }
                val hP = when { hr < 50 -> 0; hr < 70 -> 3; hr < 90 -> 9; hr < 110 -> 15; hr < 150 -> 24; hr < 200 -> 38; else -> 46 }
                val sP = when { sbp < 80 -> 58; sbp < 100 -> 53; sbp < 120 -> 43; sbp < 140 -> 34; sbp < 160 -> 24; sbp < 200 -> 10; else -> 0 }
                val cP = when { cr < 0.4 -> 1; cr < 0.8 -> 4; cr < 1.2 -> 7; cr < 1.6 -> 10; cr < 2.0 -> 13; cr < 4.0 -> 21; else -> 28 }
                val kP = when (i("killip", 1)) { 2 -> 20; 3 -> 39; 4 -> 59; else -> 0 }
                val tot = aP + hP + sP + cP + kP + (if (b("cardiac_arrest")) 39 else 0) + (if (b("st_deviation")) 28 else 0) + (if (b("elevated_markers")) 14 else 0)
                val risk = when { tot > 140 -> "Высокий риск (> 140) — ранняя инвазивная стратегия < 24 ч"; tot >= 109 -> "Промежуточный риск (109–140)"; else -> "Низкий риск (≤ 108)" }
                MedicalCalcOutput("$tot", "баллов (GRACE)", "Госпитальная модель (Granger 2003)", risk, tot > 140)
            }

            "timi_ua_nstemi" -> {
                val tot = (if (b("age_ge_65")) 1 else 0) + (if (b("cad_rf_ge_3")) 1 else 0) + (if (b("known_cad_50")) 1 else 0) +
                    (if (b("aspirin_7d")) 1 else 0) + (if (b("severe_angina_24h")) 1 else 0) + (if (b("st_deviation")) 1 else 0) + (if (b("elevated_markers")) 1 else 0)
                val pct = listOf("4,7%", "4,7%", "8,3%", "13,2%", "19,9%", "26,2%", "40,9%", "40,9%")[tot.coerceIn(0, 7)]
                MedicalCalcOutput("$tot", "баллов (0–7)", "14-дневный риск событий: ~$pct", if (tot >= 3) "Промежуточный/высокий риск — инвазивная тактика" else "Низкий риск", tot >= 3)
            }

            "nihss_universal" -> {
                val ageGroup = s("nihss_age_group", s("tab_mode", "adults"))
                val pedInfant = ageGroup == "ped_4m_2y"
                val keys = listOf("i1a", "i1b", "i1c", "i2", "i3", "i4", "i5l", "i5r", "i6l", "i6r", "i7", "i8", "i9", "i10", "i11")
                val tot = keys.sumOf { k -> if (pedInfant && (k == "i1b" || k == "i1c")) 0 else s(k, "0").toIntOrNull() ?: 0 }
                val sev = when { tot == 0 -> "Нет симптомов"; tot <= 4 -> "Лёгкий инсульт"; tot <= 15 -> "Умеренный инсульт"; tot <= 20 -> "Среднетяжёлый инсульт"; else -> "Тяжёлый инсульт" }
                val groupTxt = when (ageGroup) {
                    "ped_4m_2y" -> "4 мес–2 года (0–38)"
                    "ped_2_18" -> "2–18 лет (0–42)"
                    else -> "Взрослые (0–42)"
                }
                val tactic = when {
                    tot >= 16 -> "Высокий риск окклюзии крупной артерии — экстренная КТ/КТ-АГ, оценка ТЛТ/тромбэкстракции, контроль АД и дыхательных путей."
                    tot >= 4 -> "При окне < 4,5 ч оценить показания к тромболизису (АД < 185/110 мм рт. ст.); КТ мозга и глюкоза."
                    else -> "Исключить ВМК на КТ, решить вопрос об антитромботической терапии и вторичной профилактике."
                }
                MedicalCalcOutput("$tot", "баллов (NIHSS)", "Шкала: $groupTxt\n$tactic", sev, tot >= 16)
            }

            "mrs_rankin_scale" -> {
                val g = i("mrs_grade", 0)
                val txt = listOf("Нет симптомов", "Без значимых ограничений", "Лёгкое ограничение", "Умеренное (ходит без помощи)", "Выраженное (не ходит сам)", "Тяжёлое (прикован к постели)", "Смерть")[g.coerceIn(0, 6)]
                MedicalCalcOutput("$g", "mRS (0–6)", if (s("context") == "pre_stroke") "Оценка до инсульта" else "Функциональный исход", txt, g >= 4)
            }

            "aspects_pc_aspects" -> {
                val score = if (s("mode", "anterior") == "anterior") {
                    10 - listOf("a_c","a_l","a_ic","a_i","a_m1","a_m2","a_m3","a_m4","a_m5","a_m6").count { b(it) }
                } else {
                    10 - listOf("p_t_l","p_t_r","p_ol_l","p_ol_r","p_c_l","p_c_r").count { b(it) } -
                        (if (b("p_midbrain")) 2 else 0) - (if (b("p_pons")) 2 else 0)
                }
                MedicalCalcOutput("${score.coerceAtLeast(0)}", "баллов (из 10)", if (s("mode") == "posterior") "pc-ASPECTS (задний бассейн)" else "ASPECTS (бассейн СМА)", if (score >= 6) "Благоприятный объём ишемии для реперфузии (≥ 6)" else "Большое ядро ишемии (< 6)", score < 6)
            }

            "abcd2_tia_score" -> {
                val tot = (if (b("age_gt_60")) 1 else 0) + (if (b("bp_high")) 1 else 0) + i("clinical") + i("duration") + (if (b("diabetes")) 1 else 0)
                val risk = when { tot >= 6 -> "Высокий (8,1% / 11,7% / 17,8%)"; tot >= 4 -> "Средний (4,1% / 5,9% / 9,8%)"; else -> "Низкий (1,0% / 1,2% / 3,1%)" }
                MedicalCalcOutput("$tot", "баллов (0–7)", "Риск ИИ 2 дн / 7 дн / 90 дн", risk, tot >= 4)
            }

            "has_bled_score" -> {
                val tot = listOf("h_htn","a_renal","a_liver","s_stroke","b_bleed","l_inr","e_age","d_drugs","d_alcohol").count { b(it) }
                val rec = if (tot >= 3) "Высокий балл HAS-BLED НЕ отменяет ОАК сам по себе! Корректируйте модифицируемые факторы (АД < 160, отмена НПВС, контроль МНО/алкоголя) и наблюдайте пациента чаще."
                else "Низкий/умеренный риск кровотечений — стандартный контроль при терапии антикоагулянтами."
                MedicalCalcOutput("$tot", "баллов (0–9)", rec, if (tot >= 3) "Высокий риск кровотечений (≥ 3)" else "Низкий/умеренный риск кровотечений (0–2)", tot >= 3)
            }

            "ich_score" -> {
                val gcs = req("gcs") ?: return null
                val vol = if (s("vol_mode") == "abc2") {
                    ((req("a_cm") ?: return null) * (req("b_cm") ?: return null) * (req("c_slices_eff") ?: return null) * (d("slice_thick_cm", 0.5) ?: 0.5)) / 2.0
                } else (d("ich_volume_ml", 15.0) ?: 15.0)
                val gPts = when { gcs <= 4 -> 2; gcs <= 12 -> 1; else -> 0 }
                val tot = gPts + (if (vol >= 30) 1 else 0) + (if (b("ivh")) 1 else 0) + (if (b("infratentorial")) 1 else 0) + (if (b("age_ge_80")) 1 else 0)
                val mort = listOf("0%", "13%", "26%", "72%", "97%", "100%", "100%")[tot.coerceIn(0, 6)]
                MedicalCalcOutput("$tot", "баллов (ICH)", "Объём гематомы: ${fmt(vol, 1)} см³ • 30-дневная летальность: ~$mort", "Шкала прогноза ВМК", tot >= 3)
            }

            "ais_thrombolysis_and_antithrombotic" -> {
                val w = req("weight_kg") ?: return null
                val isTen = s("drug") == "tenecteplase"
                val dose = if (isTen) min(25.0, 0.25 * w) else min(90.0, 0.9 * w)
                val tlt = if (isTen) "Тенектеплаза: ${fmt(dose, 1)} мг болюсно за 5–10 с" else "Алтеплаза: болюс ${fmt(dose * 0.1, 1)} мг + инфузия ${fmt(dose * 0.9, 1)} мг за 60 мин"
                val sz = s("infarct_size_cm", "lt_2"); val nh = d("nihss", 6.0) ?: 6.0
                val dayOak = when (sz) {
                    "lt_2" -> "2-е сутки"
                    "cm_2_5" -> if (nh < 8) "2-е сутки" else if (nh <= 15) "3-и сутки" else "6-е сутки"
                    "cm_5_7" -> if (nh < 8) "4-е сутки" else if (nh <= 15) "6-е сутки" else "8-е сутки"
                    else -> "12-е сутки (после КТ-контроля)"
                }
                MedicalCalcOutput(fmt(dose, 1), "мг", "$tlt\nСтарт ОАК при ФП: $dayOak", "Реперфузия и вторичная профилактика ИИ")
            }

            "ica_stenosis_nascet_ecst" -> {
                val a = req("a_residual_mm") ?: return null
                val b = d("b_distal_mm"); val c = d("c_bulb_mm")
                if (b == null && c == null) return null
                val nascet = if (b != null && b > 0) ((b - a) / b) * 100.0 else null
                val ecst = if (c != null && c > 0) ((c - a) / c) * 100.0 else null
                val prim = nascet ?: ecst ?: 0.0
                MedicalCalcOutput(fmt(prim, 1), if (nascet != null) "% (NASCET)" else "% (ECST)", "NASCET: ${nascet?.let { fmt(it, 1) + "%" } ?: "—"} • ECST: ${ecst?.let { fmt(it, 1) + "%" } ?: "—"}", if (prim >= 70) "Значимый стеноз (≥ 70%) — оценка показаний к КЭЭ/стентированию" else if (prim >= 50) "Умеренный стеноз (50–69%)" else "Стеноз < 50%", prim >= 70)
            }

            "pediatric_stroke_anticoag_post127" -> {
                val w = req("weight_kg") ?: return null
                val m = d("age_months", 60.0) ?: 60.0
                val mode = s("drug_mode", "enoxaparin")
                val (valStr, unit, note) = when (mode) {
                    "enoxaparin" -> {
                        val dose = if (m < 2) 150.0 * w else 100.0 * w
                        Triple(fmtInt(dose), "МЕ п/к q12h", "Контроль анти-Xa через 4–6 ч (цель 0,5–1,0 МЕ/мл)")
                    }
                    "dalteparin" -> Triple(fmtInt(129.0 * w), "МЕ п/к q24h", "Далтепарин 129±43 МЕ/кг/сут")
                    "nadroparin" -> Triple(fmtInt(86.0 * w), "МЕ п/к q12h", "Надропарин 86 МЕ/кг q12h")
                    "ufh" -> Triple("${fmtInt(75.0 * w)} ЕД", "болюс + ${fmtInt((if (m < 12) 28.0 else 20.0) * w)} ЕД/ч", "Контроль АЧТВ через 4–6 ч")
                    "warfarin" -> Triple(fmt(min(10.0, (if (b("liver_dysf")) 0.1 else 0.2) * w), 1), "мг/сут (старт)", "Целевое МНО 2,0–3,0")
                    "asa" -> Triple(fmt(min(100.0, 3.0 * w), 0), "мг/сут", "АСК 1–5 мг/кг/сут")
                    else -> Triple("По весу", "Ривароксабан", "См. инструкцию к препарату")
                }
                MedicalCalcOutput(valStr, unit, note, "Детская АКТ при инсульте")
            }

            "anc_absolute_neutrophils" -> {
                val wbc = req("wbc") ?: return null
                val seg = req("segs_pct") ?: return null
                val band = d("bands_pct", 0.0) ?: 0.0
                val anc = wbc * (seg + band) / 100.0
                val lines = mutableListOf<String>()
                var blockChemo = false
                lines.add("АЧН: ${fmt(anc, 2)}×10⁹/л (${fmtInt(anc * 1000.0)} кл/мкл) — " + when {
                    anc >= 1.5 -> "норма для ХМТ (≥ 1,5)"
                    anc >= 1.0 -> "снижено (перенос курса)"
                    anc >= 0.5 -> "нейтропения 3 ст. (курс противопоказан)"
                    else -> "тяжёлая нейтропения / агранулоцитоз!"
                })
                if (anc < 1.5) blockChemo = true

                val checkChemo = b("show_chemo_clearance")
                if (checkChemo) {
                    val plt = d("platelets")
                    if (plt != null) {
                        val pTxt = when {
                            plt >= 100 -> "норма (≥ 100)"
                            plt >= 75 -> "погранично (75–99; допустимо лишь в ряде схем)"
                            else -> { blockChemo = true; "снижены (< 75 — перенос курса!)" }
                        }
                        lines.add("Тромбоциты: ${fmt(plt, 0)}×10⁹/л — $pTxt")
                    }
                    val hb = d("hb_g_l")
                    if (hb != null) {
                        val hTxt = when {
                            hb >= 90 -> "норма (≥ 90 г/л)"
                            hb >= 80 -> "снижен (80–89 — осторожно, контроль)"
                            else -> { blockChemo = true; "анемия < 80 г/л — вопрос о гемотрансфузии / ЭПО" }
                        }
                        lines.add("Гемоглобин: ${fmt(hb, 0)} г/л — $hTxt")
                    }
                    val cr = d("creatinine_umol"); val wt = d("weight_kg"); val age = d("age_years")
                    if (cr != null && wt != null && age != null && cr > 0) {
                        val isF = s("sex", "male") == "female"
                        val crcl = ((140.0 - age) * wt * (if (isF) 1.04 else 1.23)) / cr
                        lines.add("КК (Кокрофт–Голт): ${fmt(crcl, 0)} мл/мин" + if (crcl < 50) " — коррекция нефротоксичных препаратов (цисплатин/карбоплатин)!" else " — норма")
                    }
                    val bil = d("bilirubin_umol"); val alt = d("alt_ul"); val ast = d("ast_ul")
                    if (bil != null || alt != null || ast != null) {
                        val parts = listOfNotNull(
                            bil?.let { "билирубин ${fmt(it, 1)}" },
                            alt?.let { "АЛТ ${fmt(it, 0)}" },
                            ast?.let { "АСТ ${fmt(it, 0)}" }
                        ).joinToString(", ")
                        val hepWarn = (bil != null && bil > 21) || (alt != null && alt > 80) || (ast != null && ast > 80)
                        lines.add("Печень: $parts" + if (hepWarn) " — проверить коррекцию для таксанов/антрациклинов/иринотекана!" else " — в норме")
                    }
                }
                if (anc < 1.5) {
                    lines.add("Тактика: перенос ХМТ, повторный ОАК через 3–7 дн, консультация онколога/гематолога; рассмотреть Г-КСФ (филграстим 5 мкг/кг/сут п/к).")
                }
                if (anc < 0.5) {
                    lines.add("Внимание: при t° ≥ 38 °C — фебрильная нейтропения! Немедленные посевы крови и антибиотики широкого спектра (цефепим / пиперациллин-тазобактам / меропенем).")
                }
                val interp = when {
                    anc < 0.5 -> "Тяжёлая нейтропения (< 0,5) — допуск к ХМТ ЗАПРЕЩЁН!"
                    blockChemo -> "Требуется перенос курса или коррекция доз ХМТ"
                    else -> "Допуск к большинству схем ХМТ возможен"
                }
                MedicalCalcOutput(fmt(anc, 2), "×10⁹/л (АЧН)", lines.joinToString("\n"), interp, blockChemo)
            }

            "ecog_karnofsky_status", "karnofsky_kps", "ecog_performance_status" -> {
                val mode = when (calcId) {
                    "karnofsky_kps" -> "kps"
                    "ecog_performance_status" -> "ecog"
                    else -> s("scale_mode", "ecog")
                }
                if (mode == "kps") {
                    val kps = i("kps_score", 80).coerceIn(0, 100)
                    val ecog = when { kps >= 90 -> 0; kps >= 70 -> 1; kps >= 50 -> 2; kps >= 30 -> 3; kps >= 10 -> 4; else -> 5 }
                    val rec = when {
                        kps >= 70 -> "Хороший функциональный статус — допуск к стандартной системной ХМТ, хирургии и лучевой терапии."
                        kps >= 50 -> "Умеренное ограничение — рассмотреть щадящие режимы ХМТ / редукцию доз и усиленную поддержку."
                        else -> "Тяжёлое ограничение активности — приоритет симптоматической и паллиативной терапии."
                    }
                    MedicalCalcOutput(
                        primaryValue = "$kps%",
                        unit = "ECOG $ecog",
                        details = "Соответствие: Карновский $kps% ↔ ECOG $ecog\nТактика: $rec",
                        interpretation = "Функциональный статус (Карновский $kps% / ECOG $ecog)",
                        isWarning = kps < 50
                    )
                } else {
                    val ecog = i("ecog_grade", i("ecog_score", 1)).coerceIn(0, 5)
                    val kpsTxt = when (ecog) { 0 -> "90–100%"; 1 -> "70–80%"; 2 -> "50–60%"; 3 -> "30–40%"; 4 -> "10–20%"; else -> "0%" }
                    val rec = when {
                        ecog <= 1 -> "Хороший функциональный статус — допуск к стандартным режимам ХМТ, хирургии и лучевой терапии."
                        ecog == 2 -> "Умеренное снижение активности — возможны редукция доз, монотерапия и поддерживающая терапия."
                        else -> "Низкая переносимость системного лечения — приоритет паллиативной помощи (если опухоль не высокочувствительна)."
                    }
                    MedicalCalcOutput(
                        primaryValue = "ECOG $ecog",
                        unit = "Карновский $kpsTxt",
                        details = "Соответствие: ECOG $ecog ↔ индекс Карновского $kpsTxt\nТактика: $rec",
                        interpretation = "Функциональный статус (ECOG $ecog / KPS $kpsTxt)",
                        isWarning = ecog >= 3
                    )
                }
            }

            "mascc_febrile_neutropenia" -> {
                val tot = i("burden", 5) + (if (b("no_hypotension")) 5 else 0) + (if (b("no_copd")) 4 else 0) +
                    (if (b("solid_or_no_fungal")) 4 else 0) + (if (b("no_dehydration")) 3 else 0) +
                    (if (b("outpatient_onset")) 3 else 0) + (if (b("age_lt_60")) 2 else 0)
                MedicalCalcOutput("$tot", "баллов (0–26)", "Порог низкого риска: ≥ 21 балла", if (tot >= 21) "Низкий риск осложнений ФН" else "Высокий риск осложнений ФН — стационарная в/в АБТ", tot < 21)
            }

            "anticoagulant_reversal_antidotes" -> {
                val w = min(100.0, d("weight_kg", 75.0) ?: 75.0)
                when (s("anticoag", "warfarin")) {
                    "warfarin" -> {
                        val inr = d("inr", 3.5) ?: 3.5
                        val dosePerKg = when { inr > 6 -> 50; inr >= 4 -> 35; else -> 25 }
                        val tot = min(dosePerKg * 100.0, dosePerKg * w)
                        MedicalCalcOutput(
                            primaryValue = "${fmtInt(tot)} ЕД",
                            unit = "4-фКПК",
                            details = "Препарат: 4-факторный концентрат протромбинового комплекса (4-фКПК)\nДозировка: ${fmtInt(tot)} ЕД ($dosePerKg ЕД/кг, макс. ${dosePerKg * 100} ЕД)\nСпособ введения: в/в медленно (скорость по инструкции, обычно 3–5 мл/мин)\nДополнительно: Витамин K₁ (фитоменадион) 10 мг в/в медленно за 30 мин. При отсутствии 4-фКПК — СЗП 15–20 мл/кг (${fmtInt(15 * w)}–${fmtInt(20 * w)} мл).",
                            interpretation = "Экстренная реверсия варфарина (МНО ${fmt(inr, 1)})",
                            isWarning = true
                        )
                    }
                    "ufh" -> {
                        val ufh = d("ufh_dose_iu", 5000.0) ?: 5000.0
                        val h = d("hours_since_dose", 1.0) ?: 1.0
                        val mult = when { h < 0.5 -> 1.0; h <= 2.0 -> 0.5; else -> 0.25 }
                        val mg = min(50.0, (ufh / 100.0) * mult)
                        MedicalCalcOutput(
                            primaryValue = "${fmt(mg, 1)} мг",
                            unit = "Протамина сульфат",
                            details = "Препарат: Протамина сульфат\nДозировка: ${fmt(mg, 1)} мг (макс. 50 мг на введение)\nСпособ введения: в/в очень медленно (не быстрее 50 мг за 10 мин — риск гипотонии и анафилаксии)\nДополнительно: контроль АЧТВ через 15–30 мин после введения.",
                            interpretation = "Экстренная реверсия НФГ",
                            isWarning = true
                        )
                    }
                    "enoxaparin" -> {
                        val mgE = d("lmwh_dose_mg", 80.0) ?: 80.0
                        val h = d("hours_since_dose", 1.0) ?: 1.0
                        val prot = if (h <= 8) mgE else mgE * 0.5
                        MedicalCalcOutput(
                            primaryValue = "${fmt(prot, 0)} мг",
                            unit = "Протамина сульфат",
                            details = "Препарат: Протамина сульфат\nДозировка: ${fmt(prot, 0)} мг (${if (h <= 8) "1 мг на 1 мг эноксапарина" else "0,5 мг на 1 мг — прошло > 8 ч"})\nСпособ введения: в/в медленно за 10–15 мин\nДополнительно: нейтрализует лишь ~60% анти-Ха активности; при продолжающемся кровотечении — гемостатическая терапия.",
                            interpretation = "Частичная реверсия эноксапарина",
                            isWarning = true
                        )
                    }
                    "dabigatran" -> MedicalCalcOutput(
                        primaryValue = "5 г",
                        unit = "Идаруцизумаб",
                        details = "Препарат: Идаруцизумаб (специфический антидот)\nДозировка: 5 г (2 флакона по 2,5 г)\nСпособ введения: в/в два последовательных болюса/короткие инфузии по 2,5 г (≤ 5–10 мин каждый)\nДополнительно: при отсутствии — активированный уголь (если приём < 2 ч), гемодиализ, транексамовая кислота 1 г в/в.",
                        interpretation = "Экстренная реверсия дабигатрана",
                        isWarning = true
                    )
                    else -> MedicalCalcOutput(
                        primaryValue = "${fmtInt(25 * w)}–${fmtInt(50 * w)} ЕД",
                        unit = "4-фКПК",
                        details = "Препарат: 4-факторный концентрат протромбинового комплекса (4-фКПК)\nДозировка: 25–50 ЕД/кг (${fmtInt(25 * w)}–${fmtInt(50 * w)} ЕД)\nСпособ введения: в/в медленно по инструкции\nДополнительно: транексамовая кислота 1 г в/в; при приёме < 2 ч — активированный уголь 50 г внутрь.",
                        interpretation = "Реверсия ингибиторов фактора Xa (ривароксабан / апиксабан)",
                        isWarning = true
                    )
                }
            }

            "caprini_vte_score" -> {
                val p1Keys = listOf("c1_age41","c1_minor","c1_prev_major","c1_varicose","c1_ibd","c1_swollen","c1_bmi","c1_mi","c1_chf","c1_sepsis","c1_pneumonia","c1_copd","c1_bed","c1_ocp","c1_preg","c1_obstetric","c1_other")
                val p2Keys = listOf("c2_age61","c2_arthroscopy","c2_major","c2_laparoscopy","c2_cancer","c2_bed72","c2_cast","c2_cvc")
                val p3Keys = listOf("c3_age75","c3_vte","c3_family_vte","c3_leiden","c3_prothrombin","c3_lupus","c3_acl","c3_homocysteine","c3_hit","c3_thromb")
                val p5Keys = listOf("c5_stroke","c5_arthro","c5_hip_fx","c5_trauma")
                val p1 = p1Keys.count { b(it) }
                val p2 = p2Keys.count { b(it) } * 2
                val p3 = p3Keys.count { b(it) } * 3
                val p5 = p5Keys.count { b(it) } * 5
                val tot = p1 + p2 + p3 + p5
                val (risk, tactic) = when {
                    tot == 0 -> "Очень низкий риск ВТЭО (< 0,5%)" to "Ранняя и частая активизация. Фармакопрофилактика не требуется."
                    tot <= 2 -> "Низкий риск ВТЭО (~1,5%)" to "Механическая профилактика (компрессионный трикотаж / ППК) и ранняя активизация."
                    tot <= 4 -> "Умеренный риск ВТЭО (~3%)" to "Профилактические дозы НМГ/НФГ + механическая профилактика (обычно 7–10 сут)."
                    else -> "Высокий риск ВТЭО (~6%+)" to "Продлённая фармакопрофилактика НМГ (до 28–35 сут при онкологии/эндопротезировании) + компрессия."
                }
                MedicalCalcOutput("$tot", "баллов (Caprini)", "Вклад: +1:$p1 • +2:$p2 • +3:$p3 • +5:$p5\n$tactic", risk, tot >= 5)
            }

            "wells_dvt_and_pe" -> {
                val isPe = s("wells_mode", s("tab_mode", "dvt")) == "pe" || s("tab_mode") == "wells_pe"
                if (isPe) {
                    val tot = (if (b("pe_dvt_signs")) 3.0 else 0.0) + (if (b("pe_most_likely")) 3.0 else 0.0) +
                        (if (b("pe_hr_gt_100")) 1.5 else 0.0) + (if (b("immobilization_or_surgery")) 1.5 else 0.0) +
                        (if (b("prior_vte")) 1.5 else 0.0) + (if (b("pe_hemoptysis")) 1.0 else 0.0) + (if (b("active_cancer")) 1.0 else 0.0)
                    val (interp, rec) = when {
                        tot > 6 -> "Высокая вероятность ТЭЛА (> 6)" to "Сразу КТ-ангиография лёгочных артерий (КТ-АГ) и антикоагуляция при отсутствии противопоказаний."
                        tot > 4 -> "ТЭЛА вероятна (> 4,0 б.)" to "Показана КТ-ангиография лёгочных артерий (D-димер не исключает ТЭЛА)."
                        else -> "ТЭЛА маловероятна (≤ 4,0 б.)" to "Определить D-димер: при отрицательном — ТЭЛА исключена; при положительном — КТ-АГ."
                    }
                    MedicalCalcOutput(fmt(tot, 1), "баллов (Wells ТЭЛА)", rec, interp, tot > 4.0)
                } else {
                    val tot = (if (b("active_cancer")) 1 else 0) + (if (b("dvt_paralysis_cast")) 1 else 0) +
                        (if (b("immobilization_or_surgery")) 1 else 0) + (if (b("dvt_tenderness")) 1 else 0) +
                        (if (b("dvt_entire_leg_swollen")) 1 else 0) + (if (b("dvt_calf_diff_3cm")) 1 else 0) +
                        (if (b("dvt_pitting_edema")) 1 else 0) + (if (b("dvt_collateral_veins")) 1 else 0) +
                        (if (b("prior_vte")) 1 else 0) - (if (b("dvt_alt_diagnosis")) 2 else 0)
                    val (interp, rec) = when {
                        tot >= 3 -> "Высокая вероятность ТГВ (≥ 3)" to "Сразу компрессионное УЗДГ вен нижних конечностей (при отрицательном — повтор через 5–7 дней)."
                        tot >= 2 -> "ТГВ вероятен (≥ 2 б.)" to "Выполнить УЗДГ вен нижних конечностей."
                        else -> "ТГВ маловероятен (≤ 1 б.)" to "Определить D-димер: при отрицательном — ТГВ исключён; при положительном — УЗДГ."
                    }
                    MedicalCalcOutput("$tot", "баллов (Wells ТГВ)", rec, interp, tot >= 2)
                }
            }

            "child_pugh_score" -> {
                val bil = d("bilirubin_umol_l", 25.0) ?: 25.0
                val alb = d("albumin_g_l", 36.0) ?: 36.0
                val inr = d("inr", 1.2) ?: 1.2
                val bP = when { bil > 50 -> 3; bil >= 34 -> 2; else -> 1 }
                val aP = when { alb < 28 -> 3; alb <= 35 -> 2; else -> 1 }
                val iP = when { inr > 2.3 -> 3; inr >= 1.7 -> 2; else -> 1 }
                val tot = bP + aP + iP + i("ascites", 1) + i("encephalopathy", 1)
                val cls = when { tot <= 6 -> "A (5–6, компенсированный)"; tot <= 9 -> "B (7–9, субкомпенсированный)"; else -> "C (10–15, декомпенсированный)" }
                MedicalCalcOutput("$tot", "баллов (класс $cls)", "Бил:$bP Альб:$aP МНО:$iP Асц:${i("ascites",1)} Энц:${i("encephalopathy",1)}", "Тяжесть цирроза печени", tot >= 7)
            }

            "meld_na_score" -> {
                val crRaw = d("creatinine_mg_dl", 1.0) ?: 1.0
                val cr = if (b("dialysis_twice_week") || crRaw > 4.0) 4.0 else max(1.0, crRaw)
                val bil = max(1.0, d("bilirubin_mg_dl", 1.5) ?: 1.5)
                val inr = max(1.0, d("inr", 1.2) ?: 1.2)
                val na = (d("na_mmol_l", 135.0) ?: 135.0).coerceIn(125.0, 137.0)
                val meld = (3.78 * ln(bil) + 11.2 * ln(inr) + 9.57 * ln(cr) + 6.43).roundToInt().coerceIn(6, 40)
                val meldNa = if (meld > 11) (meld + 1.32 * (137.0 - na) - 0.033 * meld * (137.0 - na)).roundToInt().coerceIn(6, 40) else meld
                MedicalCalcOutput("$meldNa", "MELD-Na", "MELD (классический): $meld • Na: ${fmtInt(na)} ммоль/л", "Оценка 90-дневной летальности / приоритет трансплантации", meldNa >= 20)
            }

            "blood_volume_and_abl" -> {
                val w = req("weight_kg") ?: return null
                val k = when (s("patient_group", "male")) {
                    "female", "adult_female" -> 65.0
                    "child", "child_1_12" -> 75.0
                    "neonate", "infant_lt_1" -> 85.0
                    "preterm" -> 90.0
                    else -> 70.0
                }
                val bv = w * k
                val ht0 = d("ht_initial", 42.0) ?: 42.0
                val htMin = d("ht_min", d("ht_target", 24.0) ?: 24.0) ?: 24.0
                val avgHt = (ht0 + htMin) / 2.0
                val abl = if (avgHt > 0 && ht0 > htMin) bv * (ht0 - htMin) / avgHt else 0.0
                val pct15 = bv * 0.15
                val pct30 = bv * 0.30
                MedicalCalcOutput(
                    primaryValue = fmtInt(abl),
                    unit = "мл (ABL)",
                    details = "Расчётный ОЦК: ${fmtInt(bv)} мл (${fmtInt(k)} мл/кг)\nПороги кровопотери: 15% = ${fmtInt(pct15)} мл • 30% = ${fmtInt(pct30)} мл\nТактика: до ${fmtInt(abl)} мл восполняйте кристаллоидами (3:1) / коллоидами (1:1); при превышении ABL или нестабильной гемодинамике — вопрос о трансфузии эритроцитов (при ИБС целевой Ht ≥ 27–30%).",
                    interpretation = "Максимально допустимая кровопотеря (Ht ${fmt(ht0, 0)}% → ${fmt(htMin, 0)}%)",
                    isWarning = ht0 <= htMin || abl < 500.0
                )
            }

            "anesthesia_induction_doses" -> {
                val w = req("weight_kg") ?: return null
                val h = d("height_cm", 172.0) ?: 172.0
                val isFemale = s("sex", "male") == "female"
                val ibw = max(30.0, (if (isFemale) 45.5 else 50.0) + 0.91 * (h - 152.4))
                val bmi = w / ((h / 100.0) * (h / 100.0))
                val effW = if (bmi >= 30.0) ibw + 0.4 * (w - ibw) else w
                val mode = s("induction_mode", "standard")
                val propLow: Double
                val propHigh: Double
                val rocDose: Double
                val rocLabel: String
                val modeNote: String
                when (mode) {
                    "elderly_frail" -> {
                        propLow = 1.0; propHigh = 1.5; rocDose = 0.6; rocLabel = "0,6 мг/кг (стандарт)"
                        modeNote = "Медленное дробное введение (титрация по эффекту), держите вазопрессор наготове."
                    }
                    "rsi" -> {
                        propLow = 1.5; propHigh = 2.0; rocDose = 1.2; rocLabel = "1,0–1,2 мг/кг (RSI)"
                        modeNote = "Преоксигенация 3–5 мин 100% O₂, фиксированная доза гипнотика, без ручной вентиляции маской, интубация через 45–60 с, капнография."
                    }
                    else -> {
                        propLow = 1.5; propHigh = 2.5; rocDose = 0.6; rocLabel = "0,6 мг/кг"
                        modeNote = "Преоксигенация 3–5 мин, титрация гипнотика по клиническим признакам."
                    }
                }
                val propLo = effW * propLow
                val propHi = effW * propHigh
                val ketLo = effW * 1.0
                val ketHi = effW * 2.0
                val fentLo = effW * 1.5
                val fentHi = effW * 3.0
                val rocMg = effW * rocDose
                val suxLo = w * 1.0
                val suxHi = w * 1.5
                val modeTitle = when (mode) {
                    "elderly_frail" -> "Пожилые / ослабленные / ASA III–IV"
                    "rsi" -> "Быстрая последовательная индукция (RSI)"
                    else -> "Стандартная индукция (взрослые)"
                }
                val wNote = if (bmi >= 30.0) " (расчёт по AdjBW ${fmt(effW, 1)} кг; ИМТ ${fmt(bmi, 1)})" else " (вес ${fmt(w, 1)} кг)"
                MedicalCalcOutput(
                    primaryValue = "${fmtInt(propLo)}–${fmtInt(propHi)} мг",
                    unit = "Пропофол",
                    details = "Пропофол: ${fmtInt(propLo)}–${fmtInt(propHi)} мг$wNote\nКетамин (альтернатива при шоке): ${fmtInt(ketLo)}–${fmtInt(ketHi)} мг\nФентанил: ${fmtInt(fentLo)}–${fmtInt(fentHi)} мкг\nРокуроний ($rocLabel): ${fmt(rocMg, 0)} мг\nСукцинилхолин (если нет противопоказаний): ${fmtInt(suxLo)}–${fmtInt(suxHi)} мг\nТактика: $modeNote",
                    interpretation = modeTitle,
                    isWarning = mode == "rsi" || mode == "elderly_frail"
                )
            }

            "cam_icu_delirium" -> {
                val rass = s("rass_level", "ge_minus3")
                if (rass == "minus4_5") {
                    MedicalCalcOutput(
                        primaryValue = "Неоценимо",
                        unit = "RASS −4/−5",
                        details = "Глубокая седация или кома — тест CAM-ICU невозможен.\nТактика: оцените показания к снижению седации / тесту спонтанного пробуждения и повторите скрининг при RASS ≥ −3.",
                        interpretation = "Оценка делирия невозможна (RASS −4/−5)",
                        isWarning = true
                    )
                } else {
                    val f1 = b("f1_fluctuation")
                    val f2 = b("f2_inattention")
                    val f3 = b("f3_altered_loc")
                    val f4 = b("f4_disorganized")
                    val positive = f1 && f2 && (f3 || f4)
                    val summary = "F1 (флуктуация): ${if (f1) "+" else "−"} • F2 (внимание): ${if (f2) "+" else "−"} • F3 (RASS≠0): ${if (f3) "+" else "−"} • F4 (мышление): ${if (f4) "+" else "−"}"
                    if (positive) {
                        MedicalCalcOutput(
                            primaryValue = "CAM-ICU (+)",
                            unit = "делирий",
                            details = "$summary\nТактика: исключите обратимые причины (гипоксия, боль, инфекция, задержка мочи, электролитные нарушения, отмена бензодиазепинов); примените протокол ABCDEF (оценка боли, лёгкая седация, ранняя мобилизация, нормализация сна).",
                            interpretation = "Выявлен делирий ОРИТ",
                            isWarning = true
                        )
                    } else {
                        MedicalCalcOutput(
                            primaryValue = "CAM-ICU (−)",
                            unit = "нет делирия",
                            details = "$summary\nТактика: продолжить профилактику делирия и повторный скрининг 1–2 раза в смену.",
                            interpretation = "Признаков делирия не выявлено",
                            isWarning = false
                        )
                    }
                }
            }

            "ivl_pbw_vt_peep" -> {
                val h = req("height_cm") ?: return null
                val isFemale = s("sex", "male") == "female"
                val pbw = max(25.0, (if (isFemale) 45.5 else 50.0) + 0.91 * (h - 152.4))
                val mode = s("vent_mode", "ards_protective")
                val vt4 = pbw * 4.0
                val vt6 = pbw * 6.0
                val vt7 = pbw * 7.0
                val vt8 = pbw * 8.0
                val vtTarget = if (mode == "ards_protective") vt6 else vt7
                val fio2 = (d("fio2_pct", 40.0) ?: 40.0).coerceIn(21.0, 100.0)
                val (lowPeep, highPeep) = when {
                    fio2 <= 30 -> "5" to "12–14"
                    fio2 <= 40 -> "5–8" to "14–16"
                    fio2 <= 50 -> "8–10" to "16–20"
                    fio2 <= 60 -> "10" to "20"
                    fio2 <= 70 -> "10–14" to "20–22"
                    fio2 <= 80 -> "14" to "22"
                    fio2 <= 90 -> "14–18" to "22–24"
                    else -> "18–24" to "24"
                }
                val startRr = if (mode == "ards_protective") "16–22 /мин" else "12–16 /мин"
                val strat = if (mode == "ards_protective") "Протективная ИВЛ (ОРДС, 6 мл/кг PBW)" else "Стандартная ИВЛ (6–8 мл/кг PBW)"
                MedicalCalcOutput(
                    primaryValue = fmtInt(vtTarget),
                    unit = "мл (Vt)",
                    details = "Должная масса (PBW): ${fmt(pbw, 1)} кг\nДиапазон Vt: 4 мл/кг = ${fmtInt(vt4)} • 6 мл/кг = ${fmtInt(vt6)} • 8 мл/кг = ${fmtInt(vt8)} мл\nРекомендуемый PEEP при FiO₂ ${fmtInt(fio2)}%: Low $lowPeep см H₂O (High $highPeep см H₂O)\nСтартовая ЧД: $startRr\nЦели безопасности: Pplat ≤ 30 см H₂O, ΔP < 15 см H₂O, SpO₂ 88–95% (ОРДС) / 92–96% (стандарт).",
                    interpretation = strat,
                    isWarning = mode == "ards_protective" || fio2 >= 60.0
                )
            }

            "oxygenation_indices_icu" -> {
                val pao2 = req("pao2_mmhg") ?: return null
                val fio2Pct = (d("fio2_pct", 40.0) ?: 40.0).coerceIn(21.0, 100.0)
                val fio2 = fio2Pct / 100.0
                val pf = pao2 / fio2
                val spo2 = d("spo2_pct")
                val paco2 = d("paco2_mmhg")
                val age = d("age_years")
                val rr = d("rr_min")
                val vtMl = d("vt_ml")
                val lines = mutableListOf<String>()
                lines.add("P/F (PaO₂ / FiO₂): ${fmtInt(pf)} мм рт. ст.")
                if (spo2 != null && spo2 > 0) {
                    val sf = spo2 / fio2
                    val note = if (spo2 > 97) " (ориентир снижен при SpO₂ > 97%)" else ""
                    lines.add("S/F (SpO₂ / FiO₂): ${fmtInt(sf)}$note")
                }
                if (paco2 != null && paco2 > 0) {
                    val pAo2 = fio2 * 713.0 - paco2 / 0.8
                    val aa = pAo2 - pao2
                    val aaNorm = if (age != null && age > 0) age / 4.0 + 4.0 else null
                    val normTxt = if (aaNorm != null) " (норма по возрасту ≤ ${fmt(aaNorm, 0)})" else ""
                    lines.add("Градиент A-a: ${fmt(aa, 1)} мм рт. ст.$normTxt")
                }
                if (rr != null && vtMl != null && vtMl > 0) {
                    val rsbi = rr / (vtMl / 1000.0)
                    val rsbiEval = if (rsbi < 105) "благоприятный прогноз отлучения" else "высокий риск неудачи экстубации"
                    lines.add("Индекс Тобина (RSBI): ${fmt(rsbi, 0)} — $rsbiEval")
                }
                val (interp, warn, tactic) = when {
                    pf <= 100.0 -> Triple("Тяжёлая гипоксемия / тяжёлый ОРДС (≤ 100)", true, "Протективная ИВЛ (6 мл/кг PBW), оптимизация PEEP, рассмотреть прон-позицию ≥ 16 ч/сут.")
                    pf <= 200.0 -> Triple("Умеренная гипоксемия / умеренный ОРДС (101–200)", true, "Протективная ИВЛ, контроль Pplat ≤ 30 и ΔP < 15 см H₂O, оценка ответа на PEEP.")
                    pf <= 300.0 -> Triple("Лёгкая гипоксемия / лёгкий ОРДС (201–300)", true, "Мониторинг динамики PaO₂/FiO₂, подбор оптимальной респираторной поддержки.")
                    else -> Triple("Нормальный индекс оксигенации (> 300)", false, "Продолжить наблюдение и коррекцию основной причины.")
                }
                lines.add("Тактика: $tactic")
                MedicalCalcOutput(
                    primaryValue = fmtInt(pf),
                    unit = "мм рт. ст. (P/F)",
                    details = lines.joinToString("\n"),
                    interpretation = interp,
                    isWarning = warn
                )
            }

            "transfusion_rbc_hb_gain" -> {
                val w = req("weight_kg") ?: return null
                val hb0 = req("hb_initial") ?: return null
                val doses = (d("rbc_doses", 1.0) ?: 1.0).coerceAtLeast(1.0)
                val acs = b("has_acs_ischemia")
                val gain = doses * 10.0 * (70.0 / w)
                val hbPred = hb0 + gain
                val thresh = if (acs) 80.0 else 70.0
                val indication = when {
                    hb0 < 70.0 -> "Показана трансфузия (Hb < 70 г/л — рестриктивный порог)."
                    hb0 < 90.0 && acs -> "Показана трансфузия (Hb < 90 г/л при ИБС/ОКС или активном кровотечении)."
                    hb0 < 90.0 -> "Серая зона (70–89 г/л): решать индивидуально по клинике гипоксии/лактату."
                    else -> "Трансфузия обычно не показана (при отсутствии массивной кровопотери)."
                }
                MedicalCalcOutput(
                    primaryValue = "+${fmt(gain, 0)} г/л",
                    unit = "Ожидаемый Hb ≈ ${fmt(hbPred, 0)} г/л",
                    details = "Исходный Hb: ${fmt(hb0, 0)} г/л • Доз: ${fmt(doses, 0)} • Вес: ${fmt(w, 0)} кг\nЦелевой порог: ${fmt(thresh, 0)} г/л\nТактика: $indication При стабильной гемодинамике переливайте по 1 дозе с повторным контролем Hb.",
                    interpretation = indication,
                    isWarning = hb0 < thresh
                )
            }

            "transfusion_platelets_cci_mtp" -> {
                if (s("mode", "cci_ppr") == "mtp_abc") {
                    val pen = if (b("abc_penetrating")) 1 else 0
                    val sbp = if (b("abc_sbp_lt_90")) 1 else 0
                    val hr = if (b("abc_hr_ge_120")) 1 else 0
                    val fast = if (b("abc_fast_pos")) 1 else 0
                    val si = b("abc_shock_idx")
                    val abc = pen + sbp + hr + fast
                    val activate = abc >= 2 || si
                    val tactic = if (activate) {
                        "Активировать протокол массивной трансфузии (эритроциты : СЗП : тромбоциты ≈ 1 : 1 : 1). Транексамовая кислота 1 г в/в за 10 мин (первые 3 ч), затем 1 г за 8 ч. Цели: фибриноген ≥ 1,5–2,0 г/л, t° ≥ 36 °C, pH ≥ 7,2, iCa²⁺ ≥ 1,0 ммоль/л."
                    } else {
                        "Низкий балл ABC (< 2) — стандартная остановка кровотечения, контроль АД, ЧСС, Hb/Ht, лактата и коагулограммы в динамике."
                    }
                    MedicalCalcOutput(
                        primaryValue = "$abc",
                        unit = "баллов (ABC, 0–4)",
                        details = "Шок-индекс > 1,0: ${if (si) "Да (высокий риск!)" else "Нет"}\nТактика: $tactic",
                        interpretation = if (activate) "Показана активация МТП" else "Активация МТП не требуется",
                        isWarning = activate
                    )
                } else {
                    val w = req("weight_kg") ?: return null
                    val h = d("height_cm", 175.0) ?: 175.0
                    val plt0 = d("plt_before", 12.0) ?: 12.0
                    val plt1 = d("plt_after", 42.0) ?: 42.0
                    val dose = (d("plt_dose_e11", 3.0) ?: 3.0).coerceAtLeast(0.5)
                    val bsa = sqrt(h * w / 3600.0)
                    val bvL = (w * 70.0) / 1000.0
                    val delta = plt1 - plt0
                    val cci = (delta * bsa) / dose
                    val ppr = (delta * bvL) / (dose * 100.0) * 100.0
                    val adequate = cci >= 7.5 || ppr >= 30.0
                    val tactic = if (adequate) {
                        "Адекватный прирост тромбоцитов — продолжить стандартное ведение."
                    } else {
                        "Сниженный ответ: исключить неиммунные причины (лихорадка, сепсис, ДВС, спленомегалия, кровотечение). При 2 повторно низких CCI — оценить HLA-рефрактерность."
                    }
                    MedicalCalcOutput(
                        primaryValue = fmt(cci, 1),
                        unit = "CCI (PPR ${fmt(ppr, 0)}%)",
                        details = "ΔPLT: ${fmt(delta, 0)} ×10⁹/л • BSA: ${fmt(bsa, 2)} м² • ОЦК: ${fmt(bvL, 2)} л\nПорог адекватности: CCI ≥ 7,5 (через 10–60 мин) или PPR ≥ 30%\nТактика: $tactic",
                        interpretation = if (adequate) "Адекватный ответ на трансфузию" else "Низкий ответ / возможна рефрактерность",
                        isWarning = !adequate
                    )
                }
            }

            "local_anesthetics_max_dose" -> {
                val w = req("weight_kg") ?: return null
                val reduce = b("has_risk_reduction")
                val mult = if (reduce) 0.75 else 1.0
                fun maxFor(key: String): Triple<String, Double, Double> = when (key) {
                    "lidocaine_plain" -> Triple("Лидокаин (без адр.)", min(w * 4.5, 300.0) * mult, 20.0)
                    "lidocaine_epi" -> Triple("Лидокаин (с адр.)", min(w * 7.0, 500.0) * mult, 20.0)
                    "bupivacaine_plain" -> Triple("Бупивакаин (без адр.)", min(w * 2.0, 150.0) * mult, 5.0)
                    "bupivacaine_epi" -> Triple("Бупивакаин (с адр.)", min(w * 2.5, 175.0) * mult, 5.0)
                    else -> Triple("Ропивакаин", min(w * 3.0, 300.0) * mult, 7.5)
                }
                val (name1, max1, conc1) = maxFor(s("drug_1", "ropivacaine"))
                val d1 = d("dose_1_mg")
                val d2Key = s("drug_2", "none")
                val d2 = d("dose_2_mg")
                val lines = mutableListOf<String>()
                lines.add("$name1: макс. безопасная доза ${fmt(max1, 0)} мг (≈ ${fmt(max1 / conc1, 1)} мл ${fmt(conc1 / 10.0, 2)}% р-ра)${if (reduce) " [−25%]" else ""}")
                var toxPct: Double? = null
                if (d1 != null && max1 > 0) {
                    var sum = d1 / max1
                    if (d2Key != "none" && d2 != null && d2 > 0) {
                        val (name2, max2, _) = maxFor(d2Key)
                        sum += d2 / max2
                        lines.add("$name2: введено ${fmt(d2, 0)} мг из макс. ${fmt(max2, 0)} мг")
                    }
                    toxPct = sum * 100.0
                    lines.add("Суммарный индекс токсичности: ${fmt(toxPct, 0)}%")
                }
                val (interp, warn, tactic) = when {
                    toxPct == null -> Triple("Предельная безопасная доза $name1", false, "Соблюдайте аспирационную пробу и дробное введение. Укажите вводимую дозу для оценки % токсичности.")
                    toxPct >= 100.0 -> Triple("КРИТИЧНО: превышен порог токсичности (${fmt(toxPct, 0)}%)!", true, "Уменьшите дозу! Высокий риск LAST — держите 20% липидную эмульсию (Интралипид) в немедленной доступности.")
                    toxPct >= 80.0 -> Triple("Пограничная доза (${fmt(toxPct, 0)}% от макс.)", true, "Снизьте дозу или усильте мониторинг ЭКГ/ЧСС и контакта с пациентом.")
                    else -> Triple("Безопасная зона (${fmt(toxPct, 0)}% от макс.)", false, "Соблюдайте аспирационную пробу и дробное введение.")
                }
                lines.add("Тактика: $tactic")
                MedicalCalcOutput(
                    primaryValue = if (toxPct != null) "${fmt(toxPct, 0)}%" else "${fmt(max1, 0)} мг",
                    unit = if (toxPct != null) "Индекс LAST (макс. ${fmt(max1, 0)} мг)" else "макс. доза",
                    details = lines.joinToString("\n"),
                    interpretation = interp,
                    isWarning = warn
                )
            }

            "caudal_block_armitage" -> {
                val w = req("weight_kg") ?: return null
                val ageM = d("age_months")
                val under6m = ageM != null && ageM < 6.0
                val level = s("block_level", "lumbar")
                val (mlPerKg, levelName) = when (level) {
                    "sacral" -> 0.5 to "Сакральный (промежность)"
                    "low_thoracic" -> 1.25 to "Нижнегрудной (почки/выс. крипторхизм)"
                    else -> 1.0 to "Люмбальный (паховая грыжа/орхипексия)"
                }
                val vol = min(20.0, w * mlPerKg)
                val (drugName, concMgMl, maxPerKg) = when (s("drug", "ropivacaine_02")) {
                    "bupivacaine_025" -> Triple("Бупивакаин 0,25%", 2.5, 2.0)
                    "bupivacaine_0125" -> Triple("Бупивакаин 0,125%", 1.25, 2.0)
                    else -> Triple("Ропивакаин 0,2%", 2.0, 3.0)
                }
                val doseMg = vol * concMgMl
                val maxSafeMg = w * maxPerKg * (if (under6m) 0.75 else 1.0)
                val toxPct = if (maxSafeMg > 0) (doseMg / maxSafeMg) * 100.0 else 0.0
                val warn = toxPct >= 80.0
                val tactic = when {
                    toxPct >= 100.0 -> "ПРЕВЫШЕН ПОРОГ ТОКСИЧНОСТИ! Перейдите на более низкую концентрацию (напр. бупивакаин 0,125%) или уменьшите объём. Риск LAST!"
                    toxPct >= 80.0 -> "Близко к предельной дозе — вводите медленно, дробно, с повторной аспирацией и ЭКГ-мониторингом."
                    else -> "Безопасно в пределах Armitage. Обязательна аспирационная проба перед введением."
                }
                MedicalCalcOutput(
                    primaryValue = fmt(vol, 1),
                    unit = "мл ($drugName)",
                    details = "Уровень: $levelName (${fmt(mlPerKg, 2)} мл/кг, макс. 20 мл)\n" +
                        "Доза: ${fmt(doseMg, 1)} мг (${fmt(doseMg / w, 2)} мг/кг) • Предел: ${fmt(maxSafeMg, 1)} мг${if (under6m) " [−25%, < 6 мес]" else ""}\n" +
                        "Индекс LAST: ${fmt(toxPct, 0)}%\n" +
                        "Тактика: $tactic",
                    interpretation = if (toxPct >= 100.0) "Опасно: превышение макс. дозы!" else if (warn) "Погранично: ${fmt(toxPct, 0)}% от макс." else "В безопасных пределах (${fmt(toxPct, 0)}% от макс.)",
                    isWarning = warn
                )
            }

            "apache2_and_saps2" -> {
                val age = (d("age_years", 50.0) ?: 50.0).toInt()
                val gcs = (d("gcs", 15.0) ?: 15.0).toInt().coerceIn(3, 15)
                if (s("tab_mode", "apache2") == "apache2") {
                    val ageP = when { age >= 75 -> 6; age >= 65 -> 5; age >= 55 -> 3; age >= 45 -> 2; else -> 0 }
                    val t = d("temp_c", 36.8) ?: 36.8
                    val tempP = when { t >= 41.0 || t <= 29.9 -> 4; t >= 39.0 || t <= 31.9 -> 3; t <= 33.9 -> 2; t >= 38.5 || t <= 35.9 -> 1; else -> 0 }
                    val map = d("map_mmhg", 85.0) ?: 85.0
                    val mapP = when { map >= 160.0 || map <= 49.0 -> 4; map >= 130.0 -> 3; map >= 110.0 || map <= 69.0 -> 2; else -> 0 }
                    val hr = d("hr", 85.0) ?: 85.0
                    val hrP = when { hr >= 180.0 || hr <= 39.0 -> 4; hr >= 140.0 || hr <= 54.0 -> 3; hr >= 110.0 || hr <= 69.0 -> 2; else -> 0 }
                    val rr = d("rr", 16.0) ?: 16.0
                    val rrP = when { rr >= 50.0 || rr <= 5.0 -> 4; rr >= 35.0 -> 3; rr <= 9.0 -> 2; rr >= 25.0 || rr <= 11.0 -> 1; else -> 0 }
                    val oxyP = when (s("oxy_band", "norm")) { "pao2_lt_55", "aa_ge_500" -> 4; "pao2_55_60", "aa_350_499" -> 3; "aa_200_349" -> 2; "pao2_61_70" -> 1; else -> 0 }
                    val ph = d("ph", 7.40) ?: 7.40
                    val phP = when { ph >= 7.70 || ph < 7.15 -> 4; ph >= 7.60 || ph <= 7.24 -> 3; ph <= 7.32 -> 2; ph >= 7.50 -> 1; else -> 0 }
                    val na = d("sodium", 140.0) ?: 140.0
                    val naP = when { na >= 180.0 || na <= 110.0 -> 4; na >= 160.0 || na <= 119.0 -> 3; na >= 155.0 || na <= 129.0 -> 2; na >= 150.0 -> 1; else -> 0 }
                    val kVal = d("potassium", 4.0) ?: 4.0
                    val kP = when { kVal >= 7.0 || kVal < 2.5 -> 4; kVal >= 6.0 -> 3; kVal <= 2.9 -> 2; kVal >= 5.5 || kVal <= 3.4 -> 1; else -> 0 }
                    val crRaw = d("creatinine_umol", 85.0) ?: 85.0
                    val crBaseP = when { crRaw > 300.0 -> 4; crRaw >= 169.0 -> 3; crRaw >= 124.0 || crRaw < 53.0 -> 2; else -> 0 }
                    val crP = if (b("has_aki")) crBaseP * 2 else crBaseP
                    val ht = d("ht", 40.0) ?: 40.0
                    val htP = when { ht >= 60.0 || ht < 20.0 -> 4; ht >= 50.0 || ht < 30.0 -> 2; ht >= 46.0 -> 1; else -> 0 }
                    val wbc = d("wbc", 8.0) ?: 8.0
                    val wbcP = when { wbc >= 40.0 || wbc < 1.0 -> 4; wbc >= 20.0 || wbc < 3.0 -> 2; wbc >= 15.0 -> 1; else -> 0 }
                    val chrP = when (s("chronic_health", "none")) { "nonop_or_emerg" -> 5; "elective_postop" -> 2; else -> 0 }
                    val gcsP = 15 - gcs
                    val aps = tempP + mapP + hrP + rrP + oxyP + phP + naP + kP + crP + htP + wbcP + gcsP
                    val tot = aps + ageP + chrP
                    val mort = when {
                        tot <= 4 -> "~4%"
                        tot <= 9 -> "~8%"
                        tot <= 14 -> "~15%"
                        tot <= 19 -> "~25%"
                        tot <= 24 -> "~40%"
                        tot <= 29 -> "~55%"
                        tot <= 34 -> "~73%"
                        else -> "~85%"
                    }
                    val rec = if (tot >= 20) "Высокий риск летальности — полная органоподдержка в ОРИТ, ежедневный пересчёт динамики."
                    else "Динамический мониторинг в ОРИТ и коррекция отклонений по органным системам."
                    MedicalCalcOutput(
                        primaryValue = "$tot",
                        unit = "баллов (APACHE II)",
                        details = "APS: $aps (T°:$tempP АД:$mapP ЧСС:$hrP ЧД:$rrP O₂:$oxyP pH:$phP Na:$naP K:$kP Cr:$crP Ht:$htP WBC:$wbcP ШКГ:$gcsP)\nВозраст: +$ageP • Хрон. статус: +$chrP\n$rec",
                        interpretation = "Ожидаемая госпитальная летальность: $mort",
                        isWarning = tot >= 20
                    )
                } else {
                    // Full 17-parameter SAPS II (Le Gall 1993)
                    val ageP = when { age >= 80 -> 18; age >= 75 -> 16; age >= 70 -> 15; age >= 60 -> 12; age >= 40 -> 7; else -> 0 }
                    val hr = d("hr", 85.0) ?: 85.0
                    val hrP = when { hr < 40 -> 11; hr < 70 -> 2; hr < 120 -> 0; hr < 160 -> 4; else -> 7 }
                    val sbp = d("sbp", 120.0) ?: 120.0
                    val sbpP = when { sbp < 70 -> 13; sbp < 100 -> 5; sbp < 200 -> 0; else -> 2 }
                    val tempP = if ((d("temp_c", 36.8) ?: 36.8) >= 39.0) 3 else 0
                    val pfP = when (s("pao2_fio2_vent", "none")) { "lt_100" -> 11; "100_199" -> 9; "ge_200" -> 6; else -> 0 }
                    val uoP = when (s("urine_l_day", "ge_1")) { "lt_05" -> 11; "05_099" -> 4; else -> 0 }
                    val urea = d("urea_mmol", 6.0) ?: 6.0
                    val ureaP = when { urea >= 30.0 -> 10; urea >= 10.0 -> 6; else -> 0 }
                    val wbc = d("wbc", 8.0) ?: 8.0
                    val wbcP = when { wbc < 1.0 -> 12; wbc >= 20.0 -> 3; else -> 0 }
                    val kVal = d("potassium", 4.0) ?: 4.0
                    val kP = if (kVal < 3.0 || kVal >= 5.0) 3 else 0
                    val naVal = d("sodium", 140.0) ?: 140.0
                    val naP = when { naVal < 125.0 -> 5; naVal >= 145.0 -> 1; else -> 0 }
                    val hco3 = d("hco3", 24.0) ?: 24.0
                    val hco3P = when { hco3 < 15.0 -> 6; hco3 < 20.0 -> 3; else -> 0 }
                    val bil = d("bilirubin_umol", 12.0) ?: 12.0
                    val bilP = when { bil >= 102.6 -> 9; bil >= 68.4 -> 4; else -> 0 }
                    val gcsP = when { gcs < 6 -> 26; gcs <= 8 -> 13; gcs <= 10 -> 7; gcs <= 13 -> 5; else -> 0 }
                    val chrP = when (s("chronic_disease", "none")) { "aids" -> 17; "hem_malig" -> 10; "met_cancer" -> 9; else -> 0 }
                    val admP = when (s("admission_type", "medical")) { "unscheduled_surg" -> 8; "medical" -> 6; else -> 0 }
                    val tot = ageP + hrP + sbpP + tempP + pfP + uoP + ureaP + wbcP + kP + naP + hco3P + bilP + gcsP + chrP + admP
                    val logit = -7.7631 + 0.0737 * tot + 0.9971 * ln(tot + 1.0)
                    val mortPct = (exp(logit) / (1.0 + exp(logit))) * 100.0
                    MedicalCalcOutput(
                        primaryValue = "$tot",
                        unit = "баллов (SAPS II)",
                        details = "Ожидаемая госпитальная летальность: ${fmt(mortPct, 1)}%\nВозраст:+$ageP • ШКГ:+$gcsP • ЧСС:+$hrP • АД:+$sbpP • T°:+$tempP • ИВЛ:+$pfP\nДиурез:+$uoP • Мочев.:+$ureaP • Лейк.:+$wbcP • K⁺:+$kP • Na⁺:+$naP • HCO₃⁻:+$hco3P • Бил.:+$bilP • Хрон.:+$chrP • Пост.:+$admP",
                        interpretation = "Ожидаемая летальность: ${fmt(mortPct, 1)}%",
                        isWarning = tot >= 40
                    )
                }
            }

            else -> null
        }
    }
}
