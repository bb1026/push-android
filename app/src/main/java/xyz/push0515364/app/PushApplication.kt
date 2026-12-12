package xyz.push0515364.app

import android.app.Application
import xyz.push0515364.app.data.PushRepository

class PushApplication : Application() {
    lateinit var repository: PushRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = PushRepository(this)
    }
}
