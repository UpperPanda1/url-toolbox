package io.github.upperpanda1.urltoolbox.feature.check

import androidx.test.core.app.ApplicationProvider
import okhttp3.OkHttp

/**
 * On Android, OkHttp reads the Public Suffix List from the app's assets, so the engine needs a
 * context. The app gets one from OkHttp's own startup initializer; Robolectric tests call this
 * (M1b plan, fact F3).
 */
internal fun initOkHttpForTests() = OkHttp.initialize(ApplicationProvider.getApplicationContext())
