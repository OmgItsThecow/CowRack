package com.cowrack

import com.cowrack.data.FactoryPatches
import com.cowrack.dsp.BiquadFilter
import com.cowrack.dsp.CompiledRackGraph
import com.cowrack.dsp.DspContext
import com.cowrack.dsp.DspMath
import com.cowrack.dsp.DspModule
import com.cowrack.dsp.ZdfSvf
import com.cowrack.model.RackPatch
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

class FactoryPatchAudioAuditTest {

    data class AudioMetrics(
        val patchId: String,
        val name: String,
        val rmsDb: Float,
        val peakDb: Float,
        val clipPct: Float,
        val dcOffset: Float,
        val stereoWidth: Float,
        val lowPct: Float,
        val midPct: Float,
        val highPct: Float,
        val envCv: Float
    )

    private fun renderMetrics(patch: RackPatch, seconds: Float = 6.0f): AudioMetrics {
        val pool = HashMap<String, DspModule>()
        val graph = CompiledRackGraph.compile(patch, pool)
        val ctx = DspContext().apply { globalPlay = true }

        val outL = FloatArray(DspMath.BLOCK_SIZE)
        val outR = FloatArray(DspMath.BLOCK_SIZE)
        val totalBlocks = ((seconds * DspMath.SAMPLE_RATE) / DspMath.BLOCK_SIZE).toInt()
        val warmupBlocks = ((0.5f * DspMath.SAMPLE_RATE) / DspMath.BLOCK_SIZE).toInt()

        var sumSqL = 0.0
        var sumSqR = 0.0
        var sumL = 0.0
        var sumR = 0.0
        var sumMidSq = 0.0
        var sumSideSq = 0.0
        var peak = 0f
        var clipped = 0
        var measuredSamples = 0

        // 3-band spectral split (200 Hz and 2500 Hz)
        val svfLow = ZdfSvf()
        val svfHigh = ZdfSvf()
        var lowSq = 0.0
        var midSq = 0.0
        var highSq = 0.0

        // 50ms RMS envelope windows for rhythmic dynamics
        val windowSamples = (0.05f * DspMath.SAMPLE_RATE).toInt()
        var winSq = 0.0
        var winCount = 0
        val winRmsList = ArrayList<Double>()

        for (blk in 0 until totalBlocks) {
            graph.renderBlock(ctx, null, outL, outR)
            for (i in 0 until DspMath.BLOCK_SIZE) {
                val l = outL[i]
                val r = outR[i]
                assertTrue("Non-finite L sample in ${patch.name} at block $blk", l.isFinite())
                assertTrue("Non-finite R sample in ${patch.name} at block $blk", r.isFinite())

                if (blk < warmupBlocks) continue
                measuredSamples++
                sumL += l
                sumR += r
                sumSqL += l * l
                sumSqR += r * r

                val mid = 0.5f * (l + r)
                val side = 0.5f * (l - r)
                sumMidSq += mid * mid
                sumSideSq += side * side

                val absMax = maxOf(abs(l), abs(r))
                if (absMax > peak) peak = absMax
                if (absMax >= 0.998f) clipped++

                svfLow.process(mid, 200f, 0.1f)
                svfHigh.process(mid, 2500f, 0.1f)
                val low = svfLow.lp
                val high = svfHigh.hp
                val midBand = mid - low - high
                lowSq += low * low
                midSq += midBand * midBand
                highSq += high * high

                winSq += mid * mid
                winCount++
                if (winCount >= windowSamples) {
                    winRmsList.add(sqrt(winSq / winCount))
                    winSq = 0.0
                    winCount = 0
                }
            }
        }

        val rms = sqrt(((sumSqL + sumSqR) * 0.5) / measuredSamples.coerceAtLeast(1)).toFloat()
        val rmsDb = (20.0 * log10(rms.coerceAtLeast(1e-6f).toDouble())).toFloat()
        val peakDb = (20.0 * log10(peak.coerceAtLeast(1e-6f).toDouble())).toFloat()
        val clipPct = (clipped.toFloat() / measuredSamples.coerceAtLeast(1)) * 100f
        val dcOffset = maxOf(abs(sumL / measuredSamples), abs(sumR / measuredSamples)).toFloat()
        val stereoWidth = (sqrt(sumSideSq / measuredSamples) / sqrt(sumMidSq / measuredSamples).coerceAtLeast(1e-6)).toFloat()

        val totalSpec = (lowSq + midSq + highSq).coerceAtLeast(1e-9)
        val lowPct = ((lowSq / totalSpec) * 100.0).toFloat()
        val midPct = ((midSq / totalSpec) * 100.0).toFloat()
        val highPct = ((highSq / totalSpec) * 100.0).toFloat()

        val meanWin = if (winRmsList.isNotEmpty()) winRmsList.average() else 0.0
        val stdWin = if (winRmsList.size > 1) {
            sqrt(winRmsList.sumOf { (it - meanWin) * (it - meanWin) } / winRmsList.size)
        } else 0.0
        val envCv = if (meanWin > 1e-6) (stdWin / meanWin).toFloat() else 0f

        return AudioMetrics(
            patchId = patch.id,
            name = patch.name,
            rmsDb = rmsDb,
            peakDb = peakDb,
            clipPct = clipPct,
            dcOffset = dcOffset,
            stereoWidth = stereoWidth,
            lowPct = lowPct,
            midPct = midPct,
            highPct = highPct,
            envCv = envCv
        )
    }

    @Test
    fun allFactoryPatchesRenderCleanBalancedAudioAndNoOrphanModules() {
        val report = StringBuilder()
        report.appendLine("=== COWRACK FACTORY PATCH AUDIO AUDIT (6.0s @ 48kHz) ===")
        report.appendLine(
            String.format(
                "%-34s | %6s | %6s | %5s | %5s | %5s | %4s/%4s/%4s | %5s",
                "PATCH", "RMSdB", "PKdB", "CLIP%", "DC", "WIDTH", "LOW%", "MID%", "HI%", "DYN"
            )
        )
        report.appendLine("-".repeat(108))

        val issues = mutableListOf<String>()

        for (patch in FactoryPatches.ALL) {
            // Check that no module is completely orphaned (zero cables attached)
            val connectedIds = HashSet<String>()
            for (c in patch.cables) {
                connectedIds.add(c.fromModuleId)
                connectedIds.add(c.toModuleId)
            }
            for (m in patch.modules) {
                if (m.id !in connectedIds) {
                    issues.add("Orphan module ${m.id} (${m.type.code}) in ${patch.name}")
                }
            }

            val m = renderMetrics(patch, seconds = 6.0f)
            report.appendLine(
                String.format(
                    "%-34s | %6.1f | %6.1f | %5.2f | %5.3f | %5.2f | %4.0f/%4.0f/%4.0f | %5.2f",
                    m.name.take(34),
                    m.rmsDb,
                    m.peakDb,
                    m.clipPct,
                    m.dcOffset,
                    m.stereoWidth,
                    m.lowPct,
                    m.midPct,
                    m.highPct,
                    m.envCv
                )
            )

            val minRmsDb = when (patch.id) {
                "factory_west_coast_idm" -> -50f
                "factory_ambient_shimmer" -> -40f
                else -> -24f
            }
            if (m.rmsDb < minRmsDb) {
                issues.add("Too quiet / silent: ${patch.name} (RMS=${m.rmsDb} dB, min=$minRmsDb dB)")
            }
            if (m.rmsDb > -4.0f) {
                issues.add("Over-compressed / too hot: ${patch.name} (RMS=${m.rmsDb} dB)")
            }
            if (m.clipPct > 1.0f) {
                issues.add("Excessive hard clipping: ${patch.name} (clip=${m.clipPct}%)")
            }
            if (m.dcOffset > 0.06f) {
                issues.add("High DC offset: ${patch.name} (dc=${m.dcOffset})")
            }

            // Also verify every snapshot produces clean finite non-silent audio
            for (snap in patch.snapshots) {
                val snappedModules = patch.modules.map { modInst ->
                    val overrides = snap.moduleParams[modInst.id]
                    if (overrides != null) modInst.copy(params = modInst.params + overrides) else modInst
                }
                val snapPatch = patch.copy(modules = snappedModules)
                val sm = renderMetrics(snapPatch, seconds = 2.0f)
                if (sm.rmsDb < -30f) {
                    issues.add("Silent snapshot '${snap.name}' in ${patch.name} (RMS=${sm.rmsDb} dB)")
                }
                if (sm.clipPct > 1.5f) {
                    issues.add("Clipping snapshot '${snap.name}' in ${patch.name} (clip=${sm.clipPct}%)")
                }
            }
        }

        println(report.toString())
        assertTrue("Factory patch audio audit found issues:\n" + issues.joinToString("\n"), issues.isEmpty())
    }
}
