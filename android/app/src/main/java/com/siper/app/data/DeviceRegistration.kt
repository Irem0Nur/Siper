package com.siper.app.data

import org.json.JSONObject

data class DeviceRegistration(
    val deviceId: String,
    val fcmToken: String,
    val platform: String = "android",
) {
    fun toJson(): JSONObject = JSONObject()
        .put("deviceId", deviceId)
        .put("fcmToken", fcmToken)
        .put("platform", platform)
}
