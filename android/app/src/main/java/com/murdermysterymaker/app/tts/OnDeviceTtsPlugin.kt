package com.murdermysterymaker.app.tts

import com.getcapacitor.JSArray
import com.getcapacitor.JSObject
import com.getcapacitor.Plugin
import com.getcapacitor.PluginCall
import com.getcapacitor.PluginMethod
import com.getcapacitor.annotation.CapacitorPlugin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

@CapacitorPlugin(name = "OnDeviceTts")
class OnDeviceTtsPlugin : Plugin() {
    private val pluginScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var manager: SherpaOnnxTtsManager

    override fun load() {
        super.load()
        manager = SherpaOnnxTtsManager(context)
    }

    override fun handleOnDestroy() {
        manager.destroy()
        pluginScope.cancel()
        super.handleOnDestroy()
    }

    @PluginMethod
    fun getStatus(call: PluginCall) {
        val activeId = manager.getActiveModelId()
        val activeInstalled = manager.isModelInstalled(activeId)

        val modelsArray = JSArray()
        for (spec in OnDeviceModelCatalog.models) {
            modelsArray.put(
                JSObject().apply {
                    put("id", spec.id)
                    put("displayName", spec.displayName)
                    put("description", spec.description)
                    put("modelType", spec.modelType.name.lowercase())
                    put("sizeMb", spec.sizeMb)
                    put("numSpeakers", spec.numSpeakers)
                    put("installed", manager.isModelInstalled(spec.id))
                },
            )
        }

        val speakersArray = JSArray()
        val activeSpec = OnDeviceModelCatalog.findById(activeId)
        val speakers = if (activeSpec?.modelType == OnDeviceModelType.VITS && activeInstalled) {
            listOf(OnDeviceSpeakerSpec(0, "화자 0 · 한국어 VITS KSS", "단일 화자 경량 모델"))
        } else {
            OnDeviceModelCatalog.supertonicSpeakers
        }
        for (sp in speakers) {
            speakersArray.put(
                JSObject().apply {
                    put("id", sp.id)
                    put("label", sp.label)
                    put("roleHint", sp.roleHint)
                },
            )
        }

        call.resolve(
            JSObject().apply {
                put("available", true)
                put("platform", "android")
                put("activeModelId", activeId)
                put("activeModelInstalled", activeInstalled)
                put("systemTtsReady", manager.isSystemTtsReady())
                put("ambientPreset", manager.getAmbientPreset())
                put("ambientVolume", manager.getAmbientVolume().toDouble())
                put("models", modelsArray)
                put("speakers", speakersArray)
            },
        )
    }

    @PluginMethod
    fun downloadModel(call: PluginCall) {
        val modelId = call.getString("modelId") ?: OnDeviceModelCatalog.SUPERTONIC_3_ID
        pluginScope.launch {
            try {
                manager.downloadAndInstallModel(modelId) { percent, message ->
                    notifyListeners(
                        "downloadProgress",
                        JSObject().apply {
                            put("modelId", modelId)
                            put("percent", percent)
                            put("message", message)
                        },
                    )
                }
                call.resolve(
                    JSObject().apply {
                        put("modelId", modelId)
                        put("installed", true)
                    },
                )
            } catch (exc: Throwable) {
                call.reject(exc.message ?: "온디바이스 모델 다운로드에 실패했습니다.")
            }
        }
    }

    @PluginMethod
    fun selectModel(call: PluginCall) {
        val modelId = call.getString("modelId")
        if (modelId.isNullOrBlank()) {
            call.reject("modelId가 필요합니다.")
            return
        }
        try {
            manager.setActiveModelId(modelId)
            call.resolve(JSObject().apply { put("activeModelId", modelId) })
        } catch (exc: Throwable) {
            call.reject(exc.message ?: "모델 활성화에 실패했습니다.")
        }
    }

    @PluginMethod
    fun deleteModel(call: PluginCall) {
        val modelId = call.getString("modelId")
        if (modelId.isNullOrBlank()) {
            call.reject("modelId가 필요합니다.")
            return
        }
        try {
            manager.deleteModel(modelId)
            call.resolve(JSObject().apply { put("deleted", true) })
        } catch (exc: Throwable) {
            call.reject(exc.message ?: "모델 삭제에 실패했습니다.")
        }
    }

    @PluginMethod
    fun speak(call: PluginCall) {
        val text = call.getString("text") ?: ""
        val speakerId = call.getInt("speakerId") ?: 0
        val speed = (call.getDouble("speed") ?: 1.0).toFloat()
        val mood = call.getString("mood") ?: ""
        val quality = call.getString("quality") ?: "balanced"
        val dspEnabled = call.getBoolean("dspEnabled") ?: true
        val sfxBefore = call.getString("sfxBefore") ?: ""

        pluginScope.launch {
            try {
                notifyListeners(
                    "playbackState",
                    JSObject().apply {
                        put("status", "playing")
                        put("speakerId", speakerId)
                    },
                )
                val result = manager.speak(
                    text = text,
                    speakerId = speakerId,
                    speed = speed,
                    mood = mood,
                    quality = quality,
                    dspEnabled = dspEnabled,
                    sfxBefore = sfxBefore,
                    onPlaybackFinished = {
                        notifyListeners(
                            "playbackState",
                            JSObject().apply { put("status", "ended") },
                        )
                    },
                )
                call.resolve(
                    JSObject().apply {
                        put("engine", result.engine)
                        put("modelId", result.modelId)
                        put("speakerId", result.speakerId)
                        put("sampleRate", result.sampleRate)
                        put("durationMs", result.durationMs)
                        put("latencyMs", result.latencyMs)
                        put("quality", result.quality)
                        put("dspProfile", result.dspProfile)
                        put("segmentCount", result.segmentCount)
                    },
                )
            } catch (exc: Throwable) {
                notifyListeners(
                    "playbackState",
                    JSObject().apply { put("status", "idle") },
                )
                call.reject(exc.message ?: "온디바이스 음성 변환에 실패했습니다.")
            }
        }
    }

    @PluginMethod
    fun setAmbient(call: PluginCall) {
        val preset = call.getString("preset") ?: "off"
        val volume = call.getDouble("volume")?.toFloat()
        try {
            manager.setAmbient(preset, volume)
            call.resolve(
                JSObject().apply {
                    put("preset", manager.getAmbientPreset())
                    put("volume", manager.getAmbientVolume().toDouble())
                },
            )
        } catch (exc: Throwable) {
            call.reject(exc.message ?: "배경음 설정에 실패했습니다.")
        }
    }

    @PluginMethod
    fun playSfx(call: PluginCall) {
        val sfxId = call.getString("sfxId") ?: ""
        try {
            val durationMs = manager.playSfx(sfxId)
            call.resolve(
                JSObject().apply {
                    put("sfxId", AmbientSoundEngine.normalizeSfx(sfxId))
                    put("durationMs", durationMs)
                },
            )
        } catch (exc: Throwable) {
            call.reject(exc.message ?: "효과음 재생에 실패했습니다.")
        }
    }

    @PluginMethod
    fun stop(call: PluginCall) {
        manager.stop()
        notifyListeners(
            "playbackState",
            JSObject().apply { put("status", "idle") },
        )
        call.resolve(JSObject().apply { put("stopped", true) })
    }

    @PluginMethod
    fun getServerUrl(call: PluginCall) {
        call.resolve(JSObject().apply { put("url", manager.getSavedServerUrl()) })
    }

    @PluginMethod
    fun setServerUrl(call: PluginCall) {
        val url = call.getString("url") ?: ""
        manager.saveServerUrl(url)
        call.resolve(JSObject().apply { put("url", manager.getSavedServerUrl()) })
    }
}
