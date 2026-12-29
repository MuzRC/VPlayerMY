package com.muzrc.vplayermy

import android.app.Application
import android.content.Context
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.muzrc.vplayermy.core.locale.LocaleHelper
import com.muzrc.vplayermy.core.prefs.AppPreferences
import com.muzrc.vplayermy.data.local.VPlayerDatabase
import com.muzrc.vplayermy.data.repository.VideoRepository
import java.io.File

class VPlayerApp : Application(), ImageLoaderFactory {

    lateinit var preferences: AppPreferences
        private set

    lateinit var database: VPlayerDatabase
        private set

    lateinit var videoRepository: VideoRepository
        private set

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(base))
    }

    override fun onCreate() {
        super.onCreate()
        preferences = AppPreferences(this)
        database = VPlayerDatabase.getInstance(this)
        videoRepository = VideoRepository(
            context = this,
            progressDao = database.videoProgressDao(),
            hiddenFolderDao = database.hiddenFolderDao()
        )
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.15)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, THUMBNAIL_CACHE_DIR))
                    .maxSizeBytes(THUMBNAIL_CACHE_MAX_BYTES)
                    .build()
            }
            .crossfade(true)
            .build()
    }

    companion object {
        const val THUMBNAIL_CACHE_DIR = "video_thumbs"
        const val THUMBNAIL_CACHE_MAX_BYTES = 45L * 1024L * 1024L // 45 MB
    }
}
