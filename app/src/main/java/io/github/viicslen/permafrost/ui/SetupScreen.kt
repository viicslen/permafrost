package io.github.viicslen.permafrost.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.viicslen.permafrost.R
import io.github.viicslen.permafrost.data.Access

@Composable
fun SetupScreen(onChoose: (Access) -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).safeDrawingPadding().padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ShapedIcon(R.drawable.ic_ac_unit, 144.dp)
        Text(
            text = stringResource(R.string.setup_title),
            modifier = Modifier.padding(start = 16.dp, top = 32.dp, end = 16.dp, bottom = 12.dp).semantics { heading() },
            style = MaterialTheme.typography.displaySmall.copy(fontFamily = remember { titleFont(1f) }),
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.setup_body),
            modifier = Modifier.widthIn(max = 420.dp).padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        CardGroup(Modifier.widthIn(max = 560.dp)) {
            AccessOption(R.drawable.ic_terminal, R.string.access_root, R.string.access_root_body) { onChoose(Access.ROOT) }
            AccessOption(R.drawable.ic_shield_person, R.string.access_shizuku, R.string.access_shizuku_body) {
                onChoose(Access.SHIZUKU)
            }
            AccessOption(R.drawable.ic_touch_app, R.string.access_basic, R.string.access_basic_body) { onChoose(Access.BASIC) }
        }
    }
}

@Composable
private fun AccessOption(@DrawableRes icon: Int, @StringRes title: Int, @StringRes body: Int, onClick: () -> Unit) {
    SegmentedListItem(
        onClick = onClick,
        shapes = middleShapes(),
        colors = quietListColors(),
        verticalAlignment = Alignment.CenterVertically,
        leadingContent = { Symbol(icon) },
        supportingContent = { Text(stringResource(body)) },
        content = { Text(stringResource(title), style = MaterialTheme.typography.titleMediumEmphasized) },
    )
}
