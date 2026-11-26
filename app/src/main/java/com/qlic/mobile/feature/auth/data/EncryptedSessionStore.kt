package com.qlic.mobile.feature.auth.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.qlic.mobile.feature.auth.domain.AccountPermission
import com.qlic.mobile.feature.auth.domain.AuthSession
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class EncryptedSessionStore(
    private val dataStore: DataStore<Preferences>,
    private val tokenCipher: TokenCipher,
    private val nowProvider: () -> Instant = Instant::now,
    private val onSessionChanged: (AuthSession?) -> Unit = {},
) : SessionStore {
    private val mutex = Mutex()
    private val active = MutableStateFlow<AuthSession?>(null)
    private var loaded = false

    override val session: Flow<AuthSession?> = flow {
        mutex.withLock {
            restoreIfNeeded()
            if (active.value?.isExpired() == true) clearSession()
        }
        emitAll(active)
    }

    override suspend fun save(session: AuthSession) {
        mutex.withLock {
            val encryptedToken = tokenCipher.encrypt(session.accessToken)
            dataStore.edit { preferences ->
                preferences[tokenKey] = encryptedToken
                preferences[accountIdKey] = session.accountId
                preferences[emailKey] = session.email
                preferences[fullNameKey] = session.fullName
                preferences[tokenTypeKey] = session.tokenType
                preferences[permissionKey] = session.permission.apiValue
                preferences[sessionIdKey] = session.sessionId
                session.expiresAt?.let { preferences[expiresAtKey] = it }
                    ?: preferences.remove(expiresAtKey)
            }
            publish(session.takeUnless { it.isExpired() })
        }
    }

    override suspend fun clear() {
        mutex.withLock { clearSession() }
    }

    override suspend fun clearIfCurrent(sessionId: String) {
        mutex.withLock {
            restoreIfNeeded()
            if (active.value?.sessionId == sessionId) clearSession()
        }
    }

    private suspend fun restoreIfNeeded() {
        if (loaded) return
        val preferences = try {
            dataStore.data.first()
        } catch (_: IOException) {
            emptyPreferences()
        }
        val session = runCatching {
            val encryptedToken = preferences[tokenKey] ?: return@runCatching null
            val accountId = preferences[accountIdKey] ?: return@runCatching null
            AuthSession(
                accessToken = tokenCipher.decrypt(encryptedToken),
                accountId = accountId,
                email = preferences[emailKey].orEmpty(),
                fullName = preferences[fullNameKey].orEmpty(),
                tokenType = preferences[tokenTypeKey] ?: "Bearer",
                expiresAt = preferences[expiresAtKey],
                permission = AccountPermission.fromApi(preferences[permissionKey]),
                sessionId = preferences[sessionIdKey] ?: "legacy-$accountId",
            ).takeUnless { it.isExpired() }
        }.getOrNull()
        publish(session)
    }

    private suspend fun clearSession() {
        dataStore.edit { it.clear() }
        publish(null)
    }

    private fun AuthSession.isExpired(): Boolean =
        expiresAt?.let { runCatching { !Instant.parse(it).isAfter(nowProvider()) }.getOrDefault(true) } ?: false

    private fun publish(session: AuthSession?) {
        loaded = true
        onSessionChanged(session)
        active.value = session
    }

    private companion object {
        val tokenKey = stringPreferencesKey("encrypted_access_token")
        val accountIdKey = stringPreferencesKey("account_id")
        val emailKey = stringPreferencesKey("email")
        val fullNameKey = stringPreferencesKey("full_name")
        val tokenTypeKey = stringPreferencesKey("token_type")
        val expiresAtKey = stringPreferencesKey("expires_at")
        val permissionKey = stringPreferencesKey("permission")
        val sessionIdKey = stringPreferencesKey("session_id")
    }
}
