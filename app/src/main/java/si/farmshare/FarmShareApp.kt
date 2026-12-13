package si.farmshare

import android.app.Application
import android.content.Context
import org.osmdroid.config.Configuration
import si.farmshare.util.AppLanguage
import si.farmshare.util.Notifications

class FarmShareApp : Application() {

    companion object {
        lateinit var instance: FarmShareApp
            private set

        val strings: Context get() = AppLanguage.localized(instance)
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        AppLanguage.init(this)
        Notifications.createChannel(this)

        Configuration.getInstance().apply {
            load(this@FarmShareApp, getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
            userAgentValue = packageName
        }
    }
}
