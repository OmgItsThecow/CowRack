package com.cowrack

import com.cowrack.dsp.CompiledRackGraph
import com.cowrack.dsp.DspContext
import com.cowrack.dsp.DspMath
import com.cowrack.dsp.DspModule
import com.cowrack.dsp.DspModuleFactory
import com.cowrack.dsp.ScaleQuantizer
import com.cowrack.model.ModuleInstance
import com.cowrack.model.ModuleType
import com.cowrack.model.PatchCable
import com.cowrack.model.RackPatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class DspGraphAndModulesTest {

    @Test
    fun all72ModulesInstantiateAndProcessFiniteAudio() {
        assertEquals(72, ModuleType.entries.size)
        val ctx = DspContext()
        for (type in ModuleType.entries) {
            val mod = DspModuleFactory.create("test_${type.name}", type)
            mod.syncParams(type.defaultParams())
            // Feed gentle test signals to all input ports
            for (inIdx in mod.inputBuffers.indices) {
                mod.inputConnected[inIdx] = true
                for (i in 0 until DspMath.BLOCK_SIZE) {
                    mod.inputBuffers[inIdx][i] = if (i < 64) 3.0f else -0.5f
                }
            }
            repeat(6) {
                mod.process(ctx)
            }
            for (outBuf in mod.outputBuffers) {
                for (s in outBuf) {
                    assertTrue("Non-finite output on ${type.code}: $s", s.isFinite())
                }
            }
        }
    }

    @Test
    fun vcoPitchTrackingFollows1VPerOctave() {
        val vco = DspModuleFactory.create("vco1", ModuleType.VCO)
        val ctx = DspContext()
        // Measure frequency at 0.0 V (C4 = 261.6256 Hz) and +1.0 V (C5 = 523.251 Hz)
        val freq0 = measureZeroCrossingFreq(vco, ctx, cvVolts = 0.0f)
        val freq1 = measureZeroCrossingFreq(vco, ctx, cvVolts = 1.0f)

        assertEquals(261.63f, freq0, 6.0f)
        assertEquals(523.25f, freq1, 10.0f)
        assertEquals(2.0f, freq1 / freq0, 0.06f)
    }

    private fun measureZeroCrossingFreq(vco: DspModule, ctx: DspContext, cvVolts: Float): Float {
        var prev = 0f
        var crossings = 0
        val totalBlocks = 100
        val totalSamples = totalBlocks * DspMath.BLOCK_SIZE
        repeat(totalBlocks) {
            vco.clearInputs()
            vco.inputConnected[0] = true
            vco.inputBuffers[0].fill(cvVolts)
            vco.process(ctx)
            val sinOut = vco.outputBuffers[0]
            for (s in sinOut) {
                if (prev <= 0f && s > 0f) crossings++
                prev = s
            }
        }
        return crossings * (DspMath.SAMPLE_RATE / totalSamples)
    }

    @Test
    fun vcfLowpassAttenuatesHighFrequencies() {
        val vcf = DspModuleFactory.create("vcf1", ModuleType.VCF)
        vcf.setParam("cutoff", 250f)
        vcf.setParam("res", 0.1f)
        val ctx = DspContext()

        // Feed 4000 Hz sine at +-5V -> LP should attenuate significantly compared to 100 Hz
        val highAmp = measureVcfAmp(vcf, ctx, 4000f)
        val lowAmp = measureVcfAmp(vcf, ctx, 100f)
        assertTrue("Expected LP at 250Hz to attenuate 4kHz ($highAmp) vs 100Hz ($lowAmp)", highAmp < lowAmp * 0.2f)
    }

    private fun measureVcfAmp(vcf: DspModule, ctx: DspContext, freqHz: Float): Float {
        var phase = 0f
        var maxOut = 0f
        repeat(16) { blk ->
            vcf.clearInputs()
            vcf.inputConnected[0] = true
            for (i in 0 until DspMath.BLOCK_SIZE) {
                vcf.inputBuffers[0][i] = kotlin.math.sin(phase * DspMath.TWO_PI) * 5f
                phase += freqHz / DspMath.SAMPLE_RATE
                if (phase >= 1f) phase -= 1f
            }
            vcf.process(ctx)
            if (blk > 8) {
                for (s in vcf.outputBuffers[0]) {
                    val a = abs(s)
                    if (a > maxOut) maxOut = a
                }
            }
        }
        return maxOut
    }

    @Test
    fun quantizerAndSolfeggioSnapAccurately() {
        // Quantize 0.08V (~C#4) to C Major -> snaps to C4 (0.0V) or D4 (2/12V)
        val majorMask = ScaleQuantizer.maskForScale(1)
        val q = ScaleQuantizer.quantizeCv(0.03f, rootSemitone = 0, noteMask = majorMask, octaveShift = 0)
        assertEquals(0f, q, 0.001f)

        // Solfeggio: 520 Hz -> snaps cleanly to 528 Hz
        val cv520 = DspMath.freqToCv(520f)
        val solCv = ScaleQuantizer.quantizeSolfeggioCv(cv520, 0b111111111, 0)
        assertEquals(528f, DspMath.cvToFreq(solCv), 1.5f)
    }

    @Test
    fun graphTopologicalSortHandlesSummingInputsAndFeedbackCycles() {
        // Two SIN modules summed into ADD -> VCO FM -> VCF -> VCO pitch feedback cycle -> OUT
        val sin1 = ModuleInstance("s1", ModuleType.SIN, 0, 0, mapOf("freq" to 220f, "fine" to 0f, "level" to 0.5f))
        val sin2 = ModuleInstance("s2", ModuleType.SIN, 0, 1, mapOf("freq" to 330f, "fine" to 0f, "level" to 0.5f))
        val vco = ModuleInstance("vco", ModuleType.VCO, 0, 2)
        val vcf = ModuleInstance("vcf", ModuleType.VCF, 0, 3)
        val out = ModuleInstance("out", ModuleType.OUT, 0, 4)

        val patch = RackPatch(
            id = "test",
            name = "Sum & Feedback",
            modules = listOf(out, vcf, vco, sin1, sin2), // intentionally out of order
            cables = listOf(
                PatchCable("c1", "s1", "out", "vco", "fm"),
                PatchCable("c2", "s2", "out", "vco", "fm"), // stacked input!
                PatchCable("c3", "vco", "saw", "vcf", "in"),
                PatchCable("c4", "vcf", "lp", "vco", "fm"),  // feedback cycle!
                PatchCable("c5", "vcf", "lp", "out", "inL")
            )
        )

        val pool = HashMap<String, DspModule>()
        val graph = CompiledRackGraph.compile(patch, pool)
        assertEquals(ModuleType.OUT, graph.orderedModules.last().type)

        val ctx = DspContext()
        val pcm = ShortArray(DspMath.BLOCK_SIZE * 2)
        val outL = FloatArray(DspMath.BLOCK_SIZE)
        val outR = FloatArray(DspMath.BLOCK_SIZE)
        repeat(20) {
            graph.renderBlock(ctx, pcm, outL, outR)
        }
        assertTrue("Master output should have non-zero finite audio", outL.any { abs(it) > 0.01f } && outL.all { it.isFinite() })
    }

    @Test
    fun seqTechAccentOutputsZeroWhenUnaccented() {
        val seq = DspModuleFactory.create("seq1", ModuleType.SEQ_TECH)
        seq.syncCustomData(
            mapOf(
                "gates" to "1100000000000000",
                "accents" to "0100000000000000"
            )
        )
        val ctx = DspContext().apply { globalPlay = true }

        // Step 0: gated, unaccented -> 0V
        seq.clearInputs()
        seq.inputConnected[0] = true
        seq.inputBuffers[0][0] = 5f
        seq.process(ctx)
        assertEquals(0f, seq.outputBuffers[2][0], 0.001f)

        // Step 1: gated, accented -> 5V
        seq.clearInputs()
        seq.inputConnected[0] = true
        seq.inputBuffers[0][0] = 5f
        seq.process(ctx)
        assertEquals(5f, seq.outputBuffers[2][0], 0.001f)
    }

    @Test
    fun vcoSawAndSinAreInPhase() {
        val vco = DspModuleFactory.create("vco_phase", ModuleType.VCO)
        vco.setParam("coarse", -5f)
        val ctx = DspContext()
        var dot = 0.0
        var sinSq = 0.0
        var sawSq = 0.0
        repeat(64) {
            vco.clearInputs()
            vco.inputConnected[0] = true
            vco.inputBuffers[0].fill(-2.0f)
            vco.process(ctx)
            val sinBuf = vco.outputBuffers[0]
            val sawBuf = vco.outputBuffers[2]
            for (i in 0 until DspMath.BLOCK_SIZE) {
                dot += sinBuf[i] * sawBuf[i]
                sinSq += sinBuf[i] * sinBuf[i]
                sawSq += sawBuf[i] * sawBuf[i]
            }
        }
        val corr = dot / kotlin.math.sqrt(sinSq * sawSq)
        assertTrue("Expected VCO saw and sin fundamentals to be in-phase (corr=$corr)", corr > 0.7)
    }

    @Test
    fun seqTechResetsVelocityModeWhenAbsent() {
        val seq = DspModuleFactory.create("seq_vel_reset", ModuleType.SEQ_TECH)
        val ctx = DspContext().apply { globalPlay = true }

        // First load a patch with velocity data
        seq.syncCustomData(
            mapOf(
                "gates" to "1100000000000000",
                "accents" to "0100000000000000",
                "vel" to "0.4,0.9,1,1,1,1,1,1,1,1,1,1,1,1,1,1"
            )
        )
        seq.clearInputs()
        seq.inputConnected[0] = true
        seq.inputBuffers[0][0] = 5f
        seq.process(ctx)
        assertEquals(2.0f, seq.outputBuffers[2][0], 0.01f)

        // Now switch to a patch without velocity data -> should revert to binary accents
        seq.syncCustomData(
            mapOf(
                "gates" to "1100000000000000",
                "accents" to "0100000000000000"
            )
        )
        seq.clearInputs()
        seq.inputConnected[0] = true
        seq.inputBuffers[0][0] = 5f
        seq.process(ctx)
        assertEquals(5.0f, seq.outputBuffers[2][0], 0.01f)
    }
}
