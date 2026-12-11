package com.example.work

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class MealReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val dateIso = intent?.getStringExtra(EXTRA_DATE_ISO)
        val slotHour = intent?.getIntExtra(EXTRA_SLOT_HOUR, -1)?.takeIf { it >= 0 }
        MealReminderScheduler.enqueueImmediateCheck(context, dateIso, slotHour)
    }

    companion object {
        const val ACTION_CHECK_MEAL_REMINDER = "com.sb.messmate.ACTION_CHECK_MEAL_REMINDER"
        const val EXTRA_DATE_ISO = "extra_date_iso"
        const val EXTRA_SLOT_HOUR = "extra_slot_hour"
    }
}
