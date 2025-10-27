#!/usr/bin/env bash
set -euo pipefail

SESSION_NAME=${1:-ideals-debug}
LINES=${2:-200}

log_section() {
  local title=$1
  printf "\n===== %s =====\n" "$title"
}

capture_tmux() {
  local target=$1
  if tmux has-session -t "$SESSION_NAME" 2>/dev/null; then
    if tmux list-windows -t "$SESSION_NAME" | awk '{print $2}' | sed 's/:$//' | grep -qx "$target"; then
      tmux capture-pane -pt "$SESSION_NAME:$target" -S -"$LINES" || return 1
      return 0
    fi
  fi
  return 1
}

snapshot() {
  # Server window (gradle runIde)
  log_section "tmux:$SESSION_NAME:server"
  if ! capture_tmux server; then
    echo "(tmux window missing)"
  fi

  # Server log window (tee of /tmp/ideals-server.log)
  log_section "tmux:$SESSION_NAME:server-log"
  if ! capture_tmux server-log; then
    if [[ -f /tmp/ideals-server.log ]]; then
      tail -n "$LINES" /tmp/ideals-server.log | sed -u -e 's/^/[IdeaLS] /'
    else
      echo "(no /tmp/ideals-server.log)"
    fi
  fi

  # Neovim LSP client log
  log_section "tmux:$SESSION_NAME:nvim-log"
  if ! capture_tmux nvim-log; then
    if [[ -f "$HOME/.local/state/nvim/lsp.log" ]]; then
      tail -n "$LINES" "$HOME/.local/state/nvim/lsp.log" | sed -u -e 's/^/[nvim] /'
    else
      echo "(no ~/.local/state/nvim/lsp.log)"
    fi
  fi
}

snapshot


