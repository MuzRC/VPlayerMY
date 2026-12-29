package com.muzrc.vplayermy.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.muzrc.vplayermy.data.local.dao.HiddenFolderDao
import com.muzrc.vplayermy.data.local.dao.VideoProgressDao
import com.muzrc.vplayermy.data.local.entity.HiddenFolderEntity
import com.muzrc.vplayermy.data.local.entity.VideoProgressEntity

@Database(
    entities = [
        VideoProgressEntity::class,
        HiddenFolderEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class VPlayerDatabase : RoomDatabase() {

    abstract fun videoProgressDao(): VideoProgressDao
    abstract fun hiddenFolderDao(): HiddenFolderDao

    companion object {
        private const val DB_NAME = "vplayermy.db"

        @Volatile
        private var INSTANCE: VPlayerDatabase? = null

        fun getInstance(context: Context): VPlayerDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VPlayerDatabase::class.java,
                    DB_NAME
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
