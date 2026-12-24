package com.siper.app.data

import org.json.JSONObject

internal fun verificationHint(response: String): String? =
    JSONObject(response).optString("devCode").takeIf { it.matches(Regex("[0-9]{6}")) }
