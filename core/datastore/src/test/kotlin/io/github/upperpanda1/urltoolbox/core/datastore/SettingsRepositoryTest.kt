package io.github.upperpanda1.urltoolbox.core.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SettingsRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun <T> withRepository(
        file: File,
        block: suspend (SettingsRepository) -> T,
    ): T {
        val scope = CoroutineScope(UnconfinedTestDispatcher() + SupervisorJob())
        val store = PreferenceDataStoreFactory.create(scope = scope, produceFile = { file })
        return try {
            runBlocking { block(SettingsRepository(store)) }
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
}
