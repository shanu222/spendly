package com.rtl.spendly.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import org.json.JSONObject

/** Small persistent store: the Spendly session token, a cached profile and a few device preferences. */
class Session(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("spendly", Context.MODE_PRIVATE)

    var token: String?
        get() = prefs.getString("token", null)
        set(v) = prefs.edit { if (v == null) remove("token") else putString("token", v) }

    var cachedUser: User?
        get() = prefs.getString("user", null)?.let { runCatching { Parse.user(JSONObject(it)) }.getOrNull() }
        set(u) = prefs.edit {
            if (u == null) remove("user") else putString(
                "user",
                JSONObject().put("id", u.id).put("name", u.name).put("email", u.email).put("currency", u.currency)
                    .put("monthlyIncome", u.monthlyIncome).put("onboarded", u.onboarded).put("provider", u.provider).toString(),
            )
        }

    var appLock: Boolean
        get() = prefs.getBoolean("app_lock", false)
        set(v) = prefs.edit { putBoolean("app_lock", v) }

    var billReminders: Boolean
        get() = prefs.getBoolean("bill_reminders", false)
        set(v) = prefs.edit { putBoolean("bill_reminders", v) }

    var hideAmounts: Boolean
        get() = prefs.getBoolean("hide_amounts", false)
        set(v) = prefs.edit { putBoolean("hide_amounts", v) }

    /** Firebase sign-in that is waiting for the email to be confirmed. */
    var pendingRefresh: String?
        get() = prefs.getString("pending_refresh", null)
        set(v) = prefs.edit { if (v == null) remove("pending_refresh") else putString("pending_refresh", v) }
    var pendingEmail: String?
        get() = prefs.getString("pending_email", null)
        set(v) = prefs.edit { if (v == null) remove("pending_email") else putString("pending_email", v) }
    var pendingName: String?
        get() = prefs.getString("pending_name", null)
        set(v) = prefs.edit { if (v == null) remove("pending_name") else putString("pending_name", v) }

    fun remindedKey(billId: Long, due: String) = "reminded_${billId}_$due"
    fun wasReminded(key: String) = prefs.getBoolean(key, false)
    fun markReminded(key: String) = prefs.edit { putBoolean(key, true) }

    fun clearAccount() = prefs.edit {
        remove("token"); remove("user"); remove("pending_refresh"); remove("pending_email"); remove("pending_name")
    }
}
