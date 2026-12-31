package io.github.viicslen.permafrost.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import io.github.viicslen.permafrost.R
import io.github.viicslen.permafrost.engine.AccessProblem
import io.github.viicslen.permafrost.engine.EngineClient

private const val SHIZUKU_WEBSITE = "https://shizuku.rikka.app"

private data class ProblemText(@param:StringRes val title: Int, @param:StringRes val body: Int)

private fun AccessProblem.text() = when (this) {
    AccessProblem.ROOT_DENIED -> ProblemText(R.string.problem_root_denied, R.string.problem_root_denied_body)
    AccessProblem.SHIZUKU_MISSING -> ProblemText(R.string.problem_shizuku_missing, R.string.problem_shizuku_missing_body)
    AccessProblem.SHIZUKU_STOPPED -> ProblemText(R.string.problem_shizuku_stopped, R.string.problem_shizuku_stopped_body)
    AccessProblem.SHIZUKU_DENIED -> ProblemText(R.string.problem_shizuku_denied, R.string.problem_shizuku_denied_body)
    AccessProblem.SERVICE_OFF -> ProblemText(R.string.problem_service_off, R.string.problem_service_off_body)
    AccessProblem.NOT_SET_UP,
    AccessProblem.DISCONNECTED,
    -> ProblemText(R.string.problem_disconnected, R.string.problem_disconnected_body)
}

private class Action(@param:StringRes val label: Int, val onClick: () -> Unit)

private fun AccessProblem.actions(context: Context, onRetry: () -> Unit): List<Action> {
    val retry = Action(R.string.try_again, onRetry)
    fun open(@StringRes label: Int, intent: Intent) = Action(label) {
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            // The phone may have no browser.
            Log.w("PermafrostStatus", "Nothing can open $intent", e)
        }
    }
    return when (this) {
        AccessProblem.SHIZUKU_MISSING ->
            listOf(open(R.string.get_shizuku, Intent(Intent.ACTION_VIEW, SHIZUKU_WEBSITE.toUri())), retry)
        AccessProblem.SHIZUKU_STOPPED,
        AccessProblem.SHIZUKU_DENIED,
        -> {
            val packageManager = context.packageManager
            val shizuku = EngineClient.shizukuPackages(packageManager)
                .firstNotNullOfOrNull(packageManager::getLaunchIntentForPackage)
            listOfNotNull(shizuku?.let { open(R.string.open_shizuku, it) }, retry)
        }
        AccessProblem.SERVICE_OFF -> listOf(
            open(R.string.open_settings, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)),
            open(
                R.string.app_info,
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
            ),
        )
        AccessProblem.NOT_SET_UP,
        AccessProblem.ROOT_DENIED,
        AccessProblem.DISCONNECTED,
        -> listOf(retry)
    }
}

@Composable
fun ProblemCard(problem: AccessProblem, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val text = problem.text()
    val colors = MaterialTheme.colorScheme
    val actions = problem.actions(LocalContext.current, onRetry)
    val primary = actions.first()
    val secondary = actions.getOrNull(1)
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(colors.errorContainer, colors.onErrorContainer),
    ) {
        Row(Modifier.padding(20.dp), Arrangement.spacedBy(16.dp), Alignment.Top) {
            Symbol(R.drawable.ic_warning)
            Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                Text(stringResource(text.title), style = MaterialTheme.typography.titleMediumEmphasized)
                Text(stringResource(text.body), style = MaterialTheme.typography.bodyMedium)
                Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = primary.onClick,
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.buttonColors(colors.error, colors.onError),
                    ) { Text(stringResource(primary.label)) }
                    if (secondary != null) {
                        TextButton(
                            onClick = secondary.onClick,
                            shapes = ButtonDefaults.shapes(),
                            colors = ButtonDefaults.textButtonColors(contentColor = colors.onErrorContainer),
                        ) { Text(stringResource(secondary.label)) }
                    }
                }
            }
        }
    }
}
