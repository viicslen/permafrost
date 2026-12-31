package io.github.viicslen.permafrost.ui

import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val iconCache = LruCache<String, ImageBitmap>(300)
private val grayscale = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

@Composable
fun AppIcon(packageName: String, frozen: Boolean, size: Dp = 40.dp) {
    val packageManager = LocalContext.current.packageManager
    val pixels = with(LocalDensity.current) { size.roundToPx() }
    val key = "$packageName@$pixels"
    val icon by produceState(iconCache[key], key) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                // The app can be uninstalled while its row is still on screen.
                runCatching { packageManager.getApplicationIcon(packageName).toBitmap(pixels, pixels).asImageBitmap() }
                    .getOrNull()?.also { iconCache.put(key, it) }
            }
        }
    }
    Box(Modifier.size(size)) {
        icon?.let {
            Image(
                bitmap = it,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().alpha(if (frozen) 0.6f else 1f),
                colorFilter = if (frozen) grayscale else null,
            )
        }
    }
}

@Composable
fun Symbol(@DrawableRes icon: Int, contentDescription: String? = null) {
    Icon(painterResource(icon), contentDescription)
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.padding(start = 16.dp, top = 20.dp, bottom = 8.dp),
        style = MaterialTheme.typography.titleSmallEmphasized,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
fun SwitchRow(
    title: String,
    body: String,
    checked: Boolean,
    index: Int,
    count: Int,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    SegmentedListItem(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        colors = quietListColors(),
        verticalAlignment = Alignment.CenterVertically,
        supportingContent = { Text(body) },
        trailingContent = { Switch(checked = checked, onCheckedChange = null, enabled = enabled) },
        content = { Text(title) },
    )
}

/** Keeps a checked row the same colour as its neighbours, so only its switch or checkbox stands out. */
@Composable
fun quietListColors() = with(MaterialTheme.colorScheme) {
    ListItemDefaults.segmentedColors(
        containerColor = surfaceContainerHigh,
        selectedContainerColor = surfaceContainerHigh,
        selectedContentColor = onSurface,
        selectedLeadingContentColor = onSurfaceVariant,
        selectedTrailingContentColor = onSurfaceVariant,
        selectedSupportingContentColor = onSurfaceVariant,
    )
}

@Composable
fun EmptyState(
    @DrawableRes icon: Int,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: @Composable () -> Unit = {},
) {
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ShapedIcon(icon, 112.dp)
        Text(title, style = MaterialTheme.typography.headlineSmallEmphasized, textAlign = TextAlign.Center)
        Text(
            text = body,
            modifier = Modifier.widthIn(max = 360.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        action()
    }
}

@Composable
fun ShapedIcon(@DrawableRes icon: Int, size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(MaterialShapes.Cookie9Sided.toShape())
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(size * 0.45f),
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}
