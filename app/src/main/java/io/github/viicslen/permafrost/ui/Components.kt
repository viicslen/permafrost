package io.github.viicslen.permafrost.ui

import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import io.github.viicslen.permafrost.R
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
                modifier = Modifier.fillMaxSize().alpha(if (frozen) 0.55f else 1f),
                colorFilter = if (frozen) grayscale else null,
            )
        }
    }
}

@Composable
fun Symbol(@DrawableRes icon: Int, modifier: Modifier = Modifier, contentDescription: String? = null) {
    Icon(painterResource(icon), contentDescription, modifier)
}

@Composable
fun ButtonContent(@DrawableRes icon: Int, text: String) {
    Symbol(icon, Modifier.size(ButtonDefaults.IconSize))
    FittedText(text, Modifier.padding(start = ButtonDefaults.IconSpacing))
}

/** Shrinks to stay on one line, for buttons that can't grow with large text. */
@Composable
private fun FittedText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = LocalTextStyle.current.fontSize),
        maxLines = 1,
    )
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.padding(start = 16.dp, top = 20.dp, bottom = 6.dp).semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Rows and choices that belong together, joined into one card. */
@Composable
fun CardGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier.clip(MaterialTheme.shapes.extraLarge),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        content = content,
    )
}

@Composable
fun SwitchRow(
    @DrawableRes icon: Int,
    title: String,
    body: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    SegmentedListItem(
        checked = checked,
        onCheckedChange = {
            haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
            onCheckedChange(it)
        },
        enabled = enabled,
        shapes = middleShapes(),
        colors = quietListColors(),
        verticalAlignment = Alignment.CenterVertically,
        leadingContent = { Symbol(icon) },
        supportingContent = { Text(body) },
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                thumbContent = if (checked) {
                    { Symbol(R.drawable.ic_check, Modifier.size(SwitchDefaults.IconSize)) }
                } else {
                    null
                },
                // The default icon color can match the thumb in high-contrast or custom palettes.
                colors = SwitchDefaults.colors(checkedIconColor = MaterialTheme.colorScheme.primary),
            )
        },
        content = { Text(title) },
    )
}

class Option<T>(val value: T, @param:StringRes val label: Int, @param:DrawableRes val icon: Int? = null)

/** One choice out of a few, with a line about the selected one. */
@Composable
fun <T> ChoiceCard(
    options: List<Option<T>>,
    selected: T,
    caption: String?,
    onSelect: (T) -> Unit,
    title: String? = null,
) {
    val haptics = LocalHapticFeedback.current
    Surface(color = MaterialTheme.colorScheme.surfaceBright, shape = MaterialTheme.shapes.extraSmall) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            if (title != null) Text(title, Modifier.padding(start = 4.dp, bottom = 8.dp), style = MaterialTheme.typography.bodyLarge)
            Row(
                modifier = Modifier.fillMaxWidth().selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            ) {
                options.forEachIndexed { index, option ->
                    ToggleButton(
                        checked = option.value == selected,
                        onCheckedChange = {
                            if (option.value != selected) {
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                onSelect(option.value)
                            }
                        },
                        modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                        shapes = when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    ) {
                        if (option.icon == null) FittedText(stringResource(option.label))
                        else ButtonContent(option.icon, stringResource(option.label))
                    }
                }
            }
            if (caption != null) {
                Text(
                    text = caption,
                    modifier = Modifier.padding(start = 4.dp, top = 10.dp, end = 4.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** For rows inside a [CardGroup], which rounds the outer corners itself. */
@Composable
fun middleShapes() = ListItemDefaults.segmentedShapes(1, 3)

/** Keeps a checked row the same colour as its neighbours, so only its switch or checkbox stands out. */
@Composable
fun quietListColors() = with(MaterialTheme.colorScheme) {
    ListItemDefaults.segmentedColors(
        containerColor = surfaceBright,
        leadingContentColor = primary,
        disabledContainerColor = surfaceBright,
        selectedContainerColor = surfaceBright,
        selectedContentColor = onSurface,
        selectedLeadingContentColor = primary,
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
        modifier = modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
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
