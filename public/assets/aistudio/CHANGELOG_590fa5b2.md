# Changelog — Icynigma.ai [R.I] Systems

## v2.1 "FROSTBITE" — December 2026

### New
- **The Pulse** (`modelfiles/pulse.Modelfile`): a fifth crew member for music. It covers beat ideas in a fixed format, original hooks and verses, cover arrangements, mixing tips and release plans. It runs locally and offline.
- **The Vault** (`switchboard/vault.py`): long-term memory in a local SQLite file, with `/remember`, `/memories` and `/forget`. Only the 5 most relevant memories are added to each message.
- **The Council** (`/council`, `--council`): 2 to 4 crew members answer, then the Oracle combines the answers and shows where they disagree.
- **The Studio** (`switchboard/studio.py`): offline music maths with `/bpm`, `/key` and `/tap`.
- **The Journal**: every chat is auto-saved as Markdown. `/save` exports the last answer, and `/new` starts a fresh chat.
- **Doctor** (`--doctor`): checks Ollama and shows which crew models are missing, with the build commands.
- `--remember` flag to save memories from the terminal.

### Improved
- **Sticky routing:** clear topics switch crew members, and vague follow-ups stay put, so models reload less.
- **Business vs music routing:** "album marketing" now goes to the Rogue, and "album beat" goes to the Pulse.
- **Fallback chain:** Pulse → Rogue → Oracle, with a loop guard.
- The Rogue now hands deep beat and lyric work to the Pulse.
- All crew prompts now list the Pulse as a crewmate.
- Version tags moved to `:2.1`.

### Removed
- **Make.com integration**, tunnels (Cloudflare or ngrok) and the Make.com troubleshooting entry. Icynigma.ai is now fully self-contained on your machine.

### Brand
- Confirmed company name: **Iconic Media Entertainment**. Confirmed naming: **[R.I]** with square brackets everywhere.

## v2.0 "BLACK ICE" — December 2026

### New
- **The R.I. Crew:** all four models now share one identity with codenames: The Oracle, The Rogue, The Forge, The Eye.
- **The Switchboard** (`switchboard/switchboard.py`): auto-routes messages by content (image, code, philosophy or general), with a chat mode, force-model flags and a route preview.
- **Offline fallback:** if the cloud Rogue is unreachable, messages go to the local Oracle.
- **Crew handoffs:** every model knows its crewmates and points users to the best one.
- **Full Project Guide** covering architecture, Make.com setup, publishing, testing, branding and roadmap.

### Improved
- **Oracle:** the system prompt went from one line to a full personality, with a 5-step thinking method and fact-vs-speculation labels.
- **Oracle:** temperature raised from `0` to `0.75` for more natural, less repetitive answers.
- **Rogue:** sharper focus on music, label strategy, cinema business and content. Added an original-lyrics rule.
- **Forge:** code-first format, root-cause debugging, security flags and an "untested" honesty rule. Temperature `0.2`.
- **Eye:** see-vs-guess separation, art and poster critique mode, and a face privacy rule.
- **Versioning:** v2 is released under `:2.0` tags, and v1 stays safe under `:latest`.

### Fixed
- Mixed `(R.I)` / `[R.I]` naming is now standardised to `[R.I]`.
- The v1 README had a broken code block (curly quote before `bash`) and a duplicated section.

## v1.0 — November 2026
- First release of Icynigma.ai, icynigma-ri, icynigma-ri-coder and icynigma-ri-vision on Ollama.
