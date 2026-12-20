package com.example.online

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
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

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?,
): Exception {
    val user = runCatching { Firebase.auth.currentUser }.getOrNull()
    val providerArray = JSONArray()
    user?.providerData?.forEach { info ->
        providerArray.put(
            JSONObject().apply {
                put("providerId", info.providerId)
            },
        )
    }

    val payload = JSONObject().apply {
        put("error", exception.message ?: exception.toString())
        put("operationType", operationType.value)
        put("path", path ?: JSONObject.NULL)
        put(
            "authInfo",
            JSONObject().apply {
                put("userId", user?.uid ?: JSONObject.NULL)
                put("providerCount", providerArray.length())
                put("providerInfo", providerArray)
            },
        )
    }
    val json = payload.toString()
    Log.e("FirestoreError", json, exception)
    return if (exception is Exception) exception else RuntimeException(json, exception)
}
