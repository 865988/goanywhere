package com.wei.goanywhere.core.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

sealed interface UpdateCheckResult {
    data class NewVersion(val latestVersion: String, val releaseUrl: String) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data class Failed(val message: String) : UpdateCheckResult
}

object AppUpdateChecker {

    private const val RELEASES_API_URL =
        "https://api.github.com/repos/865988/goanywhere/releases?per_page=10"
    const val RELEASES_PAGE_URL =
        "https://github.com/865988/goanywhere/releases"

    private val VERSION_REGEX = Regex("""v?(\d+\.\d+(?:\.\d+)?)""")

    suspend fun checkForUpdate(currentVersion: String): UpdateCheckResult = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(RELEASES_API_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "GoAnywhere-Android")
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                return@withContext UpdateCheckResult.Failed("HTTP $code")
            }
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            evaluateReleasesJson(currentVersion, body)
        } catch (e: Exception) {
            AppLogger.e("Check update failed", e)
            UpdateCheckResult.Failed(e.message ?: "网络异常")
        } finally {
            connection?.disconnect()
        }
    }

    internal fun evaluateReleasesJson(currentVersion: String, jsonBody: String): UpdateCheckResult {
        val array = runCatching { JSONArray(jsonBody) }.getOrNull()
            ?: return UpdateCheckResult.Failed("解析响应失败")

        var bestVersion: String? = null
        var bestUrl: String = RELEASES_PAGE_URL

        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            if (item.optBoolean("draft", false)) continue
            val tagName = item.optString("tag_name", "")
            val title = item.optString("name", "")
            val htmlUrl = item.optString("html_url", "").ifBlank { RELEASES_PAGE_URL }

            val extracted = extractVersion(tagName) ?: extractVersion(title) ?: continue
            if (bestVersion == null || compareVersions(extracted, bestVersion) > 0) {
                bestVersion = extracted
                bestUrl = htmlUrl
            }
        }

        if (bestVersion != null && compareVersions(bestVersion, currentVersion) > 0) {
            return UpdateCheckResult.NewVersion(latestVersion = bestVersion, releaseUrl = bestUrl)
        }
        return UpdateCheckResult.UpToDate
    }

    internal fun extractVersion(text: String): String? =
        VERSION_REGEX.find(text)?.groupValues?.getOrNull(1)

    internal fun compareVersions(v1: String, v2: String): Int {
        val p1 = v1.trim().removePrefix("v").split('.').map { it.toIntOrNull() ?: 0 }
        val p2 = v2.trim().removePrefix("v").split('.').map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(p1.size, p2.size)
        for (i in 0 until maxLen) {
            val a = p1.getOrElse(i) { 0 }
            val b = p2.getOrElse(i) { 0 }
            if (a != b) return a.compareTo(b)
        }
        return 0
    }
}
