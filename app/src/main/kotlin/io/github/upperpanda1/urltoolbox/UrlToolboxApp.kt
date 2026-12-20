package io.github.upperpanda1.urltoolbox

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/** Application class: the root of the Hilt dependency graph (ADR-0005). Does no other work at
 *  start-up, to keep cold start fast (architecture.md §9). */
@HiltAndroidApp
class UrlToolboxApp : Application()
