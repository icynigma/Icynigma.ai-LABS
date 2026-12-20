#!/usr/bin/env bash
set -euo pipefail

# Helper to mirror the complete Icynigma.ai Git repository (all branches + all tags)
# to a Gitea remote cleanly.
# Usage:
#   bash scripts/mirror_to_gitea.sh https://gitea.example.com/<owner>/<repo>.git
#   bash scripts/mirror_to_github.sh ... # or set GITEA_REMOTE_URL env var
#   bash scripts/mirror_to_gitea.sh      # uses existing 'gitea' remote

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$REPO_ROOT"

if [[ ! -d ".git" ]]; then
    echo "Initializing Git repository on branch 'main'..."
    git init -b main
    git config user.name "${GIT_AUTHOR_NAME:-inomokgoko}"
    git config user.email "${GIT_AUTHOR_EMAIL:-inomokgoko@gmail.com}"
    git add -A
    git commit -m "chore: initial Icynigma.ai Android + Web + Firebase release"
fi

TARGET_URL="${1:-${GITEA_REMOTE_URL:-}}"

if [[ -n "$TARGET_URL" ]]; then
    if git remote get-url gitea >/dev/null 2>&1; then
        git remote set-url gitea "$TARGET_URL"
    else
        git remote add gitea "$TARGET_URL"
    fi
fi

if ! git remote get-url gitea >/dev/null 2>&1; then
    echo "Error: No 'gitea' remote configured."
    echo "Pass your Gitea repository URL:"
    echo "  bash scripts/mirror_to_gitea.sh https://<gitea-host>/<owner>/<repo>.git"
    echo "Or configure it manually:"
    echo "  git remote add gitea https://<gitea-host>/<owner>/<repo>.git"
    echo "  git push gitea --all && git push gitea --tags"
    exit 1
fi

echo "Mirroring all branches and tags to Gitea ($(git remote get-url gitea))..."
git push gitea --all --force-with-lease
git push gitea --tags --force-with-lease
echo "Gitea mirror completed successfully."
