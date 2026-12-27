package by.med.vncalculator

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class ClinicalGroupPosition {
    SINGLE, FIRST, MIDDLE, LAST;

    fun shape(radius: Dp = 16.dp): RoundedCornerShape = when (this) {
        SINGLE -> RoundedCornerShape(radius)
        FIRST -> RoundedCornerShape(topStart = radius, topEnd = radius, bottomStart = 0.dp, bottomEnd = 0.dp)
        MIDDLE -> RoundedCornerShape(0.dp)
        LAST -> RoundedCornerShape(topStart = 0.dp, topEnd = 0.dp, bottomStart = radius, bottomEnd = radius)
    }

    companion object {
        fun of(index: Int, totalCount: Int): ClinicalGroupPosition = when {
            totalCount <= 1 -> SINGLE
            index <= 0 -> FIRST
            index >= totalCount - 1 -> LAST
            else -> MIDDLE
        }
    }
}

@Composable
fun rememberClinicalRowContainerColor(
    active: Boolean,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    animMode: AnimationMode = AppSettings.animationMode
): Color {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val target = if (active) {
        lerp(MaterialTheme.colorScheme.surface, accentColor, if (isDark) 0.08f else 0.035f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val animated by animateColorAsState(
        targetValue = target,
        animationSpec = if (animMode == AnimationMode.OFF) snap() else tween(animMode.durationMs, easing = FastOutSlowInEasing),
        label = "clinical_row_bg"
    )
    return animated
}

fun Modifier.clinicalGroupBorder(
    position: ClinicalGroupPosition,
    outerBorderColor: Color,
    dividerColor: Color,
    cornerRadius: Dp = 16.dp
): Modifier = if (position == ClinicalGroupPosition.SINGLE) {
    this
} else {
    this.drawWithContent {
        drawContent()
        val strokePx = 1.dp.toPx()
        val half = strokePx * 0.5f
        val r = (cornerRadius.toPx() - half).coerceAtLeast(0f)
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = strokePx)
        val dividerPx = 0.5.dp.toPx()
        when (position) {
            ClinicalGroupPosition.FIRST -> {
                val path = Path().apply {
                    moveTo(half, h)
                    arcTo(Rect(half, half, half + 2f * r, half + 2f * r), 180f, 90f, false)
                    arcTo(Rect(w - half - 2f * r, half, w - half, half + 2f * r), 270f, 90f, false)
                    lineTo(w - half, h)
                }
                drawPath(path = path, color = outerBorderColor, style = stroke)
                drawLine(dividerColor, Offset(strokePx, h - dividerPx * 0.5f), Offset(w - strokePx, h - dividerPx * 0.5f), strokeWidth = dividerPx)
            }
            ClinicalGroupPosition.MIDDLE -> {
                drawLine(outerBorderColor, Offset(half, 0f), Offset(half, h), strokeWidth = strokePx)
                drawLine(outerBorderColor, Offset(w - half, 0f), Offset(w - half, h), strokeWidth = strokePx)
                drawLine(dividerColor, Offset(strokePx, h - dividerPx * 0.5f), Offset(w - strokePx, h - dividerPx * 0.5f), strokeWidth = dividerPx)
            }
            ClinicalGroupPosition.LAST -> {
                val path = Path().apply {
                    moveTo(w - half, 0f)
                    arcTo(Rect(w - half - 2f * r, h - half - 2f * r, w - half, h - half), 0f, 90f, false)
                    arcTo(Rect(half, h - half - 2f * r, half + 2f * r, h - half), 90f, 90f, false)
                    lineTo(half, 0f)
                }
                drawPath(path = path, color = outerBorderColor, style = stroke)
            }
            ClinicalGroupPosition.SINGLE -> Unit
        }
    }
}

@Composable
fun ClinicalSheetSurface(
    modifier: Modifier = Modifier,
    groupPosition: ClinicalGroupPosition = ClinicalGroupPosition.SINGLE,
    highlighted: Boolean = false,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    animMode: AnimationMode = AppSettings.animationMode,
    groupBottomSpacing: Dp = 0.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val bottomGap = if (groupPosition == ClinicalGroupPosition.SINGLE || groupPosition == ClinicalGroupPosition.LAST) {
        groupBottomSpacing
    } else {
        0.dp
    }
    val shape = groupPosition.shape(16.dp)
    val bgColor = rememberClinicalRowContainerColor(highlighted, accentColor, animMode)
    val borderColor = rememberIosCardBorderColor(highlighted, accentColor, animMode)
    val outerColor = MaterialTheme.colorScheme.outlineVariant
    val dividerColor = outerColor.copy(alpha = 0.8f)

    Surface(
        shape = shape,
        color = bgColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = if (groupPosition == ClinicalGroupPosition.SINGLE) BorderStroke(1.dp, borderColor) else null,
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = bottomGap)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clinicalGroupBorder(groupPosition, outerColor, dividerColor)
                .let { if (onClick != null) it.clickable(onClick = onClick) else it }
        ) {
            content()
        }
    }
}

@Composable
fun ClinicalSegmentedTrack(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    cardScale: Float = AppSettings.cardFontSize.cardTextScaleFactor,
    pagerPosition: Float? = null,
    modifier: Modifier = Modifier
) {
    val count = options.size.coerceAtLeast(1)
    val clampedTarget = selectedIndex.coerceIn(0, count - 1).toFloat()
    val animatedPos by androidx.compose.animation.core.animateFloatAsState(
        targetValue = clampedTarget,
        animationSpec = if (AppSettings.animationMode == AnimationMode.OFF) {
            androidx.compose.animation.core.snap()
        } else {
            androidx.compose.animation.core.spring(
                dampingRatio = 0.85f,
                stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow
            )
        },
        label = "segmented_indicator_pos"
    )
    val activePos = (pagerPosition ?: animatedPos).coerceIn(0f, (count - 1).toFloat())

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp)
        ) {
            val gap = 3.dp
            val segmentWidth = (maxWidth - gap * (count - 1)) / count
            val indicatorOffsetX = (segmentWidth + gap) * activePos

            Surface(
                shape = RoundedCornerShape(9.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .offset(x = indicatorOffsetX)
                    .width(segmentWidth)
                    .height(38.dp)
            ) {}

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                options.forEachIndexed { idx, label ->
                    val fractionActive = (1f - kotlin.math.abs(activePos - idx)).coerceIn(0f, 1f)
                    val selected = fractionActive > 0.5f
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable { onSelect(idx) }
                            .padding(horizontal = 6.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.2.sp * cardScale),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            color = androidx.compose.ui.graphics.lerp(
                                MaterialTheme.colorScheme.onSurfaceVariant,
                                MaterialTheme.colorScheme.onSurface,
                                fractionActive
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ClinicalReadoutPanel(
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    isWarning: Boolean = false,
    headerLabel: String = "",
    statusBadge: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val statusColor = if (isWarning) MaterialTheme.colorScheme.error else accentColor
    val badgeContentColor = if (isWarning) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val hasHeader = headerLabel.isNotBlank() || !statusBadge.isNullOrBlank()
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (hasHeader) {
            MaterialTheme.colorScheme.surface
        } else {
            lerp(MaterialTheme.colorScheme.surface, statusColor, if (isDark) 0.08f else 0.035f)
        },
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (hasHeader) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(lerp(MaterialTheme.colorScheme.surface, statusColor, if (isDark) 0.12f else 0.06f))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = headerLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    if (!statusBadge.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = statusColor
                        ) {
                            Text(
                                text = statusBadge,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                fontWeight = FontWeight.Bold,
                                color = badgeContentColor,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = statusColor.copy(alpha = 0.28f))
            }
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content
            )
        }
    }
}

// Left vertical bar retired in the Precision Clinical redesign (kept as no-op for caller compatibility).
fun Modifier.iosLeftAccentBar(
    expanded: Boolean,
    accentColor: Color = Color.Unspecified,
    animMode: AnimationMode = AppSettings.animationMode
): Modifier = this

@Composable
fun rememberIosCardBorderColor(
    expanded: Boolean,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    animMode: AnimationMode = AppSettings.animationMode
): Color {
    val target = if (expanded) accentColor.copy(alpha = 0.5f)
    else MaterialTheme.colorScheme.outlineVariant
    val animated by animateColorAsState(
        targetValue = target,
        animationSpec = if (animMode == AnimationMode.OFF) snap() else tween(animMode.durationMs, easing = FastOutSlowInEasing),
        label = "ios_card_border"
    )
    return animated
}

@Composable
fun IosExpandableContent(
    visible: Boolean,
    animMode: AnimationMode = AppSettings.animationMode,
    content: @Composable () -> Unit
) {
    if (animMode == AnimationMode.OFF) {
        if (visible) content()
    } else {
        AnimatedVisibility(
            visible = visible,
            enter = expandVertically(
                animationSpec = tween(animMode.durationMs, easing = FastOutSlowInEasing),
                expandFrom = Alignment.Top
            ),
            exit = shrinkVertically(
                animationSpec = tween(animMode.durationMs, easing = FastOutSlowInEasing),
                shrinkTowards = Alignment.Top
            )
        ) {
            content()
        }
    }
}

@Composable
fun IosLabeledDecimalInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    cardScale: Float = AppSettings.cardFontSize.cardTextScaleFactor,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp * cardScale),
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(
                width = if (isFocused) 1.5.dp else 1.dp,
                color = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier.fillMaxWidth().height(44.dp)
        ) {
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp)
            ) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp * cardScale),
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 15.sp * cardScale,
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
fun IosAccordionCard(
    title: String,
    subtitle: String = "",
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    animMode: AnimationMode = AppSettings.animationMode,
    cardScale: Float = AppSettings.cardFontSize.cardTextScaleFactor,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    trailingLabel: String? = null,
    footerNote: String = "",
    compact: Boolean = AppSettings.compactCards,
    groupPosition: ClinicalGroupPosition = ClinicalGroupPosition.SINGLE,
    groupBottomSpacing: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val titleStyle = MaterialTheme.typography.titleSmall.copy(
        fontSize = 14.5.sp * cardScale,
        lineHeight = 20.sp * cardScale
    )
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (animMode == AnimationMode.OFF) snap() else tween(animMode.durationMs, easing = FastOutSlowInEasing),
        label = "ios_chevron"
    )

    ClinicalSheetSurface(
        modifier = modifier,
        groupPosition = groupPosition,
        highlighted = expanded,
        accentColor = accentColor,
        animMode = animMode,
        groupBottomSpacing = groupBottomSpacing
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (compact) 12.dp else 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().noRippleClickable(onToggle),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = title,
                        style = titleStyle,
                        fontWeight = FontWeight.Bold,
                        color = if (expanded && titleColor != MaterialTheme.colorScheme.error) accentColor else titleColor
                    )
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp * cardScale),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (!trailingLabel.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (expanded) accentColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.padding(end = 6.dp)
                    ) {
                        Text(
                            text = trailingLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp * cardScale),
                            fontWeight = FontWeight.Bold,
                            color = if (expanded) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = if (expanded) "Свернуть" else "Развернуть",
                    tint = if (expanded) accentColor else if (titleColor == MaterialTheme.colorScheme.error) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.graphicsLayer { rotationZ = chevronRotation }
                )
            }

            IosExpandableContent(visible = expanded, animMode = animMode) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                    )
                    content()
                    if (footerNote.isNotBlank()) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        Text(
                            text = footerNote,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp * cardScale,
                                lineHeight = 15.sp * cardScale
                            ),
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun IosAccordionCardCustomHeader(
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    animMode: AnimationMode = AppSettings.animationMode,
    cardScale: Float = AppSettings.cardFontSize.cardTextScaleFactor,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    footerNote: String = "",
    compact: Boolean = AppSettings.compactCards,
    groupPosition: ClinicalGroupPosition = ClinicalGroupPosition.SINGLE,
    groupBottomSpacing: Dp = 0.dp,
    header: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    ClinicalSheetSurface(
        modifier = modifier,
        groupPosition = groupPosition,
        highlighted = expanded,
        accentColor = accentColor,
        animMode = animMode,
        groupBottomSpacing = groupBottomSpacing
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (compact) 12.dp else 14.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().noRippleClickable(onToggle),
                verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
                content = header
            )

            IosExpandableContent(visible = expanded, animMode = animMode) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = if (compact) 7.dp else 9.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                    )
                    content()
                    if (footerNote.isNotBlank()) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        Text(
                            text = footerNote,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp * cardScale,
                                lineHeight = 15.sp * cardScale
                            ),
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun <T> IosInlineDropdownSelector(
    items: List<T>,
    selectedItem: T?,
    itemLabel: (T) -> String,
    onSelect: (T) -> Unit,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Выберите...",
    nested: Boolean = false,
    maxDropdownHeight: Dp = 260.dp,
    animMode: AnimationMode = AppSettings.animationMode,
    cardScale: Float = AppSettings.cardFontSize.cardTextScaleFactor,
    itemKey: ((T) -> Any)? = null,
    searchable: Boolean = false
) {
    val accentColor = MaterialTheme.colorScheme.primary
    val borderColor = rememberIosCardBorderColor(expanded, accentColor, animMode)
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (animMode == AnimationMode.OFF) snap() else tween(animMode.durationMs, easing = FastOutSlowInEasing),
        label = "ios_dropdown_chevron"
    )
    var searchQuery by remember { mutableStateOf("") }
    LaunchedEffect(expanded) {
        if (!expanded) searchQuery = ""
    }
    val filteredItems = remember(items, searchQuery, searchable) {
        if (!searchable || searchQuery.isBlank()) items
        else {
            val q = searchQuery.trim().lowercase()
            items.filter { itemLabel(it).lowercase().contains(q) }
        }
    }

    Surface(
        shape = RoundedCornerShape(if (nested) 12.dp else 14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .noRippleClickable { onExpandedChange(!expanded) }
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = selectedItem?.let(itemLabel) ?: placeholder,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp * cardScale,
                        lineHeight = 19.sp * cardScale
                    ),
                    fontWeight = if (selectedItem != null) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selectedItem != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = if (expanded) "Свернуть список" else "Раскрыть список",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.graphicsLayer { rotationZ = chevronRotation }
                )
            }

            IosExpandableContent(visible = expanded, animMode = animMode) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                    )
                    if (searchable) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                                .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(9.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Поиск...",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp * cardScale),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 13.sp * cardScale,
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Очистить",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp).clickable { searchQuery = "" }
                                )
                            }
                        }
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = maxDropdownHeight)
                            .verticalScroll(rememberScrollState())
                    ) {
                        if (filteredItems.isEmpty()) {
                            Text(
                                text = "Ничего не найдено",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp * cardScale),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                        filteredItems.forEachIndexed { index, item ->
                            val k = itemKey?.invoke(item) ?: index
                            key(k) {
                                if (index > 0) {
                                    HorizontalDivider(
                                        thickness = 0.5.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                    )
                                }
                                val isSelected = selectedItem == item
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (isSelected) accentColor.copy(alpha = 0.08f) else Color.Transparent)
                                        .clickable {
                                            onSelect(item)
                                            onExpandedChange(false)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = itemLabel(item),
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 13.5.sp * cardScale,
                                            lineHeight = 18.5.sp * cardScale
                                        ),
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Выбрано",
                                            tint = accentColor,
                                            modifier = Modifier.size(18.dp)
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
