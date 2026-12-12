package com.example.data.remote

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.core.content.IntentCompat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

sealed interface InstallSessionEvent {
    data class PromptUser(val confirmIntent: Intent) : InstallSessionEvent
    data object Success : InstallSessionEvent
    data object Aborted : InstallSessionEvent
    data class Failed(val message: String, val isSignatureConflict: Boolean = false) : InstallSessionEvent
}

object ApkInstallStatusBus {
    private val _events = MutableSharedFlow<InstallSessionEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<InstallSessionEvent> = _events.asSharedFlow()

    fun emit(event: InstallSessionEvent) {
        _events.tryEmit(event)
    }
}

class ApkInstallStatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val rawDetail = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)?.trim().orEmpty()
        val detailSuffix = if (rawDetail.isNotBlank()) " ($rawDetail)" else ""

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent = IntentCompat.getParcelableExtra(
                    intent,
                    Intent.EXTRA_INTENT,
                    Intent::class.java
                )
                if (confirmIntent != null) {
                    ApkInstallStatusBus.emit(InstallSessionEvent.PromptUser(confirmIntent))
                } else {
                    ApkInstallStatusBus.emit(
                        InstallSessionEvent.Failed("Android installer confirmation screen could not be opened$detailSuffix.")
                    )
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                ApkInstallStatusBus.emit(InstallSessionEvent.Success)
            }

            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                ApkInstallStatusBus.emit(InstallSessionEvent.Aborted)
            }

            PackageInstaller.STATUS_FAILURE_CONFLICT -> {
                ApkInstallStatusBus.emit(
                    InstallSessionEvent.Failed(
                        message = "Install blocked: signing key or package conflict with the currently installed app$detailSuffix. Uninstall RayFlora once, then install this update APK.",
                        isSignatureConflict = true
                    )
                )
            }

            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> {
                ApkInstallStatusBus.emit(
                    InstallSessionEvent.Failed(
                        message = "Install failed: this APK is incompatible with your device or Android version$detailSuffix."
                    )
                )
            }

            PackageInstaller.STATUS_FAILURE_INVALID -> {
                ApkInstallStatusBus.emit(
                    InstallSessionEvent.Failed(
                        message = "Install failed: downloaded APK package is invalid or incomplete$detailSuffix. Tap Retry Update to re-download."
                    )
                )
            }

            PackageInstaller.STATUS_FAILURE_STORAGE -> {
                val extra = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    " Free up storage space and tap Retry Update."
                } else {
                    ""
                }
                ApkInstallStatusBus.emit(
                    InstallSessionEvent.Failed(
                        message = "Install failed: insufficient device storage$detailSuffix.$extra"
                    )
                )
            }

            else -> {
                ApkInstallStatusBus.emit(
                    InstallSessionEvent.Failed(
                        message = "Install failed (status $status)$detailSuffix. If updating across different build sources, uninstall the old app once and install again."
                    )
                )
            }
        }
    }
}
