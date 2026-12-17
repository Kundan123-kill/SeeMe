package com.example.cloud

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

object FirestoreErrorHandler {
    private const val TAG = "FirestoreError"

    fun unwrapFirestoreException(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    fun handleFirestoreError(
        exception: Throwable,
        operationType: OperationType,
        path: String,
    ) {
        val user = runCatching { Firebase.auth.currentUser }.getOrNull()
        val providerArray = JSONArray()
        user?.providerData?.forEach { info ->
            providerArray.put(
                JSONObject().apply {
                    put("providerId", info.providerId)
                    put("email", info.email ?: JSONObject.NULL)
                },
            )
        }
        val authInfo = JSONObject().apply {
            put("userId", user?.uid ?: JSONObject.NULL)
            put("email", user?.email ?: JSONObject.NULL)
            put("emailVerified", user?.isEmailVerified ?: false)
            put("tenantId", user?.tenantId ?: JSONObject.NULL)
            put("providerInfo", providerArray)
        }
        val unwrapped = unwrapFirestoreException(exception)
        val payload = JSONObject().apply {
            put("error", unwrapped?.message ?: exception.message ?: exception.javaClass.simpleName)
            put("operationType", operationType.value)
            put("path", path)
            put("authInfo", authInfo)
        }
        Log.e(TAG, "Firestore Error: $payload")
    }

    fun toUserMessage(error: Throwable): String {
        val fs = unwrapFirestoreException(error)
        return when (fs?.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "You do not have permission for this item."
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Offline — changes will sync when you reconnect."
            FirebaseFirestoreException.Code.NOT_FOUND ->
                "That item is no longer available."
            else -> error.message?.takeIf { it.isNotBlank() } ?: "Could not sync changes right now."
        }
    }
}
