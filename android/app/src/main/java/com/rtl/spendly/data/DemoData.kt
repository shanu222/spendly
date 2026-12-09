package com.rtl.spendly.data

import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth

/** Sample data for the demo build only (used for screenshots and store listing). Never active in release builds. */
class DemoInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val req = chain.request()
        val path = req.url.encodedPath
        val body = when {
            path == "/me" -> JSONObject().put("user", user()).put("features", JSONObject().put("ai", true).put("ads", true))
            path == "/categories" -> JSONObject().put("categories", JSONArray(CATS.mapIndexed { i, c -> JSONObject().put("id", i + 1).put("name", c[0]).put("icon", c[1]).put("color", c[2]).put("archived", false) }))
            path == "/overview" -> overview()
            path == "/insights" -> insights()
            path == "/expenses" -> JSONObject().put("expenses", JSONArray(expenses()))
            path == "/goals" -> JSONObject().put("goals", JSONArray(goals()))
            path == "/bills" -> JSONObject().put("bills", JSONArray(bills()))
            path == "/chat" -> JSONObject().put("answer", "Groceries took the biggest share this month at Rs 38,450, about 27% of your spending. Eating out is next at Rs 21,300, which is Rs 4,100 more than last month.")
            else -> JSONObject().put("ok", true)
        }
        return Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(200).message("OK")
            .body(body.toString().toResponseBody("application/json".toMediaType())).build()
    }

    private val month = YearMonth.now()
    private val today = LocalDate.now()
    private fun day(d: Int) = month.atDay(d.coerceIn(1, today.dayOfMonth)).toString()

    private fun user() = JSONObject().put("id", 1).put("name", "Sara Ahmed").put("email", "sara.ahmed@gmail.com").put("currency", "PKR")
        .put("monthlyIncome", 24_500_000).put("onboarded", true).put("provider", "google.com")

    private val spent = mapOf(1 to 3_845_000L, 2 to 2_130_000L, 3 to 1_620_000L, 4 to 1_480_000L, 5 to 4_500_000L, 6 to 960_000L, 7 to 350_000L, 10 to 289_900L, 9 to 120_000L)
    private val last = mapOf(1 to 3_610_000L, 2 to 1_720_000L, 3 to 1_540_000L, 4 to 1_390_000L, 5 to 4_500_000L, 6 to 1_480_000L, 7 to 0L, 10 to 289_900L, 9 to 240_000L)
    private val budgets = mapOf(1 to 4_000_000L, 2 to 1_800_000L, 3 to 2_000_000L, 4 to 1_600_000L, 5 to 4_500_000L, 6 to 1_500_000L, 7 to 600_000L, 10 to 300_000L, 9 to 500_000L)
    private val total get() = spent.values.sum()

    private fun cats(): JSONArray = JSONArray(
        CATS.mapIndexed { i, c ->
            val id = i + 1
            JSONObject().put("id", id).put("name", c[0]).put("icon", c[1]).put("color", c[2]).put("spent", spent[id] ?: 0).put("count", if (spent[id] != null) 3 + id % 5 else 0)
                .put("last", last[id] ?: 0).put("budget", budgets[id] ?: 0).put("share", ((spent[id] ?: 0) * 1000 / total) / 10.0)
        }.sortedByDescending { it.optLong("spent") },
    )

    private fun summary(): JSONObject {
        val days = month.lengthOfMonth(); val elapsed = today.dayOfMonth; val left = days - elapsed
        val income = 24_500_000L
        val dailyAvg = (total - 4_500_000L) / elapsed
        val bills = 650_000L
        val goal = 1_500_000L
        return JSONObject().put("income", income).put("spent", total).put("remaining", income - total).put("dailyAverage", dailyAvg)
            .put("forecast", minOf(total + dailyAvg * left / 3 + bills, 21_480_000L)).put("daysLeft", left).put("safeToday", ((income - goal - bills - total) / (left + 1)).coerceAtLeast(0))
            .put("forecastReliable", true).put("savingsRate", ((income - total) * 1000 / income) / 10.0).put("changeVsLastMonth", 8.4)
            .put("budgetTotal", budgets.values.sum()).put("budgetUsed", (total * 1000 / budgets.values.sum()) / 10.0)
            .put("billsDueRest", bills).put("goalMonthly", goal).put("lastMonthSpent", 13_170_000)
    }

    private fun trend(): JSONArray = JSONArray((5 downTo 0).map { i ->
        JSONObject().put("month", month.minusMonths(i.toLong()).toString()).put("total", listOf(12_400_000, 14_950_000, 11_800_000, 13_600_000, 13_170_000, total)[5 - i])
    })

    private fun daily(): JSONArray {
        var run = 0L
        val pattern = listOf(420_000, 0, 1_250_000, 180_000, 4_500_000, 230_000, 90_000, 610_000, 0, 1_120_000, 340_000, 260_000, 0, 880_000)
        return JSONArray((1..month.lengthOfMonth()).map { d ->
            val amt = if (d <= today.dayOfMonth) pattern[(d - 1) % pattern.size].toLong() else 0L
            if (d <= today.dayOfMonth) run += amt
            JSONObject().put("day", d).put("amount", amt).put("cumulative", if (d <= today.dayOfMonth) (run * total / maxOf(1, sumTo(today.dayOfMonth, pattern))) else JSONObject.NULL)
        })
    }
    private fun sumTo(n: Int, p: List<Int>) = (1..n).sumOf { p[(it - 1) % p.size].toLong() }

    private fun expenses(): List<JSONObject> = listOf(
        ex(1, 684_000, day(today.dayOfMonth), "Imtiaz Super Market", 1, "card", true),
        ex(2, 145_000, day(today.dayOfMonth), "Gloria Jean's", 2, "card", false),
        ex(3, 520_000, day(today.dayOfMonth - 1), "PSO Fuel Station", 3, "cash", true),
        ex(4, 289_900, day(today.dayOfMonth - 1), "Netflix", 10, "card", false),
        ex(5, 1_480_000, day(today.dayOfMonth - 2), "IESCO Electricity", 4, "bank_transfer", true),
        ex(6, 320_000, day(today.dayOfMonth - 3), "Savour Foods", 2, "wallet", false),
        ex(7, 960_000, day(today.dayOfMonth - 4), "Khaadi", 6, "card", true),
        ex(8, 350_000, day(today.dayOfMonth - 5), "Shifa Pharmacy", 7, "cash", false),
    )
    private fun ex(id: Int, amount: Long, date: String, merchant: String, cat: Int, pay: String, receipt: Boolean) = JSONObject()
        .put("id", id).put("amount", amount).put("date", date).put("merchant", merchant).put("note", JSONObject.NULL).put("categoryId", cat)
        .put("paymentMethod", pay).put("source", if (receipt) "receipt" else "manual").put("items", JSONArray()).put("receiptUrl", JSONObject.NULL).put("billId", JSONObject.NULL)

    private fun goals() = listOf(
        JSONObject().put("id", 1).put("name", "Emergency fund").put("target", 45_000_000).put("saved", 27_500_000).put("targetDate", today.plusMonths(10).toString()).put("emoji", "🛟").put("monthly", 1_750_000),
        JSONObject().put("id", 2).put("name", "Umrah").put("target", 60_000_000).put("saved", 12_000_000).put("targetDate", today.plusMonths(20).toString()).put("emoji", "🕋").put("monthly", 2_400_000),
        JSONObject().put("id", 3).put("name", "New laptop").put("target", 25_000_000).put("saved", 25_000_000).put("targetDate", JSONObject.NULL).put("emoji", "💻").put("monthly", 0),
    )

    private fun bills() = listOf(
        JSONObject().put("id", 1).put("name", "Internet (Nayatel)").put("amount", 450_000).put("categoryId", 4).put("frequency", "monthly").put("nextDue", today.plusDays(1).toString()).put("active", true),
        JSONObject().put("id", 2).put("name", "Netflix").put("amount", 289_900).put("categoryId", 10).put("frequency", "monthly").put("nextDue", today.plusDays(6).toString()).put("active", true),
        JSONObject().put("id", 3).put("name", "House rent").put("amount", 4_500_000).put("categoryId", 5).put("frequency", "monthly").put("nextDue", today.plusDays(19).toString()).put("active", true),
        JSONObject().put("id", 4).put("name", "Car insurance").put("amount", 3_600_000).put("categoryId", 3).put("frequency", "yearly").put("nextDue", today.plusDays(74).toString()).put("active", true),
    )

    private fun overview() = JSONObject().put("month", month.toString()).put("currency", "PKR").put("summary", summary()).put("categories", cats())
        .put("trend", trend()).put("daily", daily()).put("bills", JSONArray(bills())).put("goals", JSONArray(goals())).put("recent", JSONArray(expenses().take(6)))

    private fun insights() = JSONObject().put("month", month.toString()).put("currency", "PKR").put("summary", summary()).put("categories", cats()).put("trend", trend())
        .put("topMerchants", JSONArray(listOf(
            JSONObject().put("merchant", "Imtiaz Super Market").put("total", 2_310_000).put("count", 4),
            JSONObject().put("merchant", "PSO Fuel Station").put("total", 1_620_000).put("count", 5),
            JSONObject().put("merchant", "Savour Foods").put("total", 840_000).put("count", 3),
        )))
        .put("biggest", JSONArray(listOf(
            JSONObject().put("merchant", "House rent").put("amount", 4_500_000).put("date", day(2)),
            JSONObject().put("merchant", "IESCO Electricity").put("amount", 1_480_000).put("date", day(today.dayOfMonth - 2)),
            JSONObject().put("merchant", "Khaadi").put("amount", 960_000).put("date", day(today.dayOfMonth - 4)),
        )))
        .put("tips", JSONArray()).put("aiEnabled", true)
        .put("ai", JSONObject().put("headline", "Steady month, with eating out creeping up").put("summary", "You've spent Rs 1.53 lakh so far, about 8% more than at this point last month. Rent and groceries are on plan; eating out is the category that moved most.")
            .put("tips", JSONArray(listOf(
                JSONObject().put("title", "Eating out is up 24%").put("body", "You've spent Rs 21,300 on eating out against Rs 17,200 last month. Bringing it back to last month's level saves about Rs 4,100."),
                JSONObject().put("title", "Shopping is well under budget").put("body", "Clothing and shopping came in at Rs 9,600, Rs 5,400 below your limit. A good month to move that into the emergency fund."),
            ))))

    companion object {
        val CATS = listOf(
            listOf("Groceries", "shopping-basket", "#16A34A"), listOf("Eating out", "utensils", "#F97316"), listOf("Transport & fuel", "car", "#0EA5E9"),
            listOf("Bills & utilities", "zap", "#EAB308"), listOf("Rent & home", "home", "#8B5CF6"), listOf("Shopping", "shopping-bag", "#EC4899"),
            listOf("Health", "heart-pulse", "#EF4444"), listOf("Education", "graduation-cap", "#6366F1"), listOf("Entertainment", "clapperboard", "#14B8A6"),
            listOf("Subscriptions", "repeat", "#A855F7"), listOf("Travel", "plane", "#06B6D4"), listOf("Family & gifts", "gift", "#F43F5E"),
            listOf("Business", "briefcase", "#64748B"), listOf("Other", "circle-dashed", "#94A3B8"),
        )
    }
}
