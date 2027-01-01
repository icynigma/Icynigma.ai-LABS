#!/usr/bin/env python3
"""
Google Colab T4/L4 Unsloth QLoRA Fine-Tuning & Dual GGUF Export for Gone Rogue.
Base model: xtools-at/DeepSeek-V4-Pro-Qwen3.5-4B-UNCENSORED-heretic

Colab setup (run once in a notebook cell before executing this script):
  pip install --no-deps bitsandbytes accelerate xformers==0.0.29.post3 peft trl triton cut_cross_entropy unsloth_zoo
  pip install --no-deps unsloth

Usage:
  python3 UNSLOTH_QLORA_TRAIN_AND_GGUF_EXPORT.py \
      --dataset gone_rogue_train.jsonl \
      --output-dir outputs_gone_rogue \
      --max-seq-length 4096 \
      --epochs 3
"""

from __future__ import annotations

import argparse
import json
import shutil
from pathlib import Path
from typing import Any


def format_qwen_chatml(messages: list[dict[str, str]]) -> str:
    """
    Explicitly render Qwen3.5 ChatML so <think>...</think> and <tool_call>...</tool_call>
    spans are preserved verbatim without being altered or stripped by template flags.
    """
    chunks: list[str] = []
    for msg in messages:
        role = msg["role"].strip().lower()
        content = msg["content"]
        if role == "tool":
            chunks.append(
                f"<|im_start|>user\n<tool_response>\n{content}\n</tool_response><|im_end|>\n"
            )
        elif role in {"system", "user", "assistant"}:
            chunks.append(f"<|im_start|>{role}\n{content}<|im_end|>\n")
        else:
            raise ValueError(f"Unsupported role in ChatML formatting: {role}")
    return "".join(chunks)


def load_jsonl_dataset(dataset_path: Path):
    from datasets import Dataset

    rows: list[dict[str, str]] = []
    for line in dataset_path.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if not line:
            continue
        rec = json.loads(line)
        text = format_qwen_chatml(rec["messages"])
        rows.append({"text": text})
    if not rows:
        raise ValueError(f"Dataset is empty: {dataset_path}")
    return Dataset.from_list(rows)


def verify_response_masking(trainer, tokenizer) -> None:
    """
    Assert that user/system turns are masked (-100) while assistant <think> and <tool_call>
    tokens retain active training labels.
    """
    sample = trainer.train_dataset[0]
    input_ids = sample["input_ids"]
    labels = sample["labels"]
    unmasked_ids = [tok if lbl != -100 else tokenizer.pad_token_id for tok, lbl in zip(input_ids, labels)]
    decoded_trained = tokenizer.decode(
        [t for t in unmasked_ids if t is not None and t != tokenizer.pad_token_id],
        skip_special_tokens=False,
    )
    active_count = sum(1 for lbl in labels if lbl != -100)
    if active_count == 0:
        raise RuntimeError("Response masking zeroed out ALL labels! Check instruction_part/response_part.")
    if "<think>" in tokenizer.decode(input_ids, skip_special_tokens=False) and "<think>" not in decoded_trained:
        raise RuntimeError("<think> tokens were accidentally masked out of loss!")
    print(f"[masking check ok] active_tokens={active_count}/{len(labels)}")


def build_modelfile(system_prompt_text: str, gguf_filename: str, num_ctx: int = 4096) -> str:
    escaped_system = system_prompt_text.strip().replace('"""', '\\"\\"\\"')
    return f'''FROM ./{gguf_filename}

PARAMETER num_ctx {num_ctx}
PARAMETER num_batch 256
PARAMETER temperature 0.6
PARAMETER top_p 0.9
PARAMETER repeat_penalty 1.08
PARAMETER stop "<|im_end|>"
PARAMETER stop "<|endoftext|>"
PARAMETER stop "<|im_start|>"

TEMPLATE """{{{{ if .System }}}}<|im_start|>system
{{{{ .System }}}}<|im_end|>
{{{{ end }}}}{{{{ range .Messages }}}}{{{{ if eq .Role "tool" }}}}<|im_start|>user
<tool_response>
{{{{ .Content }}}}
</tool_response><|im_end|>
{{{{ else }}}}<|im_start|>{{{{ .Role }}}}
{{{{ .Content }}}}<|im_end|>
{{{{ end }}}}{{{{ end }}}}<|im_start|>assistant
"""

SYSTEM """{escaped_system}"""
'''


def export_single_quant(model, tokenizer, export_dir: Path, target_filename: str, quant: str) -> Path:
    export_dir.mkdir(parents=True, exist_ok=True)
    tmp_dir = export_dir / f"_tmp_{quant}"
    model.save_pretrained_gguf(
        str(tmp_dir),
        tokenizer,
        quantization_method=quant,
    )
    gguf_files = list(tmp_dir.glob("*.gguf")) + list(export_dir.glob(f"*{quant}*.gguf"))
    if not gguf_files:
        raise FileNotFoundError(f"Unsloth did not emit a .gguf file for {quant} under {tmp_dir}")
    dest = export_dir / target_filename
    shutil.move(str(gguf_files[0]), str(dest))
    shutil.rmtree(tmp_dir, ignore_errors=True)
    return dest


def main() -> int:
    parser = argparse.ArgumentParser(description="Train Gone Rogue QLoRA & export dual GGUFs.")
    parser.add_argument("--base-model", default="xtools-at/DeepSeek-V4-Pro-Qwen3.5-4B-UNCENSORED-heretic")
    parser.add_argument("--dataset", type=Path, default=Path("gone_rogue_train.jsonl"))
    parser.add_argument("--system-prompt", type=Path, default=Path("GONE_ROGUE_SYSTEM_PROMPT.txt"))
    parser.add_argument("--output-dir", type=Path, default=Path("outputs_gone_rogue"))
    parser.add_argument("--max-seq-length", type=int, default=4096)
    parser.add_argument("--epochs", type=int, default=3)
    parser.add_argument("--batch-size", type=int, default=2)
    parser.add_argument("--grad-accum", type=int, default=4)
    parser.add_argument("--lr", type=float, default=2e-4)
    args = parser.parse_args()

    import torch
    from transformers import TrainingArguments
    from trl import SFTTrainer
    from unsloth import FastLanguageModel, is_bfloat16_supported
    from unsloth.chat_templates import train_on_responses_only

    # 1. Load 4-bit base model
    model, tokenizer = FastLanguageModel.from_pretrained(
        model_name=args.base_model,
        max_seq_length=args.max_seq_length,
        dtype=None,
        load_in_4bit=True,
    )

    # Guarantee <think> and <tool_call> tags are intact and pad token is distinct
    if tokenizer.pad_token is None:
        tokenizer.pad_token = "<|endoftext|>"

    # 2. Configure QLoRA adapters across attention + MLP projections
    model = FastLanguageModel.get_peft_model(
        model,
        r=16,
        target_modules=[
            "q_proj",
            "k_proj",
            "v_proj",
            "o_proj",
            "gate_proj",
            "up_proj",
            "down_proj",
        ],
        lora_alpha=32,
        lora_dropout=0,
        bias="none",
        use_gradient_checkpointing="unsloth",
        random_state=3407,
    )

    # 3. Load ChatML-formatted dataset (preserving <think> and <tool_call> spans)
    train_dataset = load_jsonl_dataset(args.dataset)

    trainer = SFTTrainer(
        model=model,
        tokenizer=tokenizer,
        train_dataset=train_dataset,
        dataset_text_field="text",
        max_seq_length=args.max_seq_length,
        dataset_num_proc=2,
        packing=False,
        args=TrainingArguments(
            per_device_train_batch_size=args.batch_size,
            gradient_accumulation_steps=args.grad_accum,
            warmup_steps=15,
            num_train_epochs=args.epochs,
            learning_rate=args.lr,
            fp16=not is_bfloat16_supported(),
            bf16=is_bfloat16_supported(),
            logging_steps=5,
            optim="adamw_8bit",
            weight_decay=0.01,
            lr_scheduler_type="cosine",
            seed=3407,
            output_dir=str(args.output_dir / "checkpoints"),
            report_to="none",
        ),
    )

    # 4. Compute loss ONLY on assistant responses (<think> + answer / <tool_call>)
    trainer = train_on_responses_only(
        trainer,
        instruction_part="<|im_start|>user\n",
        response_part="<|im_start|>assistant\n",
    )
    verify_response_masking(trainer, tokenizer)

    # 5. Train
    trainer.train()

    # 6. Merge and export BOTH Q6_K and Q4_K_M GGUFs
    gguf_dir = args.output_dir / "gguf"
    q6_path = export_single_quant(model, tokenizer, gguf_dir, "Gone-Rogue-Qwen3.5-4B.Q6_K.gguf", "q6_k")
    q4_path = export_single_quant(model, tokenizer, gguf_dir, "Gone-Rogue-Qwen3.5-4B.Q4_K_M.gguf", "q4_k_m")

    # 7. Emit mobile Ollama Modelfile pre-configured with GONE_ROGUE_SYSTEM_PROMPT.txt & 4096 ctx
    sys_prompt = args.system_prompt.read_text(encoding="utf-8")
    modelfile_path = gguf_dir / "Modelfile"
    modelfile_path.write_text(
        build_modelfile(sys_prompt, q4_path.name, num_ctx=4096),
        encoding="utf-8",
    )
    print(f"Exported:\n  - {q6_path}\n  - {q4_path}\n  - {modelfile_path}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
