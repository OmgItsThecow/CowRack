package com.cowrack.data

import com.cowrack.model.MacroKnobDef
import com.cowrack.model.ModuleInstance
import com.cowrack.model.ModuleType
import com.cowrack.model.PatchCable
import com.cowrack.model.RackPatch
import com.cowrack.model.SubRackTemplate
import java.util.UUID

data class InstantiatedSubRack(
    val patch: RackPatch,
    val addedModuleIds: List<String>
)

object SubRackLibrary {

    val BUILT_IN: List<SubRackTemplate> by lazy {
        listOf(
            westCoastAcidVoice(),
            polySynthCore(),
            euclideanDrumBus(),
            ambientShimmerFxChain()
        )
    }

    private fun tm(
        id: String,
        type: ModuleType,
        slot: Int,
        overrides: Map<String, Float> = emptyMap(),
        customData: Map<String, String> = emptyMap()
    ): ModuleInstance = ModuleInstance(
        id = id,
        type = type,
        row = 0,
        slotIndex = slot,
        params = type.defaultParams() + overrides,
        customData = customData
    )

    private fun tc(id: String, fromM: String, fromP: String, toM: String, toP: String, color: Int): PatchCable =
        PatchCable(id, fromM, fromP, toM, toP, color)

    private fun westCoastAcidVoice() = SubRackTemplate(
        id = "builtin_west_coast_voice",
        name = "West-Coast Acid Voice",
        description = "Pre-patched VCO + ZDF VCF + ADSR ENV + Dual VCA monophonic or 8-voice acid synth voice.",
        modules = listOf(
            tm("vco", ModuleType.VCO, 0, mapOf("coarse" to -12f, "fmAmt" to 0.2f)),
            tm("vcf", ModuleType.VCF, 1, mapOf("cutoff" to 580f, "res" to 0.64f, "cvAmt" to 0.72f, "drive" to 1.7f)),
            tm("env", ModuleType.ENV, 2, mapOf("att" to 0.005f, "dec" to 0.26f, "sus" to 0.18f, "rel" to 0.2f)),
            tm("vca", ModuleType.VCA, 3, mapOf("lvl1" to 0.9f, "curve" to 0.7f))
        ),
        cables = listOf(
            tc("c1", "vco", "saw", "vcf", "in", 0),
            tc("c2", "env", "env", "vcf", "cutCv", 3),
            tc("c3", "vcf", "lp", "vca", "in1", 0),
            tc("c4", "env", "env", "vca", "cv1", 3)
        ),
        macros = listOf(
            MacroKnobDef("m1", "Cutoff", "vcf", "cutoff"),
            MacroKnobDef("m2", "Resonance", "vcf", "res"),
            MacroKnobDef("m3", "Env Decay", "env", "dec"),
            MacroKnobDef("m4", "Level", "vca", "lvl1")
        )
    )

    private fun polySynthCore() = SubRackTemplate(
        id = "builtin_poly_synth_core",
        name = "8-Voice Poly Synth Core",
        description = "Wavetable VCO -> ZDF VCF -> ENV -> VCA ready to receive MIDI:POLY polyphonic CV & Gate cables.",
        modules = listOf(
            tm("wt", ModuleType.WT_VCO, 0, mapOf("bank" to 0f, "pos" to 0.35f, "fold" to 0.28f)),
            tm("vcf", ModuleType.VCF, 1, mapOf("cutoff" to 1650f, "res" to 0.34f, "cvAmt" to 0.55f)),
            tm("env", ModuleType.ENV, 2, mapOf("att" to 0.02f, "dec" to 0.55f, "sus" to 0.62f, "rel" to 0.85f)),
            tm("vca", ModuleType.VCA, 3, mapOf("lvl1" to 0.85f, "curve" to 0.65f))
        ),
        cables = listOf(
            tc("c1", "wt", "out", "vcf", "in", 0),
            tc("c2", "env", "env", "vcf", "cutCv", 3),
            tc("c3", "vcf", "lp", "vca", "in1", 0),
            tc("c4", "env", "env", "vca", "cv1", 3)
        ),
        macros = listOf(
            MacroKnobDef("m1", "WT Pos", "wt", "pos"),
            MacroKnobDef("m2", "Wavefold", "wt", "fold"),
            MacroKnobDef("m3", "Cutoff", "vcf", "cutoff"),
            MacroKnobDef("m4", "Release", "env", "rel")
        )
    )

    private fun euclideanDrumBus() = SubRackTemplate(
        id = "builtin_euclidean_drum_bus",
        name = "Euclidean 3-Piece Drum Bus",
        description = "EUCLID trigger sequencer wired into Kick, Snare & Hat DRUM:VOICE engines summed in MIX:4.",
        modules = listOf(
            tm("euc", ModuleType.EUCLID, 0, mapOf("s1" to 16f, "f1" to 4f, "s2" to 16f, "f2" to 5f, "s3" to 12f, "f3" to 7f)),
            tm("kick", ModuleType.DRUM_VOICE, 1, mapOf("model" to 0f, "decay" to 0.34f, "punch" to 0.82f)),
            tm("snare", ModuleType.DRUM_VOICE, 2, mapOf("model" to 1f, "decay" to 0.22f, "tone" to 0.65f)),
            tm("hat", ModuleType.DRUM_VOICE, 3, mapOf("model" to 3f, "decay" to 0.08f, "tone" to 0.75f)),
            tm("mix", ModuleType.MIX_4, 4, mapOf("l1" to 1.0f, "l2" to 0.72f, "l3" to 0.55f, "p2" to -0.25f, "p3" to 0.3f))
        ),
        cables = listOf(
            tc("c1", "euc", "out1", "kick", "trig", 2),
            tc("c2", "euc", "out2", "snare", "trig", 2),
            tc("c3", "euc", "out3", "hat", "trig", 2),
            tc("c4", "kick", "out", "mix", "in1", 0),
            tc("c5", "snare", "out", "mix", "in2", 0),
            tc("c6", "hat", "out", "mix", "in3", 5)
        ),
        macros = listOf(
            MacroKnobDef("m1", "Kick Hits", "euc", "f1"),
            MacroKnobDef("m2", "Snare Hits", "euc", "f2"),
            MacroKnobDef("m3", "Hat Hits", "euc", "f3"),
            MacroKnobDef("m4", "Bus Gain", "mix", "master")
        )
    )

    private fun ambientShimmerFxChain() = SubRackTemplate(
        id = "builtin_shimmer_fx_chain",
        name = "Ambient Shimmer FX Chain",
        description = "Stereo 6-Stage Phaser -> Ping-Pong Delay -> Shimmer FDN Reverb -> Master EQ & Bus Compressor.",
        modules = listOf(
            tm("phs", ModuleType.FX_PHASE, 0, mapOf("rate" to 0.45f, "depth" to 0.65f, "mix" to 0.42f)),
            tm("dly", ModuleType.FX_DLY1, 1, mapOf("timeL" to 285f, "timeR" to 428f, "feedback" to 0.48f, "mix" to 0.36f)),
            tm("rvb", ModuleType.FX_RVB2, 2, mapOf("decay" to 0.88f, "shimmer" to 0.42f, "mix" to 0.45f)),
            tm("eq", ModuleType.EQ_COMP, 3, mapOf("lowDb" to 1.5f, "highDb" to 2.0f, "threshDb" to -14f, "ratio" to 3.0f))
        ),
        cables = listOf(
            tc("c1", "phs", "outL", "dly", "inL", 0),
            tc("c2", "phs", "outR", "dly", "inR", 5),
            tc("c3", "dly", "outL", "rvb", "inL", 0),
            tc("c4", "dly", "outR", "rvb", "inR", 5),
            tc("c5", "rvb", "outL", "eq", "inL", 0),
            tc("c6", "rvb", "outR", "eq", "inR", 5)
        ),
        macros = listOf(
            MacroKnobDef("m1", "Phase Rate", "phs", "rate"),
            MacroKnobDef("m2", "Delay FB", "dly", "feedback"),
            MacroKnobDef("m3", "Shimmer", "rvb", "shimmer"),
            MacroKnobDef("m4", "Comp Thresh", "eq", "threshDb")
        )
    )

    fun instantiateSubRack(
        template: SubRackTemplate,
        existingPatch: RackPatch,
        targetRow: Int,
        cableColorOffset: Int = 0
    ): InstantiatedSubRack {
        val safeRow = targetRow.coerceIn(0, (existingPatch.rowCount - 1).coerceAtLeast(0))
        val prefix = "sr_${UUID.randomUUID().toString().take(5)}"
        val startSlot = (existingPatch.modules.filter { it.row == safeRow }.maxOfOrNull { it.slotIndex } ?: -1) + 1

        val sortedMods = template.modules.sortedWith(compareBy({ it.row }, { it.slotIndex }))
        val idRemap = HashMap<String, String>(sortedMods.size)
        val newModules = sortedMods.mapIndexed { idx, mod ->
            val mappedId = "${prefix}_${mod.type.name.lowercase()}_$idx"
            idRemap[mod.id] = mappedId
            mod.copy(
                id = mappedId,
                row = safeRow,
                slotIndex = startSlot + idx
            )
        }

        val newCables = template.cables.mapIndexedNotNull { idx, c ->
            val fId = idRemap[c.fromModuleId] ?: return@mapIndexedNotNull null
            val tId = idRemap[c.toModuleId] ?: return@mapIndexedNotNull null
            c.copy(
                id = "${prefix}_c_${idx}_${UUID.randomUUID().toString().take(4)}",
                fromModuleId = fId,
                toModuleId = tId,
                colorIndex = (c.colorIndex + cableColorOffset) % 8
            )
        }

        return InstantiatedSubRack(
            patch = existingPatch.copy(
                modules = existingPatch.modules + newModules,
                cables = existingPatch.cables + newCables
            ),
            addedModuleIds = newModules.map { it.id }
        )
    }

    fun extractSubRack(
        patch: RackPatch,
        selectedModuleIds: Set<String>,
        name: String,
        description: String = ""
    ): SubRackTemplate? {
        val picked = patch.modules
            .filter { it.id in selectedModuleIds }
            .sortedWith(compareBy({ it.row }, { it.slotIndex }))
        if (picked.isEmpty()) return null

        val normalizedModules = picked.mapIndexed { idx, m ->
            m.copy(row = 0, slotIndex = idx)
        }
        val internalCables = patch.cables.filter {
            it.fromModuleId in selectedModuleIds && it.toModuleId in selectedModuleIds
        }

        val macros = ArrayList<MacroKnobDef>(4)
        for (m in normalizedModules) {
            val firstParam = m.type.params.firstOrNull { p ->
                p.steppedLabels.isEmpty()
            } ?: m.type.params.firstOrNull()
            if (firstParam != null && macros.size < 4) {
                macros += MacroKnobDef(
                    id = "mac_${macros.size + 1}",
                    label = "${m.type.code} ${firstParam.label}",
                    targetModuleId = m.id,
                    targetParamId = firstParam.id
                )
            }
        }

        val safeName = name.trim().ifEmpty { "Custom Sub-Rack" }
        return SubRackTemplate(
            id = "sub_${safeName.lowercase().replace(Regex("[^a-z0-9]+"), "_")}_${System.currentTimeMillis() % 10000}",
            name = safeName,
            description = description.trim().ifEmpty {
                "${normalizedModules.size} modules, ${internalCables.size} internal cables"
            },
            modules = normalizedModules,
            cables = internalCables,
            macros = macros
        )
    }
}
