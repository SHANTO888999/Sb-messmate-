package com.example.work

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.data.local.SessionCache
import com.example.data.model.MealEntry
import com.example.data.model.MealOffRequest
import com.example.data.model.Mess
import com.example.data.model.MessMember
import com.example.util.MessDateHelper
import com.example.util.NoticeNotificationHelper
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class MealReminderEvalResult(
    val dateIso: String = "",
    val missingCount: Int = 0,
    val cycleCompleted: Boolean = false,
    val notifiedSlotHour: Int? = null
)

object MealReminderEvaluator {
    fun evaluateAndDispatch(
        context: Context,
        cache: SessionCache,
        uid: String?,
        role: String?,
        mess: Mess?,
        members: List<MessMember>,
        meals: List<MealEntry>,
        mealOffRequests: List<MealOffRequest>,
        nowMillis: Long = System.currentTimeMillis()
    ): MealReminderEvalResult {
        if (uid.isNullOrBlank() || mess == null || mess.id.isBlank()) {
            return MealReminderEvalResult()
        }
        val dateIso = MessDateHelper.currentMessDateIso(nowMillis)
        if (!MessDateHelper.isAdminOrMealManager(role, uid, mess)) {
            MealReminderScheduler.cancelCycle(context, dateIso)
            return MealReminderEvalResult(dateIso = dateIso)
        }

        val activeMembers = members.filter { it.status == "ACTIVE" && it.uid.isNotBlank() }
        if (activeMembers.isEmpty()) {
            MealReminderScheduler.cancelCycle(context, dateIso)
            return MealReminderEvalResult(dateIso = dateIso)
        }

        val enabledSlots = mess.enabledMealSlots.ifEmpty { listOf("BREAKFAST", "LUNCH", "DINNER") }
        val missingMembers = MessDateHelper.findMissingMealMembers(
            members = members,
            meals = meals,
            mealOffRequests = mealOffRequests,
            enabledSlots = enabledSlots,
            messDateIso = dateIso
        )
        val slotHour = MessDateHelper.mealReminderSlotHour(nowMillis)

        if (missingMembers.isEmpty()) {
            cache.markMealCycleCompleted(uid, mess.id, dateIso)
            MealReminderScheduler.cancelCycle(context, dateIso)
            return MealReminderEvalResult(
                dateIso = dateIso,
                missingCount = 0,
                cycleCompleted = true,
                notifiedSlotHour = null
            )
        }

        if (slotHour == null) {
            cache.clearMealCycleCompleted(uid, mess.id, dateIso)
            MealReminderScheduler.scheduleForCycle(context, dateIso, nowMillis)
            return MealReminderEvalResult(
                dateIso = dateIso,
                missingCount = missingMembers.size,
                cycleCompleted = false,
                notifiedSlotHour = null
            )
        }

        if (cache.isMealCycleCompleted(uid, mess.id, dateIso)) {
            MealReminderScheduler.cancelCycle(context, dateIso)
            return MealReminderEvalResult(
                dateIso = dateIso,
                missingCount = missingMembers.size,
                cycleCompleted = true,
                notifiedSlotHour = null
            )
        }

        MealReminderScheduler.scheduleForCycle(context, dateIso, nowMillis)

        if (cache.isMealReminderSent(uid, mess.id, dateIso, slotHour)) {
            return MealReminderEvalResult(
                dateIso = dateIso,
                missingCount = missingMembers.size,
                cycleCompleted = false,
                notifiedSlotHour = null
            )
        }

        val sent = NoticeNotificationHelper.showMissingMealWarningNotification(
            context = context,
            messName = mess.name,
            dateIso = dateIso,
            slotHour = slotHour,
            missingMembers = missingMembers
        )
        cache.markMealReminderSent(uid, mess.id, dateIso, slotHour)
        return MealReminderEvalResult(
            dateIso = dateIso,
            missingCount = missingMembers.size,
            cycleCompleted = false,
            notifiedSlotHour = if (sent) slotHour else null
        )
    }
}

object MealReminderScheduler {
    private const val WORK_TAG_ALL = "messmate_meal_reminders"
    private val REMINDER_HOURS = listOf(22, 23, 0)

    private fun uniqueWorkName(dateIso: String, slotHour: Int): String =
        "meal_reminder_${dateIso}_$slotHour"

    private fun cycleTag(dateIso: String): String =
        "meal_reminder_cycle_$dateIso"

    private fun alarmRequestCode(dateIso: String, slotHour: Int): Int =
        abs("meal_alarm_${dateIso}_$slotHour".hashCode().takeIf { it != 0 } ?: (2200 + slotHour))

    private fun alarmIntent(context: Context, dateIso: String, slotHour: Int): Intent =
        Intent(context.applicationContext, MealReminderReceiver::class.java).apply {
            action = MealReminderReceiver.ACTION_CHECK_MEAL_REMINDER
            putExtra(MealReminderReceiver.EXTRA_DATE_ISO, dateIso)
            putExtra(MealReminderReceiver.EXTRA_SLOT_HOUR, slotHour)
        }

    fun scheduleForCycle(
        context: Context,
        dateIso: String,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val appCtx = context.applicationContext
        val targets = MessDateHelper.reminderScheduleTargetsMillis(dateIso, nowMillis)
        if (targets.isEmpty()) return

        targets.forEach { (slotHour, triggerAtMillis) ->
            val delayMillis = (triggerAtMillis - nowMillis).coerceAtLeast(1_000L)
            try {
                val request = OneTimeWorkRequestBuilder<MealReminderWorker>()
                    .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                    .setInputData(
                        workDataOf(
                            MealReminderReceiver.EXTRA_DATE_ISO to dateIso,
                            MealReminderReceiver.EXTRA_SLOT_HOUR to slotHour
                        )
                    )
                    .addTag(WORK_TAG_ALL)
                    .addTag(cycleTag(dateIso))
                    .build()
                WorkManager.getInstance(appCtx).enqueueUniqueWork(
                    uniqueWorkName(dateIso, slotHour),
                    ExistingWorkPolicy.REPLACE,
                    request
                )
            } catch (_: Exception) {
                // Safe no-op when WorkManager is not initialized in unit tests
            }

            try {
                val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
                val pi = PendingIntent.getBroadcast(
                    appCtx,
                    alarmRequestCode(dateIso, slotHour),
                    alarmIntent(appCtx, dateIso, slotHour),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                alarmManager?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } catch (_: Exception) {
                // Safe no-op
            }
        }
    }

    fun enqueueImmediateCheck(context: Context, dateIso: String? = null, slotHour: Int? = null) {
        val appCtx = context.applicationContext
        try {
            val resolvedDate = dateIso ?: MessDateHelper.currentMessDateIso()
            val resolvedSlot = slotHour ?: MessDateHelper.mealReminderSlotHour() ?: -1
            val request = OneTimeWorkRequestBuilder<MealReminderWorker>()
                .setInputData(
                    workDataOf(
                        MealReminderReceiver.EXTRA_DATE_ISO to resolvedDate,
                        MealReminderReceiver.EXTRA_SLOT_HOUR to resolvedSlot
                    )
                )
                .addTag(WORK_TAG_ALL)
                .addTag(cycleTag(resolvedDate))
                .build()
            WorkManager.getInstance(appCtx).enqueueUniqueWork(
                "meal_reminder_immediate_${resolvedDate}_$resolvedSlot",
                ExistingWorkPolicy.REPLACE,
                request
            )
        } catch (_: Exception) {
            // Safe no-op
        }
    }

    fun cancelCycle(context: Context, dateIso: String) {
        val appCtx = context.applicationContext
        try {
            val wm = WorkManager.getInstance(appCtx)
            REMINDER_HOURS.forEach { slotHour ->
                wm.cancelUniqueWork(uniqueWorkName(dateIso, slotHour))
            }
            wm.cancelAllWorkByTag(cycleTag(dateIso))
        } catch (_: Exception) {
            // Safe no-op
        }

        try {
            val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            REMINDER_HOURS.forEach { slotHour ->
                val pi = PendingIntent.getBroadcast(
                    appCtx,
                    alarmRequestCode(dateIso, slotHour),
                    alarmIntent(appCtx, dateIso, slotHour),
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                )
                if (pi != null) {
                    alarmManager?.cancel(pi)
                    pi.cancel()
                }
            }
        } catch (_: Exception) {
            // Safe no-op
        }
    }

    fun cancelAll(context: Context) {
        val appCtx = context.applicationContext
        try {
            WorkManager.getInstance(appCtx).cancelAllWorkByTag(WORK_TAG_ALL)
        } catch (_: Exception) {
            // Safe no-op
        }
        cancelCycle(appCtx, MessDateHelper.currentMessDateIso())
    }
}
