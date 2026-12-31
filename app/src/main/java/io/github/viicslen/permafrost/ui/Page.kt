package io.github.viicslen.permafrost.ui

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.blur.BlurRadiusSpec
import androidx.compose.ui.graphics.blur.BlurStop
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Room for the floating bar at the bottom. */
private val barSpace = 104.dp
private val titleHeight = 148.dp
private val stretchedTitleHeight = 300.dp

/**
 * A scrolling page with a large title that stretches when pulled, which also brings the content within reach
 * of a thumb. Everything is one grid, so app tiles and full-width rows can share a page.
 */
@Composable
fun Page(
    title: String,
    caption: String,
    maxWidth: Dp = 840.dp,
    bottomSpace: Dp = barSpace,
    content: LazyGridScope.() -> Unit,
) {
    val density = LocalDensity.current
    val stretch = remember(density) { with(density) { TitleStretch((stretchedTitleHeight - titleHeight).toPx()) } }
    val insets = WindowInsets.systemBars.asPaddingValues()
    val top = insets.calculateTopPadding()
    val bottom = insets.calculateBottomPadding()
    val color = MaterialTheme.colorScheme.surfaceContainer

    BoxWithConstraints(Modifier.fillMaxSize().background(color)) {
        val side = maxOf(16.dp, (this.maxWidth - maxWidth) / 2)
        LazyVerticalGrid(
            columns = GridCells.Adaptive(84.dp * density.fontScale.coerceIn(1f, 1.4f)),
            modifier = Modifier.fillMaxSize().nestedScroll(stretch).softEdges(top + 16.dp, bottom + 72.dp, color),
            contentPadding = PaddingValues(start = side, top = top, end = side, bottom = bottom + bottomSpace),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            wide("title") { PageTitle(title, caption, stretch) }
            content()
        }
    }
}

/** An item that takes the full width of the page. */
fun LazyGridScope.wide(key: Any, content: @Composable LazyGridItemScope.() -> Unit) =
    item(key = key, span = { GridItemSpan(maxLineSpan) }, content = content)

@Composable
private fun PageTitle(title: String, caption: String, stretch: TitleStretch) {
    // Every step loads another cut of the font.
    val step = (stretch.fraction * 10).roundToInt() / 10f
    val font = remember(step) { titleFont(step) }
    val style = MaterialTheme.typography.displaySmall
    Column(
        modifier = Modifier.fillMaxWidth().height(titleHeight + (stretchedTitleHeight - titleHeight) * stretch.fraction),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            modifier = Modifier.semantics { heading() },
            style = style.copy(fontFamily = font, fontSize = style.fontSize * (1f + stretch.fraction * 0.25f)),
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        Text(
            text = caption,
            modifier = Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

private class TitleStretch(private val range: Float) : NestedScrollConnection {
    private var offset by mutableFloatStateOf(0f)
    val fraction get() = offset / range

    override fun onPreScroll(available: Offset, source: NestedScrollSource) =
        if (available.y < 0) stretchBy(available.y) else Offset.Zero

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) =
        if (available.y > 0 && source == NestedScrollSource.UserInput) stretchBy(available.y) else Offset.Zero

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        val target = if (fraction > 0.5f) range else 0f
        if (offset != target) animate(offset, target) { value, _ -> offset = value.coerceIn(0f, range) }
        return Velocity.Zero
    }

    private fun stretchBy(delta: Float): Offset {
        val before = offset
        offset = (before + delta).coerceIn(0f, range)
        return Offset(0f, offset - before)
    }
}

/** Blurs and fades the content behind the status bar and the floating bar. Phones that can't blur only fade it. */
private fun Modifier.softEdges(top: Dp, bottom: Dp, color: Color): Modifier = this
    .blur {
        val height = size.height
        if (height > top + bottom) {
            blurRadiusSpec = BlurRadiusSpec.verticalGradient(
                listOf(
                    BlurStop(0f, 16.dp),
                    BlurStop(top / height, 0.dp),
                    BlurStop(1f - bottom / height, 0.dp),
                    BlurStop(1f, 16.dp),
                ),
            )
        }
    }
    .drawWithContent {
        drawContent()
        drawRect(Brush.verticalGradient(listOf(color.copy(alpha = 0.8f), Color.Transparent), endY = top.toPx()))
        drawRect(
            Brush.verticalGradient(
                listOf(Color.Transparent, color.copy(alpha = 0.9f)),
                startY = size.height - bottom.toPx(),
            ),
        )
    }
