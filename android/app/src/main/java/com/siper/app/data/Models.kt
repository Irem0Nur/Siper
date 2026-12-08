package com.siper.app.data

import org.json.JSONArray
import org.json.JSONObject

/** Classes follow the domain model (Assignment 1). */
data class Subscriber(
    val subscriberId: Long,
    val name: String,
    val phoneNumber: String,
    val subscriptionDate: String,
    val setupComplete: Boolean,
    val trustedContactCount: Int,
) {
    companion object {
        fun fromJson(o: JSONObject) = Subscriber(
            subscriberId = o.getLong("subscriberId"),
            name = o.getString("name"),
            phoneNumber = o.getString("phoneNumber"),
            subscriptionDate = o.getString("subscriptionDate"),
            setupComplete = o.getBoolean("setupComplete"),
            trustedContactCount = o.optInt("trustedContactCount"),
        )
    }
}

data class TrustedContact(
    val contactId: Long,
    val name: String,
    val phoneNumber: String,
    val relationship: String,
) {
    companion object {
        val RELATIONSHIPS = listOf("Anne", "Baba", "Eş", "Çocuk", "Kardeş", "Akraba", "Arkadaş", "Diğer")

        fun fromJson(o: JSONObject) = TrustedContact(
            contactId = o.getLong("contactId"),
            name = o.getString("name"),
            phoneNumber = o.getString("phoneNumber"),
            relationship = o.getString("relationship"),
        )
    }
}

/** Result of checking one link in an SMS (US-06). */
data class LinkResult(val url: String, val host: String, val verdict: String, val reason: String) {
    val isDangerous get() = verdict == "PHISHING" || verdict == "SUSPICIOUS"

    fun toJson(): JSONObject = JSONObject()
        .put("url", url).put("host", host).put("verdict", verdict).put("reason", reason)

    companion object {
        fun fromJson(o: JSONObject) = LinkResult(
            url = o.getString("url"),
            host = o.optString("host"),
            verdict = o.getString("verdict"),
            reason = o.optString("reason"),
        )
    }
}

/** An SMS that Siper has scanned, kept on the phone (US-05). */
data class StoredMessage(
    val id: Long,
    val sender: String,
    val content: String,
    val receivedAt: Long,
    val riskLevel: String, // LOW, MEDIUM, HIGH, or UNKNOWN when the server could not be reached
    val riskScore: Int,
    val reasons: List<String>,
    val links: List<LinkResult>,
    val category: String = "NORMAL", // NORMAL, FRAUD or ADVERT (campaign / advertising)
) {
    val isAdvert get() = riskLevel == "LOW" && category == "ADVERT"
    val isWarning get() = riskLevel == "MEDIUM" || riskLevel == "HIGH"

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("sender", sender).put("content", content).put("receivedAt", receivedAt)
        .put("riskLevel", riskLevel).put("riskScore", riskScore)
        .put("reasons", JSONArray(reasons))
        .put("links", JSONArray(links.map { it.toJson() }))
        .put("category", category)

    companion object {
        fun fromJson(o: JSONObject) = StoredMessage(
            id = o.getLong("id"),
            sender = o.getString("sender"),
            content = o.getString("content"),
            receivedAt = o.getLong("receivedAt"),
            riskLevel = o.getString("riskLevel"),
            riskScore = o.optInt("riskScore"),
            reasons = o.optJSONArray("reasons").strings(),
            links = o.optJSONArray("links").objects().map(LinkResult::fromJson),
            category = o.optString("category", "NORMAL"),
        )
    }
}

/** An incoming call that Siper checked (US-07), kept on the phone. */
data class StoredCall(
    val id: Long,
    val number: String,
    val receivedAt: Long,
    val riskLevel: String, // LOW, MEDIUM, HIGH, or UNKNOWN when the server could not be reached
    val riskScore: Int,
    val reasons: List<String>,
) {
    val isWarning get() = riskLevel == "MEDIUM" || riskLevel == "HIGH"

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("number", number).put("receivedAt", receivedAt)
        .put("riskLevel", riskLevel).put("riskScore", riskScore)
        .put("reasons", JSONArray(reasons))

    companion object {
        fun fromJson(o: JSONObject) = StoredCall(
            id = o.getLong("id"),
            number = o.getString("number"),
            receivedAt = o.getLong("receivedAt"),
            riskLevel = o.getString("riskLevel"),
            riskScore = o.optInt("riskScore"),
            reasons = o.optJSONArray("reasons").strings(),
        )
    }
}

/** Result of checking an incoming caller (US-07). */
data class CallerResult(
    val phoneNumber: String?,
    val complaintCount: Int,
    val isSpoofed: Boolean,
    val isVerifiedInstitution: Boolean,
    val riskLevel: String,
    val riskScore: Int,
    val reasons: List<String>,
) {
    companion object {
        fun fromJson(o: JSONObject) = CallerResult(
            phoneNumber = if (o.isNull("phoneNumber")) null else o.getString("phoneNumber"),
            complaintCount = o.optInt("complaintCount"),
            isSpoofed = o.optBoolean("isSpoofed"),
            isVerifiedInstitution = o.optBoolean("isVerifiedInstitution"),
            riskLevel = o.getString("riskLevel"),
            riskScore = o.optInt("riskScore"),
            reasons = o.optJSONArray("reasons").strings(),
        )
    }
}

internal fun JSONArray?.strings(): List<String> =
    if (this == null) emptyList() else List(length()) { getString(it) }

internal fun JSONArray?.objects(): List<JSONObject> =
    if (this == null) emptyList() else List(length()) { getJSONObject(it) }
