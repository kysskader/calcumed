package by.med.vncalculator

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal fun normalizeGrayscaleIllumination(gray: IntArray, w: Int, h: Int): IntArray {
    if (w <= 0 || h <= 0 || gray.size != w * h) return gray
    val stride = w + 1
    val integral = LongArray(stride * (h + 1))
    for (y in 0 until h) {
        var rowSum = 0L
        val rowOff = y * w
        val intRow = (y + 1) * stride
        val prevIntRow = y * stride
        for (x in 0 until w) {
            rowSum += gray[rowOff + x]
            integral[intRow + x + 1] = integral[prevIntRow + x + 1] + rowSum
        }
    }

    val radius = max(18, min(w, h) / 24)
    val out = IntArray(w * h)
    for (y in 0 until h) {
        val y0 = (y - radius).coerceAtLeast(0)
        val y1 = (y + radius).coerceAtMost(h - 1)
        val topOff = y0 * stride
        val botOff = (y1 + 1) * stride
        val rowOff = y * w
        for (x in 0 until w) {
            val x0 = (x - radius).coerceAtLeast(0)
            val x1 = (x + radius).coerceAtMost(w - 1)
            val count = (x1 - x0 + 1) * (y1 - y0 + 1)
            val sum = integral[botOff + x1 + 1] - integral[topOff + x1 + 1] -
                integral[botOff + x0] + integral[topOff + x0]
            val localMean = (sum.toFloat() / count.coerceAtLeast(1)).coerceAtLeast(1f)
            val ratio = gray[rowOff + x].toFloat() / localMean
            // Normalize shadowed/thermal paper to white while preserving tiny 1–2px decimal dots
            out[rowOff + x] = (((ratio - 0.55f) / (0.98f - 0.55f)) * 255f).toInt().coerceIn(0, 255)
        }
    }
    return out
}

internal fun rotateBitmap90(src: Bitmap): Bitmap {
    val m = Matrix().apply { postRotate(90f) }
    return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
}

@Composable
fun OcrCropDialog(
    bitmap: Bitmap,
    queuedPages: List<Bitmap> = emptyList(),
    onAddPageCamera: (Bitmap) -> Unit = {},
    onAddPageGallery: (Bitmap) -> Unit = {},
    onRemoveQueuedPage: (Int) -> Unit = {},
    onRotate: () -> Unit,
    onPickGallery: () -> Unit,
    onCancel: () -> Unit,
    onRecognize: (Bitmap) -> Unit
) {
    // Normalized crop rect [0..1] in ACTUAL IMAGE coordinates (independent of letterbox padding)
    var left by remember(bitmap) { mutableFloatStateOf(0.03f) }
    var top by remember(bitmap) { mutableFloatStateOf(0.03f) }
    var right by remember(bitmap) { mutableFloatStateOf(0.97f) }
    var bottom by remember(bitmap) { mutableFloatStateOf(0.97f) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var activeHandle by remember { mutableIntStateOf(0) } // 1=LT, 2=RT, 3=LB, 4=RB, 5=move

    BackHandler(onBack = onCancel)

    fun fittedImageRect(container: IntSize): FloatArray {
        val bmpW = bitmap.width.toFloat().coerceAtLeast(1f)
        val bmpH = bitmap.height.toFloat().coerceAtLeast(1f)
        val boxW = container.width.toFloat().coerceAtLeast(1f)
        val boxH = container.height.toFloat().coerceAtLeast(1f)
        val fitScale = min(boxW / bmpW, boxH / bmpH)
        val imgW = bmpW * fitScale
        val imgH = bmpH * fitScale
        val imgLeft = (boxW - imgW) / 2f
        val imgTop = (boxH - imgH) / 2f
        return floatArrayOf(imgLeft, imgTop, imgW, imgH)
    }

    // Rendered as a true full-screen overlay (not Dialog) so system bar insets always keep bottom buttons visible
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E1612))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF18241E),
                border = BorderStroke(1.dp, Color(0xFF2D4338))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Обрежьте бланк",
                            color = Color.White,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "Уберите ФИО пациента",
                            color = Color(0xFFA5C4B0),
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            onClick = onRotate,
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF23352B),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.AutoMirrored.Filled.RotateRight,
                                    contentDescription = "Повернуть на 90°",
                                    tint = Color(0xFFE0F2E5),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Surface(
                            onClick = onPickGallery,
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF23352B),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.PhotoLibrary,
                                    contentDescription = "Из галереи",
                                    tint = Color(0xFFE0F2E5),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onSizeChanged { boxSize = it }
                    .pointerInput(boxSize, bitmap) {
                        detectDragGestures(
                            onDragStart = { pos ->
                                if (boxSize.width == 0 || boxSize.height == 0) return@detectDragGestures
                                val (imgLeft, imgTop, imgW, imgH) = fittedImageRect(boxSize)
                                val nx = (pos.x - imgLeft) / imgW
                                val ny = (pos.y - imgTop) / imgH
                                val tol = 0.09f
                                val edgeTol = 0.06f
                                activeHandle = when {
                                    abs(nx - left) < tol && abs(ny - top) < tol -> 1
                                    abs(nx - right) < tol && abs(ny - top) < tol -> 2
                                    abs(nx - left) < tol && abs(ny - bottom) < tol -> 3
                                    abs(nx - right) < tol && abs(ny - bottom) < tol -> 4
                                    abs(nx - left) < edgeTol && ny in top..bottom -> 6
                                    abs(nx - right) < edgeTol && ny in top..bottom -> 7
                                    abs(ny - top) < edgeTol && nx in left..right -> 8
                                    abs(ny - bottom) < edgeTol && nx in left..right -> 9
                                    nx in left..right && ny in top..bottom -> 5
                                    else -> 0
                                }
                            },
                            onDragEnd = { activeHandle = 0 },
                            onDrag = { change, drag ->
                                if (boxSize.width == 0 || boxSize.height == 0) return@detectDragGestures
                                change.consume()
                                val (_, _, imgW, imgH) = fittedImageRect(boxSize)
                                val dx = drag.x / imgW
                                val dy = drag.y / imgH
                                val minSpan = 0.12f
                                when (activeHandle) {
                                    1 -> {
                                        left = (left + dx).coerceIn(0f, right - minSpan)
                                        top = (top + dy).coerceIn(0f, bottom - minSpan)
                                    }
                                    2 -> {
                                        right = (right + dx).coerceIn(left + minSpan, 1f)
                                        top = (top + dy).coerceIn(0f, bottom - minSpan)
                                    }
                                    3 -> {
                                        left = (left + dx).coerceIn(0f, right - minSpan)
                                        bottom = (bottom + dy).coerceIn(top + minSpan, 1f)
                                    }
                                    4 -> {
                                        right = (right + dx).coerceIn(left + minSpan, 1f)
                                        bottom = (bottom + dy).coerceIn(top + minSpan, 1f)
                                    }
                                    6 -> left = (left + dx).coerceIn(0f, right - minSpan)
                                    7 -> right = (right + dx).coerceIn(left + minSpan, 1f)
                                    8 -> top = (top + dy).coerceIn(0f, bottom - minSpan)
                                    9 -> bottom = (bottom + dy).coerceIn(top + minSpan, 1f)
                                    5 -> {
                                        val w = right - left
                                        val h = bottom - top
                                        val nl = (left + dx).coerceIn(0f, 1f - w)
                                        val nt = (top + dy).coerceIn(0f, 1f - h)
                                        left = nl; right = nl + w
                                        top = nt; bottom = nt + h
                                    }
                                }
                            }
                        )
                    }
            ) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Снимок для обрезки",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val (imgLeft, imgTop, imgW, imgH) = fittedImageRect(IntSize(size.width.toInt(), size.height.toInt()))
                    val l = imgLeft + left * imgW
                    val t = imgTop + top * imgH
                    val r = imgLeft + right * imgW
                    val b = imgTop + bottom * imgH
                    val rectW = (r - l).coerceAtLeast(1f)
                    val rectH = (b - t).coerceAtLeast(1f)

                    val shade = Color(0xA609100C)
                    drawRect(shade, Offset(imgLeft, imgTop), Size(imgW, (t - imgTop).coerceAtLeast(0f)))
                    drawRect(shade, Offset(imgLeft, b), Size(imgW, (imgTop + imgH - b).coerceAtLeast(0f)))
                    drawRect(shade, Offset(imgLeft, t), Size((l - imgLeft).coerceAtLeast(0f), rectH))
                    drawRect(shade, Offset(r, t), Size((imgLeft + imgW - r).coerceAtLeast(0f), rectH))

                    // Subtle 3x3 alignment grid
                    val gridStroke = 0.8.dp.toPx()
                    val gridColor = Color.White.copy(alpha = if (activeHandle != 0) 0.26f else 0.12f)
                    for (i in 1..2) {
                        val gx = l + rectW * (i / 3f)
                        val gy = t + rectH * (i / 3f)
                        drawLine(gridColor, Offset(gx, t), Offset(gx, b), strokeWidth = gridStroke)
                        drawLine(gridColor, Offset(l, gy), Offset(r, gy), strokeWidth = gridStroke)
                    }

                    // Frame perimeter
                    val frameColor = Color(0xFF81C784).copy(alpha = if (activeHandle != 0) 0.95f else 0.72f)
                    drawRect(frameColor, Offset(l, t), Size(rectW, rectH), style = Stroke(width = 1.5.dp.toPx()))

                    // Stylish L-shaped corner brackets
                    val bracketLen = min(28.dp.toPx(), min(rectW, rectH) * 0.28f)
                    val bracketStroke = 4.dp.toPx()
                    val baseBracket = Color(0xFF66BB6A)
                    val activeBracket = Color(0xFFA5D6A7)

                    val cLT = if (activeHandle == 1) activeBracket else baseBracket
                    drawLine(cLT, Offset(l, t), Offset(l + bracketLen, t), strokeWidth = bracketStroke, cap = StrokeCap.Round)
                    drawLine(cLT, Offset(l, t), Offset(l, t + bracketLen), strokeWidth = bracketStroke, cap = StrokeCap.Round)

                    val cRT = if (activeHandle == 2) activeBracket else baseBracket
                    drawLine(cRT, Offset(r, t), Offset(r - bracketLen, t), strokeWidth = bracketStroke, cap = StrokeCap.Round)
                    drawLine(cRT, Offset(r, t), Offset(r, t + bracketLen), strokeWidth = bracketStroke, cap = StrokeCap.Round)

                    val cLB = if (activeHandle == 3) activeBracket else baseBracket
                    drawLine(cLB, Offset(l, b), Offset(l + bracketLen, b), strokeWidth = bracketStroke, cap = StrokeCap.Round)
                    drawLine(cLB, Offset(l, b), Offset(l, b - bracketLen), strokeWidth = bracketStroke, cap = StrokeCap.Round)

                    val cRB = if (activeHandle == 4) activeBracket else baseBracket
                    drawLine(cRB, Offset(r, b), Offset(r - bracketLen, b), strokeWidth = bracketStroke, cap = StrokeCap.Round)
                    drawLine(cRB, Offset(r, b), Offset(r, b - bracketLen), strokeWidth = bracketStroke, cap = StrokeCap.Round)

                    // Subtle edge-center grip pills
                    val pillStroke = 3.dp.toPx()
                    val basePill = Color(0xFF81C784).copy(alpha = 0.85f)
                    val midX = (l + r) / 2f
                    val midY = (t + b) / 2f
                    val pillH = min(22.dp.toPx(), rectH * 0.22f)
                    val pillW = min(22.dp.toPx(), rectW * 0.22f)

                    drawLine(if (activeHandle == 6) activeBracket else basePill, Offset(l, midY - pillH / 2f), Offset(l, midY + pillH / 2f), strokeWidth = pillStroke, cap = StrokeCap.Round)
                    drawLine(if (activeHandle == 7) activeBracket else basePill, Offset(r, midY - pillH / 2f), Offset(r, midY + pillH / 2f), strokeWidth = pillStroke, cap = StrokeCap.Round)
                    drawLine(if (activeHandle == 8) activeBracket else basePill, Offset(midX - pillW / 2f, t), Offset(midX + pillW / 2f, t), strokeWidth = pillStroke, cap = StrokeCap.Round)
                    drawLine(if (activeHandle == 9) activeBracket else basePill, Offset(midX - pillW / 2f, b), Offset(midX + pillW / 2f, b), strokeWidth = pillStroke, cap = StrokeCap.Round)
                }
            }

            fun cropCurrent(): Bitmap {
                val x = (left * bitmap.width).toInt().coerceIn(0, bitmap.width - 1)
                val y = (top * bitmap.height).toInt().coerceIn(0, bitmap.height - 1)
                val w = ((right - left) * bitmap.width).toInt().coerceIn(1, bitmap.width - x)
                val h = ((bottom - top) * bitmap.height).toInt().coerceIn(1, bitmap.height - y)
                return Bitmap.createBitmap(bitmap, x, y, w, h)
            }

            if (queuedPages.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    itemsIndexed(queuedPages) { idx, page ->
                        Box(modifier = Modifier.size(width = 44.dp, height = 52.dp)) {
                            Image(
                                bitmap = page.asImageBitmap(),
                                contentDescription = "Страница ${idx + 1}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Surface(
                                color = Color(0xCC0E1612),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier.align(Alignment.BottomStart).padding(2.dp)
                            ) {
                                Text(
                                    "${idx + 1}",
                                    color = Color(0xFFA5D6A7),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                            Surface(
                                onClick = { onRemoveQueuedPage(idx) },
                                color = Color(0xCC1B1F1C),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.align(Alignment.TopEnd).size(18.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Убрать страницу",
                                        tint = Color.White,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }
                    item {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF1F3626),
                            border = BorderStroke(1.dp, Color(0xFF66BB6A))
                        ) {
                            Text(
                                "Текущая (#${queuedPages.size + 1})",
                                color = Color(0xFFA5D6A7),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            var addMenuOpen by remember { mutableStateOf(false) }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.weight(0.85f).height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color(0xFF3E5A4B)),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Text("Отмена", color = Color(0xFFE0F2E5), maxLines = 1)
                }
                Box(modifier = Modifier.weight(0.95f)) {
                    OutlinedButton(
                        onClick = { addMenuOpen = true },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0xFF66BB6A)),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text("+ Стр.", color = Color(0xFFA5D6A7), fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                    DropdownMenu(
                        expanded = addMenuOpen,
                        onDismissRequest = { addMenuOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Камера") },
                            leadingIcon = { Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                addMenuOpen = false
                                onAddPageCamera(cropCurrent())
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Галерея") },
                            leadingIcon = { Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                addMenuOpen = false
                                onAddPageGallery(cropCurrent())
                            }
                        )
                    }
                }
                Button(
                    onClick = { onRecognize(cropCurrent()) },
                    modifier = Modifier.weight(1.35f).height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF2E7D32),
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        if (queuedPages.isEmpty()) "Распознать" else "Распознать (${queuedPages.size + 1})",
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun OcrResultDialog(
    parseResult: OcrParseResult,
    sharedIndicatorsState: SharedIndicatorsState,
    doseCalcState: DoseCalculatorUiState,
    cardScale: Float,
    onRescanCamera: () -> Unit,
    onPickGallery: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val primary = MaterialTheme.colorScheme.primary

    val editableFields = remember(parseResult) {
        mutableStateListOf<OcrLabField>().apply { addAll(parseResult.fields) }
    }
    var anonymizeEnabled by remember(parseResult) { mutableStateOf(true) }
    val displayedRaw = remember(parseResult.rawText, anonymizeEnabled) {
        if (anonymizeEnabled) anonymizeOcrText(parseResult.rawText) else parseResult.rawText
    }
    var rawTextField by remember(displayedRaw) { mutableStateOf(TextFieldValue(displayedRaw)) }
    val computedSummary = remember(displayedRaw) { summarizeDischargeForAnamnesis(displayedRaw) }
    var summaryTextField by remember(computedSummary) { mutableStateOf(TextFieldValue(computedSummary)) }
    var selectedTab by remember(parseResult) { mutableIntStateOf(if (parseResult.isLabSlip) 0 else 2) }
    var isEditingText by remember(parseResult, selectedTab) { mutableStateOf(false) }

    fun activeFragment(tfv: TextFieldValue): Pair<String, Boolean> {
        val sel = tfv.selection
        if (!sel.collapsed) {
            val start = sel.min.coerceIn(0, tfv.text.length)
            val end = sel.max.coerceIn(start, tfv.text.length)
            val part = tfv.text.substring(start, end).trim()
            if (part.isNotEmpty()) return part to true
        }
        return tfv.text to false
    }

    fun sendToPcOrCopy(label: String, text: String) {
        if (AppSettings.pcBridgeCode.length >= 4) {
            PcBridgeClient.sendText(context, text, source = "ocr") { ok, err ->
                if (ok) {
                    Toast.makeText(context, "Отправлено на ПК", Toast.LENGTH_SHORT).show()
                } else {
                    copyToClipboardAndMaybeBridge(context, label, text, "Мост недоступен (${err ?: "ошибка"}) — скопировано")
                }
            }
        } else {
            copyToClipboardAndMaybeBridge(context, label, text, "Скопировано (Мост не подключён)")
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            "Результат",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp * cardScale,
                            color = primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (parseResult.engineNote.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            ) {
                                Text(
                                    parseResult.engineNote,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    fontSize = 10.5.sp * cardScale,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            onClick = onPickGallery,
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = "Выбрать из галереи", modifier = Modifier.size(19.dp))
                            }
                        }
                        Surface(
                            onClick = onRescanCamera,
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.CameraAlt, contentDescription = "Сделать новый снимок", modifier = Modifier.size(19.dp))
                            }
                        }
                        Surface(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Close, contentDescription = "Закрыть", modifier = Modifier.size(19.dp))
                            }
                        }
                    }
                }

                ClinicalSegmentedTrack(
                    options = listOf("Анализы (${editableFields.size})", "Выжимка", "Текст"),
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it },
                    cardScale = cardScale
                )

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = if (anonymizeEnabled) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = if (anonymizeEnabled) primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Авто-обезличивание (ФИО, ДР, тел., №)",
                            modifier = Modifier.weight(1f),
                            fontSize = 11.5.sp * cardScale,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Switch(
                            checked = anonymizeEnabled,
                            onCheckedChange = { anonymizeEnabled = it }
                        )
                    }
                }

                if (selectedTab == 0) {
                    if (editableFields.isEmpty()) {
                        Surface(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize().padding(20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "Показатели не найдены — проверьте вкладку «Весь текст» или поверните/обрежьте фото.",
                                    fontSize = 12.5.sp * cardScale,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            itemsIndexed(editableFields, key = { _, f -> f.id }) { idx, field ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.16f),
                                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1.2f)) {
                                            Text(field.label, fontSize = 12.5.sp * cardScale, fontWeight = FontWeight.Medium)
                                            if (field.unit.isNotBlank()) {
                                                Text(field.unit, fontSize = 10.8.sp * cardScale, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        IosLabeledDecimalInputField(
                                            label = "",
                                            value = field.value,
                                            onValueChange = { nv -> editableFields[idx] = field.copy(value = nv) },
                                            cardScale = cardScale,
                                            modifier = Modifier.weight(0.85f)
                                        )
                                        IconButton(onClick = { editableFields.removeAt(idx) }) {
                                            Icon(Icons.Default.Close, contentDescription = "Убрать", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                val db = VnCalculatorEngine.medicalCalculatorsDb
                                var applied = 0
                                editableFields.forEach { f ->
                                    val clean = f.value.replace(',', '.').trim()
                                    if (clean.isBlank()) return@forEach
                                    f.sharedKeys.forEach { key ->
                                        sharedIndicatorsState.setIndicator(
                                            key = key,
                                            value = clean,
                                            source = IndicatorSource.MANUAL,
                                            db = db
                                        )
                                    }
                                    if (f.isCreatinineUmol) doseCalcState.scrText = clean
                                    if (f.sharedKeys.isNotEmpty() || f.isCreatinineUmol) applied++
                                }
                                Toast.makeText(context, "Загружено в память: $applied", Toast.LENGTH_SHORT).show()
                                onDismiss()
                            },
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("В память расчётов (${editableFields.size})", fontWeight = FontWeight.SemiBold)
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val summary = formatOcrLabSummary(editableFields)
                                    copyToClipboardAndMaybeBridge(context, "Анализы OCR", summary, "Анализы скопированы")
                                },
                                modifier = Modifier.weight(1f).height(42.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, primary.copy(alpha = 0.4f))
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Копировать", fontSize = 12.sp * cardScale)
                            }
                            OutlinedButton(
                                onClick = { sendToPcOrCopy("Анализы OCR", formatOcrLabSummary(editableFields)) },
                                modifier = Modifier.weight(1f).height(42.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, primary.copy(alpha = 0.4f))
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("На ПК", fontSize = 12.sp * cardScale)
                            }
                        }
                    }
                } else if (selectedTab == 1) {
                    if (summaryTextField.text.isBlank()) {
                        Surface(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize().padding(20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "В скане не найдены разделы выписки (даты госпитализации, диагноз, вмешательства, терапия).",
                                    fontSize = 12.5.sp * cardScale,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        val (summaryFrag, isSummarySel) = activeFragment(summaryTextField)
                        OutlinedTextField(
                            value = summaryTextField,
                            onValueChange = { summaryTextField = it },
                            readOnly = !isEditingText,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.18f),
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.18f)
                            ),
                            label = { Text("Выжимка для анамнеза (без анализов)") }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                if (isEditingText) "Режим редактирования" else "Выделите текст пальцем — клавиатура не мешает",
                                modifier = Modifier.weight(1f),
                                fontSize = 10.5.sp * cardScale,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                onClick = { isEditingText = !isEditingText },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isEditingText) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        if (isEditingText) Icons.Default.Check else Icons.Default.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = if (isEditingText) MaterialTheme.colorScheme.onPrimaryContainer else primary
                                    )
                                    Text(
                                        if (isEditingText) "Готово" else "Править",
                                        fontSize = 11.5.sp * cardScale,
                                        fontWeight = FontWeight.Medium,
                                        color = if (isEditingText) MaterialTheme.colorScheme.onPrimaryContainer else primary
                                    )
                                }
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { copyToClipboardAndMaybeBridge(context, "Выжимка OCR", summaryFrag, "Выжимка скопирована") },
                                modifier = Modifier.weight(1f).height(44.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isSummarySel) "Копир. выдел." else "Копировать", fontSize = 12.sp * cardScale, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { sendToPcOrCopy("Выжимка OCR", summaryFrag) },
                                modifier = Modifier.weight(1f).height(44.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, primary.copy(alpha = 0.4f))
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isSummarySel) "На ПК (выдел.)" else "На ПК", fontSize = 12.sp * cardScale, maxLines = 1)
                            }
                        }
                    }
                } else {
                    val (rawFrag, isRawSel) = activeFragment(rawTextField)
                    OutlinedTextField(
                        value = rawTextField,
                        onValueChange = { rawTextField = it },
                        readOnly = !isEditingText,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.18f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.18f)
                        ),
                        label = { Text("Распознанный текст") }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            if (isEditingText) "Режим редактирования" else "Выделите текст пальцем — клавиатура не мешает",
                            modifier = Modifier.weight(1f),
                            fontSize = 10.5.sp * cardScale,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            onClick = { isEditingText = !isEditingText },
                            shape = RoundedCornerShape(8.dp),
                            color = if (isEditingText) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    if (isEditingText) Icons.Default.Check else Icons.Default.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = if (isEditingText) MaterialTheme.colorScheme.onPrimaryContainer else primary
                                )
                                Text(
                                    if (isEditingText) "Готово" else "Править",
                                    fontSize = 11.5.sp * cardScale,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isEditingText) MaterialTheme.colorScheme.onPrimaryContainer else primary
                                )
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { copyToClipboardAndMaybeBridge(context, "Текст OCR", rawFrag, "Текст скопирован") },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isRawSel) "Копир. выдел." else "Копировать", fontSize = 12.sp * cardScale, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { sendToPcOrCopy("Текст OCR", rawFrag) },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, primary.copy(alpha = 0.4f))
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isRawSel) "На ПК (выдел.)" else "На ПК", fontSize = 12.sp * cardScale, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
