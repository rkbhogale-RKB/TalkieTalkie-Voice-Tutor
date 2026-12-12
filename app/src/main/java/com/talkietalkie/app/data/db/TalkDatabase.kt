package com.talkietalkie.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [AttemptEntity::class, MistakeEntity::class],
    version = 1,
    exportSchema = true
)
abstract class TalkDatabase : RoomDatabase() {
    abstract fun talkDao(): TalkDao

    companion object {
        @Volatile
        private var INSTANCE: TalkDatabase? = null

        fun getInstance(context: Context): TalkDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TalkDatabase::class.java,
                    "talkietalkie.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
