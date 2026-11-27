package com.compsavvy.expensedown.core

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.compsavvy.expensedown.data.Txn
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Export {
    fun csv(list: List<Txn>): String {
        val f = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        fun q(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
        val sb = StringBuilder("Date,Type,Amount,Merchant,Category,Source,Note\n")
        for (t in list) {
            sb.append(f.format(Date(t.dateMillis))).append(',').append(t.type).append(',').append(t.amount).append(',')
                .append(q(t.merchant)).append(',').append(q(t.category)).append(',').append(t.source).append(',')
                .append(q(t.note)).append('\n')
        }
        return sb.toString()
    }

    fun toUri(ctx: Context, list: List<Txn>): Uri {
        val dir = File(ctx.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "expencedown-export.csv")
        file.writeText(csv(list))
        return FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
    }
}
