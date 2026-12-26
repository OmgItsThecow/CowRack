package com.cowrack.data

import com.cowrack.model.ModuleType
import com.cowrack.model.PerformanceControl
import com.cowrack.model.PerformanceGroups
import com.cowrack.model.RackPatch

/**
 * Builds curated Performance View macro mappings (8-12 controls) for a patch by
 * scanning the modules it actually contains and picking the most expressive,
 * fun-to-play parameters, with action-oriented labels and safe "sweet spot" ranges.
 */
object PerformanceMappings {
    const val MAX_CONTROLS = 12
    private const val MAX_PER_GROUP = 5

    private class Rule(
        val type: ModuleType,
        val param: String,
        val label: String,
        val control: String,
        val group: String,
        val priority: Int,
        /** Sweet-spot as fractions (0..1) of the parameter's full range. */
        val lo: Float = 0f,
        val hi: Float = 1f
    )

    private val RULES: List<Rule> = listOf(
        // Tone
        Rule(ModuleType.VCF, "cutoff", "Open", "knob", "Tone", 1, 0.05f, 0.95f),
        Rule(ModuleType.VCF, "res", "Squeal", "knob", "Tone", 2, 0f, 0.85f),
        Rule(ModuleType.VCF, "drive", "Grit", "knob", "Tone", 3, 0f, 0.8f),
        Rule(ModuleType.UNISON, "cutoff", "Bright", "knob", "Tone", 3, 0.05f, 0.95f),
        Rule(ModuleType.UNISON, "detune", "Thick", "slider", "Tone", 5, 0f, 0.8f),
        Rule(ModuleType.VCO, "fmAmt", "FM", "knob", "Tone", 4, 0f, 0.8f),
        Rule(ModuleType.VCO, "pw", "Pulse", "slider", "Tone", 7, 0.1f, 0.9f),
        Rule(ModuleType.WT_VCO, "fold", "Fold", "knob", "Tone", 4, 0f, 0.8f),
        Rule(ModuleType.WT_VCO, "pos", "Morph", "slider", "Tone", 5),
        Rule(ModuleType.FM_OP, "index", "FM Bite", "knob", "Tone", 3, 0f, 0.8f),
        Rule(ModuleType.FM_OP, "feedback", "Fizz", "knob", "Tone", 6, 0f, 0.75f),
        Rule(ModuleType.SUPERSAW, "detune", "Spread", "slider", "Tone", 5, 0f, 0.85f),
        Rule(ModuleType.PAD, "morph", "Morph", "slider", "Tone", 5),
        Rule(ModuleType.PLUCK, "brightness", "Bright", "knob", "Tone", 5),
        Rule(ModuleType.FX_DIST, "drive", "Crunch", "knob", "Tone", 4, 0f, 0.85f),
        Rule(ModuleType.FX_BIT, "bits", "Crush", "knob", "Tone", 6, 0.2f, 1f),
        // Rhythm
        Rule(ModuleType.ENV, "dec", "Decay", "slider", "Rhythm", 1, 0.03f, 0.9f),
        Rule(ModuleType.ENV, "att", "Attack", "slider", "Rhythm", 3, 0f, 0.7f),
        Rule(ModuleType.DRUM_VOICE, "decay", "Boom", "slider", "Rhythm", 2, 0.05f, 0.95f),
        Rule(ModuleType.DRUM_VOICE, "snap", "Snap", "knob", "Rhythm", 5),
        Rule(ModuleType.FM_OP, "decay", "Ring", "slider", "Rhythm", 4, 0.03f, 0.9f),
        Rule(ModuleType.PLUCK, "damping", "Sustain", "slider", "Rhythm", 4),
        Rule(ModuleType.SEQ_RAND, "density", "Density", "knob", "Rhythm", 2),
        Rule(ModuleType.CHANCE, "p1", "Chance", "slider", "Rhythm", 3),
        Rule(ModuleType.EUCLID, "f1", "Hits", "knob", "Rhythm", 3),
        Rule(ModuleType.CLOCK, "swing", "Swing", "slider", "Rhythm", 4, 0f, 0.7f),
        Rule(ModuleType.SEQ_TECH, "slideTime", "Slide", "slider", "Rhythm", 4),
        Rule(ModuleType.SEQ_STEP, "gateLen", "Gate", "slider", "Rhythm", 6, 0.1f, 0.95f),
        Rule(ModuleType.SUPERSAW, "dec", "Pluck", "slider", "Rhythm", 6),
        // Motion
        Rule(ModuleType.LFO, "rate", "LFO Rate", "knob", "Motion", 1),
        Rule(ModuleType.LFO, "depth", "Mod Depth", "slider", "Motion", 2, 0f, 0.9f),
        Rule(ModuleType.FX_PHASE, "rate", "Swirl", "knob", "Motion", 3),
        Rule(ModuleType.FX_PHASE, "depth", "Swirl Depth", "slider", "Motion", 5, 0f, 0.9f),
        Rule(ModuleType.FX_GRAIN, "density", "Grains", "knob", "Motion", 3),
        Rule(ModuleType.MATHS, "rise1", "Rise", "knob", "Motion", 4),
        Rule(ModuleType.SLW, "rise1", "Glide", "knob", "Motion", 5),
        Rule(ModuleType.FX_VINYL, "wow", "Wobble", "slider", "Motion", 6),
        // Space
        Rule(ModuleType.FX_DLY1, "feedback", "Echoes", "knob", "Space", 1, 0f, 0.85f),
        Rule(ModuleType.FX_DLY1, "timeL", "Echo Time", "knob", "Space", 3),
        Rule(ModuleType.FX_DLY1, "mix", "Echo Mix", "slider", "Space", 2, 0f, 0.8f),
        Rule(ModuleType.FX_RVB1, "mix", "Space", "slider", "Space", 2, 0f, 0.8f),
        Rule(ModuleType.FX_RVB1, "size", "Room", "slider", "Space", 4),
        Rule(ModuleType.FX_RVB2, "mix", "Wash", "slider", "Space", 2, 0f, 0.8f),
        Rule(ModuleType.FX_RVB2, "shimmer", "Shimmer", "knob", "Space", 1, 0f, 0.9f),
        Rule(ModuleType.FX_RVB2, "decay", "Tail", "slider", "Space", 4, 0f, 0.9f),
        Rule(ModuleType.FX_GRAIN, "freeze", "Freeze", "slider", "Space", 5),
        Rule(ModuleType.FX_GRAIN, "mix", "Cloud", "slider", "Space", 3, 0f, 0.85f)
    )

    /** Auto-curated mapping for [patch] (8-12 controls when the patch has enough). */
    fun auto(patch: RackPatch): List<PerformanceControl> {
        data class Cand(val rule: Rule, val moduleId: String, val order: Int)
        val cands = ArrayList<Cand>()
        patch.modules.forEachIndexed { idx, m ->
            RULES.filter { it.type == m.type && m.type.paramById(it.param) != null }
                .forEach { cands += Cand(it, m.id, idx) }
        }
        val sorted = cands.sortedWith(compareBy({ it.rule.priority }, { it.order }))
        val chosen = ArrayList<Cand>()
        val perGroup = HashMap<String, Int>()
        // Round-robin across groups so every category is represented.
        val queues = PerformanceGroups.ALL.associateWith { g ->
            sorted.filter { it.rule.group == g }.toMutableList()
        }
        var progressed = true
        while (chosen.size < MAX_CONTROLS && progressed) {
            progressed = false
            for (g in PerformanceGroups.ALL) {
                if (chosen.size >= MAX_CONTROLS) break
                val q = queues.getValue(g)
                if (q.isNotEmpty() && (perGroup[g] ?: 0) < MAX_PER_GROUP) {
                    chosen += q.removeAt(0)
                    perGroup[g] = (perGroup[g] ?: 0) + 1
                    progressed = true
                }
            }
        }
        val labelCount = HashMap<String, Int>()
        chosen.forEach { labelCount.merge(it.rule.label, 1, Int::plus) }
        val seen = HashMap<String, Int>()
        return chosen
            .sortedWith(compareBy({ PerformanceGroups.ALL.indexOf(it.rule.group) }, { it.rule.priority }, { it.order }))
            .map { c ->
                val spec = patch.modules.first { it.id == c.moduleId }.type.paramById(c.rule.param)!!
                val span = spec.max - spec.min
                val n = seen.merge(c.rule.label, 1, Int::plus)!!
                val label = if ((labelCount[c.rule.label] ?: 1) > 1) "${c.rule.label} $n" else c.rule.label
                PerformanceControl(
                    moduleId = c.moduleId,
                    paramId = c.rule.param,
                    label = label,
                    controlType = c.rule.control,
                    group = c.rule.group,
                    min = spec.min + span * c.rule.lo,
                    max = spec.min + span * c.rule.hi
                )
            }
    }

    /**
     * Mapping to display for [patch]: its own, else the factory preset's (for
     * sessions saved before this feature), else an auto-curated suggestion.
     */
    fun effective(patch: RackPatch): List<PerformanceControl> {
        if (patch.performanceMapping.isNotEmpty()) return patch.performanceMapping
        FactoryPatches.ALL.firstOrNull { it.id == patch.id }?.performanceMapping
            ?.filter { c -> patch.modules.any { it.id == c.moduleId } }
            ?.takeIf { it.isNotEmpty() }?.let { return it }
        return auto(patch)
    }
}
