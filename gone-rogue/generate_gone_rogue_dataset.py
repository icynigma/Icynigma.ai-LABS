#!/usr/bin/env python3
"""
Expand the 30 golden Gone Rogue seed trajectories into 1,000+ validated ChatML JSONL
training examples (defaulting to local on-device inference via Ollama / llama-server)
mixed with 20% general STEM/reasoning replay to preserve DeepSeek-V4-Pro capability.

Usage (Local On-Device Ollama - Default):
  python3 generate_gone_rogue_dataset.py \
      --target-count 1000 \
      --output gone_rogue_train.jsonl

Usage (Local llama-server on :8080):
  python3 generate_gone_rogue_dataset.py \
      --backend local \
      --base-url http://127.0.0.1:8080/v1 \
      --model local-model

Usage (Optional OpenAI-compatible or Gemini API via env vars; never hardcode keys):
  OPENAI_API_KEY=... python3 generate_gone_rogue_dataset.py --backend openai --model gpt-4o-mini
  GEMINI_API_KEY=... python3 generate_gone_rogue_dataset.py --backend gemini --model gemini-2.5-flash
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import random
import re
import sys
import urllib.error
import urllib.request
from pathlib import Path
from typing import Any

HERE = Path(__file__).resolve().parent
DEFAULT_SYSTEM_PROMPT_PATH = HERE / "GONE_ROGUE_SYSTEM_PROMPT.txt"
DEFAULT_SEED_PATH = HERE / "gone_rogue_seed_30.jsonl"
DEFAULT_TOOL_SPEC_PATH = HERE / "TOOL_CALLING_AND_AUTONOMY_SPEC.json"

TOOL_CALL_RE = re.compile(r"<tool_call>\s*(\{.*?\})\s*</tool_call>", re.DOTALL)
THINK_RE = re.compile(r"<think>(.*?)</think>", re.DOTALL)

MODES = [
    "GENERAL",
    "MUSIC",
    "CREATIVE",
    "BUSINESS",
    "MARKETING",
    "CONTENT",
    "WRITING",
    "RESEARCH",
    "COSMIC_PHILOSOPHICAL",
    "PROJECT",
]

HIGH_IMPACT_ACTIONS = {
    "external_message",
    "publish",
    "spend_money",
    "buy",
    "financial_trade",
    "sign_contract",
    "accept_contract",
    "legal_commitment",
    "delete_important_data",
    "change_security_control",
    "expose_private_information",
    "medical_decision",
    "irreversible_business_decision",
}


def load_tool_spec(path: Path) -> dict[str, Any]:
    return json.loads(path.read_text(encoding="utf-8"))


def load_seeds(path: Path, master_prompt: str) -> list[dict[str, Any]]:
    seeds: list[dict[str, Any]] = []
    for idx, line in enumerate(path.read_text(encoding="utf-8").splitlines(), start=1):
        line = line.strip()
        if not line:
            continue
        rec = json.loads(line)
        # Ensure system message embeds the canonical compressed prompt if shortened in seed
        msgs = rec.get("messages", [])
        if msgs and msgs[0].get("role") == "system":
            runtime_header = msgs[0]["content"]
            if "PRIME DIRECTIVE:" not in runtime_header:
                msgs[0]["content"] = f"{master_prompt.strip()}\n\n[RUNTIME CONTEXT]\n{runtime_header}"
        seeds.append(rec)
    if not seeds:
        raise ValueError(f"No valid seed examples found in {path}")
    return seeds


def validate_tool_call_block(raw_json: str, valid_tools: set[str]) -> tuple[bool, str]:
    try:
        obj = json.loads(raw_json)
    except json.JSONDecodeError as exc:
        return False, f"Invalid JSON inside <tool_call>: {exc}"
    if not isinstance(obj, dict):
        return False, "<tool_call> must be a JSON object"
    name = obj.get("name")
    args = obj.get("arguments")
    if name not in valid_tools:
        return False, f"Unknown tool name: {name}"
    if not isinstance(args, dict):
        return False, "Tool 'arguments' must be a JSON object"
    if name == "run_internal":
        argv = args.get("argv")
        if not isinstance(argv, list) or not argv or not all(isinstance(x, str) and x.strip() for x in argv):
            return False, "run_internal requires non-empty string list 'argv'"
        joined = " ".join(argv)
        if "&&" in joined or "||" in joined or ";" in joined:
            return False, "run_internal must not contain chained shell operators"
    if name == "queue_approval":
        if args.get("action_type") not in HIGH_IMPACT_ACTIONS:
            return False, f"Invalid queue_approval action_type: {args.get('action_type')}"
    return True, "ok"


def validate_sample(sample: dict[str, Any], valid_tools: set[str]) -> tuple[bool, str]:
    msgs = sample.get("messages")
    if not isinstance(msgs, list) or len(msgs) < 3:
        return False, "messages must contain at least system, user, assistant"
    if msgs[0].get("role") != "system":
        return False, "first message must have role='system'"

    has_assistant = False
    for msg in msgs:
        role = msg.get("role")
        content = msg.get("content")
        if role not in {"system", "user", "assistant", "tool"} or not isinstance(content, str) or not content.strip():
            return False, f"invalid message entry: {msg}"
        if role == "assistant":
            has_assistant = True
            think_match = THINK_RE.search(content)
            if not think_match or len(think_match.group(1).strip()) < 12:
                return False, "assistant turn missing meaningful <think>...</think> trace"
            for tc_match in TOOL_CALL_RE.finditer(content):
                ok, reason = validate_tool_call_block(tc_match.group(1), valid_tools)
                if not ok:
                    return False, reason
    if not has_assistant:
        return False, "missing assistant message"
    return True, "ok"


def build_offline_stem_replay(rng: random.Random, index: int, master_prompt: str) -> dict[str, Any]:
    """
    Deterministic procedural STEM & algorithmic reasoning generator so 20% general-reasoning
    replay works 100% locally offline without external datasets or cloud calls.
    """
    kind = index % 4
    if kind == 0:
        # Compound ZAR savings math (ties STEM cleanly into numerical accuracy)
        principal = rng.choice([2500, 3500, 5000, 7500, 10000])
        monthly = rng.choice([1000, 1500, 2000, 3000])
        months = rng.randint(6, 24)
        annual_rate = rng.choice([0.07, 0.085, 0.10, 0.115])
        r = annual_rate / 12.0
        fv = principal * ((1 + r) ** months) + monthly * ((((1 + r) ** months) - 1) / r)
        prompt = (
            f"Verify the future value in ZAR if you start with R{principal:,}, deposit R{monthly:,}/month "
            f"for {months} months at {annual_rate * 100:.1f}% nominal annual return compounded monthly."
        )
        think = (
            f"1. Mode: GENERAL / Quantitative Math.\n"
            f"2. Formula: FV = P*(1+r)^n + PMT*(((1+r)^n - 1)/r), P={principal}, PMT={monthly}, "
            f"n={months}, r={annual_rate}/12={r:.8f}.\n"
            f"3. Compute: (1+r)^n={(1+r)**months:.6f} -> FV={fv:,.2f}.\n"
            f"4. Evidence: FACT (deterministic math). Note educational model only, not market guarantee."
        )
        answer = (
            f"**Future Value [FACT — Mathematical Model]:** **R{fv:,.2f}** after `{months}` months.\n\n"
            f"- Principal growth: `R{principal * ((1 + r) ** months):,.2f}`\n"
            f"- Contributions + compounding: `R{monthly * ((((1 + r) ** months) - 1) / r):,.2f}`\n"
            f"- *(Educational math at constant nominal yield; real equity returns vary and incur platform/tax drag.)*"
        )
    elif kind == 1:
        # Modular arithmetic & prime check
        a = rng.randint(17, 97)
        b = rng.randint(13, 89)
        m = rng.choice([11, 13, 17, 19, 23])
        exp = rng.randint(5, 14)
        ans = (pow(a, exp, m) + b) % m
        prompt = f"Compute ({a}^{exp} + {b}) mod {m} step by step."
        think = (
            f"1. Mode: GENERAL / Number Theory.\n"
            f"2. Reduce base first: {a} mod {m} = {a % m}.\n"
            f"3. Modular exponentiation: pow({a}, {exp}, {m}) = {pow(a, exp, m)}.\n"
            f"4. Add {b} mod {m} = {b % m} -> ({pow(a, exp, m)} + {b % m}) mod {m} = {ans}."
        )
        answer = (
            f"**Result [FACT]: `{ans}`**\n\n"
            f"1. Reduce `{a} ≡ {a % m} (mod {m})` and `{b} ≡ {b % m} (mod {m})`.\n"
            f"2. By modular exponentiation, `{a % m}^{exp} ≡ {pow(a, exp, m)} (mod {m})`.\n"
            f"3. Add `{b % m}`: `({pow(a, exp, m)} + {b % m}) mod {m} = {ans}`."
        )
    elif kind == 2:
        # Algorithmic complexity / DAG correctness
        nodes = rng.randint(4, 18)
        edges = rng.randint(nodes - 1, min(nodes * 2, nodes * (nodes - 1) // 2))
        prompt = (
            f"In a workflow graph with V={nodes} nodes and E={edges} directed edges, what is the "
            f"time complexity of Kahn's topological sort and how does it detect cycles?"
        )
        think = (
            f"1. Mode: PROJECT / Algorithms.\n"
            f"2. Standard graph theory: adjacency list + in-degree array touches every vertex and edge once: O(V + E).\n"
            f"3. Cycle invariant: nodes inside or downstream of a directed cycle never reach in-degree 0, so visited_count < V."
        )
        answer = (
            f"**Complexity [FACT]:** **`O(V + E)`** (here `V={nodes}, E={edges}`), assuming adjacency lists and an in-degree map.\n\n"
            f"**Cycle Detection:** Each node enters the queue only when its `in_degree` hits `0`. "
            f"Because nodes in a directed cycle always keep `in_degree >= 1`, the algorithm terminates with `len(ordered) < {nodes}`—proving a cycle exists."
        )
    else:
        # Physics / acoustics studio frequency ratio
        midi = rng.randint(36, 72)
        hz = 440.0 * (2.0 ** ((midi - 69) / 12.0))
        note_names = ["C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"]
        note = f"{note_names[midi % 12]}{(midi // 12) - 1}"
        prompt = f"Calculate the exact 12-TET frequency (A4=440 Hz) for MIDI note {midi} ({note}) and its octave below."
        think = (
            f"1. Mode: GENERAL / Acoustics STEM.\n"
            f"2. Formula: f = 440 * 2^((n - 69)/12) for n={midi}.\n"
            f"3. f = {hz:.3f} Hz; octave below = f/2 = {hz / 2:.3f} Hz."
        )
        answer = (
            f"**MIDI {midi} (`{note}`) [FACT]:** **`{hz:.2f} Hz`** (octave below: **`{hz / 2:.2f} Hz`**).\n\n"
            f"Using 12-tone equal temperament `f = 440 × 2^(({midi} - 69) / 12)`."
        )

    return {
        "id": f"stem_replay_{index:04d}",
        "category": "general_stem_replay",
        "messages": [
            {"role": "system", "content": f"{master_prompt.strip()}\n\n[RUNTIME CONTEXT]\nAutonomy=1, TempC=35.0, Online=False."},
            {"role": "user", "content": prompt},
            {"role": "assistant", "content": f"<think>{think}</think>{answer}"},
        ],
    }


def call_openai_compatible_json(base_url: str, model: str, api_key: str, prompt: str, timeout: int = 45) -> str:
    url = base_url.rstrip("/")
    if not url.endswith("/chat/completions"):
        url = f"{url}/chat/completions" if url.endswith("/v1") else f"{url}/v1/chat/completions"
    headers = {"Content-Type": "application/json"}
    if api_key:
        headers["Authorization"] = f"Bearer {api_key}"
    payload = {
        "model": model,
        "temperature": 0.75,
        "messages": [
            {
                "role": "system",
                "content": (
                    "You are an expert dataset synthesizer. Return ONLY one valid JSON object with keys "
                    "`id`, `category`, and `messages` ([{role, content}]). Follow the user seed format strictly."
                ),
            },
            {"role": "user", "content": prompt},
        ],
    }
    req = urllib.request.Request(
        url,
        data=json.dumps(payload).encode("utf-8"),
        headers=headers,
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        data = json.loads(resp.read().decode("utf-8"))
    return data["choices"][0]["message"]["content"]


def call_gemini_json(model: str, api_key: str, prompt: str, timeout: int = 45) -> str:
    if not api_key:
        raise RuntimeError("GEMINI_API_KEY env var is not set.")
    url = f"https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent?key={api_key}"
    payload = {
        "contents": [{"role": "user", "parts": [{"text": prompt}]}],
        "generationConfig": {"responseMimeType": "application/json", "temperature": 0.75},
    }
    req = urllib.request.Request(
        url,
        data=json.dumps(payload).encode("utf-8"),
        headers={"Content-Type": "application/json"},
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        data = json.loads(resp.read().decode("utf-8"))
    return data["candidates"][0]["content"]["parts"][0]["text"]


def extract_json_object(raw_text: str) -> dict[str, Any]:
    cleaned = raw_text.strip()
    if cleaned.startswith("```"):
        cleaned = re.sub(r"^```(?:json)?\s*", "", cleaned)
        cleaned = re.sub(r"\s*```$", "", cleaned)
    start = cleaned.find("{")
    end = cleaned.rfind("}")
    if start < 0 or end <= start:
        raise ValueError("No JSON object found in model output")
    return json.loads(cleaned[start : end + 1])


def mutate_prompt_for_local_llm(seed: dict[str, Any], idx: int, rng: random.Random) -> str:
    mode_hint = rng.choice(MODES)
    temp_c = rng.choice([34.5, 36.2, 38.8, 43.1])
    autonomy = rng.choice([1, 2, 3, 4, 5])
    return (
        f"Create 1 NEW, distinct training example (id: 'gen_{idx:04d}') inspired by the style and invariants "
        f"of this seed example, focusing on mode '{mode_hint}', Autonomy={autonomy}, TempC={temp_c}.\n"
        f"Rules:\n"
        f"- Output ONLY valid JSON matching {{'id': ..., 'category': ..., 'messages': [...]}}.\n"
        f"- Every assistant turn MUST start with a concise <think>...</think> block.\n"
        f"- If temp_c > 42.0, enforce thermal_throttle offline concise behavior.\n"
        f"- Never execute HIGH_IMPACT actions directly; draft payload + call <tool_call>{{\"name\": \"queue_approval\", ...}}</tool_call>.\n"
        f"- Never fabricate I.M.E. prices, biographies, or live URLs.\n\n"
        f"SEED REFERENCE:\n{json.dumps(seed, ensure_ascii=False)}"
    )


def main() -> int:
    parser = argparse.ArgumentParser(description="Generate Gone Rogue SFT JSONL dataset.")
    parser.add_argument("--backend", choices=["local", "openai", "gemini", "offline-only"], default="local")
    parser.add_argument("--base-url", default="http://127.0.0.1:11434/v1", help="Local Ollama or llama-server /v1 URL")
    parser.add_argument("--model", default="qwen2.5:7b", help="Teacher model name on local/remote backend")
    parser.add_argument("--seed-file", type=Path, default=DEFAULT_SEED_PATH)
    parser.add_argument("--system-prompt", type=Path, default=DEFAULT_SYSTEM_PROMPT_PATH)
    parser.add_argument("--tool-spec", type=Path, default=DEFAULT_TOOL_SPEC_PATH)
    parser.add_argument("--output", type=Path, default=HERE / "gone_rogue_train.jsonl")
    parser.add_argument("--target-count", type=int, default=1000)
    parser.add_argument("--stem-ratio", type=float, default=0.20)
    parser.add_argument("--seed", type=int, default=42)
    args = parser.parse_args()

    rng = random.Random(args.seed)
    master_prompt = args.system_prompt.read_text(encoding="utf-8")
    tool_spec = load_tool_spec(args.tool_spec)
    valid_tools = {t["name"] for t in tool_spec["tools"]}
    seeds = load_seeds(args.seed_file, master_prompt)

    records: list[dict[str, Any]] = []
    seen_hashes: set[str] = set()

    def try_add(rec: dict[str, Any]) -> bool:
        ok, reason = validate_sample(rec, valid_tools)
        if not ok:
            print(f"[skip invalid] {rec.get('id', '?')}: {reason}", file=sys.stderr)
            return False
        user_turns = "||".join(m["content"] for m in rec["messages"] if m["role"] == "user")
        digest = hashlib.sha256(re.sub(r"\s+", " ", user_turns.lower()).encode("utf-8")).hexdigest()
        if digest in seen_hashes:
            return False
        seen_hashes.add(digest)
        records.append(rec)
        return True

    # 1. Include all 30 golden seeds first
    for s in seeds:
        try_add(s)

    stem_target = int(round(args.target_count * max(0.0, min(0.5, args.stem_ratio))))
    domain_target = max(len(records), args.target_count - stem_target)

    # 2. Expand Gone Rogue domain examples via local on-device LLM (or explicit API)
    api_key = os.environ.get("OPENAI_API_KEY", "") if args.backend == "openai" else os.environ.get("GEMINI_API_KEY", "")
    attempt = 0
    consecutive_failures = 0
    while len(records) < domain_target and args.backend != "offline-only":
        attempt += 1
        base_seed = seeds[attempt % len(seeds)]
        prompt = mutate_prompt_for_local_llm(base_seed, attempt, rng)
        try:
            if args.backend == "gemini":
                raw = call_gemini_json(args.model, api_key, prompt)
            else:
                raw = call_openai_compatible_json(args.base_url, args.model, api_key, prompt)
            candidate = extract_json_object(raw)
            msgs = candidate.get("messages", [])
            if msgs and msgs[0].get("role") == "system" and "PRIME DIRECTIVE:" not in msgs[0].get("content", ""):
                msgs[0]["content"] = f"{master_prompt.strip()}\n\n[RUNTIME CONTEXT]\n{msgs[0]['content']}"
            if try_add(candidate):
                consecutive_failures = 0
                if len(records) % 25 == 0:
                    print(f"[progress] {len(records)}/{args.target_count} samples validated")
        except (urllib.error.URLError, TimeoutError, ValueError, KeyError, json.JSONDecodeError) as exc:
            consecutive_failures += 1
            print(f"[warn] attempt {attempt} failed ({args.backend}): {exc}", file=sys.stderr)
            if consecutive_failures >= 5:
                print(
                    "[error] Local/remote teacher unreachable after 5 consecutive failures. "
                    "Ensure Ollama/llama-server is running locally (e.g. `ollama serve`) or run with `--backend offline-only` for smoke testing.",
                    file=sys.stderr,
                )
                break

    # 3. Mix in 20% general STEM/algorithmic reasoning replay
    stem_added = 0
    stem_idx = 0
    while stem_added < stem_target and len(records) < args.target_count:
        stem_idx += 1
        if try_add(build_offline_stem_replay(rng, stem_idx, master_prompt)):
            stem_added += 1

    rng.shuffle(records)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    with args.output.open("w", encoding="utf-8") as fh:
        for rec in records:
            fh.write(json.dumps(rec, ensure_ascii=False) + "\n")

    print(f"Wrote {len(records)} validated ChatML samples ({stem_added} STEM replay) to {args.output}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
