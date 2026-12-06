package io.github.kibyte_crew.nook.ui.backup

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability

/** Whether this phone can sign in to Google and reach Drive. Many phones can't: no Google Play services. */
object GoogleServices {
    fun isAvailable(context: Context): Boolean =
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
}

/** Everything about Google Drive hides when this is false. */
val LocalGoogleServices = staticCompositionLocalOf { true }
