# Icynigma.ai [R.I] Systems — v2.1 "FROSTBITE"

> **Rogue Intelligence. Five minds. One crew.**
> Local-first. Offline-ready. Built by Inolofatseng Mokgoko (Iconic.ice) under Iconic Media Entertainment.

Icynigma.ai is an independent AI system made up of **five specialist models** that run on your own machine through [Ollama](https://ollama.com/inomokgoko). Each one has its own job and personality. Together they make up the **[R.I] (Rogue Intelligence) Crew**, and the **Switchboard** sends every message to the right one.

**New in v2.1 FROSTBITE:** a fifth crew member for music (**The Pulse**), long-term memory (**The Vault**), group answers (**The Council**), offline music maths (**The Studio**), auto-saved chats (**The Journal**), smarter sticky routing and a setup checker (**Doctor**).

---

## Meet the Crew

| Codename | Ollama model | Role | Runs | Input |
|---|---|---|---|---|
| **THE ORACLE** | `inomokgoko/Icynigma.ai` | Philosophy, God, cosmos, origins, the unknown | Local | Text, Image |
| **THE ROGUE** | `inomokgoko/icynigma-ri` | Strategy, business, marketing, general chat | Cloud | Text |
| **THE FORGE** | `inomokgoko/icynigma-ri-coder` | Code, debugging, architecture, automation | Local | Text |
| **THE EYE** | `inomokgoko/icynigma-ri-vision` | Images, cover art critique, screenshots | Local | Text, Image |
| **THE PULSE** (new) | `inomokgoko/icynigma-ri-pulse` | Beats, lyrics, flows, mixing, releases | Local | Text |

**Rule of thumb:**
- Big "why" question? → **Oracle**
- Business, plans, marketing, tickets? → **Rogue**
- Code? → **Forge**
- A picture? → **Eye**
- Beats, hooks, bars, mixing? → **Pulse**

---

## Quick Start

### 1. Install Ollama and Python
Get [Ollama](https://ollama.com/download) and Python 3.10 or newer.

### 2. Pull the base models
```bash
ollama pull inomokgoko/Icynigma.ai
ollama pull inomokgoko/icynigma-ri-coder
ollama pull inomokgoko/icynigma-ri-vision
ollama signin && ollama pull inomokgoko/icynigma-ri     # Rogue is a cloud model
```

### 3. Build the v2.1 crew
```bash
ollama create inomokgoko/Icynigma.ai:2.1          -f modelfiles/oracle.Modelfile
ollama create inomokgoko/icynigma-ri:2.1          -f modelfiles/rogue.Modelfile
ollama create inomokgoko/icynigma-ri-coder:2.1    -f modelfiles/forge.Modelfile
ollama create inomokgoko/icynigma-ri-vision:2.1   -f modelfiles/eye.Modelfile
ollama create inomokgoko/icynigma-ri-pulse:2.1    -f modelfiles/pulse.Modelfile
```

### 4. Check your setup
```bash
pip install ollama
python switchboard/switchboard.py --doctor
```

### 5. Start chatting
```bash
python switchboard/switchboard.py
```
Type `/help` inside the chat to see every command.

---

## The New Features

### The Pulse — music crew member
A local, offline music specialist. It gives beat ideas in a fixed format (Genre | BPM | Key | Drums | Bass | Melody | Vibe), writes original hooks and verses with rhyme schemes, plans covers without copying lyrics, and gives mixing tips in plain words.

### The Vault — long-term memory
```
/remember My outdoor cinema runs in Pretoria and Pietermaritzburg
/memories
/forget 3
```
Memories are saved in a SQLite file on your computer (`~/.icynigma/vault.db`). Only the 5 most relevant memories are added to each message, so small models stay focused.

### The Council — the crew answers together
```
/council Is time real, or just something our brains make up?
```
The Oracle and Rogue both answer, plus the Forge or Pulse when the topic fits. Then the Oracle combines the best parts into one final answer and points out where they disagree.

### The Studio — offline music maths
```
/bpm 113          beat, 1/8, 1/16, dotted delay, triplet, bar and 16-bar times
/key F minor      notes, chords with numerals, relative key, progressions to try
/tap              tap Enter to the beat in your head to find its BPM
```
No AI is involved, so the numbers are always exact.

### The Journal — every chat saved
Each chat is saved automatically as Markdown in `~/.icynigma/journal/`. Use `/save my-hook` to save the last answer as `my-hook.md`.

### Smarter sticky routing
A clear topic switches crew members. Vague follow-ups like "and the second verse?" stay with whoever is already talking, so Ollama doesn't reload a different model for every message.

### Doctor
`--doctor` checks that Ollama is running, shows which crew models are installed, and prints the exact command to build any missing one.

### Fallbacks
If the Rogue is offline, the Oracle takes over. If the Pulse isn't built yet, the Rogue covers, and the Oracle covers after that.

---

## All Commands

| In chat | What it does |
|---|---|
| `/oracle` `/rogue` `/forge` `/eye` `/pulse` | Lock to one crew member |
| `/auto` | Back to auto-routing |
| `/council <question>` | Crew answers together |
| `/remember <fact>` · `/memories` · `/forget <id>` | Manage the Vault |
| `/bpm <tempo>` · `/key <key>` · `/tap` | Studio tools |
| `/image <path>` | Attach an image to the next message |
| `/save [name]` | Save the last answer |
| `/new` | Fresh conversation |
| `/help` · `/quit` | Help, exit |

| From the terminal | What it does |
|---|---|
| `python switchboard/switchboard.py "question"` | One-shot answer |
| `--image pic.png "question"` | Ask the Eye |
| `--crew pulse "question"` | Force a crew member |
| `--council "question"` | Council answer |
| `--remember "fact"` | Save to the Vault |
| `--doctor` | Check setup |
| `--route-only "text"` | Preview the route |

---

## Use It From Code

```python
from ollama import chat

reply = chat(
    model="inomokgoko/icynigma-ri-pulse:2.1",
    messages=[{"role": "user", "content": "Give me an amapiano beat idea in F minor"}],
)
print(reply.message.content)
```

```javascript
import ollama from "ollama";

const reply = await ollama.chat({
  model: "inomokgoko/icynigma-ri-coder:2.1",
  messages: [{ role: "user", content: "Build a cinema ticket booking page" }],
});
console.log(reply.message.content);
```

---

## Project Structure

```
icynigma-ai/
├── README.md
├── PROJECT_GUIDE.md          ← full manual
├── CHANGELOG.md
├── .gitignore
├── modelfiles/
│   ├── oracle.Modelfile
│   ├── rogue.Modelfile
│   ├── forge.Modelfile
│   ├── eye.Modelfile
│   └── pulse.Modelfile       ← new
└── switchboard/
    ├── switchboard.py        ← router, chat, council, journal, doctor
    ├── vault.py              ← memory (new)
    └── studio.py             ← music maths (new)
```

---

## Ground Rules (All Models)

- **Lead with the answer.** No filler and no fake hype.
- **Never invent** facts, sources, links or results.
- **Original lyrics only.** Never copy existing songs.
- **Hard limits:** no help with mass-casualty weapons, no sexual content involving minors, and no help targeting, stalking or harming real people.

---

## Credits & License

- **Creator:** Inolofatseng Mokgoko (Iconic.ice) · **Company:** Iconic Media Entertainment
- **Base weights:** Icynigma.ai, icynigma-ri-vision and icynigma-ri-pulse are built on Liquid AI models and fall under the **Liquid AI license**. Check it before commercial use.
- **Prompts, Modelfiles, Switchboard and docs:** © Iconic Media Entertainment.

**Icynigma.ai — Intelligence, gone rogue.**
