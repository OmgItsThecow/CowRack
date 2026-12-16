package com.cowrack.dsp

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/**
 * Stereo / Mono PCM WAV reader & writer with automatic linear resampling to 48 kHz.
 */
object WavCodec {
    data class StereoWave(val left: FloatArray, val right: FloatArray, val sampleRate: Int)

    fun readWavTo48k(input: InputStream): StereoWave? = runCatching {
        val bytes = input.readBytes()
        if (bytes.size < 44) return null
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        if (bytes[0] != 'R'.code.toByte() || bytes[1] != 'I'.code.toByte() ||
            bytes[2] != 'F'.code.toByte() || bytes[3] != 'F'.code.toByte()
        ) return null

        var offset = 12
        var channels = 1
        var sampleRate = 48000
        var bitsPerSample = 16
        var audioFormat = 1
        var dataOffset = -1
        var dataSize = 0

        while (offset + 8 <= bytes.size) {
            val id = String(bytes, offset, 4, Charsets.US_ASCII)
            val chunkSize = bb.getInt(offset + 4)
            val bodyStart = offset + 8
            if (id == "fmt " && bodyStart + 16 <= bytes.size) {
                audioFormat = bb.getShort(bodyStart).toInt() and 0xFFFF
                channels = bb.getShort(bodyStart + 2).toInt() and 0xFFFF
                sampleRate = bb.getInt(bodyStart + 4)
                bitsPerSample = bb.getShort(bodyStart + 14).toInt() and 0xFFFF
            } else if (id == "data") {
                dataOffset = bodyStart
                dataSize = chunkSize.coerceAtMost(bytes.size - bodyStart)
                break
            }
            offset = bodyStart + chunkSize + (chunkSize and 1)
        }

        if (dataOffset < 0 || dataSize <= 0 || channels <= 0) return null
        val bytesPerSample = (bitsPerSample / 8).coerceAtLeast(1)
        val frameStride = bytesPerSample * channels
        val frameCount = dataSize / frameStride
        if (frameCount <= 0) return null

        val rawL = FloatArray(frameCount)
        val rawR = FloatArray(frameCount)
        for (i in 0 until frameCount) {
            val pos = dataOffset + i * frameStride
            rawL[i] = readSample(bb, pos, audioFormat, bitsPerSample)
            rawR[i] = if (channels >= 2) readSample(bb, pos + bytesPerSample, audioFormat, bitsPerSample) else rawL[i]
        }

        if (sampleRate == 48000) {
            return StereoWave(rawL, rawR, 48000)
        }

        val outCount = ((frameCount.toDouble() * 48000.0) / sampleRate.coerceIn(4000, 192000)).toInt().coerceAtLeast(1)
        val resL = FloatArray(outCount)
        val resR = FloatArray(outCount)
        val ratio = (frameCount - 1).toDouble() / outCount.coerceAtLeast(1)
        for (i in 0 until outCount) {
            val srcPos = i * ratio
            val idx0 = srcPos.toInt().coerceIn(0, frameCount - 1)
            val idx1 = (idx0 + 1).coerceAtMost(frameCount - 1)
            val frac = (srcPos - idx0).toFloat()
            resL[i] = DspMath.lerp(rawL[idx0], rawL[idx1], frac)
            resR[i] = DspMath.lerp(rawR[idx0], rawR[idx1], frac)
        }
        StereoWave(resL, resR, 48000)
    }.getOrNull()

    private fun readSample(bb: ByteBuffer, pos: Int, format: Int, bits: Int): Float = when {
        format == 3 && bits == 32 -> bb.getFloat(pos).coerceIn(-1f, 1f) * 5f
        bits == 16 -> (bb.getShort(pos) / 32768f) * 5f
        bits == 24 -> {
            val b0 = bb.get(pos).toInt() and 0xFF
            val b1 = bb.get(pos + 1).toInt() and 0xFF
            val b2 = bb.get(pos + 2).toInt()
            val v = (b2 shl 16) or (b1 shl 8) or b0
            (v / 8388608f) * 5f
        }
        bits == 8 -> (((bb.get(pos).toInt() and 0xFF) - 128) / 128f) * 5f
        else -> 0f
    }

    fun write48kStereoWav(left: FloatArray, right: FloatArray, frameCount: Int, out: OutputStream) {
        val frames = frameCount.coerceIn(0, minOf(left.size, right.size))
        val dataBytes = frames * 4
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray())
        header.putInt(36 + dataBytes)
        header.put("WAVE".toByteArray())
        header.put("fmt ".toByteArray())
        header.putInt(16)
        header.putShort(1) // PCM
        header.putShort(2) // Stereo
        header.putInt(48000)
        header.putInt(48000 * 4)
        header.putShort(4)
        header.putShort(16)
        header.put("data".toByteArray())
        header.putInt(dataBytes)
        out.write(header.array())

        val buf = ByteBuffer.allocate(4096).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until frames) {
            val l = ((left[i] / 5f).coerceIn(-1f, 1f) * 32767f).roundToInt().toShort()
            val r = ((right[i] / 5f).coerceIn(-1f, 1f) * 32767f).roundToInt().toShort()
            buf.putShort(l)
            buf.putShort(r)
            if (buf.remaining() < 4) {
                out.write(buf.array(), 0, buf.position())
                buf.clear()
            }
        }
        if (buf.position() > 0) {
            out.write(buf.array(), 0, buf.position())
        }
        out.flush()
    }
}
