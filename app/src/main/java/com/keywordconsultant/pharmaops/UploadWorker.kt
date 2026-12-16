package com.keywordconsultant.pharmaops

import android.content.Context
import android.content.Intent
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

/**
 * Sends queued payments to the pharmacy's Google script as ordinary "pay" events,
 * the same way the web app syncs. The script ignores an event it already has, so
 * retrying is safe. Runs only when there is a connection.
 */
class UploadWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {

    override fun doWork(): Result {
        val store = PaymentStore(applicationContext)
        val items = store.pending()
        if (items.isEmpty() || store.url.isBlank() || store.key.isBlank()) return Result.success()

        val events = JSONArray()
        val ids = HashSet<Long>()
        for (it in items) {
            ids.add(it.getLong("id"))
            events.put(
                JSONObject()
                    .put("id", it.getLong("id"))
                    .put("t", it.getLong("t"))
                    .put("u", "Shop phone")
                    .put("ty", "pay")
                    .put("pid", JSONObject.NULL)
                    .put("d", 0)
                    .put("pc", it.getString("pc"))
                    .put("pa", it.getDouble("pa"))
                    .put("pt", it.getLong("pt"))
                    .put("src", "auto")
                    .put("note", "M-Pesa payment (automatic)")
            )
        }
        // A huge cursor so the script has nothing to send back.
        val body = JSONObject()
            .put("key", store.key)
            .put("events", events)
            .put("products", JSONArray())
            .put("users", JSONArray())
            .put("cursor", 9007199254740991L)

        return try {
            val conn = (URL(store.url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15000
                readTimeout = 30000
                instanceFollowRedirects = true
                setRequestProperty("Content-Type", "text/plain;charset=UTF-8")
            }
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val text = (if (code in 200..399) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() } ?: ""
            val json = try { JSONObject(text) } catch (e: Exception) { null }
            when {
                json == null -> Result.retry()
                json.has("error") -> {
                    store.lastError = json.optString("error")   // e.g. wrong access key. Payments stay queued.
                    Result.success()
                }
                json.has("cursor") -> {
                    store.remove(ids)
                    store.lastError = ""
                    applicationContext.sendBroadcast(Intent(ACTION_SYNCED).setPackage(applicationContext.packageName))
                    Result.success()
                }
                else -> Result.retry()
            }
        } catch (e: Exception) {
            Result.retry()
        }
    }

    companion object {
        const val ACTION_SYNCED = "com.keywordconsultant.pharmaops.PAYMENTS_SYNCED"

        fun schedule(ctx: Context) {
            val req = OneTimeWorkRequestBuilder<UploadWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(ctx.applicationContext)
                .enqueueUniqueWork("pt-upload", ExistingWorkPolicy.REPLACE, req)
        }
    }
}
