package com.hiennv.flutter_callkit_incoming

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet

/**
 * The caller name the app gave a call that is already shown
 * ([FlutterCallkitIncomingPlugin.updateCallerName]), kept in memory only.
 *
 * Every place that draws a caller name (incoming / ongoing notification,
 * full-screen incoming screen, Telecom Connection) resolves it through here,
 * so a name set later never has to be written into the call data the plugin
 * stores in SharedPreferences or into Telecom extras.
 *
 * Entries live until the call ends (decline / end / timeout, endCall,
 * endAllCalls) or the process dies.
 */
object CallerDisplayNames {

    /** Call id -> name the app set. */
    private val names = ConcurrentHashMap<String, String>()

    /** Called on the main thread with the id of the call whose name changed. */
    private val listeners = CopyOnWriteArraySet<(String) -> Unit>()

    fun set(callId: String, name: String) {
        if (callId.isEmpty() || name.isEmpty()) return
        names[callId] = name
        val notify = Runnable { listeners.forEach { it(callId) } }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            notify.run()
        } else {
            Handler(Looper.getMainLooper()).post(notify)
        }
    }

    fun get(callId: String): String? = names[callId]

    /** The name to draw for [data]: the name the app set for the call, else the bundle's own. */
    fun resolve(data: Bundle?): String {
        val id = data?.getString(CallkitConstants.EXTRA_CALLKIT_ID, "") ?: ""
        if (id.isNotEmpty()) {
            names[id]?.let { return it }
        }
        return data?.getString(CallkitConstants.EXTRA_CALLKIT_NAME_CALLER, "") ?: ""
    }

    fun remove(callId: String) {
        names.remove(callId)
    }

    fun clear() {
        names.clear()
    }

    fun addListener(listener: (String) -> Unit) {
        listeners.add(listener)
    }

    fun removeListener(listener: (String) -> Unit) {
        listeners.remove(listener)
    }
}
