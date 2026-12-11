package com.example.data.network

import android.content.Context
import com.example.R
import com.example.data.repository.OperationType
import com.example.data.repository.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class SparkDiagnosticResult(
    val success: Boolean,
    val message: String,
    val projectId: String = "sb-messmate-523be",
    val databaseId: String = ""
)

class BackendService(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val context: Context? = null
) {
    constructor(context: Context) : this(
        db = createFirestoreInstance(context.applicationContext),
        auth = Firebase.auth,
        context = context.applicationContext
    )

    companion object {
        private fun createFirestoreInstance(context: Context): FirebaseFirestore {
            val dbId = context.getString(R.string.firestore_database_id).trim()
            require(dbId.isNotEmpty()) { "Missing firestore_database_id in resources." }
            return FirebaseFirestore.getInstance(dbId)
        }
    }

    fun getDatabaseId(): String {
        return try {
            context?.getString(R.string.firestore_database_id) ?: "ai-studio-android-sbmessma-54658a93-b49c-4c68-a682-2f48cb7a7da1"
        } catch (ignored: Exception) {
            "ai-studio-android-sbmessma-54658a93-b49c-4c68-a682-2f48cb7a7da1"
        }
    }

    fun getProjectId(): String {
        return try {
            val resId = context?.resources?.getIdentifier("project_id", "string", context.packageName) ?: 0
            if (resId != 0) context!!.getString(resId) else "sb-messmate-523be"
        } catch (ignored: Exception) {
            "sb-messmate-523be"
        }
    }

    /**
     * Tests real connectivity to Firebase Auth and Cloud Firestore on the Spark Free plan.
     */
    suspend fun testSparkConnectivity(): SparkDiagnosticResult = withContext(Dispatchers.IO) {
        val currentUser = auth.currentUser
            ?: return@withContext SparkDiagnosticResult(
                success = false,
                message = "Sign in with Google first to verify live Firestore connectivity.",
                projectId = getProjectId(),
                databaseId = getDatabaseId()
            )

        return@withContext try {
            db.collection("users").document(currentUser.uid).get().await()
            SparkDiagnosticResult(
                success = true,
                message = "Connected to Firebase Spark (Auth + Firestore) for ${currentUser.email ?: currentUser.uid}.",
                projectId = getProjectId(),
                databaseId = getDatabaseId()
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "users/${currentUser.uid}")
            SparkDiagnosticResult(
                success = false,
                message = "Firestore check failed: ${e.localizedMessage ?: "Network or rules error"}",
                projectId = getProjectId(),
                databaseId = getDatabaseId()
            )
        }
    }
}
