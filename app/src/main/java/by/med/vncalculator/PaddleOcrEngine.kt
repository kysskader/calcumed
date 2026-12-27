package by.med.vncalculator

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.FloatBuffer
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 100% offline PaddleOCR engine running on ONNX Runtime Mobile (pure Kotlin, zero OpenCV):
 * - Detection: PP-OCRv3 mobile DBNet (`det.onnx`, 2.4 MB)
 * - Recognition: eslav_PP-OCRv5_mobile_rec (`rec.onnx`, 7.8 MB — RU + BE + UK + BG + EN + digits)
 */
object PaddleOcrEngine {
    private const val MODEL_VERSION = "paddle_eslav_v5_v1"
    private const val DET_MAX_SIDE = 960
    private const val DET_THRESHOLD = 0.30f
    private const val DET_BOX_SCORE_THRESHOLD = 0.45f
    private const val REC_MAX_WIDTH = 960

    private val DET_MEAN = floatArrayOf(0.485f, 0.456f, 0.406f)
    private val DET_STD = floatArrayOf(0.229f, 0.224f, 0.225f)

    @Volatile
    private var env: OrtEnvironment? = null

    @Volatile
    private var detSession: OrtSession? = null

    @Volatile
    private var recSession: OrtSession? = null

    @Volatile
    private var dict: List<String> = emptyList()

    @Volatile
    private var recInputHeight: Int = 48

    private data class DetBox(
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int
    ) {
        val width: Int get() = right - left
        val height: Int get() = bottom - top
        val centerY: Float get() = (top + bottom) / 2f
    }

    @Synchronized
    private fun ensureInitialized(context: Context) {
        if (detSession != null && recSession != null && dict.isNotEmpty()) return

        val dir = File(context.filesDir, "paddleocr").apply { mkdirs() }
        val marker = File(dir, ".version")
        val needsCopy = !marker.exists() || marker.readText().trim() != MODEL_VERSION

        // Clean up obsolete Tesseract models from earlier builds
        val oldTess = File(context.filesDir, "tessdata")
        if (oldTess.exists()) runCatching { oldTess.deleteRecursively() }

        for (name in listOf("det.onnx", "rec.onnx", "dict.txt")) {
            val out = File(dir, name)
            if (needsCopy || !out.exists() || out.length() == 0L) {
                context.assets.open("paddleocr/$name").use { input ->
                    out.outputStream().use { output -> input.copyTo(output) }
                }
            }
        }
        if (needsCopy) runCatching { marker.writeText(MODEL_VERSION) }

        val ortEnv = env ?: OrtEnvironment.getEnvironment().also { env = it }
        val opts = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(2)
        }
        detSession = ortEnv.createSession(File(dir, "det.onnx").absolutePath, opts)
        val rec = ortEnv.createSession(File(dir, "rec.onnx").absolutePath, opts)
        recSession = rec

        // Detect expected height from ONNX model input shape (PP-OCRv5 uses 48, v3 uses 32)
        val inInfo = rec.inputInfo.values.firstOrNull()?.info as? TensorInfo
        val hDim = inInfo?.shape?.getOrNull(2)?.toInt() ?: -1
        recInputHeight = if (hDim in 24..64) hDim else 48

        dict = File(dir, "dict.txt").readLines(Charsets.UTF_8)
    }

    private fun rotateBitmap(src: Bitmap, degrees: Float): Bitmap {
        val m = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    }

    private fun sampleConfidence(bmp: Bitmap, boxes: List<DetBox>, flip180: Boolean = false): Float {
        val samples = boxes.sortedByDescending { it.width * it.height }.take(4)
        if (samples.isEmpty()) return 0f
        var sum = 0f
        var count = 0
        for (box in samples) {
            val left = box.left.coerceIn(0, bmp.width - 1)
            val top = box.top.coerceIn(0, bmp.height - 1)
            val w = (box.right - box.left).coerceAtLeast(1).coerceAtMost(bmp.width - left)
            val h = (box.bottom - box.top).coerceAtLeast(1).coerceAtMost(bmp.height - top)
            val raw = Bitmap.createBitmap(bmp, left, top, w, h)
            val crop = if (flip180) {
                rotateBitmap(raw, 180f).also { if (it !== raw) raw.recycle() }
            } else raw
            val (text, conf) = recognizeLine(crop)
            crop.recycle()
            if (text.isNotBlank()) {
                sum += conf
                count++
            }
        }
        return if (count > 0) sum / count else 0f
    }

    suspend fun recognizeBitmap(context: Context, bitmap: Bitmap): Pair<String, String> =
        withContext(Dispatchers.IO) {
            var workBitmap: Bitmap = bitmap
            try {
                ensureInitialized(context)
                var boxes = detectTextBoxes(workBitmap)
                if (boxes.isEmpty()) {
                    return@withContext "" to "PaddleOCR v5 • 0 строк"
                }

                var autoRotTag = ""
                val verticalCount = boxes.count { it.height > it.width * 1.35f }
                val horizontalCount = boxes.count { it.width > it.height * 1.35f }
                if (boxes.size >= 2 && verticalCount > horizontalCount) {
                    val rot90 = rotateBitmap(bitmap, 90f)
                    val boxes90 = detectTextBoxes(rot90)
                    val c90 = sampleConfidence(rot90, boxes90, flip180 = false)
                    val c270 = sampleConfidence(rot90, boxes90, flip180 = true)
                    if (c90 >= c270) {
                        workBitmap = rot90
                        boxes = boxes90
                        autoRotTag = " • авто 90°"
                    } else {
                        rot90.recycle()
                        val rot270 = rotateBitmap(bitmap, 270f)
                        workBitmap = rot270
                        boxes = detectTextBoxes(rot270)
                        autoRotTag = " • авто 270°"
                    }
                } else {
                    val c0 = sampleConfidence(workBitmap, boxes, flip180 = false)
                    if (c0 < 0.78f) {
                        val c180 = sampleConfidence(workBitmap, boxes, flip180 = true)
                        if (c180 > c0 + 0.08f) {
                            workBitmap = rotateBitmap(bitmap, 180f)
                            boxes = detectTextBoxes(workBitmap)
                            autoRotTag = " • авто 180°"
                        }
                    }
                }

                // Group detected boxes into horizontal rows sorted top-to-bottom, left-to-right
                val sorted = boxes.sortedBy { it.centerY }
                val rows = mutableListOf<MutableList<DetBox>>()
                val rowCenters = mutableListOf<Float>()
                for (box in sorted) {
                    val tol = max(10f, box.height * 0.6f)
                    val matchIdx = rowCenters.indexOfFirst { abs(it - box.centerY) <= tol }
                    if (matchIdx >= 0) {
                        rows[matchIdx].add(box)
                        rowCenters[matchIdx] = (rowCenters[matchIdx] + box.centerY) / 2f
                    } else {
                        rows.add(mutableListOf(box))
                        rowCenters.add(box.centerY)
                    }
                }

                val outLines = mutableListOf<String>()
                for (row in rows) {
                    val rowTexts = mutableListOf<String>()
                    for (box in row.sortedBy { it.left }) {
                        val cropW = (box.right - box.left).coerceAtLeast(1)
                        val cropH = (box.bottom - box.top).coerceAtLeast(1)
                        val cropLeft = box.left.coerceIn(0, workBitmap.width - 1)
                        val cropTop = box.top.coerceIn(0, workBitmap.height - 1)
                        val crop = Bitmap.createBitmap(
                            workBitmap,
                            cropLeft,
                            cropTop,
                            cropW.coerceAtMost(workBitmap.width - cropLeft),
                            cropH.coerceAtMost(workBitmap.height - cropTop)
                        )
                        val (text, conf) = recognizeLine(crop)
                        crop.recycle()
                        if (text.isNotBlank() && conf >= 0.42f) {
                            rowTexts.add(text)
                        }
                    }
                    if (rowTexts.isNotEmpty()) {
                        outLines.add(rowTexts.joinToString("   "))
                    }
                }

                val fullText = outLines.joinToString("\n")
                fullText to "PaddleOCR v5 • ${outLines.size} стр.$autoRotTag"
            } catch (e: Throwable) {
                "" to "PaddleOCR ошибка: ${e.localizedMessage ?: e.javaClass.simpleName}"
            } finally {
                if (workBitmap !== bitmap) {
                    runCatching { workBitmap.recycle() }
                }
            }
        }

    private fun detectTextBoxes(src: Bitmap): List<DetBox> {
        val session = detSession ?: return emptyList()
        val ortEnv = env ?: return emptyList()

        val maxSide = max(src.width, src.height)
        val scale = if (maxSide > DET_MAX_SIDE) DET_MAX_SIDE.toFloat() / maxSide else 1f
        val detW = max(32, (((src.width * scale).roundToInt() + 16) / 32) * 32)
        val detH = max(32, (((src.height * scale).roundToInt() + 16) / 32) * 32)
        val scaled = Bitmap.createScaledBitmap(src, detW, detH, true)

        val pixels = IntArray(detW * detH)
        scaled.getPixels(pixels, 0, detW, 0, 0, detW, detH)
        scaled.recycle()

        val planeSize = detW * detH
        val tensorData = FloatArray(3 * planeSize)
        for (i in 0 until planeSize) {
            val c = pixels[i]
            val r = ((c shr 16) and 0xFF) / 255f
            val g = ((c shr 8) and 0xFF) / 255f
            val b = (c and 0xFF) / 255f
            // PaddleOCR det uses BGR order normalized with ImageNet mean/std
            tensorData[i] = (b - DET_MEAN[2]) / DET_STD[2]
            tensorData[planeSize + i] = (g - DET_MEAN[1]) / DET_STD[1]
            tensorData[2 * planeSize + i] = (r - DET_MEAN[0]) / DET_STD[0]
        }

        val inputName = session.inputNames.first()
        val shape = longArrayOf(1, 3, detH.toLong(), detW.toLong())
        val probMap: FloatArray
        val outH: Int
        val outW: Int

        OnnxTensor.createTensor(ortEnv, FloatBuffer.wrap(tensorData), shape).use { tensor ->
            session.run(mapOf(inputName to tensor)).use { result ->
                val outTensor = result[0] as OnnxTensor
                val outShape = outTensor.info.shape
                outH = outShape[2].toInt()
                outW = outShape[3].toInt()
                val buf = outTensor.floatBuffer
                probMap = FloatArray(outH * outW)
                buf.get(probMap)
            }
        }

        // Connected-components BFS to extract bounding boxes from DBNet probability map
        val visited = BooleanArray(outW * outH)
        val queue = IntArray(outW * outH)
        val boxes = mutableListOf<DetBox>()
        val scaleX = src.width.toFloat() / outW
        val scaleY = src.height.toFloat() / outH

        for (y in 0 until outH) {
            val rowOff = y * outW
            for (x in 0 until outW) {
                val startIdx = rowOff + x
                if (visited[startIdx] || probMap[startIdx] <= DET_THRESHOLD) continue

                var head = 0
                var tail = 0
                queue[tail++] = startIdx
                visited[startIdx] = true

                var minX = x; var maxX = x
                var minY = y; var maxY = y
                var scoreSum = 0f
                var count = 0

                while (head < tail) {
                    val idx = queue[head++]
                    val cy = idx / outW
                    val cx = idx - cy * outW
                    scoreSum += probMap[idx]
                    count++
                    if (cx < minX) minX = cx
                    if (cx > maxX) maxX = cx
                    if (cy < minY) minY = cy
                    if (cy > maxY) maxY = cy

                    if (cx > 0) {
                        val n = idx - 1
                        if (!visited[n] && probMap[n] > DET_THRESHOLD) { visited[n] = true; queue[tail++] = n }
                    }
                    if (cx + 1 < outW) {
                        val n = idx + 1
                        if (!visited[n] && probMap[n] > DET_THRESHOLD) { visited[n] = true; queue[tail++] = n }
                    }
                    if (cy > 0) {
                        val n = idx - outW
                        if (!visited[n] && probMap[n] > DET_THRESHOLD) { visited[n] = true; queue[tail++] = n }
                    }
                    if (cy + 1 < outH) {
                        val n = idx + outW
                        if (!visited[n] && probMap[n] > DET_THRESHOLD) { visited[n] = true; queue[tail++] = n }
                    }
                }

                val bw = maxX - minX + 1
                val bh = maxY - minY + 1
                if (bw < 5 || bh < 4 || count < 12) continue
                val meanScore = scoreSum / count
                if (meanScore < DET_BOX_SCORE_THRESHOLD) continue

                // Mild unclip padding so ascenders, descenders, and decimal dots stay inside the box
                val padX = max(2f, bh * 0.28f)
                val padY = max(2f, bh * 0.22f)
                val l = ((minX - padX) * scaleX).toInt().coerceIn(0, src.width - 1)
                val t = ((minY - padY) * scaleY).toInt().coerceIn(0, src.height - 1)
                val r = ((maxX + 1 + padX) * scaleX).toInt().coerceIn(l + 1, src.width)
                val b = ((maxY + 1 + padY) * scaleY).toInt().coerceIn(t + 1, src.height)
                boxes.add(DetBox(l, t, r, b))
            }
        }
        return boxes
    }

    private fun recognizeLine(crop: Bitmap): Pair<String, Float> {
        val session = recSession ?: return "" to 0f
        val ortEnv = env ?: return "" to 0f
        val targetH = recInputHeight
        val ratio = crop.width.toFloat() / max(1, crop.height)
        val targetW = max(16, min(REC_MAX_WIDTH, (targetH * ratio).roundToInt()))
        val resized = Bitmap.createScaledBitmap(crop, targetW, targetH, true)

        val pixels = IntArray(targetW * targetH)
        resized.getPixels(pixels, 0, targetW, 0, 0, targetW, targetH)
        resized.recycle()

        val planeSize = targetW * targetH
        val tensorData = FloatArray(3 * planeSize)
        for (i in 0 until planeSize) {
            val c = pixels[i]
            val r = ((c shr 16) and 0xFF) / 255f
            val g = ((c shr 8) and 0xFF) / 255f
            val b = (c and 0xFF) / 255f
            // PaddleOCR rec normalizes BGR to [-1, 1]
            tensorData[i] = (b - 0.5f) / 0.5f
            tensorData[planeSize + i] = (g - 0.5f) / 0.5f
            tensorData[2 * planeSize + i] = (r - 0.5f) / 0.5f
        }

        val inputName = session.inputNames.first()
        val shape = longArrayOf(1, 3, targetH.toLong(), targetW.toLong())

        return OnnxTensor.createTensor(ortEnv, FloatBuffer.wrap(tensorData), shape).use { tensor ->
            session.run(mapOf(inputName to tensor)).use { result ->
                val outTensor = result[0] as OnnxTensor
                val outShape = outTensor.info.shape
                val seqLen = outShape[1].toInt()
                val numClasses = outShape[2].toInt()
                val buf = outTensor.floatBuffer
                val logits = FloatArray(seqLen * numClasses)
                buf.get(logits)

                // CTC greedy decode (0 = blank, 1..dict.size = dict chars, dict.size+1 = space)
                val sb = StringBuilder()
                var prevIdx = -1
                var confSum = 0f
                var charCount = 0

                for (t in 0 until seqLen) {
                    val base = t * numClasses
                    var bestIdx = 0
                    var bestVal = logits[base]
                    for (c in 1 until numClasses) {
                        val v = logits[base + c]
                        if (v > bestVal) {
                            bestVal = v
                            bestIdx = c
                        }
                    }
                    if (bestIdx != 0 && bestIdx != prevIdx) {
                        val ch = when {
                            bestIdx - 1 in dict.indices -> dict[bestIdx - 1]
                            bestIdx == dict.size + 1 -> " "
                            else -> ""
                        }
                        if (ch.isNotEmpty()) {
                            sb.append(ch)
                            // If output already looks like probabilities [0..1], use directly; else sigmoid-safe clamp
                            val conf = if (bestVal in 0f..1f) bestVal else (1f / (1f + exp(-bestVal)))
                            confSum += conf
                            charCount++
                        }
                    }
                    prevIdx = bestIdx
                }
                val meanConf = if (charCount > 0) confSum / charCount else 0f
                sb.toString().trim() to meanConf
            }
        }
    }
}
