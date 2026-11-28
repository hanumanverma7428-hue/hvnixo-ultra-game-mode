package com.example.system

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.PresetReverb
import android.os.Build
import com.example.data.db.VoiceDspParams
import com.example.data.db.VoiceEffectPreset
import com.example.data.db.defaultVoiceDspParams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

data class VoiceStudioState(
    val isRecording: Boolean = false,
    val isQuick5SecRecording: Boolean = false,
    val quickRecordProgress: Float = 0f,
    val isPlaying: Boolean = false,
    val isPlayingOriginal: Boolean = false,
    val isLooping: Boolean = false,
    val isLiveMonitoring: Boolean = false,
    val hasRecordedSample: Boolean = false,
    val recordedDurationSec: Float = 0f,
    val micLevel: Float = 0f,
    val reverbHardwareSupported: Boolean = false,
    val statusMessage: String? = null
)

class VoiceChangerEngine {

    private val sampleRate = 16000
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(
        VoiceStudioState(reverbHardwareSupported = probeHardwareReverbSupport())
    )
    val state: StateFlow<VoiceStudioState> = _state.asStateFlow()

    @Volatile
    private var recordedSamples: ShortArray = ShortArray(0)

    @Volatile
    private var liveDspParams: VoiceDspParams = defaultVoiceDspParams(VoiceEffectPreset.ROBOT)

    @Volatile
    private var compareOriginalDuringPlayback: Boolean = false

    @Volatile
    private var loopPlayback: Boolean = false

    private var recordJob: Job? = null
    private var playJob: Job? = null
    private var liveMonitorJob: Job? = null

    fun updateLiveDspParams(params: VoiceDspParams) {
        liveDspParams = params
    }

    fun setLooping(loop: Boolean) {
        loopPlayback = loop
        _state.value = _state.value.copy(isLooping = loop)
    }

    fun setCompareOriginal(compareOriginal: Boolean) {
        compareOriginalDuringPlayback = compareOriginal
        if (_state.value.isPlaying) {
            _state.value = _state.value.copy(isPlayingOriginal = compareOriginal)
        }
    }

    fun startQuick5SecTest(onCompleteAutoPlay: Boolean = true): Boolean {
        return startRecordingInternal(maxSeconds = 5f, isQuickTest = true, autoPlayAfter = onCompleteAutoPlay)
    }

    fun startRecording(): Boolean {
        return startRecordingInternal(maxSeconds = 15f, isQuickTest = false, autoPlayAfter = false)
    }

    @SuppressLint("MissingPermission")
    private fun startRecordingInternal(
        maxSeconds: Float,
        isQuickTest: Boolean,
        autoPlayAfter: Boolean
    ): Boolean {
        stopLiveMonitor()
        stopPlayback()
        if (_state.value.isRecording) return false

        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        val recorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )
        }.getOrNull()

        if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { recorder?.release() }
            _state.value = _state.value.copy(
                isRecording = false,
                isQuick5SecRecording = false,
                statusMessage = "Microphone unavailable or permission missing"
            )
            return false
        }

        _state.value = _state.value.copy(
            isRecording = true,
            isQuick5SecRecording = isQuickTest,
            quickRecordProgress = 0f,
            micLevel = 0f,
            statusMessage = null
        )

        recordJob = scope.launch {
            val chunk = ShortArray(minBuf / 2)
            val collected = ByteArrayOutputStream()
            val maxSamples = (sampleRate * maxSeconds).roundToInt()
            var totalSamples = 0
            var completedNaturally = false

            try {
                recorder.startRecording()
                while (isActive && _state.value.isRecording && totalSamples < maxSamples) {
                    val read = recorder.read(chunk, 0, chunk.size)
                    if (read > 0) {
                        val toWrite = minOf(read, maxSamples - totalSamples)
                        var sumSq = 0.0
                        for (i in 0 until toWrite) {
                            val s = chunk[i].toInt()
                            sumSq += s * s
                            collected.write(s and 0xFF)
                            collected.write((s shr 8) and 0xFF)
                        }
                        totalSamples += toWrite
                        val rms = sqrt(sumSq / toWrite.coerceAtLeast(1)) / 32768.0
                        val normalized = (rms * 4.5).toFloat().coerceIn(0f, 1f)
                        _state.value = _state.value.copy(
                            micLevel = normalized,
                            recordedDurationSec = totalSamples.toFloat() / sampleRate,
                            quickRecordProgress = (totalSamples.toFloat() / maxSamples).coerceIn(0f, 1f)
                        )
                    }
                }
                if (totalSamples >= maxSamples) {
                    completedNaturally = true
                }
            } catch (_: Throwable) {
                _state.value = _state.value.copy(statusMessage = "Recording interrupted")
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
            }

            val bytes = collected.toByteArray()
            val out = ShortArray(bytes.size / 2)
            for (i in out.indices) {
                val lo = bytes[i * 2].toInt() and 0xFF
                val hi = bytes[i * 2 + 1].toInt()
                out[i] = ((hi shl 8) or lo).toShort()
            }
            recordedSamples = out
            _state.value = _state.value.copy(
                isRecording = false,
                isQuick5SecRecording = false,
                quickRecordProgress = if (completedNaturally) 1f else 0f,
                micLevel = 0f,
                hasRecordedSample = out.isNotEmpty(),
                recordedDurationSec = out.size.toFloat() / sampleRate
            )

            if (autoPlayAfter && out.isNotEmpty() && (completedNaturally || isQuickTest)) {
                playSample(params = liveDspParams, compareOriginal = false, loop = loopPlayback)
            }
        }
        return true
    }

    fun stopRecording() {
        _state.value = _state.value.copy(
            isRecording = false,
            isQuick5SecRecording = false
        )
    }

    fun stopPlayback() {
        playJob?.cancel()
        playJob = null
        _state.value = _state.value.copy(isPlaying = false, isPlayingOriginal = false)
    }

    fun playSample(
        params: VoiceDspParams = liveDspParams,
        compareOriginal: Boolean = false,
        loop: Boolean = loopPlayback
    ) {
        val source = recordedSamples
        if (source.isEmpty() || _state.value.isRecording) return

        stopLiveMonitor()
        stopPlayback()

        liveDspParams = params
        compareOriginalDuringPlayback = compareOriginal
        loopPlayback = loop

        _state.value = _state.value.copy(
            isPlaying = true,
            isPlayingOriginal = compareOriginal,
            isLooping = loop,
            statusMessage = null
        )

        playJob = scope.launch {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            val track = buildPlaybackTrack(minBuf)
            val processor = StreamingVoiceProcessor(sampleRate)
            val frameSize = 512
            val outFrame = ShortArray(frameSize)

            try {
                track?.play()
                do {
                    processor.reset()
                    var offset = 0
                    while (isActive && offset < source.size) {
                        val count = minOf(frameSize, source.size - offset)
                        val effectiveParams = if (compareOriginalDuringPlayback) {
                            defaultVoiceDspParams(VoiceEffectPreset.ORIGINAL)
                        } else {
                            liveDspParams
                        }
                        processor.processChunk(
                            input = source,
                            inputOffset = offset,
                            count = count,
                            output = outFrame,
                            params = effectiveParams
                        )
                        track?.write(outFrame, 0, count)
                        offset += count
                    }
                } while (isActive && loopPlayback)
            } catch (_: Throwable) {
                // Gracefully exit playback on cancellation or hardware reset
            } finally {
                runCatching { track?.stop() }
                runCatching { track?.release() }
                _state.value = _state.value.copy(isPlaying = false, isPlayingOriginal = false)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun startLiveMonitor(params: VoiceDspParams = liveDspParams): Boolean {
        if (_state.value.isLiveMonitoring) return true
        stopRecording()
        stopPlayback()
        liveDspParams = params

        val inMinBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(1024)

        val outMinBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(1024)

        val recorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                inMinBuf
            )
        }.getOrNull()

        val track = buildPlaybackTrack(outMinBuf)

        if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED ||
            track == null || track.state != AudioTrack.STATE_INITIALIZED
        ) {
            runCatching { recorder?.release() }
            runCatching { track?.release() }
            _state.value = _state.value.copy(
                isLiveMonitoring = false,
                statusMessage = "Live audio monitor unavailable on this device"
            )
            return false
        }

        _state.value = _state.value.copy(
            isLiveMonitoring = true,
            micLevel = 0f,
            statusMessage = null
        )

        liveMonitorJob = scope.launch {
            val frameSize = 256
            val inBuf = ShortArray(frameSize)
            val outBuf = ShortArray(frameSize)
            val processor = StreamingVoiceProcessor(sampleRate)

            try {
                recorder.startRecording()
                track.play()
                while (isActive && _state.value.isLiveMonitoring) {
                    val read = recorder.read(inBuf, 0, frameSize)
                    if (read > 0) {
                        var sumSq = 0.0
                        for (i in 0 until read) {
                            val s = inBuf[i].toDouble()
                            sumSq += s * s
                        }
                        val rms = sqrt(sumSq / read) / 32768.0
                        val level = (rms * 4.5).toFloat().coerceIn(0f, 1f)

                        processor.processChunk(
                            input = inBuf,
                            inputOffset = 0,
                            count = read,
                            output = outBuf,
                            params = liveDspParams
                        )
                        track.write(outBuf, 0, read)
                        _state.value = _state.value.copy(micLevel = level)
                    }
                }
            } catch (_: Throwable) {
                _state.value = _state.value.copy(statusMessage = "Live monitoring stopped")
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                runCatching { track.stop() }
                runCatching { track.release() }
                _state.value = _state.value.copy(isLiveMonitoring = false, micLevel = 0f)
            }
        }
        return true
    }

    fun stopLiveMonitor() {
        _state.value = _state.value.copy(isLiveMonitoring = false, micLevel = 0f)
        liveMonitorJob?.cancel()
        liveMonitorJob = null
    }

    fun release() {
        stopRecording()
        recordJob?.cancel()
        recordJob = null
        stopPlayback()
        stopLiveMonitor()
    }

    fun processBufferForTest(input: ShortArray, params: VoiceDspParams): ShortArray {
        if (input.isEmpty()) return ShortArray(0)
        val out = ShortArray(input.size)
        val processor = StreamingVoiceProcessor(sampleRate)
        val frameSize = 512
        var offset = 0
        val tempOut = ShortArray(frameSize)
        while (offset < input.size) {
            val count = minOf(frameSize, input.size - offset)
            processor.processChunk(input, offset, count, tempOut, params)
            System.arraycopy(tempOut, 0, out, offset, count)
            offset += count
        }
        return out
    }

    private fun buildPlaybackTrack(minBufBytes: Int): AudioTrack? {
        return runCatching {
            val builder = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBufBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            }
            builder.build()
        }.getOrNull()
    }

    private fun probeHardwareReverbSupport(): Boolean {
        return runCatching {
            val reverb = PresetReverb(0, 0)
            val supported = reverb.properties != null
            reverb.release()
            supported
        }.getOrDefault(false)
    }

    /**
     * Stateful real-time streaming DSP pipeline:
     * 1. Dual-tap circular ring-buffer pitch shifter (zero time drift)
     * 2. Formant/timbre single-pole tone shaping (bright/warm)
     * 3. Preset modulation (Robot carrier + metallic comb, Alien dual FM, Cartoon vibrato)
     * 4. Echo feedback delay buffer
     * 5. 4-comb + 2-allpass Schroeder reverb tank
     * 6. Wet/Dry blend + soft limiter
     */
    private class StreamingVoiceProcessor(private val sampleRate: Int) {
        // Dual-tap ring buffer for smooth real-time pitch shifting
        private val pitchBufSize = 2048
        private val pitchMask = pitchBufSize - 1
        private val pitchBuf = FloatArray(pitchBufSize)
        private var pitchWritePos = 0
        private var tapPhase = 0f
        private val pitchWindow = 960f

        // Tone/timbre filter state
        private var lpState = 0f
        private var hpPrevIn = 0f
        private var hpState = 0f

        // Modulation oscillator & metallic comb
        private var modPhase1 = 0.0
        private var modPhase2 = 0.0
        private val metallicDelayLen = (sampleRate * 0.007f).toInt().coerceAtLeast(32)
        private val metallicBuf = FloatArray(metallicDelayLen)
        private var metallicIdx = 0

        // Echo delay line (220ms)
        private val echoLen = ((sampleRate * 220) / 1000).coerceAtLeast(64)
        private val echoBuf = FloatArray(echoLen)
        private var echoIdx = 0

        // Schroeder reverb: 4 parallel damped combs + 2 series allpass diffusers
        private val combLengths = intArrayOf(
            (sampleRate * 0.0297f).toInt().coerceAtLeast(32),
            (sampleRate * 0.0371f).toInt().coerceAtLeast(32),
            (sampleRate * 0.0411f).toInt().coerceAtLeast(32),
            (sampleRate * 0.0437f).toInt().coerceAtLeast(32)
        )
        private val combBufs = Array(4) { FloatArray(combLengths[it]) }
        private val combIndices = IntArray(4)
        private val combDampStates = FloatArray(4)

        private val apLengths = intArrayOf(
            (sampleRate * 0.0050f).toInt().coerceAtLeast(16),
            (sampleRate * 0.0017f).toInt().coerceAtLeast(8)
        )
        private val apBufs = Array(2) { FloatArray(apLengths[it]) }
        private val apIndices = IntArray(2)

        fun reset() {
            pitchBuf.fill(0f)
            pitchWritePos = 0
            tapPhase = 0f
            lpState = 0f
            hpPrevIn = 0f
            hpState = 0f
            modPhase1 = 0.0
            modPhase2 = 0.0
            metallicBuf.fill(0f)
            metallicIdx = 0
            echoBuf.fill(0f)
            echoIdx = 0
            combBufs.forEach { it.fill(0f) }
            combIndices.fill(0)
            combDampStates.fill(0f)
            apBufs.forEach { it.fill(0f) }
            apIndices.fill(0)
        }

        fun processChunk(
            input: ShortArray,
            inputOffset: Int,
            count: Int,
            output: ShortArray,
            params: VoiceDspParams
        ) {
            if (params.preset == VoiceEffectPreset.ORIGINAL ||
                (params.wetDryMix <= 0.01f && params.intensity <= 0.01f)
            ) {
                for (i in 0 until count) {
                    output[i] = input[inputOffset + i]
                }
                return
            }

            val intensity = params.intensity.coerceIn(0f, 1f)
            val wetDry = params.wetDryMix.coerceIn(0f, 1f)
            val effectiveSemitones = (params.pitchSemitones * (0.35f + 0.65f * intensity)).coerceIn(-12f, 12f)
            val pitchRatio = 2.0.pow(effectiveSemitones / 12.0).toFloat().coerceIn(0.5f, 2.0f)
            val modAmount = (params.modulation * intensity).coerceIn(0f, 1f)
            val echoMix = (params.echoMix * intensity).coerceIn(0f, 0.85f)
            val reverbMix = (params.reverbMix * intensity).coerceIn(0f, 0.85f)

            for (i in 0 until count) {
                val dry = input[inputOffset + i] / 32768f

                // 1. Real-time Dual-Tap Pitch Shifter
                pitchBuf[pitchWritePos] = dry
                var pitched = dry
                if (abs(pitchRatio - 1f) > 0.015f) {
                    val phaseRate = (1f - pitchRatio) / pitchWindow
                    tapPhase += phaseRate
                    if (tapPhase >= 1f) tapPhase -= 1f
                    if (tapPhase < 0f) tapPhase += 1f

                    val phase2 = (tapPhase + 0.5f).let { if (it >= 1f) it - 1f else it }
                    val delay1 = tapPhase * pitchWindow
                    val delay2 = phase2 * pitchWindow

                    val sample1 = readInterpolated(delay1)
                    val sample2 = readInterpolated(delay2)
                    val weight1 = 1f - abs(2f * tapPhase - 1f)
                    val weight2 = 1f - weight1
                    pitched = sample1 * weight1 + sample2 * weight2
                }
                pitchWritePos = (pitchWritePos + 1) and pitchMask

                // 2. Timbre / Formant EQ Contour per preset
                var shaped = pitched
                when (params.preset) {
                    VoiceEffectPreset.CHILD, VoiceEffectPreset.HELIUM, VoiceEffectPreset.CARTOON -> {
                        val hp = 0.86f * (hpState + pitched - hpPrevIn)
                        hpPrevIn = pitched
                        hpState = hp
                        shaped = pitched * 0.72f + hp * 0.45f
                    }
                    VoiceEffectPreset.FEMALE -> {
                        val hp = 0.82f * (hpState + pitched - hpPrevIn)
                        hpPrevIn = pitched
                        hpState = hp
                        shaped = pitched * 0.80f + hp * 0.30f
                    }
                    VoiceEffectPreset.MALE, VoiceEffectPreset.DEEP -> {
                        lpState += 0.24f * (pitched - lpState)
                        shaped = pitched * 0.65f + lpState * 0.55f
                    }
                    else -> Unit
                }

                // 3. Modulation Stage (Robot, Alien, Cartoon vibrato)
                var modulated = shaped
                if (modAmount > 0.02f) {
                    when (params.preset) {
                        VoiceEffectPreset.ROBOT -> {
                            val freq = 42.0 + modAmount * 46.0
                            modPhase1 = (modPhase1 + 2.0 * PI * freq / sampleRate) % (2.0 * PI)
                            val carrier = sin(modPhase1).toFloat()
                            val ring = shaped * (1f - 0.55f * modAmount + 0.55f * modAmount * carrier)
                            val prevMetal = metallicBuf[metallicIdx]
                            val comb = ring + 0.42f * modAmount * prevMetal
                            metallicBuf[metallicIdx] = comb.coerceIn(-1f, 1f)
                            metallicIdx = (metallicIdx + 1) % metallicDelayLen
                            val levels = (48f - 28f * modAmount).coerceAtLeast(12f)
                            modulated = (comb * levels).roundToInt() / levels
                        }
                        VoiceEffectPreset.ALIEN -> {
                            modPhase1 = (modPhase1 + 2.0 * PI * (24.0 + modAmount * 22.0) / sampleRate) % (2.0 * PI)
                            modPhase2 = (modPhase2 + 2.0 * PI * 61.0 / sampleRate) % (2.0 * PI)
                            val dual = 0.6f * sin(modPhase1).toFloat() + 0.4f * sin(modPhase2).toFloat()
                            val prevMetal = metallicBuf[metallicIdx]
                            val warped = shaped * (1f - 0.6f * modAmount + 0.6f * modAmount * dual) +
                                0.35f * modAmount * prevMetal
                            metallicBuf[metallicIdx] = warped.coerceIn(-1f, 1f)
                            metallicIdx = (metallicIdx + 1) % metallicDelayLen
                            modulated = warped
                        }
                        else -> {
                            // Playful vibrato/tremolo modulation for Cartoon/Child/Helium/Custom
                            val vibFreq = if (params.preset == VoiceEffectPreset.CARTOON) 9.5 else 6.5
                            modPhase1 = (modPhase1 + 2.0 * PI * vibFreq / sampleRate) % (2.0 * PI)
                            val lfo = sin(modPhase1).toFloat()
                            modulated = shaped * (1f - 0.25f * modAmount + 0.25f * modAmount * lfo)
                        }
                    }
                }

                // 4. Echo Delay Line
                var withEcho = modulated
                if (echoMix > 0.01f) {
                    val delayed = echoBuf[echoIdx]
                    val feedback = (0.38f * echoMix).coerceIn(0f, 0.55f)
                    echoBuf[echoIdx] = (modulated + delayed * feedback).coerceIn(-1f, 1f)
                    echoIdx = (echoIdx + 1) % echoLen
                    withEcho = modulated + delayed * echoMix * 0.72f
                }

                // 5. Schroeder Multi-Tap Reverb Tank
                var withReverb = withEcho
                if (reverbMix > 0.01f) {
                    var revSum = 0f
                    val fb = 0.68f + reverbMix * 0.14f
                    val damp = 0.28f
                    for (c in 0 until 4) {
                        val idx = combIndices[c]
                        val buf = combBufs[c]
                        val outC = buf[idx]
                        combDampStates[c] = outC * (1f - damp) + combDampStates[c] * damp
                        buf[idx] = (withEcho + combDampStates[c] * fb).coerceIn(-1f, 1f)
                        combIndices[c] = (idx + 1) % combLengths[c]
                        revSum += outC
                    }
                    var diffused = revSum * 0.25f
                    for (a in 0 until 2) {
                        val idx = apIndices[a]
                        val buf = apBufs[a]
                        val bufOut = buf[idx]
                        val inputVal = diffused
                        buf[idx] = (inputVal + bufOut * 0.5f).coerceIn(-1f, 1f)
                        apIndices[a] = (idx + 1) % apLengths[a]
                        diffused = bufOut - inputVal * 0.5f
                    }
                    withReverb = withEcho * (1f - reverbMix * 0.28f) + diffused * reverbMix * 0.90f
                }

                // 6. Wet/Dry Mix & Soft Clipping Limiter
                val mixed = dry * (1f - wetDry) + withReverb * wetDry
                val limited = tanh(mixed.toDouble() * 1.1).toFloat().coerceIn(-0.98f, 0.98f)
                output[i] = (limited * 32767f).roundToInt().coerceIn(-32768, 32767).toShort()
            }
        }

        private fun readInterpolated(delaySamples: Float): Float {
            val readFloat = pitchWritePos - delaySamples
            val wrapped = if (readFloat < 0f) readFloat + pitchBufSize else readFloat
            val idx0 = wrapped.toInt() and pitchMask
            val idx1 = (idx0 + 1) and pitchMask
            val frac = wrapped - wrapped.toInt()
            return pitchBuf[idx0] * (1f - frac) + pitchBuf[idx1] * frac
        }
    }
}
