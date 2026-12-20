package by.med.vncalculator

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import kotlin.math.abs

private enum class ActiveDateTarget { NONE, START, END }

private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
private fun Long.toUtcLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

private fun formatDaysRu(days: Int): String {
    val n = abs(days) % 100
    val n1 = n % 10
    val word = when {
        n in 11..19 -> "дней"
        n1 == 1 -> "день"
        n1 in 2..4 -> "дня"
        else -> "дней"
    }
    return "$days $word"
}

@Stable
class VnCalculatorUiState {
    var calcMode by mutableIntStateOf(0)
    var calcStartDate by mutableStateOf(LocalDate.now().minusDays(5))
    var calcCustomEndDate by mutableStateOf(LocalDate.now())
    var includeStartDay by mutableStateOf(true)
    var includeEndDay by mutableStateOf(true)
    var calcDaysInput by mutableIntStateOf(5)
    var daysText by mutableStateOf("5")
    val periods = mutableStateListOf<SickLeavePeriod>()
    var showMilestones by mutableStateOf(true)
}

@Composable
fun CombinedCalculatorAndVkkTab(
    isMultiPeriodMode: Boolean,
    onMultiPeriodModeChange: (Boolean) -> Unit = {},
    order1657Ref: Order1657Reference? = null,
    onDismiss1657Ref: () -> Unit = {},
    state: VnCalculatorUiState = remember { VnCalculatorUiState() }
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (AppSettings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val animMode = AppSettings.animationMode
    val compact = AppSettings.compactCards
    // Размер текста «Калькулятора ВН» управляется «Размером шрифта интерфейса» через LocalDensity
    val cardScale = 1.0f
    val showRemainingDays = AppSettings.showMilestoneRemainingDays

    var activePickerTarget by remember { mutableStateOf(ActiveDateTarget.NONE) }

    val effectiveEndDate = remember(state.calcMode, state.calcStartDate, state.calcCustomEndDate, state.calcDaysInput) {
        if (state.calcMode == 0) {
            if (state.calcCustomEndDate.isBefore(state.calcStartDate)) state.calcStartDate else state.calcCustomEndDate
        } else {
            VnCalculatorEngine.calculateEndDate(state.calcStartDate, state.calcDaysInput.coerceAtLeast(1))
        }
    }

    val effectiveDaysCount = remember(state.calcMode, state.calcStartDate, effectiveEndDate, state.includeStartDay, state.includeEndDay, state.calcDaysInput) {
        if (state.calcMode == 0) {
            val rawDiff = ChronoUnit.DAYS.between(state.calcStartDate, effectiveEndDate).toInt()
            val adjustment = (if (state.includeStartDay) 1 else 0) + (if (state.includeEndDay) 1 else 0) - 1
            (rawDiff + adjustment).coerceAtLeast(0)
        } else {
            state.calcDaysInput.coerceAtLeast(1)
        }
    }

    val currentCalcActualStart = remember(state.calcMode, state.calcStartDate, state.includeStartDay) {
        if (state.calcMode == 0 && !state.includeStartDay) state.calcStartDate.plusDays(1) else state.calcStartDate
    }

    val sortedPeriods = remember(state.periods.toList()) {
        state.periods.sortedWith(compareBy<SickLeavePeriod> { it.startDate }.thenBy { it.endDate })
    }
    val lastContinuousCase = remember(sortedPeriods) {
        VnCalculatorEngine.calculateLastContinuousCase(sortedPeriods)
    }
    val continuousCaseDays = lastContinuousCase?.second ?: 0
    val totalYearDays = remember(sortedPeriods) {
        VnCalculatorEngine.calculateTotalUniqueDays(sortedPeriods)
    }
    val activeDaysForVkk = if (isMultiPeriodMode && sortedPeriods.isNotEmpty()) continuousCaseDays else effectiveDaysCount
    val activeStartDateForVkk = if (isMultiPeriodMode && lastContinuousCase != null) {
        lastContinuousCase.first
    } else {
        currentCalcActualStart
    }

    val milestones = remember(activeStartDateForVkk) { VnCalculatorEngine.calculateMilestones(activeStartDateForVkk) }
    val warningAmberColor = if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706)
    val continuousGreenColor = if (isDark) Color(0xFF34D399) else Color(0xFF059669)
    val comparisonOkColor = if (isDark) Color(0xFF34D399) else Color(0xFF047857)
    val comparisonExceededColor = if (isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C)

    val milestoneHeaderStyle = MaterialTheme.typography.titleSmall.copy(
        fontSize = 14.5.sp * cardScale,
        lineHeight = 19.sp * cardScale
    )
    val milestoneTitleStyle = MaterialTheme.typography.bodySmall.copy(
        fontSize = 12.5.sp * cardScale,
        lineHeight = 16.5.sp * cardScale
    )
    val milestoneSubtitleStyle = MaterialTheme.typography.labelSmall.copy(
        fontSize = 11.sp * cardScale,
        lineHeight = 15.sp * cardScale
    )
    val milestoneDaysStyle = MaterialTheme.typography.bodySmall.copy(
        fontSize = 12.5.sp * cardScale,
        lineHeight = 16.sp * cardScale
    )

    if (activePickerTarget != ActiveDateTarget.NONE) {
        val initialDate = when (activePickerTarget) {
            ActiveDateTarget.START -> state.calcStartDate
            ActiveDateTarget.END -> effectiveEndDate
            ActiveDateTarget.NONE -> LocalDate.now()
        }
        VnDatePickerModal(
            initialDate = initialDate,
            onDismiss = { activePickerTarget = ActiveDateTarget.NONE },
            onDateSelected = { picked ->
                when (activePickerTarget) {
                    ActiveDateTarget.START -> {
                        state.calcStartDate = picked
                        if (state.calcCustomEndDate.isBefore(picked)) state.calcCustomEndDate = picked
                    }
                    ActiveDateTarget.END -> {
                        state.calcCustomEndDate = if (picked.isBefore(state.calcStartDate)) state.calcStartDate else picked
                    }
                    ActiveDateTarget.NONE -> Unit
                }
                activePickerTarget = ActiveDateTarget.NONE
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 12.dp)
    ) {
        if (AppSettings.enable1657Comparison && order1657Ref != null) {
            item {
                val (minDays, maxDays) = remember(order1657Ref.durationLabel) {
                    parseDurationBoundsDays(order1657Ref.durationLabel)
                }
                val isExceeded = maxDays != null && activeDaysForVkk > maxDays
                val statusText = when {
                    maxDays != null && activeDaysForVkk > maxDays ->
                        "Текущий срок больше ориентировочного на ${formatDaysRu(activeDaysForVkk - maxDays)}."
                    minDays != null && activeDaysForVkk < minDays -> {
                        val diffMin = minDays - activeDaysForVkk
                        val maxPart = if (maxDays != null && maxDays != minDays) {
                            " (До максимального срока ${formatDaysRu(maxDays - activeDaysForVkk)})"
                        } else {
                            ""
                        }
                        "Текущий срок меньше на ${formatDaysRu(diffMin)} ориентировочного.$maxPart"
                    }
                    maxDays != null -> {
                        val diffMax = maxDays - activeDaysForVkk
                        if (diffMax > 0) {
                            "Текущий срок в пределах ориентировочного. (До максимального срока ${formatDaysRu(diffMax)})"
                        } else {
                            "Текущий срок соответствует максимальному ориентировочному."
                        }
                    }
                    else ->
                        "Текущий срок: ${formatDaysRu(activeDaysForVkk)}."
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isExceeded) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                    border = BorderStroke(
                        1.dp,
                        if (isExceeded) MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(if (compact) 12.dp else 14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Сверка по № 1657 • ${order1657Ref.icd10}",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp * cardScale),
                                fontWeight = FontWeight.Bold,
                                color = if (isExceeded) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f).padding(end = 6.dp)
                            )
                            TextButton(
                                onClick = onDismiss1657Ref,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text("Скрыть", style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale))
                            }
                        }
                        Text(
                            text = order1657Ref.diagnosisName,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp * cardScale, lineHeight = 16.5.sp * cardScale),
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = if (isExceeded) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Ориентировочный срок: ${order1657Ref.durationLabel}",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale),
                            fontWeight = FontWeight.SemiBold,
                            color = if (isExceeded) comparisonExceededColor else MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp * cardScale, lineHeight = 16.5.sp * cardScale),
                            fontWeight = FontWeight.Bold,
                            color = if (isExceeded) comparisonExceededColor else comparisonOkColor
                        )
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(if (compact) 12.dp else 14.dp),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Калькулятор ВН",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.5.sp * cardScale),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CalcPillButton(
                                text = "2 даты",
                                selected = state.calcMode == 0,
                                onClick = {
                                    state.calcCustomEndDate = effectiveEndDate
                                    state.calcMode = 0
                                },
                                cardScale = cardScale
                            )
                            CalcPillButton(
                                text = "+ дни",
                                selected = state.calcMode == 1,
                                onClick = {
                                    state.calcDaysInput = effectiveDaysCount.coerceAtLeast(1)
                                    state.daysText = state.calcDaysInput.toString()
                                    state.calcMode = 1
                                },
                                cardScale = cardScale
                            )
                        }
                    }

                    DateSelectorRow(
                        label = "Дата начала",
                        date = state.calcStartDate,
                        showSwitch = state.calcMode == 0,
                        switchChecked = state.includeStartDay,
                        onSwitchChange = { state.includeStartDay = it },
                        onDateClick = { activePickerTarget = ActiveDateTarget.START },
                        cardScale = cardScale
                    )

                    if (state.calcMode == 0) {
                        DateSelectorRow(
                            label = "Дата окончания",
                            date = effectiveEndDate,
                            showSwitch = true,
                            switchChecked = state.includeEndDay,
                            onSwitchChange = { state.includeEndDay = it },
                            onDateClick = { activePickerTarget = ActiveDateTarget.END },
                            cardScale = cardScale
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CalcDaysInputField(
                                label = "Количество дней",
                                value = state.daysText,
                                onValueChange = { raw ->
                                    val filtered = raw.filter { it.isDigit() }
                                    state.daysText = filtered
                                    filtered.toIntOrNull()?.let { if (it >= 1) state.calcDaysInput = it }
                                },
                                cardScale = cardScale
                            )
                            Column(modifier = Modifier.padding(vertical = 2.dp, horizontal = 4.dp)) {
                                Text(
                                    text = "Дата окончания",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp * cardScale),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = effectiveEndDate.format(VnCalculatorEngine.dateFormatter),
                                    fontSize = 22.sp * cardScale,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    ClinicalReadoutPanel(
                        accentColor = MaterialTheme.colorScheme.primary,
                        headerLabel = "ДЛИТЕЛЬНОСТЬ ВН",
                        statusBadge = if (state.calcMode == 0) "2 даты" else "+ дни"
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = "$effectiveDaysCount",
                                    fontSize = (if (compact) 34.sp else 38.sp) * cardScale,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "дн.",
                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp * cardScale),
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 5.dp)
                                )
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${state.calcStartDate.format(VnCalculatorEngine.dateFormatter)} — ${effectiveEndDate.format(VnCalculatorEngine.dateFormatter)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp * cardScale),
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Период расчёта",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = { onMultiPeriodModeChange(!isMultiPeriodMode) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isMultiPeriodMode) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (isMultiPeriodMode) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Несколько периодов ВН",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp * cardScale),
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isMultiPeriodMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                if (state.periods.isNotEmpty()) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.primary
                                    ) {
                                        Text(
                                            text = "${state.periods.size}",
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                }
                            }
                            Icon(
                                imageVector = if (isMultiPeriodMode) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = if (isMultiPeriodMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    SectionBlock(visible = isMultiPeriodMode, animMode = animMode) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 12.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (effectiveDaysCount <= 0) return@Button
                                    val actualStart = if (state.calcMode == 0 && !state.includeStartDay) state.calcStartDate.plusDays(1) else state.calcStartDate
                                    val actualEnd = if (state.calcMode == 0 && !state.includeEndDay) effectiveEndDate.minusDays(1) else effectiveEndDate
                                    val validEnd = if (actualEnd.isBefore(actualStart)) actualStart else actualEnd
                                    state.periods.add(SickLeavePeriod(startDate = actualStart, endDate = validEnd))
                                    val nextStart = validEnd.plusDays(1)
                                    state.calcStartDate = nextStart
                                    state.calcCustomEndDate = nextStart.plusDays((effectiveDaysCount - 1).coerceAtLeast(0).toLong())
                                    state.includeStartDay = true
                                    state.includeEndDay = true
                                },
                                enabled = effectiveDaysCount > 0,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("В случай", maxLines = 1)
                            }

                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                            )

                            MultiPeriodSummaryContent(
                                periods = sortedPeriods,
                                continuousCaseDays = continuousCaseDays,
                                totalYearDays = totalYearDays,
                                milestones = milestones,
                                warningAmberColor = warningAmberColor,
                                continuousGreenColor = continuousGreenColor,
                                animMode = animMode,
                                compact = compact,
                                cardScale = cardScale,
                                showRemainingDays = showRemainingDays,
                                onClearAll = { state.periods.clear() },
                                onRemovePeriod = { state.periods.remove(it) }
                            )
                        }
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(if (compact) 12.dp else 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { state.showMilestones = !state.showMilestones },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Контрольные даты ВКК (от ${activeStartDateForVkk.format(VnCalculatorEngine.dateFormatter)})",
                            style = milestoneHeaderStyle,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f).padding(end = 6.dp)
                        )
                        Icon(
                            imageVector = if (state.showMilestones) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    SectionBlock(visible = state.showMilestones, animMode = animMode) {
                        Column(verticalArrangement = Arrangement.spacedBy(if (compact) 7.dp else 9.dp)) {
                            milestones.forEach { milestone ->
                                val passed = activeDaysForVkk >= milestone.dayNumber
                                val remainingDays = (milestone.dayNumber - activeDaysForVkk).coerceAtLeast(0)
                                Surface(
                                    color = when {
                                        milestone.isLimitReached -> MaterialTheme.colorScheme.errorContainer
                                        passed -> MaterialTheme.colorScheme.tertiaryContainer
                                        else -> MaterialTheme.colorScheme.surfaceContainerLow
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(
                                            horizontal = 12.dp,
                                            vertical = (8.dp * cardScale).coerceAtLeast(8.dp)
                                        ),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(milestone.title, style = milestoneTitleStyle, fontWeight = FontWeight.Medium)
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                "Дата: ${milestone.targetDate.format(VnCalculatorEngine.dateFormatter)}",
                                                style = milestoneSubtitleStyle,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text("${milestone.dayNumber} дн.", fontWeight = FontWeight.Bold, style = milestoneDaysStyle)
                                            if (showRemainingDays) {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = if (passed) MaterialTheme.colorScheme.surface.copy(alpha = 0.65f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                                ) {
                                                    Text(
                                                        text = if (passed) "пройден" else "осталось $remainingDays дн.",
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                        style = milestoneSubtitleStyle,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = if (passed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimaryContainer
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
        }
    }
}

@Composable
private fun CalcPillButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    cardScale: Float
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier
            .heightIn(min = 34.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp * cardScale),
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun CalcDaysInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    cardScale: Float
) {
    var isFocused by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp * cardScale),
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(
                width = if (isFocused) 1.5.dp else 1.dp,
                color = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            ),
            modifier = Modifier.fillMaxWidth().height(46.dp)
        ) {
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp)
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 16.sp * cardScale,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { isFocused = it.isFocused }
                )
            }
        }
    }
}

@Composable
private fun SectionBlock(visible: Boolean, animMode: AnimationMode, content: @Composable () -> Unit) {
    IosExpandableContent(visible = visible, animMode = animMode, content = content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VnDatePickerModal(initialDate: LocalDate, onDismiss: () -> Unit, onDateSelected: (LocalDate) -> Unit) {
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialDate.toUtcMillis(), yearRange = IntRange(2020, 2035))
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { datePickerState.selectedDateMillis?.let { onDateSelected(it.toUtcLocalDate()) } ?: onDismiss() }) {
                Text("ОК")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    ) { DatePicker(state = datePickerState, showModeToggle = false) }
}

@Composable
private fun DateSelectorRow(
    label: String,
    date: LocalDate,
    showSwitch: Boolean,
    switchChecked: Boolean,
    onSwitchChange: (Boolean) -> Unit,
    onDateClick: () -> Unit,
    cardScale: Float
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onDateClick)
                .padding(vertical = 4.dp, horizontal = 4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp * cardScale),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(date.format(VnCalculatorEngine.dateFormatter), fontSize = 22.sp * cardScale, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Default.DateRange, label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            }
        }
        if (showSwitch) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = switchChecked, onCheckedChange = onSwitchChange)
                Spacer(Modifier.width(6.dp))
                Text("Включая день", style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp * cardScale))
            }
        }
    }
}

@Composable
private fun MultiPeriodSummaryContent(
    periods: List<SickLeavePeriod>,
    continuousCaseDays: Int,
    totalYearDays: Int,
    milestones: List<VkkMilestone>,
    warningAmberColor: Color,
    continuousGreenColor: Color,
    animMode: AnimationMode,
    compact: Boolean,
    cardScale: Float,
    showRemainingDays: Boolean,
    onClearAll: () -> Unit,
    onRemovePeriod: (SickLeavePeriod) -> Unit
) {
    val nextMilestone = remember(milestones, continuousCaseDays) {
        milestones.firstOrNull { it.dayNumber > continuousCaseDays }
    }

    val cardTitleStyle = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp * cardScale)
    val bannerTitleStyle = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale, lineHeight = 16.sp * cardScale)
    val bannerSubStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale, lineHeight = 15.sp * cardScale)
    val periodLabelStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale)
    val periodDateStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp * cardScale, lineHeight = 16.sp * cardScale)
    val badgeStyle = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)
    ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Сводка по случаю ВН", style = cardTitleStyle, fontWeight = FontWeight.Bold)
                if (periods.isNotEmpty()) {
                    TextButton(onClick = onClearAll, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                        Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(4.dp))
                        Text("Очистить", color = MaterialTheme.colorScheme.error, style = badgeStyle)
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val continuousColor = when {
                    continuousCaseDays >= 120 -> MaterialTheme.colorScheme.error
                    continuousCaseDays >= 90 -> warningAmberColor
                    else -> MaterialTheme.colorScheme.primary
                }
                LimitMetricBox("Непрерывно", continuousCaseDays, 120, continuousColor, animMode, cardScale, Modifier.weight(1f))

                val yearColor = when {
                    totalYearDays >= 150 -> MaterialTheme.colorScheme.error
                    totalYearDays >= 120 -> warningAmberColor
                    else -> MaterialTheme.colorScheme.tertiary
                }
                LimitMetricBox("За 12 месяцев", totalYearDays, 150, yearColor, animMode, cardScale, Modifier.weight(1f))
            }

            if (periods.isNotEmpty() && (showRemainingDays || nextMilestone == null)) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (nextMilestone == null) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f),
                    border = BorderStroke(
                        1.dp,
                        if (nextMilestone == null) MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (nextMilestone != null) {
                            val daysLeft = (nextMilestone.dayNumber - continuousCaseDays).coerceAtLeast(0)
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Ближайший рубеж ВКК: ${nextMilestone.dayNumber} дн. (${nextMilestone.targetDate.format(VnCalculatorEngine.dateFormatter)})",
                                    style = bannerTitleStyle,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = nextMilestone.title,
                                    style = bannerSubStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Text(
                                    text = "осталось $daysLeft дн.",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = badgeStyle,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Достигнут или превышен предельный срок непрерывной ВН (120 дн.)",
                                    style = bannerTitleStyle,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
            }

            if (periods.isEmpty()) {
                Text(
                    "Нет добавленных периодов. Нажмите «+ В случай» выше, чтобы добавить лист нетрудоспособности.",
                    style = periodDateStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        "Периоды нетрудоспособности (${periods.size}):",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale),
                        fontWeight = FontWeight.Bold
                    )
                    periods.forEachIndexed { index, period ->
                        if (index > 0) {
                            val prevPeriod = periods[index - 1]
                            val diffDays = ChronoUnit.DAYS.between(prevPeriod.endDate, period.startDate).toInt()
                            PeriodTransitionBadge(
                                diffDays = diffDays,
                                continuousGreenColor = continuousGreenColor,
                                warningAmberColor = warningAmberColor,
                                cardScale = cardScale
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = (8.dp * cardScale).coerceAtLeast(8.dp)),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${index + 1}. Период ВН",
                                        style = periodLabelStyle,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        "${period.startDate.format(VnCalculatorEngine.dateFormatter)} — ${period.endDate.format(VnCalculatorEngine.dateFormatter)}",
                                        style = periodDateStyle,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                                    Text(
                                        "${period.daysCount} дн.",
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        style = badgeStyle,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                IconButton(onClick = { onRemovePeriod(period) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.Delete, "Удалить", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

@Composable
private fun PeriodTransitionBadge(
    diffDays: Int,
    continuousGreenColor: Color,
    warningAmberColor: Color,
    cardScale: Float
) {
    val (labelText, badgeColor) = when {
        diffDays == 1 -> "Непрерывно" to continuousGreenColor
        diffDays > 1 -> "Перерыв: ${diffDays - 1} дн." to warningAmberColor
        else -> "Перехлёст: ${1 - diffDays} дн." to MaterialTheme.colorScheme.error
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = badgeColor.copy(alpha = 0.35f)
        )
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = badgeColor.copy(alpha = 0.14f),
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Text(
                text = labelText,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                fontWeight = FontWeight.Bold,
                color = badgeColor
            )
        }
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = badgeColor.copy(alpha = 0.35f)
        )
    }
}

@Composable
private fun LimitMetricBox(
    title: String,
    current: Int,
    max: Int,
    accentColor: Color,
    animMode: AnimationMode,
    cardScale: Float,
    modifier: Modifier = Modifier
) {
    val targetProgress = (current / max.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = if (animMode == AnimationMode.SMOOTH) 320 else 0),
        label = "limit_progress"
    )
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "$current",
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 28.sp * cardScale),
                    fontWeight = FontWeight.ExtraBold,
                    color = accentColor
                )
                Text(
                    " / $max дн.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp * cardScale),
                    modifier = Modifier.padding(bottom = 4.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            LinearProgressIndicator(progress = { animatedProgress }, color = accentColor, modifier = Modifier.fillMaxWidth())
        }
    }
}
