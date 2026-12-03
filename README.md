# 머더미스테리 보이스 큐보드 · Android 온디바이스 오디오 드라마 앱 (`murder-mystery-voice-android`)

> **서버 TTS API 비용 없이 안드로이드 기기 내부의 Sherpa-ONNX 한국어 모델(Supertonic 3 10인 다중 화자 / VITS 경량 모델) + 실시간 오디오 드라마 연출 엔진(호흡·DSP·BGM 오토덕킹·SFX) + 상황별 텍스트 큐보드를 오프라인으로 구동하는 Capacitor Android 앱**

본 저장소는 [RuneKnight/murder_mystery_maker](https://github.com/RuneKnight/murder_mystery_maker)와 연동되는 Android 앱 소스, **바로 설치해 테스트할 수 있는 컴파일된 Debug APK**, 그리고 구현·테스트 기반 개선 보고서([IMPROVEMENTS.md](IMPROVEMENTS.md))를 포함합니다.

---

## 1. 바로 설치해서 테스트하기 (Prebuilt APK)

레포지토리의 [`apk/`](apk/) 폴더에서 기기에 맞는 APK를 바로 다운로드해 설치하세요.

| 대상 기기 | 파일 (클릭 시 바로 다운로드) | 크기 |
| :--- | :--- | :--- |
| **안드로이드 실기기 (권장 · 갤럭시·픽셀 등 대부분)** | [murder-mystery-voice-arm64-v8a-debug.apk](https://github.com/RuneKnight/murder-mystery-voice-android/raw/main/apk/murder-mystery-voice-arm64-v8a-debug.apk) | ~19 MB |
| **PC Android 에뮬레이터 (`x86_64`)** | [murder-mystery-voice-x86_64-debug.apk](https://github.com/RuneKnight/murder-mystery-voice-android/raw/main/apk/murder-mystery-voice-x86_64-debug.apk) | ~20 MB |

### 실기기 설치 방법
1. 스마트폰 브라우저에서 `murder-mystery-voice-arm64-v8a-debug.apk`를 다운로드하거나 PC에서 USB 연결 후 설치합니다:
   ```bash
   adb install -r apk/murder-mystery-voice-arm64-v8a-debug.apk
   ```
2. 안드로이드에서 **"출처를 알 수 없는 앱 설치"**를 허용하고 설치를 완료합니다.

---

## 2. 현재 애플리케이션 주요 기능

### ① 오디오 드라마 체감 품질 연출 엔진 (100% 오프라인 · 순수 Kotlin PCM)
- **문장·호흡 단위 Prosody 연출 (`DramaticProsodyEngine`)**:
  - 대사 속 `[pause:500]`, 말줄임표(`...`), `!`, `?`를 인식해 절 단위로 분할하고 감정별 속도 곡선과 극적 정적을 자동 삽입합니다.
  - 첫 절 합성이 끝나는 즉시 스트리밍 재생을 시작해 긴 대사의 초기 지연 시간을 단축합니다.
  - Supertonic 생성 음질 스텝 선택: **빠름 (6 스텝)** / **표준 드라마 (10 스텝 · 권장)** / **고표현 (12 스텝)**
- **실시간 PCM DSP 연기 필터 (`AudioDramaDsp`)**:
  - **엄숙함 / 극적임**: 내레이터 저역 온기 + 홀/서재 공간 잔향(Reverb)
  - **은밀함 / 속삭임**: 고역 통과(HPF) + 부드러운 공기감 + 친밀한 컴프레션
  - **긴장 / 분노 / 억울함**: 중·고역 프레즌스 강조 + 타격감 있는 다이내믹 처리
- **절차적 배경음 BGM + 자동 오토덕킹 + 효과음 SFX (`AmbientSoundEngine`)**:
  - 외부 음원 저작권 걱정 없이 실시간 PCM 합성되는 BGM 3종(**폭풍 빗소리**, **저택 시계**, **긴장 심장음**)을 제공하며, 대사가 나오면 자동으로 배경음 볼륨을 부드럽게 낮추고(Auto-Ducking) 끝나면 복원합니다.
  - 즉발 효과음 5종(**천둥**, **문 열림**, **단서 발견**, **시계 종**, **반전/선고**)을 사운드보드에서 1탭으로 재생하거나 대사 직전에 자동 결합할 수 있습니다.

### ② 상황별 텍스트 스크립트 큐보드 (1탭 선택 재생)
- 전체 시나리오를 한 번에 낭독하지 않고, **상황 탭(`# 상황: ...`)**을 전환하며 실제 게임 진행 타이밍에 맞춰 원하는 대사만 골라 재생합니다.
- **내장 샘플 시나리오 제공**: 설치 직후 *"안개 낀 등대 저택의 마지막 만찬"* (5개 상황 · 12개 큐)로 바로 테스트 가능합니다.
- **재생 제어**: 대사 카드별 **`이 대사 재생 ▶`**, 수동 스텝 진행 **`다음 큐 재생 ▶`**, **`현재 상황 연속 재생`**, **`음성 정지`** 지원.
- **텍스트 대본 편집 · 불러오기 · 복사**: 머더미스테리 작업실 웹앱에서 내보낸 `.txt` 스크립트를 붙여넣거나 파일로 불러오면 즉시 큐 카드로 파싱됩니다.

### ③ 자유 대사 연출 테스트 & 서버 WebView 자동 브리지
- **자유 대사 연출 탭**: 10인 화자(`0~9`), 감정 DSP, 대사 직전 효과음, `+ 호흡 0.4초` / `+ 정적 0.8초` 태그를 자유롭게 조합해 테스트합니다.
- **모델 · 서버 탭**: `Supertonic 3 int8 (122MB · 10인 한국어)` / `VITS KSS (63MB · 경량)` 모델 다운로드·전환·삭제 및 PC 작업실 서버(`http://<PC-IP>:3000`) 연결을 지원합니다.

---

## 3. 사용 방법

### Step 1. 온디바이스 한국어 모델 설치 (최초 1회, Wi-Fi 권장)
1. 앱 상단 **`모델 · 서버`** 탭을 엽니다.
2. **`Supertonic 3 다중 화자 한국어 (int8 · 권장, 122MB)`**의 **`모델 다운로드`** 버튼을 누릅니다.
3. 설치가 끝나면 완전 오프라인 상태에서도 10명의 한국어 화자와 오디오 드라마 연출이 동작합니다. *(다운로드 전에는 Android 시스템 TTS로 자동 폴백됩니다.)*

### Step 2. 상황별 큐보드로 오프라인 진행하기
1. **`상황별 큐보드`** 탭으로 이동해 음질(`표준 드라마 10 스텝`)과 **감정 DSP 필터**를 확인합니다.
2. 상단 사운드보드에서 배경음(예: `폭풍 빗소리`)을 켜고, 상황 탭(도입 / 1차 조사 / 1:1 밀담 / 추궁 / 진실 공개)을 고릅니다.
3. 게임 상황에 맞춰 원하는 대사의 **`이 대사 재생 ▶`**을 누르거나 **`다음 큐 재생 ▶`**으로 한 줄씩 진행합니다.
4. 나만의 시나리오를 쓰려면 **`텍스트 스크립트 편집`**을 열어 대본을 붙여넣거나 `.txt 파일 불러오기`로 적용합니다.

#### 텍스트 스크립트 문법 예시 (웹 작업실 `음성 큐 스크립트 (.txt)` 내보내기와 100% 호환)
```text
# 상황: 01 도입 · 폭풍의 등대 저택 | bgm: storm_rain | sfx: thunder
[사건 내레이터 | 화자:0 | 감정:엄숙함 | sfx:thunder] 폭풍이 몰아치는 밤... [pause:550] 등대 저택의 전력이 끊겼습니다.
[김 집사 | 화자:4 | 감정:긴장 | sfx:door_creak] 서재 문은 안쪽에서 잠겨 있었습니다!

# 상황: 02 은밀한 1:1 밀담 | bgm: clock_mansion
[윤지민 비서 | 화자:7 | 감정:은밀함] 잠깐만요... 아무도 듣지 않을 때 말씀드릴 게 있어요. [pause:500]
```

### Step 3. 머더미스테리 작업실 PC 서버와 연동하기
1. PC/미니 PC에서 [murder_mystery_maker](https://github.com/RuneKnight/murder_mystery_maker) 백엔드(`:8001`)와 프론트엔드(`pnpm dev --hostname 0.0.0.0`)를 실행합니다.
2. 앱의 **`모델 · 서버`** 탭 하단에 `http://<PC-로컬-IP>:3000`을 입력하고 **`작업실 열기`** 또는 **`플레이어 방 입장 (/join)`**을 누릅니다.
3. WebView 내부에 `window.Capacitor.Plugins.OnDeviceTts` 브리지가 자동 활성화되어 GM 데스크 `큐 대본` 탭, 시나리오 낭독, AI 플레이어 음성까지 스마트폰 온디바이스 엔진으로 재생됩니다.

---

## 4. 소스에서 직접 빌드하기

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

## 5. 주요 구성 파일 및 문서

- `android/app/src/main/java/com/murdermysterymaker/app/tts/DramaticProsodyEngine.kt`: 문장/호흡 분할, `[pause:MS]` 파싱, 감정 속도 곡선, Supertonic 스텝(6/10/12) 관리
- `android/app/src/main/java/com/murdermysterymaker/app/tts/AudioDramaDsp.kt`: 실시간 PCM DSP 연기 필터(내레이터 잔향, 속삭임 공기감, 긴장 프레즌스)
- `android/app/src/main/java/com/murdermysterymaker/app/tts/AmbientSoundEngine.kt`: 오프라인 절차적 BGM 3종, Auto-Ducking, SFX 5종 합성
- `android/app/src/main/java/com/murdermysterymaker/app/tts/SherpaOnnxTtsManager.kt`: 모델 설치·추론·절 단위 스트리밍 `AudioTrack` 재생·시스템 TTS 폴백
- `android/app/src/main/java/com/murdermysterymaker/app/tts/OnDeviceTtsPlugin.kt`: Capacitor 네이티브 브리지 플러그인
- `www/`: 내장 상황별 보이스 큐보드, 사운드보드, 자유 대사 테스트, 모델/서버 설정 화면
- [`IMPROVEMENTS.md`](IMPROVEMENTS.md): 구현 및 테스트 과정에서 도출된 향후 개선 과제 보고서
