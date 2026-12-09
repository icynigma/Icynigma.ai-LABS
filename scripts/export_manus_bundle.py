#!/usr/bin/env python3
"""
Builds icynigma-manus-web-export.zip (with a real standalone .git repository
and commit history on branch 'main' so Manus can read git commits directly)
and icynigma-controlroom-full-release.zip (full monorepo + .git history).
"""

from __future__ import annotations

import os
import shutil
import subprocess
import tempfile
import zipfile


MANUS_ROOT_README = """# Icynigma.ai [R.I] v2.1 FROSTBITE — Manus Web Export

This standalone export places the verified React 19 + Vite 6 + Tailwind CSS v4 Web Edition
and a complete `.git/` repository (`main` branch) at the archive root so **Manus** can
read the Git commits, install, test, and deploy immediately:

```bash
git log --oneline
npm install
npm run lint
npm test
npm run build
```

Included Guides:
- `MANUS_UPGRADE_PROMPT.md` — Direct prompt for Manus
- `MANUS_WEB_APP_MASTER_GUIDE.md` — Full architecture & Web/Android parity spec
- `ICYNIGMA_MANUS_WEB_APP_MASTER_GUIDE.pdf` — Formatted 5-page PDF manual
"""


def run_git(cwd: str, *args: str) -> None:
    subprocess.run(["git", *args], cwd=cwd, check=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE)


def build_manus_export_zip(out_zip: str = "icynigma-manus-web-export.zip") -> int:
    web_root = "web-app"
    skip_dirs = {"node_modules", "dist", ".vite", "coverage", ".git"}
    skip_files = {"tsconfig.tsbuildinfo", ".DS_Store"}

    with tempfile.TemporaryDirectory(prefix="manus_git_stage_") as stage:
        # 1. Copy core web-app files into staging dir
        for root, dirs, files in os.walk(web_root):
            dirs[:] = [d for d in dirs if d not in skip_dirs]
            rel_dir = os.path.relpath(root, web_root)
            target_dir = stage if rel_dir == "." else os.path.join(stage, rel_dir)
            os.makedirs(target_dir, exist_ok=True)
            for fname in sorted(files):
                if fname in skip_files:
                    continue
                shutil.copy2(os.path.join(root, fname), os.path.join(target_dir, fname))

        # 2. Initialize standalone Git repo inside staging dir with semantic commits
        run_git(stage, "init", "-b", "main")
        run_git(stage, "config", "user.name", "inomokgoko")
        run_git(stage, "config", "user.email", "inomokgoko@gmail.com")

        with open(os.path.join(stage, ".gitignore"), "w", encoding="utf-8") as f:
            f.write("node_modules/\ndist/\n.vite/\n*.tsbuildinfo\n.env\n")
        with open(os.path.join(stage, "README.md"), "w", encoding="utf-8") as f:
            f.write(MANUS_ROOT_README)

        # Commit 1: Core SPA, themes, and components
        run_git(
            stage,
            "add",
            ".gitignore",
            "README.md",
            "index.html",
            "package.json",
            "package-lock.json",
            "tsconfig.json",
            "vite.config.ts",
            "public",
            "vercel.json",
            "src/index.css",
            "src/main.tsx",
            "src/types",
            "src/components",
            "src/App.tsx",
        )
        run_git(
            stage,
            "commit",
            "-m",
            "feat(web-app): scaffold React 19 + Vite 6 + Tailwind v4 UI with 4 Liquid Glass 3D themes",
        )

        # Commit 2: IndexedDB Graphify, WebDataSyncWorker, AI router, ControlRoom, CodeReddit & tests
        run_git(stage, "add", "src/storage", "src/sync", "src/services", "src/__tests__")
        run_git(
            stage,
            "commit",
            "-m",
            "feat(sync): add IndexedDB Graphify stores, WebDataSyncWorker, ControlRoom & CodeReddit audit",
        )

        # Include .replit, replit.nix & documentation
        doc_copies = {
            "docs/MANUS_UPGRADE_PROMPT.md": "MANUS_UPGRADE_PROMPT.md",
            "docs/MANUS_WEB_APP_MASTER_GUIDE.md": "MANUS_WEB_APP_MASTER_GUIDE.md",
            "docs/ICYNIGMA_MANUS_WEB_APP_MASTER_GUIDE.pdf": "ICYNIGMA_MANUS_WEB_APP_MASTER_GUIDE.pdf",
            "docs/UNIVERSAL_AI_PLATFORMS_PROMPT.md": "UNIVERSAL_AI_PLATFORMS_PROMPT.md",
            ".replit": ".replit",
            "replit.nix": "replit.nix",
        }
        for src, dst in doc_copies.items():
            if os.path.exists(src):
                shutil.copy2(src, os.path.join(stage, dst))
        run_git(stage, "add", "MANUS_UPGRADE_PROMPT.md", "MANUS_WEB_APP_MASTER_GUIDE.md", "ICYNIGMA_MANUS_WEB_APP_MASTER_GUIDE.pdf", "UNIVERSAL_AI_PLATFORMS_PROMPT.md", ".replit", "replit.nix")
        run_git(
            stage,
            "commit",
            "-m",
            "docs(replit): add Replit config (.replit, replit.nix), universal AI prompt & guides",
        )

        # Package complete staged repo including .git/
        count = 0
        with zipfile.ZipFile(out_zip, "w", compression=zipfile.ZIP_DEFLATED) as zf:
            for root, dirs, files in os.walk(stage):
                dirs.sort()
                for fname in sorted(files):
                    full = os.path.join(root, fname)
                    arc = os.path.relpath(full, stage)
                    zf.write(full, arc)
                    count += 1

    with zipfile.ZipFile(out_zip, "r") as zf:
        bad = zf.testzip()
        if bad is not None:
            raise RuntimeError(f"Corrupted ZIP entry in {out_zip}: {bad}")
    print(f"MANUS_EXPORT_OK: {out_zip} ({count} files including .git/, {os.path.getsize(out_zip)} bytes)")
    return count


def build_full_release_zip(out_zip: str = "icynigma-controlroom-full-release.zip") -> int:
    excluded_dirs = {".gradle", ".kotlin", "build", ".build-outputs", "node_modules", "dist", ".aistudio"}
    excluded_files = {".env", "local.properties", "debug.keystore", out_zip, "tsconfig.tsbuildinfo"}

    count = 0
    with zipfile.ZipFile(out_zip, "w", compression=zipfile.ZIP_DEFLATED) as zf:
        for root, dirs, files in os.walk("."):
            rel_root = os.path.relpath(root, ".")
            parts = set(rel_root.split(os.sep)) if rel_root != "." else set()
            dirs[:] = sorted(d for d in dirs if d not in excluded_dirs)
            if parts & excluded_dirs:
                continue
            for fname in sorted(files):
                if fname in excluded_files or fname.endswith(".zip"):
                    continue
                full = os.path.join(root, fname)
                arc = os.path.relpath(full, ".")
                zf.write(full, arc)
                count += 1

    with zipfile.ZipFile(out_zip, "r") as zf:
        bad = zf.testzip()
        if bad is not None:
            raise RuntimeError(f"Corrupted ZIP entry in {out_zip}: {bad}")
    print(f"FULL_RELEASE_OK: {out_zip} ({count} files, {os.path.getsize(out_zip)} bytes)")
    return count


if __name__ == "__main__":
    build_manus_export_zip()
    build_full_release_zip()
