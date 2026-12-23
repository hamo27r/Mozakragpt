package com.mozakra.app

import android.content.Context
import android.util.Base64
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import org.json.JSONArray
import org.json.JSONObject

internal data class CloudStudySnapshot(
    val stores: Map<String, Map<String, Any>>,
    val updatedAtMillis: Long?
)

internal object StudySyncClient {
    private const val FORMAT = "mozakra-cloud-sync"
    private const val VERSION = 1

    private fun functions(context: Context): FirebaseFunctions {
        check(FirebaseApp.getApps(context).isNotEmpty()) { "Firebase is not configured yet." }
        val user = FirebaseAuth.getInstance().currentUser
        check(user != null && !user.isAnonymous) {
            "Create an account or sign in before syncing across devices."
        }
        return FirebaseFunctions.getInstance("us-central1")
    }

    fun encodeLocalData(context: Context): String {
        val stores = JSONObject()
        LocalBackupCodec.allowedStores.forEach { name ->
            val values = context.getSharedPreferences(name, Context.MODE_PRIVATE).all
            val encoded = JSONObject()
            values.forEach { (key, value) ->
                val tagged = when (value) {
                    is String -> "s:" + value
                    is Boolean -> "b:" + value
                    is Int -> "i:" + value
                    is Long -> "l:" + value
                    is Float -> "f:" + value
                    is Set<*> -> {
                        val items = value.map { it as? String ?: error("Unsupported local list value.") }
                        "set:" + Base64.encodeToString(JSONArray(items).toString().toByteArray(Charsets.UTF_8), Base64.NO_WRAP or Base64.URL_SAFE)
                    }
                    else -> error("Unsupported local preference type in $name.")
                }
                encoded.put(key, tagged)
            }
            stores.put(name, encoded)
        }
        return JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("stores", stores)
            .toString()
    }

    fun decodeCloudData(payload: String): CloudStudySnapshot {
        require(payload.toByteArray(Charsets.UTF_8).size <= 180 * 1024) { "Cloud data is larger than the safety limit." }
        val root = JSONObject(payload)
        require(root.optString("format") == FORMAT && root.optInt("version", -1) == VERSION) {
            "Unsupported cloud study data."
        }
        val storesJson = root.optJSONObject("stores") ?: error("Cloud study data is missing.")
        val restored = linkedMapOf<String, Map<String, Any>>()
        val names = storesJson.keys()
        while (names.hasNext()) {
            val name = names.next()
            require(name in LocalBackupCodec.allowedStores) { "Unsupported cloud data section." }
            val encoded = storesJson.optJSONObject(name) ?: error("Invalid cloud data section.")
            val values = linkedMapOf<String, Any>()
            val keys = encoded.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val tagged = encoded.optString(key)
                values[key] = when {
                    tagged.startsWith("s:") -> tagged.substring(2)
                    tagged.startsWith("b:") -> tagged.substring(2).toBooleanStrict()
                    tagged.startsWith("i:") -> tagged.substring(2).toInt()
                    tagged.startsWith("l:") -> tagged.substring(2).toLong()
                    tagged.startsWith("f:") -> tagged.substring(2).toFloat().also { require(it.isFinite()) }
                    tagged.startsWith("set:") -> {
                        val json = String(Base64.decode(tagged.substring(4), Base64.NO_WRAP or Base64.URL_SAFE), Charsets.UTF_8)
                        val array = JSONArray(json)
                        buildSet {
                            for (i in 0 until array.length()) add(array.getString(i))
                        }
                    }
                    else -> error("Invalid cloud preference value.")
                }
            }
            restored[name] = values
        }
        return CloudStudySnapshot(restored, null)
    }

    suspend fun upload(context: Context): Boolean {
        val payload = encodeLocalData(context)
        val result = awaitTask(functions(context).getHttpsCallable("saveStudyData").call(mapOf("payload" to payload)))
        val data = result.data as? Map<*, *> ?: error("Invalid cloud save response.")
        return data["saved"] as? Boolean ?: false
    }

    suspend fun download(context: Context): CloudStudySnapshot? {
        val result = awaitTask(functions(context).getHttpsCallable("loadStudyData").call(emptyMap<String, Any>()))
        val data = result.data as? Map<*, *> ?: error("Invalid cloud restore response.")
        val payload = data["payload"] as? String ?: return null
        val updatedAt = (data["updatedAt"] as? Number)?.toLong()
        val snapshot = decodeCloudData(payload)
        return snapshot.copy(updatedAtMillis = updatedAt)
    }

    suspend fun deleteCloudData(context: Context): Boolean {
        val result = awaitTask(functions(context).getHttpsCallable("deleteStudyData").call(emptyMap<String, Any>()))
        val data = result.data as? Map<*, *> ?: error("Invalid cloud deletion response.")
        return data["deleted"] as? Boolean ?: false
    }

    private suspend fun <T> awaitTask(task: Task<T>): T =
        suspendCancellableCoroutine { continuation ->
            task.addOnSuccessListener { value ->
                if (continuation.isActive) continuation.resume(value)
            }.addOnFailureListener { error ->
                if (continuation.isActive) continuation.resumeWithException(error)
            }
        }
}
