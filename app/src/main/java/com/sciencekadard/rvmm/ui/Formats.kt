package com.sciencekadard.rvmm.ui

import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dateTimeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.getDefault()).withZone(ZoneId.systemDefault())

private val dateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()).withZone(ZoneId.systemDefault())

fun formatDateTime(iso: String): String {
    return try {
        dateTimeFormatter.format(OffsetDateTime.parse(iso).toInstant())
    } catch (_: Exception) {
        iso
    }
}

fun relativeTime(iso: String): String {
    return try {
        val instant = OffsetDateTime.parse(iso).toInstant()
        val now = Instant.now()
        val duration = Duration.between(instant, now)
        val seconds = duration.seconds
        when {
            seconds < 0 -> formatDateTime(iso)
            seconds < 60 -> "just now"
            seconds < 3600 -> "${seconds / 60}m ago"
            seconds < 86400 -> "${seconds / 3600}h ago"
            seconds < 86400 * 7 -> "${seconds / 86400}d ago"
            else -> dateFormatter.format(instant)
        }
    } catch (_: Exception) {
        iso
    }
}

fun formatMillis(millis: Long): String {
    if (millis <= 0L) return "Never"
    return try {
        dateTimeFormatter.format(Instant.ofEpochMilli(millis))
    } catch (_: Exception) {
        "Unknown"
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "Size unknown"
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
        bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
        bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
        else -> "$bytes B"
    }
}

fun archLabel(arch: String): String = when (arch) {
    "all" -> "Universal"
    "arm64-v8a" -> "arm64-v8a (64-bit devices)"
    "arm-v7a" -> "arm-v7a (32-bit devices)"
    "x86_64" -> "x86_64"
    "x86" -> "x86"
    else -> arch
}
