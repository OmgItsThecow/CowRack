package com.cowrack.midi

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiInputPort
import android.media.midi.MidiManager
import android.media.midi.MidiOutputPort
import android.media.midi.MidiReceiver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import com.cowrack.model.MidiDeviceEntry
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Native Android Bidirectional Bluetooth LE (BLE) MIDI & USB MIDI manager for CowRack Modular Synth.
 *
 * Built on CowDrums' proven BLE-MIDI stack:
 * - Unfiltered BLE scan so controllers that omit the BLE-MIDI UUID from advertising packets
 *   (e.g. M-VAVE SMC-PAD, SMK-37 Pro, SMK-25 Mini, Sinco, Cuvave) appear immediately.
 * - Direct BluetoothGatt connection with CONNECTION_PRIORITY_HIGH (< 8 ms latency) and MTU 128,
 *   plus automatic fallback to Android system MidiManager.openBluetoothDevice().
 * - Full bidirectional MIDI OUT over both BLE GATT write-without-response and USB MidiInputPort,
 *   allowing CowRack sequencers (SEQ:TECH, EUCLID, SEQ:FISH, etc.) to drive external hardware synths!
 */
class CowRackMidiManager(
    private val context: Context,
    private val listener: MidiInputListener,
    private val onConnectedDevicesChanged: (List<MidiDeviceEntry>) -> Unit,
    private val onBleDevicesChanged: (List<MidiDeviceEntry>) -> Unit,
    private val onScanningChanged: (Boolean) -> Unit,
    private val onStatus: (String) -> Unit
) {
    companion object {
        val BLE_MIDI_SERVICE_UUID: UUID = UUID.fromString("03B80E5A-EDE8-4B33-A751-6CE34EC4C700")
        val BLE_MIDI_CHAR_UUID: UUID = UUID.fromString("7772E5DB-3868-4112-A1A9-F2669D106BF3")
        val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

        private val MIDI_NAME_KEYWORDS = listOf(
            "smc", "m-vave", "mvave", "sinco", "cuvave", "chocolate", "midi",
            "widi", "akai", "mpk", "mpd", "korg", "microkey", "nanokey", "nanopad",
            "roland", "yamaha", "md-bt", "ud-bt", "arturia", "novation", "launchpad",
            "alesis", "nux", "cme", "pad", "drum", "key", "beat", "synth", "keystep"
        )
    }

    private data class DiscoveredBle(
        val device: BluetoothDevice,
        val name: String,
        val rssi: Int,
        val isLikelyMidi: Boolean,
        val hasMidiUuid: Boolean,
        val isBonded: Boolean
    )

    private data class WritableGatt(
        val gatt: BluetoothGatt,
        val characteristic: BluetoothGattCharacteristic
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private val midiManager: MidiManager? = context.getSystemService(Context.MIDI_SERVICE) as? MidiManager
    private val bluetoothManager: BluetoothManager? = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager

    private val openMidiDevices = LinkedHashMap<String, MidiDevice>()
    private val openOutputPorts = LinkedHashMap<String, MutableList<MidiOutputPort>>() // Host receives FROM device
    private val openInputPorts = ConcurrentHashMap<String, MutableList<MidiInputPort>>() // Host sends TO device
    private val openGattConnections = LinkedHashMap<String, BluetoothGatt>()
    private val writableGatts = ConcurrentHashMap<String, WritableGatt>()
    private val connectedLabels = LinkedHashMap<String, MidiDeviceEntry>()

    private val discoveredBle = LinkedHashMap<String, DiscoveredBle>()
    private var showAllBleDevices: Boolean = false
    private var activeScanCallback: ScanCallback? = null
    private var scanStopRunnable: Runnable? = null

    private val deviceCallback = object : MidiManager.DeviceCallback() {
        override fun onDeviceAdded(device: MidiDeviceInfo) {
            if (device.outputPortCount > 0 || device.inputPortCount > 0) {
                openMidiDeviceInfo(device)
            }
        }

        override fun onDeviceRemoved(device: MidiDeviceInfo) {
            closeMidiDeviceById("midi_${device.id}")
            publishConnected()
        }
    }

    @Suppress("DEPRECATION")
    fun start() {
        val mm = midiManager ?: return
        runCatching {
            mm.registerDeviceCallback(deviceCallback, mainHandler)
            for (info in mm.devices) {
                if (info.type == android.media.midi.MidiDeviceInfo.TYPE_BLUETOOTH) continue
                if (info.outputPortCount > 0 || info.inputPortCount > 0) {
                    openMidiDeviceInfo(info)
                }
            }
        }
        publishConnected()
    }

    fun setShowAllBleDevices(showAll: Boolean) {
        showAllBleDevices = showAll
        publishBleDiscovered()
    }

    @Suppress("DEPRECATION")
    fun refreshConnectedDevices() {
        val mm = midiManager
        if (mm == null) {
            onStatus("Android MIDI service unavailable on this device")
            return
        }
        runCatching {
            for (info in mm.devices) {
                if ((info.outputPortCount > 0 || info.inputPortCount > 0) && !openMidiDevices.containsKey("midi_${info.id}")) {
                    openMidiDeviceInfo(info)
                }
            }
        }
        publishConnected()
    }

    @SuppressLint("MissingPermission")
    fun startBluetoothMidiScan() {
        val adapter = bluetoothManager?.adapter
        if (adapter == null || !adapter.isEnabled) {
            onStatus("Turn on Bluetooth first, then tap Scan BLE MIDI.")
            return
        }
        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            onStatus("Bluetooth LE scanner unavailable on this device.")
            return
        }

        stopBluetoothMidiScan()
        discoveredBle.clear()

        runCatching {
            for (bonded in adapter.bondedDevices.orEmpty()) {
                val addr = bonded.address ?: continue
                val name = bonded.name?.takeIf { it.isNotBlank() } ?: "Bluetooth Device ($addr)"
                val lower = name.lowercase()
                val likelyMidi = MIDI_NAME_KEYWORDS.any { lower.contains(it) }
                if (bonded.type != BluetoothDevice.DEVICE_TYPE_CLASSIC || likelyMidi) {
                    discoveredBle[addr] = DiscoveredBle(
                        device = bonded,
                        name = name,
                        rssi = -50,
                        isLikelyMidi = likelyMidi,
                        hasMidiUuid = false,
                        isBonded = true
                    )
                }
            }
        }
        publishBleDiscovered()

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val dev = result.device ?: return
                val addr = dev.address ?: return
                val advName = result.scanRecord?.deviceName?.takeIf { it.isNotBlank() }
                val devName = runCatching { dev.name }.getOrNull()?.takeIf { it.isNotBlank() }
                val name = advName ?: devName ?: return

                val serviceUuids = result.scanRecord?.serviceUuids.orEmpty()
                val hasMidiUuid = serviceUuids.any { it == ParcelUuid(BLE_MIDI_SERVICE_UUID) }
                val lower = name.lowercase()
                val likelyMidi = hasMidiUuid || MIDI_NAME_KEYWORDS.any { lower.contains(it) }

                val existing = discoveredBle[addr]
                discoveredBle[addr] = DiscoveredBle(
                    device = dev,
                    name = name,
                    rssi = result.rssi,
                    isLikelyMidi = likelyMidi || (existing?.isLikelyMidi == true),
                    hasMidiUuid = hasMidiUuid || (existing?.hasMidiUuid == true),
                    isBonded = existing?.isBonded ?: false
                )
                publishBleDiscovered()
            }

            override fun onScanFailed(errorCode: Int) {
                onScanningChanged(false)
                onStatus("BLE scan failed (code $errorCode). Ensure Bluetooth & Location permissions are granted.")
            }
        }

        activeScanCallback = cb
        val started = runCatching {
            scanner.startScan(null, settings, cb)
            true
        }.getOrElse { err ->
            onStatus("BLE scan error: ${err.message ?: "permission required"}")
            false
        }

        if (started) {
            onScanningChanged(true)
            val stopTask = Runnable { stopBluetoothMidiScan() }
            scanStopRunnable = stopTask
            mainHandler.postDelayed(stopTask, 15_000L)
        }
    }

    @SuppressLint("MissingPermission")
    fun stopBluetoothMidiScan() {
        scanStopRunnable?.let { mainHandler.removeCallbacks(it) }
        scanStopRunnable = null
        val cb = activeScanCallback ?: return
        activeScanCallback = null
        runCatching { bluetoothManager?.adapter?.bluetoothLeScanner?.stopScan(cb) }
        onScanningChanged(false)
    }

    @SuppressLint("MissingPermission")
    fun connectBluetoothDevice(address: String) {
        val entry = discoveredBle[address]
        val btDevice = entry?.device ?: run {
            onStatus("Bluetooth MIDI device not found — tap Scan BLE MIDI again.")
            return
        }
        val devName = entry.name
        val id = "bt_$address"

        if (openGattConnections.containsKey(id) || openMidiDevices.containsKey(id)) {
            disconnectDevice(id)
            onStatus("Disconnected $devName")
            return
        }

        stopBluetoothMidiScan()
        onStatus("Connecting BLE MIDI: $devName...")
        connectViaDirectGatt(id, devName, btDevice)
    }

    @SuppressLint("MissingPermission")
    private fun connectViaDirectGatt(id: String, devName: String, btDevice: BluetoothDevice) {
        val codec = BleMidiCodec(listener)

        val gattCallback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    runCatching { gatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH) }
                    runCatching { gatt.requestMtu(128) }
                    mainHandler.postDelayed({ runCatching { gatt.discoverServices() } }, 250L)
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    val wasConnected = connectedLabels.containsKey(id)
                    openGattConnections.remove(id)
                    writableGatts.remove(id)
                    connectedLabels.remove(id)
                    runCatching { gatt.close() }
                    mainHandler.post {
                        publishConnected()
                        publishBleDiscovered()
                        if (!wasConnected) {
                            openViaAndroidMidiManagerFallback(id, devName, btDevice)
                        } else {
                            onStatus("BLE MIDI disconnected: $devName")
                        }
                    }
                }
            }

            override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                val midiService = gatt.getService(BLE_MIDI_SERVICE_UUID)
                val midiChar = midiService?.getCharacteristic(BLE_MIDI_CHAR_UUID)
                if (midiChar == null) {
                    openGattConnections.remove(id)
                    writableGatts.remove(id)
                    runCatching { gatt.disconnect(); gatt.close() }
                    mainHandler.post {
                        openViaAndroidMidiManagerFallback(id, devName, btDevice)
                    }
                    return
                }

                val notifSet = gatt.setCharacteristicNotification(midiChar, true)
                val cccd = midiChar.getDescriptor(CCCD_UUID)
                if (cccd != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        gatt.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                    } else {
                        @Suppress("DEPRECATION")
                        cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                        @Suppress("DEPRECATION")
                        gatt.writeDescriptor(cccd)
                    }
                }

                val canWrite = (midiChar.properties and (
                    BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE or
                        BluetoothGattCharacteristic.PROPERTY_WRITE
                    )) != 0
                if (canWrite) {
                    writableGatts[id] = WritableGatt(gatt, midiChar)
                }

                if (notifSet) {
                    connectedLabels[id] = MidiDeviceEntry(
                        id = id,
                        name = devName,
                        isBluetooth = true,
                        connected = true,
                        detail = if (canWrite) "BLE MIDI I/O (Low-Latency)" else "BLE MIDI IN (Low-Latency)",
                        supportsOutput = canWrite
                    )
                    mainHandler.post {
                        publishConnected()
                        publishBleDiscovered()
                        onStatus("Connected BLE MIDI: $devName")
                    }
                }
            }

            override fun onCharacteristicChanged(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                value: ByteArray
            ) {
                if (characteristic.uuid == BLE_MIDI_CHAR_UUID) {
                    codec.parseBlePacket(value)
                }
            }

            @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
            override fun onCharacteristicChanged(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic
            ) {
                if (characteristic.uuid == BLE_MIDI_CHAR_UUID) {
                    val bytes = characteristic.value ?: return
                    codec.parseBlePacket(bytes)
                }
            }
        }

        val gatt = runCatching {
            btDevice.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        }.getOrNull()

        if (gatt != null) {
            openGattConnections[id] = gatt
        } else {
            openViaAndroidMidiManagerFallback(id, devName, btDevice)
        }
    }

    @SuppressLint("MissingPermission")
    private fun openViaAndroidMidiManagerFallback(id: String, devName: String, btDevice: BluetoothDevice) {
        val mm = midiManager
        if (mm == null) {
            onStatus("Could not connect BLE MIDI to $devName")
            return
        }
        mm.openBluetoothDevice(btDevice, { midiDevice ->
            if (midiDevice == null) {
                onStatus("No BLE-MIDI service found on $devName. Verify controller BT MIDI mode.")
                return@openBluetoothDevice
            }
            attachMidiDevice(id, devName, isBluetooth = true, midiDevice = midiDevice)
            onStatus("Connected BLE MIDI: $devName")
            publishConnected()
            publishBleDiscovered()
        }, mainHandler)
    }

    @SuppressLint("MissingPermission")
    fun disconnectDevice(id: String) {
        writableGatts.remove(id)
        openGattConnections.remove(id)?.let { gatt ->
            runCatching {
                gatt.disconnect()
                gatt.close()
            }
        }
        closeMidiDeviceById(id)
        connectedLabels.remove(id)
        publishConnected()
        publishBleDiscovered()
    }

    fun sendNoteOn(channel: Int, note: Int, velocity: Int) {
        val ch = channel.coerceIn(0, 15)
        val n = note.coerceIn(0, 127)
        val v = velocity.coerceIn(1, 127)
        val raw = byteArrayOf((0x90 or ch).toByte(), n.toByte(), v.toByte())
        val ble = BleMidiCodec.encodeBleNoteOn(ch, n, v)
        sendRawAndBle(raw, ble)
        listener.onRawHex("%02X %02X %02X".format(0x90 or ch, n, v), "OUT CH${ch + 1} NOTE ON #$n v=$v")
    }

    fun sendNoteOff(channel: Int, note: Int) {
        val ch = channel.coerceIn(0, 15)
        val n = note.coerceIn(0, 127)
        val raw = byteArrayOf((0x80 or ch).toByte(), n.toByte(), 0)
        val ble = BleMidiCodec.encodeBleNoteOff(ch, n)
        sendRawAndBle(raw, ble)
        listener.onRawHex("%02X %02X 00".format(0x80 or ch, n), "OUT CH${ch + 1} NOTE OFF #$n")
    }

    fun sendControlChange(channel: Int, cc: Int, value: Int) {
        val ch = channel.coerceIn(0, 15)
        val c = cc.coerceIn(0, 127)
        val v = value.coerceIn(0, 127)
        val raw = byteArrayOf((0xB0 or ch).toByte(), c.toByte(), v.toByte())
        val ble = BleMidiCodec.encodeBleControlChange(ch, c, v)
        sendRawAndBle(raw, ble)
    }

    fun sendClockPulse() {
        val raw = byteArrayOf(0xF8.toByte())
        val ble = BleMidiCodec.encodeBleRealtime(0xF8)
        sendRawAndBle(raw, ble)
    }

    @SuppressLint("MissingPermission")
    private fun sendRawAndBle(raw: ByteArray, ble: ByteArray) {
        if (openInputPorts.isNotEmpty()) {
            openInputPorts.values.forEach { ports ->
                ports.forEach { port ->
                    runCatching { port.send(raw, 0, raw.size) }
                }
            }
        }
        if (writableGatts.isNotEmpty()) {
            writableGatts.values.forEach { wg ->
                runCatching {
                    val writeType = if ((wg.characteristic.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) {
                        BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                    } else {
                        BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        wg.gatt.writeCharacteristic(wg.characteristic, ble, writeType)
                    } else {
                        @Suppress("DEPRECATION")
                        wg.characteristic.writeType = writeType
                        @Suppress("DEPRECATION")
                        wg.characteristic.value = ble
                        @Suppress("DEPRECATION")
                        wg.gatt.writeCharacteristic(wg.characteristic)
                    }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun close() {
        stopBluetoothMidiScan()
        runCatching { midiManager?.unregisterDeviceCallback(deviceCallback) }
        writableGatts.clear()
        for (id in openGattConnections.keys.toList()) {
            openGattConnections.remove(id)?.let { runCatching { it.disconnect(); it.close() } }
        }
        for (id in openMidiDevices.keys.toList()) {
            closeMidiDeviceById(id)
        }
        connectedLabels.clear()
    }

    private fun openMidiDeviceInfo(info: MidiDeviceInfo) {
        val mm = midiManager ?: return
        val id = "midi_${info.id}"
        if (openMidiDevices.containsKey(id)) return

        val props = info.properties
        val name = props.getString(MidiDeviceInfo.PROPERTY_NAME)
            ?: props.getString(MidiDeviceInfo.PROPERTY_PRODUCT)
            ?: "MIDI Device ${info.id}"
        val isBt = info.type == MidiDeviceInfo.TYPE_BLUETOOTH

        mm.openDevice(info, { midiDevice ->
            if (midiDevice != null) {
                attachMidiDevice(id, name, isBluetooth = isBt, midiDevice = midiDevice)
                publishConnected()
            }
        }, mainHandler)
    }

    private fun attachMidiDevice(id: String, name: String, isBluetooth: Boolean, midiDevice: MidiDevice) {
        val outPorts = mutableListOf<MidiOutputPort>()
        val inPorts = mutableListOf<MidiInputPort>()
        val outCount = midiDevice.info?.outputPortCount ?: 0
        val inCount = midiDevice.info?.inputPortCount ?: 0

        for (p in 0 until outCount) {
            val outPort = midiDevice.openOutputPort(p)
            if (outPort != null) {
                outPort.connect(UsbMidiReceiver(listener))
                outPorts.add(outPort)
            }
        }
        for (p in 0 until inCount) {
            val inPort = midiDevice.openInputPort(p)
            if (inPort != null) {
                inPorts.add(inPort)
            }
        }

        openMidiDevices[id] = midiDevice
        openOutputPorts[id] = outPorts
        if (inPorts.isNotEmpty()) {
            openInputPorts[id] = inPorts
        }

        val kindLabel = if (isBluetooth) "BLE MIDI" else "USB MIDI"
        val dirLabel = if (inPorts.isNotEmpty() && outPorts.isNotEmpty()) "I/O" else if (inPorts.isNotEmpty()) "OUT" else "IN"
        connectedLabels[id] = MidiDeviceEntry(
            id = id,
            name = name,
            isBluetooth = isBluetooth,
            connected = true,
            detail = "$kindLabel · $dirLabel",
            supportsOutput = inPorts.isNotEmpty()
        )
    }

    private fun closeMidiDeviceById(id: String) {
        openOutputPorts.remove(id)?.forEach { runCatching { it.close() } }
        openInputPorts.remove(id)?.forEach { runCatching { it.close() } }
        openMidiDevices.remove(id)?.let { runCatching { it.close() } }
        connectedLabels.remove(id)
    }

    private fun publishConnected() {
        onConnectedDevicesChanged(connectedLabels.values.toList())
    }

    private fun publishBleDiscovered() {
        val filtered = discoveredBle.values
            .filter { showAllBleDevices || it.isLikelyMidi || it.isBonded }
            .sortedWith(
                compareByDescending<DiscoveredBle> { connectedLabels.containsKey("bt_${it.device.address}") }
                    .thenByDescending { it.hasMidiUuid }
                    .thenByDescending { it.isLikelyMidi }
                    .thenByDescending { it.rssi }
            )
            .map { d ->
                val addr = d.device.address
                val tag = when {
                    d.hasMidiUuid -> "BLE MIDI · ${d.rssi} dBm"
                    d.isLikelyMidi -> "MIDI Controller · ${d.rssi} dBm"
                    d.isBonded -> "Paired Bluetooth · Tap to connect"
                    else -> "Bluetooth LE · ${d.rssi} dBm"
                }
                MidiDeviceEntry(
                    id = addr,
                    name = d.name,
                    isBluetooth = true,
                    connected = connectedLabels.containsKey("bt_$addr"),
                    detail = tag
                )
            }
        onBleDevicesChanged(filtered)
    }

    private class UsbMidiReceiver(listener: MidiInputListener) : MidiReceiver() {
        private val codec = BleMidiCodec(listener)
        override fun onSend(msg: ByteArray, offset: Int, count: Int, timestamp: Long) {
            codec.parseRawMidiBytes(msg, offset, count)
        }
    }
}
