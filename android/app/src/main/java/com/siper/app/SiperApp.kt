package com.siper.app

import android.app.Application
import com.siper.app.data.LocalStore
import com.siper.app.data.SiperRepository
import com.siper.app.notify.Notifier
import com.siper.app.notify.FirebaseBootstrap

class SiperApp : Application() {
    lateinit var repository: SiperRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = SiperRepository(LocalStore(this))
        repository.store.deviceId
        Notifier.createChannels(this)
        FirebaseBootstrap.initialize(this, repository.store)
    }
}
