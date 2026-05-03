package com.nazare.assistant.observability

import android.util.Log
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NazareLogger @Inject constructor() {

    fun d(tag: String, requestId: String, message: String) {
        Log.d(tag, "[$requestId] $message")
    }

    fun w(tag: String, requestId: String, message: String, throwable: Throwable? = null) {
        Log.w(tag, "[$requestId] $message", throwable)
    }

    fun e(tag: String, requestId: String, message: String, throwable: Throwable? = null) {
        Log.e(tag, "[$requestId] $message", throwable)
    }
}
