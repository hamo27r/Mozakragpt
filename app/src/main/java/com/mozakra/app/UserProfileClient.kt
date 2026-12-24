package com.mozakra.app

import android.content.Context
import org.json.JSONObject

internal data class MozakraUserProfile(
    val displayName: String,
    val isAnonymous: Boolean
)

internal object UserProfileClient {
    suspend fun get(context: Context): MozakraUserProfile {
        val response = SupabaseFunctionClient.post(
            context,
            "user-profile",
            JSONObject().put("action", "get")
        )
        val profile = response.optJSONObject("profile") ?: JSONObject()
        return MozakraUserProfile(
            displayName = profile.optString("display_name", "Student"),
            isAnonymous = response.optBoolean("isAnonymous", true)
        )
    }

    suspend fun update(context: Context, displayName: String): MozakraUserProfile {
        require(displayName.trim().length in 1..60) {
            "Display name must contain 1 to 60 characters."
        }
        val response = SupabaseFunctionClient.post(
            context,
            "user-profile",
            JSONObject().put("action", "update").put("displayName", displayName.trim())
        )
        val profile = response.optJSONObject("profile") ?: JSONObject()
        return MozakraUserProfile(
            displayName = profile.optString("display_name", displayName.trim()),
            isAnonymous = response.optBoolean("isAnonymous", true)
        )
    }
}
