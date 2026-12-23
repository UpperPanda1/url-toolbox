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
     * Counts the shared or opened links this activity routed to Check. Saved like the shell's count of the ones
     * it has shown, so the two stay in step: a rotation shows nothing again, and the next shared link still opens.
     */
    private var checkRequests by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        checkRequests = savedInstanceState?.getInt(CHECK_REQUESTS) ?: 0
        if (savedInstanceState == null) handle(intent)
        val browser = BrowserLauncher(this)
        setContent {
            UrlToolboxTheme { UrlToolboxShell(checkRequests = checkRequests, onOpenLink = browser::open) }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(CHECK_REQUESTS, checkRequests)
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

    private companion object {
        const val CHECK_REQUESTS = "checkRequests"
    }
}
