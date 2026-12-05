package io.github.kibyte_crew.nook.ui.designsystem

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext

/**
 * The compression notification needs permission on Android 13 and later. Asked once there is a
 * video to compress; compression runs either way. [onAsking] must keep the dialog from locking Nook.
 */
@Composable
fun AskNotificationPermission(needed: Boolean, onAsking: () -> Unit, onAnswered: () -> Unit) {
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(RequestPermission()) { onAnswered() }
    LaunchedEffect(needed) {
        if (needed &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            onAsking()
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
