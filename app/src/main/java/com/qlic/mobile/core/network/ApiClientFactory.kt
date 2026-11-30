package com.qlic.mobile.core.network

import com.qlic.mobile.BuildConfig
import com.qlic.mobile.feature.auth.domain.AuthSession
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object ApiClientFactory {
    fun createPublicRetrofit(sessionSnapshot: SessionSnapshot): Retrofit = createRetrofit(
        createHttpClient().newBuilder()
            .addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header("Accept-Language", sessionSnapshot.currentLanguageTag())
                        .build(),
                )
            }
            .build(),
    )

    fun createAuthenticatedRetrofit(
        sessionSnapshot: SessionSnapshot,
        expectedSessionId: String? = null,
        onUnauthorized: (AuthSession) -> Unit,
    ): Retrofit = createRetrofit(
        createHttpClient()
            .newBuilder()
            .addInterceptor(AuthInterceptor(sessionSnapshot, expectedSessionId, onUnauthorized))
            .build(),
    )

    private fun createHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            // Render can wake a sleeping instance on the first authenticated request.
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

    private fun createRetrofit(httpClient: OkHttpClient): Retrofit = Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(httpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
}
