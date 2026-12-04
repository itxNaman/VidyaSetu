package com.example.core

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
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
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = Firebase.auth.currentUser
    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

fun friendlyErrorMessage(exception: Throwable, isHindi: Boolean): String {
    val fsErr = generateSequence(exception) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    val raw = (fsErr?.message ?: exception.localizedMessage ?: "").lowercase()
    return when {
        "quota exceeded" in raw ->
            if (isHindi) "दैनिक डेटाबेस सीमा समाप्त हो गई है। कृपया कल पुनः प्रयास करें।"
            else "Daily free database quota reached. Quota resets tomorrow."
        "permission_denied" in raw || fsErr?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            if (isHindi) "इस डेटा को देखने या बदलने की अनुमति नहीं है।"
            else "Permission denied. Check your role or credentials."
        "unavailable" in raw || "network" in raw ->
            if (isHindi) "इंटरनेट उपलब्ध नहीं है। बदलाव ऑफ़लाइन सहेजे गए हैं।"
            else "Network unavailable. Offline changes will sync automatically."
        else -> fsErr?.localizedMessage ?: exception.localizedMessage
            ?: if (isHindi) "कुछ त्रुटि हुई। पुनः प्रयास करें।" else "Something went wrong. Please try again."
    }
}
