package com.cowrack.dsp

import com.cowrack.model.ModuleInstance
import com.cowrack.model.ModuleType
import com.cowrack.model.PatchCable
import com.cowrack.model.RackPatch

/**
 * Compiled topological DSP graph that supports:
 * - Arbitrary 1-to-many stacked outputs
 * - Automatic summing on many-to-1 stacked inputs
 * - 1..8-voice polyphonic patch cables with automatic mono->poly broadcasting
 * - Feedback cycles resolved deterministically with 1-block (2.67 ms) delay memory
 * - Pure JVM execution for deterministic unit tests as well as Oboe / AudioTrack rendering
 */
class CompiledRackGraph(
    val orderedModules: List<DspModule>,
    val outModules: List<OutDsp>,
    val incomingByModule: Map<String, List<CompiledEdge>>,
    val cables: List<PatchCable>
) {
    data class CompiledEdge(
        val cableId: String,
        val fromModule: DspModule,
        val fromPortIdx: Int,
        val fromPortId: String,
        val toPortIdx: Int
    )

    companion object {
        fun compile(
            patch: RackPatch,
            existingPool: MutableMap<String, DspModule>
        ): CompiledRackGraph {
            val moduleMap = LinkedHashMap<String, DspModule>()
            val activeIds = HashSet<String>()
            for (inst in patch.modules) {
                activeIds.add(inst.id)
                val existing = existingPool[inst.id]
                val dsp = if (existing != null && existing.type == inst.type) {
                    existing
                } else {
                    DspModuleFactory.create(inst.id, inst.type).also { existingPool[inst.id] = it }
                }
                dsp.syncParams(inst.params)
                dsp.syncCustomData(inst.customData)
                moduleMap[inst.id] = dsp
            }
            existingPool.keys.retainAll(activeIds)

            // Build adjacency and in-degrees for topological sort
            val inDegree = HashMap<String, Int>()
            val outgoing = HashMap<String, MutableList<String>>()
            val incoming = HashMap<String, MutableList<CompiledEdge>>()
            for (id in moduleMap.keys) {
                inDegree[id] = 0
                outgoing[id] = ArrayList()
                incoming[id] = ArrayList()
            }

            for (cable in patch.cables) {
                val fromDsp = moduleMap[cable.fromModuleId] ?: continue
                val toDsp = moduleMap[cable.toModuleId] ?: continue
                val fIdx = fromDsp.outputIndex(cable.fromPortId)
                val tIdx = toDsp.inputIndex(cable.toPortId)
                if (fIdx < 0 || tIdx < 0) continue

                incoming[toDsp.instanceId]?.add(
                    CompiledEdge(
                        cableId = cable.id,
                        fromModule = fromDsp,
                        fromPortIdx = fIdx,
                        fromPortId = cable.fromPortId,
                        toPortIdx = tIdx
                    )
                )
                if (cable.fromModuleId != cable.toModuleId) {
                    outgoing[cable.fromModuleId]?.add(cable.toModuleId)
                    inDegree[cable.toModuleId] = (inDegree[cable.toModuleId] ?: 0) + 1
                }
            }

            val queue = ArrayDeque<String>()
            for ((id, deg) in inDegree) {
                if (deg == 0) queue.addLast(id)
            }

            val ordered = ArrayList<DspModule>(moduleMap.size)
            val visited = HashSet<String>()
            while (queue.isNotEmpty()) {
                val id = queue.removeFirst()
                if (!visited.add(id)) continue
                moduleMap[id]?.let { ordered.add(it) }
                for (next in outgoing[id].orEmpty()) {
                    val rem = (inDegree[next] ?: 1) - 1
                    inDegree[next] = rem
                    if (rem <= 0 && next !in visited) queue.addLast(next)
                }
            }

            // Append any nodes inside feedback loops deterministically (excluding OUT last)
            val remaining = moduleMap.values.filter { it.instanceId !in visited }
            ordered.addAll(remaining.filter { it.type != ModuleType.OUT })
            ordered.addAll(remaining.filter { it.type == ModuleType.OUT })

            // Ensure OUT modules evaluate at the very end if not already last
            val nonOut = ordered.filter { it.type != ModuleType.OUT }
            val outs = ordered.filterIsInstance<OutDsp>()

            return CompiledRackGraph(
                orderedModules = nonOut + outs,
                outModules = outs,
                incomingByModule = incoming,
                cables = patch.cables
            )
        }
    }

    fun renderBlock(ctx: DspContext, outInterleavedPcm: ShortArray? = null, outLeftFloat: FloatArray? = null, outRightFloat: FloatArray? = null) {
        for (m in orderedModules) {
            m.clearInputs()
            val edges = incomingByModule[m.instanceId].orEmpty()
            for (e in edges) {
                val srcCh = e.fromModule.outputPolyChannels[e.fromPortIdx].coerceIn(1, DspModule.MAX_POLY_CHANNELS)
                val prevCh = if (m.inputConnected[e.toPortIdx]) m.inputPolyChannels[e.toPortIdx] else 1
                val dstCh = maxOf(prevCh, srcCh)
                if (m.inputConnected[e.toPortIdx] && prevCh == 1 && dstCh > 1) {
                    val ch0 = m.inputPolyBuffers[e.toPortIdx][0]
                    for (c in 1 until dstCh) {
                        System.arraycopy(ch0, 0, m.inputPolyBuffers[e.toPortIdx][c], 0, DspMath.BLOCK_SIZE)
                    }
                }
                m.inputPolyChannels[e.toPortIdx] = dstCh
                m.inputConnected[e.toPortIdx] = true

                val srcPoly = e.fromModule.outputPolyBuffers[e.fromPortIdx]
                val dstPoly = m.inputPolyBuffers[e.toPortIdx]
                for (c in 0 until dstCh) {
                    val srcBuf = srcPoly[if (srcCh == 1) 0 else c]
                    val dstBuf = dstPoly[c]
                    for (i in 0 until DspMath.BLOCK_SIZE) {
                        dstBuf[i] += srcBuf[i]
                    }
                }
            }
            try {
                m.process(ctx)
            } catch (_: Throwable) {
                for (pIdx in m.outputPolyBuffers.indices) {
                    for (c in m.outputPolyBuffers[pIdx].indices) {
                        m.outputPolyBuffers[pIdx][c].fill(0f)
                    }
                }
            }
        }
        ctx.globalSyncPulse = false

        val sumL = outLeftFloat ?: FloatArray(DspMath.BLOCK_SIZE)
        val sumR = outRightFloat ?: FloatArray(DspMath.BLOCK_SIZE)
        sumL.fill(0f)
        sumR.fill(0f)
        for (outMod in outModules) {
            for (i in 0 until DspMath.BLOCK_SIZE) {
                sumL[i] += outMod.masterL[i]
                sumR[i] += outMod.masterR[i]
            }
        }
        for (i in 0 until DspMath.BLOCK_SIZE) {
            sumL[i] = DspMath.safeClamp(sumL[i], -1f, 1f)
            sumR[i] = DspMath.safeClamp(sumR[i], -1f, 1f)
        }
        if (outInterleavedPcm != null) {
            for (i in 0 until DspMath.BLOCK_SIZE) {
                outInterleavedPcm[i * 2] = DspMath.safeRoundToInt(sumL[i] * 32767f).coerceIn(-32768, 32767).toShort()
                outInterleavedPcm[i * 2 + 1] = DspMath.safeRoundToInt(sumR[i] * 32767f).coerceIn(-32768, 32767).toShort()
            }
        }
    }
}

