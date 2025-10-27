#!/usr/bin/env bash
set -euo pipefail

PORT=${1:-8989}
LOG_FILE=/tmp/ideals-server.log

# Prefer Community edition binary if present (no license requirement), else fall back to Ultimate
IDEA_BIN="/Applications/IntelliJ IDEA CE.app/Contents/MacOS/idea"
if [[ ! -x "$IDEA_BIN" ]]; then
  IDEA_BIN="/Applications/IntelliJ IDEA.app/Contents/MacOS/idea"
fi
CONFIG_DIR="$HOME/.ideals-headless/config"
SYSTEM_DIR="$HOME/.ideals-headless/system"
if [[ -x "$IDEA_BIN" ]]; then
  mkdir -p "$CONFIG_DIR/plugins" "$SYSTEM_DIR"
  echo "[IdeaLS] Using config=$CONFIG_DIR system=$SYSTEM_DIR" | tee "$LOG_FILE"
  echo "[IdeaLS] Launching installed IntelliJ: $IDEA_BIN (tcp:${PORT}) headless" | tee -a "$LOG_FILE"
  echo "[IdeaLS] Plugins in config/plugins:" | tee -a "$LOG_FILE"
  ls -al "$CONFIG_DIR/plugins" | tee -a "$LOG_FILE"
  # Force JDK 17 for Gradle/project import
  export JAVA_HOME="$HOME/.sdkman/candidates/java/17.0.14-tem"
  export PATH="$JAVA_HOME/bin:$PATH"
  echo "[IdeaLS] JAVA_HOME=$JAVA_HOME" | tee -a "$LOG_FILE"
  exec "$IDEA_BIN" \
    -Didea.config.path="$CONFIG_DIR" \
    -Didea.system.path="$SYSTEM_DIR" \
    -Didea.plugins.path="$CONFIG_DIR/plugins" \
    -Didea.log.path="$SYSTEM_DIR/log" \
    lsp-server tcp "$PORT" >> "$LOG_FILE" 2>&1
fi

# Fallback: use Gradle runner (requires Community edition to avoid license check)
export JAVA_HOME="${JAVA_HOME:-$HOME/.sdkman/candidates/java/21.0.8-amzn}"
export PATH="$JAVA_HOME/bin:$PATH"

cd "$(dirname "$0")/server"
echo "[IdeaLS] JAVA_HOME=$JAVA_HOME" | tee "$LOG_FILE"
echo "[IdeaLS] Gradle runIde fallback (tcp:${PORT})" | tee -a "$LOG_FILE"
./gradlew --no-daemon runIde --args="lsp-server tcp ${PORT}" 2>&1 | tee -a "$LOG_FILE"


