package com.mksdigital.upisync

import android.app.Notification
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

class UpiNotificationListenerService : NotificationListenerService() {

    private val executor = Executors.newSingleThreadExecutor()

    private val allowedPackages = setOf(
        "com.paytm.business",
        "net.one97.paytm",
        "com.phonepe.app.business",
        "com.phonepe.app",
        "com.bharatpe.app",
        "com.google.android.apps.nbu.paisa.merchant",
        "com.google.android.apps.nbu.paisa.user",
        "com.freecharge.android",
        "com.mobikwik_new",
        "com.myairtelapp",
        "in.org.npci.upiapp",
        "com.hdfcbank.smarthubvyapar"
    )

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val webhookUrl = prefs.getString(KEY_WEBHOOK_URL, "")?.trim().orEmpty()
        if (webhookUrl.isEmpty() || !webhookUrl.startsWith("http")) return

        val pkg = sbn.packageName.orEmpty()
        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val fullMsg = listOf(title, if (bigText.isNotBlank()) bigText else text)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .trim()

        if (fullMsg.isEmpty()) return

        val looksLikePayment = Regex(
            "(received|credited|paid|rs\\.?|inr|₹|utr|rrn|upi)",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(fullMsg)

        // Forward if from a known UPI/merchant app OR contains payment keywords + amount
        if (!allowedPackages.contains(pkg) && !looksLikePayment) return
        if (!looksLikePayment) return

        sendWebhook(webhookUrl, pkg, fullMsg)
    }

    private fun sendWebhook(webhookUrl: String, sender: String, message: String) {
        executor.execute {
            try {
                val url = URL(webhookUrl)
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 8000
                    readTimeout = 8000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                }
                val payload = JSONObject().apply {
                    put("sender", sender)
                    put("message", message)
                }.toString()

                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload) }
                val code = conn.responseCode
                val resp = try {
                    conn.inputStream.bufferedReader().use { it.readText() }
                } catch (_: Exception) {
                    conn.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
                }
                conn.disconnect()

                saveStatus(this, "HTTP $code | ${short(message)} | ${short(resp)}")
            } catch (e: Exception) {
                saveStatus(this, "ERROR: ${e.message}")
            }
        }
    }

    private fun short(s: String): String = if (s.length > 90) s.take(90) + "..." else s

    companion object {
        const val PREFS_NAME = "mks_upi_sync_prefs"
        const val KEY_WEBHOOK_URL = "webhook_url"
        const val KEY_LAST_STATUS = "last_status"

        fun saveStatus(ctx: Context, status: String) {
            val ts = SimpleDateFormat("dd MMM HH:mm:ss", Locale.US).format(Date())
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LAST_STATUS, "[$ts] $status")
                .apply()
        }
    }
}
