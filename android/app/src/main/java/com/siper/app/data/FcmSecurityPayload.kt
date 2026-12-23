package com.siper.app.data

data class FcmSecurityPayload(
    val type: String,
    val riskLevel: String,
    val notificationId: String?,
) {
    companion object {
        fun fromData(data: Map<String, String>): FcmSecurityPayload? {
            val type = data["type"]?.trim()?.uppercase() ?: return null
            val riskLevel = data["riskLevel"]?.trim()?.uppercase() ?: return null
            if (type != "HIGH_RISK_CALL" || riskLevel != "HIGH") return null
            val notificationId = data["notificationId"]?.trim()?.takeIf { it.isNotEmpty() }
            return FcmSecurityPayload(type, riskLevel, notificationId)
        }
    }
}
