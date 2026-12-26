package io.github.upperpanda1.urltoolbox.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.upperpanda1.urltoolbox.core.data.KeystoreBox
import io.github.upperpanda1.urltoolbox.core.datastore.ApiKeyStore
import kotlinx.coroutines.Dispatchers
import java.io.File
import javax.inject.Singleton

/** The person's own keys for services, in a file that every backup leaves out (M5b plan, Task 2). */
@Module
@InstallIn(SingletonComponent::class)
object KeyModule {
    @Provides
    @Singleton
    fun apiKeys(
        @ApplicationContext context: Context,
    ): ApiKeyStore = ApiKeyStore.of(KeystoreBox(Dispatchers.IO)) { File(context.filesDir, ApiKeyStore.FILE) }
}
