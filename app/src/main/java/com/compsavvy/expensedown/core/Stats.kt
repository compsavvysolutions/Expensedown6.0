package com.compsavvy.expensedown.core

import com.compsavvy.expensedown.data.Settings
import com.compsavvy.expensedown.data.Txn

data class Slice(val label: String, val value: Double, val color: Int)

/** level: 0 = comfortable, 1 = nearing the limit (>= 75%), 2 = exceeded. */
data class LimitStatus(val label: String, val limit: Double, val spent: Double) {
    val ratio: Double get() = if (limit > 0) spent / limit else 0.0
    val level: Int get() = when {
        ratio >= 1.0 -> 2
        ratio >= 0.75 -> 1
        else -> 0
    }
}

data class MonthPoint(val label: String, val expense: Double, val income: Double)

data class Dashboard(
    val today: Double = 0.0,
    val week: Double = 0.0,
    val month: Double = 0.0,
    val year: Double = 0.0,
    val monthIncome: Double = 0.0,
    val prevMonth: Double = 0.0,
    val last7: List<Pair<String, Double>> = emptyList(),
    val months: List<MonthPoint> = emptyList(),
    val categories: List<Slice> = emptyList(),
    val topMerchants: List<Pair<String, Double>> = emptyList(),
    val limits: List<LimitStatus> = emptyList(),
    val recent: List<Txn> = emptyList()
)

object Stats {
    /** Only EXPENSE rows count as spending. Received money (INCOME) is never added to expenses. */
    fun expenseSum(all: List<Txn>, from: Long, to: Long): Double =
        all.filter { it.type == "EXPENSE" && it.dateMillis in from until to }.sumOf { it.amount }

    fun incomeSum(all: List<Txn>, from: Long, to: Long): Double =
        all.filter { it.type == "INCOME" && it.dateMillis in from until to }.sumOf { it.amount }

    fun slices(expenses: List<Txn>): List<Slice> =
        expenses.groupBy { it.category }
            .map { (cat, rows) -> Slice(cat, rows.sumOf { it.amount }, Categories.find(cat).color) }
            .sortedByDescending { it.value }

    fun topMerchants(expenses: List<Txn>, n: Int = 5): List<Pair<String, Double>> =
        expenses.groupBy { it.merchant.trim().lowercase() }
            .map { (_, rows) -> rows.first().merchant to rows.sumOf { it.amount } }
            .sortedByDescending { it.second }.take(n)

    fun dashboard(all: List<Txn>, s: Settings, now: Long): Dashboard {
        val dayStart = Times.startOfDay(now)
        val dayEnd = Times.addDays(dayStart, 1)
        val weekStart = Times.startOfWeek(now)
        val monthStart = Times.startOfMonth(now)
        val monthEnd = Times.addMonths(monthStart, 1)
        val yearStart = Times.startOfYear(now)
        val yearEnd = Times.addMonths(yearStart, 12)

        val today = expenseSum(all, dayStart, dayEnd)
        val week = expenseSum(all, weekStart, Times.addDays(weekStart, 7))
        val month = expenseSum(all, monthStart, monthEnd)
        val year = expenseSum(all, yearStart, yearEnd)

        val last7 = (6 downTo 0).map { i ->
            val d = Times.addDays(dayStart, -i)
            Fmt.weekday(d) to expenseSum(all, d, Times.addDays(d, 1))
        }
        val months = (5 downTo 0).map { i ->
            val st = Times.addMonths(monthStart, -i)
            val en = Times.addMonths(st, 1)
            MonthPoint(Fmt.month(st), expenseSum(all, st, en), incomeSum(all, st, en))
        }
        val monthExpenses = all.filter { it.type == "EXPENSE" && it.dateMillis in monthStart until monthEnd }

        val limits = buildList {
            if (s.dailyLimit > 0) add(LimitStatus("Daily", s.dailyLimit, today))
            if (s.weeklyLimit > 0) add(LimitStatus("Weekly", s.weeklyLimit, week))
            if (s.monthlyLimit > 0) add(LimitStatus("Monthly", s.monthlyLimit, month))
            if (s.yearlyLimit > 0) add(LimitStatus("Yearly", s.yearlyLimit, year))
        }
        return Dashboard(
            today = today, week = week, month = month, year = year,
            monthIncome = incomeSum(all, monthStart, monthEnd),
            prevMonth = months.getOrNull(4)?.expense ?: 0.0,
            last7 = last7, months = months,
            categories = slices(monthExpenses),
            topMerchants = topMerchants(monthExpenses),
            limits = limits,
            recent = all.take(6)
        )
    }
}
