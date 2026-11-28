package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface HvnixoDao {
    @Query("SELECT * FROM game_profiles ORDER BY isPinned DESC, lastPlayedAt DESC, displayName ASC")
    fun observeGameProfiles(): Flow<List<GameProfileEntity>>

    @Query("SELECT * FROM game_profiles")
    suspend fun getAllGameProfilesOnce(): List<GameProfileEntity>

    @Query("SELECT * FROM game_profiles WHERE packageName = :packageName LIMIT 1")
    fun observeGameProfile(packageName: String): Flow<GameProfileEntity?>

    @Query("SELECT * FROM game_profiles WHERE packageName = :packageName LIMIT 1")
    suspend fun getGameProfileOnce(packageName: String): GameProfileEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGameProfileIfAbsent(profile: GameProfileEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGameProfile(profile: GameProfileEntity)

    @Update
    suspend fun updateGameProfile(profile: GameProfileEntity)

    @Query("DELETE FROM game_profiles WHERE packageName = :packageName")
    suspend fun deleteGameProfile(packageName: String)

    @Query("SELECT * FROM custom_voice_presets ORDER BY createdAt DESC")
    fun observeCustomVoicePresets(): Flow<List<CustomVoicePresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomVoicePreset(preset: CustomVoicePresetEntity): Long

    @Update
    suspend fun updateCustomVoicePreset(preset: CustomVoicePresetEntity)

    @Query("DELETE FROM custom_voice_presets WHERE id = :id")
    suspend fun deleteCustomVoicePreset(id: Long)

    @Query("DELETE FROM custom_voice_presets")
    suspend fun clearAllCustomVoicePresets()

    @Query("SELECT * FROM call_exceptions ORDER BY createdAt DESC")
    fun observeCallExceptions(): Flow<List<CallExceptionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCallException(exception: CallExceptionEntity)

    @Query("DELETE FROM call_exceptions WHERE id = :id")
    suspend fun deleteCallException(id: Long)

    @Query("SELECT * FROM session_logs ORDER BY startedAt DESC LIMIT 25")
    fun observeRecentSessions(): Flow<List<SessionLogEntity>>

    @Insert
    suspend fun insertSessionLog(log: SessionLogEntity)

    @Query("DELETE FROM game_profiles")
    suspend fun clearAllGameProfiles()

    @Query("DELETE FROM call_exceptions")
    suspend fun clearAllCallExceptions()

    @Query("DELETE FROM session_logs")
    suspend fun clearAllSessionLogs()
}
