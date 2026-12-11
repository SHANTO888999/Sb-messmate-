package com.example.data.local

import android.content.Context
import androidx.core.content.edit

data class CachedSession(
    val uid: String,
    val messId: String,
    val messName: String,
    val role: String,
    val status: String,
    val fullName: String,
    val email: String,
    val phone: String,
    val photoUrl: String?,
    val rejectionReason: String?
)

/**
 * Lightweight synchronous session metadata cache using SharedPreferences so cold launches
 * restore the user's active screen immediately (0ms delay) while Firestore listeners re-sync.
 * Also stores persistent per-UID cover photo paths and user-set password display metadata.
 */
class SessionCache(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val profilePrefs = context.applicationContext.getSharedPreferences(PROFILE_PREFS_NAME, Context.MODE_PRIVATE)

    fun save(session: CachedSession) {
        prefs.edit {
            putString(KEY_UID, session.uid)
            putString(KEY_MESS_ID, session.messId)
            putString(KEY_MESS_NAME, session.messName)
            putString(KEY_ROLE, session.role)
            putString(KEY_STATUS, session.status)
            putString(KEY_FULL_NAME, session.fullName)
            putString(KEY_EMAIL, session.email)
            putString(KEY_PHONE, session.phone)
            putString(KEY_PHOTO_URL, session.photoUrl)
            putString(KEY_REJECTION_REASON, session.rejectionReason)
        }
    }

    fun loadForUid(uid: String?): CachedSession? {
        if (uid.isNullOrBlank()) return null
        val savedUid = prefs.getString(KEY_UID, null) ?: return null
        if (savedUid != uid) return null
        val messId = prefs.getString(KEY_MESS_ID, null)?.takeIf { it.isNotBlank() } ?: return null
        return CachedSession(
            uid = savedUid,
            messId = messId,
            messName = prefs.getString(KEY_MESS_NAME, "") ?: "",
            role = prefs.getString(KEY_ROLE, "MEMBER") ?: "MEMBER",
            status = prefs.getString(KEY_STATUS, "ACTIVE") ?: "ACTIVE",
            fullName = prefs.getString(KEY_FULL_NAME, "") ?: "",
            email = prefs.getString(KEY_EMAIL, "") ?: "",
            phone = prefs.getString(KEY_PHONE, "") ?: "",
            photoUrl = prefs.getString(KEY_PHOTO_URL, null),
            rejectionReason = prefs.getString(KEY_REJECTION_REASON, null)
        )
    }

    fun saveCoverPhotoUrl(uid: String?, url: String?) {
        if (uid.isNullOrBlank()) return
        profilePrefs.edit {
            if (url.isNullOrBlank()) remove("${KEY_COVER_PREFIX}$uid")
            else putString("${KEY_COVER_PREFIX}$uid", url)
        }
    }

    fun loadCoverPhotoUrl(uid: String?): String? {
        if (uid.isNullOrBlank()) return null
        return profilePrefs.getString("${KEY_COVER_PREFIX}$uid", null)?.takeIf { it.isNotBlank() }
    }

    fun savePasswordNote(uid: String?, password: String?) {
        if (uid.isNullOrBlank()) return
        profilePrefs.edit {
            if (password.isNullOrBlank()) remove("${KEY_PASS_PREFIX}$uid")
            else putString("${KEY_PASS_PREFIX}$uid", password)
        }
    }

    fun loadPasswordNote(uid: String?): String? {
        if (uid.isNullOrBlank()) return null
        return profilePrefs.getString("${KEY_PASS_PREFIX}$uid", null)?.takeIf { it.isNotBlank() }
    }

    fun saveLastNotifiedNoticeTs(uid: String?, messId: String?, timestamp: Long) {
        if (uid.isNullOrBlank() || messId.isNullOrBlank()) return
        val key = "${KEY_LAST_NOTICE_PREFIX}${uid}_$messId"
        val current = profilePrefs.getLong(key, 0L)
        if (timestamp > current) {
            profilePrefs.edit { putLong(key, timestamp) }
        }
    }

    fun loadLastNotifiedNoticeTs(uid: String?, messId: String?): Long {
        if (uid.isNullOrBlank() || messId.isNullOrBlank()) return 0L
        return profilePrefs.getLong("${KEY_LAST_NOTICE_PREFIX}${uid}_$messId", 0L)
    }

    fun isNoticesSeeded(uid: String?, messId: String?): Boolean {
        if (uid.isNullOrBlank() || messId.isNullOrBlank()) return false
        return profilePrefs.getBoolean("${KEY_NOTICES_SEEDED_PREFIX}${uid}_$messId", false)
    }

    fun setNoticesSeeded(uid: String?, messId: String?) {
        if (uid.isNullOrBlank() || messId.isNullOrBlank()) return
        profilePrefs.edit { putBoolean("${KEY_NOTICES_SEEDED_PREFIX}${uid}_$messId", true) }
    }

    fun loadSeenNoticeIds(uid: String?, messId: String?): Set<String> {
        if (uid.isNullOrBlank() || messId.isNullOrBlank()) return emptySet()
        return profilePrefs.getStringSet("${KEY_SEEN_NOTICE_IDS_PREFIX}${uid}_$messId", emptySet())
            ?.toSet() ?: emptySet()
    }

    fun markNoticesSeen(uid: String?, messId: String?, noticeIds: Collection<String>) {
        if (uid.isNullOrBlank() || messId.isNullOrBlank() || noticeIds.isEmpty()) return
        val key = "${KEY_SEEN_NOTICE_IDS_PREFIX}${uid}_$messId"
        val updated = loadSeenNoticeIds(uid, messId).toMutableSet().apply {
            addAll(noticeIds.filter { it.isNotBlank() })
        }
        val capped = if (updated.size > 200) updated.toList().takeLast(200).toSet() else updated
        profilePrefs.edit {
            putStringSet(key, capped)
            putBoolean("${KEY_NOTICES_SEEDED_PREFIX}${uid}_$messId", true)
        }
    }

    fun isMealReminderSent(uid: String?, messId: String?, dateIso: String, slotHour: Int): Boolean {
        if (uid.isNullOrBlank() || messId.isNullOrBlank() || dateIso.isBlank()) return false
        return profilePrefs.getBoolean("${KEY_MEAL_REM_SENT_PREFIX}${uid}_${messId}_${dateIso}_$slotHour", false)
    }

    fun markMealReminderSent(uid: String?, messId: String?, dateIso: String, slotHour: Int) {
        if (uid.isNullOrBlank() || messId.isNullOrBlank() || dateIso.isBlank()) return
        profilePrefs.edit {
            putBoolean("${KEY_MEAL_REM_SENT_PREFIX}${uid}_${messId}_${dateIso}_$slotHour", true)
        }
    }

    fun isMealCycleCompleted(uid: String?, messId: String?, dateIso: String): Boolean {
        if (uid.isNullOrBlank() || messId.isNullOrBlank() || dateIso.isBlank()) return false
        return profilePrefs.getBoolean("${KEY_MEAL_CYCLE_DONE_PREFIX}${uid}_${messId}_$dateIso", false)
    }

    fun markMealCycleCompleted(uid: String?, messId: String?, dateIso: String) {
        if (uid.isNullOrBlank() || messId.isNullOrBlank() || dateIso.isBlank()) return
        profilePrefs.edit {
            putBoolean("${KEY_MEAL_CYCLE_DONE_PREFIX}${uid}_${messId}_$dateIso", true)
        }
    }

    fun clearMealCycleCompleted(uid: String?, messId: String?, dateIso: String) {
        if (uid.isNullOrBlank() || messId.isNullOrBlank() || dateIso.isBlank()) return
        profilePrefs.edit {
            remove("${KEY_MEAL_CYCLE_DONE_PREFIX}${uid}_${messId}_$dateIso")
        }
    }

    fun clear() {
        prefs.edit { clear() }
    }

    private companion object {
        const val PREFS_NAME = "sb_messmate_session_cache"
        const val PROFILE_PREFS_NAME = "sb_messmate_profile_extras"
        const val KEY_UID = "uid"
        const val KEY_MESS_ID = "mess_id"
        const val KEY_MESS_NAME = "mess_name"
        const val KEY_ROLE = "role"
        const val KEY_STATUS = "status"
        const val KEY_FULL_NAME = "full_name"
        const val KEY_EMAIL = "email"
        const val KEY_PHONE = "phone"
        const val KEY_PHOTO_URL = "photo_url"
        const val KEY_REJECTION_REASON = "rejection_reason"
        const val KEY_COVER_PREFIX = "cover_"
        const val KEY_PASS_PREFIX = "pass_"
        const val KEY_LAST_NOTICE_PREFIX = "last_notice_ts_"
        const val KEY_NOTICES_SEEDED_PREFIX = "notices_seeded_"
        const val KEY_SEEN_NOTICE_IDS_PREFIX = "seen_notice_ids_"
        const val KEY_MEAL_REM_SENT_PREFIX = "meal_rem_sent_"
        const val KEY_MEAL_CYCLE_DONE_PREFIX = "meal_cycle_done_"
    }
}
