package com.cowrack

import com.cowrack.data.FactoryPatches
import com.cowrack.data.PatchRepository
import com.cowrack.model.PortDirection
import com.cowrack.model.RackPatch
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PatchSerializationTest {

    @Test
    fun all8FactoryPatchesHaveValidCablesAndRoundTripJson() {
        assertEquals(13, FactoryPatches.ALL.size)

        for (patch in FactoryPatches.ALL) {
            val moduleMap = patch.modules.associateBy { it.id }
            assertTrue("Patch ${patch.name} missing OUT module", patch.modules.any { it.type.code == "OUT" })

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
