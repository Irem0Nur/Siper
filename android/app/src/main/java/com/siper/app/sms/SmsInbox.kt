package com.siper.app.sms

import android.content.Context
import android.provider.Telephony

/** One SMS already stored in the phone's inbox. */
data class InboxSms(val address: String, val body: String, val date: Long)

/** Reads the newest SMS from the phone's inbox (needs the READ_SMS permission). */
object SmsInbox {

    fun readLatest(context: Context, limit: Int): List<InboxSms> {
        val projection = arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE)
        val result = mutableListOf<InboxSms>()
        context.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            projection,
            null,
            null,
            "${Telephony.Sms.DATE} DESC",
        )?.use { cursor ->
            val addressCol = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            val bodyCol = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val dateCol = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
            while (cursor.moveToNext() && result.size < limit) {
                val body = cursor.getString(bodyCol).orEmpty()
                if (body.isBlank()) continue
                result += InboxSms(
                    address = cursor.getString(addressCol) ?: "Bilinmeyen",
                    body = body,
                    date = cursor.getLong(dateCol),
                )
            }
        }
        return result
    }
}
