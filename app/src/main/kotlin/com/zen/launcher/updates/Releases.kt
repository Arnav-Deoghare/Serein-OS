package com.zen.launcher.updates

import org.json.JSONArray

/** One GitHub release that has an APK attached. [sha256] is null if GitHub didn't give one. */
internal data class Release(
    val version: String,
    val apkUrl: String,
    val sizeBytes: Long,
    val sha256: String?,
    val notes: String,
    val prerelease: Boolean
)

/** The highest version in GitHub's release list that has an APK, or null if there is none. */
internal fun newestRelease(json: String, includeTestBuilds: Boolean): Release? {
    val releases = JSONArray(json)
    return (0 until releases.length())
        .map { releases.getJSONObject(it) }
        .filter { !it.optBoolean("draft") && (includeTestBuilds || !it.optBoolean("prerelease")) }
        .mapNotNull { item ->
            val version = item.optString("tag_name").trim().removePrefix("v")
            val assets = item.optJSONArray("assets")
            if (version.isEmpty() || assets == null) return@mapNotNull null
            val apk = (0 until assets.length()).map { assets.getJSONObject(it) }.firstOrNull {
                it.optString("name").endsWith(".apk", ignoreCase = true) &&
                    it.optString("browser_download_url").startsWith("https://")
            } ?: return@mapNotNull null
            Release(
                version = version,
                apkUrl = apk.getString("browser_download_url"),
                sizeBytes = apk.optLong("size"),
                sha256 = apk.optString("digest").takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:"),
                notes = if (item.isNull("body")) "" else item.optString("body").trim().take(600),
                prerelease = item.optBoolean("prerelease")
            )
        }
        .maxWithOrNull { a, b -> compareVersions(a.version, b.version) }
}

/** The highest version named in GitHub's public releases feed. Test builds are the "-dev" ones. */
internal fun newestFeedVersion(feed: String, includeTestBuilds: Boolean): String? =
    Regex("""<id>tag:github\.com,2008:Repository/\d+/v?([0-9][^<\s]*)</id>""")
        .findAll(feed)
        .map { it.groupValues[1] }
        .filter { includeTestBuilds || !it.contains("-dev") }
        .maxWithOrNull { a, b -> compareVersions(a, b) }

/**
 * Compares versions such as "1.1.0-202612281200" (stable), "1.1.0-dev.202612281130" (test build)
 * and "1.1.0". The numbers before the dash decide first. If they match, the later timestamp wins,
 * and a version without a timestamp is the oldest.
 */
internal fun compareVersions(a: String, b: String): Int {
    val (numbersA, timeA) = splitVersion(a)
    val (numbersB, timeB) = splitVersion(b)
    for (i in 0 until maxOf(numbersA.size, numbersB.size)) {
        val order = numbersA.getOrElse(i) { 0L }.compareTo(numbersB.getOrElse(i) { 0L })
        if (order != 0) return order
    }
    return timeA.compareTo(timeB)
}

private fun splitVersion(version: String): Pair<List<Long>, Long> {
    val clean = version.trim().removePrefix("v")
    val numbers = clean.substringBefore('-').split('.').map { it.toLongOrNull() ?: 0L }
    val time = clean.substringAfter('-', "").split('.', '-').lastOrNull()?.toLongOrNull() ?: 0L
    return numbers to time
}
