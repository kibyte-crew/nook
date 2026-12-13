package io.github.kibyte_crew.nook.lend

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.kibyte_crew.nook.data.common.Clock
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.repository.LentState
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** Keeps the removal timer and the notification in step with what is lent. */
class LendController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clock: Clock,
    private val settings: SettingsRepository
) {
    suspend fun onState(state: LentState?) {
        if (state == null) {
            LendRemovalWorker.cancel(context)
        } else {
            LendRemovalWorker.schedule(context, state.expiresAtMillis - clock.nowMillis())
        }
        LendNotification.show(context, state, settings.settings.first().accent, clock.nowMillis())
    }
}
