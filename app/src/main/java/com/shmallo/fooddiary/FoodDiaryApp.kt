package com.shmallo.fooddiary

import android.app.Application
import com.shmallo.fooddiary.notify.Jobs
import com.shmallo.fooddiary.notify.Notifier

class FoodDiaryApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Graph.init(this)
        Notifier.createChannels(this)
        Jobs.scheduleDaily(this)
    }
}
