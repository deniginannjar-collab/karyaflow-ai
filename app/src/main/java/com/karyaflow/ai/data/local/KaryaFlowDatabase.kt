package com.karyaflow.ai.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.karyaflow.ai.data.local.dao.AnalyticsInsightDao
import com.karyaflow.ai.data.local.dao.ContentProjectDao
import com.karyaflow.ai.data.local.entity.AnalyticsInsightEntity
import com.karyaflow.ai.data.local.entity.ContentProjectEntity

@Database(
    entities = [
        ContentProjectEntity::class,
        AnalyticsInsightEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class KaryaFlowDatabase : RoomDatabase() {
    abstract fun contentProjectDao(): ContentProjectDao
    abstract fun analyticsInsightDao(): AnalyticsInsightDao

    companion object {
        @Volatile
        private var INSTANCE: KaryaFlowDatabase? = null

        fun getInstance(context: Context): KaryaFlowDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KaryaFlowDatabase::class.java,
                    "karyaflow_ai.db"
                ).fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
