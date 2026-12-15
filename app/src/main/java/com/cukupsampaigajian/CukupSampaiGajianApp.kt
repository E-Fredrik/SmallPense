package com.cukupsampaigajian

import android.app.Application
import com.cukupsampaigajian.data.container.AppContainer

class CukupSampaiGajianApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
