package com.example.data.remote

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE
}

object FirestoreErrorHandler {
    private const val TAG = "FirestoreError"

    fun handleFirestoreError(
        error: Exception,
        operationType: OperationType,
        path: String
    ) {
        val currentUser = try {
            Firebase.auth.currentUser
        } catch (_: Exception) {
            null
        }

        val errInfo = JSONObject().apply {
            put("error", error.message ?: error.toString())
            put("operationType", operationType.name.lowercase())
            put("path", path)
            if (error is FirebaseFirestoreException) {
                put("code", error.code.name)
            }
            put("authInfo", JSONObject().apply {
                put("userId", currentUser?.uid ?: JSONObject.NULL)
                put("email", currentUser?.email ?: JSONObject.NULL)
                put("emailVerified", currentUser?.isEmailVerified ?: false)
                val providers = JSONArray()
                currentUser?.providerData?.forEach { info ->
                    providers.put(JSONObject().apply {
                        put("provider", info.providerId)
                        put("displayName", info.displayName ?: JSONObject.NULL)
                        put("email", info.email ?: JSONObject.NULL)
                    })
                }
                put("providerInfo", providers)
            })
        }

        Log.e(TAG, "Firestore Error: $errInfo", error)
    }
}
