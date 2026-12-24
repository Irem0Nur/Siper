package com.siper.app.data

import org.json.JSONObject

data class NotificationDetails(
    val notificationId: Long,
    val subscriberName: String,
    val callerNumber: String?,
    val riskScore: Int,
    val riskLevel: String,
    val scenarios: List<String>,
) {
    companion object {
        fun fromJson(o: JSONObject): NotificationDetails = NotificationDetails(
            notificationId = o.getLong("notificationId"),
            subscriberName = o.getString("subscriberName"),
            callerNumber = if (o.isNull("callerNumber")) null else o.getString("callerNumber"),
            riskScore = o.getInt("riskScore"),
            riskLevel = o.getString("riskLevel"),
            scenarios = o.optJSONArray("scenarios").objects().map { it.getString("scenarioName") },
        )
    }
}
