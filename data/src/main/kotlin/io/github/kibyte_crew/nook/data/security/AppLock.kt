package io.github.kibyte_crew.nook.data.security

import io.github.kibyte_crew.nook.data.common.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Nook-initiated external flows during which leaving the app must not lock it. */
enum class ExternalFlow {
    PHOTO_PICKER,
    SHARE_SHEET,
    FOLDER_CHOOSER,
    DELETE_CONFIRMATION,
    PERMISSION_REQUEST,
    DEVICE_AUTH,
    GOOGLE_SIGN_IN
}

/**
 * App-lock state machine. Pure logic: Android lifecycle and screen-off callbacks
 * are forwarded by `:app`. Starts locked on every process start.
 */
class AppLock(private val clock: Clock, private val exemptionTtlMs: Long = EXEMPTION_TTL_MS) {
    private val _isLocked = MutableStateFlow(true)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private data class Exemption(val flow: ExternalFlow, val startedRealtime: Long)

    /** How long Nook may be away before locking; null never locks. A new process starts locked anyway. */
    @Volatile var lockDelayMs: Long? = 0L

    /** When Nook was last left, while a delay is running. */
    @Volatile private var leftAt: Long? = null

    @Volatile private var exemption: Exemption? = null

    @Volatile private var leftDuringExemption = false

    /** False when the user has chosen no lock at all. Locked until the choice is known. */
    @Volatile private var required = true

    fun setRequired(value: Boolean) {
        required = value
        if (!value) unlock()
    }

    fun unlock() {
        leftAt = null
        _isLocked.value = false
    }

    fun lock() {
        if (!required) return
        _isLocked.value = true
        exemption = null
        leftDuringExemption = false
        leftAt = null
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

    /** Back in view: lock if the delay, or the 5-minute cap on an exemption, ran out while away. */
    fun onAppForegrounded() {
        if (leftDuringExemption && isExemptionExpired()) lock()
        val left = leftAt ?: return
        leftAt = null
        val delay = lockDelayMs ?: return
        val away = clock.elapsedRealtime() - left
        if (away < 0 || away >= delay) lock()
    }

    /** True while Nook itself opened the picker or dialog the user is in. */
    val inExternalFlow: Boolean get() = exemption != null && !isExemptionExpired()

    private fun onLeave() {
        val delay = lockDelayMs ?: return
        if (exemption != null && !isExemptionExpired()) {
            leftDuringExemption = true
        } else if (delay <= 0) {
            lock()
        } else if (leftAt == null) {
            leftAt = clock.elapsedRealtime()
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
