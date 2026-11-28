package com.example.data.repo

import com.example.data.db.CallExceptionEntity
import com.example.data.db.CustomVoicePresetEntity
import com.example.data.db.GameProfileEntity
import com.example.data.db.HvnixoDao
import com.example.data.db.SessionLogEntity
import com.example.data.db.VoiceDspParams
import com.example.data.prefs.GlobalSettingsState
import com.example.data.prefs.HvnixoPreferences
import com.example.data.prefs.SystemRestoreSnapshot
import kotlinx.coroutines.flow.Flow

class HvnixoRepository(
    private val dao: HvnixoDao,
    private val preferences: HvnixoPreferences
) {
    val settingsFlow: Flow<GlobalSettingsState> = preferences.settingsFlow
    val gameProfilesFlow: Flow<List<GameProfileEntity>> = dao.observeGameProfiles()
    val customVoicePresetsFlow: Flow<List<CustomVoicePresetEntity>> = dao.observeCustomVoicePresets()
    val callExceptionsFlow: Flow<List<CallExceptionEntity>> = dao.observeCallExceptions()
    val recentSessionsFlow: Flow<List<SessionLogEntity>> = dao.observeRecentSessions()

    fun observeGameProfile(packageName: String): Flow<GameProfileEntity?> =
        dao.observeGameProfile(packageName)

    suspend fun getSettingsOnce(): GlobalSettingsState = preferences.getSettingsOnce()

    suspend fun setOnboardingCompleted(completed: Boolean) =
        preferences.setOnboardingCompleted(completed)

    suspend fun updateSettings(transform: (GlobalSettingsState) -> GlobalSettingsState) =
        preferences.updateSettings(transform)

    suspend fun getGameProfileOnce(packageName: String): GameProfileEntity? =
        dao.getGameProfileOnce(packageName)

    suspend fun getAllGameProfilesOnce(): List<GameProfileEntity> =
        dao.getAllGameProfilesOnce()

    suspend fun insertGameProfileIfAbsent(profile: GameProfileEntity) {
        dao.insertGameProfileIfAbsent(profile)
    }

    suspend fun upsertGameProfile(profile: GameProfileEntity) {
        dao.upsertGameProfile(profile)
    }

    suspend fun deleteGameProfile(packageName: String) {
        dao.deleteGameProfile(packageName)
    }

    suspend fun saveCustomVoicePreset(name: String, params: VoiceDspParams): Long {
        val cleanName = name.trim().ifEmpty { "Custom Preset" }
        return dao.insertCustomVoicePreset(
            CustomVoicePresetEntity(
                name = cleanName,
                basePreset = params.preset,
                intensity = params.intensity,
                pitchSemitones = params.pitchSemitones,
                echoMix = params.echoMix,
                reverbMix = params.reverbMix,
                modulation = params.modulation,
                wetDryMix = params.wetDryMix
            )
        )
    }

    suspend fun renameCustomVoicePreset(preset: CustomVoicePresetEntity, newName: String) {
        val cleanName = newName.trim()
        if (cleanName.isNotEmpty()) {
            dao.updateCustomVoicePreset(preset.copy(name = cleanName))
        }
    }

    suspend fun deleteCustomVoicePreset(id: Long) {
        dao.deleteCustomVoicePreset(id)
    }

    suspend fun addCallException(contactName: String, phoneNumber: String, allowRepeat: Boolean) {
        dao.insertCallException(
            CallExceptionEntity(
                contactName = contactName.trim(),
                phoneNumber = phoneNumber.trim(),
                allowRepeatCallers = allowRepeat
            )
        )
    }

    suspend fun removeCallException(id: Long) {
        dao.deleteCallException(id)
    }

    suspend fun recordSessionLog(log: SessionLogEntity) {
        dao.insertSessionLog(log)
    }

    suspend fun saveSystemRestoreSnapshot(snapshot: SystemRestoreSnapshot) =
        preferences.saveSystemRestoreSnapshot(snapshot)

    suspend fun getSystemRestoreSnapshot(): SystemRestoreSnapshot =
        preferences.getSystemRestoreSnapshot()

    suspend fun clearSystemRestoreSnapshot() =
        preferences.clearSystemRestoreSnapshot()

    suspend fun resetAllSettings() {
        preferences.resetAllKeepingOnboarding()
        dao.clearAllCustomVoicePresets()
        dao.clearAllCallExceptions()
        dao.clearAllSessionLogs()
    }
}
