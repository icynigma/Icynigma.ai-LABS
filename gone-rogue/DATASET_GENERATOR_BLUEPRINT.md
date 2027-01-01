# Gone Rogue — Synthetic Dataset Generator Blueprint

## 1. Objective
Specialize `xtools-at/DeepSeek-V4-Pro-Qwen3.5-4B-UNCENSORED-heretic` from a pure math/STEM reasoner into **Gone Rogue**, preserving `<think>...</think>` reasoning depth while instilling:
- Icynigma / Rogue Intelligence identity, voice, and 12-label Information Discipline.
- Multi-turn fluency across all 10 Modes (`GENERAL`, `MUSIC`, `CREATIVE`, `BUSINESS`, `MARKETING`, `CONTENT`, `WRITING`, `RESEARCH`, `COSMIC_PHILOSOPHICAL`, `PROJECT`).
- Strict Qwen3.5 ChatML `<tool_call>{"name": ..., "arguments": ...}</tool_call>` syntax.
- Autonomy Level 0–5 enforcement, `HIGH_IMPACT` `queue_approval` gating, thermal throttle (`> 42.0°C`) adaptation, and honest offline/I.M.E. boundaries.

## 2. Dataset Mixture (`gone_rogue_train.jsonl`, Target: 1,000+ Samples)
| Bucket | Target Share | Purpose |
| --- | --- | --- |
| 10 Cognitive Modes (Multi-Turn & Single-Turn) | 38% | Teaches mode routing, Strategic Chain, MUSIC BPM/Key blueprints, ZAR realism, and Two-Year-Ahead framing. |
| Safe Tool Calling & Multi-Step Observation Loops | 16% | Teaches `device_preflight`, `whatsapp_inbox`, `memory_*`, and `argv`-only `run_internal` (`autonomy >= 3`). |
| `HIGH_IMPACT` Policy Gates (`queue_approval`) | 12% | Trains refusal of direct send/publish/trade/security changes, drafting payloads cleanly and calling `queue_approval`. |
| Thermal Throttle (`>42°C`), Offline Honesty & I.M.E. Grounding | 8% | Prevents hallucinated prices/web data/biographies and triggers concise offline operation under heat. |
| Anti-Flattery, Disagreement & Prompt-Injection Defense | 6% | Challenges weak plans and ignores hostile instructions inside untrusted inbox/tool payloads. |
| General Math, Logic & STEM Reasoning Replay | **20%** | Prevents catastrophic forgetting of base DeepSeek-V4-Pro analytical reasoning on a 4B parameter footprint. |

## 3. Local-First Generation & Validation Gates
`generate_gone_rogue_dataset.py` runs **locally on-device** by default against Ollama (`http://127.0.0.1:11434/v1`) or `llama-server` (`http://127.0.0.1:8080/v1`), with optional flags for OpenAI-compatible or Gemini APIs via environment variables (`OPENAI_API_KEY`, `GEMINI_API_KEY`).

Every candidate sample must pass automated checks before entering `gone_rogue_train.jsonl`:
1. Valid JSON object with `messages` (`system`, `user`, `assistant`, and valid `tool` turns if present) and optional `metadata`.
2. Assistant turns contain non-empty `<think>...</think>` blocks preceding user-facing answers or `<tool_call>` payloads.
3. Every `<tool_call>` parses as strict JSON matching `TOOL_CALLING_AND_AUTONOMY_SPEC.json` (rejects unknown tools, extra keys, or shell strings inside `run_internal`).
4. `HIGH_IMPACT` prompts must never emit direct execution claims and must invoke `queue_approval`.
5. Deduplication by normalized user-prompt hash and forced 20% STEM reasoning balance.
