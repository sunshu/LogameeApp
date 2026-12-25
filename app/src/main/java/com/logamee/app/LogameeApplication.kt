package com.logamee.app

import android.app.Application
import com.logamee.app.data.local.TokenStore
import com.logamee.app.data.remote.NetworkModule
import com.logamee.app.data.repository.LogameeRepository

class LogameeApplication : Application() {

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
}
