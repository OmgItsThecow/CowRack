package com.cowrack.model

import androidx.compose.ui.graphics.Color
import kotlinx.serialization.Serializable

object CablePalette {
    val COLORS: List<Color> = listOf(
        Color(0xFF4FD1C5), // Spellchord Turquoise
        Color(0xFFF2A63B), // Analog Amber
        Color(0xFFFB7185), // Eurorack Rose
        Color(0xFFA78BFA), // Violet CV
        Color(0xFF38BDF8), // Electric Sky
        Color(0xFF34D399), // Mint Gate
        Color(0xFFFBBF24), // Gold Braided
        Color(0xFFF472B6)  // Neon Magenta
    )

    fun colorAt(index: Int): Color = COLORS[((index % COLORS.size) + COLORS.size) % COLORS.size]
}

@Serializable
data class ModuleInstance(
    val id: String,
    val type: ModuleType,
    val row: Int,
    val slotIndex: Int,
    val params: Map<String, Float> = type.defaultParams(),
    val customData: Map<String, String> = emptyMap()
)

@Serializable
data class PatchCable(
    val id: String,
    val fromModuleId: String,
    val fromPortId: String,
    val toModuleId: String,
    val toPortId: String,
    val colorIndex: Int = 0
)

@Serializable
data class MidiCcBinding(
    val cc: Int,
    val channel: Int = -1, // -1 = Omni
    val moduleId: String,
    val paramId: String
)

@Serializable
data class RackSnapshot(
    val slotIndex: Int,
    val name: String,
    val moduleParams: Map<String, Map<String, Float>>
)

@Serializable
data class MacroKnobDef(
    val id: String,
    val label: String,
    val targetModuleId: String,
    val targetParamId: String
)

@Serializable
data class SubRackTemplate(
    val id: String,
    val name: String,
    val description: String,
    val modules: List<ModuleInstance>,
    val cables: List<PatchCable>,
    val macros: List<MacroKnobDef> = emptyList(),
    val createdAtMs: Long = System.currentTimeMillis()
)

/** Performance View groups, in display order. */
object PerformanceGroups {
    val ALL = listOf("Tone", "Rhythm", "Motion", "Space")
}

/**
 * One macro control shown in Performance View. Bound two-way to the real
 * module parameter; [min]/[max] trim the playable "sweet spot" (null = full range).
 */
@Serializable
data class PerformanceControl(
    val moduleId: String,
    val paramId: String,
    val label: String,
    val controlType: String = "knob", // "knob" | "slider"
    val group: String = "Tone",       // Tone | Rhythm | Motion | Space
    val min: Float? = null,
    val max: Float? = null
)

@Serializable
data class RackPatch(
    val id: String,
    val name: String,
    val author: String = "CowRack Studio",
    val description: String = "",
    val rowCount: Int = 2,
    val modules: List<ModuleInstance>,
    val cables: List<PatchCable>,
    val ccBindings: List<MidiCcBinding> = emptyList(),
    val snapshots: List<RackSnapshot> = emptyList(),
    val performanceMapping: List<PerformanceControl> = emptyList(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class PortRef(
    val moduleId: String,
    val portId: String,
    val direction: PortDirection,
    val kind: SignalKind
)

/** Eurorack rack geometry limits shared by every platform. */
object RackLimits {
    const val MAX_ROW_HP = 104
    const val MAX_ROWS = 8
}
