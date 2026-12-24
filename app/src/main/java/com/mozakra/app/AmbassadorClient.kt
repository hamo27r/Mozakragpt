package com.mozakra.app

import android.content.Context
import org.json.JSONObject

internal data class AmbassadorInvite(
    val code: String,
    val referrals: Int,
    val active: Boolean
)

internal object AmbassadorClient {
    suspend fun get(context: Context): AmbassadorInvite? = parseInvite(
        SupabaseFunctionClient.post(context, "ambassador", JSONObject().put("action", "get"))
    )

    suspend fun create(context: Context): AmbassadorInvite = parseInvite(
        SupabaseFunctionClient.post(context, "ambassador", JSONObject().put("action", "create"))
    ) ?: throw IllegalStateException("لم يتم إنشاء رمز الدعوة.")

    suspend fun redeem(context: Context, code: String) {
        val normalized = code.filterNot(Char::isWhitespace).uppercase()
        require(Regex("^[A-F0-9]{12}$").matches(normalized)) {
            "رمز الدعوة يجب أن يتكون من 12 حرفًا أو رقمًا."
        }
        SupabaseFunctionClient.post(
            context,
            "ambassador",
            JSONObject().put("action", "redeem").put("code", normalized)
        )
    }

    private fun parseInvite(response: JSONObject): AmbassadorInvite? {
        val invite = response.optJSONObject("invite") ?: return null
        val code = invite.optString("code")
        require(Regex("^[A-F0-9]{12}$").matches(code)) {
            "استجابة رمز الدعوة من الخادم غير صالحة."
        }
        return AmbassadorInvite(
            code = code,
            referrals = invite.optInt("referrals", 0).coerceAtLeast(0),
            active = invite.optBoolean("active", true)
        )
    }
}
