package com.keywordconsultant.pharmaops

import android.webkit.JavascriptInterface
import org.json.JSONObject

/** What the web app can ask the Android app to do. Exposed to the page as window.PTNative. */
class NativeBridge(private val act: MainActivity) {
    private val store = PaymentStore(act)

    @JavascriptInterface
    fun isNative(): Boolean = true

    /** Lets the web app compare this build with version.json and show an update notice. */
    @JavascriptInterface
    fun versionCode(): Int = BuildConfig.VERSION_CODE

    /** Called by the web app when the sync address and key are set, so the app can upload payments by itself. */
    @JavascriptInterface
    fun setSync(url: String, key: String) {
        store.url = url.trim()
        store.key = key.trim()
        UploadWorker.schedule(act)
    }

    @JavascriptInterface
    fun status(): String {
        val o = JSONObject()
        o.put("sms", Flavor.SMS_READING)
        o.put("granted", act.smsGranted())
        o.put("queued", store.queuedCount())
        o.put("error", store.lastError)
        o.put("ignoredSender", store.lastIgnoredSender)
        store.last()?.let { o.put("lastAmount", it.first); o.put("lastTime", it.second) }
        return o.toString()
    }

    @JavascriptInterface
    fun requestSms() { act.runOnUiThread { act.requestSms() } }

    @JavascriptInterface
    fun batteryHelp() { act.runOnUiThread { act.openBatterySettings() } }
}
