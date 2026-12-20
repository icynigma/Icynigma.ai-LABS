#!/usr/bin/env bash
set -euo pipefail

# Helper to push Icynigma.ai (Android + Web + Firebase config) to GitHub safely.
# Automatically initializes Git and creates an initial commit if .git was stripped
# during workspace export or container snapshot restore.
# Usage:
#   bash scripts/push_to_github.sh https://github.com/<owner>/<repo>.git
#   bash scripts/push_to_github.sh   # uses existing 'origin' remote

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$REPO_ROOT"

if [[ ! -d ".git" ]]; then
    echo "Initializing Git repository on branch 'main'..."
    git init -b main
    git config user.name "${GIT_AUTHOR_NAME:-inomokgoko}"
    git config user.email "${GIT_AUTHOR_EMAIL:-inomokgoko@gmail.com}"
    git add -A
    git commit -m "chore: initial Icynigma.ai Android + Web + Firebase release"
elif ! git rev-parse --verify HEAD >/dev/null 2>&1; then
    git add -A
    git commit -m "chore: initial Icynigma.ai Android + Web + Firebase release"
fi

TARGET_URL="${1:-}"

if [[ -n "$TARGET_URL" ]]; then
    if git remote get-url origin >/dev/null 2>&1; then
        git remote set-url origin "$TARGET_URL"
    else
        git remote add origin "$TARGET_URL"
    fi
fi

if ! git remote get-url origin >/dev/null 2>&1; then
    echo "Error: No 'origin' remote configured."
    echo "Create & push public repo with gh CLI:"
    echo "  gh repo create Icynigma.ai-LABS --public --source=. --remote=origin --push"
    echo "Or pass an existing GitHub URL:"
    echo "  bash scripts/push_to_github.sh https://github.com/<your-username>/Icynigma.ai-LABS.git"
    exit 1
fi

git branch -M main
echo "Pushing branch 'main' and tags to $(git remote get-url origin)..."
git push -u origin main --tags
echo "GitHub push completed successfully."
