package io.github.viicslen.permafrost.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.viicslen.permafrost.R
import io.github.viicslen.permafrost.data.Access

@Composable
fun SetupScreen(onChoose: (Access) -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ShapedIcon(R.drawable.ic_ac_unit, 144.dp)
        Spacer(Modifier.height(32.dp))
        Text(
            text = stringResource(R.string.setup_title),
            style = MaterialTheme.typography.displaySmallEmphasized,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.setup_body),
            modifier = Modifier.widthIn(max = 420.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(32.dp))
        Column(Modifier.widthIn(max = 560.dp), Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            AccessOption(
                icon = R.drawable.ic_terminal,
                title = stringResource(R.string.access_root),
                body = stringResource(R.string.access_root_body),
                index = 0,
            ) { onChoose(Access.ROOT) }
            AccessOption(
                icon = R.drawable.ic_shield_person,
                title = stringResource(R.string.access_shizuku),
                body = stringResource(R.string.access_shizuku_body),
                index = 1,
            ) { onChoose(Access.SHIZUKU) }
            AccessOption(
                icon = R.drawable.ic_apps,
                title = stringResource(R.string.access_basic),
                body = stringResource(R.string.access_basic_body),
                index = 2,
            ) { onChoose(Access.BASIC) }
        }
    }
}

@Composable
private fun AccessOption(@DrawableRes icon: Int, title: String, body: String, index: Int, onClick: () -> Unit) {
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index, 3),
        colors = quietListColors(),
        leadingContent = { Symbol(icon) },
        supportingContent = { Text(body) },
        content = { Text(title, style = MaterialTheme.typography.titleMediumEmphasized) },
    )
}
