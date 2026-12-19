package com.sciencekadard.rvmm.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.sciencekadard.rvmm.MainActivity
import com.sciencekadard.rvmm.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object Notifier {

    const val CHANNEL_UPDATES = "rvmm_updates"
    const val CHANNEL_DOWNLOADS = "rvmm_downloads"
    const val CHANNEL_INSTALLS = "rvmm_installs"

    fun createChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val updates = NotificationChannel(
            CHANNEL_UPDATES,
            "Build updates",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "New builds and available updates"
        }
        val downloads = NotificationChannel(
            CHANNEL_DOWNLOADS,
            "Downloads",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Download progress and results"
        }
        val installs = NotificationChannel(
            CHANNEL_INSTALLS,
            "Install results",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "App install results"
        }
        nm.createNotificationChannels(listOf(updates, downloads, installs))
    }

    private fun notificationsAllowed(context: Context, requireNewReleaseFlag: Boolean = false): Boolean {
        val settings = SettingsStore(context).get()
        if (!settings.notificationsEnabled) return false
        if (requireNewReleaseFlag && !settings.notifyNewRelease) return false
        val nm = NotificationManagerCompat.from(context)
        return runCatching { nm.areNotificationsEnabled() }.getOrDefault(false)
    }

    private fun openAppIntent(context: Context, tab: String? = null): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (tab != null) putExtra("rvmm_tab", tab)
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun notify(context: Context, id: Int, builder: NotificationCompat.Builder) {
        try {
            NotificationManagerCompat.from(context).notify(id, builder.build())
        } catch (_: SecurityException) {
            // Notification access can change after the initial permission check.
        }
    }

    fun notifyNewRelease(context: Context, repo: String, release: ReleaseInfo, updates: List<String>) {
        if (!notificationsAllowed(context, requireNewReleaseFlag = true)) return
        val date = runCatching {
            val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            parser.timeZone = java.util.TimeZone.getTimeZone("UTC")
            val d = parser.parse(release.publishedAt) ?: Date()
            val out = SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault())
            out.format(d)
        }.getOrDefault(release.publishedAt)

        val title = if (updates.isEmpty()) {
            "New build: ${release.tag}"
        } else {
            "${updates.size} update${if (updates.size == 1) "" else "s"} available"
        }
        val summary = buildString {
            append("$repo • release ${release.tag} • $date • ${release.assets.size} files")
            if (updates.isNotEmpty()) {
                append("\nNewer builds: ")
                append(updates.joinToString(", "))
            }
            val versions = release.notes.take(6).joinToString(" • ") { "${it.name} ${it.version}" }
            if (versions.isNotBlank()) append("\n$versions")
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_UPDATES)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(title)
            .setContentText("$repo • release ${release.tag}")
            .setStyle(NotificationCompat.BigTextStyle().bigText(summary))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openAppIntent(context, if (updates.isEmpty()) "releases" else "updates"))
            .setAutoCancel(true)
        notify(context, 10000 + (repo.hashCode() and 0xffff), builder)
    }

    fun cancelDownload(context: Context, assetName: String) {
        NotificationManagerCompat.from(context).cancel(2000 + abs(assetName.hashCode() % 1000))
    }

    fun notifyDownloadProgress(context: Context, assetName: String, fileName: String, percent: Int) {
        if (!notificationsAllowed(context)) return
        val id = 2000 + abs(assetName.hashCode() % 1000)
        val builder = NotificationCompat.Builder(context, CHANNEL_DOWNLOADS)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle("Downloading ${stripExt(fileName)}")
            .setContentText("$percent%")
            .setProgress(100, percent.coerceIn(0, 100), false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent(context))
        notify(context, id, builder)
    }

    fun notifyDownloadComplete(
        context: Context,
        assetName: String,
        fileName: String,
        success: Boolean,
        error: String?,
    ) {
        if (!notificationsAllowed(context)) return
        val id = 2000 + abs(assetName.hashCode() % 1000)
        val builder = NotificationCompat.Builder(context, CHANNEL_DOWNLOADS)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(
                if (success) "Downloaded ${stripExt(fileName)}" else "Download failed",
            )
            .setContentText(if (success) "Tap to open RVMM Manager" else (error ?: "Unknown error"))
            .setOngoing(false)
            .setProgress(0, 0, false)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent(context))
        notify(context, id, builder)
    }

    fun notifyConfirmation(context: Context, sessionId: Int, label: String, uninstall: Boolean) {
        if (!notificationsAllowed(context)) return
        val builder = NotificationCompat.Builder(context, CHANNEL_INSTALLS)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(if (uninstall) "Confirm removal of $label" else "Confirm installation of $label")
            .setContentText("Open RVMM Manager to continue")
            .setContentIntent(openAppIntent(context))
            .setAutoCancel(true)
            .setSilent(true)
        notify(context, -sessionId, builder)
    }

    fun clearConfirmation(context: Context, sessionId: Int) {
        NotificationManagerCompat.from(context).cancel(-sessionId)
    }

    fun notifyInstallResult(context: Context, label: String, success: Boolean, message: String?) {
        if (!notificationsAllowed(context)) return
        val id = 3000 + abs(label.hashCode() % 1000)
        val builder = NotificationCompat.Builder(context, CHANNEL_INSTALLS)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(if (success) "$label installed" else "Install failed: $label")
            .setContentText(if (success) "The app is ready to use" else (message ?: "The installer reported an error"))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent(context))
        notify(context, id, builder)
    }

    fun notifyUninstallResult(context: Context, label: String, success: Boolean, message: String?) {
        if (!notificationsAllowed(context)) return
        val id = 3000 + abs(label.hashCode() % 1000)
        val builder = NotificationCompat.Builder(context, CHANNEL_INSTALLS)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(if (success) "$label uninstalled" else "Uninstall failed: $label")
            .setContentText(if (success) "The app was removed" else (message ?: "The installer reported an error"))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent(context))
        notify(context, id, builder)
    }

    private fun stripExt(name: String): String =
        name.substringBeforeLast('.').ifBlank { name }
}
