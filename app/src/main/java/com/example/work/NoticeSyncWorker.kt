package com.example.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.R
import com.example.data.local.SessionCache
import com.example.data.model.Notice
import com.example.util.NoticeNotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

class NoticeSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val currentUser = try {
            Firebase.auth.currentUser
        } catch (_: Exception) {
            null
        } ?: return Result.success()

        val cache = SessionCache(applicationContext)
        val session = cache.loadForUid(currentUser.uid) ?: return Result.success()
        val messId = session.messId
        if (messId.isBlank()) return Result.success()

        return try {
            val dbId = applicationContext.getString(R.string.firestore_database_id).trim()
            if (dbId.isEmpty()) return Result.success()
            val db = FirebaseFirestore.getInstance(dbId)
            val snap = db.collection("messes").document(messId)
                .collection("notices")
                .whereArrayContains("memberUids", currentUser.uid)
                .get()
                .await()

            val notices = snap.documents.mapNotNull { doc ->
                doc.toObject(Notice::class.java)?.copy(id = doc.id)
            }.sortedBy { it.timestamp }

            if (!cache.isNoticesSeeded(currentUser.uid, messId)) {
                val existingIds = notices.map { it.id }.filter { it.isNotBlank() }
                if (existingIds.isNotEmpty()) {
                    cache.markNoticesSeen(currentUser.uid, messId, existingIds)
                } else {
                    cache.setNoticesSeeded(currentUser.uid, messId)
                }
                return Result.success()
            }

            val seenIds = cache.loadSeenNoticeIds(currentUser.uid, messId)
            val newlyNotifiedIds = mutableListOf<String>()
            notices.filter { it.id.isNotBlank() && !seenIds.contains(it.id) && (it.notifyAdmin || it.authorUid != currentUser.uid) }
                .forEach { notice ->
                    NoticeNotificationHelper.showNoticeNotification(
                        context = applicationContext,
                        messName = session.messName,
                        notice = notice
                    )
                    newlyNotifiedIds.add(notice.id)
                }
            if (newlyNotifiedIds.isNotEmpty()) {
                cache.markNoticesSeen(currentUser.uid, messId, newlyNotifiedIds)
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "messmate_notice_background_sync"

        fun schedule(context: Context) {
            try {
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
                val request = PeriodicWorkRequestBuilder<NoticeSyncWorker>(15, TimeUnit.MINUTES)
                    .setConstraints(constraints)
                    .build()
                WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                    UNIQUE_WORK_NAME,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    request
                )
            } catch (_: Exception) {
                // Safe no-op in Robolectric or environments without WorkManager initialized
            }
        }

        fun cancel(context: Context) {
            try {
                WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
            } catch (_: Exception) {
                // Safe no-op
            }
        }
    }
}
