package com.signalscope.app.data

import android.content.Context
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [SignalReading::class, SpeedTestRecord::class],
    version = 2,
    exportSchema = false
)
abstract class SignalDatabase : RoomDatabase() {
    abstract fun signalDao(): SignalDao
    abstract fun speedTestDao(): SpeedTestDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `speed_test_results` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`completedAtMs` INTEGER NOT NULL, " +
                        "`downloadMbps` REAL NOT NULL, " +
                        "`uploadMbps` REAL NOT NULL, " +
                        "`pingMs` REAL, " +
                        "`jitterMs` REAL, " +
                        "`failedHttpProbes` INTEGER NOT NULL, " +
                        "`latencyProbeCount` INTEGER NOT NULL, " +
                        "`connectionType` TEXT NOT NULL, " +
                        "`durationMs` INTEGER NOT NULL)"
                )
            }
        }

        @Volatile private var instance: SignalDatabase? = null

        fun get(context: Context): SignalDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SignalDatabase::class.java,
                    "signalscope.db"
                ).addMigrations(MIGRATION_1_2).build().also { instance = it }
            }
    }
}
