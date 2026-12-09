package by.med.vncalculator

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

const val DEFAULT_APP_TELEGRAM_URL = "https://t.me/+NG-bxFoIJYA2MjVi"
const val GITHUB_LATEST_RELEASE_API_URL = "https://api.github.com/repos/kysskader/calcumed/releases/latest"

sealed class UpdateCheckResult {
    data class UpdateAvailable(
        val currentVersion: String,
        val latestVersion: String,
        val releaseName: String,
        val releaseNotes: String,
        val telegramUrl: String
    ) : UpdateCheckResult()

    data class UpToDate(val currentVersion: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

object AppUpdater {

    fun parseVersionParts(version: String): List<Int> {
        val cleaned = version.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
        if (cleaned.isBlank()) return emptyList()
        return cleaned.split(".")
            .map { part -> part.filter { it.isDigit() }.toIntOrNull() ?: 0 }
    }

    fun isNewerVersion(latest: String, current: String): Boolean {
        val latestParts = parseVersionParts(latest)
        val currentParts = parseVersionParts(current)
        if (latestParts.isEmpty() || currentParts.isEmpty()) return false
        val maxLen = maxOf(latestParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val l = latestParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (l > c) return true
            if (l < c) return false
        }
        return false
    }

    suspend fun checkForUpdates(
        currentVersion: String,
        apiUrl: String = GITHUB_LATEST_RELEASE_API_URL,
        telegramUrl: String = DEFAULT_APP_TELEGRAM_URL
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        if (apiUrl.contains("/OWNER/") || apiUrl.contains("/REPO/")) {
            return@withContext UpdateCheckResult.Error("Не указан репозиторий GitHub в AppUpdater.kt")
        }

        runCatching {
            val connection = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Calcumed-Android/$currentVersion")
            }

            try {
                val code = connection.responseCode
                if (code !in 200..299) {
                    return@withContext UpdateCheckResult.Error("GitHub ответил кодом $code")
                }

                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val tagName = json.optString("tag_name", "").trim()
                val releaseName = json.optString("name", tagName).trim()
                val releaseNotes = json.optString("body", "").trim()

                if (tagName.isBlank()) {
                    return@withContext UpdateCheckResult.Error("Не удалось прочитать версию релиза")
                }

                if (isNewerVersion(tagName, currentVersion)) {
                    UpdateCheckResult.UpdateAvailable(
                        currentVersion = currentVersion,
                        latestVersion = tagName.removePrefix("v").removePrefix("V"),
                        releaseName = releaseName,
                        releaseNotes = releaseNotes,
                        telegramUrl = telegramUrl
                    )
                } else {
                    UpdateCheckResult.UpToDate(currentVersion = currentVersion)
                }
            } finally {
                connection.disconnect()
            }
        }.getOrElse { ex ->
            UpdateCheckResult.Error(ex.message?.takeIf { it.isNotBlank() } ?: "Ошибка проверки сети")
        }
    }

    fun openTelegramChannel(context: Context, url: String = DEFAULT_APP_TELEGRAM_URL) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            Toast.makeText(context, "Не удалось открыть Telegram", Toast.LENGTH_SHORT).show()
        }
    }
}
