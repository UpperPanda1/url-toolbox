package io.github.upperpanda1.urltoolbox.core.screenshots

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.ViewRootForTest
import androidx.core.graphics.createBitmap
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckPreset
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResult.AccessibilityCheckResultType
import com.google.android.apps.common.testing.accessibility.framework.Parameters
import com.google.android.apps.common.testing.accessibility.framework.ViewChecker
import com.google.android.apps.common.testing.accessibility.framework.checks.DuplicateSpeakableTextCheck
import com.google.android.apps.common.testing.accessibility.framework.checks.TextContrastCheck
import com.google.android.apps.common.testing.accessibility.framework.utils.contrast.BitmapImage
import com.google.common.collect.ImmutableSet
import org.robolectric.shadows.ShadowBuild
import java.util.Locale

/**
 * What a program can say about a screen for people who listen to it, or who need big targets and strong colours
 * (ui-build-plan.md §13.3): Google's Accessibility Test Framework, and three rules of our own where it guesses or
 * can't see.
 */
object AccessibilityLook {
    /** The framework needs Android 14, and a way to see all windows came with 10. */
    private const val OLDEST = Build.VERSION_CODES.UPSIDE_DOWN_CAKE

    private val checks =
        AccessibilityCheckPreset
            .getAccessibilityHierarchyChecksForPreset(AccessibilityCheckPreset.LATEST)
            // It guesses the colours from the pixels: its findings, on 26 texts, were all wrong. See ContrastRule.
            .filterNot { it is TextContrastCheck }
            // It takes a tab and a field of the same name for the same thing. See SameNameRule.
            .filterNot { it is DuplicateSpeakableTextCheck }

    private val bad = setOf(AccessibilityCheckResultType.ERROR, AccessibilityCheckResultType.WARNING)

    /**
     * Every window that shows now, dialogs and sheets included. Empty when all is well. Call it on the main thread.
     *
     * @param oneScreen false for a picture with the same part several times, one below the other: names repeat there.
     */
    fun atAllWindows(oneScreen: Boolean = true): List<String> =
        if (Build.VERSION.SDK_INT < OLDEST) {
            emptyList()
        } else {
            val windows = WindowInspector.getGlobalWindowViews()
            // Without this a change in Roborazzi could make every picture pass unseen.
            val nothing =
                "Nothing to look at: no window shows a screen".takeIf {
                    windows.all {
                        it
                            .composeRoots()
                            .isEmpty()
                    }
                }
            listOfNotNull(nothing) + windows.flatMap { at(it, oneScreen) }
        }

    @RequiresApi(OLDEST)
    private fun at(
        window: View,
        oneScreen: Boolean,
    ): List<String> {
        if (window.width == 0 || window.height == 0) return emptyList()
        val picture = createBitmap(window.width, window.height)
        window.draw(Canvas(picture))
        val owners = window.composeRoots().map { it.semanticsOwner }
        val controls = owners.flatMap { Control.allIn(it.rootSemanticsNode) }
        return frameworkFindings(window, picture) +
            owners.flatMap { ContrastRule.findings(it.unmergedRootSemanticsNode, picture) } +
            TouchRule.findings(controls, window.size(), window.resources.displayMetrics.density) +
            if (oneScreen) SameNameRule.findings(controls) else emptyList()
    }

    @RequiresApi(OLDEST)
    private fun frameworkFindings(
        window: View,
        picture: Bitmap,
    ): List<String> =
        outsideRobolectric {
            val place = IntArray(2).also(window::getLocationOnScreen)
            val parameters = Parameters()
            // It looks the pixels up by their place on the screen, which is only the picture's for a full window.
            if (place.all { it == 0 }) parameters.putScreenCapture(BitmapImage(picture))
            ViewChecker()
                .runChecksOnView(ImmutableSet.copyOf(checks), window, parameters)
                .filter { it.type in bad }
                .map { "${it.accessibilityHierarchyCheck.simpleName}: ${it.getMessage(Locale.ENGLISH)} ${it.element}" }
        }

    /** The framework does nothing on a phone that says it is Robolectric; Roborazzi's own checker does the same. */
    private fun <T> outsideRobolectric(block: () -> T): T {
        val name = Build.FINGERPRINT
        ShadowBuild.setFingerprint("made-up phone")
        return try {
            block()
        } finally {
            ShadowBuild.setFingerprint(name)
        }
    }

    private fun View.size() = Size(width.toFloat(), height.toFloat())

    private fun View.composeRoots(): List<ViewRootForTest> =
        listOfNotNull(this as? ViewRootForTest) +
            (this as? ViewGroup)
                ?.let { group ->
                    (0 until group.childCount).flatMap { group.getChildAt(it).composeRoots() }
                }.orEmpty()
}
