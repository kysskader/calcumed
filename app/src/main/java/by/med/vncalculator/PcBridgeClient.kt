package by.med.vncalculator

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import org.json.JSONObject

object PcBridgeClient {
    private const val BRIDGE_URL = "https://calcumed.xyz/api/bridge.php"
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun normalizeCode(raw: String): String =
        raw.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }.take(12)

    fun sendText(
        context: Context,
        text: String,
        source: String = "manual",
        explicitCode: String? = null,
        onResult: ((Boolean, String?) -> Unit)? = null
    ) {
        val code = normalizeCode(explicitCode ?: AppSettings.pcBridgeCode)
        if (code.length < 4) {
            mainHandler.post { onResult?.invoke(false, "Укажите код комнаты с ПК (от 4 символов)") }
            return
        }
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            mainHandler.post { onResult?.invoke(false, "Текст пустой") }
            return
        }

        executor.execute {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(BRIDGE_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 8000
                    readTimeout = 8000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                }
                val payload = JSONObject()
                    .put("code", code)
                    .put("text", text)
                    .put("source", source)
                    .toString()
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(payload)
                    writer.flush()
                }
                val status = conn.responseCode
                val stream = if (status in 200..299) conn.inputStream else conn.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val ok = status in 200..299 && runCatching { JSONObject(body).optBoolean("ok", false) }.getOrDefault(false)
                val errMsg = if (ok) null else runCatching { JSONObject(body).optString("error") }
                    .getOrNull()
                    ?.takeIf { it.isNotBlank() } ?: "Ошибка сервера ($status)"

                mainHandler.post {
                    onResult?.invoke(ok, errMsg)
                }
            } catch (e: Exception) {
                mainHandler.post {
                    onResult?.invoke(false, e.localizedMessage ?: "Нет связи с сервером")
                }
            } finally {
                conn?.disconnect()
            }
        }
    }
}

fun copyToClipboardAndMaybeBridge(
    context: Context,
    label: String,
    text: String,
    toastMessage: String = "Скопировано в буфер обмена"
) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))

    val autoSend = AppSettings.pcBridgeAutoCopy && AppSettings.pcBridgeCode.length >= 4
    if (!autoSend) {
        Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
        return
    }

    PcBridgeClient.sendText(context, text, source = "copy") { ok, err ->
        val msg = if (ok) "$toastMessage и отправлено на ПК" else "$toastMessage (на ПК: ${err ?: "ошибка"})"
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun PcBridgeSendDialog(
    initialText: String = "",
    source: String = "manual",
    onDismiss: () -> Unit,
    onSentSuccess: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var code by remember { mutableStateOf(AppSettings.pcBridgeCode) }
    var text by remember { mutableStateOf(initialText) }
    var sending by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!sending) onDismiss() },
        shape = RoundedCornerShape(22.dp),
        title = {
            Text(
                text = "Отправить на ПК",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = code,
                    onValueChange = {
                        val clean = PcBridgeClient.normalizeCode(it)
                        code = clean
                        AppSettings.updatePcBridgeCode(context, clean)
                    },
                    label = { Text("Код с сайта calcumed.xyz") },
                    placeholder = { Text("Например: 482915") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Текст для отправки") },
                    placeholder = { Text("Введите или вставьте текст…") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 110.dp, max = 220.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedButton(
                        enabled = !sending,
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val clipText = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                            if (clipText.isNotBlank()) {
                                text = if (text.isBlank()) clipText else "$text\n$clipText"
                            } else {
                                Toast.makeText(context, "Буфер обмена пуст", Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Text("Вставить")
                    }
                    if (text.isNotEmpty()) {
                        TextButton(enabled = !sending, onClick = { text = "" }) {
                            Text("Очистить")
                        }
                    }
                }

                if (!errorText.isNullOrBlank()) {
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !sending, onClick = onDismiss) {
                Text("Закрыть")
            }
        },
        confirmButton = {
            Button(
                enabled = !sending,
                onClick = {
                    sending = true
                    errorText = null
                    PcBridgeClient.sendText(context, text, source = source, explicitCode = code) { ok, err ->
                        sending = false
                        if (ok) {
                            Toast.makeText(context, "Отправлено на ПК", Toast.LENGTH_SHORT).show()
                            onSentSuccess?.invoke()
                            onDismiss()
                        } else {
                            errorText = err ?: "Не удалось отправить"
                        }
                    }
                }
            ) {
                if (sending) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.width(16.dp))
                } else {
                    Text("Отправить")
                }
            }
        }
    )
}
