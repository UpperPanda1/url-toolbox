package io.github.upperpanda1.urltoolbox

import android.content.Intent
import android.database.SQLException
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withResumed
import dagger.hilt.android.AndroidEntryPoint
import io.github.upperpanda1.urltoolbox.core.data.LibraryRepository
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlToolboxTheme
import io.github.upperpanda1.urltoolbox.core.ui.ToCheck
import io.github.upperpanda1.urltoolbox.entry.BrowserLauncher
import io.github.upperpanda1.urltoolbox.entry.EntryRequest
import io.github.upperpanda1.urltoolbox.entry.EntryRouter
import io.github.upperpanda1.urltoolbox.entry.LoadEngine
import io.github.upperpanda1.urltoolbox.entry.copiedText
import io.github.upperpanda1.urltoolbox.entry.toIncoming
import io.github.upperpanda1.urltoolbox.feature.check.PendingCheckInput
import io.github.upperpanda1.urltoolbox.feature.generator.PendingCodeInput
import io.github.upperpanda1.urltoolbox.feature.scanner.PendingPicture
import io.github.upperpanda1.urltoolbox.feature.shortener.PendingShortenInput
import io.github.upperpanda1.urltoolbox.navigation.TopLevelDestination
import io.github.upperpanda1.urltoolbox.ui.Arrival
import io.github.upperpanda1.urltoolbox.ui.UrlToolboxShell
import kotlinx.coroutines.delay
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

    @Inject
    lateinit var pendingPicture: PendingPicture

    @Inject
    lateinit var loadEngine: LoadEngine

    /**
     * What opened the app from outside last. Its count is saved like the shell's count of the ones it has shown, so
     * the two stay in step: a rotation shows nothing again, and the next shared link still opens.
     */
    private var arrival by mutableStateOf(Arrival())

    /** "Check" of the icon's shortcuts was tapped, and the window hasn't got the focus yet that reading takes. */
    private var wantsCopied = false

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            handle(intent)
            forgetOldScans()
        } else {
            val at = TopLevelDestination.entries[savedInstanceState.getInt(ARRIVED_AT)]
            arrival = Arrival(savedInstanceState.getInt(ARRIVALS), at)
            wantsCopied = savedInstanceState.getBoolean(WANTS_COPIED)
        }
        // The first screen comes first: it needs the processor, too.
        lifecycleScope.launch {
            withResumed {}
            loadEngine()
        }
        val browser = BrowserLauncher(this)
        setContent {
            // Null for the moment it takes to read the setting: showing the wrong colours first would flash.
            val dynamicColor by settings.dynamicColor.collectAsStateWithLifecycle(initialValue = null)
            dynamicColor?.let { dynamic ->
                UrlToolboxTheme(dynamicColor = dynamic) {
                    UrlToolboxShell(
                        arrival = arrival,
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
        outState.putInt(ARRIVALS, arrival.count)
        outState.putInt(ARRIVED_AT, arrival.at.ordinal)
        outState.putBoolean(WANTS_COPIED, wantsCopied)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && wantsCopied) {
            wantsCopied = false
            checkCopied()
        }
    }

    /**
     * While windows change, Android can refuse the clipboard to an app that already believes it has the focus (seen on
     * Android 16), and a refusal looks like nothing copied. So it looks again, for a second at most: what is copied
     * later was not meant.
     */
    private fun checkCopied() {
        // Also when nothing was copied: the answer for the link of before would look like the answer for this one.
        val text = copiedText()
        pendingCheck.offer(ToCheck(text))
        if (text.isNotEmpty()) return
        lifecycleScope.launch {
            repeat(LOOKS_AGAIN) {
                delay(LOOK_AGAIN_MS)
                val later = copiedText()
                if (later.isNotEmpty()) {
                    pendingCheck.offer(ToCheck(later))
                    return@launch
                }
            }
        }
    }

    private fun handle(intent: Intent) {
        when (val request = EntryRouter.route(intent.toIncoming())) {
            is EntryRequest.Check -> {
                pendingCheck.offer(ToCheck(request.text))
                arriveAt(TopLevelDestination.CHECK)
            }
            is EntryRequest.ReadPicture -> {
                pendingPicture.offer(request.address.toUri())
                arriveAt(TopLevelDestination.SCAN)
            }
            EntryRequest.Scan -> arriveAt(TopLevelDestination.SCAN)
            EntryRequest.CheckCopied -> {
                wantsCopied = true
                arriveAt(TopLevelDestination.CHECK)
                if (hasWindowFocus()) onWindowFocusChanged(true)
            }
            EntryRequest.NewCode -> arriveAt(TopLevelDestination.MAKE)
            // Clean belongs to CleanTextActivity.
            is EntryRequest.Clean, EntryRequest.None -> Unit
        }
    }

    private fun arriveAt(tab: TopLevelDestination) {
        arrival = Arrival(arrival.count + 1, tab)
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
        const val ARRIVALS = "arrivals"
        const val ARRIVED_AT = "arrivedAt"
        const val WANTS_COPIED = "wantsCopied"
        const val LOOKS_AGAIN = 5
        const val LOOK_AGAIN_MS = 200L
    }
}
