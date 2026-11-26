package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CompanyEntity::class,
        LineEntity::class,
        StationEntity::class,
        LineStationEntity::class,
        RouteSegmentEntity::class,
        TrainCatalogEntity::class,
        AiTriviaCacheEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class KyushuRailDatabase : RoomDatabase() {
    abstract fun kyushuRailDao(): KyushuRailDao

    companion object {
        @Volatile
        private var INSTANCE: KyushuRailDatabase? = null

        fun getInstance(context: Context): KyushuRailDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KyushuRailDatabase::class.java,
                    "kyushu_rail_official_n02_s12.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { INSTANCE = it }
            }
        }
    }
}
