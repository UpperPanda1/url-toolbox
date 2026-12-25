package io.github.upperpanda1.urltoolbox.core.data

import android.database.SQLException
import androidx.room3.withWriteTransaction
import io.github.upperpanda1.urltoolbox.core.database.LibraryDatabase

/** All of [change] or nothing; null when the phone can't store it. */
internal suspend fun <T : Any> LibraryDatabase.stored(change: suspend () -> T): T? =
    try {
        withWriteTransaction { change() }
    } catch (_: SQLException) {
        null
    }
