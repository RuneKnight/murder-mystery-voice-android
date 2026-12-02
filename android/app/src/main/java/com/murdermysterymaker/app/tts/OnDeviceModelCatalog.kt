package com.murdermysterymaker.app.tts

enum class OnDeviceModelType {
    SUPERTONIC,
    VITS,
}

data class OnDeviceSpeakerSpec(
    val id: Int,
    val label: String,
    val roleHint: String,
)

data class OnDeviceModelSpec(
    val id: String,
    val displayName: String,
    val description: String,
    val modelType: OnDeviceModelType,
    val archiveUrl: String,
    val extractedFolderName: String,
    val sizeMb: Int,
    val numSpeakers: Int,
    val requiredFiles: List<String>,
)

object OnDeviceModelCatalog {
    const val SUPERTONIC_3_ID = "supertonic-3-ko-int8"
    const val VITS_KO_KSS_ID = "vits-mimic3-ko-kss"

    val models: List<OnDeviceModelSpec> = listOf(
        OnDeviceModelSpec(
            id = SUPERTONIC_3_ID,
            displayName = "Supertonic 3 다중 화자 한국어 (int8 · 권장)",
            description = "한국어 네이티브 지원 + 10명의 개성 있는 화자(내레이터·남녀 캐릭터)로 생생하게 오프라인 변환합니다.",
            modelType = OnDeviceModelType.SUPERTONIC,
            archiveUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/sherpa-onnx-supertonic-3-tts-int8-2026-05-11.tar.bz2",
            extractedFolderName = "sherpa-onnx-supertonic-3-tts-int8-2026-05-11",
            sizeMb = 122,
            numSpeakers = 10,
            requiredFiles = listOf(
                "duration_predictor.int8.onnx",
                "text_encoder.int8.onnx",
                "vector_estimator.int8.onnx",
                "vocoder.int8.onnx",
                "tts.json",
                "unicode_indexer.bin",
                "voice.bin",
            ),
        ),
        OnDeviceModelSpec(
            id = VITS_KO_KSS_ID,
            displayName = "VITS 한국어 경량 모델 (KSS)",
            description = "용량이 작고 빠른 저사양 안드로이드 기기용 한국어 단일 화자 ONNX 모델입니다.",
            modelType = OnDeviceModelType.VITS,
            archiveUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-mimic3-ko_KO-kss_low.tar.bz2",
            extractedFolderName = "vits-mimic3-ko_KO-kss_low",
            sizeMb = 63,
            numSpeakers = 1,
            requiredFiles = listOf("tokens.txt"),
        ),
    )

    val supertonicSpeakers: List<OnDeviceSpeakerSpec> = listOf(
        OnDeviceSpeakerSpec(0, "화자 0 · 차분한 내레이터 (M1)", "도입부·엔딩 내레이션"),
        OnDeviceSpeakerSpec(1, "화자 1 · 명료한 여성 (F1)", "냉철한 변호사·재무이사"),
        OnDeviceSpeakerSpec(2, "화자 2 · 젊은 남성 (M2)", "직설적인 후계자·용의자"),
        OnDeviceSpeakerSpec(3, "화자 3 · 섬세한 여성 (F2)", "비밀을 숨긴 용의자"),
        OnDeviceSpeakerSpec(4, "화자 4 · 중후한 남성 (M3)", "집사·관리인·주치의"),
        OnDeviceSpeakerSpec(5, "화자 5 · 당찬 여성 (F3)", "기자·목격자·조사자"),
        OnDeviceSpeakerSpec(6, "화자 6 · 날카로운 남성 (M4)", "의심·추궁형 용의자"),
        OnDeviceSpeakerSpec(7, "화자 7 · 부드러운 여성 (F4)", "은밀한 1:1 밀담 톤"),
        OnDeviceSpeakerSpec(8, "화자 8 · 묵직한 저음 (M5)", "중년 전문가·관찰자"),
        OnDeviceSpeakerSpec(9, "화자 9 · 연륜 있는 여성 (F5)", "미스터리한 중년 인물"),
    )

    fun findById(modelId: String): OnDeviceModelSpec? = models.firstOrNull { it.id == modelId }
}
