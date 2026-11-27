package com.compsavvy.expensedown.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Optional: if the user stores a Gemini API key in Settings, messages in ANY language are interpreted by
 * Gemini. Returns null on any failure so the caller can fall back to the offline FreeTextParser.
 */
object GeminiClient {
    suspend fun extract(text: String, apiKey: String, model: String, now: Long): List<Draft>? =
        withContext(Dispatchers.IO) {
            try {
                val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(now))
                val prompt = "You extract personal expense and income entries from a user's message written in ANY language. " +
                    "Reply with ONLY JSON: {\"entries\":[{\"amount\":number,\"type\":\"EXPENSE\" or \"INCOME\"," +
                    "\"title\":\"short title\",\"date\":\"yyyy-MM-dd\" or null}]}. Today is $today. " +
                    "Money the user received (salary, refund, someone paid them) is INCOME; everything else is EXPENSE. " +
                    "If there is no money amount return {\"entries\":[]}.\n\nMessage:\n$text"
                val part = JSONObject().put("text", prompt)
                val body = JSONObject()
                    .put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(part))))
                    .put("generationConfig", JSONObject().put("responseMimeType", "application/json"))
                val conn = (URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
                    .openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("x-goog-api-key", apiKey)
                }
                conn.outputStream.use { it.write(body.toString().toByteArray()) }
                if (conn.responseCode != 200) return@withContext null
                val resp = conn.inputStream.bufferedReader().use { it.readText() }
                val out = JSONObject(resp).getJSONArray("candidates").getJSONObject(0)
                    .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
                val json = out.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
                val arr = JSONObject(json).getJSONArray("entries")
                val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val drafts = ArrayList<Draft>()
                for (i in 0 until arr.length()) {
                    val e = arr.getJSONObject(i)
                    val amount = e.optDouble("amount", 0.0)
                    if (amount <= 0.0) continue
                    val type = if (e.optString("type").uppercase(Locale.ROOT) == "INCOME") "INCOME" else "EXPENSE"
                    val title = e.optString("title").ifBlank { if (type == "INCOME") "Income" else "Expense" }
                    val ds = if (e.isNull("date")) "" else e.optString("date")
                    val parsed = if (ds.isNotBlank()) runCatching { dateFmt.parse(ds)?.time }.getOrNull() else null
                    val date = parsed?.let { Times.startOfDay(it) + 12 * 3_600_000L } ?: now
                    drafts.add(Draft(amount, type, title, date, false, text.take(140)))
                }
                drafts
            } catch (e: Exception) {
                null
            }
        }
}
