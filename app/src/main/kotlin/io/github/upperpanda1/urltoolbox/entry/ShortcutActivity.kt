package io.github.upperpanda1.urltoolbox.entry

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import io.github.upperpanda1.urltoolbox.MainActivity

/**
 * Behind the shortcuts of the app's icon, without a face of its own. Android always starts a shortcut with "clear the
 * task" (ShortcutParser), so one that named [MainActivity] would throw away what is typed there. This one has a task of
 * its own to clear and passes the wish on.
 */
class ShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        intent.action?.let { startActivity(openIntent(this, it)) }
        finish()
    }
}

/** The app as it is, or a new start when it isn't open, with [action] to do. */
fun openIntent(
    context: Context,
    action: String,
): Intent =
    Intent(context, MainActivity::class.java)
        .setAction(action)
        .setFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
        )
