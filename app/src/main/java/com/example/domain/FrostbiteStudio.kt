package com.example.domain

import java.util.Locale
import kotlin.math.roundToInt

/**
 * The Studio — Offline deterministic music maths for v2.1 "FROSTBITE".
 * Zero AI required: computes exact /bpm delay/note tables, /key scales & progressions, and /tap BPM.
 */
object FrostbiteStudio {

    private val chromaticSharp = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    private val flatToSharp = mapOf(
        "DB" to "C#",
        "EB" to "D#",
        "GB" to "F#",
        "AB" to "G#",
        "BB" to "A#"
    )

    fun analyzeBpm(bpm: Double): String {
        if (bpm <= 20.0 || bpm > 360.0) {
            return "Studio Error: Enter a BPM between 20 and 360 (e.g. `/bpm 113`)."
        }
        val quarterMs = 60_000.0 / bpm
        val eighthMs = quarterMs / 2.0
        val sixteenthMs = quarterMs / 4.0
        val dottedEighthMs = eighthMs * 1.5
        val tripletEighthMs = quarterMs / 3.0
        val oneBarMs = quarterMs * 4.0
        val sixteenBarSec = (oneBarMs * 16.0) / 1_000.0
        val halfTime = bpm / 2.0
        val doubleTime = bpm * 2.0

        val genreHint = when {
            bpm in 108.0..118.0 -> "Amapiano / Afro-House pocket"
            bpm in 119.0..132.0 -> "Gqom / House / Afro-Tech"
            bpm in 135.0..150.0 -> "Drill / Trap double-time"
            bpm in 65.0..98.0 -> "Boom-bap / R&B / Slow Trap"
            else -> "Custom tempo grid"
        }

        return buildString {
            appendLine("## THE STUDIO — BPM TIMING GRID (${formatNum(bpm)} BPM)")
            appendLine("**Pocket:** $genreHint")
            appendLine()
            appendLine("| Subdivision | Duration |")
            appendLine("|---|---|")
            appendLine("| **1/4 Note (1 Beat)** | ${formatNum(quarterMs)} ms |")
            appendLine("| **1/8 Note** | ${formatNum(eighthMs)} ms |")
            appendLine("| **1/16 Note** | ${formatNum(sixteenthMs)} ms |")
            appendLine("| **Dotted 1/8 Delay** | ${formatNum(dottedEighthMs)} ms |")
            appendLine("| **1/8 Triplet (1/8T)** | ${formatNum(tripletEighthMs)} ms |")
            appendLine("| **1 Bar (4/4)** | ${formatNum(oneBarMs)} ms |")
            appendLine("| **16-Bar Verse** | ${formatNum(sixteenBarSec)} s |")
            appendLine()
            append("**Half-time:** ${formatNum(halfTime)} BPM • **Double-time:** ${formatNum(doubleTime)} BPM")
        }
    }

    fun analyzeKey(query: String): String {
        val parts = query.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (parts.isEmpty()) {
            return "Usage: `/key F minor` or `/key C# major`"
        }
        val rawRoot = parts[0].uppercase(Locale.US)
        val normalizedRoot = flatToSharp[rawRoot] ?: rawRoot
        val rootIdx = chromaticSharp.indexOf(normalizedRoot)
        if (rootIdx < 0) {
            return "Studio Error: Unrecognized root note '${parts[0]}'. Try e.g. `/key F minor` or `/key A major`."
        }
        val modeArg = parts.getOrNull(1)?.lowercase(Locale.US) ?: "minor"
        val isMinor = modeArg.startsWith("min") || modeArg == "m"

        val intervals = if (isMinor) listOf(0, 2, 3, 5, 7, 8, 10) else listOf(0, 2, 4, 5, 7, 9, 11)
        val scaleNotes = intervals.map { offset -> chromaticSharp[(rootIdx + offset) % 12] }

        val chordQualities = if (isMinor) {
            listOf("m" to "i", "dim" to "ii°", "" to "III", "m" to "iv", "m" to "v", "" to "VI", "" to "VII")
        } else {
            listOf("" to "I", "m" to "ii", "m" to "iii", "" to "IV", "" to "V", "m" to "vi", "dim" to "vii°")
        }

        val chordList = scaleNotes.zip(chordQualities).map { (note, qual) ->
            val (suffix, numeral) = qual
            "$numeral: $note$suffix"
        }

        val relativeNote = if (isMinor) {
            "${chromaticSharp[(rootIdx + 3) % 12]} major"
        } else {
            "${chromaticSharp[(rootIdx + 9) % 12]} minor"
        }

        val progressions = if (isMinor) {
            listOf(
                "Amapiano / Deep: i – VI – III – VII (${scaleNotes[0]}m – ${scaleNotes[5]} – ${scaleNotes[2]} – ${scaleNotes[6]})",
                "Dark Trap / Drill: i – VI – v (${scaleNotes[0]}m – ${scaleNotes[5]} – ${scaleNotes[4]}m)",
                "Melodic R&B / Soul: i – iv – VII – VI (${scaleNotes[0]}m – ${scaleNotes[3]}m – ${scaleNotes[6]} – ${scaleNotes[5]})"
            )
        } else {
            listOf(
                "Afrobeats / Anthem: I – V – vi – IV (${scaleNotes[0]} – ${scaleNotes[4]} – ${scaleNotes[5]}m – ${scaleNotes[3]})",
                "Uplifting R&B: IV – V – iii – vi (${scaleNotes[3]} – ${scaleNotes[4]} – ${scaleNotes[2]}m – ${scaleNotes[5]}m)",
                "Gospel / Warm Pop: I – vi – IV – V (${scaleNotes[0]} – ${scaleNotes[5]}m – ${scaleNotes[3]} – ${scaleNotes[4]})"
            )
        }

        val modeTitle = if (isMinor) "Minor" else "Major"
        return buildString {
            appendLine("## THE STUDIO — $normalizedRoot $modeTitle")
            appendLine("**Scale Notes:** ${scaleNotes.joinToString(" – ")}")
            appendLine("**Relative Key:** $relativeNote")
            appendLine("**Diatonic Chords:** ${chordList.joinToString(" | ")}")
            appendLine()
            appendLine("**Progressions to Try:**")
            progressions.forEach { appendLine("- $it") }
        }
    }

    fun computeBpmFromTaps(timestampsMs: List<Long>): Double? {
        if (timestampsMs.size < 2) return null
        val diffs = timestampsMs.zipWithNext { a, b -> (b - a).coerceAtLeast(150L) }
            .filter { it in 150L..3000L }
        if (diffs.isEmpty()) return null
        val avgIntervalMs = diffs.average()
        return ((60_000.0 / avgIntervalMs) * 10.0).roundToInt() / 10.0
    }

    private fun formatNum(value: Double): String {
        return String.format(Locale.US, "%.1f", value)
    }
}
