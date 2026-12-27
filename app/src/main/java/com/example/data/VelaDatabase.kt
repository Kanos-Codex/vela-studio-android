package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ChatThreadEntity::class,
        ChatMessageEntity::class,
        MediaAssetEntity::class,
        AudioClipEntity::class,
        TranscriptEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class VelaDatabase : RoomDatabase() {
    abstract fun studioDao(): StudioDao

    companion object {
        @Volatile
        private var INSTANCE: VelaDatabase? = null

        fun getInstance(context: Context): VelaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VelaDatabase::class.java,
                    "vela_studio.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
