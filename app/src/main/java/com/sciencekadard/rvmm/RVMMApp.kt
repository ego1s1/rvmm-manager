package com.sciencekadard.rvmm

import android.app.Application
import com.sciencekadard.rvmm.data.AppRepository
import com.sciencekadard.rvmm.data.Notifier
import com.sciencekadard.rvmm.data.UpdateScheduler

class RVMMApp : Application() {

    lateinit var repository: AppRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = AppRepository(this)
        Notifier.createChannels(this)
        UpdateScheduler.apply(this, repository.settingsStore.get())
    }
}
