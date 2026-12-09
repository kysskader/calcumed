package by.med.vncalculator

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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

@Composable
fun CombinedCalculatorAndVkkTab(
    isMultiPeriodMode: Boolean,
    order1657Ref: Order1657Reference? = null,
    onDismiss1657Ref: () -> Unit = {}
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (AppSettings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val animMode = AppSettings.animationMode
    val compact = AppSettings.compactCards
    val cardScale = AppSettings.cardFontSize.cardTextScaleFactor
    val showRemainingDays = AppSettings.showMilestoneRemainingDays

    var calcMode by remember { mutableIntStateOf(0) }
    var calcStartDate by remember { mutableStateOf(LocalDate.now().minusDays(5)) }
    var calcCustomEndDate by remember { mutableStateOf(LocalDate.now()) }
    var includeStartDay by remember { mutableStateOf(true) }
    var includeEndDay by remember { mutableStateOf(true) }
    var calcDaysInput by remember { mutableIntStateOf(5) }
    var daysText by remember { mutableStateOf("5") }
    var activePickerTarget by remember { mutableStateOf(ActiveDateTarget.NONE) }

    val effectiveEndDate = remember(calcMode, calcStartDate, calcCustomEndDate, calcDaysInput) {
        if (calcMode == 0) {
            if (calcCustomEndDate.isBefore(calcStartDate)) calcStartDate else calcCustomEndDate
        } else {
            VnCalculatorEngine.calculateEndDate(calcStartDate, calcDaysInput.coerceAtLeast(1))
        }
    }

    val effectiveDaysCount = remember(calcMode, calcStartDate, effectiveEndDate, includeStartDay, includeEndDay, calcDaysInput) {
        if (calcMode == 0) {
            val rawDiff = ChronoUnit.DAYS.between(calcStartDate, effectiveEndDate).toInt()
            val adjustment = (if (includeStartDay) 1 else 0) + (if (includeEndDay) 1 else 0) - 1
            (rawDiff + adjustment).coerceAtLeast(0)
        } else {
            calcDaysInput.coerceAtLeast(1)
        }
    }

    val periods = remember { mutableStateListOf<SickLeavePeriod>() }
    var showMilestones by remember { mutableStateOf(true) }

    val currentCalcActualStart = remember(calcMode, calcStartDate, includeStartDay) {
        if (calcMode == 0 && !includeStartDay) calcStartDate.plusDays(1) else calcStartDate
    }

    val sortedPeriods = remember(periods.toList()) { periods.sortedBy { it.startDate } }
    val continuousCaseDays = remember(sortedPeriods) {
        if (sortedPeriods.isEmpty()) 0 else {
            var sum = sortedPeriods.last().daysCount
            for (i in sortedPeriods.size - 1 downTo 1) {
                val current = sortedPeriods[i]
                val prev = sortedPeriods[i - 1]
                if (!current.startDate.isAfter(prev.endDate.plusDays(1))) sum += prev.daysCount else break
            }
            sum
        }
    }
    val totalYearDays = remember(sortedPeriods) { sortedPeriods.sumOf { it.daysCount } }
    val activeDaysForVkk = if (isMultiPeriodMode && sortedPeriods.isNotEmpty()) continuousCaseDays else effectiveDaysCount
    val activeStartDateForVkk = if (isMultiPeriodMode && sortedPeriods.isNotEmpty()) {
        var chainStart = sortedPeriods.last().startDate
        for (i in sortedPeriods.size - 1 downTo 1) {
            val current = sortedPeriods[i]
            val prev = sortedPeriods[i - 1]
            if (!current.startDate.isAfter(prev.endDate.plusDays(1))) chainStart = prev.startDate else break
        }
        chainStart
    } else currentCalcActualStart

    val milestones = remember(activeStartDateForVkk) { VnCalculatorEngine.calculateMilestones(activeStartDateForVkk) }
    val warningAmberColor = if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706)
    val continuousGreenColor = if (isDark) Color(0xFF34D399) else Color(0xFF059669)
    val comparisonOkColor = if (isDark) Color(0xFF34D399) else Color(0xFF047857)
    val comparisonExceededColor = if (isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C)

    val milestoneHeaderStyle = MaterialTheme.typography.labelLarge.copy(
        fontSize = 14.sp * cardScale,
        lineHeight = 18.sp * cardScale
    )
    val milestoneTitleStyle = MaterialTheme.typography.bodySmall.copy(
        fontSize = 12.sp * cardScale,
        lineHeight = 16.sp * cardScale
    )
    val milestoneSubtitleStyle = MaterialTheme.typography.labelSmall.copy(
        fontSize = 11.sp * cardScale,
        lineHeight = 15.sp * cardScale
    )
    val milestoneDaysStyle = MaterialTheme.typography.bodySmall.copy(
        fontSize = 12.sp * cardScale,
        lineHeight = 16.sp * cardScale
    )

    if (activePickerTarget != ActiveDateTarget.NONE) {
        val initialDate = when (activePickerTarget) {
            ActiveDateTarget.START -> calcStartDate
            ActiveDateTarget.END -> effectiveEndDate
            ActiveDateTarget.NONE -> LocalDate.now()
        }
        VnDatePickerModal(
            initialDate = initialDate,
            onDismiss = { activePickerTarget = ActiveDateTarget.NONE },
            onDateSelected = { picked ->
                when (activePickerTarget) {
                    ActiveDateTarget.START -> {
                        calcStartDate = picked
                        if (calcCustomEndDate.isBefore(picked)) calcCustomEndDate = picked
                    }
                    ActiveDateTarget.END -> {
                        calcCustomEndDate = if (picked.isBefore(calcStartDate)) calcStartDate else picked
                    }
                    ActiveDateTarget.NONE -> Unit
                }
                activePickerTarget = ActiveDateTarget.NONE
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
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

                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isExceeded) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(if (compact) 10.dp else 12.dp),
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
                                color = if (isExceeded) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f).padding(end = 6.dp)
                            )
                            TextButton(
                                onClick = onDismiss1657Ref,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text("Скрыть сверку", style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale))
                            }
                        }
                        Text(
                            text = order1657Ref.diagnosisName,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp * cardScale, lineHeight = 16.sp * cardScale),
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = if (isExceeded) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "Ориентировочный срок: ${order1657Ref.durationLabel}",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale),
                            fontWeight = FontWeight.SemiBold,
                            color = if (isExceeded) comparisonExceededColor else MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp * cardScale, lineHeight = 16.sp * cardScale),
                            fontWeight = FontWeight.Bold,
                            color = if (isExceeded) comparisonExceededColor else comparisonOkColor
                        )
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(if (compact) 10.dp else 14.dp),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Калькулятор",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp * cardScale),
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = calcMode == 0,
                                onClick = {
                                    calcCustomEndDate = effectiveEndDate
                                    calcMode = 0
                                },
                                label = { Text("2 даты", style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp * cardScale)) }
                            )
                            FilterChip(
                                selected = calcMode == 1,
                                onClick = {
                                    calcDaysInput = effectiveDaysCount.coerceAtLeast(1)
                                    daysText = calcDaysInput.toString()
                                    calcMode = 1
                                },
                                label = { Text("+ дни", style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp * cardScale)) }
                            )
                        }
                    }
                    DateSelectorRow(
                        label = "Дата начала",
                        date = calcStartDate,
                        showSwitch = calcMode == 0,
                        switchChecked = includeStartDay,
                        onSwitchChange = { includeStartDay = it },
                        onDateClick = { activePickerTarget = ActiveDateTarget.START },
                        cardScale = cardScale
                    )
                    if (calcMode == 0) {
                        DateSelectorRow(
                            label = "Дата окончания",
                            date = effectiveEndDate,
                            showSwitch = true,
                            switchChecked = includeEndDay,
                            onSwitchChange = { includeEndDay = it },
                            onDateClick = { activePickerTarget = ActiveDateTarget.END },
                            cardScale = cardScale
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = daysText,
                                onValueChange = { raw ->
                                    val filtered = raw.filter { it.isDigit() }
                                    daysText = filtered
                                    filtered.toIntOrNull()?.let { if (it >= 1) calcDaysInput = it }
                                },
                                label = { Text("Количество дней") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Column(modifier = Modifier.padding(vertical = 4.dp, horizontal = 4.dp)) {
                                Text(
                                    text = "Дата окончания",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp * cardScale),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = effectiveEndDate.format(VnCalculatorEngine.dateFormatter),
                                    fontSize = 22.sp * cardScale,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    HorizontalDivider()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = if (compact) 2.dp else 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Дней ВН",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp * cardScale),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$effectiveDaysCount",
                            fontSize = (if (compact) 32.sp else 36.sp) * cardScale,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    SectionBlock(visible = isMultiPeriodMode, animMode = animMode) {
                        Button(
                            onClick = {
                                val actualStart = if (calcMode == 0 && !includeStartDay) calcStartDate.plusDays(1) else calcStartDate
                                val actualEnd = if (calcMode == 0 && !includeEndDay) effectiveEndDate.minusDays(1) else effectiveEndDate
                                val validEnd = if (actualEnd.isBefore(actualStart)) actualStart else actualEnd
                                if (effectiveDaysCount > 0) periods.add(SickLeavePeriod(startDate = actualStart, endDate = validEnd))
                                val nextStart = validEnd.plusDays(1)
                                calcStartDate = nextStart
                                calcCustomEndDate = nextStart.plusDays((effectiveDaysCount - 1).coerceAtLeast(0).toLong())
                                includeStartDay = true
                                includeEndDay = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("В случай", maxLines = 1)
                        }
                    }
                }
            }
        }

        if (isMultiPeriodMode) {
            item {
                MultiPeriodSummaryCard(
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
                    onClearAll = { periods.clear() },
                    onRemovePeriod = { periods.remove(it) }
                )
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(if (compact) 10.dp else 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Контрольные даты ВКК (от ${activeStartDateForVkk.format(VnCalculatorEngine.dateFormatter)})",
                            style = milestoneHeaderStyle,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f).padding(end = 4.dp)
                        )
                        IconButton(onClick = { showMilestones = !showMilestones }, modifier = Modifier.size(28.dp)) {
                            Icon(if (showMilestones) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, null)
                        }
                    }
                    SectionBlock(visible = showMilestones, animMode = animMode) {
                        Column(verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)) {
                            milestones.forEach { milestone ->
                                val passed = activeDaysForVkk >= milestone.dayNumber
                                val remainingDays = (milestone.dayNumber - activeDaysForVkk).coerceAtLeast(0)
                                Surface(
                                    color = when {
                                        milestone.isLimitReached -> MaterialTheme.colorScheme.errorContainer
                                        passed -> MaterialTheme.colorScheme.tertiaryContainer
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = (6.dp * cardScale).coerceAtLeast(6.dp)),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(milestone.title, style = milestoneTitleStyle, fontWeight = FontWeight.Medium)
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                "Дата: ${milestone.targetDate.format(VnCalculatorEngine.dateFormatter)}",
                                                style = milestoneSubtitleStyle
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text("${milestone.dayNumber} дн.", fontWeight = FontWeight.Bold, style = milestoneDaysStyle)
                                            if (showRemainingDays) {
                                                Surface(
                                                    shape = RoundedCornerShape(4.dp),
                                                    color = if (passed) MaterialTheme.colorScheme.surface.copy(alpha = 0.65f) else MaterialTheme.colorScheme.primaryContainer
                                                ) {
                                                    Text(
                                                        text = if (passed) "пройден" else "осталось $remainingDays дн.",
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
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
private fun SectionBlock(visible: Boolean, animMode: AnimationMode, content: @Composable () -> Unit) {
    if (animMode == AnimationMode.OFF) {
        if (visible) content()
    } else {
        AnimatedVisibility(
            visible = visible,
            enter = expandVertically(tween(animMode.durationMs, easing = FastOutSlowInEasing)) + fadeIn(tween(animMode.durationMs)),
            exit = shrinkVertically(tween((animMode.durationMs * 0.85f).toInt(), easing = FastOutSlowInEasing)) + fadeOut(tween((animMode.durationMs * 0.85f).toInt()))
        ) { content() }
    }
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
                .clip(RoundedCornerShape(8.dp))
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
                Icon(Icons.Default.DateRange, label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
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
private fun MultiPeriodSummaryCard(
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

    val cardTitleStyle = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp * cardScale)
    val bannerTitleStyle = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale, lineHeight = 16.sp * cardScale)
    val bannerSubStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale, lineHeight = 15.sp * cardScale)
    val periodLabelStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale)
    val periodDateStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp * cardScale, lineHeight = 16.sp * cardScale)
    val badgeStyle = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale)

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(if (compact) 10.dp else 12.dp),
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
                    shape = RoundedCornerShape(8.dp),
                    color = if (nextMilestone == null) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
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
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = nextMilestone.title,
                                    style = bannerSubStyle,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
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
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = (6.dp * cardScale).coerceAtLeast(6.dp)),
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
                                Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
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
    Surface(modifier = modifier, shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
