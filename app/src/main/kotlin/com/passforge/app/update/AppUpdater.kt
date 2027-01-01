package com.passforge.app.update

import com.passforge.core.crypto.PassForgeJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import java.net.HttpURLConnection
import java.net.URI

data class AppUpdateRelease(
    val tagName: String,
    val title: String,
    val publishedAt: String,
    val releaseNotes: String,
    val apkName: String,
    val apkUrl: String,
    val apkSizeBytes: Long,
    val sha256Url: String?,
    val htmlUrl: String
) {
    fun normalizedVersion(): String = tagName.trim().removePrefix("v").removePrefix("V")

    fun isNewerThan(currentVersionName: String): Boolean =
        AppUpdater.compareSemver(normalizedVersion(), currentVersionName.trim().removePrefix("v").removePrefix("V")) > 0
}

/**
 * Checks the latest Tesseract APK built from Git via GitHub Actions / Releases,
 * fetches its published SHA-256 checksum, optionally triggers a fresh GitHub Actions
 * build dispatch, and delegates installation to the browser or Obtainium so the app
 * never needs the sensitive REQUEST_INSTALL_PACKAGES permission.
 */
object AppUpdater {
    const val REPO_OWNER = "Argon360"
    const val REPO_NAME = "tesseract"
    const val WORKFLOW_FILE = "build-release.yml"
    const val REPO_PAGE_URL = "https://github.com/$REPO_OWNER/$REPO_NAME"
    const val RELEASES_PAGE_URL = "https://github.com/$REPO_OWNER/$REPO_NAME/releases"
    const val ACTIONS_PAGE_URL = "https://github.com/$REPO_OWNER/$REPO_NAME/actions"
    const val OBTAINIUM_ADD_URL = "obtainium://add/https://github.com/$REPO_OWNER/$REPO_NAME"
    const val OBTAINIUM_RELEASES_URL = "https://github.com/ImranR98/Obtainium/releases/latest"

    private const val LATEST_RELEASE_API = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
    private const val DISPATCH_API = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/actions/workflows/$WORKFLOW_FILE/dispatches"
    private const val USER_AGENT = "Tesseract-Android"

    suspend fun checkLatestRelease(): Result<AppUpdateRelease> = withContext(Dispatchers.IO) {
        runCatching {
            val json = httpGetText(LATEST_RELEASE_API, accept = "application/vnd.github+json")
            parseReleaseJson(json)
        }
    }

    suspend fun fetchSha256Checksum(release: AppUpdateRelease): Result<String?> = withContext(Dispatchers.IO) {
        runCatching {
            val shaUrl = release.sha256Url ?: return@runCatching null
            require(shaUrl.startsWith("https://", ignoreCase = true)) { "Refusing non-HTTPS checksum URL" }
            parseSha256Text(httpGetText(shaUrl, accept = "text/plain"))
        }
    }

    suspend fun triggerGitHubBuild(githubToken: String, branch: String = "main"): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmed = githubToken.trim()
                require(trimmed.isNotEmpty()) { "Enter a GitHub token with actions:write permission" }
                val conn = (URI(DISPATCH_API).toURL().openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    doOutput = true
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("Authorization", "Bearer $trimmed")
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("User-Agent", USER_AGENT)
                }
                try {
                    val safeBranch = branch.trim().ifEmpty { "main" }.replace("\"", "")
                    conn.outputStream.use { it.write("""{"ref":"$safeBranch"}""".encodeToByteArray()) }
                    val code = conn.responseCode
                    if (code !in 200..299) {
                        val errBody = (conn.errorStream ?: conn.inputStream)
                            ?.bufferedReader()?.readText().orEmpty().take(200)
                        error("GitHub Actions dispatch failed (HTTP $code): $errBody")
                    }
                } finally {
                    conn.disconnect()
                }
            }
        }

    internal fun parseReleaseJson(jsonText: String): AppUpdateRelease {
        val root = PassForgeJson.parseToJsonElement(jsonText) as? JsonObject
            ?: error("Invalid GitHub release response")
        val tagName = root.stringField("tag_name") ?: error("Release missing tag_name")
        val title = root.stringField("name").orEmpty().ifBlank { "Tesseract $tagName" }
        val publishedAt = root.stringField("published_at").orEmpty()
        val releaseNotes = root.stringField("body").orEmpty().trim()
        val htmlUrl = root.stringField("html_url").orEmpty().ifBlank { RELEASES_PAGE_URL }

        val assets = (root["assets"] as? JsonArray)
            ?.mapNotNull { it as? JsonObject }
            .orEmpty()

        val apkAsset = assets.firstOrNull { asset ->
            asset.stringField("name")?.endsWith(".apk", ignoreCase = true) == true
        } ?: error("Latest release ($tagName) has no APK asset yet — build may still be running")

        val apkName = apkAsset.stringField("name").orEmpty()
        val apkUrl = apkAsset.stringField("browser_download_url")
            ?: error("APK asset missing download URL")
        val apkSize = (apkAsset["size"] as? JsonPrimitive)?.longOrNull ?: 0L

        val shaAsset = assets.firstOrNull { asset ->
            val n = asset.stringField("name").orEmpty()
            n.equals("$apkName.sha256", ignoreCase = true) || n.endsWith(".sha256", ignoreCase = true)
        }
        val shaUrl = shaAsset?.stringField("browser_download_url")

        return AppUpdateRelease(
            tagName = tagName,
            title = title,
            publishedAt = publishedAt,
            releaseNotes = releaseNotes,
            apkName = apkName,
            apkUrl = apkUrl,
            apkSizeBytes = apkSize,
            sha256Url = shaUrl,
            htmlUrl = htmlUrl
        )
    }

    internal fun parseSha256Text(raw: String): String? {
        val token = raw.trim().split(Regex("\\s+")).firstOrNull()?.lowercase().orEmpty()
        return token.takeIf { it.length == 64 && it.all { ch -> ch in '0'..'9' || ch in 'a'..'f' } }
    }

    internal fun compareSemver(a: String, b: String): Int {
        val pa = a.split('.', '-', '+').mapNotNull { it.toIntOrNull() }
        val pb = b.split('.', '-', '+').mapNotNull { it.toIntOrNull() }
        val count = maxOf(pa.size, pb.size)
        for (i in 0 until count) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    private fun JsonObject.stringField(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull

    private fun httpGetText(urlString: String, accept: String): String {
        val conn = (URI(urlString).toURL().openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 10_000
            readTimeout = 12_000
            setRequestProperty("Accept", accept)
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val body = stream?.bufferedReader()?.readText().orEmpty()
            if (code !in 200..299) {
                error("HTTP $code from GitHub: ${body.take(180)}")
            }
            return body
        } finally {
            conn.disconnect()
        }
    }
}
