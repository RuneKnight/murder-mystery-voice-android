# 머더미스테리 작업실 · Android 온디바이스 음성 앱 (`murder-mystery-voice-android`)

> **서버 TTS API 비용 없이 안드로이드 기기 내부의 Sherpa-ONNX 한국어 모델(Supertonic 3 10인 다중 화자 / VITS 경량 모델)로 시나리오 낭독과 AI 플레이어 음성을 오프라인 변환하는 Capacitor Android 앱**

본 저장소는 [RuneKnight/murder_mystery_maker](https://github.com/RuneKnight/murder_mystery_maker)와 연동되는 Android 앱 소스 및 **바로 설치해 테스트할 수 있는 컴파일된 Debug APK**를 포함합니다.

---

## 1. 바로 설치해서 테스트하기 (Prebuilt APK)

레포지토리의 [`apk/`](apk/) 폴더에서 기기에 맞는 APK를 바로 다운로드해 설치하세요.

| 대상 기기 | 파일 (클릭 시 바로 다운로드) | 크기 |
| :--- | :--- | :--- |
| **안드로이드 실기기 (권장 · 갤럭시·픽셀 등 대부분)** | [murder-mystery-voice-arm64-v8a-debug.apk](https://github.com/RuneKnight/murder-mystery-voice-android/raw/main/apk/murder-mystery-voice-arm64-v8a-debug.apk) | ~19 MB |
| **PC Android 에뮬레이터 (`x86_64`)** | [murder-mystery-voice-x86_64-debug.apk](https://github.com/RuneKnight/murder-mystery-voice-android/raw/main/apk/murder-mystery-voice-x86_64-debug.apk) | ~20 MB |

### 실기기 설치 방법
1. 스마트폰 브라우저에서 `apk/murder-mystery-voice-arm64-v8a-debug.apk`를 다운로드하거나 PC에서 USB 연결 후 설치합니다:
   ```bash
   adb install -r apk/murder-mystery-voice-arm64-v8a-debug.apk
   ```
2. 안드로이드에서 **"출처를 알 수 없는 앱 설치"**를 허용하고 설치를 완료합니다.

---

## 2. 테스트 순서

### ① 서버 없이 오프라인 온디바이스 한국어 TTS 바로 체험
1. 앱을 실행하면 내장 런처 화면이 열립니다.
2. **2. 온디바이스 한국어 음성 모델 (Sherpa-ONNX)**에서 **`Supertonic 3 다중 화자 한국어 (int8 · 권장, 122MB)`** 다운로드를 누릅니다. (최초 1회 다운로드 후 완전 오프라인 동작)
3. **3. 오프라인 온디바이스 음성 변환 체험**에서 화자(0~9번, 10명)와 감정 톤(`엄숙함`, `긴장`, `은밀함`, `분노`, `차분함`)을 골라 **`온디바이스 음성 생성 · 재생`**을 누르면 스마트폰 기기 내부 ONNX 모델로 즉시 음성이 생성되어 재생됩니다.
   - 모델을 다운로드하기 전에도 Android 시스템 한국어 TTS로 자동 폴백됩니다.

### ② 머더미스테리 작업실 서버와 연동해 실제 게임 플레이
1. PC/미니 PC에서 [murder_mystery_maker](https://github.com/RuneKnight/murder_mystery_maker) 백엔드(`:8001`)와 프론트엔드(`pnpm dev --hostname 0.0.0.0`)를 실행합니다.
2. 앱 상단 **1. 머더미스테리 작업실 서버 연결**에 `http://<PC-로컬-IP>:3000`을 입력하고 **`작업실 열기`** 또는 **`플레이어 방 입장 (/join)`**을 누릅니다.
3. 앱 내부 WebView에 `window.Capacitor.Plugins.OnDeviceTts` 브리지가 자동 연결되며, `/settings` 하단에서 **"온디바이스 음성 우선 사용"**을 켜고 끌 수 있습니다.

---

## 3. 소스에서 직접 빌드하기

### 사전 요구사항
- Node.js 20+, `pnpm`
- JDK 21, Android SDK (API 35)

```bash
pnpm install
# 공식 sherpa-onnx-2.0.3.aar 다운로드 + Capacitor 동기화 + Debug APK 빌드
pnpm run android:debug
```

빌드 산출물:
- `android/app/build/outputs/apk/debug/app-arm64-v8a-debug.apk`
- `android/app/build/outputs/apk/debug/app-x86_64-debug.apk`

---

## 4. 주요 구성 파일

- `android/app/src/main/java/com/murdermysterymaker/app/tts/OnDeviceModelCatalog.kt`: Supertonic 3 (10인) / VITS 한국어 모델 카탈로그
- `android/app/src/main/java/com/murdermysterymaker/app/tts/SherpaOnnxTtsManager.kt`: 모델 다운로드·압축 해제·Sherpa-ONNX 추론·`AudioTrack` 재생·시스템 TTS 폴백
- `android/app/src/main/java/com/murdermysterymaker/app/tts/OnDeviceTtsPlugin.kt`: Capacitor 네이티브 브리지 플러그인
- `www/`: 내장 런처 & 오프라인 온디바이스 음성 체험 화면
