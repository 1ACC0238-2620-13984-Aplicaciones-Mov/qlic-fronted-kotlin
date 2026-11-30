package com.qlic.mobile.feature.auth.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.qlic.mobile.feature.auth.domain.AccountPermission
import com.qlic.mobile.feature.auth.domain.AuthSession
import java.io.File
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class EncryptedSessionStoreTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private lateinit var scope: CoroutineScope
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var store: EncryptedSessionStore

    @Before
    fun setUp() {
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val file = File(temporaryFolder.newFolder("session"), "session.preferences_pb")
        dataStore = PreferenceDataStoreFactory.create(scope = scope, produceFile = { file })
        store = EncryptedSessionStore(
            dataStore = dataStore,
            tokenCipher = PrefixTokenCipher(),
            nowProvider = { Instant.parse("2026-11-10T00:00:00Z") },
        )
    }

    @After
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun `session is encrypted and persisted`() = runBlocking {
        val session = AuthSession(
            accessToken = "jwt",
            accountId = "account-uuid",
            email = "ana@qlic.com",
            fullName = "Ana Ruiz",
            tokenType = "Bearer",
            expiresAt = "2026-12-01T00:00:00Z",
            permission = AccountPermission.Operator,
        )

        store.save(session)

        val restartedStore = EncryptedSessionStore(
            dataStore,
            PrefixTokenCipher(),
            nowProvider = { Instant.parse("2026-11-10T00:00:00Z") },
        )
        assertEquals(session, restartedStore.session.first())
        assertEquals("encrypted:jwt", dataStore.data.first()[stringPreferencesKey("encrypted_access_token")])
    }

    @Test
    fun `clear keeps an empty store unauthenticated`() = runBlocking {
        store.clear()
        assertNull(store.session.first())
    }

    @Test
    fun `expired session is not restored`() = runBlocking {
        store.save(AuthSession("jwt", "account-uuid", expiresAt = "2026-01-01T00:00:00Z"))

        assertNull(store.session.first())
    }

    @Test
    fun `save updates session observer before returning`() = runBlocking {
        var observed: AuthSession? = null
        val observedStore = EncryptedSessionStore(
            dataStore = PreferenceDataStoreFactory.create(
                scope = scope,
                produceFile = { File(temporaryFolder.newFolder("observed"), "session.preferences_pb") },
            ),
            tokenCipher = PrefixTokenCipher(),
            onSessionChanged = { observed = it },
        )
        val session = AuthSession("jwt", "account-uuid")

        observedStore.save(session)

        assertEquals(session, observed)
    }

    @Test
    fun `a delayed invalidation cannot clear a replacement session for the same account`() = runBlocking {
        // Android's pre-26 file move runs under the JVM SDK stub and cannot replace a file on Windows.
        val sessions = EncryptedSessionStore(MemoryPreferences(), PrefixTokenCipher())
        val previous = AuthSession("old-token", "account-uuid")
        val replacement = AuthSession("new-token", "account-uuid")
        sessions.save(previous)
        sessions.save(replacement)

        sessions.clearIfCurrent(previous.sessionId)
        assertEquals(replacement, sessions.session.first())

        sessions.clearIfCurrent(replacement.sessionId)
        assertNull(sessions.session.first())
    }

    @Test
    fun `older sessions restore with a stable id and no write permission`() = runBlocking {
        val legacyData = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(temporaryFolder.newFolder("legacy"), "session.preferences_pb") },
        )
        legacyData.edit {
            it[stringPreferencesKey("encrypted_access_token")] = "encrypted:old-token"
            it[stringPreferencesKey("account_id")] = "account-uuid"
        }
        val legacyStore = EncryptedSessionStore(legacyData, PrefixTokenCipher())

        val restored = legacyStore.session.first()

        assertEquals("old-token", restored?.accessToken)
        assertEquals(AccountPermission.Unknown, restored?.permission)
        assertEquals(false, restored?.permission?.canWrite)
        assertEquals(restored?.sessionId, legacyStore.session.first()?.sessionId)
    }

    private class PrefixTokenCipher : TokenCipher {
        override fun encrypt(plainText: String): String = "encrypted:$plainText"
        override fun decrypt(cipherText: String): String = cipherText.removePrefix("encrypted:")
    }

    private class MemoryPreferences : DataStore<Preferences> {
        private val preferences = MutableStateFlow(emptyPreferences())
        override val data = preferences

        override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
            transform(preferences.value).also { preferences.value = it }
    }
}
