package com.keywordconsultant.pharmaops

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Small private store for the shop phone: the sync address and key from the web app,
 * the queue of payments waiting to upload, and a list of recent codes to avoid duplicates.
 * Only code, amount and time are ever queued.
 */
class PaymentStore(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("pt_native", Context.MODE_PRIVATE)

    var url: String
        get() = sp.getString("url", "") ?: ""
        set(v) { sp.edit().putString("url", v).apply() }

    var key: String
        get() = sp.getString("key", "") ?: ""
        set(v) { sp.edit().putString("key", v).apply() }

    var lastError: String
        get() = sp.getString("err", "") ?: ""
        set(v) { sp.edit().putString("err", v).apply() }

    var lastIgnoredSender: String
        get() = sp.getString("ignored", "") ?: ""
        set(v) { sp.edit().putString("ignored", v).apply() }

    /** Returns false if this code was already seen. */
    fun enqueue(p: Payment): Boolean = synchronized(LOCK) {
        val seen = JSONArray(sp.getString("seen", "[]"))
        for (i in 0 until seen.length()) if (seen.getString(i) == p.code) return false
        val kept = JSONArray()
        val from = maxOf(0, seen.length() - 499)
        for (i in from until seen.length()) kept.put(seen.getString(i))
        kept.put(p.code)

        val q = JSONArray(sp.getString("queue", "[]"))
        q.put(
            JSONObject()
                .put("id", newId())
                .put("pc", p.code)
                .put("pa", p.amount)
                .put("pt", p.timeMs)
                .put("t", System.currentTimeMillis())
        )
        sp.edit()
            .putString("seen", kept.toString())
            .putString("queue", q.toString())
            .putString("last", JSONObject().put("a", p.amount).put("t", p.timeMs).toString())
            .apply()
        true
    }

    fun pending(): List<JSONObject> = synchronized(LOCK) {
        val q = JSONArray(sp.getString("queue", "[]"))
        (0 until q.length()).map { q.getJSONObject(it) }
    }

    fun queuedCount(): Int = pending().size

    fun remove(ids: Set<Long>) = synchronized(LOCK) {
        val q = JSONArray(sp.getString("queue", "[]"))
        val keep = JSONArray()
        for (i in 0 until q.length()) {
            val o = q.getJSONObject(i)
            if (!ids.contains(o.getLong("id"))) keep.put(o)
        }
        sp.edit().putString("queue", keep.toString()).apply()
    }

    /** Amount and message time of the latest payment read, or null. */
    fun last(): Pair<Double, Long>? {
        val s = sp.getString("last", null) ?: return null
        val o = JSONObject(s)
        return Pair(o.getDouble("a"), o.getLong("t"))
    }

    companion object {
        private val LOCK = Any()
        /** Same idea as the web app's ids: time in milliseconds times 1000 plus a random part. */
        fun newId(): Long = System.currentTimeMillis() * 1000 + (0..999).random()
    }
}
