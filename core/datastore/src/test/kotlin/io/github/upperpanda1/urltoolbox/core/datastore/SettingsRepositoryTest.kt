package io.github.upperpanda1.urltoolbox.core.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.upperpanda1.urltoolbox.core.model.HistoryRetention
import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.withTimeout
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SettingsRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun <T> withRepository(
        file: File,
        block: suspend CoroutineScope.(SettingsRepository) -> T,
    ): T {
        val scope = CoroutineScope(UnconfinedTestDispatcher() + SupervisorJob())
        return try {
            runBlocking { block(SettingsRepository.of(scope) { file }) }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun tracerNoteSeen_freshInstall_isFalse() {
        withRepository(File(folder.root, "a.preferences_pb")) { it.tracerNoteSeen.first() } shouldBe false
    }

    @Test
    fun tracerNoteSeen_afterMarking_isTrue() {
        withRepository(File(folder.root, "b.preferences_pb")) { repository ->
            repository.markTracerNoteSeen()
            repository.tracerNoteSeen.first()
        } shouldBe true
    }

    @Test
    fun tracerNoteSeen_survivesANewStoreOnTheSameFile() {
        val file = File(folder.root, "c.preferences_pb")
        withRepository(file) { it.markTracerNoteSeen() }

        withRepository(file) { it.tracerNoteSeen.first() } shouldBe true
    }

    /** After a phone died while writing, say. The app reads its settings to open, so it would never open again. */
    @Test
    fun unreadableFile_readsAsAFreshInstall_andCanBeWrittenAgain() {
        val file = File(folder.root, "broken.preferences_pb").apply { writeBytes(byteArrayOf(-1, -1, -1, 0, 7)) }

        withRepository(file) { repository ->
            repository.dynamicColor.first() shouldBe true
            // Whether scans may be kept is lost, too, and keeping them against someone's wish would be worse.
            repository.saveScans.first() shouldBe false
            repository.setSaveScans(true)
        }
        withRepository(file) { it.saveScans.first() } shouldBe true
    }

    @Test
    fun fileThatCanNotBeRead_givesTheDefaults() {
        // A folder in the file's place fails like a storage error: an IOException that isn't damage.
        val inTheWay = folder.newFolder("dir.preferences_pb")
        withRepository(inTheWay) { repository ->
            repository.dynamicColor.first() shouldBe true
            repository.saveScans.first() shouldBe false
            // Readable again: what is shown follows, without another start.
            val seen = repository.saveScans.produceIn(this)
            seen.receive() shouldBe false
            inTheWay.delete()
            withTimeout(20_000) { seen.consumeAsFlow().first { it } } shouldBe true
        }
    }

    @Test
    fun saveScans_isOnByDefault_andCanBeTurnedOff() {
        val file = File(folder.root, "d.preferences_pb")
        withRepository(file) { it.saveScans.first() } shouldBe true
        withRepository(file) { it.setSaveScans(false) }
        withRepository(file) { it.saveScans.first() } shouldBe false
    }

    @Test
    fun historyRetention_isForeverByDefault_andKeepsTheChoice() {
        val file = File(folder.root, "e.preferences_pb")
        withRepository(file) { it.historyRetention.first() } shouldBe HistoryRetention.FOREVER
        withRepository(file) { it.setHistoryRetention(HistoryRetention.DAYS_30) }
        withRepository(file) { it.historyRetention.first() } shouldBe HistoryRetention.DAYS_30
    }

    @Test
    fun historyRetention_unknownStoredValue_readsAsForever() {
        val file = File(folder.root, "f.preferences_pb")
        val scope = CoroutineScope(UnconfinedTestDispatcher() + SupervisorJob())
        val store = PreferenceDataStoreFactory.create(scope = scope, produceFile = { file })
        runBlocking { store.edit { it[stringPreferencesKey("history_retention")] = "DAYS_7" } }
        scope.cancel()
        withRepository(file) { it.historyRetention.first() } shouldBe HistoryRetention.FOREVER
    }

    @Test
    fun dynamicColor_isOnByDefault_andCanBeTurnedOff() {
        val file = File(folder.root, "g.preferences_pb")
        withRepository(file) { it.dynamicColor.first() } shouldBe true
        withRepository(file) { it.setDynamicColor(false) }
        withRepository(file) { it.dynamicColor.first() } shouldBe false
    }

    @Test
    fun shortener_isSpooMeAtFirst_andTheLastOneUsedAfterwards() {
        val file = File(folder.root, "h.preferences_pb")
        withRepository(file) { it.shortener.first() } shouldBe ShortenerId.SPOO_ME
        withRepository(file) { it.setShortener(ShortenerId.V_GD) }
        withRepository(file) { it.shortener.first() } shouldBe ShortenerId.V_GD
    }

    @Test
    fun look_isClassicAtFirst_andTheLastOneUsedAfterwards() {
        val file = File(folder.root, "look.preferences_pb")
        withRepository(file) { it.look.first() } shouldBe QrLook.CLASSIC
        withRepository(file) { it.setLook(QrLook.TILES) }
        withRepository(file) { it.look.first() } shouldBe QrLook.TILES
    }

    @Test
    fun shortenNote_isUnseenUntilMarked() {
        val file = File(folder.root, "i.preferences_pb")
        withRepository(file) { it.shortenNoteSeen.first() } shouldBe false
        withRepository(file) { it.markShortenNoteSeen() }
        withRepository(file) { it.shortenNoteSeen.first() } shouldBe true
    }

    /** A full phone, say: the setting isn't kept, and the app goes on. */
    @Test
    fun aSettingThatCannotBeStored_isNoReasonToStop() {
        val notAFolder = folder.newFile("plain")
        val file = File(notAFolder, "j.preferences_pb")

        withRepository(file) {
            it.markShortenNoteSeen()
            it.setShortener(ShortenerId.IS_GD)
            it.setSaveScans(false)
            it.shortener.first()
        } shouldBe ShortenerId.SPOO_ME
    }
}
