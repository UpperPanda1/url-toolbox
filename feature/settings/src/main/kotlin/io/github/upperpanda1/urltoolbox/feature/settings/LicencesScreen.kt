package io.github.upperpanda1.urltoolbox.feature.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.ui.FoldCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What the app is made of and on which terms, readable offline (ui-build-plan.md §5.6). */
@Composable
fun LicencesScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) = SettingsPage(stringResource(R.string.settings_licences), "screen_Licences", onBack, modifier) {
    Licence.entries.forEach { licence ->
        var expanded by rememberSaveable(licence) { mutableStateOf(false) }
        FoldCard(
            title = licence.title,
            expanded = expanded,
            onToggle = { expanded = !expanded },
            summary = AnnotatedString(stringResource(licence.covers)),
        ) { LicenceText(licence) }
    }
}

@Composable
private fun LicenceText(licence: Licence) {
    val context = LocalContext.current
    val text by produceState("", licence) {
        value = withContext(Dispatchers.IO) { licence.open(context).bufferedReader().use { it.readText() } }
    }
    Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(end = Spacing.s))
}
