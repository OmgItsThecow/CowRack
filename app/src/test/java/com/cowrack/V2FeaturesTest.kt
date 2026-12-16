package com.cowrack

import com.cowrack.data.FactoryPatches
import com.cowrack.data.SubRackLibrary
import com.cowrack.dsp.CompiledRackGraph
import com.cowrack.dsp.DspContext
import com.cowrack.dsp.DspMath
import com.cowrack.dsp.DspModule
import com.cowrack.dsp.DspModuleFactory
import com.cowrack.dsp.EqCompDsp
import com.cowrack.dsp.MathsDsp
import com.cowrack.dsp.PluckDsp
import com.cowrack.dsp.WavCodec
import com.cowrack.dsp.WtVcoDsp
import com.cowrack.model.ModuleInstance
import com.cowrack.model.ModuleType
import com.cowrack.model.ParamSpec
import com.cowrack.model.PatchCable
import com.cowrack.model.PortDirection
import com.cowrack.model.RackPatch
import com.cowrack.sync.CowSyncPacket
import com.cowrack.viewmodel.RackViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class V2FeaturesTest {

    @Test
    fun polyphonicSignalChainRoutesMultipleVoicesThroughVcoVcfEnvVcaToOut() {
        val poly = ModuleInstance("poly1", ModuleType.MIDI_POLY, 0, 0, mapOf("voices" to 8f))
        val vco = ModuleInstance("vco1", ModuleType.VCO, 0, 1)
        val vcf = ModuleInstance("vcf1", ModuleType.VCF, 0, 2, mapOf("cutoff" to 4200f, "res" to 0.25f))
        val env = ModuleInstance("env1", ModuleType.ENV, 0, 3, mapOf("att" to 0.002f, "dec" to 0.2f, "sus" to 0.9f))
        val vca = ModuleInstance("vca1", ModuleType.VCA, 0, 4)
        val out = ModuleInstance("out1", ModuleType.OUT, 0, 5)

        val patch = RackPatch(
            id = "poly_test",
            name = "Poly Test",
            modules = listOf(poly, vco, vcf, env, vca, out),
            cables = listOf(
                PatchCable("c1", "poly1", "polyCv", "vco1", "pitch"),
                PatchCable("c2", "poly1", "polyGate", "env1", "gate"),
                PatchCable("c3", "vco1", "saw", "vcf1", "in"),
                PatchCable("c4", "vcf1", "lp", "vca1", "in1"),
                PatchCable("c5", "env1", "env", "vca1", "cv1"),
                PatchCable("c6", "vca1", "out1", "out1", "inL"),
                PatchCable("c7", "vca1", "out1", "out1", "inR")
            )
        )

        val pool = HashMap<String, DspModule>()
        val graph = CompiledRackGraph.compile(patch, pool)
        val ctx = DspContext()
        // Trigger 4 simultaneous voices: C4, E4, G4, B4
        ctx.midiState.noteOn(0, 60, 0.9f)
        ctx.midiState.noteOn(0, 64, 0.9f)
        ctx.midiState.noteOn(0, 67, 0.9f)
        ctx.midiState.noteOn(0, 71, 0.9f)

        val outL = FloatArray(DspMath.BLOCK_SIZE)
        val outR = FloatArray(DspMath.BLOCK_SIZE)
        repeat(10) {
            graph.renderBlock(ctx, null, outL, outR)
        }

        val vcoDsp = pool["vco1"]!!
        val vcfDsp = pool["vcf1"]!!
        val vcaDsp = pool["vca1"]!!

        assertEquals(8, pool["poly1"]!!.outputPolyChannels[0])
        assertEquals(8, vcoDsp.outputPolyChannels[0])
        assertEquals(8, vcfDsp.outputPolyChannels[0])
        assertEquals(8, vcaDsp.outputPolyChannels[0])

        // Verify different active poly channels carry distinct pitched waveforms
        val ch0DiffCh1 = (0 until DspMath.BLOCK_SIZE).any { i ->
            abs(vcoDsp.outputPolyBuffers[0][0][i] - vcoDsp.outputPolyBuffers[0][1][i]) > 0.05f
        }
        assertTrue("Expected distinct poly voice audio across VCO channels", ch0DiffCh1)
        assertTrue("Master OUT should fold poly voices to non-zero audio", outL.any { abs(it) > 0.05f })
        assertTrue(outL.all { it.isFinite() } && outR.all { it.isFinite() })
    }

    @Test
    fun newHardwareModulesProduceValidDspBehavior() {
        val ctx = DspContext()

        // 1. PLUCK in String & Modal modes
        val pluck = DspModuleFactory.create("plk", ModuleType.PLUCK) as PluckDsp
        for (engine in listOf(0f, 1f)) {
            pluck.setParam("engine", engine)
            pluck.clearInputs()
            pluck.inputConnected[0] = true
            pluck.inputConnected[1] = true
            pluck.inputBuffers[0].fill(0f) // C4
            pluck.inputBuffers[1].fill(5f) // strum edge
            pluck.process(ctx)
            pluck.inputBuffers[1].fill(0f)
            repeat(8) { pluck.process(ctx) }
            assertTrue("PLUCK engine=$engine should ring out", pluck.outputBuffers[0].any { abs(it) > 0.01f })
        }

        // 2. WT:VCO bank morph + custom WAV load
        val wt = DspModuleFactory.create("wt", ModuleType.WT_VCO) as WtVcoDsp
        val customWave = WavCodec.StereoWave(
            left = FloatArray(512) { i -> kotlin.math.sin(2.0 * kotlin.math.PI * i / 512.0).toFloat() },
            right = FloatArray(512),
            sampleRate = 48_000
        )
        wt.loadCustomWavetable(customWave)
        wt.setParam("bank", 8f)
        wt.setParam("pos", 0.5f)
        wt.clearInputs()
        wt.process(ctx)
        assertTrue("WT:VCO custom wavetable should produce non-zero finite audio", wt.outputBuffers[0].any { abs(it) > 0.05f })
        assertNotNull(wt.buildTelemetry().wavetablePreview)

        // 3. MATHS rise/fall/sum/or/and logic
        val maths = DspModuleFactory.create("m1", ModuleType.MATHS) as MathsDsp
        maths.setParam("rise1", 0.005f)
        maths.setParam("fall1", 0.05f)
        maths.onUiCommand("trig1", "")
        repeat(8) { maths.process(ctx) }
        assertTrue("MATHS CH1 should generate rising envelope", maths.outputBuffers[0].any { it > 0.5f })
        assertTrue("MATHS OR/MAX output should track active peaks", maths.outputBuffers[4].any { it > 0.5f })

        // 4. EQ:COMP sidechain gain reduction
        val eq = DspModuleFactory.create("eq", ModuleType.EQ_COMP) as EqCompDsp
        eq.setParam("threshDb", -24f)
        eq.setParam("ratio", 6f)
        eq.setParam("attack", 0.001f)
        eq.clearInputs()
        eq.inputConnected[0] = true
        eq.inputConnected[2] = true // SC IN
        eq.inputBuffers[0].fill(2.5f)
        eq.inputBuffers[2].fill(4.8f) // hot key signal
        repeat(6) { eq.process(ctx) }
        assertTrue("Expected positive gainReductionDb under hot sidechain key", eq.buildTelemetry().gainReductionDb > 1.0f)
    }

    @Test
    fun builtInSubRacksInstantiateWithRemappedIdsAndValidCables() {
        assertEquals(4, SubRackLibrary.BUILT_IN.size)
        var patch = RackPatch(
            id = "host",
            name = "Host",
            rowCount = 2,
            modules = listOf(ModuleInstance("out1", ModuleType.OUT, 0, 0)),
            cables = emptyList()
        )
        for ((row, tmpl) in SubRackLibrary.BUILT_IN.withIndex()) {
            val res = SubRackLibrary.instantiateSubRack(tmpl, patch, row % 2, row)
            patch = res.patch
            assertEquals(tmpl.modules.size, res.addedModuleIds.size)
            val idSet = patch.modules.map { it.id }.toSet()
            assertEquals(patch.modules.size, idSet.size) // all IDs unique
            for (c in patch.cables) {
                assertTrue(c.fromModuleId in idSet && c.toModuleId in idSet)
                val fPort = patch.modules.first { it.id == c.fromModuleId }.type.portById(c.fromPortId)
                val tPort = patch.modules.first { it.id == c.toModuleId }.type.portById(c.toPortId)
                assertNotNull(fPort)
                assertNotNull(tPort)
                assertEquals(PortDirection.OUTPUT, fPort!!.direction)
                assertEquals(PortDirection.INPUT, tPort!!.direction)
            }
        }
        val firstFourIds = patch.modules.filter { it.id != "out1" }.take(4).map { it.id }.toSet()
        val extracted = SubRackLibrary.extractSubRack(patch, firstFourIds, "Test Sub", "Extracted")
        assertNotNull(extracted)
        assertEquals(4, extracted!!.modules.size)
        assertTrue(extracted.macros.isNotEmpty())
    }

    @Test
    fun morphSnapshotInterpolationSupportsLinearLogarithmicAndSteppedParams() {
        val linear = ParamSpec("mix", "MIX", 0f, 1f, 0.5f)
        val logCutoff = ParamSpec("cutoff", "CUTOFF", 20f, 18000f, 1000f, logarithmic = true)
        val stepped = ParamSpec("mode", "MODE", 0f, 1f, 0f, steppedLabels = listOf("A", "B"))

        assertEquals(0.5f, RackViewModel.interpolateParamValue(linear, 0.2f, 0.8f, 0.5f), 0.001f)
        // Geometric mean of 100 and 10000 at t=0.5 is 1000
        assertEquals(1000f, RackViewModel.interpolateParamValue(logCutoff, 100f, 10000f, 0.5f), 0.5f)
        assertEquals(0f, RackViewModel.interpolateParamValue(stepped, 0f, 1f, 0.49f), 0.001f)
        assertEquals(1f, RackViewModel.interpolateParamValue(stepped, 0f, 1f, 0.50f), 0.001f)
    }

    @Test
    fun cowSyncPacketRoundTripsAndRejectsInvalidInput() {
        val pkt = CowSyncPacket(
            peerId = "cr_ab12",
            appName = "CowRack",
            bpm = 128.5f,
            beatPhase = 0.625f,
            quantum = 4,
            isPlaying = true,
            rootNote = 9,
            scaleIndex = 2,
            timestampMs = 1765860000000L
        )
        val encoded = pkt.encode()
        val decoded = CowSyncPacket.decode(encoded)
        assertNotNull(decoded)
        assertEquals("cr_ab12", decoded!!.peerId)
        assertEquals(128.5f, decoded.bpm, 0.02f)
        assertEquals(0.625f, decoded.beatPhase, 0.001f)
        assertEquals(4, decoded.quantum)
        assertEquals(true, decoded.isPlaying)
        assertEquals(9, decoded.rootNote)
        assertEquals(2, decoded.scaleIndex)

        assertNull(CowSyncPacket.decode("INVALID|PACKET"))
        assertNull(CowSyncPacket.decode("COWSYNC1|a|b|not_a_float|0|4|1|0|0|0"))
    }

    @Test
    fun testDefaultAcidPatchRuns5SecondsWithoutNanOrCrash() {
        val patch = FactoryPatches.defaultPatch()
        val pool = HashMap<String, DspModule>()
        val graph = CompiledRackGraph.compile(patch, pool)
        val ctx = DspContext()
        val outL = FloatArray(DspMath.BLOCK_SIZE)
        val outR = FloatArray(DspMath.BLOCK_SIZE)
        val pcmOut = ShortArray(DspMath.BLOCK_SIZE * 2)
        var nonZeroSamples = 0

        // 5.0 seconds at 48 kHz with 128-frame blocks = 1875 blocks
        repeat(1875) {
            graph.renderBlock(ctx, pcmOut, outL, outR)
            for (i in 0 until DspMath.BLOCK_SIZE) {
                assertTrue("Left sample $i must be finite", outL[i].isFinite())
                assertTrue("Right sample $i must be finite", outR[i].isFinite())
                if (abs(outL[i]) > 0.001f || abs(outR[i]) > 0.001f) {
                    nonZeroSamples++
                }
            }
        }
        assertTrue("Default patch should produce active audio over 5 seconds", nonZeroSamples > 1000)
    }

    @Test
    fun testNanSafeMathHelpers() {
        assertEquals(60, DspMath.cvToMidi(Float.NaN))
        assertEquals(60, DspMath.cvToMidi(Float.POSITIVE_INFINITY))
        assertEquals(DspMath.C4_FREQ, DspMath.cvToFreq(Float.NaN), 0.001f)
        assertEquals(0, DspMath.safeRoundToInt(Float.NaN))
        assertEquals(-1, DspMath.safeRoundToInt(Float.NEGATIVE_INFINITY, -1))
        assertEquals(0f, DspMath.safeClamp(Float.NaN, -1f, 1f), 0.001f)
        assertEquals(0.5f, DspMath.safeClamp(Float.POSITIVE_INFINITY, 0f, 1f, 0.5f), 0.001f)
    }
}
