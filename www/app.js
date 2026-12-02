(function () {
  const noticeEl = document.getElementById("notice");
  const serverUrlInput = document.getElementById("server-url");
  const engineSummaryEl = document.getElementById("engine-summary");
  const modelListEl = document.getElementById("model-list");
  const speakerSelect = document.getElementById("speaker-select");
  const moodSelect = document.getElementById("mood-select");
  const sampleTextEl = document.getElementById("sample-text");
  const speakMetaEl = document.getElementById("speak-meta");

  const btnOpenApp = document.getElementById("btn-open-app");
  const btnOpenJoin = document.getElementById("btn-open-join");
  const btnSaveUrl = document.getElementById("btn-save-url");
  const btnRefresh = document.getElementById("btn-refresh-status");
  const btnSpeak = document.getElementById("btn-speak");
  const btnStop = document.getElementById("btn-stop");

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

  function normalizeUrl(raw) {
    const trimmed = (raw || "").trim().replace(/\/+$/, "");
    if (!trimmed) return "";
    if (!/^https?:\/\//i.test(trimmed)) {
      return "http://" + trimmed;
    }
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
        // Fallback to localStorage below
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
        ? "Android 시스템 한국어 TTS 대기 (모델 다운로드 시 ONNX 자동 전환)"
        : "초기화 중";
    engineSummaryEl.textContent = engineLabel;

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
        <div class="row" style="justify-content: space-between; margin-bottom: 4px">
          <strong style="font-size: 13.5px">${m.displayName}</strong>
          <span class="${badgeClass}">${badgeText}</span>
        </div>
        <p class="meta" style="margin: 0 0 8px">${m.description}</p>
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
        dlBtn.className = "btn btn-primary";
        dlBtn.textContent = "모델 다운로드 (" + m.sizeMb + "MB)";
        dlBtn.addEventListener("click", () => handleDownload(m.id, dlBtn));
        actionsEl.appendChild(dlBtn);
      } else {
        if (m.id !== activeModelId) {
          const useBtn = document.createElement("button");
          useBtn.type = "button";
          useBtn.className = "btn btn-primary";
          useBtn.textContent = "이 모델 활성화";
          useBtn.addEventListener("click", () => handleSelectModel(m.id));
          actionsEl.appendChild(useBtn);
        }
        const delBtn = document.createElement("button");
        delBtn.type = "button";
        delBtn.className = "btn btn-secondary";
        delBtn.textContent = "삭제";
        delBtn.addEventListener("click", () => handleDelete(m.id));
        actionsEl.appendChild(delBtn);
      }

      modelListEl.appendChild(wrap);
    });

    speakerSelect.innerHTML = "";
    const speakers = status.speakers || [
      { id: 0, label: "화자 0 · 기본 내레이터" },
    ];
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
      engineSummaryEl.textContent = "웹 브라우저 미리보기 모드 (Android 앱에서 실행 시 ONNX 활성화)";
      modelListEl.innerHTML =
        '<p class="meta">Capacitor Android 네이티브 플러그인이 감지되지 않았습니다. APK로 실행하면 온디바이스 모델을 다운로드하고 실행할 수 있습니다.</p>';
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
      showNotice("온디바이스 모델 설치가 완료되었습니다. 이제 오프라인에서도 음성 변환이 가능합니다.", false);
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

  btnSaveUrl.addEventListener("click", async () => {
    const url = normalizeUrl(serverUrlInput.value);
    if (!url) {
      showNotice("올바른 서버 주소를 입력해 주세요.", true);
      return;
    }
    await saveServerUrl(url);
    showNotice("서버 주소를 저장했습니다: " + url, false);
  });

  btnOpenApp.addEventListener("click", () => void navigateToServer(""));
  btnOpenJoin.addEventListener("click", () => void navigateToServer("/join"));
  btnRefresh.addEventListener("click", () => void refreshStatus());

  btnSpeak.addEventListener("click", async () => {
    const text = (sampleTextEl.value || "").trim();
    if (!text) {
      showNotice("낭독할 문장을 입력해 주세요.", true);
      return;
    }
    const plugin = getPlugin();
    if (!plugin) {
      if ("speechSynthesis" in window) {
        window.speechSynthesis.cancel();
        const u = new SpeechSynthesisUtterance(text);
        u.lang = "ko-KR";
        window.speechSynthesis.speak(u);
      }
      return;
    }
    btnSpeak.disabled = true;
    speakMetaEl.textContent = "온디바이스 모델로 음성 생성 중...";
    try {
      const res = await plugin.speak({
        text,
        speakerId: Number(speakerSelect.value || "0"),
        speed: 1.0,
        mood: moodSelect.value,
      });
      speakMetaEl.textContent =
        "엔진: " + res.engine + " · 생성 " + res.latencyMs + "ms · 화자 #" + res.speakerId;
    } catch (err) {
      speakMetaEl.textContent = "";
      showNotice("음성 변환 실패: " + (err && err.message ? err.message : String(err)), true);
    } finally {
      btnSpeak.disabled = false;
    }
  });

  btnStop.addEventListener("click", async () => {
    const plugin = getPlugin();
    if (plugin && plugin.stop) {
      await plugin.stop();
      speakMetaEl.textContent = "재생 정지됨";
    } else if ("speechSynthesis" in window) {
      window.speechSynthesis.cancel();
    }
  });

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

  void loadServerUrl();
  void refreshStatus();
})();
