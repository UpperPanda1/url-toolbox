package io.github.upperpanda1.urltoolbox.core.data

import javax.inject.Qualifier

/** The dispatcher for CPU work such as checking a link or reading a picture; tests put their own in. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class DefaultDispatcher
