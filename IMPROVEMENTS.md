# 오디오 드라마 연출 & 상황별 큐보드 구현·테스트 개선 과제 보고서

> 작성 기준: Android 온디바이스 오디오 드라마 연출 엔진(`DramaticProsodyEngine` · `AudioDramaDsp` · `AmbientSoundEngine`), 웹/Android 공용 상황별 텍스트 스크립트 큐보드(`voice_script` / `ScriptCueDeck`), 백엔드·프론트엔드·Android APK 통합 검증 이후 도출된 개선 사항.

---

## 1. 검증 결과 요약

| 영역 | 검증 명령 | 결과 | 비고 |
| :--- | :--- | :--- | :--- |
| Backend | `uv run pytest -v` / `uv run ruff check app tests` | **35 passed**, 린트 0건 | `ExportFormat.VOICE_SCRIPT` 포함 전체 통과 |
| Frontend | `pnpm exec tsc --noEmit` / `pnpm lint` | **0 errors, 0 warnings** | `ScriptCueDeck`, `script-cues.ts`, `native-tts.ts` 검증 완료 |
| Android APK | `cap sync android` + `./gradlew clean assembleDebug` | **BUILD SUCCESSFUL** | `arm64-v8a` / `x86_64` ABI 분할 APK 생성 |

---

## 2. 구현·테스트 과정에서 도출된 개선 과제

### P1 (높음 · 체감 품질 및 반응 속도 직결)

#### 2.1 다음 큐 선행 합성(Lookahead Pre-Synthesis) & 온디바이스 PCM 캐시
- **현재 동작**: 사용자가 큐 카드나 `다음 큐 재생 ▶`을 누르면 그 시점에 `Supertonic 3` ONNX 추론을 시작합니다. 절 단위 스트리밍으로 첫 소리 지연을 크게 줄였지만, `고표현(12 스텝)` 모드나 보급형 스마트폰에서는 첫 절 생성까지 0.5~1.5초의 대기 시간이 발생할 수 있습니다.
- **개선 방안**:
  - 현재 상황(Scene)에서 큐 `#N`이 재생 중일 때 백그라운드 저우선순위 스레드에서 큐 `#N+1`의 PCM을 미리 합성해 LRU 캐시(최대 3~5개 큐, 메모리 ~10MB 이내)에 보관.
  - GM이 실제 게임 중 `다음 큐 재생 ▶`을 누르면 **0ms 지연(즉시 재생)**으로 응답하도록 개선.

#### 2.2 Android `AudioFocus` 및 앱 라이프사이클(`onPause`/`onStop`) 연동
- **현재 동작**: `AmbientSoundEngine`은 별도 데몬 스레드와 `AudioTrack`으로 BGM을 루프 출력하며, 앱 종료(`handleOnDestroy`) 시 정리됩니다.
- **개선 필요성**: 게임 중 전화가 오거나 다른 미디어 앱으로 전환할 때 BGM이 계속 겹쳐 들릴 수 있습니다.
- **개선 방안**:
  - `AudioManager.requestAudioFocus()` 리스너를 연결해 통화·타 앱 오디오 재생 시 BGM을 자동 일시정지/덕킹하고 복귀 시 부드럽게 페이드인.
  - `OnDeviceTtsPlugin`에 `handleOnPause()` / `handleOnResume()` 훅과 "화면 꺼짐 시 BGM 유지" 토글 옵션 추가.

#### 2.3 블루투스 스피커 끝부분 끊김 방지용 꼬리 무음 패딩
- **현재 동작**: 마지막 절의 DSP 처리 후 곧바로 `track.stop()`을 호출합니다.
- **개선 필요성**: 일부 블루투스 스피커/사운드바는 스트림 종료 직전 80~150ms 버퍼를 조기 컷오프해 내레이터 잔향 끝부분이 미세하게 끊길 수 있습니다.
- **개선 방안**: 스트림 종료 직전 150ms 무음 버퍼를 기록하고 짧은 드레인 대기 후 `stop()`을 호출하도록 보완.

---

### P2 (중간 · 감정 표현 확장 및 게임 진행 UX 고도화)

#### 2.4 LAN 미니 PC 고표현 로컬 TTS ↔ Android 온디바이스 하이브리드 라우팅
- **현재 한계**: `Supertonic 3 int8`(122MB)은 비자기회귀 Flow-Matching 경량 모델이므로, `DramaticProsodyEngine` + `AudioDramaDsp` + `BGM 오토덕킹`으로 분위기 몰입도를 크게 끌어올려도 **단어별 강세·울먹임·웃음·속삭이는 발성 자체**에는 소형 모델 고유의 한계가 존재합니다.
- **개선 방안**:
  - 같은 Wi-Fi의 미니 PC(GPU 또는 Apple Silicon)에 `CosyVoice 2`, `Fish-Speech`, `Qwen3-TTS` 같은 **감정/레퍼런스 클로닝 지원 로컬 TTS**를 OpenAI 호환 서버로 연동.
  - Android 앱에서 "LAN 고표현 TTS 우선 → 연결 불가 시 온디바이스 ONNX 자동 폴백" 하이브리드 모드를 추가해 집/모임방에서는 성우급 연기를, 외부/오프라인에서는 온디바이스 엔진을 끊김 없이 사용.

#### 2.5 무GM 방장용 "무스포일러 음성 큐 스크립트" 내보내기 옵션
- **현재 동작**: `ExportFormat.VOICE_SCRIPT`는 GM 진행용으로 `06 최종 투표 · 진실 공개` 섹션에 진범과 범행 요약을 포함합니다.
- **개선 방안**: 무GM(플레이어끼리 진행) 모드에서도 방장이 Android 보이스 큐보드를 안전하게 쓸 수 있도록 `?exclude_spoilers=true` 쿼리 파라미터(진범·범행 요약 제외, 도입/단서/페이즈 안내만 포함)를 추가.

#### 2.6 데스크톱 웹 브라우저용 절차적 BGM 오토덕킹 확장
- **현재 동작**: GM 데스크의 `큐 대본` 탭에서 효과음(SFX 5종)은 PC 브라우저(Web Audio API)와 Android 네이티브 모두 지원하지만, 배경음 BGM 오토덕킹은 Android 네이티브(`AmbientSoundEngine`)에서만 동작합니다.
- **개선 방안**: `frontend/src/lib/native-tts.ts`의 Web Audio 폴백에 동일한 3종 절차적 BGM(`storm_rain`, `clock_mansion`, `tension_pulse`)과 `audio-player.ts` 재생 상태 연동 자동 덕킹을 추가해 PC 단독 진행 시에도 동일한 오디오 드라마 경험을 제공.

---

### P3 (중장기 · 품질 보증 및 편의성)

#### 2.7 Android Kotlin 순수 JVM 단위 테스트 추가
- **현재 상태**: Kotlin 오디오 엔진은 Gradle 컴파일 검증으로 정합성을 확인했습니다.
- **개선 방안**: `android-app/android/app/src/test/`에 JUnit 단위 테스트를 추가해 아래 항목을 자동 회귀 검증:
  - `DramaticProsodyEngine.planSegments()`: `[pause:500]` 파싱, 말줄임표 휴지, 85자 초과 장문 분할, 속도 범위 클램핑(`0.68..1.42`).
  - `AudioDramaDsp.process()`: 전 프로필 출력 샘플이 `[-1.0f, 1.0f]` 범위 내에 있으며 `NaN`/`Infinity`가 발생하지 않음을 검증.

#### 2.8 Android 파일 공유(Share Intent) 및 스크립트 프리셋 슬롯 관리
- **현재 상태**: Android 앱의 텍스트 스크립트는 `localStorage` 단일 슬롯에 저장되며, 복사/붙여넣기 또는 `.txt` 파일 선택으로 교체합니다.
- **개선 방안**:
  - 여러 시나리오 대본을 앱 내부에 목록으로 저장·전환할 수 있는 **대본 보관함(다중 슬롯)** 추가.
  - 카카오톡·구글 드라이브·파일 앱에서 `.txt` 대본을 "공유하기 → 머더미스테리 보이스 큐보드"로 바로 열 수 있도록 Android `ACTION_SEND`/`ACTION_VIEW` Intent 필터 추가.
