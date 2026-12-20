package io.github.upperpanda1.urltoolbox.feature.check

import javax.inject.Qualifier

/**
 * The dispatcher for CPU work such as checking a link. Lives here while the Check screen is its only
 * user; it moves to a shared module when a second feature needs it.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class DefaultDispatcher
