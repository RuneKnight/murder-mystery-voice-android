(function () {
  const DEFAULT_SCRIPT_TEXT = `# 상황: 01 도입 · 폭풍의 등대 저택 | bgm: storm_rain | sfx: thunder
[사건 내레이터 | 화자:0 | 감정:엄숙함 | sfx:thunder] 폭풍이 몰아치는 밤... [pause:550] 서해 외딴 섬의 백등도 등대 저택에서 모든 전력이 끊겼습니다.
[사건 내레이터 | 화자:0 | 감정:엄숙함] 비상등이 켜진 순간, [pause:450] 잠겨 있던 2층 서재에서 저택의 주인 한태성 회장이 쓰러진 채 발견되었습니다.
[김 집사 | 화자:4 | 감정:긴장 | sfx:door_creak] 서재 문은 분명 안쪽에서 잠겨 있었습니다! 폭풍 때문에 선착장 배도 모두 끊겼으니... [pause:450] 범인은 반드시 이 저택 안에 있습니다!

# 상황: 02 1차 조사 · 현장의 단서 | bgm: clock_mansion | sfx: clue_chime
[단서 안내 | 화자:0 | 감정:긴장 | sfx:clue_chime] 1차 조사가 시작되었습니다. 서재 벽시계의 태엽이 밤 22시 00분에 강제로 멈춰 있습니다. [pause:450] 시계 뒷면에서는 짙은 기계 기름 냄새가 납니다.
[한서연 변호사 | 화자:1 | 감정:차분함] 멈춘 시계만으로 사망 시각을 단정할 수는 없어요. [pause:350] 21시 40분경, 복도에서 서재 쪽으로 향하던 발소리를 들은 사람이 분명 있을 겁니다.
[박도현 주치의 | 화자:8 | 감정:엄숙함] 체온 저하 속도로 볼 때 실제 범행 시각은 22시가 아닙니다. 누군가 알리바이를 만들기 위해 시계를 의도적으로 조작했습니다.

# 상황: 03 은밀한 1:1 밀담 | bgm: clock_mansion
[윤지민 비서 | 화자:7 | 감정:은밀함] 잠깐만요... 아무도 듣지 않을 때 말씀드릴 게 있어요. [pause:500] 사실 21시 50분에 서재 열쇠 꾸러미가 감쪽같이 사라졌었습니다.
[이진우 후계자 | 화자:2 | 감정:은밀함] 그 얘기는 아직 전체 토론에서 꺼내지 마세요... [pause:450] 저 역시 회장님과 유언장 문제로 다툰 직후라 오해받기 딱 좋습니다.

# 상황: 04 2차 조사 · 추궁과 반박 | bgm: tension_pulse | sfx: clock_strike
[단서 안내 | 화자:0 | 감정:긴장 | sfx:clock_strike] 2차 핵심 단서가 공개되었습니다! 창고 구석에서 기름이 묻은 흰 면장갑과 찢어진 유언장 사본이 발견되었습니다.
[강유진 기자 | 화자:5 | 감정:긴장] 이건 우연이 아니에요! [pause:350] 21시 45분부터 22시 사이, 유일하게 알리바이를 증명해 줄 증인이 없는 분이 바로 당신이잖아요!
[이진우 후계자 | 화자:2 | 감정:분노] 말도 안 되는 소리 하지 마세요! [pause:350] 저는 그 시간에 1층 응접실에 있었습니다! 저를 범인으로 몰아가는 진짜 목적이 뭡니까!

# 상황: 05 최후의 진실 공개 | bgm: tension_pulse | sfx: verdict_hit
[사건 내레이터 | 화자:0 | 감정:극적임 | sfx:verdict_hit] 모든 투표가 마감되었습니다... [pause:650] 이제 멈춰 있던 22시의 시계가 다시 움직이며, 오늘 밤의 진짜 진실이 드러납니다.`;

  const STORAGE_SCRIPT_KEY = "mmm_android_script_text_v1";
  const STORAGE_QUALITY_KEY = "mmm_android_drama_quality";
  const STORAGE_DSP_KEY = "mmm_android_drama_dsp";

  const BGM_LABELS = {
    off: "꺼짐",
    storm_rain: "폭풍 빗소리",
    clock_mansion: "저택 시계",
    tension_pulse: "긴장 심장음",
  };

  const SFX_LABELS = {
    thunder: "천둥",
    door_creak: "문 열림",
    clue_chime: "단서 발견",
    clock_strike: "시계 종",
    verdict_hit: "반전/선고",
  };

  const noticeEl = document.getElementById("notice");
  const topEngineStatusEl = document.getElementById("top-engine-status");
  const serverUrlInput = document.getElementById("server-url");
  const engineSummaryEl = document.getElementById("engine-summary");
  const modelListEl = document.getElementById("model-list");
  const speakerSelect = document.getElementById("speaker-select");
  const moodSelect = document.getElementById("mood-select");
  const sfxBeforeSelect = document.getElementById("sfx-before-select");
  const sampleTextEl = document.getElementById("sample-text");
  const speakMetaEl = document.getElementById("speak-meta");

  const dramaQualityEl = document.getElementById("drama-quality");
  const dramaDspToggle = document.getElementById("drama-dsp-toggle");
  const dramaAutoBgmToggle = document.getElementById("drama-auto-bgm");
  const bgmVolumeEl = document.getElementById("bgm-volume");
  const bgmVolumeLabelEl = document.getElementById("bgm-volume-label");
  const cuePlaybackMetaEl = document.getElementById("cue-playback-meta");
  const scenePillsEl = document.getElementById("scene-pills");
  const sceneCounterEl = document.getElementById("scene-counter");
  const sceneMetaTextEl = document.getElementById("scene-meta-text");
  const btnSceneBgm = document.getElementById("btn-scene-bgm");
  const cueListEl = document.getElementById("cue-list");

  const scriptEditorCard = document.getElementById("script-editor-card");
  const scriptTextInput = document.getElementById("script-text-input");
  const scriptFileInput = document.getElementById("script-file-input");

  let parsedScenes = [];
  let activeSceneIdx = 0;
  let activeCueId = null;
  let nextCueCursorByScene = {};
  let playedCueIds = new Set();
  let sceneAutoRunToken = 0;
  let currentBgm = "off";

  function getPlugin() {
    return window.Capacitor && window.Capacitor.Plugins
      ? window.Capacitor.Plugins.OnDeviceTts
      : null;
  }

  function showNotice(text, isError) {
    noticeEl.textContent = text;
    noticeEl.classList.toggle("error", Boolean(isError));
    noticeEl.classList.add("visible");
  }

  function clearNotice() {
    noticeEl.classList.remove("visible");
  }

  function switchTab(tabId) {
    document.querySelectorAll(".nav-tab").forEach((btn) => {
      btn.classList.toggle("active", btn.dataset.tab === tabId);
    });
    document.querySelectorAll(".tab-panel").forEach((panel) => {
      panel.classList.toggle("active", panel.id === "panel-" + tabId);
    });
  }

  function stableHash(str) {
    let h = 2166136261;
    for (let i = 0; i < str.length; i += 1) {
      h ^= str.charCodeAt(i);
      h = Math.imul(h, 16777619);
    }
    return h >>> 0;
  }

  function inferSpeakerId(speakerName) {
    const clean = (speakerName || "").trim();
    if (!clean || /내레이터|진행|단서|안내|시스템/.test(clean)) return 0;
    return 1 + (stableHash(clean) % 9);
  }

  function normalizeBgm(raw) {
    const v = (raw || "").trim().toLowerCase();
    if (["storm_rain", "rain", "storm", "폭풍", "빗소리"].includes(v)) return "storm_rain";
    if (["clock_mansion", "clock", "mansion", "시계", "저택"].includes(v)) return "clock_mansion";
    if (["tension_pulse", "tension", "pulse", "heartbeat", "긴장", "심장"].includes(v)) return "tension_pulse";
    return "off";
  }

  function normalizeSfx(raw) {
    const v = (raw || "").trim().toLowerCase();
    if (["thunder", "천둥", "번개"].includes(v)) return "thunder";
    if (["door_creak", "door", "문", "문소리"].includes(v)) return "door_creak";
    if (["clue_chime", "clue", "chime", "단서"].includes(v)) return "clue_chime";
    if (["clock_strike", "clock", "종소리"].includes(v)) return "clock_strike";
    if (["verdict_hit", "verdict", "hit", "반전", "선고"].includes(v)) return "verdict_hit";
    return "";
  }

  /**
   * Parses unified text script format into situations (scenes) and playable cues.
   */
  function parseVoiceScript(rawText) {
    const lines = (rawText || "").replace(/\r\n/g, "\n").split("\n");
    const scenes = [];
    let currentScene = null;
    let cueSerial = 0;

    function ensureScene() {
      if (!currentScene) {
        currentScene = {
          id: "scene-0",
          title: "기본 상황",
          bgm: "off",
          sfx: "",
          cues: [],
        };
        scenes.push(currentScene);
      }
      return currentScene;
    }

    for (let i = 0; i < lines.length; i += 1) {
      const trimmed = lines[i].trim();
      if (!trimmed || trimmed.startsWith("//")) continue;

      if (trimmed.startsWith("#")) {
        const body = trimmed.replace(/^#+\s*/, "").replace(/^상황\s*:\s*/, "");
        const parts = body.split("|").map((p) => p.trim());
        const title = parts[0] || "상황 " + (scenes.length + 1);
        let bgm = "off";
        let sfx = "";
        for (let pIdx = 1; pIdx < parts.length; pIdx += 1) {
          const kv = parts[pIdx].split(":");
          if (kv.length < 2) continue;
          const k = kv[0].trim().toLowerCase();
          const v = kv.slice(1).join(":").trim();
          if (k === "bgm" || k === "배경음") bgm = normalizeBgm(v);
          if (k === "sfx" || k === "효과음") sfx = normalizeSfx(v);
        }
        currentScene = {
          id: "scene-" + scenes.length,
          title,
          bgm,
          sfx,
          cues: [],
        };
        scenes.push(currentScene);
        continue;
      }

      const scene = ensureScene();
      const bracketMatch = /^\[([^\]]+)]\s*(.+)$/.exec(trimmed);
      if (bracketMatch) {
        const metaParts = bracketMatch[1].split("|").map((s) => s.trim()).filter(Boolean);
        const dialogue = bracketMatch[2].trim();
        const speaker = metaParts[0] || "사건 내레이터";
        let speakerId = inferSpeakerId(speaker);
        let mood = /내레이터|단서|안내/.test(speaker) ? "엄숙함" : "차분함";
        let sfx = "";
        let speed = 1.0;

        for (let mIdx = 1; mIdx < metaParts.length; mIdx += 1) {
          const token = metaParts[mIdx];
          const sep = token.indexOf(":");
          if (sep === -1) {
            mood = token;
            continue;
          }
          const key = token.slice(0, sep).trim().toLowerCase();
          const val = token.slice(sep + 1).trim();
          if (key === "화자" || key === "sid" || key === "speaker") {
            const parsedNum = Number(val);
            if (!Number.isNaN(parsedNum)) speakerId = Math.max(0, Math.min(9, Math.floor(parsedNum)));
          } else if (key === "감정" || key === "mood" || key === "톤") {
            mood = val || mood;
          } else if (key === "sfx" || key === "효과음") {
            sfx = normalizeSfx(val);
          } else if (key === "속도" || key === "speed") {
            const parsedSpd = Number(val);
            if (!Number.isNaN(parsedSpd)) speed = Math.max(0.7, Math.min(1.4, parsedSpd));
          }
        }

        cueSerial += 1;
        scene.cues.push({
          id: "cue-" + cueSerial,
          indexInScene: scene.cues.length,
          speaker,
          speakerId,
          mood,
          sfx,
          speed,
          text: dialogue,
        });
      } else {
        cueSerial += 1;
        scene.cues.push({
          id: "cue-" + cueSerial,
          indexInScene: scene.cues.length,
          speaker: "사건 내레이터",
          speakerId: 0,
          mood: "엄숙함",
          sfx: "",
          speed: 1.0,
          text: trimmed,
        });
      }
    }

    return scenes.filter((s) => s.cues.length > 0);
  }

  function updateBgmButtons(activePreset) {
    currentBgm = activePreset;
    document.querySelectorAll("[data-bgm]").forEach((btn) => {
      btn.classList.toggle("active", btn.dataset.bgm === activePreset);
    });
  }

  async function applyAmbient(preset, volumePercent) {
    const vol = (typeof volumePercent === "number" ? volumePercent : Number(bgmVolumeEl.value || "28")) / 100;
    bgmVolumeLabelEl.textContent = "볼륨 " + Math.round(vol * 100) + "%";
    updateBgmButtons(preset);
    const plugin = getPlugin();
    if (!plugin || !plugin.setAmbient) return;
    try {
      await plugin.setAmbient({ preset, volume: vol });
    } catch (err) {
      showNotice("배경음 설정 실패: " + (err && err.message ? err.message : String(err)), true);
    }
  }

  async function triggerSfx(sfxId) {
    if (!sfxId) return;
    const plugin = getPlugin();
    if (!plugin || !plugin.playSfx) {
      showNotice("효과음 [" + (SFX_LABELS[sfxId] || sfxId) + "]은 Android APK에서 실시간 합성 재생됩니다.", false);
      return;
    }
    try {
      await plugin.playSfx({ sfxId });
    } catch (err) {
      showNotice("효과음 재생 실패: " + (err && err.message ? err.message : String(err)), true);
    }
  }

  function renderScenesAndCues() {
    if (parsedScenes.length === 0) {
      scenePillsEl.innerHTML = "";
      cueListEl.innerHTML = '<p class="meta">표시할 대사 큐가 없습니다. 텍스트 스크립트를 입력해 주세요.</p>';
      sceneCounterEl.textContent = "0개 큐";
      return;
    }

    if (activeSceneIdx >= parsedScenes.length) activeSceneIdx = 0;
    const scene = parsedScenes[activeSceneIdx];

    scenePillsEl.innerHTML = "";
    parsedScenes.forEach((sc, idx) => {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = "scene-pill" + (idx === activeSceneIdx ? " active" : "");
      btn.textContent = sc.title + " (" + sc.cues.length + ")";
      btn.addEventListener("click", () => {
        activeSceneIdx = idx;
        renderScenesAndCues();
        if (dramaAutoBgmToggle.checked && sc.bgm && sc.bgm !== "off") {
          void applyAmbient(sc.bgm);
        }
      });
      scenePillsEl.appendChild(btn);
    });

    const totalCues = parsedScenes.reduce((acc, s) => acc + s.cues.length, 0);
    sceneCounterEl.textContent = scene.cues.length + "개 큐 (전체 " + totalCues + ")";

    const bgmName = BGM_LABELS[scene.bgm] || "꺼짐";
    const sfxName = scene.sfx ? SFX_LABELS[scene.sfx] || scene.sfx : "없음";
    sceneMetaTextEl.textContent = "권장 BGM: " + bgmName + " · 오프닝 효과음: " + sfxName;

    if (scene.bgm && scene.bgm !== "off") {
      btnSceneBgm.style.display = "inline-flex";
      btnSceneBgm.textContent = "BGM [" + bgmName + "] 켜기";
    } else {
      btnSceneBgm.style.display = "none";
    }

    cueListEl.innerHTML = "";
    scene.cues.forEach((cue, idx) => {
      const card = document.createElement("article");
      const isPlaying = cue.id === activeCueId;
      const isPlayed = playedCueIds.has(cue.id);
      card.className = "cue-card" + (isPlaying ? " active" : "") + (isPlayed ? " played" : "");

      const moodBadgeClass = /긴장|분노|억울/.test(cue.mood)
        ? "badge badge-red"
        : /은밀|속삭/.test(cue.mood)
          ? "badge badge-slate"
          : "badge badge-warn";

      const displayText = cue.text.replace(/\[(?:pause|휴지)\s*:\s*(\d+)\s*]/gi, " ⏸$1ms ");
      const sfxBadge = cue.sfx
        ? '<span class="badge">SFX: ' + (SFX_LABELS[cue.sfx] || cue.sfx) + "</span>"
        : "";

      card.innerHTML = `
        <div class="row-between">
          <div class="row" style="gap: 5px">
            <span class="badge">#${idx + 1}</span>
            <strong style="font-size: 13px">${escapeHtml(cue.speaker)}</strong>
            <span class="badge">화자 ${cue.speakerId}</span>
            <span class="${moodBadgeClass}">${escapeHtml(cue.mood)}</span>
            ${sfxBadge}
            ${isPlayed ? '<span class="badge badge-ok">재생됨</span>' : ""}
          </div>
          <button type="button" class="btn ${isPlaying ? "btn-secondary" : "btn-primary"} btn-sm" data-play-cue="${cue.id}">
            ${isPlaying ? "재생 중..." : "이 대사 재생 ▶"}
          </button>
        </div>
        <p class="cue-text">${escapeHtml(displayText)}</p>
      `;

      const playBtn = card.querySelector("[data-play-cue]");
      playBtn.addEventListener("click", () => {
        sceneAutoRunToken += 1; // Cancel any sequential run when user taps a specific cue
        void playSingleCue(scene, cue, idx);
      });

      cueListEl.appendChild(card);
    });
  }

  function escapeHtml(str) {
    return String(str)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;");
  }

  async function speakTextWithDramaOptions(options) {
    const plugin = getPlugin();
    const quality = dramaQualityEl.value || "balanced";
    const dspEnabled = Boolean(dramaDspToggle.checked);

    if (!plugin) {
      // Desktop browser preview fallback
      if ("speechSynthesis" in window) {
        window.speechSynthesis.cancel();
        const plain = options.text.replace(/\[(?:pause|휴지)\s*:\s*\d+\s*]/gi, " ");
        await new Promise((resolve) => {
          const u = new SpeechSynthesisUtterance(plain);
          u.lang = "ko-KR";
          u.rate = options.speed || 1.0;
          u.onend = () => resolve();
          u.onerror = () => resolve();
          window.speechSynthesis.speak(u);
        });
      }
      return { engine: "web-speech-preview", latencyMs: 0, speakerId: options.speakerId || 0, dspProfile: "preview", segmentCount: 1 };
    }

    return plugin.speak({
      text: options.text,
      speakerId: options.speakerId ?? 0,
      speed: options.speed ?? 1.0,
      mood: options.mood || "",
      quality,
      dspEnabled,
      sfxBefore: options.sfxBefore || "",
    });
  }

  async function playSingleCue(scene, cue, idxInScene) {
    clearNotice();
    activeCueId = cue.id;
    nextCueCursorByScene[scene.id] = idxInScene + 1;
    cuePlaybackMetaEl.textContent = cue.speaker + " (" + cue.mood + ") 합성·재생 중...";
    renderScenesAndCues();

    try {
      const res = await speakTextWithDramaOptions({
        text: cue.text,
        speakerId: cue.speakerId,
        speed: cue.speed,
        mood: cue.mood,
        sfxBefore: cue.sfx,
      });
      playedCueIds.add(cue.id);
      cuePlaybackMetaEl.textContent =
        "완료 · " +
        res.engine +
        " · 첫음 " +
        res.latencyMs +
        "ms · " +
        (res.segmentCount || 1) +
        "절 · DSP:" +
        (res.dspProfile || "off");
    } catch (err) {
      cuePlaybackMetaEl.textContent = "오류";
      showNotice("큐 재생 실패: " + (err && err.message ? err.message : String(err)), true);
    } finally {
      if (activeCueId === cue.id) {
        activeCueId = null;
      }
      renderScenesAndCues();
    }
  }

  async function playNextCueInActiveScene() {
    const scene = parsedScenes[activeSceneIdx];
    if (!scene || scene.cues.length === 0) return;
    sceneAutoRunToken += 1;
    const cursor = nextCueCursorByScene[scene.id] || 0;
    const idx = cursor < scene.cues.length ? cursor : 0;
    await playSingleCue(scene, scene.cues[idx], idx);
  }

  async function playWholeActiveScene() {
    const scene = parsedScenes[activeSceneIdx];
    if (!scene || scene.cues.length === 0) return;
    const myToken = ++sceneAutoRunToken;
    if (dramaAutoBgmToggle.checked && scene.bgm && scene.bgm !== "off") {
      await applyAmbient(scene.bgm);
    }
    const startIdx = (nextCueCursorByScene[scene.id] || 0) < scene.cues.length
      ? (nextCueCursorByScene[scene.id] || 0)
      : 0;

    for (let i = startIdx; i < scene.cues.length; i += 1) {
      if (sceneAutoRunToken !== myToken) break;
      await playSingleCue(scene, scene.cues[i], i);
      if (sceneAutoRunToken !== myToken) break;
    }
  }

  async function stopAllVoice() {
    sceneAutoRunToken += 1;
    activeCueId = null;
    const plugin = getPlugin();
    if (plugin && plugin.stop) {
      await plugin.stop();
    } else if ("speechSynthesis" in window) {
      window.speechSynthesis.cancel();
    }
    cuePlaybackMetaEl.textContent = "음성 정지됨";
    speakMetaEl.textContent = "재생 정지됨";
    renderScenesAndCues();
  }

  function loadInitialScript() {
    const saved = window.localStorage.getItem(STORAGE_SCRIPT_KEY);
    const scriptText = saved && saved.trim() ? saved : DEFAULT_SCRIPT_TEXT;
    scriptTextInput.value = scriptText;
    parsedScenes = parseVoiceScript(scriptText);
    activeSceneIdx = 0;
    nextCueCursorByScene = {};
    playedCueIds = new Set();
    renderScenesAndCues();
  }

  function loadDramaPreferences() {
    const savedQ = window.localStorage.getItem(STORAGE_QUALITY_KEY);
    if (savedQ) dramaQualityEl.value = savedQ;
    const savedDsp = window.localStorage.getItem(STORAGE_DSP_KEY);
    if (savedDsp !== null) dramaDspToggle.checked = savedDsp === "true";
  }

  function normalizeUrl(raw) {
    const trimmed = (raw || "").trim().replace(/\/+$/, "");
    if (!trimmed) return "";
    if (!/^https?:\/\//i.test(trimmed)) return "http://" + trimmed;
    return trimmed;
  }

  async function loadServerUrl() {
    const plugin = getPlugin();
    if (plugin && plugin.getServerUrl) {
      try {
        const res = await plugin.getServerUrl();
        if (res && res.url) {
          serverUrlInput.value = res.url;
          return;
        }
      } catch (_err) {
        // Fallback below
      }
    }
    const stored = window.localStorage.getItem("mmm_android_server_url") || "";
    serverUrlInput.value = stored || "http://192.168.0.10:3000";
  }

  async function saveServerUrl(url) {
    window.localStorage.setItem("mmm_android_server_url", url);
    const plugin = getPlugin();
    if (plugin && plugin.setServerUrl) {
      await plugin.setServerUrl({ url });
    }
  }

  function renderModels(status) {
    const models = status.models || [];
    const activeModelId = status.activeModelId || "";
    const engineLabel = status.activeModelInstalled
      ? "온디바이스 ONNX 활성 (" + activeModelId + ")"
      : status.systemTtsReady
        ? "Android 시스템 TTS 대기 (모델 다운로드 권장)"
        : "초기화 중";
    engineSummaryEl.textContent = engineLabel;
    topEngineStatusEl.textContent = status.activeModelInstalled
      ? "ONNX 준비 완료 · " + activeModelId
      : "ONNX 모델 미설치 (시스템 TTS 폴백 중)";

    if (status.ambientPreset) {
      updateBgmButtons(status.ambientPreset);
    }

    modelListEl.innerHTML = "";
    models.forEach((m) => {
      const wrap = document.createElement("div");
      wrap.className = "model-item";

      const badgeClass = m.installed
        ? m.id === activeModelId
          ? "badge badge-ok"
          : "badge"
        : "badge badge-warn";
      const badgeText = m.installed
        ? m.id === activeModelId
          ? "사용 중 (설치됨)"
          : "설치됨"
        : "미설치 · " + m.sizeMb + "MB";

      wrap.innerHTML = `
        <div class="row-between" style="margin-bottom: 4px">
          <strong style="font-size: 13px">${escapeHtml(m.displayName)}</strong>
          <span class="${badgeClass}">${badgeText}</span>
        </div>
        <p class="meta" style="margin: 0 0 8px">${escapeHtml(m.description)}</p>
        <div class="row" data-actions="${m.id}"></div>
        <div class="progress-track" id="prog-wrap-${m.id}" style="display:none">
          <div class="progress-fill" id="prog-fill-${m.id}"></div>
        </div>
        <p class="meta" id="prog-text-${m.id}" style="margin: 4px 0 0; display:none"></p>
      `;

      const actionsEl = wrap.querySelector('[data-actions="' + m.id + '"]');
      if (!m.installed) {
        const dlBtn = document.createElement("button");
        dlBtn.type = "button";
        dlBtn.className = "btn btn-primary btn-sm";
        dlBtn.textContent = "모델 다운로드 (" + m.sizeMb + "MB)";
        dlBtn.addEventListener("click", () => void handleDownload(m.id, dlBtn));
        actionsEl.appendChild(dlBtn);
      } else {
        if (m.id !== activeModelId) {
          const useBtn = document.createElement("button");
          useBtn.type = "button";
          useBtn.className = "btn btn-primary btn-sm";
          useBtn.textContent = "이 모델 활성화";
          useBtn.addEventListener("click", () => void handleSelectModel(m.id));
          actionsEl.appendChild(useBtn);
        }
        const delBtn = document.createElement("button");
        delBtn.type = "button";
        delBtn.className = "btn btn-secondary btn-sm";
        delBtn.textContent = "삭제";
        delBtn.addEventListener("click", () => void handleDelete(m.id));
        actionsEl.appendChild(delBtn);
      }

      modelListEl.appendChild(wrap);
    });

    speakerSelect.innerHTML = "";
    const speakers = status.speakers || [{ id: 0, label: "화자 0 · 기본 내레이터" }];
    speakers.forEach((sp) => {
      const opt = document.createElement("option");
      opt.value = String(sp.id);
      opt.textContent = sp.label;
      speakerSelect.appendChild(opt);
    });
  }

  async function refreshStatus() {
    const plugin = getPlugin();
    if (!plugin) {
      engineSummaryEl.textContent = "웹 브라우저 미리보기 모드 (Android APK에서 ONNX·DSP·BGM 활성화)";
      topEngineStatusEl.textContent = "브라우저 미리보기 모드";
      modelListEl.innerHTML =
        '<p class="meta">Android APK에서 실행하면 Sherpa-ONNX 한국어 모델과 DSP/배경음 엔진이 동작합니다.</p>';
      speakerSelect.innerHTML = '<option value="0">화자 0 · 브라우저 미리보기</option>';
      return;
    }

    try {
      const status = await plugin.getStatus();
      renderModels(status);
    } catch (err) {
      showNotice("상태 조회 실패: " + (err && err.message ? err.message : String(err)), true);
    }
  }

  async function handleDownload(modelId, buttonEl) {
    const plugin = getPlugin();
    if (!plugin) return;
    buttonEl.disabled = true;
    const progWrap = document.getElementById("prog-wrap-" + modelId);
    const progText = document.getElementById("prog-text-" + modelId);
    if (progWrap) progWrap.style.display = "block";
    if (progText) {
      progText.style.display = "block";
      progText.textContent = "다운로드 준비 중...";
    }
    try {
      await plugin.downloadModel({ modelId });
      showNotice("온디바이스 모델 설치가 완료되었습니다. 이제 큐보드에서 바로 연기 재생을 체험해 보세요.", false);
      await refreshStatus();
    } catch (err) {
      showNotice("모델 다운로드 실패: " + (err && err.message ? err.message : String(err)), true);
      buttonEl.disabled = false;
    }
  }

  async function handleSelectModel(modelId) {
    const plugin = getPlugin();
    if (!plugin) return;
    try {
      await plugin.selectModel({ modelId });
      showNotice("활성 온디바이스 모델을 변경했습니다.", false);
      await refreshStatus();
    } catch (err) {
      showNotice("모델 변경 실패: " + (err && err.message ? err.message : String(err)), true);
    }
  }

  async function handleDelete(modelId) {
    const plugin = getPlugin();
    if (!plugin) return;
    try {
      await plugin.deleteModel({ modelId });
      showNotice("온디바이스 모델을 삭제했습니다.", false);
      await refreshStatus();
    } catch (err) {
      showNotice("모델 삭제 실패: " + (err && err.message ? err.message : String(err)), true);
    }
  }

  async function navigateToServer(suffix) {
    const url = normalizeUrl(serverUrlInput.value);
    if (!url) {
      showNotice("접속할 머더미스테리 작업실 서버 주소를 입력해 주세요.", true);
      return;
    }
    await saveServerUrl(url);
    window.location.href = url + (suffix || "");
  }

  // Event bindings: Tabs
  document.querySelectorAll(".nav-tab").forEach((btn) => {
    btn.addEventListener("click", () => switchTab(btn.dataset.tab));
  });
  document.getElementById("btn-jump-models").addEventListener("click", () => switchTab("setup"));

  // Drama quality & DSP preference persistence
  dramaQualityEl.addEventListener("change", () => {
    window.localStorage.setItem(STORAGE_QUALITY_KEY, dramaQualityEl.value);
  });
  dramaDspToggle.addEventListener("change", () => {
    window.localStorage.setItem(STORAGE_DSP_KEY, dramaDspToggle.checked ? "true" : "false");
  });

  // BGM & SFX Soundboard
  document.querySelectorAll("[data-bgm]").forEach((btn) => {
    btn.addEventListener("click", () => void applyAmbient(btn.dataset.bgm));
  });
  bgmVolumeEl.addEventListener("input", () => {
    void applyAmbient(currentBgm, Number(bgmVolumeEl.value));
  });
  document.querySelectorAll("[data-sfx]").forEach((btn) => {
    btn.addEventListener("click", () => void triggerSfx(btn.dataset.sfx));
  });

  // Cue Deck Controls
  document.getElementById("btn-next-cue").addEventListener("click", () => void playNextCueInActiveScene());
  document.getElementById("btn-play-scene").addEventListener("click", () => void playWholeActiveScene());
  document.getElementById("btn-stop-all").addEventListener("click", () => void stopAllVoice());
  btnSceneBgm.addEventListener("click", () => {
    const scene = parsedScenes[activeSceneIdx];
    if (scene && scene.bgm) void applyAmbient(scene.bgm);
  });

  // Script Editor & File Import
  document.getElementById("btn-toggle-editor").addEventListener("click", () => {
    const isVisible = scriptEditorCard.style.display !== "none";
    scriptEditorCard.style.display = isVisible ? "none" : "block";
  });

  document.getElementById("btn-apply-script").addEventListener("click", () => {
    const raw = (scriptTextInput.value || "").trim();
    const scenes = parseVoiceScript(raw);
    if (scenes.length === 0) {
      showNotice("인식된 대사 큐가 없습니다. 한 줄 이상의 대사를 입력해 주세요.", true);
      return;
    }
    window.localStorage.setItem(STORAGE_SCRIPT_KEY, raw);
    parsedScenes = scenes;
    activeSceneIdx = 0;
    nextCueCursorByScene = {};
    playedCueIds = new Set();
    renderScenesAndCues();
    scriptEditorCard.style.display = "none";
    showNotice("스크립트를 적용했습니다 (" + scenes.length + "개 상황).", false);
  });

  scriptFileInput.addEventListener("change", (ev) => {
    const file = ev.target.files && ev.target.files[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => {
      const content = String(reader.result || "");
      scriptTextInput.value = content;
      const scenes = parseVoiceScript(content);
      if (scenes.length > 0) {
        window.localStorage.setItem(STORAGE_SCRIPT_KEY, content);
        parsedScenes = scenes;
        activeSceneIdx = 0;
        nextCueCursorByScene = {};
        playedCueIds = new Set();
        renderScenesAndCues();
        showNotice("파일 [" + file.name + "]에서 " + scenes.length + "개 상황을 불러왔습니다.", false);
      } else {
        showNotice("파일에서 대사 큐를 찾지 못했습니다.", true);
      }
    };
    reader.readAsText(file, "utf-8");
    ev.target.value = "";
  });

  document.getElementById("btn-copy-script").addEventListener("click", async () => {
    try {
      await navigator.clipboard.writeText(scriptTextInput.value || "");
      showNotice("텍스트 스크립트를 클립보드에 복사했습니다.", false);
    } catch (_err) {
      showNotice("클립보드 복사에 실패했습니다. 텍스트 상자에서 직접 복사해 주세요.", true);
    }
  });

  document.getElementById("btn-reset-sample").addEventListener("click", () => {
    scriptTextInput.value = DEFAULT_SCRIPT_TEXT;
    window.localStorage.setItem(STORAGE_SCRIPT_KEY, DEFAULT_SCRIPT_TEXT);
    parsedScenes = parseVoiceScript(DEFAULT_SCRIPT_TEXT);
    activeSceneIdx = 0;
    nextCueCursorByScene = {};
    playedCueIds = new Set();
    renderScenesAndCues();
    showNotice("기본 머더미스테리 샘플 스크립트로 복원했습니다.", false);
  });

  // Freeform Line Director Controls
  function insertPauseTag(ms) {
    const tag = " [pause:" + ms + "] ";
    const start = sampleTextEl.selectionStart || sampleTextEl.value.length;
    const end = sampleTextEl.selectionEnd || sampleTextEl.value.length;
    sampleTextEl.value = sampleTextEl.value.slice(0, start) + tag + sampleTextEl.value.slice(end);
    sampleTextEl.focus();
  }
  document.getElementById("btn-insert-pause-400").addEventListener("click", () => insertPauseTag(400));
  document.getElementById("btn-insert-pause-800").addEventListener("click", () => insertPauseTag(800));

  const btnSpeak = document.getElementById("btn-speak");
  btnSpeak.addEventListener("click", async () => {
    const text = (sampleTextEl.value || "").trim();
    if (!text) {
      showNotice("낭독할 문장을 입력해 주세요.", true);
      return;
    }
    btnSpeak.disabled = true;
    speakMetaEl.textContent = "오디오 드라마 합성 중...";
    try {
      const res = await speakTextWithDramaOptions({
        text,
        speakerId: Number(speakerSelect.value || "0"),
        speed: 1.0,
        mood: moodSelect.value,
        sfxBefore: sfxBeforeSelect.value,
      });
      speakMetaEl.textContent =
        "엔진: " +
        res.engine +
        " · 첫음 " +
        res.latencyMs +
        "ms · " +
        (res.segmentCount || 1) +
        "절 · DSP:" +
        (res.dspProfile || "off");
    } catch (err) {
      speakMetaEl.textContent = "";
      showNotice("음성 변환 실패: " + (err && err.message ? err.message : String(err)), true);
    } finally {
      btnSpeak.disabled = false;
    }
  });

  document.getElementById("btn-stop").addEventListener("click", () => void stopAllVoice());

  // Server & Models Tab Controls
  document.getElementById("btn-save-url").addEventListener("click", async () => {
    const url = normalizeUrl(serverUrlInput.value);
    if (!url) {
      showNotice("올바른 서버 주소를 입력해 주세요.", true);
      return;
    }
    await saveServerUrl(url);
    showNotice("서버 주소를 저장했습니다: " + url, false);
  });
  document.getElementById("btn-open-app").addEventListener("click", () => void navigateToServer(""));
  document.getElementById("btn-open-join").addEventListener("click", () => void navigateToServer("/join"));
  document.getElementById("btn-refresh-status").addEventListener("click", () => void refreshStatus());

  // Native progress listener
  const plugin = getPlugin();
  if (plugin && plugin.addListener) {
    plugin.addListener("downloadProgress", (ev) => {
      const fill = document.getElementById("prog-fill-" + ev.modelId);
      const txt = document.getElementById("prog-text-" + ev.modelId);
      const wrap = document.getElementById("prog-wrap-" + ev.modelId);
      if (wrap) wrap.style.display = "block";
      if (fill) fill.style.width = Math.max(2, Math.min(100, ev.percent || 0)) + "%";
      if (txt) {
        txt.style.display = "block";
        txt.textContent = ev.message || ev.percent + "%";
      }
    });
  }

  loadDramaPreferences();
  loadInitialScript();
  void loadServerUrl();
  void refreshStatus();
})();
