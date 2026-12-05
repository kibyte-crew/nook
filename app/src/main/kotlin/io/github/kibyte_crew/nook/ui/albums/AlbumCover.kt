package io.github.kibyte_crew.nook.ui.albums

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import io.github.kibyte_crew.nook.ui.designsystem.LocalCensored
import io.github.kibyte_crew.nook.ui.designsystem.censor
import java.io.File

/** A two by two grid of an album's latest photos. Unfilled places stay blank. */
@Composable
fun AlbumCover(files: List<File>, modifier: Modifier = Modifier) {
    val censored = LocalCensored.current
    val context = LocalContext.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(2) { row ->
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(2) { column ->
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        files.getOrNull(row * 2 + column)?.let {
                            AsyncImage(
                                model = remember(it, censored) {
                                    ImageRequest.Builder(context).data(it).censor(censored).build()
                                },
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().censor(censored)
                            )
                        }
                    }
                }
            }
        }
    }
}
