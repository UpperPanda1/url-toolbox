package io.github.upperpanda1.urltoolbox.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import io.github.upperpanda1.urltoolbox.R
import io.github.upperpanda1.urltoolbox.core.ui.ToCheck
import io.github.upperpanda1.urltoolbox.navigation.MakeHalf

/** Plain screens with the same test tags as the real ones, so shell tests need neither Hilt nor a camera. */
fun standInScreens(
    withButtons: Boolean = true,
    library: ((ShellLinks) -> Unit)? = null,
    make: @Composable (MakeHalf, ShellLinks) -> Unit = { _, links -> Plain(R.string.destination_make, "Make", links) },
    check: @Composable (ShellLinks) -> Unit = { Plain(R.string.destination_check, "Check", it) },
) = ShellScreens(
    scan = {
        Plain(
            R.string.destination_scan,
            "Scan",
            it,
            "trace this".takeIf {
                withButtons
            },
        ) { it.result.check(ToCheck("https://bit.ly/x", trace = true)) }
    },
    check = check,
    make = make,
    library = { links ->
        val action = if (library == null) "scan a code" else "library action"
        Plain(R.string.destination_library, "Library", links, action.takeIf { withButtons }) {
            library?.invoke(links) ?: links.scan()
        }
    },
    settings = {
        Column {
            TextButton(onClick = it.openLicences) { Text("Licences") }
            TextButton(onClick = it.openKeys) { Text("Keys") }
            PlaceholderScreen(R.string.destination_settings, testTag = "screen_Settings", onBack = it.back)
        }
    },
    licences = { PlaceholderScreen(R.string.destination_settings, testTag = "screen_Licences", onBack = it.back) },
    keys = { PlaceholderScreen(R.string.destination_settings, testTag = "screen_Keys", onBack = it.back) },
)

@Composable
private fun Plain(
    title: Int,
    tag: String,
    links: ShellLinks,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    Column {
        action?.let { TextButton(onClick = onAction) { Text(it) } }
        PlaceholderScreen(title, testTag = "screen_$tag", onOpenSettings = links.openSettings)
    }
}
