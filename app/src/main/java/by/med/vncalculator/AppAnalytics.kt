package by.med.vncalculator

import io.appmetrica.analytics.AppMetrica

object AppAnalytics {
    fun logSectionOpened(section: AppSection, appVersion: String) {
        runCatching {
            AppMetrica.reportEvent(
                "section_opened",
                mapOf(
                    "section" to section.name,
                    "title" to section.title,
                    "app_version" to appVersion
                )
            )
        }
    }
}
