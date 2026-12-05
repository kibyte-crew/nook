package io.github.kibyte_crew.nook.data.security

import io.github.kibyte_crew.nook.data.common.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Nook-initiated external flows during which leaving the app must not lock it. */
enum class ExternalFlow { PHOTO_PICKER, SHARE_SHEET, FOLDER_CHOOSER, DELETE_CONFIRMATION }

/**
 * App-lock state machine. Pure logic: Android lifecycle and screen-off callbacks
 * are forwarded by `:app`. Starts locked on every process start.
 */
class AppLock(private val clock: Clock, private val exemptionTtlMs: Long = EXEMPTION_TTL_MS) {
    private val _isLocked = MutableStateFlow(true)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private data class Exemption(val flow: ExternalFlow, val startedRealtime: Long)

    /** Off means leaving Nook or turning the screen off doesn't lock; a new process still starts locked. */
    @Volatile var autoLock = true

    @Volatile private var exemption: Exemption? = null

    @Volatile private var leftDuringExemption = false

    fun unlock() {
        _isLocked.value = false
    }

    fun lock() {
        _isLocked.value = true
        exemption = null
        leftDuringExemption = false
    }

    /** Call right before launching a system picker, share sheet, SAF chooser or delete dialog. */
    fun beginExternalFlow(flow: ExternalFlow) {
        exemption = Exemption(flow, clock.elapsedRealtime())
    }

    /** Call from the flow's result callback. Locks if the exemption ran out while away. */
    fun endExternalFlow() {
        val expired = isExemptionExpired()
        exemption = null
        if (leftDuringExemption && expired) lock()
        leftDuringExemption = false
    }

    /** ProcessLifecycleOwner ON_STOP. */
    fun onAppBackgrounded() = onLeave()

    /** ACTION_SCREEN_OFF. */
    fun onScreenOff() = onLeave()

    /** ProcessLifecycleOwner ON_START: enforce the 5-minute cap on an exemption used while away. */
    fun onAppForegrounded() {
        if (leftDuringExemption && isExemptionExpired()) lock()
    }

    private fun onLeave() {
        if (!autoLock) return
        if (exemption != null && !isExemptionExpired()) {
            leftDuringExemption = true
        } else {
            lock()
        }
    }

    private fun isExemptionExpired(): Boolean {
        val e = exemption ?: return true
        val elapsed = clock.elapsedRealtime() - e.startedRealtime
        return elapsed < 0 || elapsed >= exemptionTtlMs
    }

    companion object {
        const val EXEMPTION_TTL_MS = 5 * 60_000L
    }
}
