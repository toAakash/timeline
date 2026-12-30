package io.github.toaakash.timeline.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import io.github.toaakash.timeline.data.ImageStore

@Composable
internal fun rememberImageStore(): ImageStore {
    val context = LocalContext.current
    return remember(context) { ImageStore(context) }
}

/** The stored photo [name], or null until it is loaded or if it can't be read. */
@Composable
internal fun rememberStoredImage(name: String, maxEdgePx: Int): ImageBitmap? {
    val store = rememberImageStore()
    val bitmap by produceState<ImageBitmap?>(
        initialValue = store.cached(name, maxEdgePx)?.asImageBitmap(),
        name,
        maxEdgePx,
    ) {
        value = store.load(name, maxEdgePx)?.asImageBitmap()
    }
    return bitmap
}

/** A stored card photo, cropped to fill [modifier]; [maxEdgePx] caps the decoded size. */
@Composable
fun CardImage(
    name: String,
    maxEdgePx: Int,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val bitmap = rememberStoredImage(name, maxEdgePx)
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant)) {
        bitmap?.let {
            Image(
                bitmap = it,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}
