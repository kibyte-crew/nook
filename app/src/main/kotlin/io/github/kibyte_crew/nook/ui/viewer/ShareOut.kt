package io.github.kibyte_crew.nook.ui.viewer

import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.model.Item
import io.github.kibyte_crew.nook.data.model.ItemKind
import io.github.kibyte_crew.nook.ui.designsystem.ConfirmSheet
import io.github.kibyte_crew.nook.ui.share.ShareReceiverActivity
import java.io.File

/**
 * Sending an item to another app: confirm, copy it out of the vault, then the system's share sheet.
 * Returns what the share button calls.
 */
@Composable
internal fun rememberShareOut(viewModel: ViewerViewModel): (Item) -> Unit {
    var asking by remember { mutableStateOf<Item?>(null) }
    val context = LocalContext.current
    val failed = stringResource(R.string.share_out_failed)
    val launcher = rememberLauncherForActivityResult(StartActivityForResult()) { viewModel.onShareClosed() }

    asking?.let { item ->
        val video = item.kind == ItemKind.VIDEO
        ConfirmSheet(
            title = stringResource(if (video) R.string.share_out_video else R.string.share_out_photo),
            text = stringResource(R.string.share_out_body),
            confirmLabel = stringResource(R.string.viewer_share),
            onConfirm = {
                asking = null
                viewModel.prepareShare(item) { file ->
                    if (file == null) {
                        Toast.makeText(context.applicationContext, failed, Toast.LENGTH_SHORT).show()
                    } else {
                        viewModel.onShareOpening()
                        launcher.launch(chooser(context, file, item.mime))
                    }
                }
            },
            onDismiss = { asking = null }
        )
    }
    return { asking = it }
}

private fun chooser(context: Context, file: File, storedMime: String): Intent {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.share", file)
    val send = Intent(Intent.ACTION_SEND)
        // The copy may be a different type from the one recorded.
        .setType(context.contentResolver.getType(uri) ?: storedMime)
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(null, uri)
    // Sharing back into Nook would be pointless.
    val ownTarget = ComponentName(context, ShareReceiverActivity::class.java)
    return Intent.createChooser(send, null).putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(ownTarget))
}
