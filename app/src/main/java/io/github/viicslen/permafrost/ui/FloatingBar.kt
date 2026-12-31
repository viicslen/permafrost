package io.github.viicslen.permafrost.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

class BarAction(@param:DrawableRes val icon: Int, @param:StringRes val label: Int, val onClick: () -> Unit)

/** The tabs, with the main action of the current tab next to them. */
@Composable
fun FloatingBar(action: BarAction?, modifier: Modifier = Modifier, tabs: @Composable RowScope.() -> Unit) {
    // Keeps showing the last action while it animates away.
    var shown by remember { mutableStateOf(action) }
    if (action != null) shown = action
    val motion = MaterialTheme.motionScheme
    Row(modifier.safeDrawingPadding().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, shadowElevation = 3.dp) {
            Row(
                modifier = Modifier.height(60.dp).padding(horizontal = 6.dp).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = tabs,
            )
        }
        AnimatedVisibility(
            visible = action != null,
            enter = expandHorizontally(motion.defaultSpatialSpec(), clip = false) +
                scaleIn(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()),
            exit = shrinkHorizontally(motion.fastSpatialSpec(), clip = false) +
                scaleOut(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
        ) {
            shown?.let {
                FloatingActionButton(
                    onClick = it.onClick,
                    modifier = Modifier.padding(start = 8.dp).size(60.dp),
                    shape = MaterialTheme.shapes.largeIncreased,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    elevation = FloatingActionButtonDefaults.elevation(3.dp, 3.dp),
                ) { Symbol(it.icon, contentDescription = stringResource(it.label)) }
            }
        }
    }
}

@Composable
fun BarTab(@DrawableRes icon: Int, @StringRes label: Int, selected: Boolean, onClick: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val motion = MaterialTheme.motionScheme
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(
        if (selected) colors.surfaceContainer else Color.Transparent, motion.defaultEffectsSpec(), "tab",
    )
    Surface(
        selected = selected,
        onClick = {
            if (!selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onClick()
        },
        modifier = Modifier.semantics { role = Role.Tab },
        shape = CircleShape,
        color = container,
        contentColor = if (selected) colors.primary else colors.onPrimary,
    ) {
        val text = stringResource(label)
        Row(Modifier.height(48.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Symbol(icon, contentDescription = if (selected) null else text)
            AnimatedVisibility(
                visible = selected,
                enter = expandHorizontally(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()),
                exit = shrinkHorizontally(motion.defaultSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
            ) {
                Text(
                    text = text,
                    modifier = Modifier.padding(start = 8.dp, end = 4.dp),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}
