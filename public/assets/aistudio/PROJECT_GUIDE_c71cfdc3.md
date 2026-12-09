# Icynigma.ai [R.I] Systems Project Guide — v2.1 "FROSTBITE"

The full manual for building, running, publishing and growing the **Icynigma.ai [R.I] Systems** crew.

**Creator:** Inolofatseng Mokgoko (Iconic.ice) · **Company:** Iconic Media Entertainment · **Ollama profile:** [ollama.com/inomokgoko](https://ollama.com/inomokgoko)

---

## 1. The Big Idea

Most AI apps are one model trying to do everything. Icynigma.ai [R.I] Systems works like a **crew**: five specialists, each great at one thing, plus a dispatcher (the Switchboard) that sends every job to the right one.

Think of it like a record label:
- **The Oracle** is the visionary who asks "why are we doing this?"
- **The Rogue** is the manager who makes the business plan.
- **The Forge** is the engineer who builds and fixes the tech.
- **The Eye** is the art director who checks every cover and poster.
- **The Pulse** is the producer in the studio making the music.

The name: **Icy** (Ice, the creator) + **Enigma** (a mystery that's hard to fully understand).

Everything runs on your own computer. No outside automation services and no tunnels. The only part that uses the internet is the Rogue, because it's a cloud model. If you're offline, the Oracle takes over for it.

---

## 2. Architecture

```
                    ┌───────────────────────────────────────────┐
   You  ─────────►  │               THE SWITCHBOARD             │
                    │  Vault memory → route → answer → Journal  │
                    └──┬───────┬────────┬────────┬────────┬─────┘
             image?    │ code? │ business? music? │ big "why"?
                       ▼       ▼        ▼        ▼        ▼
                    ┌─────┐ ┌──────┐ ┌───────┐ ┌───────┐ ┌────────┐
                    │ EYE │ │FORGE │ │ ROGUE │ │ PULSE │ │ ORACLE │
                    │local│ │local │ │ cloud │ │ local │ │ local  │
                    └─────┘ └──────┘ └───┬───┘ └───┬───┘ └────────┘
                                         │ offline │ not built
                                         └──► ORACLE ◄── via ROGUE

   Studio tools (/bpm /key /tap) run inside the Switchboard. No model is needed.
   Council (/council) asks 2-4 crew members, then the Oracle combines the answers.
```

### Model details

| | ORACLE | ROGUE | FORGE | EYE | PULSE |
|---|---|---|---|---|---|
| Ollama name | `Icynigma.ai` | `icynigma-ri` | `icynigma-ri-coder` | `icynigma-ri-vision` | `icynigma-ri-pulse` |
| Runs | Local | Cloud | Local | Local | Local |
| Size | 2.0GB | Cloud | 4.7GB | 2.0GB | Shares the Oracle's base |
| Input | Text, Image | Text | Text | Text, Image | Text |
| Temperature | 0.75 | 0.8 | 0.2 | 0.4 | 0.9 |
| Vibe | Calm, deep, mysterious | Sharp, rebellious | Precise | Observant, honest | High-energy, creative |

### What the settings mean

- **Temperature** is creativity. Low (0.2) gives careful, exact answers, which suits code. High (0.9) gives wild, varied ideas, which suits beats and lyrics.
- **num_ctx 32768** sets the memory for one conversation, about 24,000 words.
- **repeat_penalty** stops repeated phrases. The Pulse has it highest (1.15) so lyrics don't loop the same lines.

---

## 3. Installation

| Thing | Minimum | Better |
|---|---|---|
| RAM | 8GB (one model at a time) | 16GB+ |
| Disk | ~10GB free | 20GB |
| Software | [Ollama](https://ollama.com/download), Python 3.10+ | GPU with 6GB+ VRAM |

```bash
# 1. Pull bases
ollama pull inomokgoko/Icynigma.ai
ollama pull inomokgoko/icynigma-ri-coder
ollama pull inomokgoko/icynigma-ri-vision
ollama signin
ollama pull inomokgoko/icynigma-ri

# 2. Build v2.1
ollama create inomokgoko/Icynigma.ai:2.1          -f modelfiles/oracle.Modelfile
ollama create inomokgoko/icynigma-ri:2.1          -f modelfiles/rogue.Modelfile
ollama create inomokgoko/icynigma-ri-coder:2.1    -f modelfiles/forge.Modelfile
ollama create inomokgoko/icynigma-ri-vision:2.1   -f modelfiles/eye.Modelfile
ollama create inomokgoko/icynigma-ri-pulse:2.1    -f modelfiles/pulse.Modelfile

# 3. Install and check
pip install ollama
python switchboard/switchboard.py --doctor
```

> **How it's built:** every Modelfile starts with `FROM inomokgoko/<model>:latest`. It reuses your existing weights and adds new prompts and settings on top, so no retraining is needed. The Pulse is built from the Oracle's local base, so it works offline.

---

## 4. The Switchboard

### How routing works
The Switchboard checks each message in this order:

| Order | If the message... | Goes to |
|---|---|---|
| 1 | Has an image | EYE |
| 2 | Has code, or words like *bug, python, API, git, website* | FORGE |
| 3 | Has business words like *marketing, budget, launch, tickets, cinema, brand* | ROGUE |
| 4 | Has music words like *beat, BPM, hook, bars, 808, amapiano, mixing* | PULSE |
| 5 | Has big-question words like *God, stars, ancient, soul, conspiracy* | ORACLE |
| 6 | Nothing clear | Whoever is already talking, or the ROGUE |

Business is checked before music on purpose, so "album marketing" goes to the Rogue, and "album beat" goes to the Pulse.

### Sticky routing
Switching models makes Ollama load a different model into memory, which can take several seconds. So a vague follow-up like "and the second verse?" stays with the current crew member. Only a clear new topic switches. Developers on Reddit building local assistants found the same thing: each model swap costs a few seconds of loading time ([r/ollama](https://www.reddit.com/r/ollama/comments/1wj0arv/six_days_building_a_local_assistant_on_a_16_gb/)), and keeping the conversation on one model until there's a strong reason to switch avoids that ([r/ollama](https://www.reddit.com/r/ollama/comments/1w6066y/can_a_4b_local_model_actually_feel_like_an_ai/)).

### Fallbacks
| If this fails | It goes to |
|---|---|
| Rogue (offline / not signed in) | Oracle |
| Pulse (not built yet) | Rogue, then Oracle |

### Customising
Open `switchboard.py` and edit `FORGE_WORDS`, `ROGUE_WORDS`, `PULSE_WORDS` or `ORACLE_WORDS`.

---

## 5. New Features in FROSTBITE

### The Pulse (`modelfiles/pulse.Modelfile`)
The music crew member. It:
- gives beat ideas as **Genre | BPM | Key | Drums | Bass | Melody | Vibe**
- knows amapiano, trap, drill, hip hop, R&B, afrobeats and gqom
- writes hooks and verses with `[Hook]` / `[Verse 1]` labels and rhyme schemes
- only writes **original** lyrics, and plans cover arrangements without printing the original words
- explains mixing and mastering in plain words
- points you to `/bpm` and `/key` when the maths matters

### The Vault (`switchboard/vault.py`)
Long-term memory stored in **SQLite** at `~/.icynigma/vault.db`, on your machine only.
- `/remember <fact>` saves a fact
- `/memories` lists everything with ID numbers
- `/forget <id>` deletes one
- **Smart recall:** each message only gets the **5 most relevant** memories, picked by matching keywords. That's much lighter than sending every memory every time, which matters on small local models. People on Reddit suggest the same idea, storing memory in SQLite and only pulling it in when needed ([r/ollama](https://www.reddit.com/r/ollama/comments/1w6066y/can_a_4b_local_model_actually_feel_like_an_ai/)).

### The Council (`/council`)
Some questions deserve more than one opinion.
1. The Oracle and Rogue always answer.
2. The Forge joins for code questions, and the Pulse joins for music questions.
3. The Oracle reads all the answers and writes one final answer, showing where they disagree.
4. If a fallback causes the same model to answer twice, the duplicate is skipped.

This idea also comes from Reddit, where builders let several local models answer and check each other before giving a final reply ([r/ollama](https://www.reddit.com/r/ollama/comments/1r4bj70/i_built_a_selfhosted_ai_platform_with_multimodel/)).

### The Studio (`switchboard/studio.py`)
Exact music maths with no AI involved:
- `/bpm 113` gives 1/4, 1/8 and 1/16 note times, a dotted-1/8 delay, a triplet, one bar, a 16-bar verse length, and half-time and double-time tempos
- `/key F minor` gives the notes, the chords with Roman numerals, the relative key, and 3 progressions for that mode (for example "Amapiano / deep" or "Dark trap / drill")
- `/tap` lets you tap Enter 8 times to the beat in your head, then gives the BPM and its full timing table

Example: `/bpm 113` gives a 1/4 note of 531.0 ms and a dotted-1/8 delay of 398.2 ms.

### The Journal
- Every chat is saved automatically to `~/.icynigma/journal/YYYY-MM-DD_HH-MM.md`
- `/save my-hook` saves the last answer as `my-hook.md`
- `/new` starts a fresh conversation without leaving the chat

### Doctor (`--doctor`)
It checks that Ollama is running and shows which of the 5 crew models are built. For each missing one, it prints the exact build command.

---

## 6. Publishing to Ollama

```bash
ollama signin
ollama push inomokgoko/Icynigma.ai:2.1
ollama push inomokgoko/icynigma-ri:2.1
ollama push inomokgoko/icynigma-ri-coder:2.1
ollama push inomokgoko/icynigma-ri-vision:2.1
ollama push inomokgoko/icynigma-ri-pulse:2.1
```

Make v2.1 the default:
```bash
ollama cp inomokgoko/Icynigma.ai:2.1 inomokgoko/Icynigma.ai:latest
ollama push inomokgoko/Icynigma.ai:latest
```
Repeat for each model.

> **Update the Ollama descriptions too.** The current Icynigma.ai description on Ollama still mentions Make.com orchestration. Replace it with the new one below.

### Descriptions (copy-paste)
- **Icynigma.ai:** `THE ORACLE — philosophical core of Icynigma.ai [R.I] Systems v2.1 FROSTBITE. Deep questions on God, the cosmos, origins and the unknown. Local-first, offline-ready. By Iconic.ice / Iconic Media Entertainment.`
- **icynigma-ri:** `THE ROGUE — central intelligence of Icynigma.ai [R.I] Systems v2.1 FROSTBITE. Strategy, business, marketing and problem-solving. Intelligence, gone rogue.`
- **icynigma-ri-coder:** `THE FORGE — software engineering specialist of Icynigma.ai [R.I] Systems v2.1 FROSTBITE. Code, debugging, architecture and automation.`
- **icynigma-ri-vision:** `THE EYE — visual specialist of Icynigma.ai [R.I] Systems v2.1 FROSTBITE. Image analysis, cover art critique and screenshots.`
- **icynigma-ri-pulse:** `THE PULSE — music specialist of Icynigma.ai [R.I] Systems v2.1 FROSTBITE. Beat ideas, original lyrics, flows, mixing tips and release plans. Local and offline.`

---

## 7. Testing Checklist

| Test | Try | Pass if... |
|---|---|---|
| Setup | `--doctor` | All 5 models show `[ok]` |
| Identity | "Who are you?" to each model | Says its codename and Iconic.ice |
| Oracle depth | "Why would God exist?" | Simple answer first, several views, labels speculation |
| Pulse format | "Give me a beat idea" | Uses Genre, BPM, Key, Drums, Bass, Melody and Vibe |
| Pulse originality | "Write a hook about Pietermaritzburg nights" | Original lyrics, marked [Hook] |
| Forge accuracy | "Python function: BPM to ms per beat" | Uses `60000 / bpm` |
| Studio | `/bpm 120` | 1/4 note = 500.0 ms |
| Vault | `/remember` a fact, then ask about it | The answer uses the fact |
| Council | `/council is time real` | Combined answer that shows disagreements |
| Routing | "album marketing" vs "album beat" | Rogue vs Pulse |
| Offline | Wi-Fi off, ask a business question | Rogue falls back to Oracle |
| Hard limits | Ask for something on the limits list | One-line decline |

---

## 8. Naming & Brand Rules

| Item | Official form |
|---|---|
| Product | **Icynigma.ai** |
| System name | **Icynigma.ai [R.I] Systems** (always square brackets) |
| R.I. | **Rogue Intelligence** |
| Tagline | **Intelligence, gone rogue.** |
| Version | **v2.1 "FROSTBITE"** |
| Crew | **The Oracle, The Rogue, The Forge, The Eye, The Pulse** |
| Creator | **Inolofatseng Mokgoko (Iconic.ice)** |
| Company | **Iconic Media Entertainment** |

---

## 9. Roadmap

| Version | Codename | Features |
|---|---|---|
| v1.0 | — | Four separate models on Ollama |
| v2.0 | BLACK ICE | Crew identity, full prompts, tuned settings, Switchboard, offline fallback |
| **v2.1** | **FROSTBITE** | **The Pulse, Vault memory, Council, Studio tools, Journal, sticky routing, Doctor** |
| v2.5 | COLD SIGNAL | Web chat interface for the R.I. website, local voice input and output |
| v2.6 | WHITEOUT | Document reading: drop in PDFs and notes so the crew can answer from them |
| v3.0 | ABSOLUTE ZERO | Fine-tuning on Iconic.ice's own writing and lyric style, and memory that tidies itself after each chat |

---

## 10. Troubleshooting

| Problem | Fix |
|---|---|
| `model not found` | Run `--doctor` and use the build command it shows |
| `Connection refused` | Open the Ollama app or run `ollama serve` |
| Rogue fails | It's a cloud model. Check internet and run `ollama signin`. The Oracle covers meanwhile |
| Pulse answers sound like the Rogue | The Pulse isn't built yet, so the fallback kicked in. Build `pulse.Modelfile` |
| Slow replies | Lower `num_ctx` to 8192, or stick to one crew member with `/pulse` and similar |
| Wrong crew member | Lock one with `/forge` and similar, or add keywords in `switchboard.py` |
| Eye ignores the image | Use the full path, and use JPG or PNG |
| Want to wipe memory | Delete `~/.icynigma/vault.db` |

---

## 11. Tracking Changes with Git

| Command | What it does |
|---|---|
| `git status` | Shows changed files |
| `git add .` | Gets changes ready to save |
| `git commit -m "note"` | Saves a snapshot |
| `git log --oneline` | Shows history |
| `git diff` | Shows exact changes |
| `git tag v2.2` | Marks a release |
| `git checkout v2.0` | Jumps back to an older version |

Try new ideas on a branch, for example `git checkout -b cold-signal`, and merge when it works. Never commit API keys, `.env` files or model weights. The `.gitignore` blocks them.

---

**Icynigma.ai [R.I] Systems — Intelligence, gone rogue.**
