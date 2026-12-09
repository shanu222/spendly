package com.rtl.spendly.work

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.rtl.spendly.MainActivity
import com.rtl.spendly.R
import com.rtl.spendly.SpendlyApp
import com.rtl.spendly.data.Api
import com.rtl.spendly.data.Session
import com.rtl.spendly.util.daysUntil
import com.rtl.spendly.util.money
import java.util.concurrent.TimeUnit

/** Checks once or twice a day for bills due today or tomorrow and shows one notification per bill and due date. */
class BillReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val session = Session(applicationContext)
        if (session.token == null || !session.billReminders) return Result.success()
        val api = Api(session) { }
        val bills = try { api.bills() } catch (e: Exception) { return Result.retry() }
        val currency = session.cachedUser?.currency ?: "PKR"
        val canNotify = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!canNotify) return Result.success()

        val open = PendingIntent.getActivity(
            applicationContext, 0, Intent(applicationContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        bills.filter { it.active }.forEach { b ->
            val d = daysUntil(b.nextDue)
            if (d !in 0..1) return@forEach
            val key = session.remindedKey(b.id, b.nextDue) + "_$d"
            if (session.wasReminded(key)) return@forEach
            val text = "${money(b.amount, currency)} is due ${if (d == 0L) "today" else "tomorrow"}."
            val n = NotificationCompat.Builder(applicationContext, SpendlyApp.CHANNEL_BILLS)
                .setSmallIcon(R.drawable.ic_stat_spendly)
                .setColor(0xFF0B8A66.toInt())
                .setContentTitle(b.name)
                .setContentText(text)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            try { NotificationManagerCompat.from(applicationContext).notify(b.id.toInt(), n) } catch (_: SecurityException) { }
            session.markReminded(key)
        }
        return Result.success()
    }
}

object BillReminders {
    private const val NAME = "bill-reminders"
    fun schedule(context: Context) {
        val req = PeriodicWorkRequestBuilder<BillReminderWorker>(12, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
    }
    fun cancel(context: Context) { WorkManager.getInstance(context).cancelUniqueWork(NAME) }
}
