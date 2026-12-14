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
        val telegramUrl: String,
        val isMandatory: Boolean = false
    ) : UpdateCheckResult()

    data class UpToDate(val currentVersion: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

object AppUpdater {
    private const val PREFS_NAME = "vn_calculator_prefs"
    private const val KEY_FORCED_VERSION = "forced_update_latest_version"
    private const val KEY_FORCED_NAME = "forced_update_release_name"
    private const val KEY_FORCED_NOTES = "forced_update_release_notes"

    private val forceTagRegex = Regex("""\[FORCE\]""", RegexOption.IGNORE_CASE)
    private val minVersionRegex = Regex("""MIN_VERSION\s*[:=]\s*v?(\d+(?:\.\d+)*)""", RegexOption.IGNORE_CASE)

    fun isMandatoryRelease(releaseNotes: String, currentVersion: String): Boolean {
        if (forceTagRegex.containsMatchIn(releaseNotes)) return true
        val minMatch = minVersionRegex.find(releaseNotes) ?: return false
        val minVer = minMatch.groupValues[1]
        return isNewerVersion(minVer, currentVersion)
    }

    fun stripControlTags(releaseNotes: String): String {
        return releaseNotes
            .replace(forceTagRegex, "")
            .replace(minVersionRegex, "")
            .lines()
            .map { it.trimEnd() }
            .dropWhile { it.isBlank() }
            .dropLastWhile { it.isBlank() }
            .joinToString("\n")
            .trim()
    }

    fun saveMandatoryUpdate(context: Context, update: UpdateCheckResult.UpdateAvailable) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FORCED_VERSION, update.latestVersion)
            .putString(KEY_FORCED_NAME, update.releaseName)
            .putString(KEY_FORCED_NOTES, update.releaseNotes)
            .apply()
    }

    fun clearMandatoryUpdate(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_FORCED_VERSION)
            .remove(KEY_FORCED_NAME)
            .remove(KEY_FORCED_NOTES)
            .apply()
    }

    fun getCachedMandatoryUpdate(
        context: Context,
        currentVersion: String,
        telegramUrl: String = DEFAULT_APP_TELEGRAM_URL
    ): UpdateCheckResult.UpdateAvailable? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedVer = prefs.getString(KEY_FORCED_VERSION, null)?.trim().orEmpty()
        if (savedVer.isBlank()) return null
        if (!isNewerVersion(savedVer, currentVersion)) {
            clearMandatoryUpdate(context)
            return null
        }
        return UpdateCheckResult.UpdateAvailable(
            currentVersion = currentVersion,
            latestVersion = savedVer,
            releaseName = prefs.getString(KEY_FORCED_NAME, savedVer).orEmpty(),
            releaseNotes = prefs.getString(KEY_FORCED_NOTES, "").orEmpty(),
            telegramUrl = telegramUrl,
            isMandatory = true
        )
    }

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
                    val mandatory = isMandatoryRelease(releaseNotes, currentVersion)
                    UpdateCheckResult.UpdateAvailable(
                        currentVersion = currentVersion,
                        latestVersion = tagName.removePrefix("v").removePrefix("V"),
                        releaseName = releaseName,
                        releaseNotes = stripControlTags(releaseNotes),
                        telegramUrl = telegramUrl,
                        isMandatory = mandatory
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
