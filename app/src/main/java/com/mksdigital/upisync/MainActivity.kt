package com.mksdigital.upisync

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var urlInput: EditText
    private lateinit var statusView: TextView
    private lateinit var permView: TextView
    private val executor = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences(UpiNotificationListenerService.PREFS_NAME, Context.MODE_PRIVATE)

        val pad = (18 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        root.addView(TextView(this).apply {
            text = "MKS UPI Sync"
            textSize = 24f
            gravity = Gravity.START
            setPadding(0, 0, 0, 8)
        })

        root.addView(TextView(this).apply {
            text = "Paste your Merchant Webhook URL from Dashboard -> UPI Settings. Incoming Paytm, PhonePe, BharatPe, GPay, Freecharge & MobiKwik payment alerts will auto-verify orders in real time."
            textSize = 13f
            setPadding(0, 0, 0, 20)
        })

        permView = TextView(this).apply {
            textSize = 14f
            setPadding(0, 0, 0, 16)
        }
        root.addView(permView)

        root.addView(TextView(this).apply {
            text = "Merchant Sync Webhook URL"
            textSize = 13f
            setPadding(0, 0, 0, 6)
        })

        urlInput = EditText(this).apply {
            hint = "https://yourdomain.com/api/v1/notify-sync.php?token=mkssync_..."
            inputType = InputType.TYPE_TEXT_VARIATION_URI
            setText(prefs.getString(UpiNotificationListenerService.KEY_WEBHOOK_URL, ""))
        }
        root.addView(urlInput)

        val saveBtn = Button(this).apply {
            text = "Save Webhook URL"
            setOnClickListener {
                val u = urlInput.text.toString().trim()
                if (!u.startsWith("http")) {
                    Toast.makeText(this@MainActivity, "Enter a valid https:// webhook URL", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                prefs.edit().putString(UpiNotificationListenerService.KEY_WEBHOOK_URL, u).apply()
                Toast.makeText(this@MainActivity, "Webhook URL saved!", Toast.LENGTH_SHORT).show()
                refreshStatus()
            }
        }
        root.addView(saveBtn)

        root.addView(Button(this).apply {
            text = "1. Enable Notification Access"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        })

        root.addView(Button(this).apply {
            text = "2. Disable Battery Optimization"
            setOnClickListener {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                    if (!pm.isIgnoringBatteryOptimizations(packageName)) {
                        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                        intent.data = Uri.parse("package:$packageName")
                        startActivity(intent)
                    } else {
                        Toast.makeText(this@MainActivity, "Already Unrestricted!", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        })

        root.addView(Button(this).apply {
            text = "3. Send Test Ping"
            setOnClickListener {
                val u = prefs.getString(UpiNotificationListenerService.KEY_WEBHOOK_URL, "")?.trim().orEmpty()
                if (!u.startsWith("http")) {
                    Toast.makeText(this@MainActivity, "Save webhook URL first", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                executor.execute {
                    try {
                        val conn = (URL(u).openConnection() as HttpURLConnection).apply {
                            requestMethod = "POST"
                            connectTimeout = 8000
                            readTimeout = 8000
                            doOutput = true
                            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                        }
                        val body = JSONObject().apply {
                            put("sender", "MksUpiSyncTest")
                            put("message", "Test ping from MKS UPI Sync app")
                        }.toString()
                        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }
                        val code = conn.responseCode
                        conn.disconnect()
                        UpiNotificationListenerService.saveStatus(this@MainActivity, "TEST PING HTTP $code")
                        runOnUiThread { refreshStatus() }
                    } catch (e: Exception) {
                        UpiNotificationListenerService.saveStatus(this@MainActivity, "TEST ERROR: ${e.message}")
                        runOnUiThread { refreshStatus() }
                    }
                }
            }
        })

        statusView = TextView(this).apply {
            textSize = 12f
            setPadding(0, 24, 0, 0)
        }
        root.addView(statusView)

        val scroll = ScrollView(this).apply { addView(root) }
        setContentView(scroll)
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun isNotificationAccessEnabled(): Boolean {
        val cn = ComponentName(this, UpiNotificationListenerService::class.java)
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: return false
        return flat.contains(cn.flattenToString())
    }

    private fun refreshStatus() {
        val ok = isNotificationAccessEnabled()
        permView.text = if (ok) {
            "Status: Notification Access ENABLED (Ready)"
        } else {
            "Status: Notification Access DISABLED — tap button 1 below"
        }
        val prefs = getSharedPreferences(UpiNotificationListenerService.PREFS_NAME, Context.MODE_PRIVATE)
        statusView.text = "Last Event:
" + (prefs.getString(UpiNotificationListenerService.KEY_LAST_STATUS, "No payment alerts forwarded yet.") ?: "")
    }
}
