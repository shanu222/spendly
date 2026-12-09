package com.rtl.spendly

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.core.content.getSystemService

class SpendlyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel(CHANNEL_BILLS, getString(R.string.channel_bills), NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = getString(R.string.channel_bills_desc)
        }
        getSystemService<NotificationManager>()?.createNotificationChannel(channel)
    }

    companion object { const val CHANNEL_BILLS = "bills" }
}
