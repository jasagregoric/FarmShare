package si.farmshare

import android.app.Application
import android.content.Context
import org.osmdroid.config.Configuration
import si.farmshare.util.AppLanguage
import si.farmshare.util.Notifications

class FarmShareApp : Application() {

    companion object {
        /** The application, for code without an Activity (error messages, notifications). */
        lateinit var instance: FarmShareApp
            private set

        /** Resources in the app language (Slovenian by default, or English). */
        val strings: Context get() = AppLanguage.localized(instance)
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        AppLanguage.init(this)
        Notifications.createChannel(this)

        // Settings for the OpenStreetMap map (osmdroid).
        Configuration.getInstance().apply {
            load(this@FarmShareApp, getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
            userAgentValue = packageName
        }
    }
}
