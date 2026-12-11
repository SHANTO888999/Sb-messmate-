package com.example.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.R
import com.example.data.local.SessionCache
import com.example.data.model.MealEntry
import com.example.data.model.MealOffRequest
import com.example.data.model.Mess
import com.example.data.model.MessMember
import com.example.util.MessDateHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class MealReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val currentUser = try {
            Firebase.auth.currentUser
        } catch (_: Exception) {
            null
        } ?: return Result.success()

        val uid = currentUser.uid
        val cache = SessionCache(applicationContext)
        val session = cache.loadForUid(uid) ?: return Result.success()
        val messId = session.messId
        if (messId.isBlank()) return Result.success()

        return try {
            val dbId = applicationContext.getString(R.string.firestore_database_id).trim()
            if (dbId.isEmpty()) return Result.success()
            val db = FirebaseFirestore.getInstance(dbId)
            val messRef = db.collection("messes").document(messId)

            val mess = messRef.get().await().let { snap ->
                snap.toObject(Mess::class.java)?.copy(id = snap.id)
            } ?: return Result.success()

            val selfMemberRole = try {
                messRef.collection("members").document(uid).get().await()
                    .toObject(MessMember::class.java)?.role
            } catch (_: Exception) {
                null
            }
            val effectiveRole = selfMemberRole ?: session.role
            if (!MessDateHelper.isAdminOrMealManager(effectiveRole, uid, mess)) {
                MealReminderScheduler.cancelCycle(applicationContext, MessDateHelper.currentMessDateIso())
                return Result.success()
            }

            val todayIso = MessDateHelper.currentMessDateIso()

            val membersSnap = messRef.collection("members")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
            val members = membersSnap.documents.mapNotNull { it.toObject(MessMember::class.java) }

            val mealsSnap = messRef.collection("meals")
                .whereArrayContains("memberUids", uid)
                .whereEqualTo("date", todayIso)
                .get()
                .await()
            val meals = mealsSnap.documents.mapNotNull { doc ->
                doc.toObject(MealEntry::class.java)?.copy(id = doc.id)
            }

            val offSnap = messRef.collection("mealOffRequests")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
            val mealOffRequests = offSnap.documents.mapNotNull { doc ->
                doc.toObject(MealOffRequest::class.java)?.copy(id = doc.id)
            }

            MealReminderEvaluator.evaluateAndDispatch(
                context = applicationContext,
                cache = cache,
                uid = uid,
                role = effectiveRole,
                mess = mess,
                members = members,
                meals = meals,
                mealOffRequests = mealOffRequests
            )
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
