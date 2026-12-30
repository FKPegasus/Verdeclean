package com.example.engine

import java.util.Locale

object ByteFormatter {
    fun format(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        if (safe < 1024L) return "$safe B"
        val kb = safe / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        if (gb < 1024.0) return String.format(Locale.US, "%.2f GB", gb)
        val tb = gb / 1024.0
        return String.format(Locale.US, "%.2f TB", tb)
    }

    fun formatCompact(bytes: Long): Pair<String, String> {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe < 1024L -> "$safe" to "B"
            safe < 1024L * 1024L -> String.format(Locale.US, "%.0f", safe / 1024.0) to "KB"
            safe < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f", safe / (1024.0 * 1024.0)) to "MB"
            safe < 1024L * 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f", safe / (1024.0 * 1024.0 * 1024.0)) to "GB"
            else -> String.format(Locale.US, "%.2f", safe / (1024.0 * 1024.0 * 1024.0 * 1024.0)) to "TB"
        }
    }
}
