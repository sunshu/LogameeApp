package com.logamee.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.SvgDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.logamee.app.data.local.LocalCacheStore
import com.logamee.app.data.local.TokenStore
import com.logamee.app.data.remote.NetworkModule
import com.logamee.app.data.repository.LogameeRepository
import java.io.File

class LogameeApplication : Application(), ImageLoaderFactory {

    lateinit var tokenStore: TokenStore
        private set

    lateinit var cacheStore: LocalCacheStore
        private set

    lateinit var offlineStore: com.logamee.app.data.local.OfflineStore
        private set

    lateinit var repository: LogameeRepository
        private set

    override fun onCreate() {
        super.onCreate()
        com.logamee.app.telemetry.BuglyReporter.init(this)
        tokenStore = TokenStore(applicationContext)
        cacheStore = LocalCacheStore(applicationContext)
        offlineStore = com.logamee.app.data.local.OfflineStore(applicationContext)
        val api = NetworkModule.createApi(applicationContext, tokenStore)
        repository = LogameeRepository(applicationContext, api, tokenStore, cacheStore, offlineStore)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(SvgDecoder.Factory())
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "image_cache"))
                    .maxSizeBytes(80L * 1024L * 1024L)
                    .build()
            }
            .respectCacheHeaders(false)
            .crossfade(true)
            .build()
    }
}
