package com.ibrahim.focus

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.webkit.*
import androidx.webkit.WebViewAssetLoader
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {
    private lateinit var wv: WebView
    private var fcb: ValueCallback<Array<Uri>>? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        requestNotificationPermissionIfNeeded()
        val loader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this)).build()
        wv = WebView(this)
        setContentView(wv)
        wv.setBackgroundColor(0xFF0A0F1F.toInt())
        wv.settings.javaScriptEnabled = true
        wv.settings.domStorageEnabled = true
        wv.addJavascriptInterface(Bridge(), "AndroidLock")
        wv.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? {
                val path = r.url.path ?: ""
                if (path.endsWith(".mjs") && path.startsWith("/assets/")) {
                    return try {
                        WebResourceResponse("text/javascript", "utf-8", assets.open(path.removePrefix("/assets/")))
                    } catch (e: Exception) { null }
                }
                return loader.shouldInterceptRequest(r.url)
            }
        }
        wv.webChromeClient = object : WebChromeClient() {
            override fun onJsConfirm(v: WebView, u: String, m: String, r: JsResult): Boolean {
                AlertDialog.Builder(this@MainActivity).setMessage(m)
                    .setPositiveButton("موافق") { _, _ -> r.confirm() }
                    .setNegativeButton("إلغاء") { _, _ -> r.cancel() }
                    .setOnCancelListener { r.cancel() }.show()
                return true
            }
            override fun onJsAlert(v: WebView, u: String, m: String, r: JsResult): Boolean {
                AlertDialog.Builder(this@MainActivity).setMessage(m)
                    .setPositiveButton("موافق") { _, _ -> r.confirm() }
                    .setOnCancelListener { r.confirm() }.show()
                return true
            }
            override fun onShowFileChooser(v: WebView, cb: ValueCallback<Array<Uri>>, p: FileChooserParams): Boolean {
                fcb?.onReceiveValue(null)
                fcb = cb
                return try { startActivityForResult(p.createIntent(), 1); true } catch (e: Exception) { fcb = null; false }
            }
        }
        wv.loadUrl("https://appassets.androidplatform.net/assets/index.html")
    }

    @Deprecated("file chooser result")
    override fun onActivityResult(rc: Int, res: Int, d: Intent?) {
        if (rc == 1) { fcb?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res, d)); fcb = null }
    }

    @Deprecated("back inside the web app")
    override fun onBackPressed() { if (wv.canGoBack()) wv.goBack() else super.onBackPressed() }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 42)
        }
    }

    private fun showNotification(title: String, body: String) {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "ibrahim_focus_alerts"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(NotificationChannel(channelId, "تنبيهات إبراهيم فوكس", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val openIntent = Intent(this, NotifReceiver::class.java).setAction(NotifReceiver.ACTION_OPEN)
        val openPending = PendingIntent.getBroadcast(this, 100, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val stopIntent = Intent(this, StopReceiver::class.java).setAction("com.ibrahim.focus.action.STOP_TIMER")
        val stopPending = PendingIntent.getBroadcast(this, 101, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(this, channelId)
            else Notification.Builder(this)
        builder.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .addAction(android.R.drawable.ic_media_pause, "إيقاف الوقت", stopPending)
        try { manager.notify(2026, builder.build()) } catch (_: SecurityException) { }
    }

    inner class Bridge {
        @JavascriptInterface
        fun apps(): String {
            val pm = packageManager
            val out = JSONArray()
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .filter { it.activityInfo.packageName != packageName }
                .map { Pair(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
                .distinctBy { it.first }.sortedBy { it.second }
                .forEach { out.put(JSONObject().put("p", it.first).put("n", it.second)) }
            return out.toString()
        }
        @JavascriptInterface
        fun sync(j: String) { Lk.save(this@MainActivity, j); SiteGuard.save(this@MainActivity, j) }
        @JavascriptInterface
        fun stopped(): Boolean = Lk.consumeStopped(this@MainActivity)
        @JavascriptInterface
        fun cmd(): String = Lk.consumeCommand(this@MainActivity)
        @JavascriptInterface
        fun push(title: String, body: String) { showNotification(title, body) }
        @JavascriptInterface
        fun a11y(): Boolean {
            val s = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
            return s.contains("$packageName/")
        }
        @JavascriptInterface
        fun openA11y() {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
