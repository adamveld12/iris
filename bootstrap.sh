#!/usr/bin/env bash
# One-time setup: installs mise if missing, then the toolchain and Android SDK.
set -euo pipefail
cd "$(dirname "$0")"
export PATH="$HOME/.local/bin:$PATH"
command -v mise >/dev/null || curl -fsSL https://mise.run | sh
eval "$(mise activate bash)"
mise trust
mise install
mise run setup
echo "Done. Next: mise run build"
