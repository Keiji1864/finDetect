package com.ghostteam.findetect.data.session

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Keep one DataStore per open file until its last user releases it. */
@Singleton
class UserPreferences @Inject constructor(@ApplicationContext private val context: Context) {
    private data class Entry(val store: DataStore<Preferences>, val job: Job, var users: Int = 0)
    private val mutex = Mutex()
    private val stores = mutableMapOf<String, Entry>()

    internal suspend fun acquire(userId: String): DataStore<Preferences> = mutex.withLock {
        val id = canonicalUserId(userId)
        val entry = stores.getOrPut(id) {
            val job = SupervisorJob()
            val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(job + Dispatchers.IO)) {
                context.preferencesDataStoreFile("user_$id")
            }
            Entry(store, job)
        }
        entry.users++
        entry.store
    }

    internal suspend fun release(userId: String) = withContext(NonCancellable) {
        mutex.withLock {
            val id = canonicalUserId(userId)
            val entry = stores.getValue(id)
            if (--entry.users == 0) {
                entry.job.cancelAndJoin()
                stores.remove(id)
            }
        }
    }

    internal suspend fun <T> withStore(userId: String, block: suspend (DataStore<Preferences>) -> T): T {
        val store = acquire(userId)
        return try { block(store) } finally { release(userId) }
    }
}

internal fun canonicalUserId(value: String): String = UUID.fromString(value).toString().also {
    require(it.equals(value, ignoreCase = true)) { "Invalid user ID" }
}

/** A revoked session cannot write PIN or preferences after cleanup. */
class UserAccessGate {
    private val mutex = Mutex()
    @Volatile private var active = true
    val isActive: Boolean get() = active

    suspend fun <T> use(block: suspend () -> T): T = mutex.withLock {
        if (!active) throw CancellationException("Session closed")
        block()
    }

    suspend fun revoke() = mutex.withLock { active = false }
}
