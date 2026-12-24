package com.example.firebase

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "AppCheckInit"

// App Check contract keys defined by the Firebase SDK and runtime harness.
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

private val appCheckInstalled = AtomicBoolean(false)

/**
 * Ensures the default [FirebaseApp] is initialized even if FirebaseInitProvider did not run
 * or resource lookup needs an explicit [FirebaseOptions] fallback.
 */
fun ensureFirebaseInitialized(context: Context): Result<FirebaseApp> {
    val appContext = context.applicationContext ?: context
    return try {
        val existing = FirebaseApp.getApps(appContext).firstOrNull()
        if (existing != null) {
            return Result.success(existing)
        }

        val autoInit = FirebaseApp.initializeApp(appContext)
        if (autoInit != null) {
            Log.d(TAG, "FirebaseApp initialized automatically from google-services resources.")
            return Result.success(autoInit)
        }

        // Explicit fallback from generated string resources in case auto-init returned null.
        val appId = readStringResource(appContext, "google_app_id")
        val apiKey = readStringResource(appContext, "google_api_key")
        val projectId = readStringResource(appContext, "project_id")
        val senderId = readStringResource(appContext, "gcm_defaultSenderId")
        val storageBucket = readStringResource(appContext, "google_storage_bucket")

        if (appId.isNullOrBlank() || apiKey.isNullOrBlank()) {
            val msg = "Firebase configuration is missing from this APK (google_app_id / google_api_key not found). Ensure google-services.json is included when building."
            Log.e(TAG, msg)
            return Result.failure(IllegalStateException(msg))
        }

        val options = FirebaseOptions.Builder()
            .setApplicationId(appId)
            .setApiKey(apiKey)
            .apply {
                if (!projectId.isNullOrBlank()) setProjectId(projectId)
                if (!senderId.isNullOrBlank()) setGcmSenderId(senderId)
                if (!storageBucket.isNullOrBlank()) setStorageBucket(storageBucket)
            }
            .build()

        val initialized = FirebaseApp.initializeApp(appContext, options)
        Log.d(TAG, "FirebaseApp initialized via explicit FirebaseOptions fallback (project=$projectId).")
        Result.success(initialized)
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize FirebaseApp", e)
        Result.failure(e)
    }
}

private fun readStringResource(context: Context, name: String): String? {
    val resId = context.resources.getIdentifier(name, "string", context.packageName)
    return if (resId != 0) context.getString(resId).takeIf { it.isNotBlank() } else null
}

fun configureAppCheck(context: Context, intent: Intent?) {
    val appContext = context.applicationContext ?: context
    try {
        // 1. Guarantee FirebaseApp is initialized before touching persistenceKey or App Check.
        val app = ensureFirebaseInitialized(appContext).getOrElse { err ->
            Log.e(TAG, "Cannot configure App Check because FirebaseApp is not initialized: ${err.message}", err)
            return
        }

        if (BuildConfig.DEBUG) {
            // 2. Always persist debug token synchronously if provided via launch Intent.
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            if (!debugToken.isNullOrEmpty()) {
                val persistenceKey = app.persistenceKey
                val prefs = appContext.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                // Must use commit() synchronously before DebugAppCheckProviderFactory reads it.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                Log.d(TAG, "App Check debug secret configured successfully.")
            } else {
                Log.w(TAG, "No debug token found in Intent extra.")
            }

            if (appCheckInstalled.compareAndSet(false, true)) {
                FirebaseAppCheck.getInstance(app).installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "DebugAppCheckProviderFactory installed.")
            }
        } else if (appCheckInstalled.compareAndSet(false, true)) {
            val resId = appContext.resources.getIdentifier(
                RECAPTCHA_SITE_KEY_RES,
                "string",
                appContext.packageName
            )
            if (resId != 0) {
                val siteKey = appContext.getString(resId)
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance(app).installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                } else {
                    Log.e(TAG, "recaptcha_site_key resource string is blank.")
                    appCheckInstalled.set(false)
                }
            } else {
                Log.e(TAG, "recaptcha_site_key string resource not found in package.")
                appCheckInstalled.set(false)
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
