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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.googlecode.tesseract.android.TessBaseAPI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class HybridOcrOutput(
    val latinText: String,
    val cyrillicText: String,
    val statusNote: String = ""
)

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

object OfflineOcrEngine {
    private const val TESSDATA_VERSION = "tessdata_best_rus_v2"

    private fun ensureTessdata(context: Context): File {
        val dir = File(context.filesDir, "tessdata")
        if (!dir.exists()) dir.mkdirs()
        val marker = File(dir, ".version")
        val needsRefresh = !marker.exists() || marker.readText().trim() != TESSDATA_VERSION
        val out = File(dir, "rus.traineddata")
        if (needsRefresh || !out.exists() || out.length() < 1_000_000L) {
            context.assets.open("tessdata/rus.traineddata").use { input ->
                out.outputStream().use { output -> input.copyTo(output) }
            }
        }
        // Remove obsolete eng.traineddata from previous builds
        val oldEng = File(dir, "eng.traineddata")
        if (oldEng.exists()) runCatching { oldEng.delete() }
        if (needsRefresh) {
            runCatching { marker.writeText(TESSDATA_VERSION) }
        }
        return dir
    }

    private fun preprocessForOcr(src: Bitmap): Bitmap {
        val maxSide = max(src.width, src.height)
        val minSide = min(src.width, src.height).coerceAtLeast(1)
        val maxAllowed = if (maxSide.toFloat() / minSide >= 2.2f) 3200f else 2400f
        val scale = when {
            maxSide > maxAllowed -> maxAllowed / maxSide
            maxSide < 1000 -> min(1.5f, 2200f / maxSide.coerceAtLeast(1))
            else -> 1f
        }
        val targetW = max(1, (src.width * scale).toInt())
        val targetH = max(1, (src.height * scale).toInt())
        val scaled = if (scale != 1f) Bitmap.createScaledBitmap(src, targetW, targetH, true) else src

        val argb = IntArray(targetW * targetH)
        scaled.getPixels(argb, 0, targetW, 0, 0, targetW, targetH)
        if (scaled !== src) scaled.recycle()

        val gray = IntArray(targetW * targetH)
        for (i in argb.indices) {
            val c = argb[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            gray[i] = (r * 299 + g * 587 + b * 114) / 1000
        }
        val norm = normalizeGrayscaleIllumination(gray, targetW, targetH)
        for (i in norm.indices) {
            val v = norm[i]
            argb[i] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
        return Bitmap.createBitmap(argb, targetW, targetH, Bitmap.Config.ARGB_8888)
    }

    /**
     * Runs bundled offline Google ML Kit Text Recognition (v2) directly on the original bitmap,
     * then groups detected lines by vertical centerY into horizontal rows so multi-column
     * lab/ABG tables stay intact (`pH   7.360`, `Na+   135   mmol/L`).
     */
    private suspend fun recognizeLatinWithMlKit(bitmap: Bitmap): String =
        suspendCancellableCoroutine { cont ->
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val image = InputImage.fromBitmap(bitmap, 0)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    val lineItems = visionText.textBlocks.flatMap { block ->
                        block.lines.mapNotNull { line ->
                            val box = line.boundingBox ?: return@mapNotNull null
                            Triple(box.centerY(), box.left, box.height() to line.text.trim())
                        }
                    }.filter { it.third.second.isNotEmpty() }
                        .sortedBy { it.first }

                    val rows = mutableListOf<MutableList<Pair<Int, String>>>()
                    val rowCenters = mutableListOf<Float>()
                    for ((cy, left, heightAndText) in lineItems) {
                        val (lh, text) = heightAndText
                        val tol = max(12f, lh * 0.6f)
                        val matchIdx = rowCenters.indexOfFirst { abs(it - cy) <= tol }
                        if (matchIdx >= 0) {
                            rows[matchIdx].add(left to text)
                            rowCenters[matchIdx] = (rowCenters[matchIdx] + cy) / 2f
                        } else {
                            rows.add(mutableListOf(left to text))
                            rowCenters.add(cy.toFloat())
                        }
                    }
                    val joined = rows.joinToString("\n") { row ->
                        row.sortedBy { it.first }.joinToString("   ") { it.second }
                    }
                    recognizer.close()
                    if (cont.isActive) cont.resume(joined)
                }
                .addOnFailureListener {
                    recognizer.close()
                    if (cont.isActive) cont.resume("")
                }
        }

    private suspend fun recognizeCyrillicWithTesseract(context: Context, bitmap: Bitmap): String =
        withContext(Dispatchers.IO) {
            ensureTessdata(context)
            val prepared = preprocessForOcr(bitmap)
            val api = TessBaseAPI()
            try {
                val ok = api.init(context.filesDir.absolutePath, "rus")
                if (!ok) return@withContext ""
                api.setVariable("user_defined_dpi", "300")
                api.setVariable("preserve_interword_spaces", "1")
                api.pageSegMode = TessBaseAPI.PageSegMode.PSM_AUTO
                api.setImage(prepared)
                api.utF8Text ?: ""
            } finally {
                api.recycle()
                if (prepared !== bitmap) prepared.recycle()
            }
        }

    suspend fun recognizeHybrid(
        context: Context,
        bitmap: Bitmap
    ): HybridOcrOutput = coroutineScope {
        val mlKitDeferred = async(Dispatchers.IO) {
            try {
                recognizeLatinWithMlKit(bitmap) to null
            } catch (e: Throwable) {
                "" to (e.localizedMessage ?: e.javaClass.simpleName)
            }
        }
        val tesseractDeferred = async(Dispatchers.IO) {
            runCatching { recognizeCyrillicWithTesseract(context, bitmap) }.getOrElse { "" }
        }
        val (mlText, mlErr) = mlKitDeferred.await()
        val rusText = tesseractDeferred.await()
        val mlLines = mlText.lines().count { it.isNotBlank() }
        val rusLines = rusText.lines().count { it.isNotBlank() }
        val status = if (mlErr != null) {
            "ML Kit ошибка: $mlErr • Rus: $rusLines стр."
        } else {
            "ML Kit: $mlLines стр. • Rus: $rusLines стр."
        }
        HybridOcrOutput(
            latinText = mlText,
            cyrillicText = rusText,
            statusNote = status
        )
    }
}

internal fun rotateBitmap90(src: Bitmap): Bitmap {
    val m = Matrix().apply { postRotate(90f) }
    return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
}

@Composable
fun OcrCropDialog(
    bitmap: Bitmap,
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
            .background(Color(0xFF0E1116))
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Обрежьте рамкой (уберите ФИО)",
                    color = Color.White,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row {
                    IconButton(onClick = onRotate) {
                        Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = "Повернуть на 90°", tint = Color.White)
                    }
                    IconButton(onClick = onPickGallery) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = "Из галереи", tint = Color.White)
                    }
                }
            }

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
                                activeHandle = when {
                                    abs(nx - left) < tol && abs(ny - top) < tol -> 1
                                    abs(nx - right) < tol && abs(ny - top) < tol -> 2
                                    abs(nx - left) < tol && abs(ny - bottom) < tol -> 3
                                    abs(nx - right) < tol && abs(ny - bottom) < tol -> 4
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
                    val shade = Color(0x88000000)
                    drawRect(shade, Offset(imgLeft, imgTop), Size(imgW, (t - imgTop).coerceAtLeast(0f)))
                    drawRect(shade, Offset(imgLeft, b), Size(imgW, (imgTop + imgH - b).coerceAtLeast(0f)))
                    drawRect(shade, Offset(imgLeft, t), Size((l - imgLeft).coerceAtLeast(0f), (b - t).coerceAtLeast(0f)))
                    drawRect(shade, Offset(r, t), Size((imgLeft + imgW - r).coerceAtLeast(0f), (b - t).coerceAtLeast(0f)))
                    drawRect(Color(0xFF4FC3F7), Offset(l, t), Size((r - l).coerceAtLeast(1f), (b - t).coerceAtLeast(1f)), style = Stroke(width = 3f))
                    val hr = 14f
                    listOf(Offset(l, t), Offset(r, t), Offset(l, b), Offset(r, b)).forEach { pt ->
                        drawCircle(Color(0xFF4FC3F7), radius = hr, center = pt)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f))
                ) {
                    Text("Отмена", color = Color.White)
                }
                Button(
                    onClick = {
                        val x = (left * bitmap.width).toInt().coerceIn(0, bitmap.width - 1)
                        val y = (top * bitmap.height).toInt().coerceIn(0, bitmap.height - 1)
                        val w = ((right - left) * bitmap.width).toInt().coerceIn(1, bitmap.width - x)
                        val h = ((bottom - top) * bitmap.height).toInt().coerceIn(1, bitmap.height - y)
                        val cropped = Bitmap.createBitmap(bitmap, x, y, w, h)
                        onRecognize(cropped)
                    },
                    modifier = Modifier.weight(1.4f)
                ) {
                    Text("Распознать")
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
    var editableRawText by remember(parseResult) { mutableStateOf(parseResult.rawText) }
    var selectedTab by remember(parseResult) { mutableIntStateOf(if (parseResult.isLabSlip) 0 else 1) }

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
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Результат",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp * cardScale,
                            color = primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (parseResult.engineNote.isNotBlank()) {
                            Text(
                                parseResult.engineNote,
                                fontSize = 10.5.sp * cardScale,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row {
                        IconButton(onClick = onPickGallery) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = "Выбрать из галереи")
                        }
                        IconButton(onClick = onRescanCamera) {
                            Icon(Icons.Default.CameraAlt, contentDescription = "Сделать новый снимок")
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Закрыть")
                        }
                    }
                }

                ClinicalSegmentedTrack(
                    options = listOf("Анализы (${editableFields.size})", "Весь текст"),
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it },
                    cardScale = cardScale
                )

                if (selectedTab == 0) {
                    if (editableFields.isEmpty()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text(
                                "Показатели не найдены — проверьте вкладку «Весь текст» или поверните/обрежьте фото.",
                                fontSize = 12.5.sp * cardScale,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            itemsIndexed(editableFields, key = { _, f -> f.id }) { idx, field ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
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
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("В память расчётов (${editableFields.size})")
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val summary = formatOcrLabSummary(editableFields)
                                    copyToClipboardAndMaybeBridge(context, "Анализы OCR", summary, "Анализы скопированы")
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Копировать", fontSize = 12.sp * cardScale)
                            }
                            OutlinedButton(
                                onClick = { sendToPcOrCopy("Анализы OCR", formatOcrLabSummary(editableFields)) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("На ПК", fontSize = 12.sp * cardScale)
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = editableRawText,
                        onValueChange = { editableRawText = it },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        label = { Text("Распознанный текст") }
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { copyToClipboardAndMaybeBridge(context, "Текст OCR", editableRawText, "Текст скопирован") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Копировать", fontSize = 12.sp * cardScale)
                        }
                        OutlinedButton(
                            onClick = { sendToPcOrCopy("Текст OCR", editableRawText) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("На ПК", fontSize = 12.sp * cardScale)
                        }
                    }
                }
            }
        }
    }
}
