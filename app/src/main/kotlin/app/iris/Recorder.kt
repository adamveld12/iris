package app.iris

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

const val VIDEO_W = 960
const val VIDEO_H = 720
const val FPS = 24
const val FRAME_NANOS = 1_000_000_000L / FPS
private const val SAMPLE_RATE = 44100

/** Constant-frame-rate slot for a frame [sinceStartNanos] after the first one; frames sharing a slot are dropped. */
fun frameSlot(sinceStartNanos: Long): Long = (sinceStartNanos + FRAME_NANOS / 2) / FRAME_NANOS

/** Muxer that starts once all tracks are added; writers wait for that. */
private class Mux(private val file: File, private val tracks: Int) {
    private val muxer = MediaMuxer(file.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    private val started = CountDownLatch(1)
    private var added = 0
    private var wrote = false

    @Synchronized
    fun addTrack(format: MediaFormat): Int = muxer.addTrack(format).also {
        if (++added == tracks) { muxer.start(); started.countDown() }
    }

    fun write(track: Int, data: ByteBuffer, info: MediaCodec.BufferInfo) {
        if (!started.await(5, TimeUnit.SECONDS)) return
        synchronized(this) { muxer.writeSampleData(track, data, info); wrote = true }
    }

    /** Returns true if a playable file was produced. */
    fun finish(): Boolean {
        if (started.count > 0 || !wrote) { muxer.release(); return false }
        muxer.stop(); muxer.release(); return true
    }
}

/** Records the renderer's frames (H.264) plus optional mic audio (AAC) into an MP4, then hands it to [store]. */
class ClipRecorder(private val cacheDir: File, private val store: ClipStore) {
    private var recording: Recording? = null

    private class Recording(
        val file: File, val mux: Mux, val video: MediaCodec, val videoThread: Thread, val audioThread: Thread?,
        val renderer: FilmRenderer, val running: AtomicBoolean
    )

    @SuppressLint("MissingPermission")
    fun start(renderer: FilmRenderer, withAudio: Boolean) {
        val file = File.createTempFile("clip", ".mp4", cacheDir)
        val mic = if (withAudio) micOrNull() else null
        val mux = Mux(file, if (mic != null) 2 else 1)

        val video = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        video.configure(
            MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, VIDEO_W, VIDEO_H).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, 8_000_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE
        )
        val surface = video.createInputSurface()
        video.start()
        renderer.startEncoding(surface)
        val videoThread = thread { drain(video, mux, 100_000, untilEos = true) }

        val running = AtomicBoolean(true)
        val audioThread = mic?.let { record -> thread { recordAudio(record, mux, running) } }
        recording = Recording(file, mux, video, videoThread, audioThread, renderer, running)
    }

    /** Stops the clip, then saves it to the gallery on a background thread; [onDone] gets whether it was saved. */
    fun stop(onDone: (Boolean) -> Unit) {
        val r = recording ?: return
        recording = null
        r.renderer.stopEncoding {
            thread {
                r.video.signalEndOfInputStream()
                r.running.set(false)
                r.videoThread.join()
                r.audioThread?.join()
                r.video.release()
                val ok = r.mux.finish()
                if (ok) store.save(r.file)
                r.file.delete()
                onDone(ok)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun micOrNull(): AudioRecord? {
        val min = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        return AudioRecord(
            MediaRecorder.AudioSource.MIC, SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT, min * 2
        ).takeIf { it.state == AudioRecord.STATE_INITIALIZED }
    }

    private fun recordAudio(mic: AudioRecord, mux: Mux, running: AtomicBoolean) {
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        codec.configure(
            MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, SAMPLE_RATE, 1).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, 96_000)
            }, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE
        )
        codec.start()
        mic.startRecording()
        var samples = 0L
        val track = intArrayOf(-1)
        while (running.get()) {
            val i = codec.dequeueInputBuffer(10_000)
            if (i >= 0) {
                val buf = codec.getInputBuffer(i)!!
                val n = mic.read(buf, buf.capacity())
                codec.queueInputBuffer(i, 0, maxOf(n, 0), samples * 1_000_000 / SAMPLE_RATE, 0)
                samples += maxOf(n, 0) / 2
            }
            drain(codec, mux, 0, untilEos = false, track)
        }
        mic.stop(); mic.release()
        val i = codec.dequeueInputBuffer(1_000_000)
        codec.queueInputBuffer(i, 0, 0, samples * 1_000_000 / SAMPLE_RATE, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
        drain(codec, mux, 100_000, untilEos = true, track)
        codec.release()
    }

    /** Moves encoded output into the muxer; with [untilEos] loops until the stream ends. */
    private fun drain(codec: MediaCodec, mux: Mux, timeoutUs: Long, untilEos: Boolean, track: IntArray = intArrayOf(-1)) {
        val info = MediaCodec.BufferInfo()
        while (true) {
            val i = codec.dequeueOutputBuffer(info, timeoutUs)
            when {
                i == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> track[0] = mux.addTrack(codec.outputFormat)
                i >= 0 -> {
                    if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0 && info.size > 0)
                        mux.write(track[0], codec.getOutputBuffer(i)!!, info)
                    codec.releaseOutputBuffer(i, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                }
                !untilEos -> return
            }
        }
    }
}
