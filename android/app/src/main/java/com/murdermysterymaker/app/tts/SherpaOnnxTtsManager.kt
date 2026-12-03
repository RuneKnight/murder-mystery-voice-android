package com.murdermysterymaker.app.tts

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.k2fsa.sherpa.onnx.GenerationConfig
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsSupertonicModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max
import kotlin.math.min

data class SpeakResult(
    val engine: String,
    val modelId: String,
    val speakerId: Int,
    val sampleRate: Int,
    val durationMs: Int,
    val latencyMs: Long,
    val quality: String = "balanced",
    val dspProfile: String = "neutral",
    val segmentCount: Int = 1,
)

class SherpaOnnxTtsManager(private val context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val modelsRoot: File = File(context.filesDir, "ondevice_tts_models").apply { mkdirs() }
    private val ambientEngine = AmbientSoundEngine()

    private val engineLock = Any()
    private var loadedModelId: String? = null
    private var offlineTts: OfflineTts? = null

    @Volatile
    private var activeAudioTrack: AudioTrack? = null
    private val stopRequested = AtomicBoolean(false)

    @Volatile
    private var systemTtsReady: Boolean = false
    private var systemTts: TextToSpeech? = null

    init {
        initSystemTts()
    }

    private fun initSystemTts() {
        systemTts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val res = systemTts?.setLanguage(Locale.KOREAN)
                systemTtsReady =
                    res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
            } else {
                systemTtsReady = false
            }
        }
    }

    fun isSystemTtsReady(): Boolean = systemTtsReady

    fun getAmbientPreset(): String = ambientEngine.getCurrentPreset()

    fun getAmbientVolume(): Float = ambientEngine.getBaseVolume()

    fun setAmbient(preset: String, volume: Float? = null) {
        ambientEngine.setAmbient(preset, volume)
    }

    fun playSfx(sfxId: String): Int = ambientEngine.playSfx(sfxId)

    fun getSavedServerUrl(): String = prefs.getString(KEY_SERVER_URL, "") ?: ""

    fun saveServerUrl(url: String) {
        prefs.edit().putString(KEY_SERVER_URL, url.trim()).apply()
    }

    fun getActiveModelId(): String {
        val saved = prefs.getString(KEY_ACTIVE_MODEL, null)
        if (saved != null && isModelInstalled(saved)) {
            return saved
        }
        val firstInstalled = OnDeviceModelCatalog.models.firstOrNull { isModelInstalled(it.id) }
        return firstInstalled?.id ?: OnDeviceModelCatalog.SUPERTONIC_3_ID
    }

    fun setActiveModelId(modelId: String) {
        val spec = OnDeviceModelCatalog.findById(modelId)
            ?: throw IllegalArgumentException("알 수 없는 모델 ID입니다: $modelId")
        if (!isModelInstalled(spec.id)) {
            throw IllegalStateException("모델이 아직 설치되지 않았습니다: ${spec.displayName}")
        }
        prefs.edit().putString(KEY_ACTIVE_MODEL, spec.id).apply()
        synchronized(engineLock) {
            if (loadedModelId != spec.id) {
                releaseOfflineTtsLocked()
            }
        }
    }

    private fun resolveModelDir(spec: OnDeviceModelSpec): File {
        val direct = File(modelsRoot, spec.extractedFolderName)
        if (direct.exists() && direct.isDirectory) return direct
        val nested = File(File(modelsRoot, spec.id), spec.extractedFolderName)
        if (nested.exists() && nested.isDirectory) return nested
        return File(modelsRoot, spec.id)
    }

    fun isModelInstalled(modelId: String): Boolean {
        val spec = OnDeviceModelCatalog.findById(modelId) ?: return false
        val dir = resolveModelDir(spec)
        if (!dir.exists() || !dir.isDirectory) return false
        val hasRequired = spec.requiredFiles.all { File(dir, it).exists() }
        if (!hasRequired) return false
        return if (spec.modelType == OnDeviceModelType.VITS) {
            dir.listFiles()?.any { it.isFile && it.name.endsWith(".onnx") } == true
        } else {
            true
        }
    }

    suspend fun downloadAndInstallModel(
        modelId: String,
        onProgress: (percent: Int, message: String) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val spec = OnDeviceModelCatalog.findById(modelId)
            ?: throw IllegalArgumentException("알 수 없는 모델 ID입니다: $modelId")

        val tempArchive = File(context.cacheDir, "${spec.id}.tar.bz2.part")
        val targetStageDir = File(modelsRoot, "${spec.id}_staging")
        val finalBaseDir = File(modelsRoot, spec.id)

        try {
            if (tempArchive.exists()) tempArchive.delete()
            if (targetStageDir.exists()) targetStageDir.deleteRecursively()
            targetStageDir.mkdirs()

            onProgress(1, "${spec.displayName} 다운로드 연결 중...")
            val conn = (URL(spec.archiveUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 20_000
                readTimeout = 60_000
                requestMethod = "GET"
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("모델 다운로드 실패 (HTTP $code)")
            }

            val totalBytes = conn.contentLengthLong.coerceAtLeast(spec.sizeMb.toLong() * 1024L * 1024L)
            var downloaded = 0L
            var lastReportedPct = 1

            conn.inputStream.use { input ->
                FileOutputStream(tempArchive).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        // Reserve 0..80% for download, 80..100% for extraction
                        val pct = ((downloaded * 80L) / max(totalBytes, 1L)).toInt().coerceIn(2, 80)
                        if (pct >= lastReportedPct + 2) {
                            lastReportedPct = pct
                            val mbDone = downloaded / (1024 * 1024)
                            val mbTotal = totalBytes / (1024 * 1024)
                            onProgress(pct, "다운로드 중... ${mbDone}MB / ${mbTotal}MB")
                        }
                    }
                }
            }
            conn.disconnect()

            onProgress(84, "ONNX 모델 압축 해제 중 (잠시만 기다려 주세요)...")
            extractTarBz2Safely(tempArchive, targetStageDir)

            if (finalBaseDir.exists()) {
                finalBaseDir.deleteRecursively()
            }
            if (!targetStageDir.renameTo(finalBaseDir)) {
                targetStageDir.copyRecursively(finalBaseDir, overwrite = true)
                targetStageDir.deleteRecursively()
            }

            if (!isModelInstalled(spec.id)) {
                throw IllegalStateException("압축 해제 후 필수 ONNX 모델 파일을 찾지 못했습니다.")
            }

            prefs.edit().putString(KEY_ACTIVE_MODEL, spec.id).apply()
            synchronized(engineLock) {
                releaseOfflineTtsLocked()
            }
            onProgress(100, "설치 완료! 오프라인 온디바이스 음성 준비됨")
        } finally {
            if (tempArchive.exists()) tempArchive.delete()
            if (targetStageDir.exists()) targetStageDir.deleteRecursively()
        }
    }

    private fun extractTarBz2Safely(archive: File, destDir: File) {
        val canonicalDest = destDir.canonicalPath + File.separator
        BufferedInputStream(FileInputStream(archive)).use { fileIn ->
            BZip2CompressorInputStream(fileIn).use { bzIn ->
                TarArchiveInputStream(bzIn).use { tarIn ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val entry = tarIn.nextEntry ?: break
                        val outFile = File(destDir, entry.name)
                        val canonicalOut = outFile.canonicalPath
                        if (!canonicalOut.startsWith(canonicalDest)) {
                            throw SecurityException("잘못된 아카이브 경로가 감지되었습니다: ${entry.name}")
                        }
                        if (entry.isDirectory) {
                            outFile.mkdirs()
                        } else {
                            outFile.parentFile?.mkdirs()
                            FileOutputStream(outFile).use { out ->
                                while (true) {
                                    val len = tarIn.read(buffer)
                                    if (len < 0) break
                                    out.write(buffer, 0, len)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    fun deleteModel(modelId: String) {
        val spec = OnDeviceModelCatalog.findById(modelId)
            ?: throw IllegalArgumentException("알 수 없는 모델 ID입니다: $modelId")
        synchronized(engineLock) {
            if (loadedModelId == spec.id) {
                releaseOfflineTtsLocked()
            }
        }
        File(modelsRoot, spec.id).deleteRecursively()
        File(modelsRoot, spec.extractedFolderName).deleteRecursively()
    }

    private fun ensureOfflineTtsLocked(spec: OnDeviceModelSpec): OfflineTts {
        val current = offlineTts
        if (current != null && loadedModelId == spec.id) {
            return current
        }
        releaseOfflineTtsLocked()

        val dir = resolveModelDir(spec)
        val threads = max(2, min(4, Runtime.getRuntime().availableProcessors() / 2))

        val modelConfig = when (spec.modelType) {
            OnDeviceModelType.SUPERTONIC -> OfflineTtsModelConfig(
                supertonic = OfflineTtsSupertonicModelConfig(
                    durationPredictor = File(dir, "duration_predictor.int8.onnx").absolutePath,
                    textEncoder = File(dir, "text_encoder.int8.onnx").absolutePath,
                    vectorEstimator = File(dir, "vector_estimator.int8.onnx").absolutePath,
                    vocoder = File(dir, "vocoder.int8.onnx").absolutePath,
                    ttsJson = File(dir, "tts.json").absolutePath,
                    unicodeIndexer = File(dir, "unicode_indexer.bin").absolutePath,
                    voiceStyle = File(dir, "voice.bin").absolutePath,
                ),
                numThreads = threads,
                debug = false,
                provider = "cpu",
            )

            OnDeviceModelType.VITS -> {
                val onnxFile = dir.listFiles()?.firstOrNull { it.isFile && it.name.endsWith(".onnx") }
                    ?: throw IllegalStateException("VITS ONNX 파일을 찾을 수 없습니다.")
                val dataDir = File(dir, "espeak-ng-data").let { if (it.exists()) it.absolutePath else "" }
                val lexicon = File(dir, "lexicon.txt").let { if (it.exists()) it.absolutePath else "" }
                OfflineTtsModelConfig(
                    vits = OfflineTtsVitsModelConfig(
                        model = onnxFile.absolutePath,
                        lexicon = lexicon,
                        tokens = File(dir, "tokens.txt").absolutePath,
                        dataDir = dataDir,
                    ),
                    numThreads = threads,
                    debug = false,
                    provider = "cpu",
                )
            }
        }

        val config = OfflineTtsConfig(
            model = modelConfig,
            maxNumSentences = 2,
            silenceScale = 0.25f,
        )
        val created = OfflineTts(assetManager = null, config = config)
        offlineTts = created
        loadedModelId = spec.id
        return created
    }

    private fun releaseOfflineTtsLocked() {
        try {
            offlineTts?.release()
        } catch (_: Throwable) {
            // Ignore cleanup exceptions
        }
        offlineTts = null
        loadedModelId = null
    }

    suspend fun speak(
        text: String,
        speakerId: Int = 0,
        speed: Float = 1.0f,
        mood: String = "",
        quality: String = "balanced",
        dspEnabled: Boolean = true,
        sfxBefore: String = "",
        onPlaybackFinished: (() -> Unit)? = null,
    ): SpeakResult = withContext(Dispatchers.IO) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) {
            throw IllegalArgumentException("낭독할 텍스트가 비어 있습니다.")
        }

        stop()
        stopRequested.set(false)

        val qualityPreset = SynthesisQuality.fromId(quality)
        val profile = DramaticProsodyEngine.resolveProfile(mood)
        val segments = DramaticProsodyEngine.planSegments(cleaned, speed, mood)
        if (segments.isEmpty()) {
            throw IllegalArgumentException("낭독할 대사 문장이 비어 있습니다.")
        }

        // Optional dramatic SFX lead-in right before the voice enters
        val normalizedSfx = AmbientSoundEngine.normalizeSfx(sfxBefore)
        if (normalizedSfx.isNotEmpty() && !stopRequested.get()) {
            ambientEngine.playSfx(normalizedSfx)
            try {
                Thread.sleep(360L)
            } catch (_: InterruptedException) {
                // Continue cleanly
            }
        }

        val activeId = getActiveModelId()
        val spec = OnDeviceModelCatalog.findById(activeId)

        if (spec != null && isModelInstalled(spec.id)) {
            val startedMs = System.currentTimeMillis()
            val clampedSid = speakerId.coerceIn(0, max(0, spec.numSpeakers - 1))
            var firstSynthesisLatencyMs = -1L
            var sampleRate = 24_000
            var totalSamples = 0
            var streamTrack: AudioTrack? = null

            ambientEngine.setDucked(true)
            try {
                for (seg in segments) {
                    if (stopRequested.get()) break

                    val audio = synchronized(engineLock) {
                        val tts = ensureOfflineTtsLocked(spec)
                        if (spec.modelType == OnDeviceModelType.SUPERTONIC) {
                            val genCfg = GenerationConfig(
                                silenceScale = seg.silenceScale,
                                speed = seg.speed,
                                sid = clampedSid,
                                numSteps = qualityPreset.numSteps,
                                extra = mapOf("lang" to "ko"),
                            )
                            tts.generateWithConfig(seg.text, genCfg)
                        } else {
                            tts.generate(seg.text, clampedSid, seg.speed)
                        }
                    }

                    if (firstSynthesisLatencyMs < 0L) {
                        firstSynthesisLatencyMs = System.currentTimeMillis() - startedMs
                    }
                    if (stopRequested.get()) break

                    if (audio.sampleRate > 0) {
                        sampleRate = audio.sampleRate
                    }
                    val rawSamples = audio.samples
                    if (rawSamples.isEmpty()) continue

                    val processed = if (dspEnabled) {
                        AudioDramaDsp.process(
                            input = rawSamples,
                            sampleRate = sampleRate,
                            profile = profile,
                            gainMultiplier = seg.gainMultiplier,
                        )
                    } else {
                        rawSamples.copyOf().also { AudioDramaDsp.applyEdgeFades(it, sampleRate, 8) }
                    }

                    if (streamTrack == null) {
                        streamTrack = createStreamingTrack(sampleRate)
                        activeAudioTrack = streamTrack
                        streamTrack.play()
                    }

                    writeFloatChunk(streamTrack, processed)
                    totalSamples += processed.size

                    if (seg.pauseAfterMs > 0 && !stopRequested.get()) {
                        val pauseSamples = ((sampleRate.toLong() * seg.pauseAfterMs) / 1000L).toInt()
                        if (pauseSamples > 0) {
                            writeSilence(streamTrack, pauseSamples)
                            totalSamples += pauseSamples
                        }
                    }
                }

                streamTrack?.let { track ->
                    if (!stopRequested.get()) {
                        track.stop()
                    }
                }
            } finally {
                ambientEngine.setDucked(false)
                streamTrack?.let { track ->
                    try {
                        track.release()
                    } catch (_: Throwable) {
                        // Ignore AudioTrack release errors
                    }
                    if (activeAudioTrack === track) {
                        activeAudioTrack = null
                    }
                }
                onPlaybackFinished?.invoke()
            }

            val latencyMs = if (firstSynthesisLatencyMs >= 0L) {
                firstSynthesisLatencyMs
            } else {
                System.currentTimeMillis() - startedMs
            }
            val durationMs = if (sampleRate > 0) ((totalSamples * 1000L) / sampleRate).toInt() else 0

            return@withContext SpeakResult(
                engine = "sherpa-onnx",
                modelId = spec.id,
                speakerId = clampedSid,
                sampleRate = sampleRate,
                durationMs = durationMs,
                latencyMs = latencyMs,
                quality = qualityPreset.id,
                dspProfile = if (dspEnabled) profile.id else "off",
                segmentCount = segments.size,
            )
        }

        // Fallback to Android System Korean TTS before ONNX model is downloaded
        val plainText = DramaticProsodyEngine.stripDirectives(cleaned)
        val firstSpeed = segments.firstOrNull()?.speed ?: speed
        return@withContext speakWithSystemTts(plainText, firstSpeed, mood, onPlaybackFinished)
    }

    private fun createStreamingTrack(sampleRate: Int): AudioTrack {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val bufferBytes = max(minBuf, 8192)
        return AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(bufferBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
    }

    private fun writeFloatChunk(track: AudioTrack, samples: FloatArray) {
        val pcm16 = ShortArray(samples.size) { idx ->
            val clamped = samples[idx].coerceIn(-1.0f, 1.0f)
            (clamped * Short.MAX_VALUE).toInt().toShort()
        }
        var offset = 0
        val chunkSize = 2048
        while (offset < pcm16.size && !stopRequested.get()) {
            val count = min(chunkSize, pcm16.size - offset)
            val written = track.write(pcm16, offset, count)
            if (written <= 0) break
            offset += written
        }
    }

    private fun writeSilence(track: AudioTrack, totalSamples: Int) {
        val zeros = ShortArray(min(2048, totalSamples))
        var remaining = totalSamples
        while (remaining > 0 && !stopRequested.get()) {
            val count = min(zeros.size, remaining)
            val written = track.write(zeros, 0, count)
            if (written <= 0) break
            remaining -= written
        }
    }

    private fun speakWithSystemTts(
        text: String,
        speed: Float,
        mood: String,
        onPlaybackFinished: (() -> Unit)?,
    ): SpeakResult {
        val tts = systemTts
        if (tts == null || !systemTtsReady) {
            throw IllegalStateException(
                "온디바이스 ONNX 모델이 설치되지 않았고 Android 시스템 한국어 TTS도 사용할 수 없습니다.",
            )
        }
        val startedMs = System.currentTimeMillis()
        val pitch = when {
            listOf("긴장", "다급", "분노", "억울").any { it in mood } -> 1.08f
            listOf("엄숙", "은밀", "침착", "극적").any { it in mood } -> 0.90f
            else -> 1.0f
        }
        tts.setSpeechRate(speed)
        tts.setPitch(pitch)
        val utteranceId = "mmm-${UUID.randomUUID()}"
        ambientEngine.setDucked(true)
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) {
                if (id == utteranceId) {
                    ambientEngine.setDucked(false)
                    onPlaybackFinished?.invoke()
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                if (id == utteranceId) {
                    ambientEngine.setDucked(false)
                    onPlaybackFinished?.invoke()
                }
            }
        })
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        val estDuration = max(600, (text.length * 180 / max(speed, 0.5f)).toInt())
        return SpeakResult(
            engine = "android-system-tts",
            modelId = "system-ko-tts",
            speakerId = 0,
            sampleRate = 24000,
            durationMs = estDuration,
            latencyMs = System.currentTimeMillis() - startedMs,
            quality = "system",
            dspProfile = "off",
            segmentCount = 1,
        )
    }

    fun stop() {
        stopRequested.set(true)
        ambientEngine.setDucked(false)
        try {
            activeAudioTrack?.let { track ->
                track.pause()
                track.flush()
                track.stop()
            }
        } catch (_: Throwable) {
            // Ignore stop races
        }
        try {
            systemTts?.stop()
        } catch (_: Throwable) {
            // Ignore system TTS stop errors
        }
    }

    fun destroy() {
        stop()
        ambientEngine.destroy()
        synchronized(engineLock) {
            releaseOfflineTtsLocked()
        }
        try {
            systemTts?.shutdown()
        } catch (_: Throwable) {
            // Ignore shutdown errors
        }
        systemTts = null
    }

    companion object {
        private const val PREFS_NAME = "mmm_ondevice_tts_prefs"
        private const val KEY_ACTIVE_MODEL = "active_model_id"
        private const val KEY_SERVER_URL = "server_url"
    }
}
