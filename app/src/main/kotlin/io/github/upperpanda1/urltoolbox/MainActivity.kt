package io.github.upperpanda1.urltoolbox

import android.content.Intent
import android.database.SQLException
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import io.github.upperpanda1.urltoolbox.core.data.LibraryRepository
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.ui.ToCheck
import io.github.upperpanda1.urltoolbox.entry.BrowserLauncher
import io.github.upperpanda1.urltoolbox.entry.EntryRequest
import io.github.upperpanda1.urltoolbox.entry.EntryRouter
import io.github.upperpanda1.urltoolbox.entry.toIncoming
import io.github.upperpanda1.urltoolbox.feature.check.PendingCheckInput
import io.github.upperpanda1.urltoolbox.feature.generator.PendingCodeInput
import io.github.upperpanda1.urltoolbox.feature.shortener.PendingShortenInput
import io.github.upperpanda1.urltoolbox.ui.UrlToolboxShell
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The app's only activity (ADR-0001). Draws edge to edge, as Android 16+ requires. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var pendingCheck: PendingCheckInput

    @Inject
    lateinit var pendingShorten: PendingShortenInput

    @Inject
    lateinit var pendingCode: PendingCodeInput

    @Inject
    lateinit var settings: SettingsRepository

    @Inject
    lateinit var library: LibraryRepository

    /**
     * Counts the shared or opened links this activity routed to Check. Saved like the shell's count of the ones
     * it has shown, so the two stay in step: a rotation shows nothing again, and the next shared link still opens.
     */
    private var checkRequests by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        checkRequests = savedInstanceState?.getInt(CHECK_REQUESTS) ?: 0
        if (savedInstanceState == null) {
            handle(intent)
            forgetOldScans()
        }
        val browser = BrowserLauncher(this)
        setContent {
            // Null for the moment it takes to read the setting: showing the wrong colours first would flash.
            val dynamicColor by settings.dynamicColor.collectAsStateWithLifecycle(initialValue = null)
            dynamicColor?.let { dynamic ->
                UrlToolboxTheme(dynamicColor = dynamic) {
                    UrlToolboxShell(
                        checkRequests = checkRequests,
                        onOpenLink = browser::open,
                        onCheckText = pendingCheck::offer,
                        onShortenLink = pendingShorten::offer,
                        onMakeCode = pendingCode::offer,
                    )
                }
            }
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
            pendingCheck.offer(ToCheck(request.text))
            checkRequests++
        }
    }

    /** "Keep scans for 30 days" is applied when the app opens, so nothing has to run in the background. */
    private fun forgetOldScans() {
        lifecycleScope.launch {
            try {
                library.applyRetention(settings.historyRetention.first())
            } catch (_: SQLException) {
                // A full phone, say. It is tried again the next time; the app must open all the same.
            }
        }
    }

    private companion object {
        const val CHECK_REQUESTS = "checkRequests"
    }
}
