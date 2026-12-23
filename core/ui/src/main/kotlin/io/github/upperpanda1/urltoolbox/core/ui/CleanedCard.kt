package io.github.upperpanda1.urltoolbox.core.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlTextStyle
import io.github.upperpanda1.urltoolbox.core.model.RemovedParam

/** The parts cleaning took out, each with Put back. The card crosses out the same parts. */
@Composable
fun CleanedCard(
    removed: List<RemovedParam>,
    onPutBack: (String) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    FoldCard(
        title = pluralStringResource(R.plurals.cleaned_title, removed.size, removed.size),
        expanded = expanded,
        onToggle = { expanded = !expanded },
    ) {
        removed.forEach { param ->
            val description = stringResource(R.string.cleaned_put_back_description, param.name)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (param.value.isEmpty()) param.name else "${param.name} = ${param.value}",
                    style = UrlTextStyle,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                TextButton(
                    onClick = { onPutBack(param.name) },
                    modifier = Modifier.semantics { contentDescription = description },
                ) { Text(stringResource(R.string.cleaned_put_back)) }
            }
        }
        Text(
            stringResource(R.string.cleaned_footnote),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
