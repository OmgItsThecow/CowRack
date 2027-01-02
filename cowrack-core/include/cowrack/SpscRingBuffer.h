#pragma once

#include <atomic>
#include <cstddef>
#include <cstdint>
#include <cstring>
#include <algorithm>

namespace cowrack {

/**
 * Lock-free Single-Producer Single-Consumer (SPSC) stereo interleaved float ring buffer.
 * Power-of-two capacity allows branchless wraparound between DSP producer and Oboe audio callback.
 */
template <size_t CapacityFrames = 16384>
class SpscStereoRingBuffer {
    static_assert((CapacityFrames & (CapacityFrames - 1)) == 0, "CapacityFrames must be power of 2");

public:
    void reset() {
        writePos_.store(0, std::memory_order_relaxed);
        readPos_.store(0, std::memory_order_relaxed);
        underrunEvents_.store(0, std::memory_order_relaxed);
        underrunFrames_.store(0, std::memory_order_relaxed);
        primed_.store(false, std::memory_order_relaxed);
    }

    // Number of callbacks that had to be zero-filled because the producer
    // fell behind (after the first successful pop, so startup is not counted).
    // These are audible dropouts that AAudio xRun counts do not capture,
    // because the callback itself still returns on time with silence.
    uint64_t underrunEvents() const {
        return underrunEvents_.load(std::memory_order_relaxed);
    }

    uint64_t underrunFrames() const {
        return underrunFrames_.load(std::memory_order_relaxed);
    }

    size_t availableWrite() const {
        const size_t w = writePos_.load(std::memory_order_relaxed);
        const size_t r = readPos_.load(std::memory_order_acquire);
        return CapacityFrames - (w - r);
    }

    size_t availableRead() const {
        const size_t w = writePos_.load(std::memory_order_acquire);
        const size_t r = readPos_.load(std::memory_order_relaxed);
        return w - r;
    }

    size_t pushStereo(const float* left, const float* right, size_t frames) {
        const size_t avail = availableWrite();
        const size_t toWrite = std::min(frames, avail);
        const size_t w = writePos_.load(std::memory_order_relaxed);
        constexpr size_t mask = CapacityFrames - 1;

        for (size_t i = 0; i < toWrite; ++i) {
            const size_t idx = ((w + i) & mask) * 2;
            buffer_[idx] = left[i];
            buffer_[idx + 1] = right[i];
        }
        writePos_.store(w + toWrite, std::memory_order_release);
        return toWrite;
    }

    size_t popInterleaved(float* outStereo, size_t frames) {
        const size_t avail = availableRead();
        const size_t toRead = std::min(frames, avail);
        const size_t r = readPos_.load(std::memory_order_relaxed);
        constexpr size_t mask = CapacityFrames - 1;

        for (size_t i = 0; i < toRead; ++i) {
            const size_t idx = ((r + i) & mask) * 2;
            outStereo[i * 2] = buffer_[idx];
            outStereo[i * 2 + 1] = buffer_[idx + 1];
        }
        if (toRead > 0) {
            primed_.store(true, std::memory_order_relaxed);
        }
        if (toRead < frames) {
            std::memset(outStereo + toRead * 2, 0, (frames - toRead) * 2 * sizeof(float));
            if (primed_.load(std::memory_order_relaxed)) {
                underrunEvents_.fetch_add(1, std::memory_order_relaxed);
                underrunFrames_.fetch_add(frames - toRead, std::memory_order_relaxed);
            }
        }
        readPos_.store(r + toRead, std::memory_order_release);
        return toRead;
    }

private:
    alignas(64) std::atomic<size_t> writePos_{0};
    alignas(64) std::atomic<size_t> readPos_{0};
    std::atomic<uint64_t> underrunEvents_{0};
    std::atomic<uint64_t> underrunFrames_{0};
    std::atomic<bool> primed_{false};
    alignas(64) float buffer_[CapacityFrames * 2]{};
};

} // namespace cowrack
