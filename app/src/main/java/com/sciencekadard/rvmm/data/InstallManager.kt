package com.sciencekadard.rvmm.data

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.atomic.AtomicInteger

object InstallEvents {
    data class Result(
        val sessionId: Int,
        val status: Int,
        val message: String?,
        val label: String,
        val assetName: String,
        val uninstall: Boolean = false,
    )

    data class Confirmation(val request: Result, val intent: Intent)

    // The result broadcast may arrive while the activity is stopped or being recreated.
    private val waiting = MutableStateFlow<List<Confirmation>>(emptyList())
    val confirmations = waiting.asStateFlow()
    private val finished = Channel<Result>(Channel.UNLIMITED)
    val results = finished.receiveAsFlow()

    fun requestConfirmation(confirmation: Confirmation) {
        waiting.update { requests ->
            requests.filterNot { it.request.sessionId == confirmation.request.sessionId } + confirmation
        }
    }

    fun dismiss(sessionId: Int) {
        waiting.update { requests -> requests.filterNot { it.request.sessionId == sessionId } }
    }

    fun finish(context: Context, result: Result) {
        dismiss(result.sessionId)
        finished.trySend(result)
        Notifier.clearConfirmation(context, result.sessionId)
        if (result.status != PackageInstaller.STATUS_FAILURE_ABORTED) {
            if (result.uninstall) {
                Notifier.notifyUninstallResult(context, result.label,
                    result.status == PackageInstaller.STATUS_SUCCESS, result.message)
            } else {
                Notifier.notifyInstallResult(context, result.label,
                    result.status == PackageInstaller.STATUS_SUCCESS, result.message)
            }
        }
    }

    fun failConfirmation(context: Context, request: Result) {
        runCatching { context.packageManager.packageInstaller.abandonSession(request.sessionId) }
        finish(context, request.copy(
            status = PackageInstaller.STATUS_FAILURE,
            message = "Android could not open the confirmation screen. Try installing again.",
        ))
    }
}

class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = InstallEvents.Result(
            sessionId = intent.getIntExtra("rvmm_session", -1),
            status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE),
            message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE),
            label = intent.getStringExtra("rvmm_label") ?: "App",
            assetName = intent.getStringExtra("rvmm_asset").orEmpty(),
            uninstall = intent.getBooleanExtra("rvmm_uninstall", false),
        )
        if (result.status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            val confirmation = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
            if (confirmation == null) {
                InstallEvents.failConfirmation(context, result)
                return
            }
            // Only the resumed activity should launch Android's user confirmation.
            Notifier.notifyConfirmation(context, result.sessionId, result.label, result.uninstall)
            InstallEvents.requestConfirmation(InstallEvents.Confirmation(result, confirmation))
            return
        }
        InstallEvents.finish(context, result)
    }
}

object InstallManager {

    // Install sessions provide their own IDs. Give uninstall requests separate,
    // unique IDs so rapid requests cannot overwrite one another's callback.
    private val uninstallSessionIds = AtomicInteger(-1)

    fun canInstallPackages(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings(context: Context): Boolean {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    // This copies the entire APK. Call only from the I/O dispatcher.
    fun installApk(context: Context, file: File, label: String, assetName: String) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setSize(file.length())
        }
        val sessionId = installer.createSession(params)
        try {
            installer.openSession(sessionId).use { session ->
                session.openWrite("base.apk", 0L, file.length()).use { output ->
                    FileInputStream(file).use { input -> input.copyTo(output, 128 * 1024) }
                    session.fsync(output)
                }
                val intent = Intent(context, InstallResultReceiver::class.java).apply {
                    putExtra("rvmm_session", sessionId)
                    putExtra("rvmm_label", label)
                    putExtra("rvmm_asset", assetName)
                    setPackage(context.packageName)
                }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                val callback = PendingIntent.getBroadcast(context, sessionId, intent, flags)
                session.commit(callback.intentSender)
            }
        } catch (error: Exception) {
            runCatching { installer.abandonSession(sessionId) }
            throw error
        }
    }

    fun launchApp(context: Context, packageName: String): Boolean {
        return try {
            val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    // Android's package installer shows the uninstall dialog and returns the result.
    // Fall back to a plain delete intent when the installer API is not available.
    fun uninstallApp(context: Context, label: String, packageName: String): Boolean {
        try {
            val installer = context.packageManager.packageInstaller
            val sessionId = uninstallSessionIds.getAndDecrement()
            val intent = Intent(context, InstallResultReceiver::class.java).apply {
                putExtra("rvmm_session", sessionId)
                putExtra("rvmm_label", label)
                putExtra("rvmm_uninstall", true)
                setPackage(context.packageName)
                data = Uri.parse("rvmm://uninstall/$sessionId/$packageName")
            }
            val callback = PendingIntent.getBroadcast(
                context, sessionId, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
            installer.uninstall(packageName, callback.intentSender)
            return true
        } catch (_: Exception) {
            // Some devices block the installer API. Use the system delete screen instead.
        }
        return try {
            val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openModule(context: Context, file: File): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            val view = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/zip")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(view, "Open module with root manager").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }
}
