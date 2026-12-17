#!/usr/bin/env bash
# Installs a pre-commit hook that runs gitleaks on staged changes.
set -euo pipefail
root=$(git rev-parse --show-toplevel)
hook="$root/.git/hooks/pre-commit"
cat > "$hook" <<'HOOK'
#!/usr/bin/env bash
set -euo pipefail
if ! command -v gitleaks >/dev/null 2>&1; then
  echo "pre-commit: gitleaks is not installed (https://github.com/gitleaks/gitleaks). Commit blocked." >&2
  exit 1
fi
gitleaks git --pre-commit --staged --redact --no-banner -c .gitleaks.toml
HOOK
chmod +x "$hook"
echo "pre-commit hook installed: gitleaks will scan every commit."
