package com.htcsense.blackgold.util

import android.content.Context
import okhttp3.Cache
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * One shared OkHttp client.
 *
 * The widget runs in a BroadcastReceiver with a short window to finish, so the
 * timeouts are deliberately tight; falling back to the cached reading is always
 * better than blocking the tick. The HTTP cache lets a refresh that happens
 * while offline still return the previous response body.
 */
object NetworkModule {

    private const val CACHE_BYTES = 2L * 1024 * 1024

    @Volatile
    private var instance: OkHttpClient? = null

    fun init(context: Context) {
        if (instance == null) {
            synchronized(this) {
                if (instance == null) {
                    instance = OkHttpClient.Builder()
                        .cache(Cache(context.cacheDir.resolve("weather-http"), CACHE_BYTES))
                        .connectTimeout(8, TimeUnit.SECONDS)
                        .readTimeout(8, TimeUnit.SECONDS)
                        .callTimeout(15, TimeUnit.SECONDS)
                        .retryOnConnectionFailure(true)
                        .build()
                }
            }
        }
    }

    val client: OkHttpClient
        get() = instance ?: OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
}