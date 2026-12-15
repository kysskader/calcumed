package by.med.vncalculator

import android.app.Application
import io.appmetrica.analytics.AppMetrica
import io.appmetrica.analytics.AppMetricaConfig

class CalcumedApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        runCatching {
            val config = AppMetricaConfig.newConfigBuilder(APPMETRICA_API_KEY)
                .withCrashReporting(true)
                .withSessionTimeout(60)
                .withLocationTracking(false)
                .build()
            AppMetrica.activate(applicationContext, config)
            AppMetrica.enableActivityAutoTracking(this)
        }
    }

    companion object {
        private const val APPMETRICA_API_KEY = "d7681850-db39-471f-b146-37354ab8ddd9"
    }
}
