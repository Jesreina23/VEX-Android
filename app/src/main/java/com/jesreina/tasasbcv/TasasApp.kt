package com.jesreina.tasasbcv

import android.app.Application
import com.jesreina.tasasbcv.sync.SyncScheduler

class TasasApp : Application() {
    override fun onCreate() {
        super.onCreate()
        SyncScheduler.scheduleHalfHourAligned(this)
    }
}
