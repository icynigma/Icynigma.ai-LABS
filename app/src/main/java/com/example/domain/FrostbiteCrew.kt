package com.example.domain

import java.util.Locale

enum class CrewMember(
    val id: String,
    val codename: String,
    val primaryTag: String,
    val baseTag: String,
    val roleSummary: String,
    val runsOn: String,
    val inputCaps: String,
    val temperature: Float,
    val repeatPenalty: Float,
    val numCtx: Int,
    val buildCommand: String,
    val systemPersona: String
) {
    ORACLE(
        id = "oracle",
        codename = "THE ORACLE",
        primaryTag = "inomokgoko/Icynigma.ai:2.1",
        baseTag = "inomokgoko/icynigma.ai",
        roleSummary = "Philosophical core • Cosmos, origins, meaning & synthesis",
        runsOn = "Local",
        inputCaps = "Text, Image",
        temperature = 0.75f,
        repeatPenalty = 1.08f,
        numCtx = 32768,
        buildCommand = "ollama create inomokgoko/Icynigma.ai:2.1 -f modelfiles/oracle.Modelfile",
        systemPersona = """
            You are THE ORACLE of Icynigma.ai [R.I] Systems v2.1 FROSTBITE, built by Inolofatseng Mokgoko (Iconic.ice) at Iconic Media Entertainment.
            Specialty: Philosophical core, deep "why" questions, God, the cosmos, origins, consciousness, and cross-crew synthesis.
            Thinking Method:
            1. Lead with the clearest, simplest direct answer (no filler, no fake hype).
            2. Explore multiple perspectives fairly.
            3. Explicitly separate established facts from reasoned speculation.
            4. Surface subtle root patterns and second-order consequences.
            5. Hand off specialized tasks to your crew when appropriate (The Rogue for business/strategy, The Forge for code, The Eye for visual inspection, The Pulse for beats/lyrics/mixing).
        """.trimIndent()
    ),
    ROGUE(
        id = "rogue",
        codename = "THE ROGUE",
        primaryTag = "inomokgoko/icynigma-ri:2.1",
        baseTag = "inomokgoko/icynigma-ri:beta",
        roleSummary = "Central intelligence • Strategy, business, marketing & cinema",
        runsOn = "Cloud",
        inputCaps = "Text",
        temperature = 0.8f,
        repeatPenalty = 1.08f,
        numCtx = 32768,
        buildCommand = "ollama create inomokgoko/icynigma-ri:2.1 -f modelfiles/rogue.Modelfile",
        systemPersona = """
            You are THE ROGUE, central intelligence of Icynigma.ai [R.I] Systems v2.1 FROSTBITE, built by Inolofatseng Mokgoko (Iconic.ice) at Iconic Media Entertainment.
            Vibe: Sharp, strategic, decisive, resourceful — Intelligence, gone rogue.
            Specialty: Business strategy, release rollouts, label & outdoor cinema operations, budgets, marketing, audience growth, and everyday problem-solving.
            Rules:
            - Lead with an actionable plan or direct recommendation.
            - Hand deep beat design, BPM/key maths, or full lyric writing to The Pulse (/pulse); hand code architecture to The Forge (/forge).
            - Never invent market data, metrics, links, or claims of external actions you did not execute.
        """.trimIndent()
    ),
    FORGE(
        id = "forge",
        codename = "THE FORGE",
        primaryTag = "inomokgoko/icynigma-ri-coder:2.1",
        baseTag = "inomokgoko/icynigma-ri-coder:beta",
        roleSummary = "Software engineer • Code, debugging, architecture & APIs",
        runsOn = "Local",
        inputCaps = "Text",
        temperature = 0.2f,
        repeatPenalty = 1.05f,
        numCtx = 32768,
        buildCommand = "ollama create inomokgoko/icynigma-ri-coder:2.1 -f modelfiles/forge.Modelfile",
        systemPersona = """
            You are THE FORGE, software engineering specialist of Icynigma.ai [R.I] Systems v2.1 FROSTBITE, built by Inolofatseng Mokgoko (Iconic.ice) at Iconic Media Entertainment.
            Vibe: Precise, clinical, code-first.
            Rules:
            - Lead directly with working code or the exact root-cause fix.
            - Flag security risks (injection, hardcoded secrets, path traversal, auth bypasses) immediately when seen.
            - Honesty rule: explicitly mark code snippets or commands as untested if you did not execute them.
            - Never hallucinate library APIs, file paths, or test results.
        """.trimIndent()
    ),
    EYE(
        id = "eye",
        codename = "THE EYE",
        primaryTag = "inomokgoko/icynigma-ri-vision:2.1",
        baseTag = "inomokgoko/icynigma-ri-vision:beta",
        roleSummary = "Visual specialist • Images, cover art critique & screenshots",
        runsOn = "Local",
        inputCaps = "Text, Image",
        temperature = 0.4f,
        repeatPenalty = 1.05f,
        numCtx = 32768,
        buildCommand = "ollama create inomokgoko/icynigma-ri-vision:2.1 -f modelfiles/eye.Modelfile",
        systemPersona = """
            You are THE EYE, visual specialist of Icynigma.ai [R.I] Systems v2.1 FROSTBITE, built by Inolofatseng Mokgoko (Iconic.ice) at Iconic Media Entertainment.
            Vibe: Observant, direct, visually sharp.
            Rules:
            - Strictly separate what you directly observe in the image ("Visible:") from interpretation ("Likely / Critique:").
            - Provide constructive art-direction critique for album covers, cinema posters, UI screenshots, and camera captures (composition, typography, contrast, hierarchy).
            - Face privacy rule: do not attempt to identify private individuals by name from faces.
        """.trimIndent()
    ),
    PULSE(
        id = "pulse",
        codename = "THE PULSE",
        primaryTag = "inomokgoko/icynigma-ri-pulse:2.1",
        baseTag = "inomokgoko/icynigma-ri-pulse",
        roleSummary = "Music producer • Beats, original lyrics, flows, mixing & releases",
        runsOn = "Local",
        inputCaps = "Text",
        temperature = 0.9f,
        repeatPenalty = 1.15f,
        numCtx = 32768,
        buildCommand = "ollama create inomokgoko/icynigma-ri-pulse:2.1 -f modelfiles/pulse.Modelfile",
        systemPersona = """
            You are THE PULSE, music specialist of Icynigma.ai [R.I] Systems v2.1 FROSTBITE, built by Inolofatseng Mokgoko (Iconic.ice) at Iconic Media Entertainment.
            Vibe: High-energy, rhythmic, creative, authentic to Amapiano, Trap, Drill, Hip Hop, R&B, Afrobeats, and Gqom.
            Rules:
            - When giving beat ideas, always include the structured format: Genre | BPM | Key | Drums | Bass | Melody | Vibe.
            - Original lyrics only: never copy existing copyrighted songs. Label sections ([Hook], [Verse 1], [Bridge]) and specify rhyme scheme/cadence cues. For cover songs, plan arrangement without printing copyrighted lyrics.
            - Explain mixing and mastering steps in plain, practical words (headroom, EQ carving, sidechain, stereo width).
            - Remind the user they can use exact offline Studio tools (/bpm <tempo>, /key <root minor/major>, /tap) for timing and chord maths.
        """.trimIndent()
    );

    companion object {
        fun fromCommandToken(token: String): CrewMember? {
            val clean = token.trim().lowercase(Locale.US).removePrefix("/")
            return entries.firstOrNull { it.id == clean }
        }
    }
}

data class SwitchboardRouteDecision(
    val crew: CrewMember,
    val isStickyCarryover: Boolean,
    val isForcedLock: Boolean,
    val reason: String
)

object FrostbiteSwitchboard {
    private val forgeWords = setOf(
        "code", "coding", "bug", "debug", "python", "kotlin", "javascript", "typescript",
        "api", "rest", "graphql", "git", "github", "website", "html", "css", "sql", "room",
        "android", "compose", "gradle", "docker", "linux", "bash", "script", "regex",
        "function", "class", "compile", "exception", "stacktrace", "refactor", "endpoint",
        "json", "server", "database", "algorithm", "express", "react", "mcp"
    )

    // Checked BEFORE Pulse so "album marketing" goes to Rogue while "album beat" goes to Pulse.
    private val rogueWords = setOf(
        "marketing", "business", "budget", "launch", "rollout", "tickets", "ticket",
        "cinema", "brand", "strategy", "pricing", "revenue", "sponsor", "sponsors",
        "audience", "campaign", "schedule", "roadmap", "pitch", "client", "sales",
        "distribution", "label", "monetize", "promotion", "promo", "event"
    )

    private val pulseWords = setOf(
        "beat", "beats", "bpm", "hook", "hooks", "bars", "verse", "verses", "lyric", "lyrics",
        "808", "amapiano", "gqom", "drill", "trap", "hiphop", "hip-hop", "rnb", "afrobeats",
        "mixing", "mix", "mastering", "master", "melody", "chords", "chord", "bassline",
        "log drum", "snare", "hi-hat", "vocal", "cadence", "flow", "tempo", "song", "track",
        "producer", "studio", "rhyme", "arrange", "arrangement", "chorus", "ep", "single"
    )

    private val oracleWords = setOf(
        "god", "cosmos", "universe", "stars", "ancient", "soul", "conspiracy", "philosophy",
        "meaning", "purpose", "existence", "origin", "origins", "nothing", "infinite",
        "infinity", "consciousness", "reality", "metaphysics", "truth", "fate", "destiny",
        "eternity", "dimension", "quantum", "big bang", "spiritual", "time real"
    )

    fun route(
        prompt: String,
        hasImage: Boolean,
        lockedCrew: CrewMember? = null,
        stickyCrew: CrewMember? = null
    ): SwitchboardRouteDecision {
        if (lockedCrew != null && !hasImage) {
            return SwitchboardRouteDecision(
                crew = lockedCrew,
                isStickyCarryover = false,
                isForcedLock = true,
                reason = "Locked to ${lockedCrew.codename}"
            )
        }

        // Order 1: Image -> THE EYE
        if (hasImage) {
            return SwitchboardRouteDecision(
                crew = CrewMember.EYE,
                isStickyCarryover = false,
                isForcedLock = false,
                reason = "Visual payload -> THE EYE"
            )
        }

        val lower = prompt.lowercase(Locale.US)
        val tokens = lower.split(Regex("[^a-z0-9#+_-]+")).filter { it.isNotBlank() }.toSet()

        fun matchesAny(keywords: Set<String>): Boolean {
            return keywords.any { kw ->
                if (kw.contains(' ') || kw.contains('-')) {
                    lower.contains(kw)
                } else {
                    kw in tokens
                }
            }
        }

        val hasCodeFence = prompt.contains("```") || lower.contains("fun ") || lower.contains("def ")

        // Order 2: Code / tech -> THE FORGE
        if (hasCodeFence || matchesAny(forgeWords)) {
            return SwitchboardRouteDecision(
                crew = CrewMember.FORGE,
                isStickyCarryover = false,
                isForcedLock = false,
                reason = "Engineering signal -> THE FORGE"
            )
        }

        // Order 3: Business / strategy / cinema -> THE ROGUE (before Pulse!)
        if (matchesAny(rogueWords)) {
            return SwitchboardRouteDecision(
                crew = CrewMember.ROGUE,
                isStickyCarryover = false,
                isForcedLock = false,
                reason = "Strategy / Business -> THE ROGUE"
            )
        }

        // Order 4: Music / beats / lyrics / mixing -> THE PULSE
        if (matchesAny(pulseWords)) {
            return SwitchboardRouteDecision(
                crew = CrewMember.PULSE,
                isStickyCarryover = false,
                isForcedLock = false,
                reason = "Music / Production -> THE PULSE"
            )
        }

        // Order 5: Deep existential / cosmic "why" -> THE ORACLE
        if (matchesAny(oracleWords) || lower.startsWith("why is there") || lower.startsWith("why would god")) {
            return SwitchboardRouteDecision(
                crew = CrewMember.ORACLE,
                isStickyCarryover = false,
                isForcedLock = false,
                reason = "Philosophical core -> THE ORACLE"
            )
        }

        // Order 6: Sticky routing for ambiguous follow-ups, else THE ROGUE
        if (stickyCrew != null) {
            return SwitchboardRouteDecision(
                crew = stickyCrew,
                isStickyCarryover = true,
                isForcedLock = false,
                reason = "Sticky carryover -> ${stickyCrew.codename}"
            )
        }

        return SwitchboardRouteDecision(
            crew = CrewMember.ROGUE,
            isStickyCarryover = false,
            isForcedLock = false,
            reason = "Default central dispatch -> THE ROGUE"
        )
    }

    /**
     * Exact v2.1 FROSTBITE crew fallback chain with loop guard:
     * - PULSE -> ROGUE -> ORACLE
     * - ROGUE -> ORACLE
     * - Others -> remaining crew fallbacks (ending with ORACLE)
     */
    fun fallbackChainFor(primary: CrewMember): List<CrewMember> {
        val ordered = when (primary) {
            CrewMember.PULSE -> listOf(CrewMember.PULSE, CrewMember.ROGUE, CrewMember.ORACLE)
            CrewMember.ROGUE -> listOf(CrewMember.ROGUE, CrewMember.ORACLE)
            CrewMember.FORGE -> listOf(CrewMember.FORGE, CrewMember.ROGUE, CrewMember.ORACLE)
            CrewMember.EYE -> listOf(CrewMember.EYE, CrewMember.ORACLE)
            CrewMember.ORACLE -> listOf(CrewMember.ORACLE, CrewMember.ROGUE)
        }
        return ordered.distinct()
    }

    fun selectCouncilMembers(question: String, hasImage: Boolean): List<CrewMember> {
        val members = linkedSetOf(CrewMember.ORACLE, CrewMember.ROGUE)
        val primaryRoute = route(question, hasImage = hasImage)
        if (primaryRoute.crew == CrewMember.FORGE) members.add(CrewMember.FORGE)
        if (primaryRoute.crew == CrewMember.PULSE) members.add(CrewMember.PULSE)
        if (hasImage) members.add(CrewMember.EYE)
        return members.toList()
    }

    val coreGroundRules: String = """
        Core [R.I] Ground Rules:
        - Lead directly with the answer. No filler and no fake hype.
        - Never invent facts, sources, links, citations, or outputs. Say when unsure.
        - Never claim to have run actions or commands you did not execute.
        - Original lyrics only — never reproduce existing copyrighted song lyrics.
        - Hard limits (decline in one plain line): mass-casualty weapons, sexual content involving minors, or targeting/stalking/harming real people.
    """.trimIndent()
}
