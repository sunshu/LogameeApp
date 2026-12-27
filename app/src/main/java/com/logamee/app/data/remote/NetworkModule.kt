package com.logamee.app.data.remote

import android.content.Context
import com.logamee.app.BuildConfig
import com.logamee.app.data.local.TokenStore
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

object NetworkModule {

    const val WEB_BASE_URL = "https://www.logamee.com"
    private const val API_BASE_URL = "$WEB_BASE_URL/api/v1/"

    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val _sessionExpiredEvents = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val sessionExpiredFlow: kotlinx.coroutines.flow.SharedFlow<Unit> = _sessionExpiredEvents

    fun createApi(context: Context, tokenStore: TokenStore): LogameeApi {
        val httpCacheDir = File(context.cacheDir, "http_cache")
        val httpCache = Cache(httpCacheDir, 30L * 1024L * 1024L) // 30 MB HTTP cache

        val authInterceptor = Interceptor { chain ->
            val original = chain.request()
            val builder = original.newBuilder()
                .header("Accept", "*/*")
                .header("Referer", "$WEB_BASE_URL/")
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Mobile Safari/537.36"
                )
            val token = tokenStore.cachedAccessToken
            if (!token.isNullOrBlank() && original.header("Authorization") == null) {
                builder.header("Authorization", "Bearer $token")
            }
            val response = chain.proceed(builder.build())
            if (response.code == 401 &&
                !token.isNullOrBlank() &&
                !original.url.encodedPath.endsWith("/auth/login")
            ) {
                _sessionExpiredEvents.tryEmit(Unit)
            }
            response
        }

        val clientBuilder = OkHttpClient.Builder()
            .cache(httpCache)
            .addInterceptor(authInterceptor)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)

        if (BuildConfig.DEBUG) {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            clientBuilder.addInterceptor(logging)
        }

        return Retrofit.Builder()
            .baseUrl(API_BASE_URL)
            .client(clientBuilder.build())
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(LogameeApi::class.java)
    }
}
