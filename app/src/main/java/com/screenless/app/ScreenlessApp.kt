package com.screenless.app

import android.app.Application
import com.screenless.app.data.Store
import com.screenless.app.track.Notifier

class ScreenlessApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        Notifier.createChannels(this)
    }
}
