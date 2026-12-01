package com.hiennv.flutter_callkit_incoming

import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.telecom.PhoneAccount
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.util.Log
import androidx.annotation.RequiresApi

@RequiresApi(Build.VERSION_CODES.M)
class InAppCallManager(private val context: Context) {

    companion object {
        private const val ACCOUNT_ID = "flutter_callkit_incoming_in_app_call_account"
        private const val TAG = "InAppCallManager"

        /** API 28 added [PhoneAccount.EXTRA_LOG_SELF_MANAGED_CALLS]. */
        fun isSystemCallLogSupported(): Boolean =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

        // Set when the call log setting changed during a call. The end of the
        // last call registers the account again.
        @Volatile
        private var registrationPending = false

        fun deferRegistration() {
            registrationPending = true
        }

        fun registerIfPending(context: Context) {
            if (!registrationPending) return
            registrationPending = false
            InAppCallManager(context.applicationContext).registerPhoneAccount()
        }
    }

    /** True when Telecom accepted the registration. */
    fun registerPhoneAccount(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false

        // Runs on the plugin-attach path, so anything thrown here crashes the host app
        // at startup. Telecom raises SecurityException without MANAGE_OWN_CALLS and
        // IllegalArgumentException on some OEM builds; neither is worth a crash.
        return try {
            val telecomManager =
                context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager ?: return false
            val componentName = ComponentName(context, CallkitConnectionService::class.java)
            val handle = PhoneAccountHandle(componentName, ACCOUNT_ID)

            val builder = PhoneAccount.builder(handle, "Callkit Incoming In-App Call")
                .setCapabilities(PhoneAccount.CAPABILITY_SELF_MANAGED)
            if (isSystemCallLogSupported()) {
                // Off unless the app opted in, as before this setting existed.
                builder.setExtras(Bundle().apply {
                    putBoolean(
                        PhoneAccount.EXTRA_LOG_SELF_MANAGED_CALLS,
                        isSystemCallLogEnabled(context),
                    )
                })
            }

            telecomManager.registerPhoneAccount(builder.build())
            Log.d(TAG, "PhoneAccount registered.")
            true
        } catch (e: Exception) {
            Log.e(TAG, "registerPhoneAccount failed — self-managed Telecom unavailable", e)
            false
        }
    }

    fun unregisterPhoneAccount() {
        try {
            val telecomManager =
                context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager ?: return
            val componentName = ComponentName(context, CallkitConnectionService::class.java)
            val handle = PhoneAccountHandle(componentName, ACCOUNT_ID)

            telecomManager.unregisterPhoneAccount(handle)
            Log.d(TAG, "PhoneAccount unregistered.")
        } catch (e: Exception) {
            Log.e(TAG, "unregisterPhoneAccount failed", e)
        }
    }

    fun getPhoneAccountHandle(): PhoneAccountHandle {
        return PhoneAccountHandle(
            ComponentName(context, CallkitConnectionService::class.java),
            ACCOUNT_ID
        )
    }
}
