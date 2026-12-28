package com.zen.launcher.updates

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import com.zen.launcher.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** Where an update currently stands. Collect [UpdateChecker.state] or [UpdateChecker.homePrompt]. */
sealed interface UpdateState {
    /** This build has no GitHub repository set (see gradle.properties), so it can't check. */
    data object NotSetUp : UpdateState
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState

    /** [prerelease]: a test build, only offered by "Check for updates" and never on Home. */
    data class Available(
        val version: String,
        val notes: String,
        val sizeBytes: Long,
        val prerelease: Boolean
    ) : UpdateState

    /** Android's "install unknown apps" page was opened. Tapping Update again carries on. */
    data class NeedsInstallPermission(val version: String) : UpdateState
    data class Downloading(val version: String, val percent: Int) : UpdateState

    /** Downloaded and handed to Android's installer. Update opens the installer again. */
    data class ReadyToInstall(val version: String) : UpdateState

    /** [version] is null when a check failed, and set when downloading or installing it failed. */
    data class Failed(val message: String, val version: String?) : UpdateState
}

/**
 * Updates from GitHub Releases, since this app isn't on the Play Store. Looks for a newer release
 * of [BuildConfig.UPDATE_REPO], downloads its APK and hands it to Android's installer, which asks
 * before installing. Android only accepts it if it was signed with the key of the installed app.
 *
 * All functions are main-thread calls that return immediately.
 */
object UpdateChecker {

    private const val TAG = "ZenUpdate"
    private const val PREFS = "updates"
    private const val KEY_DISMISSED = "dismissed_version"
    private const val RECHECK_AFTER_MS = 24 * 60 * 60 * 1000L
    private const val RETRY_AFTER_MS = 30 * 60 * 1000L

    private val repo = BuildConfig.UPDATE_REPO.trim().trim('/')
    val currentVersion: String = BuildConfig.VERSION_NAME

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var checkJob: Job? = null
    private var nextLaunchCheckAt = 0L

    /** The release that [startUpdate] installs, and its APK once it has been downloaded. */
    private var release: Release? = null
    private var downloaded: File? = null
    private var dismissedVersion: String? = null

    private val initial: UpdateState = if (repo.isEmpty()) UpdateState.NotSetUp else UpdateState.Idle
    private val _state = MutableStateFlow(initial)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val _homePrompt = MutableStateFlow<UpdateState?>(null)

    /** What Home should show, or null for nothing. */
    val homePrompt: StateFlow<UpdateState?> = _homePrompt.asStateFlow()

    /** Off in tests, so they never go online. */
    internal var checksOnLaunch = true

    /** Quiet check when Zen comes to the front. Runs once after it starts, then once a day. */
    fun checkOnLaunch(context: Context) {
        val now = SystemClock.elapsedRealtime()
        if (!checksOnLaunch || repo.isEmpty() || now < nextLaunchCheckAt) return
        // Zen can stay open for weeks, so an update that was dismissed or left halfway must not stop
        // it from finding newer ones.
        if (_state.value is UpdateState.Checking || _state.value is UpdateState.Downloading) return
        nextLaunchCheckAt = now + RECHECK_AFTER_MS
        check(context.applicationContext, manual = false)
    }

    /** "Check for updates" in Settings. Also offers test builds and versions the user dismissed. */
    fun checkNow(context: Context) {
        if (repo.isEmpty() || _state.value is UpdateState.Downloading) return
        check(context.applicationContext, manual = true)
    }

    /** Downloads the update and opens the installer, or picks up from wherever it stopped. */
    fun startUpdate(context: Context) {
        val target = release ?: return
        if (_state.value is UpdateState.Downloading || _state.value is UpdateState.Checking) return
        val app = context.applicationContext
        if (target.version == dismissedVersion) saveDismissed(app, null)

        if (!app.packageManager.canRequestPackageInstalls()) {
            val page = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${app.packageName}")
            )
            if (open(app, page)) {
                show(UpdateState.NeedsInstallPermission(target.version))
            } else {
                show(UpdateState.Failed("Couldn't open Android's install settings.", target.version))
            }
            return
        }

        downloaded?.takeIf { it.exists() }?.let {
            install(app, target, it)
            return
        }

        show(UpdateState.Downloading(target.version, 0))
        scope.launch {
            try {
                val apk = withContext(Dispatchers.IO) { download(app, target) }
                downloaded = apk
                install(app, target, apk)
            } catch (e: IOException) {
                Log.w(TAG, "Download failed", e)
                show(UpdateState.Failed("The download didn't finish. Check the internet connection and try again.", target.version))
            }
        }
    }

    /** "Not now": hides this version on Home for good. A newer version shows again. */
    fun dismiss(context: Context) {
        saveDismissed(context.applicationContext, release?.version ?: return)
        show(_state.value)
    }

    // ---------------------------------------------------------------- checking

    private fun check(app: Context, manual: Boolean) {
        checkJob?.cancel()
        show(UpdateState.Checking)
        checkJob = scope.launch {
            try {
                val newest = withContext(Dispatchers.IO) {
                    dismissedVersion = prefs(app).getString(KEY_DISMISSED, null)
                    findNewest(includeTestBuilds = manual)
                }
                if (newest != null && compareVersions(newest.version, currentVersion) > 0) {
                    if (newest != release) downloaded = null
                    release = newest
                    show(UpdateState.Available(newest.version, newest.notes, newest.sizeBytes, newest.prerelease))
                } else {
                    release = null
                    downloaded = null
                    withContext(Dispatchers.IO) { updatesDir(app).deleteRecursively() }
                    show(UpdateState.UpToDate)
                }
            } catch (e: CheckException) {
                checkFailed(manual, e.message!!)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Log.w(TAG, "Check failed", e)
                checkFailed(manual, "Couldn't reach GitHub. Check the internet connection and try again.")
            }
        }
    }

    private fun checkFailed(manual: Boolean, message: String) {
        nextLaunchCheckAt = SystemClock.elapsedRealtime() + RETRY_AFTER_MS
        // Being offline when the app opens isn't something the user needs to hear about.
        show(if (manual) UpdateState.Failed(message, null) else UpdateState.Idle)
    }

    private class CheckException(message: String) : Exception(message)

    private fun findNewest(includeTestBuilds: Boolean): Release? {
        val connection = connect("https://api.github.com/repos/$repo/releases?per_page=20")
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        try {
            return when (val code = connection.responseCode) {
                200 -> newestRelease(connection.readText(), includeTestBuilds)
                404 -> throw CheckException("The update page wasn't found on GitHub.")
                // GitHub allows 60 checks an hour per network. After that, read the public feed.
                403, 429 -> newestFromFeed(includeTestBuilds)
                else -> throw CheckException("GitHub had a problem (error $code). Try again later.")
            }
        } finally {
            connection.disconnect()
        }
    }

    /** The feed has no file list, so the APK's address is built the way the release workflow names it. */
    private fun newestFromFeed(includeTestBuilds: Boolean): Release? {
        val feed = connect("https://github.com/$repo/releases.atom")
        val version = try {
            if (feed.responseCode != 200) {
                throw CheckException("GitHub is limiting update checks right now. Try again in an hour.")
            }
            newestFeedVersion(feed.readText(), includeTestBuilds) ?: return null
        } finally {
            feed.disconnect()
        }
        return Release(
            version = version,
            apkUrl = "https://github.com/$repo/releases/download/v$version/zen-$version.apk",
            sizeBytes = 0,
            sha256 = null,
            notes = "",
            prerelease = version.contains("-dev")
        )
    }

    // -------------------------------------------------------------- installing

    private fun download(app: Context, target: Release): File {
        val dir = updatesDir(app)
        dir.deleteRecursively()
        dir.mkdirs()
        val apk = File(dir, "zen-${target.version.replace(Regex("[^A-Za-z0-9.-]"), "_")}.apk")
        val hash = MessageDigest.getInstance("SHA-256")
        val connection = connect(target.apkUrl)
        try {
            if (connection.responseCode != 200) throw IOException("HTTP ${connection.responseCode}")
            val total = connection.contentLengthLong.takeIf { it > 0 } ?: target.sizeBytes
            var done = 0L
            connection.inputStream.use { input ->
                apk.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        hash.update(buffer, 0, n)
                        done += n
                        if (total > 0) {
                            val percent = (done * 100 / total).toInt().coerceIn(0, 100)
                            scope.launch {
                                // A late tick must not overwrite whatever came after the download.
                                val s = _state.value
                                if (s is UpdateState.Downloading && percent > s.percent) {
                                    show(UpdateState.Downloading(target.version, percent))
                                }
                            }
                        }
                    }
                }
            }
            if (total > 0 && done != total) throw IOException("Got $done of $total bytes")
            val actual = hash.digest().joinToString("") { "%02x".format(it) }
            if (target.sha256 != null && !target.sha256.equals(actual, ignoreCase = true)) {
                throw IOException("Checksum mismatch")
            }
            return apk
        } catch (e: IOException) {
            apk.delete()
            throw e
        } finally {
            connection.disconnect()
        }
    }

    private fun install(app: Context, target: Release, apk: File) {
        val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", apk)
        val installer = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (open(app, installer)) {
            show(UpdateState.ReadyToInstall(target.version))
        } else {
            show(UpdateState.Failed("Couldn't open Android's installer.", target.version))
        }
    }

    // ----------------------------------------------------------------- helpers

    private fun show(new: UpdateState) {
        _state.value = new
        _homePrompt.value = when (new) {
            is UpdateState.Available -> new.takeIf { !it.prerelease && it.version != dismissedVersion }
            is UpdateState.NeedsInstallPermission -> new.takeIf { it.version != dismissedVersion }
            is UpdateState.Downloading -> new.takeIf { it.version != dismissedVersion }
            is UpdateState.ReadyToInstall -> new.takeIf { it.version != dismissedVersion }
            is UpdateState.Failed -> new.takeIf { it.version != null && it.version != dismissedVersion }
            UpdateState.NotSetUp, UpdateState.Idle, UpdateState.Checking, UpdateState.UpToDate -> null
        }
    }

    private fun open(app: Context, intent: Intent): Boolean = try {
        app.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: Exception) {
        Log.w(TAG, "Couldn't open ${intent.action}", e)
        false
    }

    private fun connect(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 60_000
            setRequestProperty("User-Agent", "Zen/$currentVersion")
        }

    private fun HttpURLConnection.readText(): String = inputStream.bufferedReader().use { it.readText() }

    private fun updatesDir(app: Context) = File(app.cacheDir, "updates")

    private fun prefs(app: Context) = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun saveDismissed(app: Context, version: String?) {
        dismissedVersion = version
        prefs(app).edit().putString(KEY_DISMISSED, version).apply()
    }
}
