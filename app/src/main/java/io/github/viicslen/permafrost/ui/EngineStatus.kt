package io.github.viicslen.permafrost.ui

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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.viicslen.permafrost.R
import io.github.viicslen.permafrost.engine.AccessProblem

private data class ProblemText(@param:StringRes val title: Int, @param:StringRes val body: Int)

private fun AccessProblem.text() = when (this) {
    AccessProblem.ROOT_DENIED -> ProblemText(R.string.problem_root_denied, R.string.problem_root_denied_body)
    AccessProblem.SHIZUKU_MISSING -> ProblemText(R.string.problem_shizuku_missing, R.string.problem_shizuku_missing_body)
    AccessProblem.SHIZUKU_STOPPED -> ProblemText(R.string.problem_shizuku_stopped, R.string.problem_shizuku_stopped_body)
    AccessProblem.SHIZUKU_DENIED -> ProblemText(R.string.problem_shizuku_denied, R.string.problem_shizuku_denied_body)
    AccessProblem.NOT_SET_UP,
    AccessProblem.DISCONNECTED,
    -> ProblemText(R.string.problem_disconnected, R.string.problem_disconnected_body)
}

@Composable
fun ProblemCard(problem: AccessProblem, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val text = problem.text()
    val colors = MaterialTheme.colorScheme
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
                Button(
                    onClick = onRetry,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.padding(top = 8.dp),
                    colors = ButtonDefaults.buttonColors(colors.error, colors.onError),
                ) { Text(stringResource(R.string.try_again)) }
            }
        }
    }
}
