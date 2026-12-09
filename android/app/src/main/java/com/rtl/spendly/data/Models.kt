package com.rtl.spendly.data

import org.json.JSONArray
import org.json.JSONObject

data class User(
    val id: Long,
    val name: String,
    val email: String,
    val currency: String,
    val monthlyIncome: Long,
    val onboarded: Boolean,
    val provider: String,
) {
    val firstName: String get() = name.trim().split(" ").firstOrNull().orEmpty().ifBlank { "there" }
    val isGoogle: Boolean get() = provider == "google.com"
}

data class Category(val id: Long, val name: String, val icon: String, val color: String, val archived: Boolean)

data class CategoryStat(
    val id: Long?,
    val name: String,
    val icon: String,
    val color: String,
    val spent: Long,
    val count: Int,
    val last: Long,
    val budget: Long,
    val share: Double,
)

data class Summary(
    val income: Long,
    val spent: Long,
    val remaining: Long,
    val dailyAverage: Long,
    val forecast: Long,
    val daysLeft: Int,
    val safeToday: Long,
    val forecastReliable: Boolean,
    val savingsRate: Double?,
    val changeVsLastMonth: Double?,
    val budgetTotal: Long,
    val budgetUsed: Double,
    val billsDueRest: Long,
    val goalMonthly: Long,
    val lastMonthSpent: Long,
)

data class LineItem(val name: String, val qty: Double, val amount: Long)

data class Expense(
    val id: Long,
    val amount: Long,
    val date: String,
    val merchant: String?,
    val note: String?,
    val categoryId: Long?,
    val paymentMethod: String,
    val source: String,
    val items: List<LineItem>,
    val receiptUrl: String?,
    val billId: Long?,
)

data class Bill(
    val id: Long,
    val name: String,
    val amount: Long,
    val categoryId: Long?,
    val frequency: String,
    val nextDue: String,
    val active: Boolean,
)

data class Goal(
    val id: Long,
    val name: String,
    val target: Long,
    val saved: Long,
    val targetDate: String?,
    val emoji: String,
    val monthly: Long,
)

data class TrendPoint(val month: String, val total: Long)
data class DailyPoint(val day: Int, val amount: Long, val cumulative: Long?)
data class Tip(val title: String, val body: String)
data class AiBrief(val headline: String?, val summary: String?, val tips: List<Tip>)
data class MerchantTotal(val merchant: String, val total: Long, val count: Int)
data class BigExpense(val merchant: String?, val amount: Long, val date: String)

data class Overview(
    val month: String,
    val currency: String,
    val summary: Summary,
    val categories: List<CategoryStat>,
    val trend: List<TrendPoint>,
    val daily: List<DailyPoint>,
    val bills: List<Bill>,
    val goals: List<Goal>,
    val recent: List<Expense>,
)

data class Insights(
    val month: String,
    val summary: Summary,
    val categories: List<CategoryStat>,
    val trend: List<TrendPoint>,
    val topMerchants: List<MerchantTotal>,
    val biggest: List<BigExpense>,
    val tips: List<Tip>,
    val ai: AiBrief?,
    val aiEnabled: Boolean,
)

data class ReceiptDraft(
    val amount: Double?,
    val date: String?,
    val merchant: String,
    val categoryId: Long?,
    val paymentMethod: String,
    val items: List<LineItem>,
    val confidence: Map<String, Double>,
)

data class ScanResult(
    val fileId: String?,
    val receiptUrl: String?,
    val draft: ReceiptDraft?,
    val warnings: List<String>,
    val message: String?,
)

// ---------- JSON helpers (org.json returns "null" strings for nulls, so be explicit) ----------

fun JSONObject.str(key: String): String? = if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotEmpty() } else null
fun JSONObject.long(key: String, fallback: Long = 0L): Long = if (has(key) && !isNull(key)) optDouble(key, fallback.toDouble()).let { if (it.isNaN()) fallback else Math.round(it) } else fallback
fun JSONObject.longOrNull(key: String): Long? = if (has(key) && !isNull(key)) optDouble(key).takeUnless { it.isNaN() }?.let { Math.round(it) } else null
fun JSONObject.dbl(key: String): Double? = if (has(key) && !isNull(key)) optDouble(key).takeUnless { it.isNaN() } else null
fun JSONObject.bool(key: String): Boolean = if (has(key) && !isNull(key)) optBoolean(key) else false

inline fun <T> JSONArray?.mapObjects(f: (JSONObject) -> T): List<T> {
    if (this == null) return emptyList()
    return (0 until length()).mapNotNull { i -> optJSONObject(i)?.let(f) }
}

fun JSONArray?.strings(): List<String> = if (this == null) emptyList() else (0 until length()).map { optString(it) }.filter { it.isNotBlank() }

object Parse {
    fun user(o: JSONObject) = User(
        id = o.long("id"),
        name = o.str("name") ?: "",
        email = o.str("email") ?: "",
        currency = o.str("currency") ?: "PKR",
        monthlyIncome = o.long("monthlyIncome"),
        onboarded = o.bool("onboarded"),
        provider = o.str("provider") ?: "password",
    )

    fun category(o: JSONObject) = Category(o.long("id"), o.str("name") ?: "", o.str("icon") ?: "circle", o.str("color") ?: "#94A3B8", o.bool("archived"))

    fun stat(o: JSONObject) = CategoryStat(
        id = o.longOrNull("id"), name = o.str("name") ?: "", icon = o.str("icon") ?: "circle", color = o.str("color") ?: "#94A3B8",
        spent = o.long("spent"), count = o.optInt("count"), last = o.long("last"), budget = o.long("budget"), share = o.dbl("share") ?: 0.0,
    )

    fun summary(o: JSONObject) = Summary(
        income = o.long("income"), spent = o.long("spent"), remaining = o.long("remaining"), dailyAverage = o.long("dailyAverage"),
        forecast = o.long("forecast"), daysLeft = o.optInt("daysLeft"), safeToday = o.long("safeToday"), forecastReliable = o.bool("forecastReliable"),
        savingsRate = o.dbl("savingsRate"), changeVsLastMonth = o.dbl("changeVsLastMonth"), budgetTotal = o.long("budgetTotal"),
        budgetUsed = o.dbl("budgetUsed") ?: 0.0, billsDueRest = o.long("billsDueRest"), goalMonthly = o.long("goalMonthly"), lastMonthSpent = o.long("lastMonthSpent"),
    )

    fun item(o: JSONObject) = LineItem(o.str("name") ?: "", o.dbl("qty") ?: 1.0, o.long("amount"))

    fun expense(o: JSONObject) = Expense(
        id = o.long("id"), amount = o.long("amount"), date = o.str("date") ?: "", merchant = o.str("merchant"), note = o.str("note"),
        categoryId = o.longOrNull("categoryId"), paymentMethod = o.str("paymentMethod") ?: "cash", source = o.str("source") ?: "manual",
        items = o.optJSONArray("items").mapObjects(::item), receiptUrl = o.str("receiptUrl"), billId = o.longOrNull("billId"),
    )

    fun bill(o: JSONObject) = Bill(o.long("id"), o.str("name") ?: "", o.long("amount"), o.longOrNull("categoryId"), o.str("frequency") ?: "monthly", o.str("nextDue") ?: "", o.optBoolean("active", true))

    fun goal(o: JSONObject) = Goal(o.long("id"), o.str("name") ?: "", o.long("target"), o.long("saved"), o.str("targetDate"), o.str("emoji") ?: "🎯", o.long("monthly"))

    fun trend(o: JSONObject) = TrendPoint(o.str("month") ?: "", o.long("total"))
    fun tip(o: JSONObject) = Tip(o.str("title") ?: "", o.str("body") ?: "")

    fun overview(o: JSONObject) = Overview(
        month = o.str("month") ?: "", currency = o.str("currency") ?: "PKR", summary = summary(o.getJSONObject("summary")),
        categories = o.optJSONArray("categories").mapObjects(::stat), trend = o.optJSONArray("trend").mapObjects(::trend),
        daily = o.optJSONArray("daily").mapObjects { DailyPoint(it.optInt("day"), it.long("amount"), it.longOrNull("cumulative")) },
        bills = o.optJSONArray("bills").mapObjects(::bill), goals = o.optJSONArray("goals").mapObjects(::goal),
        recent = o.optJSONArray("recent").mapObjects(::expense),
    )

    fun insights(o: JSONObject) = Insights(
        month = o.str("month") ?: "", summary = summary(o.getJSONObject("summary")), categories = o.optJSONArray("categories").mapObjects(::stat),
        trend = o.optJSONArray("trend").mapObjects(::trend),
        topMerchants = o.optJSONArray("topMerchants").mapObjects { MerchantTotal(it.str("merchant") ?: "", it.long("total"), it.optInt("count")) },
        biggest = o.optJSONArray("biggest").mapObjects { BigExpense(it.str("merchant"), it.long("amount"), it.str("date") ?: "") },
        tips = o.optJSONArray("tips").mapObjects(::tip),
        ai = o.optJSONObject("ai")?.let { AiBrief(it.str("headline"), it.str("summary"), it.optJSONArray("tips").mapObjects(::tip)) },
        aiEnabled = o.bool("aiEnabled"),
    )

    fun scan(o: JSONObject): ScanResult {
        val d = o.optJSONObject("draft")
        val draft = d?.let {
            val conf = mutableMapOf<String, Double>()
            it.optJSONObject("confidence")?.let { c -> c.keys().forEach { k -> c.dbl(k)?.let { v -> conf[k] = v } } }
            ReceiptDraft(
                amount = it.dbl("amount"), date = it.str("date"), merchant = it.str("merchant") ?: "", categoryId = it.longOrNull("categoryId"),
                paymentMethod = it.str("paymentMethod") ?: "cash",
                // Line items from a scan arrive in major units.
                items = it.optJSONArray("items").mapObjects { i -> LineItem(i.str("name") ?: "", i.dbl("qty") ?: 1.0, Math.round((i.dbl("amount") ?: 0.0) * 100)) },
                confidence = conf,
            )
        }
        return ScanResult(o.str("fileId"), o.str("receiptUrl"), draft, o.optJSONArray("warnings").strings(), o.str("message"))
    }
}
