package com.hansujin.hbooster

import android.app.Application
import com.hansujin.hbooster.data.DeviceInfoRepository
import com.hansujin.hbooster.shell.ShizukuManager

/** Simple manual dependency container. */
class AppContainer(app: Application) {
    val deviceInfoRepository = DeviceInfoRepository(app)
    val shizukuManager = ShizukuManager(app)
}

class HBoosterApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
