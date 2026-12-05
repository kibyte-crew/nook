package io.github.kibyte_crew.nook.data.security

import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** How Nook is protected. Both locks are optional; with neither, it opens straight away. */
data class LockSetup(val onboarded: Boolean, val deviceAuth: Boolean, val pin: Boolean) {
    val required: Boolean get() = deviceAuth || pin
}

@Singleton
class LockSetupRepository @Inject constructor(
    private val settings: SettingsRepository,
    private val pins: PinManager
) {
    private val migration = Mutex()

    /** Only what was installed before this process started can need adopting. */
    private var adopted = false

    val setup: Flow<LockSetup> = flow {
        adoptExistingInstall()
        emitAll(
            combine(settings.settings, pins.isPinSet) { s, pin -> LockSetup(s.onboarded, s.deviceAuthLock, pin) }
                .distinctUntilChanged()
        )
    }

    private suspend fun adoptExistingInstall() = migration.withLock {
        if (adopted) return@withLock
        adopted = true
        if (!settings.settings.first().onboarded && pins.isPinSet.first()) {
            if (settings.adoptExistingInstall()) pins.clearPin()
        }
    }
}
