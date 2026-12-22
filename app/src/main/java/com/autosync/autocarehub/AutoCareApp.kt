package com.autosync.autocarehub

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.autosync.autocarehub.data.remote.FirebaseProvider
import com.autosync.autocarehub.utils.InlineImageFetcher
import com.autosync.autocarehub.utils.InlineImageKeyer
import com.autosync.autocarehub.utils.NotificationHelper
import com.autosync.autocarehub.utils.PrefsManager

/** Application class: runs once per process before any Activity. */
class AutoCareApp : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        FirebaseProvider.connectToEmulatorsIfEnabled() // no-op unless enabled for a debug build
        PrefsManager(this).applyTheme()            // saved light/dark choice
        NotificationHelper.createChannels(this)    // Android 8+ notification channel
    }

    /**
     * Coil's shared image loader: Coil's default settings (memory and disk cache unchanged),
     * plus support for photos stored inside Firestore documents, decoded off the UI thread.
     */
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .components {
                add(InlineImageKeyer())
                add(InlineImageFetcher.Factory())
            }
            .build()
}
