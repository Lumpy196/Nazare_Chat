package com.nazare.assistant.observability

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PerformanceTracker @Inject constructor() {

    fun trackDuration(tag: String, requestId: String, durationMs: Long) {
        // TODO: report to monitoring backend
    }
}
