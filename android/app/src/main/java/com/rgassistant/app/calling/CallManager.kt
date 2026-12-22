package com.rgassistant.app.calling

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.ContextCompat
import com.rgassistant.app.data.model.CallOutcome
import com.rgassistant.app.data.model.ContactRecord

/**
 * Initiates real Android SIM phone calls using the exact phoneNumber stored
 * on the verified ContactRecord. Never reports success unless Android actually
 * starts the ACTION_CALL or ACTION_DIAL intent without exception.
 */
class CallManager(private val context: Context) {

    fun placeCall(record: ContactRecord): CallOutcome {
        val exactNumber = record.phoneNumber.trim()
        if (exactNumber.isEmpty() || exactNumber.none { it.isDigit() }) {
            return CallOutcome.Failed("Selected contact has no valid phone number.")
        }

        val telUri = Uri.fromParts("tel", exactNumber, null)
        val hasCallPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        if (hasCallPermission) {
            val callIntent = Intent(Intent.ACTION_CALL, telUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (callIntent.resolveActivity(context.packageManager) != null) {
                return try {
                    context.startActivity(callIntent)
                    CallOutcome.DirectCallStarted(record)
                } catch (e: SecurityException) {
                    openDialerFallback(record, telUri, "Call permission was revoked by Android.")
                } catch (e: ActivityNotFoundException) {
                    CallOutcome.Failed("No phone calling app is available on this device.")
                } catch (e: Exception) {
                    CallOutcome.Failed("Could not start call: ${e.message ?: "Unknown error"}")
                }
            }
        }

        return openDialerFallback(
            record = record,
            telUri = telUri,
            reason = if (!hasCallPermission) {
                "CALL_PHONE permission not granted — opened dialer with exact number."
            } else {
                "Direct calling unavailable — opened dialer with exact number."
            }
        )
    }

    private fun openDialerFallback(
        record: ContactRecord,
        telUri: Uri,
        reason: String
    ): CallOutcome {
        val dialIntent = Intent(Intent.ACTION_DIAL, telUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (dialIntent.resolveActivity(context.packageManager) != null) {
            try {
                context.startActivity(dialIntent)
                CallOutcome.DialerOpened(record, reason)
            } catch (e: ActivityNotFoundException) {
                CallOutcome.Failed("No dialer app found on this device.")
            } catch (e: Exception) {
                CallOutcome.Failed("Could not open dialer: ${e.message ?: "Unknown error"}")
            }
        } else {
            CallOutcome.Failed("Device does not support telephony or dialer intents.")
        }
    }
}
