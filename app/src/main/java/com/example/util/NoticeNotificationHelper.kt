package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.MessMember
import com.example.data.model.Notice
import kotlin.math.abs

object NoticeNotificationHelper {
    const val CHANNEL_ID = "mess_notices_channel"
    const val MEAL_REMINDER_CHANNEL_ID = "mess_meal_reminders_channel"
    const val EXTRA_OPEN_NOTICES = "extra_open_notices"
    const val EXTRA_OPEN_MEALS = "extra_open_meals"
    const val EXTRA_NOTICE_ID = "extra_notice_id"

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Mess Notices",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Instant alerts when a notice is published in your mess"
                    enableVibration(true)
                    enableLights(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun createMealReminderChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val existing = manager.getNotificationChannel(MEAL_REMINDER_CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    MEAL_REMINDER_CHANNEL_ID,
                    "মিল এন্ট্রি সতর্কতা",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "রাত ১০:০০, ১১:০০ ও ১২:০০ টায় বাকি থাকা মিল এন্ট্রির বাংলা সতর্কবার্তা"
                    enableVibration(true)
                    enableLights(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun canPostNotifications(context: Context): Boolean {
        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    @SuppressLint("MissingPermission")
    fun showNoticeNotification(
        context: Context,
        messName: String,
        notice: Notice
    ): Boolean {
        createNotificationChannel(context)
        if (!canPostNotifications(context)) {
            return false
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_NOTICES, true)
            putExtra(EXTRA_NOTICE_ID, notice.id)
        }
        val requestCode = abs(notice.id.hashCode().takeIf { it != 0 } ?: System.currentTimeMillis().toInt())
        val contentIntent = PendingIntent.getActivity(
            context,
            requestCode,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val resolvedMess = messName.ifBlank { "SB-MessMate" }
        val titleText = "$resolvedMess • ${notice.title}"
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(titleText)
            .setContentText(notice.content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(notice.content))
            .setSubText(notice.authorName.ifBlank { resolvedMess })
            .setTicker(titleText)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(requestCode, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun showMissingMealWarningNotification(
        context: Context,
        messName: String,
        dateIso: String,
        slotHour: Int,
        missingMembers: List<MessMember>
    ): Boolean {
        if (missingMembers.isEmpty()) return false
        createMealReminderChannel(context)
        if (!canPostNotifications(context)) {
            return false
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_MEALS, true)
        }
        val notificationId = abs(("meal_warn_${dateIso}_$slotHour").hashCode().takeIf { it != 0 } ?: 1022)
        val contentIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val resolvedMess = messName.ifBlank { "এসবি-মেসমেট" }
        val titleText = when (slotHour) {
            22 -> "রাত ১০:০০ — মিল এন্ট্রি সতর্কতা"
            23 -> "রাত ১১:০০ — ২য় মিল সতর্কতা"
            else -> "রাত ১২:০০ — চূড়ান্ত মিল সতর্কতা"
        }
        val namesPreview = missingMembers.take(3).joinToString(", ") { it.name.ifBlank { "সদস্য" } }
        val extraSuffix = if (missingMembers.size > 3) " এবং আরও ${missingMembers.size - 3} জন" else ""
        val bodyText = "$resolvedMess: $dateIso তারিখে ${missingMembers.size} জন সদস্যের মিল এন্ট্রি এখনো বাকি আছে ($namesPreview$extraSuffix)। অনুগ্রহ করে দ্রুত মিল এন্ট্রি সম্পন্ন করুন।"

        val notification = NotificationCompat.Builder(context, MEAL_REMINDER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(titleText)
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setSubText(resolvedMess)
            .setTicker(titleText)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
