package com.example.data.remote

import android.app.DownloadManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import com.example.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface ApkDownloadState {
    data object Idle : ApkDownloadState
    data class Downloading(
        val progressPercent: Int,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val fileName: String,
        val versionTag: String = ""
    ) : ApkDownloadState
    data class ReadyToInstall(
        val apkFile: File,
        val fileName: String,
        val awaitingUnknownSourcesPermission: Boolean = false,
        val isInstalling: Boolean = false,
        val statusHint: String? = null,
        val versionTag: String = ""
    ) : ApkDownloadState
    data class Failed(val message: String) : ApkDownloadState
}

class ApkUpdateDownloader(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow<ApkDownloadState>(ApkDownloadState.Idle)
    val state: StateFlow<ApkDownloadState> = _state.asStateFlow()

    private val _pendingConfirmIntent = MutableStateFlow<Intent?>(null)
    val pendingConfirmIntent: StateFlow<Intent?> = _pendingConfirmIntent.asStateFlow()

    private var pollJob: Job? = null
    private var installJob: Job? = null
    private var activeDownloadId: Long? = null

    init {
        scope.launch {
            ApkInstallStatusBus.events.collect { event ->
                when (event) {
                    is InstallSessionEvent.PromptUser -> {
                        val ready = _state.value as? ApkDownloadState.ReadyToInstall
                        if (ready != null) {
                            _state.value = ready.copy(isInstalling = false, statusHint = null)
                        }
                        _pendingConfirmIntent.value = event.confirmIntent
                    }
                    InstallSessionEvent.Success -> {
                        _pendingConfirmIntent.value = null
                        val ready = _state.value as? ApkDownloadState.ReadyToInstall
                        if (ready != null) {
                            _state.value = ready.copy(isInstalling = false, statusHint = null)
                        }
                    }
                    InstallSessionEvent.Aborted -> {
                        _pendingConfirmIntent.value = null
                        val ready = _state.value as? ApkDownloadState.ReadyToInstall
                        if (ready != null) {
                            _state.value = ready.copy(
                                isInstalling = false,
                                statusHint = "Installation was cancelled. Tap Install Update to continue."
                            )
                        }
                    }
                    is InstallSessionEvent.Failed -> {
                        _pendingConfirmIntent.value = null
                        _state.value = ApkDownloadState.Failed(event.message)
                    }
                }
            }
        }
    }

    fun consumePendingConfirmIntent() {
        _pendingConfirmIntent.value = null
    }

    fun reset() {
        pollJob?.cancel()
        pollJob = null
        installJob?.cancel()
        installJob = null
        _pendingConfirmIntent.value = null
        activeDownloadId?.let { id ->
            runCatching {
                val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                dm?.remove(id)
            }
        }
        activeDownloadId = null
        _state.value = ApkDownloadState.Idle
    }

    fun startDownload(
        apkUrl: String,
        versionTag: String,
        assetName: String?,
        launchInstallerWhenReady: Boolean = true
    ) {
        val current = _state.value
        if (current is ApkDownloadState.Downloading && current.versionTag == versionTag) {
            return
        }
        if (current is ApkDownloadState.ReadyToInstall &&
            current.versionTag == versionTag &&
            current.apkFile.exists()
        ) {
            if (launchInstallerWhenReady) {
                launchInstallerInternal(current.apkFile, versionTag)
            }
            return
        }

        val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
        if (downloadManager == null) {
            _state.value = ApkDownloadState.Failed("System DownloadManager is unavailable on this device.")
            return
        }

        pollJob?.cancel()
        installJob?.cancel()
        _pendingConfirmIntent.value = null
        activeDownloadId?.let { prevId ->
            runCatching { downloadManager.remove(prevId) }
        }

        val cleanTag = versionTag.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val rawName = assetName?.takeIf { it.endsWith(".apk", ignoreCase = true) }
            ?: "RayFlora-$cleanTag.apk"
        val safeFileName = rawName.replace(Regex("[^A-Za-z0-9._-]"), "_")

        val downloadDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        if (downloadDir == null) {
            _state.value = ApkDownloadState.Failed("App download storage is unavailable.")
            return
        }
        if (!downloadDir.exists()) {
            downloadDir.mkdirs()
        }
        downloadDir.listFiles()?.filter { it.extension.equals("apk", ignoreCase = true) }?.forEach {
            runCatching { it.delete() }
        }
        val targetFile = File(downloadDir, safeFileName)

        val request = try {
            DownloadManager.Request(Uri.parse(apkUrl)).apply {
                setTitle("RayFlora $versionTag")
                setDescription("Downloading update APK...")
                setMimeType("application/vnd.android.package-archive")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, safeFileName)
                setAllowedOverMetered(true)
                setAllowedOverRoaming(true)
            }
        } catch (e: Exception) {
            _state.value = ApkDownloadState.Failed("Invalid download URL: ${e.localizedMessage ?: "unknown error"}")
            return
        }

        val downloadId = try {
            downloadManager.enqueue(request)
        } catch (e: Exception) {
            _state.value = ApkDownloadState.Failed("Could not start download: ${e.localizedMessage ?: "unknown error"}")
            return
        }
        activeDownloadId = downloadId
        _state.value = ApkDownloadState.Downloading(
            progressPercent = 0,
            downloadedBytes = 0L,
            totalBytes = 0L,
            fileName = safeFileName,
            versionTag = versionTag
        )

        pollJob = scope.launch {
            val query = DownloadManager.Query().setFilterById(downloadId)
            while (isActive) {
                var finished = false
                try {
                    downloadManager.query(query)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                            val bytesSoFar = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                            val bytesTotal = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))

                            when (status) {
                                DownloadManager.STATUS_RUNNING,
                                DownloadManager.STATUS_PENDING,
                                DownloadManager.STATUS_PAUSED -> {
                                    val pct = if (bytesTotal > 0L) {
                                        ((bytesSoFar * 100L) / bytesTotal).toInt().coerceIn(0, 99)
                                    } else {
                                        0
                                    }
                                    _state.value = ApkDownloadState.Downloading(
                                        progressPercent = pct,
                                        downloadedBytes = bytesSoFar,
                                        totalBytes = bytesTotal.coerceAtLeast(0L),
                                        fileName = safeFileName,
                                        versionTag = versionTag
                                    )
                                }
                                DownloadManager.STATUS_SUCCESSFUL -> {
                                    finished = true
                                    activeDownloadId = null
                                    if (targetFile.exists() && targetFile.length() > 0L) {
                                        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                                            !context.packageManager.canRequestPackageInstalls()
                                        _state.value = ApkDownloadState.ReadyToInstall(
                                            apkFile = targetFile,
                                            fileName = safeFileName,
                                            awaitingUnknownSourcesPermission = needsPermission,
                                            versionTag = versionTag
                                        )
                                        if (launchInstallerWhenReady) {
                                            launchInstallerInternal(targetFile, versionTag)
                                        }
                                    } else {
                                        _state.value = ApkDownloadState.Failed("Downloaded APK file could not be verified.")
                                    }
                                }
                                DownloadManager.STATUS_FAILED -> {
                                    finished = true
                                    activeDownloadId = null
                                    val reason = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                                    _state.value = ApkDownloadState.Failed(describeFailureReason(reason))
                                }
                            }
                        } else {
                            finished = true
                            activeDownloadId = null
                            _state.value = ApkDownloadState.Failed("Update download was cancelled.")
                        }
                    }
                } catch (e: Exception) {
                    finished = true
                    activeDownloadId = null
                    _state.value = ApkDownloadState.Failed("Download check failed: ${e.localizedMessage ?: "unknown error"}")
                }
                if (finished) break
                delay(350L)
            }
        }
    }

    fun installDownloadedApk(): String? {
        val ready = _state.value as? ApkDownloadState.ReadyToInstall ?: return "No downloaded update APK ready."
        return launchInstallerInternal(ready.apkFile, ready.versionTag)
    }

    fun onHostResumed() {
        val ready = _state.value as? ApkDownloadState.ReadyToInstall ?: return
        if (!ready.awaitingUnknownSourcesPermission) return
        val canInstall = Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()
        if (canInstall) {
            launchInstallerInternal(ready.apkFile, ready.versionTag)
        }
    }

    private fun launchInstallerInternal(apkFile: File, versionTag: String): String? {
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            _state.value = ApkDownloadState.Failed("Update APK file no longer exists or is empty. Please retry download.")
            return "Update file missing."
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            _state.value = ApkDownloadState.ReadyToInstall(
                apkFile = apkFile,
                fileName = apkFile.name,
                awaitingUnknownSourcesPermission = true,
                versionTag = versionTag
            )
            runCatching {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(permIntent)
            }
            return "Enable \"Allow from this source\" for RayFlora, then return here."
        }

        val current = _state.value as? ApkDownloadState.ReadyToInstall
        if (current?.isInstalling == true) {
            return null
        }

        _state.value = ApkDownloadState.ReadyToInstall(
            apkFile = apkFile,
            fileName = apkFile.name,
            awaitingUnknownSourcesPermission = false,
            isInstalling = true,
            statusHint = null,
            versionTag = versionTag
        )

        installJob?.cancel()
        installJob = scope.launch {
            try {
                commitPackageInstallerSession(apkFile)
            } catch (e: Exception) {
                _state.value = ApkDownloadState.Failed(
                    "Could not prepare APK install session: ${e.localizedMessage ?: "unknown error"}"
                )
            }
        }
        return null
    }

    private suspend fun commitPackageInstallerSession(apkFile: File) {
        withContext(Dispatchers.IO) {
            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(BuildConfig.APPLICATION_ID)
                setSize(apkFile.length())
            }
            var sessionId = -1
            var session: PackageInstaller.Session? = null
            try {
                sessionId = installer.createSession(params)
                session = installer.openSession(sessionId)
                session.openWrite("rayflora_update.apk", 0L, apkFile.length()).use { out ->
                    apkFile.inputStream().use { input ->
                        input.copyTo(out)
                    }
                    session.fsync(out)
                }
                val receiverIntent = Intent(context, ApkInstallStatusReceiver::class.java)
                val pendingFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }
                val statusPendingIntent = PendingIntent.getBroadcast(
                    context,
                    sessionId.coerceAtLeast(1),
                    receiverIntent,
                    pendingFlags
                )
                session.commit(statusPendingIntent.intentSender)
                session.close()
                session = null
            } catch (e: Exception) {
                runCatching { session?.abandon() }
                if (sessionId != -1) {
                    runCatching { installer.abandonSession(sessionId) }
                }
                throw e
            }
        }
    }

    private fun describeFailureReason(reasonCode: Int): String = when {
        reasonCode == DownloadManager.ERROR_CANNOT_RESUME -> "Download could not resume. Please try again."
        reasonCode == DownloadManager.ERROR_FILE_ALREADY_EXISTS -> "An older APK file blocked download. Tap retry to clean and download."
        reasonCode == DownloadManager.ERROR_HTTP_DATA_ERROR -> "Network data error while downloading APK."
        reasonCode == DownloadManager.ERROR_INSUFFICIENT_SPACE -> "Not enough free storage space for update APK."
        reasonCode == DownloadManager.ERROR_TOO_MANY_REDIRECTS -> "Too many redirects from GitHub download link."
        reasonCode == DownloadManager.ERROR_UNHANDLED_HTTP_CODE -> "GitHub release download returned an HTTP error."
        reasonCode in 400..599 -> "GitHub release download returned HTTP $reasonCode."
        else -> "APK download failed (code $reasonCode). Check internet connection."
    }
}
