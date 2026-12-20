package io.github.upperpanda1.urltoolbox

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import dagger.hilt.android.AndroidEntryPoint
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.entry.BrowserLauncher
import io.github.upperpanda1.urltoolbox.entry.EntryRequest
import io.github.upperpanda1.urltoolbox.entry.EntryRouter
import io.github.upperpanda1.urltoolbox.entry.toIncoming
import io.github.upperpanda1.urltoolbox.feature.check.PendingCheckInput
import io.github.upperpanda1.urltoolbox.ui.UrlToolboxShell
import javax.inject.Inject

/** The app's only activity (ADR-0001). Draws edge to edge, as Android 16+ requires. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var pendingCheck: PendingCheckInput

    /**
     * Counts the shared or opened links this activity routed to Check. Deliberately not saved: after a
     * rotation the shell has already handled them, and opening the app from the launcher routes none.
     */
    private var checkRequests by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handle(intent)
        val browser = BrowserLauncher(this)
        setContent {
            UrlToolboxTheme { UrlToolboxShell(checkRequests = checkRequests, onOpenLink = browser::open) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent) {
        val request = EntryRouter.route(intent.toIncoming())
        if (request is EntryRequest.Check) {
            pendingCheck.offer(request.text)
            checkRequests++
        }
    }
}
