package io.github.toaakash.timeline.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.timeline.Card
import kotlinx.coroutines.launch

/**
 * The photos of a card or journal entry, with a tile to add more (F73). A picked photo is copied into
 * the app right away and reported one at a time through [onAdd]. While copying, [onBusy] is true, so
 * that saving can wait for the rest. [onPreview] picks the photo shown on the card, where that applies.
 */
@Composable
internal fun PhotosEditor(
    images: List<String>,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
    onBusy: (Boolean) -> Unit,
    onPreview: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val store = rememberImageStore()
    val scope = rememberCoroutineScope()
    val count by rememberUpdatedState(images.size)
    var progress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val fullMessage = stringResource(R.string.photos_full, Card.MAX_IMAGES)
    // The picker's own limit applies too, which the phone decides.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        val chosen = uris.take(Card.MAX_IMAGES - count)
        if (chosen.isNotEmpty()) {
            onBusy(true)
            scope.launch {
                var failed = false
                chosen.forEachIndexed { index, uri ->
                    progress = index + 1 to chosen.size
                    val name = store.import(uri)
                    if (name != null) onAdd(name) else failed = true
                }
                progress = null
                onBusy(false)
                if (failed) Toast.makeText(context, R.string.photo_failed, Toast.LENGTH_SHORT).show()
            }
        }
        if (chosen.size < uris.size) {
            Toast.makeText(context, fullMessage, Toast.LENGTH_LONG).show()
        }
    }

    Column {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // First, so that it stays in reach however many photos there are.
            if (images.size < Card.MAX_IMAGES && progress == null) {
                item(key = "add") {
                    AddPhotoTile(
                        onClick = {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    )
                }
            }
            itemsIndexed(images, key = { _, name -> name }) { index, name ->
                PhotoTile(
                    name = name,
                    isPreview = onPreview != null && index == 0,
                    onSetPreview = onPreview?.let { { it(name) } },
                    onRemove = { onRemove(name) },
                )
            }
        }
        progress?.let { (done, total) ->
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.photos_adding, done, total), style = MaterialTheme.typography.bodySmall)
        }
    }
}

private val PhotoTileSize = 96.dp

@Composable
private fun PhotoTile(name: String, isPreview: Boolean, onSetPreview: (() -> Unit)?, onRemove: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier
            .size(PhotoTileSize)
            .clip(shape)
            .then(if (isPreview) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier),
    ) {
        CardImage(name = name, maxEdgePx = 256, modifier = Modifier.matchParentSize())
        onSetPreview?.let {
            PhotoAction(
                icon = if (isPreview) R.drawable.ic_star else R.drawable.ic_star_outline,
                description = stringResource(if (isPreview) R.string.preview_photo else R.string.set_preview),
                onClick = it,
                modifier = Modifier.align(Alignment.TopStart),
            )
        }
        PhotoAction(
            icon = R.drawable.ic_close,
            description = stringResource(R.string.remove_photo),
            onClick = onRemove,
            modifier = Modifier.align(Alignment.TopEnd),
        )
    }
}

/** A small icon button on top of a photo: a dark disc keeps it visible on any picture. */
@Composable
private fun PhotoAction(
    @DrawableRes icon: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(24.dp).background(Color.Black.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = description,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun AddPhotoTile(onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .size(PhotoTileSize)
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(painter = painterResource(R.drawable.ic_add), contentDescription = null)
        Text(
            text = stringResource(R.string.add_photos),
            style = MaterialTheme.typography.labelSmall,
        )
    }
}
