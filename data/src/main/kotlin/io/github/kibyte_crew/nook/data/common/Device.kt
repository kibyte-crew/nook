package io.github.kibyte_crew.nook.data.common

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Whether downloading costs the user nothing per byte. */
interface NetworkState {
    fun isUnmetered(): Boolean
}

class AndroidNetworkState @Inject constructor(@ApplicationContext private val context: Context) : NetworkState {
    // ACCESS_NETWORK_STATE is declared by :app, which lint here can't see.
    @SuppressLint("MissingPermission")
    override fun isUnmetered(): Boolean =
        !context.getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered
}

/** What heavy work has to check before going on. */
interface PowerState {
    /** Battery charge in percent. */
    fun current(): Int

    fun isOverheating(): Boolean
}
