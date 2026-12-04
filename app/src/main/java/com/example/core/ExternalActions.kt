package com.example.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.BuildConfig
import java.net.URLEncoder

object ExternalActions {
    fun shareViaWhatsApp(context: Context, phone: String?, message: String) {
        val cleanPhone = phone.orEmpty().filter { it.isDigit() }
        val normalizedPhone = when {
            cleanPhone.length == 10 -> "91$cleanPhone"
            cleanPhone.length > 10 -> cleanPhone
            else -> ""
        }
        val encoded = URLEncoder.encode(message, "UTF-8")
        val uri = if (normalizedPhone.isNotEmpty()) {
            Uri.parse("https://wa.me/$normalizedPhone?text=$encoded")
        } else {
            Uri.parse("https://wa.me/?text=$encoded")
        }
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share via"))
        }
    }

    fun dialPhone(context: Context, phone: String) {
        val clean = phone.trim()
        if (clean.isBlank()) {
            Toast.makeText(context, "School helpline number not configured yet", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openUrl(context: Context, url: String) {
        val normalized = normalizeWebUrl(url)
        if (normalized == null) {
            if (url.isNotBlank()) {
                Toast.makeText(context, "Unable to open link", Toast.LENGTH_SHORT).show()
            }
            return
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Unable to open link", Toast.LENGTH_SHORT).show()
        }
    }

    internal fun normalizeWebUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null
        val lower = trimmed.lowercase()
        val withScheme = when {
            lower.startsWith("https://") -> "https://" + trimmed.substring(8)
            lower.startsWith("http://") -> "http://" + trimmed.substring(7)
            "://" in trimmed || lower.startsWith("javascript:") || lower.startsWith("data:") -> return null
            else -> "https://$trimmed"
        }
        val afterScheme = withScheme.substringAfter("://")
        if (afterScheme.isBlank() || afterScheme.any { it.isWhitespace() }) return null
        return withScheme
    }

    fun currentVersionCode(): Int = BuildConfig.VERSION_CODE
    fun currentVersionName(): String = BuildConfig.VERSION_NAME
}
