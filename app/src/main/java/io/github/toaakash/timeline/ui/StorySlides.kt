package io.github.toaakash.timeline.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.timeline.Story
import java.time.LocalDate
import kotlin.math.absoluteValue
import kotlinx.coroutines.delay

/**
 * The slides at the top of the Memories tab, one for each story (F135). They move on by themselves until
 * the user swipes, and only while [playing].
 */
@Composable
internal fun StorySlides(
    stories: List<Story>,
    pager: PagerState,
    today: LocalDate,
    playing: Boolean,
    onOpen: (Story) -> Unit,
    modifier: Modifier = Modifier,
) {
    val auto = rememberAutoPlay()
    var touched by remember(stories) { mutableStateOf(false) }
    LaunchedEffect(pager, stories) {
        pager.interactionSource.interactions.collect { if (it is DragInteraction.Start) touched = true }
    }
    if (auto && playing && !touched) {
        LaunchedEffect(pager, stories) {
            // Once through, and then it rests on the last one.
            while (pager.currentPage < stories.lastIndex) {
                delay(COVER_MILLIS)
                pager.animateScrollToPage(pager.currentPage + 1, animationSpec = tween(700))
            }
        }
    }
    Column(modifier) {
        HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(horizontal = 26.dp),
            pageSpacing = 10.dp,
            key = { stories.getOrNull(it)?.id ?: it },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { page ->
            val story = stories.getOrNull(page) ?: return@HorizontalPager
            // How far this slide is from the middle, from -1 to 1.
            fun away() = ((pager.currentPage - page) + pager.currentPageOffsetFraction).coerceIn(-1f, 1f)
            StoryCover(
                story = story,
                today = today,
                moving = auto && playing && pager.settledPage == page,
                away = ::away,
                onClick = { onOpen(story) },
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    val shrink = 1f - 0.07f * away().absoluteValue
                    scaleX = shrink
                    scaleY = shrink
                    alpha = 1f - 0.35f * away().absoluteValue
                },
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        ) {
            stories.indices.forEach { index ->
                val width by animateFloatAsState(if (index == pager.currentPage) 20f else 7f, label = "dot")
                val color = MaterialTheme.colorScheme.let { if (index == pager.currentPage) it.primary else it.outlineVariant }
                Box(Modifier.width(width.dp).height(7.dp).background(color, CircleShape))
            }
        }
    }
}

@Composable
private fun StoryCover(
    story: Story,
    today: LocalDate,
    moving: Boolean,
    away: () -> Float,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    PhotoTheme(tint = null, dark = true) {
        val look = remember(story) { story.look() }
        val photos = story.cover.map { rememberStoredImage(it, COVER_EDGE_PX) }
        val zoom = slowZoom(moving)
        val shape = RoundedCornerShape(28.dp)
        OverPicture(
            photos = photos,
            picture = {
                StoryPicture(
                    photos = photos,
                    look = look,
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        // Drifts the other way while swiping, which gives the slides some depth.
                        val grown = zoom() + 0.10f * away().absoluteValue
                        scaleX = grown
                        scaleY = grown
                        translationX = away() * size.width * 0.05f
                    },
                )
            },
            modifier = modifier
                .clip(shape)
                .background(lerp(Color.Black, look.color(), 0.2f))
                .clickable(onClickLabel = stringResource(R.string.story_open), onClick = onClick),
        ) {
            Box(Modifier.fillMaxSize().padding(12.dp)) {
                StoryLabel(story)
                StoryGlass(look.color(), Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 13.dp),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = story.title(today),
                                fontSize = 25.sp,
                                lineHeight = 29.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(shadow = glassTextShadow()),
                            )
                            Text(
                                text = story.summary(),
                                fontSize = 14.sp,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(shadow = glassTextShadow()),
                            )
                        }
                        Box(Modifier.size(44.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                            Icon(painterResource(R.drawable.ic_play), contentDescription = null, tint = Color(0xFF10172B))
                        }
                    }
                }
            }
        }
    }
}

/** A very slow zoom in and out while [moving]. It holds still where it is otherwise. */
@Composable
internal fun slowZoom(moving: Boolean): () -> Float {
    val scale = remember { Animatable(1f) }
    LaunchedEffect(moving) {
        while (moving) {
            val left = (MAX_ZOOM - scale.value) / (MAX_ZOOM - 1f)
            scale.animateTo(MAX_ZOOM, tween((ZOOM_MILLIS * left).toInt(), easing = LinearOutSlowInEasing))
            scale.animateTo(1f, tween(ZOOM_MILLIS))
        }
    }
    return { scale.value }
}

private const val COVER_EDGE_PX = 960
private const val COVER_MILLIS = 5500L
private const val ZOOM_MILLIS = 9000
private const val MAX_ZOOM = 1.09f
