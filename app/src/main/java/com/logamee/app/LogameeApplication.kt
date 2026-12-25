package com.logamee.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.SvgDecoder
import com.logamee.app.data.local.TokenStore
import com.logamee.app.data.remote.NetworkModule
import com.logamee.app.data.repository.LogameeRepository

class LogameeApplication : Application(), ImageLoaderFactory {

    lateinit var tokenStore: TokenStore
        private set

    lateinit var repository: LogameeRepository
        private set

    override fun onCreate() {
        super.onCreate()
        tokenStore = TokenStore(applicationContext)
        val api = NetworkModule.createApi(tokenStore)
        repository = LogameeRepository(api, tokenStore)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(SvgDecoder.Factory())
            }
            .crossfade(true)
            .build()
    }
}
