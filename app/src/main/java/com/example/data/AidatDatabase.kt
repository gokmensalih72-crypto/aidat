package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BuildingSettingsEntity::class,
        YearConfigEntity::class,
        ApartmentEntity::class,
        TransactionEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AidatDatabase : RoomDatabase() {
    abstract fun aidatDao(): AidatDao

    companion object {
        @Volatile
        private var INSTANCE: AidatDatabase? = null

        fun getInstance(context: Context): AidatDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AidatDatabase::class.java,
                    "aidat_takip.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
