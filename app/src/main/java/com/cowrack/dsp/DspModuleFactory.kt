package com.cowrack.dsp

import com.cowrack.model.ModuleType

object DspModuleFactory {
    fun create(instanceId: String, type: ModuleType): DspModule = when (type) {
        // I/O
        ModuleType.OUT -> OutDsp(instanceId)
        ModuleType.MIDI -> MidiDsp(instanceId)
        ModuleType.MIDI_POLY -> MidiPolyDsp(instanceId)
        ModuleType.KEYBD_1, ModuleType.KEYBD_2 -> KeybdDsp(instanceId, type)
        ModuleType.TOUCH -> TouchDsp(instanceId)
        ModuleType.BTNS -> BtnsDsp(instanceId)
        ModuleType.KNOBS -> KnobsDsp(instanceId)
        ModuleType.NOTES -> NotesDsp(instanceId)
        ModuleType.INKEYS -> InkeysDsp(instanceId)

        // Sources
        ModuleType.VCO -> VcoDsp(instanceId)
        ModuleType.SIN -> SinDsp(instanceId)
        ModuleType.NOISE -> NoiseDsp(instanceId)
        ModuleType.PAD -> PadDsp(instanceId)
        ModuleType.DTMF -> DtmfDsp(instanceId)
        ModuleType.MIC -> MicDsp(instanceId)
        ModuleType.SAMPLER -> SamplerDsp(instanceId)
        ModuleType.SPEECH -> SpeechDsp(instanceId)
        ModuleType.TAPE -> TapeDsp(instanceId)
        ModuleType.RADIO -> RadioDsp(instanceId)
        ModuleType.DRUM_VOICE -> DrumVoiceDsp(instanceId)
        ModuleType.PLUCK -> PluckDsp(instanceId)
        ModuleType.WT_VCO -> WtVcoDsp(instanceId)

        // Synths
        ModuleType.SUPERSAW -> SupersawDsp(instanceId)
        ModuleType.UNISON -> UnisonDsp(instanceId)
        ModuleType.FM_OP -> FmOpDsp(instanceId)

        // Clocks & Logic
        ModuleType.CLOCK -> ClockDsp(instanceId)
        ModuleType.BINARY -> BinaryDsp(instanceId)
        ModuleType.CHANCE -> ChanceDsp(instanceId)
        ModuleType.LOGIC -> LogicDsp(instanceId)
        ModuleType.EUCLID -> EuclidDsp(instanceId)

        // Sequencers
        ModuleType.SEQ_STEP -> SeqStepDsp(instanceId)
        ModuleType.SEQ_DRUM -> SeqDrumDsp(instanceId)
        ModuleType.SEQ_CHORD -> SeqChordDsp(instanceId)
        ModuleType.SEQ_GRID -> SeqGridDsp(instanceId)
        ModuleType.SEQ_ROLL -> SeqRollDsp(instanceId)
        ModuleType.SEQ_RAND -> SeqRandDsp(instanceId)
        ModuleType.SEQ_FISH -> SeqFishDsp(instanceId)
        ModuleType.SEQ_LOTTO -> SeqLottoDsp(instanceId)
        ModuleType.SEQ_TECH -> SeqTechDsp(instanceId)
        ModuleType.SEQ_TWEAK -> SeqTweakDsp(instanceId)

        // Utilities
        ModuleType.VCF -> VcfDsp(instanceId)
        ModuleType.VCA -> VcaDsp(instanceId)
        ModuleType.ENV -> EnvDsp(instanceId)
        ModuleType.LFO -> LfoDsp(instanceId)
        ModuleType.ATT -> AttDsp(instanceId)
        ModuleType.FLW -> FlwDsp(instanceId)
        ModuleType.HOLD -> HoldDsp(instanceId)
        ModuleType.MUX -> MuxDsp(instanceId)
        ModuleType.LIM -> LimDsp(instanceId)
        ModuleType.QUANT -> QuantDsp(instanceId)
        ModuleType.SOL -> SolDsp(instanceId)
        ModuleType.SLW -> SlwDsp(instanceId)
        ModuleType.SPL -> SplDsp(instanceId)
        ModuleType.TRANS -> TransDsp(instanceId)
        ModuleType.MATHS -> MathsDsp(instanceId)

        // Effects
        ModuleType.FX_BIT -> FxBitDsp(instanceId)
        ModuleType.FX_DIST -> FxDistDsp(instanceId)
        ModuleType.FX_DLY1 -> FxDly1Dsp(instanceId)
        ModuleType.FX_GRAIN -> FxGrainDsp(instanceId)
        ModuleType.FX_PHASE -> FxPhaseDsp(instanceId)
        ModuleType.FX_RVB1 -> FxRvb1Dsp(instanceId)
        ModuleType.FX_RVB2 -> FxRvb2Dsp(instanceId)
        ModuleType.FX_VINYL -> FxVinylDsp(instanceId)
        ModuleType.EQ_COMP -> EqCompDsp(instanceId)

        // Mixers & Notes
        ModuleType.ADD -> AddDsp(instanceId)
        ModuleType.FADE -> FadeDsp(instanceId)
        ModuleType.LABEL -> LabelDsp(instanceId)
        ModuleType.MIX_4 -> Mix4Dsp(instanceId)
        ModuleType.MIX_HEX -> MixHexDsp(instanceId)

        // Meters
        ModuleType.SCOPE -> ScopeDsp(instanceId)
        ModuleType.SPECTRUM -> SpectrumDsp(instanceId)
    }
}
