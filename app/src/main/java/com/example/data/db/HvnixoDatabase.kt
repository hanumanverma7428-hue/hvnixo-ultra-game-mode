package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        GameProfileEntity::class,
        CustomVoicePresetEntity::class,
        CallExceptionEntity::class,
        SessionLogEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class HvnixoDatabase : RoomDatabase() {
    abstract fun hvnixoDao(): HvnixoDao

    companion object {
        @Volatile
        private var INSTANCE: HvnixoDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS custom_voice_presets (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        basePreset TEXT NOT NULL,
                        intensity REAL NOT NULL,
                        pitchSemitones REAL NOT NULL,
                        echoMix REAL NOT NULL,
                        reverbMix REAL NOT NULL,
                        modulation REAL NOT NULL,
                        wetDryMix REAL NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("ALTER TABLE game_profiles ADD COLUMN voicePreset TEXT NOT NULL DEFAULT 'ORIGINAL'")
                db.execSQL("ALTER TABLE game_profiles ADD COLUMN voiceIntensity REAL NOT NULL DEFAULT 0.80")
                db.execSQL("ALTER TABLE game_profiles ADD COLUMN voicePitchSemitones REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE game_profiles ADD COLUMN voiceEchoMix REAL NOT NULL DEFAULT 0.15")
                db.execSQL("ALTER TABLE game_profiles ADD COLUMN voiceReverbMix REAL NOT NULL DEFAULT 0.15")
                db.execSQL("ALTER TABLE game_profiles ADD COLUMN voiceModulation REAL NOT NULL DEFAULT 0.30")
                db.execSQL("ALTER TABLE game_profiles ADD COLUMN voiceWetDryMix REAL NOT NULL DEFAULT 0.90")
            }
        }

        fun getInstance(context: Context): HvnixoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    HvnixoDatabase::class.java,
                    "hvnixo_game_mode.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
