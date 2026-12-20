package io.github.upperpanda1.urltoolbox.entry

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import dagger.Lazy
import dagger.hilt.android.AndroidEntryPoint
import io.github.upperpanda1.urltoolbox.MainActivity
import io.github.upperpanda1.urltoolbox.R
import io.github.upperpanda1.urltoolbox.core.url.UrlInspector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * The Clean link text action (ui-build-plan.md §4.10): replaces the selected link with its cleaned
 * form and shows only a short toast. A read-only selection, or one with nothing to clean, opens Check
 * with the text instead.
 */
@AndroidEntryPoint
class CleanTextActivity : ComponentActivity() {
    @Inject
    lateinit var inspector: Lazy<UrlInspector>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        when (val request = EntryRouter.route(intent.toIncoming())) {
            is EntryRequest.Clean -> lifecycleScope.launch { clean(request.text) }
            is EntryRequest.Check -> openCheck(request.text)
            EntryRequest.None -> finish()
        }
    }

    private suspend fun clean(text: String) {
        val inspection = withContext(Dispatchers.Default) { inspector.get().inspectOffline(text) }
        val link = inspection.url
        val cleaned = inspection.cleanedUrl
        val replaced = if (link != null && cleaned != null) cleanSelection(text, link, cleaned) else null
        if (replaced == null) {
            openCheck(text)
            return
        }
        setResult(RESULT_OK, Intent().putExtra(Intent.EXTRA_PROCESS_TEXT, replaced))
        Toast.makeText(this, R.string.link_cleaned, Toast.LENGTH_SHORT).show()
        finish()
    }

    /** Hands the text to Check the same way a share would, so there is one way in. */
    private fun openCheck(text: String) {
        startActivity(
            Intent(this, MainActivity::class.java)
                .setAction(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, text),
        )
        finish()
    }
}
