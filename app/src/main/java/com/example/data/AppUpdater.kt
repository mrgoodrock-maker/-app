package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(
    val versionTag: String,
    val title: String,
    val notes: String,
    val publishedDate: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: ReleaseInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String, val latestTag: String) : UpdateCheckResult
    data class NotFound(val message: String) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

object AppUpdater {
    const val GITHUB_REPO = "mrgoodrock-maker/repo"
    const val RELEASES_PAGE_URL = "https://github.com/$GITHUB_REPO/releases"
    private const val LATEST_RELEASE_API = "https://api.github.com/repos/$GITHUB_REPO/releases/latest"

    suspend fun checkLatestRelease(
        currentVersion: String = BuildConfig.VERSION_NAME,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val url = URL(LATEST_RELEASE_API)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                setRequestProperty("User-Agent", "EcoSurveyApp/$currentVersion")
            }

            val code = connection.responseCode
            when {
                code == HttpURLConnection.HTTP_OK -> {
                    val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val json = JSONObject(body)
                    val tagName = json.optString("tag_name").trim()
                    if (tagName.isEmpty()) {
                        return@withContext UpdateCheckResult.Error("GitHub Release 缺少版本標籤資訊")
                    }
                    val title = json.optString("name").trim().ifEmpty { tagName }
                    val notes = json.optString("body").trim().ifEmpty { "此版本未填寫詳細更新說明。" }
                    val publishedDate = json.optString("published_at").take(10)
                    val htmlUrl = json.optString("html_url").trim()
                        .takeIf { it.startsWith("https://") }
                        ?: RELEASES_PAGE_URL

                    var apkUrl: String? = null
                    val assets = json.optJSONArray("assets")
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.optJSONObject(i) ?: continue
                            val assetName = asset.optString("name").lowercase()
                            val downloadUrl = asset.optString("browser_download_url").trim()
                            if (assetName.endsWith(".apk") && downloadUrl.startsWith("https://")) {
                                apkUrl = downloadUrl
                                break
                            }
                        }
                    }

                    val release = ReleaseInfo(
                        versionTag = tagName,
                        title = title,
                        notes = notes,
                        publishedDate = publishedDate,
                        htmlUrl = htmlUrl,
                        apkDownloadUrl = apkUrl,
                    )

                    if (compareVersions(tagName, currentVersion) > 0) {
                        UpdateCheckResult.UpdateAvailable(release)
                    } else {
                        UpdateCheckResult.UpToDate(currentVersion, tagName)
                    }
                }
                code == HttpURLConnection.HTTP_NOT_FOUND -> {
                    UpdateCheckResult.NotFound(
                        "目前找不到已發布的 GitHub Release。請確認儲存庫已設為公開並建立至少一筆 Release，或直接點「前往 Releases」查看。"
                    )
                }
                code == 403 -> {
                    UpdateCheckResult.Error("GitHub API 查詢次數已達上限，請稍後再試或直接前往 Releases 頁面查看。")
                }
                else -> {
                    UpdateCheckResult.Error("無法取得版本資訊（HTTP $code），請稍後再試。")
                }
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error("檢查更新失敗：${e.localizedMessage ?: "請確認網路連線"}")
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Opens an HTTPS URL in the user's browser so APK downloads stay fully compliant
     * without requiring REQUEST_INSTALL_PACKAGES or dynamic code loading.
     */
    fun openDownloadPage(context: Context, rawUrl: String): Boolean {
        val safeUrl = rawUrl.trim()
        if (!safeUrl.startsWith("https://")) return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.isSuccess
    }

    /**
     * Compares version strings like "v1.2.0" and "1.1.0".
     * Returns > 0 if [remote] is newer than [local], 0 if equal, < 0 if older.
     */
    internal fun compareVersions(remote: String, local: String): Int {
        fun parseParts(raw: String): List<Int> {
            val cleaned = raw.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .substringBefore('+')
            return cleaned.split('.').map { part ->
                part.filter { it.isDigit() }.toIntOrNull() ?: 0
            }.ifEmpty { listOf(0) }
        }

        val r = parseParts(remote)
        val l = parseParts(local)
        val maxLen = maxOf(r.size, l.size)
        for (i in 0 until maxLen) {
            val rv = r.getOrElse(i) { 0 }
            val lv = l.getOrElse(i) { 0 }
            if (rv != lv) return rv.compareTo(lv)
        }
        return 0
    }
}
