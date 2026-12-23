package com.cowrack

import com.cowrack.data.FactoryPatches
import com.cowrack.data.PatchRepository
import com.cowrack.model.PortDirection
import com.cowrack.model.RackLimits
import com.cowrack.model.RackPatch
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PatchSerializationTest {

    @Test
    fun all16FactoryPatchesAreValidAndRoundTripJson() {
        assertEquals(11, FactoryPatches.ALL.size)
        assertEquals(
            "Factory patch ids must be unique",
            FactoryPatches.ALL.size,
            FactoryPatches.ALL.map { it.id }.toSet().size
        )

        for (patch in FactoryPatches.ALL) {
            val moduleMap = patch.modules.associateBy { it.id }
            assertTrue("Patch ${patch.name} missing OUT module", patch.modules.any { it.type.code == "OUT" })
            assertEquals(
                "Patch ${patch.name} has duplicate module ids",
                patch.modules.size,
                moduleMap.size
            )
            assertEquals(
                "Patch ${patch.name} has duplicate cable ids",
                patch.cables.size,
                patch.cables.map { it.id }.toSet().size
            )

            // Every module must fit its row's HP budget.
            for (module in patch.modules) {
                assertTrue(
                    "Module ${module.id} in ${patch.name} is on row ${module.row}, " +
                        "outside rowCount ${patch.rowCount}",
                    module.row in 0 until patch.rowCount
                )
            }
            for ((row, modulesInRow) in patch.modules.groupBy { it.row }) {
                val usedHp = modulesInRow.sumOf { it.type.hpWidth }
                assertTrue(
                    "Patch ${patch.name} row $row uses ${usedHp}HP, " +
                        "over the ${RackLimits.MAX_ROW_HP}HP row limit",
                    usedHp <= RackLimits.MAX_ROW_HP
                )
            }

            // Every parameter override must name a real parameter and stay
            // inside its range. Unknown ids are silently ignored by the DSP
            // (this is how the old presets' "punch" kick setting, whose real
            // id is "snap", never did anything), and out-of-range values are
            // silently clamped, so both are treated as preset bugs here.
            for (module in patch.modules) {
                for ((paramId, value) in module.params) {
                    val spec = module.type.paramById(paramId)
                    assertNotNull(
                        "Module ${module.id} (${module.type.code}) in ${patch.name} " +
                            "sets unknown param '$paramId'",
                        spec
                    )
                    assertTrue(
                        "Module ${module.id} in ${patch.name} sets $paramId=$value, " +
                            "outside [${spec!!.min}, ${spec.max}]",
                        value in spec.min..spec.max
                    )
                }
            }

            // Snapshots must reference real modules and parameters too.
            for (snapshot in patch.snapshots) {
                for ((moduleId, params) in snapshot.moduleParams) {
                    val module = moduleMap[moduleId]
                    assertNotNull(
                        "Snapshot ${snapshot.name} in ${patch.name} " +
                            "references missing module $moduleId",
                        module
                    )
                    for ((paramId, value) in params) {
                        val spec = module!!.type.paramById(paramId)
                        assertNotNull(
                            "Snapshot ${snapshot.name} in ${patch.name} sets unknown " +
                                "param '$paramId' on $moduleId",
                            spec
                        )
                        assertTrue(
                            "Snapshot ${snapshot.name} in ${patch.name} sets " +
                                "$moduleId.$paramId=$value, outside " +
                                "[${spec!!.min}, ${spec.max}]",
                            value in spec.min..spec.max
                        )
                    }
                }
            }

            for (cable in patch.cables) {
                val fromMod = moduleMap[cable.fromModuleId]
                val toMod = moduleMap[cable.toModuleId]
                assertNotNull("Cable ${cable.id} in ${patch.name} missing fromModule ${cable.fromModuleId}", fromMod)
                assertNotNull("Cable ${cable.id} in ${patch.name} missing toModule ${cable.toModuleId}", toMod)

                val fromPort = fromMod!!.type.portById(cable.fromPortId)
                val toPort = toMod!!.type.portById(cable.toPortId)
                assertNotNull("Missing fromPort ${cable.fromPortId} on ${fromMod.type.code}", fromPort)
                assertNotNull("Missing toPort ${cable.toPortId} on ${toMod.type.code}", toPort)
                assertEquals(PortDirection.OUTPUT, fromPort!!.direction)
                assertEquals(PortDirection.INPUT, toPort!!.direction)
            }

            val encoded = PatchRepository.json.encodeToString(patch)
            val decoded = PatchRepository.json.decodeFromString<RackPatch>(encoded)
            assertEquals(patch.id, decoded.id)
            assertEquals(patch.modules.size, decoded.modules.size)
            assertEquals(patch.cables.size, decoded.cables.size)
            assertEquals(patch.snapshots.size, decoded.snapshots.size)
        }
    }
}
