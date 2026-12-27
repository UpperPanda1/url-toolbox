package io.github.upperpanda1.urltoolbox.core.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.string.shouldContain
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A check that finds nothing proves nothing until it has found what it is for. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w400dp-h400dp-xhdpi")
class AccessibilityLookTest {
    @get:Rule
    val compose = createComposeRule()

    private fun findings(content: @Composable () -> Unit): List<String> {
        compose.setContent { Box(Modifier.fillMaxSize().background(Color.White)) { content() } }
        compose.waitForIdle()
        return compose.runOnIdle { AccessibilityLook.atAllWindows() }
    }

    @Composable
    private fun Button(
        name: String?,
        size: Dp = 48.dp,
    ) = Box(
        Modifier.size(size).clickable {}.semantics { name?.let { contentDescription = it } },
    )

    @Test
    fun aGoodScreen_hasNoFindings() {
        findings {
            Column {
                BasicText("Library", style = TextStyle(Color.Black))
                Button("Settings")
                Button("Back")
            }
        }.shouldBeEmpty()
    }

    @Test
    fun aWindowWithoutAScreen_isNotAllWell() {
        compose.runOnIdle { AccessibilityLook.atAllWindows() }.single() shouldContain "Nothing to look at"
    }

    @Test
    fun aButtonWithoutAName_isFound() {
        findings { Button(null) }.single() shouldContain "SpeakableTextPresentCheck"
    }

    @Test
    fun twoButtonsInEachOthersWay_areFound() {
        findings {
            Column {
                Button("Left", 40.dp)
                Button("Right", 40.dp)
            }
        }.single() shouldContain "\"Left\" and \"Right\" lie on each other"
    }

    /** As the app's own keys stand: 40 dp high and 8 dp apart, so each has its 48 dp. */
    @Test
    fun smallButtonsFarEnoughApart_pass() {
        findings {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button("Left", 40.dp)
                Button("Right", 40.dp)
            }
        }.shouldBeEmpty()
    }

    @Test
    fun aButtonInARowThatOpens_isNotInItsWay() {
        findings {
            Box(
                Modifier.size(200.dp, 60.dp).clickable {}.semantics { contentDescription = "Open" },
            ) { Button("Delete") }
        }.shouldBeEmpty()
    }

    /** As behind an open sheet, where a tap on what is left of the screen closes it. */
    @Test
    fun aButtonOnSomethingThatFillsTheScreen_isNotInItsWay() {
        findings {
            Box(Modifier.fillMaxSize().clickable {}.semantics { contentDescription = "Close sheet" })
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .clickable {}
                    .semantics { contentDescription = "Copy" },
            )
        }.shouldBeEmpty()
    }

    @Test
    fun aButtonOnABiggerOne_isInItsWay() {
        findings {
            Box(Modifier.size(200.dp).clickable {}.semantics { contentDescription = "Open" })
            Box(Modifier.padding(50.dp)) { Button("Delete") }
        }.single() shouldContain "\"Open\" and \"Delete\" lie on each other"
    }

    /** Compose gives what is cut off its 48 dp around the part that still shows. A finger scrolls first. */
    @Test
    fun aButtonScrolledHalfOutOfSight_isInNobodysWay() {
        findings {
            Column(Modifier.padding(top = 100.dp)) {
                Button("Back", 100.dp)
                Box(Modifier.height(50.dp).verticalScroll(rememberScrollState(initial = 80))) {
                    Column {
                        Button("Half")
                        Spacer(Modifier.size(200.dp))
                    }
                }
            }
        }.shouldBeEmpty()
    }

    @Test
    fun textScrolledHalfOutOfSight_isNotMeasured() {
        findings {
            Box(Modifier.height(2.dp).verticalScroll(rememberScrollState())) { Words("Cut off", Color.Black) }
        }.shouldBeEmpty()
    }

    @Test
    fun twoButtonsThatSoundTheSame_areFound() {
        val found =
            findings {
                Column {
                    Button("Copy")
                    Button("Copy")
                }
            }
        found.shouldHaveSize(1).single() shouldContain "\"Copy\""
    }

    @Test
    fun aTabAndAButtonOfOneName_canBeToldApart() {
        findings {
            Column {
                Button("Tags")
                Box(
                    Modifier.size(48.dp).clickable(role = Role.Tab) {}.semantics { contentDescription = "Tags" },
                )
            }
        }.shouldBeEmpty()
    }

    @Test
    fun textHardToRead_isFound_withItsNumber() {
        // #949494 on white is 3.03 : 1.
        findings { Words("Hard to read", Color(0xFF949494)) }.single().run {
            this shouldContain "\"Hard to read\""
            this shouldContain "3.0"
        }
    }

    @Test
    fun textJustDarkEnough_passes() {
        // #767676 on white is 4.54 : 1.
        findings { Words("Easy to read", Color(0xFF767676)) }.shouldBeEmpty()
    }

    @Test
    fun bigText_needsLess() {
        findings { Words("Big", Color(0xFF949494), TextStyle(fontSize = 24.sp)) }.shouldBeEmpty()
    }

    @Test
    fun boldText_needsLessFromAnEarlierSizeOn() {
        findings {
            Words("Bold", Color(0xFF949494), TextStyle(fontSize = 19.sp, fontWeight = FontWeight.Bold))
        }.shouldBeEmpty()
    }

    @Test
    fun textOfThatSize_thatIsNotBold_needsAsMuchAsAny() {
        findings { Words("Not bold", Color(0xFF949494), TextStyle(fontSize = 19.sp)) }
            .single() shouldContain "\"Not bold\""
    }

    @Test
    fun whatIsSwitchedOff_mayBePale() {
        findings {
            BasicText("Off", Modifier.semantics { disabled() }, style = TextStyle(Color(0xFFBBBBBB)))
        }.shouldBeEmpty()
    }

    @Test
    fun aDialog_isLookedAt_too() {
        val found =
            findings {
                Dialog({}) {
                    Box(Modifier.size(200.dp).background(Color.White)) { Words("In a dialog", Color(0xFF949494)) }
                }
            }
        found.single() shouldContain "\"In a dialog\""
    }

    @Composable
    private fun Words(
        text: String,
        color: Color,
        style: TextStyle = TextStyle(fontSize = 16.sp),
    ) = BasicText(text, style = style.copy(color = color))
}
