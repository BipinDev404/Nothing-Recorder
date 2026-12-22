package com.example.recorder

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.util.Log
import android.view.Surface
import com.example.data.model.AudioSourceOption
import com.example.data.model.VideoCodecOption
import java.io.FileDescriptor
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.max

/**
 * Hardware-accelerated screen + dual-source audio encoder using
 * MediaCodec (H.264 / HEVC) + AudioPlaybackCapture + AudioRecord PCM mixer + AAC -> MediaMuxer.
 * Supports pause/resume with seamless timestamp offsetting and live mic/internal mute toggles.
 */
class AudioVideoEncoder(
    private val width: Int,
    private val height: Int,
    private val fps: Int,
    private val videoBitrateBps: Int,
    private val codecOption: VideoCodecOption,
    private val audioSource: AudioSourceOption,
    private val internalVolume: Float,
    private val micVolume: Float,
    private val outputFd: FileDescriptor,
    private val mediaProjection: MediaProjection?,
    private val onAudioBlockedWarning: () -> Unit
) {
    companion object {
        private const val TAG = "AudioVideoEncoder"
        private const val SAMPLE_RATE = 48000
        private const val CHANNEL_COUNT = 1
        private const val AUDIO_BITRATE = 192_000
        private const val TIMEOUT_US = 10_000L
        private const val SILENT_WINDOWS_FOR_WARNING = 120 // ~6 seconds of zero internal PCM
    }

    private var videoEncoder: MediaCodec? = null
    private var audioEncoder: MediaCodec? = null
    private var muxer: MediaMuxer? = null
    private var inputSurface: Surface? = null

    private var internalRecord: AudioRecord? = null
    private var micRecord: AudioRecord? = null

    private var videoTrackIndex = -1
    private var audioTrackIndex = -1
    private var muxerStarted = false
    private val muxerLock = Any()

    private val isRunning = AtomicBoolean(false)
    private val isPaused = AtomicBoolean(false)

    @Volatile var micMuted = false
    @Volatile var internalMuted = false

    private var pauseStartNs = 0L
    @Volatile private var totalPausedUs = 0L
    @Volatile private var startTimeUs = 0L

    private var videoThread: Thread? = null
    private var audioThread: Thread? = null

    private var audioExpected = false
    private var audioBlockedNotified = false

    fun prepare(): Surface {
        muxer = MediaMuxer(outputFd, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

        val chosenMime = prepareVideoEncoder(codecOption.mimeType)
        Log.i(TAG, "Video encoder initialized: $chosenMime ${width}x${height} @ ${fps}fps ${videoBitrateBps / 1_000_000}Mbps")

        audioExpected = (audioSource != AudioSourceOption.NONE) && initAudioRecordsAndEncoder()
        return inputSurface ?: error("Video input surface unavailable")
    }

    private fun prepareVideoEncoder(preferredMime: String): String {
        val mimesToTry = if (preferredMime == MediaFormat.MIMETYPE_VIDEO_HEVC) {
            listOf(MediaFormat.MIMETYPE_VIDEO_HEVC, MediaFormat.MIMETYPE_VIDEO_AVC)
        } else {
            listOf(MediaFormat.MIMETYPE_VIDEO_AVC)
        }

        var lastError: Exception? = null
        for (mime in mimesToTry) {
            try {
                val format = MediaFormat.createVideoFormat(mime, width, height).apply {
                    setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                    setInteger(MediaFormat.KEY_BIT_RATE, videoBitrateBps)
                    setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                    setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                    setInteger(MediaFormat.KEY_BITRATE_MODE, MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_VBR)
                }
                val codec = MediaCodec.createEncoderByType(mime)
                codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                inputSurface = codec.createInputSurface()
                codec.start()
                videoEncoder = codec
                return mime
            } catch (e: Exception) {
                lastError = e
                Log.w(TAG, "Failed to init video encoder for $mime: ${e.message}")
            }
        }
        throw lastError ?: IllegalStateException("No compatible video encoder found")
    }

    @SuppressLint("MissingPermission")
    private fun initAudioRecordsAndEncoder(): Boolean {
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)
        val bufferSize = max(minBuf * 2, 8192)

        if (audioSource.capturesInternal && mediaProjection != null) {
            try {
                val config = AudioPlaybackCaptureConfiguration.Builder(mediaProjection)
                    .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                    .addMatchingUsage(AudioAttributes.USAGE_GAME)
                    .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                    .build()
                val audioFormat = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                    .build()
                val rec = AudioRecord.Builder()
                    .setAudioFormat(audioFormat)
                    .setBufferSizeInBytes(bufferSize)
                    .setAudioPlaybackCaptureConfig(config)
                    .build()
                if (rec.state == AudioRecord.STATE_INITIALIZED) {
                    internalRecord = rec
                } else {
                    rec.release()
                }
            } catch (e: Exception) {
                Log.w(TAG, "AudioPlaybackCapture unavailable: ${e.message}")
            }
        }

        if (audioSource.capturesMic) {
            try {
                val rec = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize
                )
                if (rec.state == AudioRecord.STATE_INITIALIZED) {
                    micRecord = rec
                } else {
                    rec.release()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Microphone AudioRecord unavailable: ${e.message}")
            }
        }

        if (internalRecord == null && micRecord == null) {
            return false
        }

        return try {
            val aacFormat = MediaFormat.createAudioFormat(
                MediaFormat.MIMETYPE_AUDIO_AAC,
                SAMPLE_RATE,
                CHANNEL_COUNT
            ).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, AUDIO_BITRATE)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
            }
            audioEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
                configure(aacFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                start()
            }
            true
        } catch (e: Exception) {
            Log.w(TAG, "AAC encoder init failed: ${e.message}")
            releaseAudioRecords()
            false
        }
    }

    fun start() {
        isRunning.set(true)
        isPaused.set(false)
        startTimeUs = System.nanoTime() / 1000L
        totalPausedUs = 0L

        internalRecord?.startRecording()
        micRecord?.startRecording()

        videoThread = Thread({ drainVideoLoop() }, "NR-VideoEncoder").apply { start() }
        if (audioExpected && audioEncoder != null) {
            audioThread = Thread({ audioMixAndDrainLoop() }, "NR-AudioMixer").apply { start() }
        }
    }

    fun pause() {
        if (isPaused.compareAndSet(false, true)) {
            pauseStartNs = System.nanoTime()
        }
    }

    fun resume() {
        if (isPaused.compareAndSet(true, false)) {
            val pausedDeltaUs = (System.nanoTime() - pauseStartNs) / 1000L
            if (pausedDeltaUs > 0) {
                totalPausedUs += pausedDeltaUs
            }
        }
    }

    fun stopAndRelease() {
        if (!isRunning.compareAndSet(true, false)) {
            cleanup()
            return
        }
        try {
            videoEncoder?.signalEndOfInputStream()
        } catch (_: Exception) {}

        try { videoThread?.join(2500L) } catch (_: InterruptedException) {}
        try { audioThread?.join(2500L) } catch (_: InterruptedException) {}
        cleanup()
    }

    private fun drainVideoLoop() {
        val codec = videoEncoder ?: return
        val bufferInfo = MediaCodec.BufferInfo()
        var firstPtsUs = -1L

        while (true) {
            val outputIndex = try {
                codec.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
            } catch (e: Exception) {
                Log.w(TAG, "Video dequeue error: ${e.message}")
                break
            }

            when {
                outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    synchronized(muxerLock) {
                        if (videoTrackIndex == -1) {
                            videoTrackIndex = muxer?.addTrack(codec.outputFormat) ?: -1
                            tryStartMuxerLocked()
                        }
                    }
                }
                outputIndex >= 0 -> {
                    val encodedData = codec.getOutputBuffer(outputIndex)
                    if (encodedData != null && bufferInfo.size > 0 &&
                        (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 &&
                        !isPaused.get()
                    ) {
                        synchronized(muxerLock) {
                            if (muxerStarted && videoTrackIndex >= 0) {
                                if (firstPtsUs == -1L) firstPtsUs = bufferInfo.presentationTimeUs
                                val adjustedPts = (bufferInfo.presentationTimeUs - firstPtsUs - totalPausedUs).coerceAtLeast(0L)
                                bufferInfo.presentationTimeUs = adjustedPts
                                encodedData.position(bufferInfo.offset)
                                encodedData.limit(bufferInfo.offset + bufferInfo.size)
                                try {
                                    muxer?.writeSampleData(videoTrackIndex, encodedData, bufferInfo)
                                } catch (e: Exception) {
                                    Log.w(TAG, "Video mux write error: ${e.message}")
                                }
                            }
                        }
                    }
                    codec.releaseOutputBuffer(outputIndex, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                }
                else -> {
                    if (!isRunning.get()) break
                }
            }
        }
    }

    private fun audioMixAndDrainLoop() {
        val codec = audioEncoder ?: return
        val chunkSamples = 1024
        val internalBuf = ShortArray(chunkSamples)
        val micBuf = ShortArray(chunkSamples)
        val mixedBuf = ShortArray(chunkSamples)
        val pcmBytes = ByteArray(chunkSamples * 2)
        val bufferInfo = MediaCodec.BufferInfo()

        var samplesWritten = 0L
        var consecutiveSilentInternal = 0

        while (isRunning.get()) {
            val intRead = internalRecord?.let { rec ->
                if (rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    rec.read(internalBuf, 0, chunkSamples)
                } else 0
            } ?: 0

            val micRead = micRecord?.let { rec ->
                if (rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    rec.read(micBuf, 0, chunkSamples)
                } else 0
            } ?: 0

            if (isPaused.get()) {
                drainAudioOutput(codec, bufferInfo)
                continue
            }

            val count = max(intRead, micRead)
            if (count <= 0) {
                Thread.sleep(5L)
                drainAudioOutput(codec, bufferInfo)
                continue
            }

            // Detect blocked internal audio (sustained near-zero amplitude)
            if (internalRecord != null && intRead > 0 && !audioBlockedNotified) {
                var peak = 0
                for (i in 0 until intRead) {
                    val v = abs(internalBuf[i].toInt())
                    if (v > peak) peak = v
                }
                if (peak < 8) {
                    consecutiveSilentInternal++
                    if (consecutiveSilentInternal >= SILENT_WINDOWS_FOR_WARNING) {
                        audioBlockedNotified = true
                        onAudioBlockedWarning()
                    }
                } else {
                    consecutiveSilentInternal = 0
                }
            }

            val intGain = if (internalMuted) 0f else internalVolume
            val micGain = if (micMuted) 0f else micVolume

            for (i in 0 until count) {
                val sInt = if (i < intRead) internalBuf[i] * intGain else 0f
                val sMic = if (i < micRead) micBuf[i] * micGain else 0f
                mixedBuf[i] = (sInt + sMic).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                pcmBytes[i * 2] = (mixedBuf[i].toInt() and 0xFF).toByte()
                pcmBytes[i * 2 + 1] = ((mixedBuf[i].toInt() shr 8) and 0xFF).toByte()
            }

            val inIndex = codec.dequeueInputBuffer(TIMEOUT_US)
            if (inIndex >= 0) {
                val inputBuf: ByteBuffer? = codec.getInputBuffer(inIndex)
                if (inputBuf != null) {
                    inputBuf.clear()
                    val bytesToWrite = count * 2
                    inputBuf.put(pcmBytes, 0, bytesToWrite)
                    val ptsUs = (samplesWritten * 1_000_000L) / SAMPLE_RATE
                    codec.queueInputBuffer(inIndex, 0, bytesToWrite, ptsUs, 0)
                    samplesWritten += count
                }
            }

            drainAudioOutput(codec, bufferInfo)
        }

        // Send audio EOS
        try {
            val inIndex = codec.dequeueInputBuffer(TIMEOUT_US)
            if (inIndex >= 0) {
                val ptsUs = (samplesWritten * 1_000_000L) / SAMPLE_RATE
                codec.queueInputBuffer(inIndex, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            }
            drainAudioOutput(codec, bufferInfo)
        } catch (_: Exception) {}
    }

    private fun drainAudioOutput(codec: MediaCodec, bufferInfo: MediaCodec.BufferInfo) {
        while (true) {
            val outIndex = try {
                codec.dequeueOutputBuffer(bufferInfo, 0L)
            } catch (_: Exception) {
                return
            }
            when {
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    synchronized(muxerLock) {
                        if (audioTrackIndex == -1) {
                            audioTrackIndex = muxer?.addTrack(codec.outputFormat) ?: -1
                            tryStartMuxerLocked()
                        }
                    }
                }
                outIndex >= 0 -> {
                    val outBuf = codec.getOutputBuffer(outIndex)
                    if (outBuf != null && bufferInfo.size > 0 &&
                        (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 &&
                        !isPaused.get()
                    ) {
                        synchronized(muxerLock) {
                            if (muxerStarted && audioTrackIndex >= 0) {
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                try {
                                    muxer?.writeSampleData(audioTrackIndex, outBuf, bufferInfo)
                                } catch (_: Exception) {}
                            }
                        }
                    }
                    codec.releaseOutputBuffer(outIndex, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return
                }
                else -> return
            }
        }
    }

    private fun tryStartMuxerLocked() {
        if (muxerStarted) return
        val videoReady = videoTrackIndex >= 0
        val audioReady = !audioExpected || audioTrackIndex >= 0
        if (videoReady && audioReady) {
            try {
                muxer?.start()
                muxerStarted = true
                Log.i(TAG, "Muxer started (video=$videoTrackIndex, audio=$audioTrackIndex)")
            } catch (e: Exception) {
                Log.e(TAG, "Muxer start failed: ${e.message}")
            }
        }
    }

    private fun releaseAudioRecords() {
        try { internalRecord?.stop() } catch (_: Exception) {}
        try { internalRecord?.release() } catch (_: Exception) {}
        internalRecord = null

        try { micRecord?.stop() } catch (_: Exception) {}
        try { micRecord?.release() } catch (_: Exception) {}
        micRecord = null
    }

    private fun cleanup() {
        releaseAudioRecords()
        try { videoEncoder?.stop() } catch (_: Exception) {}
        try { videoEncoder?.release() } catch (_: Exception) {}
        videoEncoder = null

        try { audioEncoder?.stop() } catch (_: Exception) {}
        try { audioEncoder?.release() } catch (_: Exception) {}
        audioEncoder = null

        try { inputSurface?.release() } catch (_: Exception) {}
        inputSurface = null

        synchronized(muxerLock) {
            if (muxerStarted) {
                try { muxer?.stop() } catch (_: Exception) {}
            }
            try { muxer?.release() } catch (_: Exception) {}
            muxer = null
            muxerStarted = false
        }
    }
}
