package com.example.system

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import com.example.data.db.SoundProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

data class AudioFxCapabilityState(
    val bassBoostSupported: Boolean = true,
    val equalizerSupported: Boolean = true,
    val virtualizerSupported: Boolean = true,
    val isPreviewPlaying: Boolean = false
)

class AudioEnhancerManager {

    private val scope = CoroutineScope(Dispatchers.IO)
    private var previewJob: Job? = null

    private val _state = MutableStateFlow(AudioFxCapabilityState())
    val state: StateFlow<AudioFxCapabilityState> = _state.asStateFlow()

    fun playGamingAudioPreview(
        profile: SoundProfile,
        bassLevel: Float,
        trebleLevel: Float,
        headphoneSpatial: Boolean
    ) {
        previewJob?.cancel()
        _state.value = _state.value.copy(isPreviewPlaying = true)

        previewJob = scope.launch {
            val sampleRate = 44100
            val durationSec = 2.0f
            val totalSamples = (sampleRate * durationSec).toInt()
            val pcm = ShortArray(totalSamples)

            // Generate a clean multi-layered gaming sound cue (deep bass thump + crisp directional footstep/radar pings)
            for (i in 0 until totalSamples) {
                val t = i.toFloat() / sampleRate
                // 3 crisp footsteps/pings at 0.2s, 0.7s, 1.2s + deep synth bass pulse
                val subEnv = exp(-t * 2.5f)
                val subTone = sin(2.0 * PI * 78.0 * t).toFloat() * subEnv * 0.55f

                val step1 = if (t in 0.20f..0.38f) exp(-(t - 0.20f) * 28f) * sin(2.0 * PI * 2200.0 * t).toFloat() else 0f
                val step2 = if (t in 0.70f..0.88f) exp(-(t - 0.70f) * 28f) * sin(2.0 * PI * 3100.0 * t).toFloat() else 0f
                val step3 = if (t in 1.20f..1.45f) exp(-(t - 1.20f) * 20f) * sin(2.0 * PI * 4200.0 * t).toFloat() else 0f

                val mixed = (subTone + (step1 + step2 + step3) * 0.45f).coerceIn(-0.95f, 0.95f)
                pcm[i] = (mixed * 30000f).roundToInt().toShort()
            }

            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            var bassBoost: BassBoost? = null
            var equalizer: Equalizer? = null
            var virtualizer: Virtualizer? = null

            runCatching {
                val sessionId = track.audioSessionId

                bassBoost = runCatching {
                    BassBoost(0, sessionId).apply {
                        val effectiveBass = when (profile) {
                            SoundProfile.BASS_BOOST -> (bassLevel.coerceAtLeast(0.75f))
                            SoundProfile.FPS_FOOTSTEPS -> (bassLevel * 0.6f)
                            else -> bassLevel
                        }
                        if (strengthSupported) {
                            setStrength((effectiveBass.coerceIn(0f, 1f) * 1000f).toInt().toShort())
                        }
                        enabled = true
                    }
                }.getOrNull()

                equalizer = runCatching {
                    Equalizer(0, sessionId).apply {
                        val bands = numberOfBands.toInt()
                        val minLevel = bandLevelRange[0]
                        val maxLevel = bandLevelRange[1]
                        for (b in 0 until bands) {
                            val centerKhz = getCenterFreq(b.toShort()) / 1_000_000f
                            val normGain = when {
                                centerKhz < 0.3f -> (bassLevel - 0.3f) * 0.9f
                                centerKhz > 1.8f -> {
                                    val boost = if (profile == SoundProfile.FPS_FOOTSTEPS) 0.45f else 0f
                                    ((trebleLevel - 0.3f) + boost).coerceIn(-0.8f, 1f)
                                }
                                else -> if (profile == SoundProfile.ESPORTS_VOICE) 0.45f else 0.05f
                            }
                            val target = (normGain * (maxLevel - minLevel) * 0.5f)
                                .toInt()
                                .coerceIn(minLevel.toInt(), maxLevel.toInt())
                                .toShort()
                            setBandLevel(b.toShort(), target)
                        }
                        enabled = true
                    }
                }.getOrNull()

                virtualizer = runCatching {
                    Virtualizer(0, sessionId).apply {
                        if (strengthSupported) {
                            setStrength(if (headphoneSpatial) 820 else 0)
                        }
                        enabled = headphoneSpatial
                    }
                }.getOrNull()

                _state.value = _state.value.copy(
                    bassBoostSupported = bassBoost != null,
                    equalizerSupported = equalizer != null,
                    virtualizerSupported = virtualizer != null
                )

                track.play()
                var offset = 0
                val chunk = 2048
                while (isActive && offset < pcm.size) {
                    val count = minOf(chunk, pcm.size - offset)
                    track.write(pcm, offset, count)
                    offset += count
                }
                track.stop()
            }

            runCatching { bassBoost?.release() }
            runCatching { equalizer?.release() }
            runCatching { virtualizer?.release() }
            runCatching { track.release() }
            _state.value = _state.value.copy(isPreviewPlaying = false)
        }
    }

    fun stopPreview() {
        previewJob?.cancel()
        previewJob = null
        _state.value = _state.value.copy(isPreviewPlaying = false)
    }

    fun release() {
        stopPreview()
    }
}
