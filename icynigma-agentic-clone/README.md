# Icynigma.ai — Standalone Dual-Agent Clone

A self-contained, runnable clone of **Icynigma.ai** operating as a **Dual-Agent AI Bot** combining:

- **Mistral AI Agents & Conversations API** (`POST /v1/agents`, `POST /v1/conversations`, fallback `POST /v1/chat/completions`)
- **Firebase Agentic Agents** (**Firebase AI Logic** `gemini-4-hydrogen` + `gemini-3.5-flash-lite` fallback, authenticated via **Firebase App Check**)
- **Shared Canonical Tool Registry** across Memory Vault, Prompt Templates, Live Web Search & Page Reader, MCP/REST Connectors, and Speech Synthesis / Voice Controls
- **Full Icynigma.ai Parity**: All 5 Frostbite crew personas (`THE ORACLE`, `THE ROGUE`, `THE FORGE`, `THE EYE`, `THE PULSE`), slash commands (`/oracle`..`/pulse`, `/council`, `/remember`, `/memories`, `/forget`, `/save`, `/read`, `/mcp`, `/new`, `/help`), 4 Liquid Glass 3D themes + Hacker Terminal override, adaptive mobile/tablet/desktop layout, and Node CLI + Android Kotlin blueprints.

## Quick Start

1. Copy `.env.example` to `.env` (never commit `.env` to git) and fill in your credentials — or enter them in the **AI Studio Secrets panel**:
   - `MISTRAL_API_KEY` — enables **Mistral AI Agents** and one-click **Sync 5 Agents** in Studio.
   - `VITE_FIREBASE_PROJECT_ID` & `VITE_FIREBASE_API_KEY` — enables **Firebase AI Logic** with **App Check** (no `GEMINI_API_KEY` is needed).
   - Optional multi-provider keys (`OPENAI_API_KEY`, `CLAUDE_API_KEY`, `DEEPSEEK_API_KEY`, `GROQ_API_KEY`, etc.) match the main Icynigma.ai app.
2. Install dependencies and start the standalone Web UI:
   ```bash
   npm install
   npm run dev
   ```
3. Run tests, typecheck, and production build:
   ```bash
   npm run lint
   npm test
   npm run build
   ```
4. Run headlessly via the Node CLI:
   ```bash
   MISTRAL_API_KEY=your_key node --experimental-strip-types cli/agentBot.ts "Remember I prefer concise code"
   ```

## Security & Secret Handling

- **Zero hardcoded API keys**: All credentials are injected from environment variables, AI Studio Secrets, or `BuildConfig` (Android blueprint).
- **Placeholder sanitization**: Values like `placeholder`, `your_*`, or `changeme` are automatically ignored.
- **Masked Readiness Panel**: Settings shows only status badges (`configured`, `placeholder`, `missing`, `app check ready`) — never raw secret strings.
- **Safe Tool Sandbox**: Web reader blocks unsafe schemes (`javascript:`, `file:`, `data:`), loopback/local IPs, and cloud metadata endpoints (`169.254.169.254`, `metadata.google.internal`).
