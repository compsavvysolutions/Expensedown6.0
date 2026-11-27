package com.compsavvy.expensedown.core

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Fmt {
    fun money(v: Double, symbol: String = "₹"): String {
        val nf = NumberFormat.getNumberInstance(Locale("en", "IN"))
        nf.maximumFractionDigits = 2
        nf.minimumFractionDigits = if (v % 1.0 == 0.0) 0 else 2
        return symbol + nf.format(v)
    }

    fun compact(v: Double): String = when {
        v >= 1e7 -> String.format(Locale.US, "%.1fCr", v / 1e7)
        v >= 1e5 -> String.format(Locale.US, "%.1fL", v / 1e5)
        v >= 1e3 -> String.format(Locale.US, "%.1fK", v / 1e3)
        else -> v.toLong().toString()
    }

    fun greeting(hour: Int): String = when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..20 -> "Good evening"
        else -> "Good night"
    }

    fun greetingEmoji(hour: Int): String = when (hour) {
        in 5..11 -> "🌅"
        in 12..16 -> "☀️"
        in 17..20 -> "🌇"
        else -> "🌙"
    }

    fun date(ms: Long): String = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(ms))
    fun shortDate(ms: Long): String = SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(ms))
    fun month(ms: Long): String = SimpleDateFormat("MMM", Locale.getDefault()).format(Date(ms))
    fun monthYear(ms: Long): String = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(ms))
    fun weekday(ms: Long): String = SimpleDateFormat("EEE", Locale.getDefault()).format(Date(ms))

    fun dayHeader(ms: Long, now: Long): String {
        val today = Times.startOfDay(now)
        val d = Times.startOfDay(ms)
        return when (d) {
            today -> "Today"
            Times.addDays(today, -1) -> "Yesterday"
            else -> SimpleDateFormat("EEE, dd MMM", Locale.getDefault()).format(Date(ms))
        }
    }
}

object Times {
    private fun cal(ms: Long): Calendar = Calendar.getInstance().also { it.timeInMillis = ms }

    fun startOfDay(ms: Long): Long {
        val c = cal(ms)
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    fun addDays(ms: Long, n: Int): Long {
        val c = cal(ms)
        c.add(Calendar.DAY_OF_YEAR, n)
        return c.timeInMillis
    }

    fun addMonths(ms: Long, n: Int): Long {
        val c = cal(ms)
        c.add(Calendar.MONTH, n)
        return c.timeInMillis
    }

    fun startOfWeek(ms: Long): Long {
        val c = cal(startOfDay(ms))
        val diff = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7      // Monday = 0
        c.add(Calendar.DAY_OF_YEAR, -diff)
        return c.timeInMillis
    }

    fun startOfMonth(ms: Long): Long {
        val c = cal(startOfDay(ms))
        c.set(Calendar.DAY_OF_MONTH, 1)
        return c.timeInMillis
    }

    fun startOfYear(ms: Long): Long {
        val c = cal(startOfDay(ms))
        c.set(Calendar.DAY_OF_YEAR, 1)
        return c.timeInMillis
    }

    fun hourOfDay(ms: Long): Int = cal(ms).get(Calendar.HOUR_OF_DAY)

    fun noonOf(year: Int, month: Int, day: Int): Long {
        val c = Calendar.getInstance()
        c.clear()
        c.set(year, month, day, 12, 0, 0)
        return c.timeInMillis
    }

    /** Material3 date pickers speak UTC midnight; convert to/from local noon. */
    fun utcMidnightToLocalNoon(utcMs: Long): Long {
        val u = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).also { it.timeInMillis = utcMs }
        return noonOf(u.get(Calendar.YEAR), u.get(Calendar.MONTH), u.get(Calendar.DAY_OF_MONTH))
    }

    fun localToUtcMidnight(ms: Long): Long {
        val l = cal(ms)
        val u = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        u.clear()
        u.set(l.get(Calendar.YEAR), l.get(Calendar.MONTH), l.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
        return u.timeInMillis
    }
}
