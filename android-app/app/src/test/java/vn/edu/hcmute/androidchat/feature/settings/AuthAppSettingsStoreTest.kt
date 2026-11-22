package vn.edu.hcmute.androidchat.feature.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import vn.edu.hcmute.androidchat.feature.settings.data.AuthAppSettingsStore
import vn.edu.hcmute.androidchat.feature.settings.model.AppLanguage
import vn.edu.hcmute.androidchat.feature.settings.model.AppThemePreference
import vn.edu.hcmute.androidchat.feature.settings.model.localeTagOrNull
import vn.edu.hcmute.androidchat.feature.settings.model.resolveDarkTheme

class AuthAppSettingsStoreTest {
    @Test
    fun themePreferenceDefaultsToSystemAndPersistsAcrossStoreInstances() = runBlocking {
        val directory = Files.createTempDirectory("auth-app-settings").toFile()
        val file = File(directory, "settings.preferences_pb")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val dataStore = PreferenceDataStoreFactory.create(
                scope = scope,
                produceFile = { file }
            )
            val firstStore = AuthAppSettingsStore(dataStore)

            assertEquals(AppThemePreference.SYSTEM, firstStore.themePreference.first())
            assertEquals(AppLanguage.SYSTEM, firstStore.languagePreference.first())
            firstStore.setThemePreference(AppThemePreference.DARK)

            val reopenedStore = AuthAppSettingsStore(dataStore)
            assertEquals(AppThemePreference.DARK, reopenedStore.themePreference.first())
        } finally {
            scope.cancel()
            directory.deleteRecursively()
        }
    }

    @Test
    fun allThemeChoicesSurviveClosingAndReopeningTheDataStoreOnDisk() = runBlocking {
        val directory = Files.createTempDirectory("theme-disk-reopen").toFile()
        var activeScope: CoroutineScope? = null
        try {
            for (choice in AppThemePreference.entries) {
                // Fresh file per choice: JVM FileStorage rename-over-existing is unsupported on Windows.
                // Repeated updates and preservation of other preferences are verified on Android.
                val file = File(directory, "${choice.name}.preferences_pb")
                val writerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
                activeScope = writerScope
                val writer = AuthAppSettingsStore(PreferenceDataStoreFactory.create(scope = writerScope, produceFile = { file }))
                writer.setThemePreference(choice)
                writerScope.coroutineContext[kotlinx.coroutines.Job]!!.cancel()
                writerScope.coroutineContext[kotlinx.coroutines.Job]!!.join()
                val readerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
                activeScope = readerScope
                val reader = AuthAppSettingsStore(PreferenceDataStoreFactory.create(scope = readerScope, produceFile = { file }))
                assertEquals(choice, reader.themePreference.first())
                readerScope.coroutineContext[kotlinx.coroutines.Job]!!.cancel()
                readerScope.coroutineContext[kotlinx.coroutines.Job]!!.join()
            }
        } finally {
            activeScope?.cancel()
            directory.deleteRecursively()
        }
    }

    @Test
    fun languagePreferenceDefaultsToSystemAndPersistsAcrossStoreInstances() = runBlocking {
        val directory = Files.createTempDirectory("auth-app-language").toFile()
        val file = File(directory, "settings.preferences_pb")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val dataStore = PreferenceDataStoreFactory.create(
                scope = scope,
                produceFile = { file }
            )
            val firstStore = AuthAppSettingsStore(dataStore)

            assertEquals(AppLanguage.SYSTEM, firstStore.languagePreference.first())
            firstStore.setLanguagePreference(AppLanguage.VIETNAMESE)

            val reopenedStore = AuthAppSettingsStore(dataStore)
            assertEquals(AppLanguage.VIETNAMESE, reopenedStore.languagePreference.first())
        } finally {
            scope.cancel()
            directory.deleteRecursively()
        }
    }

    @Test
    fun themeChoiceResolvesSystemLightAndDarkModes() {
        assertEquals(true, AppThemePreference.SYSTEM.resolveDarkTheme(systemDarkTheme = true))
        assertEquals(false, AppThemePreference.SYSTEM.resolveDarkTheme(systemDarkTheme = false))
        assertEquals(false, AppThemePreference.LIGHT.resolveDarkTheme(systemDarkTheme = true))
        assertEquals(true, AppThemePreference.DARK.resolveDarkTheme(systemDarkTheme = false))
    }

    @Test
    fun languageChoiceResolvesSystemVietnameseAndEnglishLocales() {
        assertEquals(null, AppLanguage.SYSTEM.localeTagOrNull())
        assertEquals("vi", AppLanguage.VIETNAMESE.localeTagOrNull())
        assertEquals("en", AppLanguage.ENGLISH.localeTagOrNull())
    }
}
