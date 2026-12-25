package com.screenless.app

import android.app.Application
import com.screenless.app.data.Store
import com.screenless.app.track.Notifier
import com.screenless.app.ui.Face
import com.screenless.app.ui.Nunito

class ScreenlessApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Face.family = Nunito
        Store.init(this)
        Notifier.createChannels(this)
    }
}
