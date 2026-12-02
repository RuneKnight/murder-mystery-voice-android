#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
APP_DIR="$(cd "${SCRIPT_DIR}/.." && pwd)"
LIBS_DIR="${APP_DIR}/android/app/libs"
SHERPA_VERSION="2.0.3"
AAR_NAME="sherpa-onnx-${SHERPA_VERSION}.aar"
AAR_PATH="${LIBS_DIR}/${AAR_NAME}"
AAR_URL="https://github.com/k2-fsa/sherpa-onnx/releases/download/v${SHERPA_VERSION}/${AAR_NAME}"

mkdir -p "${LIBS_DIR}"

if [[ -f "${AAR_PATH}" && -s "${AAR_PATH}" ]]; then
  echo "[sherpa-onnx] Already present: ${AAR_PATH}"
  exit 0
fi

echo "[sherpa-onnx] Downloading ${AAR_NAME} from GitHub Releases..."
curl -fL --retry 3 --retry-delay 2 -o "${AAR_PATH}.tmp" "${AAR_URL}"
mv "${AAR_PATH}.tmp" "${AAR_PATH}"
echo "[sherpa-onnx] Downloaded $(du -h "${AAR_PATH}" | cut -f1) -> ${AAR_PATH}"
