package com.mozakra.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class AccountLinkResult(
    val email: String,
    val confirmationRequired: Boolean
)

internal data class SupabaseSession(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochSeconds: Long
)

/** Minimal Supabase Auth REST client. Only the public publishable key ships in the APK. */
internal object SupabaseAuthSession {
    suspend fun accessToken(context: Context): String = withContext(Dispatchers.IO) {
        val store = SecureSupabaseSessionStore(context.applicationContext)
        val saved = store.read()
        if (saved != null && saved.expiresAtEpochSeconds > System.currentTimeMillis() / 1000L + 60L) {
            return@withContext saved.accessToken
        }
        if (saved != null) {
            if (saved.refreshToken.isBlank()) {
                throw IllegalStateException(
                    "تعذر تجديد جلسة الحساب المحفوظة. سجّل الدخول إلى حسابك مرة أخرى؛ لم يتم إنشاء حساب بديل حتى لا تفقد الوصول إلى بياناتك السحابية."
                )
            }
            val refreshed = try {
                refresh(saved.refreshToken)
            } catch (error: Exception) {
                throw IllegalStateException(
                    "انتهت جلسة الحساب أو تعذر تجديدها. تحقّق من الاتصال ثم سجّل الدخول إلى حسابك مرة أخرى. لم يتم التحويل تلقائيًا إلى حساب جديد.",
                    error
                )
            }
            store.write(refreshed)
            return@withContext refreshed.accessToken
        }
        val created = signInAnonymously()
        store.write(created)
        created.accessToken
    }

    suspend fun linkCurrentGuestToEmail(
        context: Context,
        email: String,
        password: String
    ): AccountLinkResult = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        require(cleanEmail.matches(Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"))) {
            "Enter a valid email address."
        }
        require(password.length >= 8) { "Password must contain at least 8 characters." }
        val token = accessToken(context)
        val connection = (URL(BuildConfig.SUPABASE_URL.trimEnd('/') + "/auth/v1/user")
            .openConnection() as HttpURLConnection).apply {
            requestMethod = "PUT"
            connectTimeout = 15_000
            readTimeout = 20_000
            doOutput = true
            setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
        }
        try {
            val body = JSONObject().put("email", cleanEmail).put("password", password)
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val response = runCatching { JSONObject(responseText) }.getOrNull()
            if (status !in 200..299) {
                val message = response?.optString("msg")
                    ?.ifBlank { response.optString("message") }
                    ?.ifBlank { response.optString("error_description") }
                throw IllegalStateException(message?.takeIf { it.isNotBlank() }
                    ?: "Could not link this account (HTTP $status).")
            }
            val user = response?.optJSONObject("user") ?: response
            val returnedEmail = user?.optString("email")?.takeIf { it.isNotBlank() } ?: cleanEmail
            val confirmationRequired = user?.optString("email_confirmed_at").isNullOrBlank()
            AccountLinkResult(returnedEmail, confirmationRequired)
        } finally {
            connection.disconnect()
        }
    }

    suspend fun sendPasswordResetEmail(email: String) = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        require(cleanEmail.matches(Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"))) {
            "Enter a valid email address."
        }
        // Supabase returns a generic success response to avoid exposing whether an account exists.
        request("/auth/v1/recover", JSONObject().put("email", cleanEmail))
    }

    suspend fun signOut(context: Context) = withContext(Dispatchers.IO) {
        val store = SecureSupabaseSessionStore(context.applicationContext)
        val saved = store.read()
        var revokeFailure: Exception? = null
        try {
            if (saved != null && saved.accessToken.isNotBlank()) {
                val connection = (URL(BuildConfig.SUPABASE_URL.trimEnd('/') + "/auth/v1/logout")
                    .openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
                    setRequestProperty("Authorization", "Bearer ${saved.accessToken}")
                    setRequestProperty("Accept", "application/json")
                }
                try {
                    val status = connection.responseCode
                    if (status !in 200..299) {
                        revokeFailure = IllegalStateException("Supabase could not revoke the current session (HTTP $status).")
                    }
                } finally {
                    connection.disconnect()
                }
            }
        } catch (error: Exception) {
            revokeFailure = error
        } finally {
            store.clear()
        }
        revokeFailure?.let {
            throw IllegalStateException(
                "Signed out on this device, but the remote session could not be revoked. Check your connection.",
                it
            )
        }
    }

    suspend fun signInWithEmailPassword(
        context: Context,
        email: String,
        password: String
    ) = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        require(cleanEmail.isNotBlank() && password.isNotBlank()) {
            "Enter your email and password."
        }
        val session = request(
            "/auth/v1/token?grant_type=password",
            JSONObject().put("email", cleanEmail).put("password", password)
        ).toSession()
        SecureSupabaseSessionStore(context.applicationContext).write(session)
    }

    private fun signInAnonymously(): SupabaseSession = request(
        "/auth/v1/signup",
        JSONObject().put("data", JSONObject())
    ).toSession()

    private fun refresh(refreshToken: String): SupabaseSession = request(
        "/auth/v1/token?grant_type=refresh_token",
        JSONObject().put("refresh_token", refreshToken)
    ).toSession()

    private fun request(path: String, body: JSONObject): JSONObject {
        val connection = (URL(BuildConfig.SUPABASE_URL.trimEnd('/') + path)
            .openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 15_000
            doOutput = true
            setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
        }
        try {
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val serverMessage = runCatching {
                    val error = JSONObject(responseText)
                    error.optString("msg").ifBlank { error.optString("message") }
                }.getOrDefault("")
                val friendly = when {
                    serverMessage.contains("anonymous", ignoreCase = true) ->
                        "تسجيل الدخول السريع غير مفعّل في Supabase. يلزم تفعيل Anonymous Sign-Ins من إعدادات Authentication."
                    status == 429 -> "طلبات تسجيل الدخول كثيرة حاليًا. حاول مرة أخرى بعد قليل."
                    else -> "تعذر إنشاء جلسة آمنة مع Supabase (HTTP $status)."
                }
                throw IllegalStateException(friendly)
            }
            return JSONObject(responseText)
        } finally {
            connection.disconnect()
        }
    }

    private fun JSONObject.toSession(): SupabaseSession {
        val access = optString("access_token")
        val refresh = optString("refresh_token")
        require(access.isNotBlank() && refresh.isNotBlank()) {
            "لم يُرجع Supabase بيانات جلسة مكتملة. راجع إعدادات Authentication."
        }
        val expiry = optLong("expires_at", 0L).takeIf { it > 0L }
            ?: (System.currentTimeMillis() / 1000L + optLong("expires_in", 3600L))
        return SupabaseSession(access, refresh, expiry)
    }
}

private class SecureSupabaseSessionStore(context: Context) {
    private val preferences = context.getSharedPreferences("supabase_secure_session", Context.MODE_PRIVATE)

    @Synchronized
    fun read(): SupabaseSession? = runCatching {
        val encoded = preferences.getString("encrypted_session", null) ?: return null
        val packed = Base64.decode(encoded, Base64.NO_WRAP)
        require(packed.size > 12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            getOrCreateKey(),
            GCMParameterSpec(128, packed.copyOfRange(0, 12))
        )
        val json = JSONObject(String(cipher.doFinal(packed.copyOfRange(12, packed.size)), Charsets.UTF_8))
        SupabaseSession(json.getString("access"), json.getString("refresh"), json.getLong("expiresAt"))
    }.getOrElse {
        preferences.edit().remove("encrypted_session").apply()
        null
    }

    @Synchronized
    fun clear() {
        preferences.edit().remove("encrypted_session").apply()
    }

    @Synchronized
    fun write(session: SupabaseSession) {
        val json = JSONObject()
            .put("access", session.accessToken)
            .put("refresh", session.refreshToken)
            .put("expiresAt", session.expiresAtEpochSeconds)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val packed = cipher.iv + cipher.doFinal(json.toString().toByteArray(Charsets.UTF_8))
        preferences.edit()
            .putString("encrypted_session", Base64.encodeToString(packed, Base64.NO_WRAP))
            .apply()
    }

    private fun getOrCreateKey(): SecretKey {
        val alias = "com.mozakra.app.supabase.session"
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }
}
