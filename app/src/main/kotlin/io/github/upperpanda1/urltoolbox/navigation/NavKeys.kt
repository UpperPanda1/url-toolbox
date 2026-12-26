package io.github.upperpanda1.urltoolbox.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

// Destinations. Serializable so the back stack survives configuration changes and process death.

@Serializable
data object ScanKey : NavKey

@Serializable
data object CheckKey : NavKey

@Serializable
data object MakeKey : NavKey

@Serializable
data object LibraryKey : NavKey

@Serializable
data object SettingsKey : NavKey

@Serializable
data object LicencesKey : NavKey

/** The person's own keys for services. */
@Serializable
data object KeysKey : NavKey
