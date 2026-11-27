package com.compsavvy.expensedown.core

import android.content.Context
import com.compsavvy.expensedown.data.AppDb
import com.compsavvy.expensedown.data.Txn
import com.compsavvy.expensedown.data.UserPrefs

data class IngestResult(val added: Int, val pending: Int, val duplicates: Int, val skipped: Int, val needCheck: Int)

/**
 * Single entry point for everything that creates entries automatically (screenshots, notifications, SMS,
 * shared text). Decides between "approval queue" and "added directly" according to the user's setting.
 */
object Ingest {
    suspend fun save(ctx: Context, drafts: List<Draft>, source: String, recentWindowMs: Long = 0L): IngestResult {
        val dao = AppDb.get(ctx).dao()
        val autoAdd = UserPrefs.get(ctx).value.autoAdd
        val rows = ArrayList<Txn>()
        var skipped = 0
        var dupCount = 0

        for (d in drafts) {
            if (recentWindowMs > 0 && d.amount > 0 &&
                dao.countRecent(d.amount, d.type, System.currentTimeMillis() - recentWindowMs) > 0
            ) {
                skipped++            // same payment already captured (e.g. notification + SMS for one payment)
                continue
            }
            val category = dao.rule(Categorizer.key(d.merchant))?.category ?: Categorizer.guess(d.merchant, d.type)
            val dayStart = Times.startOfDay(d.dateMillis)
            val dayEnd = Times.addDays(dayStart, 1)
            val inDb = d.amount > 0 && dao.countSimilar(d.merchant, d.amount, d.type, dayStart, dayEnd) > 0
            val inBatch = rows.any {
                it.merchant.equals(d.merchant, true) && it.amount == d.amount && it.type == d.type &&
                    Times.startOfDay(it.dateMillis) == dayStart
            }
            val dup = inDb || inBatch
            if (dup) dupCount++
            val needsCheck = d.uncertain || d.amount <= 0.0
            rows.add(
                Txn(
                    amount = d.amount, type = d.type, merchant = d.merchant, category = category, note = d.note,
                    dateMillis = d.dateMillis, source = source,
                    // anything doubtful always waits for a human, even in auto-add mode
                    pending = !autoAdd || needsCheck || dup,
                    needsCheck = needsCheck, duplicateHint = dup
                )
            )
        }
        if (rows.isNotEmpty()) dao.insertAll(rows)
        return IngestResult(
            added = rows.count { !it.pending }, pending = rows.count { it.pending },
            duplicates = dupCount, skipped = skipped, needCheck = rows.count { it.needsCheck }
        )
    }
}
