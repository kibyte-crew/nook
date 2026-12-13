package io.github.kibyte_crew.nook.lend

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.repository.LendRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The notification's buttons. Not exported, and needs no PIN: it only takes copies back
 * or keeps them a little longer.
 */
class LendActionReceiver : BroadcastReceiver() {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun lending(): LendRepository

        fun dispatchers(): AppDispatchers
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val dependencies = EntryPointAccessors.fromApplication(context, Dependencies::class.java)
        val pending = goAsync()
        CoroutineScope(dependencies.dispatchers().io).launch {
            try {
                when (action) {
                    REMOVE -> dependencies.lending().removeAll()
                    EXTEND -> dependencies.lending().extend()
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val REMOVE = "io.github.kibyte_crew.nook.action.REMOVE_LENT"
        const val EXTEND = "io.github.kibyte_crew.nook.action.EXTEND_LENT"
    }
}
