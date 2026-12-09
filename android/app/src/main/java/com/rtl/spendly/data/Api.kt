package com.rtl.spendly.data

import com.rtl.spendly.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class ApiException(message: String, val status: Int = 0, val code: String? = null) : Exception(message)

/** Talks to the Spendly API (the same backend the web app uses). */
class Api(private val session: Session, private val onSignedOut: (String) -> Unit) {
    private val base = BuildConfig.API_URL.trimEnd('/')
    private val json = "application/json; charset=utf-8".toMediaType()

    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS) // reading a receipt can take a while
        .writeTimeout(60, TimeUnit.SECONDS)
        .apply { if (BuildConfig.DEMO) addInterceptor(DemoInterceptor()) }
        .build()

    private suspend fun call(method: String, path: String, body: RequestBody? = null, auth: Boolean = true): JSONObject = withContext(Dispatchers.IO) {
        val token = if (auth) session.token else null
        val req = Request.Builder().url(base + path).method(method, body ?: if (method == "GET" || method == "DELETE") null else "{}".toRequestBody(json))
            .header("Accept", "application/json")
            .apply { if (token != null) header("Authorization", "Bearer $token") }
            .build()
        val res = try {
            http.newCall(req).execute()
        } catch (e: IOException) {
            throw ApiException("Can't reach Spendly right now. Check your connection and try again.")
        }
        res.use {
            val text = it.body?.string().orEmpty()
            val obj = runCatching { JSONObject(text) }.getOrElse { JSONObject() }
            if (!it.isSuccessful) {
                val msg = obj.str("error") ?: "Something went wrong. Please try again."
                if (it.code == 401 && token != null) {
                    // Session ended, or the account was suspended or removed by an administrator.
                    session.clearAccount()
                    onSignedOut(msg)
                }
                throw ApiException(msg, it.code, obj.str("code"))
            }
            obj
        }
    }

    private fun body(vararg pairs: Pair<String, Any?>): RequestBody {
        val o = JSONObject()
        pairs.forEach { (k, v) -> o.put(k, v ?: JSONObject.NULL) }
        return o.toString().toRequestBody(json)
    }
    private fun body(o: JSONObject): RequestBody = o.toString().toRequestBody(json)

    // ---- auth ----
    suspend fun exchange(idToken: String, name: String?): Pair<String, User> {
        val r = call("POST", "/auth/firebase", body("idToken" to idToken, "name" to name), auth = false)
        return r.getString("token") to Parse.user(r.getJSONObject("user"))
    }
    suspend fun signInMethod(email: String): String? = runCatching { call("POST", "/auth/method", body("email" to email), auth = false).str("method") }.getOrNull()
    /** Spendly's branded confirmation email. Returns false when the app should fall back to Firebase's own email. */
    suspend fun sendVerification(idToken: String, name: String?): Boolean = try {
        call("POST", "/auth/send-verification", body("idToken" to idToken, "name" to name), auth = false); true
    } catch (e: ApiException) {
        if (e.status == 429) throw ApiException("Please wait a few minutes before asking for another email.", 429)
        false
    }
    /** Returns "google.com" when the account has no password, null when an email was sent, throws to fall back. */
    suspend fun sendReset(email: String): String? {
        val r = try { call("POST", "/auth/send-reset", body("email" to email), auth = false) } catch (e: ApiException) {
            if (e.status == 429) throw ApiException("Please wait a few minutes before asking for another email.", 429)
            throw e
        }
        return r.str("method")
    }

    // ---- profile ----
    data class Me(val user: User, val ai: Boolean, val ads: Boolean)

    suspend fun me(): Me {
        val r = call("GET", "/me")
        val f = r.optJSONObject("features")
        return Me(Parse.user(r.getJSONObject("user")), f?.optBoolean("ai") ?: false, f?.optBoolean("ads", true) ?: true)
    }
    suspend fun updateMe(fields: JSONObject): User = Parse.user(call("PATCH", "/me", body(fields)).getJSONObject("user"))
    suspend fun deleteAccount() { call("DELETE", "/me") }

    // ---- categories ----
    suspend fun categories(): List<Category> = call("GET", "/categories").optJSONArray("categories").mapObjects(Parse::category)
    suspend fun addCategory(name: String, icon: String, color: String) { call("POST", "/categories", body("name" to name, "icon" to icon, "color" to color)) }
    suspend fun setCategoryArchived(id: Long, archived: Boolean) { call("PATCH", "/categories/$id", body("archived" to archived)) }

    // ---- expenses ----
    suspend fun expenses(month: String, categoryId: Long? = null): List<Expense> {
        val q = buildString { append("/expenses?month=$month"); if (categoryId != null) append("&category=$categoryId") }
        return call("GET", q).optJSONArray("expenses").mapObjects(Parse::expense)
    }
    suspend fun saveExpense(id: Long?, fields: JSONObject) {
        if (id == null) call("POST", "/expenses", body(fields)) else call("PATCH", "/expenses/$id", body(fields))
    }
    suspend fun deleteExpense(id: Long) { call("DELETE", "/expenses/$id") }

    suspend fun exportCsv(): ByteArray = withContext(Dispatchers.IO) {
        val req = Request.Builder().url("$base/expenses/export.csv").header("Authorization", "Bearer ${session.token}").build()
        try {
            http.newCall(req).execute().use { if (!it.isSuccessful) throw ApiException("The export couldn't be created. Please try again.", it.code); it.body!!.bytes() }
        } catch (e: IOException) {
            throw ApiException("Can't reach Spendly right now. Check your connection and try again.")
        }
    }

    suspend fun uploadReceipt(jpeg: ByteArray): ScanResult {
        val form = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("file", "receipt.jpg", jpeg.toRequestBody("image/jpeg".toMediaType()))
            .build()
        return Parse.scan(call("POST", "/receipts", form))
    }

    // ---- budgets, goals, bills ----
    suspend fun setBudget(categoryId: Long, amount: String) { call("PUT", "/budgets/$categoryId", body("amount" to amount.ifBlank { "0" })) }

    suspend fun goals(): List<Goal> = call("GET", "/goals").optJSONArray("goals").mapObjects(Parse::goal)
    suspend fun saveGoal(id: Long?, fields: JSONObject) { if (id == null) call("POST", "/goals", body(fields)) else call("PATCH", "/goals/$id", body(fields)) }
    suspend fun moveGoal(id: Long, amount: Double) { call("POST", "/goals/$id/add", body("amount" to amount)) }
    suspend fun deleteGoal(id: Long) { call("DELETE", "/goals/$id") }

    suspend fun bills(): List<Bill> = call("GET", "/bills").optJSONArray("bills").mapObjects(Parse::bill)
    suspend fun saveBill(id: Long?, fields: JSONObject) { if (id == null) call("POST", "/bills", body(fields)) else call("PATCH", "/bills/$id", body(fields)) }
    suspend fun payBill(id: Long) { call("POST", "/bills/$id/pay") }
    suspend fun deleteBill(id: Long) { call("DELETE", "/bills/$id") }

    // ---- overview & insights ----
    suspend fun overview(month: String): Overview = Parse.overview(call("GET", "/overview?month=$month"))
    suspend fun insights(month: String): Insights = Parse.insights(call("GET", "/insights?month=$month"))
    suspend fun ask(question: String): String = call("POST", "/chat", body("question" to question)).str("answer") ?: ""
}
