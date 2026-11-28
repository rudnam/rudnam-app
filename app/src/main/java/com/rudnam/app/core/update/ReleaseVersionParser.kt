package com.rudnam.app.core.update

data class GitHubReleaseUpdate(
    val versionCode: Int,
    val versionName: String,
    val downloadUrl: String
)

object ReleaseVersionParser {

    private val TAG_VERSION_REGEX = Regex("^android-(\\d+)$")
    private val TAG_NAME_JSON_REGEX = Regex(""""tag_name"\s*:\s*"([^"]+)"""")
    private val RELEASE_NAME_JSON_REGEX = Regex(""""name"\s*:\s*"([^"]+)"""")
    private val HTML_URL_JSON_REGEX = Regex(""""html_url"\s*:\s*"(https://github\.com/[^"]+/releases/tag/[^"]+)"""")
    private val DOWNLOAD_URL_JSON_REGEX = Regex(""""browser_download_url"\s*:\s*"([^"]+\.apk)"""")

    fun parseVersionCodeFromTag(tag: String): Int? {
        val match = TAG_VERSION_REGEX.matchEntire(tag.trim()) ?: return null
        return match.groupValues[1].toIntOrNull()
    }

    fun parseLatestReleaseJson(json: String, currentVersionCode: Int): GitHubReleaseUpdate? {
        val tagName = TAG_NAME_JSON_REGEX.find(json)?.groupValues?.get(1) ?: return null
        val remoteVersionCode = parseVersionCodeFromTag(tagName) ?: return null
        if (remoteVersionCode <= currentVersionCode) return null

        val rawName = RELEASE_NAME_JSON_REGEX.find(json)?.groupValues?.get(1) ?: tagName
        val versionName = rawName.removePrefix("Android ").trim().ifBlank { tagName }
        val apkUrl = DOWNLOAD_URL_JSON_REGEX.find(json)?.groupValues?.get(1)
        val htmlUrl = HTML_URL_JSON_REGEX.find(json)?.groupValues?.get(1)
            ?: "https://github.com/rudnam/rudnam-app/releases/tag/$tagName"

        return GitHubReleaseUpdate(
            versionCode = remoteVersionCode,
            versionName = versionName,
            downloadUrl = apkUrl ?: htmlUrl
        )
    }
}
