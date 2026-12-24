package io.github.upperpanda1.urltoolbox.feature.generator

import androidx.test.core.app.ApplicationProvider
import okhttp3.OkHttp

/** The engine reads the Public Suffix List from OkHttp's assets, which needs a context (M1b plan, F3). */
internal fun initOkHttpForTests() = OkHttp.initialize(ApplicationProvider.getApplicationContext())
