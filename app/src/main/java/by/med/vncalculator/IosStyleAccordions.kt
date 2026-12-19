package by.med.vncalculator

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
    compact: Boolean = AppSettings.compactCards,
    content: @Composable ColumnScope.() -> Unit
) {
    val titleStyle = MaterialTheme.typography.titleSmall.copy(
        fontSize = 15.sp * cardScale,
        lineHeight = 20.5.sp * cardScale
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 2.dp,
        border = BorderStroke(
            1.dp,
            if (expanded) accentColor.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            if (expanded) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(accentColor)
                )
            }
            Column(
                modifier = Modifier.weight(1f).padding(if (compact) 12.dp else 14.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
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
                            color = titleColor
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
                        Text(
                            text = trailingLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * cardScale),
                            fontWeight = FontWeight.Bold,
                            color = accentColor,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (expanded) "Свернуть" else "Развернуть",
                        tint = if (titleColor == MaterialTheme.colorScheme.error) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val bodyBlock: @Composable () -> Unit = {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                        )
                        content()
                    }
                }

                if (animMode == AnimationMode.OFF) {
                    if (expanded) bodyBlock()
                } else {
                    AnimatedVisibility(
                        visible = expanded,
                        enter = expandVertically(tween(animMode.durationMs, easing = FastOutSlowInEasing)) + fadeIn(tween(animMode.durationMs)),
                        exit = shrinkVertically(tween((animMode.durationMs * 0.85f).toInt(), easing = FastOutSlowInEasing)) + fadeOut(tween((animMode.durationMs * 0.85f).toInt()))
                    ) {
                        bodyBlock()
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
    accentColor: Color = MaterialTheme.colorScheme.primary,
    compact: Boolean = AppSettings.compactCards,
    header: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 2.dp,
        border = BorderStroke(
            1.dp,
            if (expanded) accentColor.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            if (expanded) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(accentColor)
                )
            }
            Column(
                modifier = Modifier.weight(1f).padding(if (compact) 12.dp else 14.dp),
                verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().noRippleClickable(onToggle),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
                    content = header
                )

                val bodyBlock: @Composable () -> Unit = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                        )
                        content()
                    }
                }

                if (animMode == AnimationMode.OFF) {
                    if (expanded) bodyBlock()
                } else {
                    AnimatedVisibility(
                        visible = expanded,
                        enter = expandVertically(tween(animMode.durationMs, easing = FastOutSlowInEasing)) + fadeIn(tween(animMode.durationMs)),
                        exit = shrinkVertically(tween((animMode.durationMs * 0.85f).toInt(), easing = FastOutSlowInEasing)) + fadeOut(tween((animMode.durationMs * 0.85f).toInt()))
                    ) {
                        bodyBlock()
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
    itemKey: ((T) -> Any)? = null
) {
    val accentColor = MaterialTheme.colorScheme.primary
    Surface(
        shape = RoundedCornerShape(if (nested) 16.dp else 20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = if (nested) 0.dp else 1.dp,
        shadowElevation = if (nested) 0.dp else 2.dp,
        border = BorderStroke(
            1.dp,
            if (expanded) accentColor.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            if (expanded) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(accentColor)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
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
                        imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (expanded) "Свернуть список" else "Раскрыть список",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val listBlock: @Composable () -> Unit = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = maxDropdownHeight)
                                .verticalScroll(rememberScrollState())
                        ) {
                            items.forEachIndexed { index, item ->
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

                if (animMode == AnimationMode.OFF) {
                    if (expanded) listBlock()
                } else {
                    AnimatedVisibility(
                        visible = expanded,
                        enter = expandVertically(tween(animMode.durationMs, easing = FastOutSlowInEasing)) + fadeIn(tween(animMode.durationMs)),
                        exit = shrinkVertically(tween((animMode.durationMs * 0.85f).toInt(), easing = FastOutSlowInEasing)) + fadeOut(tween((animMode.durationMs * 0.85f).toInt()))
                    ) {
                        listBlock()
                    }
                }
            }
        }
    }
}
