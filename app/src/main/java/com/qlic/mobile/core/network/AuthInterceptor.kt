package com.qlic.mobile.core.network

import com.qlic.mobile.feature.auth.domain.AuthSession
import java.io.IOException
import okhttp3.Interceptor
import okhttp3.Response

class AuthInterceptor(
    private val sessionSnapshot: SessionSnapshot,
    private val expectedSessionId: String? = null,
    private val onUnauthorized: (AuthSession) -> Unit,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val session = sessionSnapshot.currentSession()
        if (expectedSessionId != null && expectedSessionId != session?.sessionId) {
            throw IOException("The account session has changed.")
        }
        val request = chain.request().newBuilder()
            .header("Accept-Language", sessionSnapshot.currentLanguageTag())
            .apply {
                if (session != null) {
                    header("Authorization", "${session.tokenType} ${session.accessToken}")
                }
            }
            .build()

        return chain.proceed(request).also { response ->
            if (response.code == 401 && session != null &&
                session.sessionId == sessionSnapshot.currentSession()?.sessionId
            ) {
                onUnauthorized(session)
            }
        }
    }
}
