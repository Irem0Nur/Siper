package com.siper.app.call

import android.telecom.Call
import android.telecom.CallScreeningService
import com.siper.app.SiperApp
import com.siper.app.notify.Notifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * US-07: Android gives the number of each incoming call to this service once the
 * user makes Siper the call screening app. (Android only does this for numbers
 * that are not in the phone's contacts.) Siper looks the number up (complaints,
 * spoofing), keeps the result in the app's call list and shows a warning for a
 * risky caller. The call is always allowed through: Siper never ends a call.
 */
class SiperCallScreeningService : CallScreeningService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onScreenCall(callDetails: Call.Details) {
        val allow = CallResponse.Builder().build()
        val repository = (application as SiperApp).repository
        if (callDetails.callDirection != Call.Details.DIRECTION_INCOMING || !repository.isLoggedIn) {
            respondToCall(callDetails, allow)
            return
        }
        val number = callDetails.handle?.schemeSpecificPart.orEmpty()
        scope.launch {
            // Android expects an answer within about 5 seconds.
            try {
                val call = withTimeoutOrNull(3_500) { repository.screenCall(number) }
                if (call?.isWarning == true) Notifier.showCallWarning(this@SiperCallScreeningService, call)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                // An unavailable assessment must not block the call or create a verdict.
            } finally {
                respondToCall(callDetails, allow)
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
