package com.cowrack.model

enum class MidiTransportAction {
    PLAY_PAUSE,
    START,
    STOP,
    RECORD,
    REWIND,
    FORWARD,
    CYCLE,
    METRONOME
}

object MidiTransportDecoder {
    fun decodeRealtime(statusByte: Int): MidiTransportAction? = when (statusByte) {
        0xFA -> MidiTransportAction.START
        0xFB -> MidiTransportAction.PLAY_PAUSE
        0xFC -> MidiTransportAction.STOP
        else -> null
    }

    fun decodeMmcSysEx(bytes: List<Int>): MidiTransportAction? {
        if (bytes.size < 5) return null
        if (bytes[0] != 0xF0 || bytes[1] != 0x7F || bytes[3] != 0x06) return null
        return when (bytes[4]) {
            0x01, 0x09 -> MidiTransportAction.STOP
            0x02, 0x03 -> MidiTransportAction.PLAY_PAUSE
            0x04 -> MidiTransportAction.FORWARD
            0x05 -> MidiTransportAction.REWIND
            0x06, 0x07 -> MidiTransportAction.RECORD
            else -> null
        }
    }

    fun decodeTransportCc(cc: Int, normalizedValue: Float): MidiTransportAction? {
        if (normalizedValue < 0.5f) return null
        return when (cc) {
            115 -> MidiTransportAction.REWIND
            116 -> MidiTransportAction.FORWARD
            117 -> MidiTransportAction.STOP
            118 -> MidiTransportAction.PLAY_PAUSE
            119 -> MidiTransportAction.RECORD
            else -> null
        }
    }
}

data class MidiDeviceEntry(
    val id: String,
    val name: String,
    val isBluetooth: Boolean,
    val connected: Boolean,
    val detail: String,
    val supportsOutput: Boolean = false
)

data class MidiMessageLogEntry(
    val timestampMs: Long,
    val hex: String,
    val summary: String,
    val isOutgoing: Boolean = false
)

data class MidiControllerProfile(
    val id: String,
    val brand: String,
    val model: String,
    val bleKeywords: List<String>,
    val defaultCcs: List<Int>,
    val hardwareSummary: String,
    val pairingHint: String
)

object MidiControllerProfiles {
    val ALL: List<MidiControllerProfile> = listOf(
        MidiControllerProfile(
            id = "generic_ble",
            brand = "Universal",
            model = "Standard MIDI",
            bleKeywords = listOf("midi", "widi", "korg", "akai", "arturia", "novation", "roland", "yamaha", "cme"),
            defaultCcs = (1..16).toList(),
            hardwareSummary = "Notes + Pitch Bend + Mod Wheel (CC1) + CC 1..16 + MIDI Clock Sync",
            pairingHint = "Put your BLE MIDI keyboard or pad controller in pairing/advertising mode, then tap Scan BLE MIDI."
        ),
        MidiControllerProfile(
            id = "mvave_smc_pad",
            brand = "M-VAVE",
            model = "SMC-PAD",
            bleKeywords = listOf("smc", "m-vave", "mvave", "sinco", "cuvave"),
            defaultCcs = listOf(30, 31, 32, 33, 34, 35, 36, 37, 70, 71, 72, 73, 74, 75, 76, 77),
            hardwareSummary = "16 Velocity Pads + 8 Rotary Knobs (CC 30–37) + Transport",
            pairingHint = "Power on M-VAVE SMC-PAD (BT LED blinking) and connect directly — no Android Settings pairing needed."
        ),
        MidiControllerProfile(
            id = "mvave_smk_37_pro",
            brand = "M-VAVE",
            model = "SMK-37 Pro",
            bleKeywords = listOf("smk-37", "smk37", "m-vave", "mvave"),
            defaultCcs = listOf(74, 71, 73, 72, 91, 93, 10, 7, 1, 11, 75, 76, 77, 78, 79, 80),
            hardwareSummary = "37 Mini Keys + 16 Pads + 8 Encoders + 4 Faders + Mod/Pitch Strips",
            pairingHint = "Hold BT button on SMK-37 Pro and tap Scan BLE MIDI in CowRack."
        ),
        MidiControllerProfile(
            id = "mvave_smk_25_mini",
            brand = "M-VAVE",
            model = "SMK-25 Mini",
            bleKeywords = listOf("smk-25", "smk25", "m-vave", "mvave"),
            defaultCcs = listOf(70, 71, 72, 73, 74, 75, 76, 77, 1, 7, 10, 11, 91, 93, 94, 95),
            hardwareSummary = "25 Velocity Keys + 8 Pads + 8 Knobs + Pitch/Mod Touch Strips",
            pairingHint = "Enable BT on SMK-25 Mini and tap Scan BLE MIDI — auto-maps CC 70–77 & Transport."
        )
    )

    fun findById(id: String): MidiControllerProfile =
        ALL.firstOrNull { it.id == id } ?: ALL.first()
}
