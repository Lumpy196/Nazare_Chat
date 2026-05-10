package com.nazare.assistant.observability

import android.util.Log
import com.nazare.assistant.common.NazareLog
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NazareLogger @Inject constructor() : NazareLog {

    override fun d(tag: String, message: String) {
        Log.d(tag, message)
    }

    override fun w(tag: String, message: String, throwable: Throwable?) {
        Log.w(tag, message, throwable)
    }

    override fun e(tag: String, message: String, throwable: Throwable?) {
        Log.e(tag, message, throwable)
    }
}
