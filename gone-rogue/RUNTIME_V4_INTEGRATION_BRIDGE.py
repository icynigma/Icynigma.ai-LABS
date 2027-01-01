"""
Drop-in Python bridge for Icynigma v4 (`config.py`, `brain.py`, `providers.py`, `main.py`)
supporting Gone-Rogue-Qwen3.5-4B `<tool_call>` parsing, Autonomy Levels 0-5,
HIGH_IMPACT approval queueing, thermal throttling (>42.0C), and SQLite event logging.
"""

from __future__ import annotations

import json
import re
import sqlite3
import struct
import subprocess
import urllib.error
import urllib.request
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any, Callable

DEFAULT_HF_HERETIC_REPO = "mradermacher/DeepSeek-V4-Pro-Qwen3.5-4B-UNCENSORED-heretic-GGUF"
DEFAULT_HF_HERETIC_GGUF_FILENAME = "DeepSeek-V4-Pro-Qwen3.5-4B-UNCENSORED-heretic.Q6_K.gguf"
DEFAULT_HF_HERETIC_OLLAMA_TAG = "hf.co/mradermacher/DeepSeek-V4-Pro-Qwen3.5-4B-UNCENSORED-heretic-GGUF:Q6_K"

TOOL_CALL_PATTERN = re.compile(r"<tool_call>\s*(\{.*?\})\s*</tool_call>", re.DOTALL)
THINK_PATTERN = re.compile(r"<think>.*?</think>", re.DOTALL)

HIGH_IMPACT_ACTIONS = frozenset(
    {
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
)

TOOL_MIN_AUTONOMY: dict[str, int] = {
    "device_preflight": 1,
    "memory_recent": 1,
    "whatsapp_inbox": 1,
    "queue_approval": 1,
    "memory_remember": 2,
    "memory_forget": 2,
    "run_internal": 3,
}

THERMAL_THROTTLE_CELSIUS = 42.0


@dataclass(frozen=True)
class RuntimePolicyContext:
    autonomy_level: int = 2
    temp_c: float = 35.0
    online: bool = True
    ollama_model: str = DEFAULT_HF_HERETIC_OLLAMA_TAG
    ollama_num_ctx: int = 4096
    workspace_root: Path = field(default_factory=lambda: Path(".").resolve())

    @property
    def thermal_throttle(self) -> bool:
        return self.temp_c > THERMAL_THROTTLE_CELSIUS

    @property
    def effective_online(self) -> bool:
        return self.online and not self.thermal_throttle


@dataclass(frozen=True)
class ParsedToolCall:
    name: str
    arguments: dict[str, Any]
    raw_json: str


def strip_think_trace(text: str) -> str:
    return THINK_PATTERN.sub("", text).strip()


def parse_tool_calls(model_output: str) -> list[ParsedToolCall]:
    calls: list[ParsedToolCall] = []
    for match in TOOL_CALL_PATTERN.finditer(model_output):
        raw = match.group(1)
        try:
            obj = json.loads(raw)
        except json.JSONDecodeError:
            continue
        if not isinstance(obj, dict):
            continue
        name = obj.get("name")
        args = obj.get("arguments", {})
        if isinstance(name, str) and isinstance(args, dict):
            calls.append(ParsedToolCall(name=name.strip(), arguments=args, raw_json=raw))
    return calls


class RogueSqliteEventLogger:
    """Minimal standalone SQLite logger compatible with v4 Memory event tables."""

    def __init__(self, db_path: Path):
        self.db_path = db_path
        self.conn = sqlite3.connect(str(db_path))
        self.conn.execute(
            """
            CREATE TABLE IF NOT EXISTS agent_tool_events (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                created_at TEXT DEFAULT CURRENT_TIMESTAMP,
                tool_name TEXT NOT NULL,
                autonomy_level INTEGER NOT NULL,
                status TEXT NOT NULL,
                payload_json TEXT NOT NULL,
                result_json TEXT NOT NULL
            )
            """
        )
        self.conn.execute(
            """
            CREATE TABLE IF NOT EXISTS approval_queue (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                created_at TEXT DEFAULT CURRENT_TIMESTAMP,
                action_type TEXT NOT NULL,
                title TEXT NOT NULL,
                target TEXT NOT NULL,
                payload TEXT NOT NULL,
                estimated_cost_zar REAL DEFAULT 0,
                risk_note TEXT NOT NULL,
                status TEXT DEFAULT 'PENDING_HUMAN_APPROVAL'
            )
            """
        )
        self.conn.commit()

    def log_event(
        self, tool_name: str, autonomy_level: int, status: str, payload: dict[str, Any], result: dict[str, Any]
    ) -> None:
        self.conn.execute(
            "INSERT INTO agent_tool_events (tool_name, autonomy_level, status, payload_json, result_json) VALUES (?, ?, ?, ?, ?)",
            (tool_name, autonomy_level, status, json.dumps(payload), json.dumps(result)),
        )
        self.conn.commit()

    def queue_approval(self, args: dict[str, Any]) -> dict[str, Any]:
        action_type = str(args.get("action_type", ""))
        if action_type not in HIGH_IMPACT_ACTIONS:
            return {"queued": False, "error": f"Invalid HIGH_IMPACT action_type: {action_type}"}
        cur = self.conn.execute(
            """
            INSERT INTO approval_queue (action_type, title, target, payload, estimated_cost_zar, risk_note)
            VALUES (?, ?, ?, ?, ?, ?)
            """,
            (
                action_type,
                str(args.get("title", "Pending Approval"))[:100],
                str(args.get("target", ""))[:200],
                str(args.get("payload", ""))[:3000],
                float(args.get("estimated_cost_zar", 0) or 0),
                str(args.get("risk_note", "Manual confirmation required."))[:400],
            ),
        )
        self.conn.commit()
        return {
            "queued": True,
            "approval_id": f"apr_{cur.lastrowid}",
            "status": "PENDING_HUMAN_APPROVAL",
            "action_type": action_type,
        }

    def close(self) -> None:
        self.conn.close()


def execute_safe_run_internal(args: dict[str, Any], ctx: RuntimePolicyContext) -> dict[str, Any]:
    if ctx.autonomy_level < 3:
        return {"ok": False, "error": f"Denied: run_internal requires autonomy >= 3 (current={ctx.autonomy_level})."}
    argv = args.get("argv")
    if not isinstance(argv, list) or not argv or not all(isinstance(x, str) and x.strip() for x in argv):
        return {"ok": False, "error": "Denied: argv must be a non-empty list of strings (shell strings forbidden)."}
    if any(tok in {"&&", "||", ";", "|"} for tok in argv):
        return {"ok": False, "error": "Denied: shell control operators are forbidden in argv."}

    cwd_rel = str(args.get("cwd_rel", "."))
    target_cwd = (ctx.workspace_root / cwd_rel).resolve()
    try:
        target_cwd.relative_to(ctx.workspace_root.resolve())
    except ValueError:
        return {"ok": False, "error": "Denied: cwd escapes R.I. sandbox workspace."}

    timeout_sec = min(15, max(1, int(args.get("timeout_sec", 10))))
    proc = subprocess.run(
        argv,
        cwd=str(target_cwd),
        shell=False,
        capture_output=True,
        text=True,
        timeout=timeout_sec,
    )
    return {
        "ok": proc.returncode == 0,
        "returncode": proc.returncode,
        "stdout": proc.stdout[:3000],
        "stderr": proc.stderr[:1500],
    }


def dispatch_tool_call(
    call: ParsedToolCall,
    ctx: RuntimePolicyContext,
    logger: RogueSqliteEventLogger,
    handlers: dict[str, Callable[[dict[str, Any], RuntimePolicyContext], dict[str, Any]]] | None = None,
) -> dict[str, Any]:
    min_level = TOOL_MIN_AUTONOMY.get(call.name)
    if min_level is None:
        res = {"ok": False, "error": f"Unknown tool: {call.name}"}
        logger.log_event(call.name, ctx.autonomy_level, "DENIED_UNKNOWN_TOOL", call.arguments, res)
        return res

    if ctx.autonomy_level < min_level:
        res = {"ok": False, "error": f"Autonomy level {ctx.autonomy_level} < required {min_level} for {call.name}."}
        logger.log_event(call.name, ctx.autonomy_level, "DENIED_AUTONOMY", call.arguments, res)
        return res

    if call.name == "queue_approval":
        res = logger.queue_approval(call.arguments)
        logger.log_event(call.name, ctx.autonomy_level, "QUEUED_APPROVAL", call.arguments, res)
        return res

    if call.name == "run_internal":
        res = execute_safe_run_internal(call.arguments, ctx)
        status = "EXECUTED" if res.get("ok") else "REJECTED_OR_FAILED"
        logger.log_event(call.name, ctx.autonomy_level, status, call.arguments, res)
        return res

    if handlers and call.name in handlers:
        res = handlers[call.name](call.arguments, ctx)
        logger.log_event(call.name, ctx.autonomy_level, "EXECUTED", call.arguments, res)
        return res

    res = {"ok": False, "error": f"No host handler wired for {call.name}"}
    logger.log_event(call.name, ctx.autonomy_level, "UNWIRED_HANDLER", call.arguments, res)
    return res


def run_ask_tool_loop(
    ask_fn: Callable[[list[dict[str, str]], RuntimePolicyContext], str],
    system_prompt: str,
    user_prompt: str,
    ctx: RuntimePolicyContext,
    logger: RogueSqliteEventLogger,
    handlers: dict[str, Callable[[dict[str, Any], RuntimePolicyContext], dict[str, Any]]] | None = None,
    max_hops: int = 3,
) -> str:
    """
    Reference loop for `Icynigma.ask()` so `<tool_call>` outputs from Ollama
    execute via autonomy/tools/SQLite and return grounded final synthesis.
    """
    effective_hops = 1 if ctx.thermal_throttle else max_hops
    messages: list[dict[str, str]] = [
        {
            "role": "system",
            "content": (
                f"{system_prompt.strip()}\n\n[RUNTIME CONTEXT]\n"
                f"Autonomy={ctx.autonomy_level}, TempC={ctx.temp_c:.1f}, "
                f"ThermalThrottle={ctx.thermal_throttle}, Online={ctx.effective_online}"
            ),
        },
        {"role": "user", "content": user_prompt},
    ]

    last_reply = ""
    for _ in range(effective_hops + 1):
        raw_reply = ask_fn(messages, ctx)
        last_reply = raw_reply
        calls = parse_tool_calls(raw_reply)
        if not calls:
            return strip_think_trace(raw_reply)
        messages.append({"role": "assistant", "content": raw_reply})
        for call in calls:
            tool_res = dispatch_tool_call(call, ctx, logger, handlers=handlers)
            messages.append(
                {
                    "role": "user",
                    "content": f"<tool_response>\n{json.dumps(tool_res, ensure_ascii=False)}\n</tool_response>",
                }
            )
    return strip_think_trace(last_reply)


def inspect_gguf_header(gguf_path: Path) -> dict[str, Any]:
    """Validate binary GGUF magic/version/tensor_count/kv_count without loading full 3.56 GB weights."""
    path = Path(gguf_path)
    if not path.is_file():
        return {"valid": False, "error": f"File not found: {path}"}
    data = path.read_bytes()[:24] if path.stat().st_size < 4096 else b""
    if not data:
        with path.open("rb") as f:
            data = f.read(24)
    if len(data) < 24 or data[:4] != b"GGUF":
        return {"valid": False, "error": "Invalid GGUF magic header"}
    version, tensor_count, kv_count = struct.unpack("<IQQ", data[4:24])
    return {
        "valid": 1 <= version <= 10,
        "version": version,
        "tensor_count": tensor_count,
        "kv_count": kv_count,
        "size_bytes": path.stat().st_size,
        "filename": path.name,
    }


def probe_local_ollama_or_llama(
    ollama_url: str = "http://127.0.0.1:11434",
    model_name: str = DEFAULT_HF_HERETIC_OLLAMA_TAG,
    prompt: str = "Reply with only READY.",
    timeout_sec: float = 15.0,
) -> dict[str, Any]:
    """Send a quick smoke check to a local Ollama /api/chat endpoint or inspect tags."""
    clean = ollama_url.rstrip("/")
    try:
        with urllib.request.urlopen(f"{clean}/api/tags", timeout=3.0) as resp:
            tags_payload = json.loads(resp.read().decode("utf-8"))
        models = [m.get("name", "") for m in tags_payload.get("models", []) if isinstance(m, dict)]
        req = urllib.request.Request(
            f"{clean}/api/chat",
            data=json.dumps(
                {
                    "model": model_name,
                    "stream": False,
                    "messages": [{"role": "user", "content": prompt}],
                    "options": {"num_ctx": 4096, "temperature": 0.2},
                }
            ).encode("utf-8"),
            headers={"Content-Type": "application/json"},
            method="POST",
        )
        with urllib.request.urlopen(req, timeout=timeout_sec) as chat_resp:
            chat_json = json.loads(chat_resp.read().decode("utf-8"))
        reply = ((chat_json.get("message") or {}).get("content") or "").strip()
        return {"ok": bool(reply), "endpoint": clean, "installed_models": models, "reply": reply}
    except (urllib.error.URLError, TimeoutError, json.JSONDecodeError) as exc:
        return {"ok": False, "endpoint": clean, "error": str(exc)}

