package io.github.toaakash.timeline.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.toaakash.timeline.R

/** A row of photos. Tapping one opens it full screen, where the rest are a swipe away (F74). */
@Composable
internal fun PhotoStrip(images: List<String>) {
    var open by rememberSaveable { mutableStateOf<Int?>(null) }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        itemsIndexed(images, key = { _, name -> name }) { index, name ->
            CardImage(
                name = name,
                maxEdgePx = STRIP_EDGE_PX,
                contentDescription = stringResource(R.string.card_photo, index + 1, images.size),
                modifier = Modifier
                    .width(if (images.size == 1) 280.dp else 230.dp)
                    .height(170.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(
                        onClickLabel = stringResource(R.string.open_photo, index + 1, images.size),
                        onClick = { open = index },
                    ),
            )
        }
    }
    open?.takeIf { it in images.indices }?.let { first -> PhotoViewer(images, first, onDismiss = { open = null }) }
}

@Composable
private fun PhotoViewer(images: List<String>, first: Int, onDismiss: () -> Unit) {
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val pager = rememberPagerState(initialPage = first) { images.size }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                val store = rememberImageStore()
                val picture by produceState<ImageBitmap?>(null, images[page]) {
                    value = store.load(images[page], FULL_EDGE_PX)?.asImageBitmap()
                }
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    picture?.let {
                        Image(
                            bitmap = it,
                            contentDescription = stringResource(R.string.card_photo, page + 1, images.size),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
            Box(Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp)) {
                IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd)) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close), tint = Color.White)
                }
                Text(
                    text = "${pager.currentPage + 1} / ${images.size}",
                    color = Color.White,
                    modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
                )
            }
        }
    }
}

private const val STRIP_EDGE_PX = 768
private const val FULL_EDGE_PX = 1600
