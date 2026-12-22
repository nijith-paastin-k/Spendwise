package com.example.spendwise.core.logging

import android.util.Log
import com.example.spendwise.BuildConfig

object AppLog {
    private val isAndroidRuntime: Boolean =
        System.getProperty("java.runtime.name")?.contains("Android", ignoreCase = true) == true ||
            System.getProperty("java.vm.name")?.contains("Dalvik", ignoreCase = true) == true

    fun d(tag: String, message: String) {
        if (BuildConfig.DEBUG && isAndroidRuntime) {
            Log.d(tag, message)
        }
    }

    fun w(tag: String, message: String, throwable: Throwable? = null) {
        if (BuildConfig.DEBUG && isAndroidRuntime) {
            if (throwable != null) {
                Log.w(tag, message, throwable)
            } else {
                Log.w(tag, message)
            }
        }
    }

    fun e(tag: String, message: String, throwable: Throwable? = null) {
        if (BuildConfig.DEBUG && isAndroidRuntime) {
            if (throwable != null) {
                Log.e(tag, message, throwable)
            } else {
                Log.e(tag, message)
            }
        }
    }
}
