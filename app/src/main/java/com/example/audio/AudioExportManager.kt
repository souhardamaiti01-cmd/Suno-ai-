package com.example.audio

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.model.Song
import com.example.data.model.StudioMixerState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

enum class ExportFormat(
    val extension: String,
    val label: String,
    val subtitle: String,
    val mimeType: String,
) {
    WAV(
        extension = "wav",
        label = "WAV",
        subtitle = "Lossless 16-bit PCM Studio",
        mimeType = "audio/wav",
    ),
    M4A(
        extension = "m4a",
        label = "AAC / M4A",
        subtitle = "Compact 96 kbps • Social Ready",
        mimeType = "audio/mp4",
    ),
}

enum class ExportDuration(val seconds: Int, val label: String) {
    CLIP_15(15, "15s Reel"),
    PREVIEW_30(30, "30s Clip"),
    EXTENDED_60(60, "60s Mix"),
}

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data class Exporting(val progress: Float, val status: String) : ExportUiState
    data class Ready(
        val file: File,
        val format: ExportFormat,
        val durationSeconds: Int,
        val savedToDevicePath: String? = null,
    ) : ExportUiState
    data class Error(val message: String) : ExportUiState
}

object AudioExportManager {

    private const val SAMPLE_RATE = 22050

    fun buildShareableLink(song: Song): String {
        val slug = song.id.ifBlank {
            song.title.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "track" }
        }
        return "https://sonora.app/track/$slug"
    }

    fun buildShareCaption(song: Song): String = buildString {
        append("🎵 \"${song.title}\" by ${song.creatorName}")
        append(" • ${song.genre} (${song.bpm} BPM, ${song.musicalKey})\n")
        append("Listen & remix on Sonora: ${buildShareableLink(song)}")
    }

    fun copyTrackLink(context: Context, song: Song): String {
        val link = buildShareableLink(song)
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Sonora Track Link", link))
        return link
    }

    suspend fun exportSong(
        context: Context,
        synthEngine: SonoraSynthEngine,
        song: Song,
        mixer: StudioMixerState,
        format: ExportFormat,
        duration: ExportDuration,
        onProgress: (Float, String) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        onProgress(0.1f, "Synthesizing stems...")
        val pcm = synthEngine.renderPcmSamples(
            song = song,
            mixer = mixer,
            seconds = duration.seconds,
            onProgress = { p -> onProgress(0.1f + p * 0.5f, "Mixing drums, bass, chords & lead...") },
        )

        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = song.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "sonora_track" }
        val targetFile = File(outDir, "${safeName}_${duration.seconds}s.${format.extension}")

        when (format) {
            ExportFormat.WAV -> {
                onProgress(0.75f, "Writing lossless WAV file...")
                writeWavFile(targetFile, pcm, SAMPLE_RATE)
            }
            ExportFormat.M4A -> {
                onProgress(0.7f, "Encoding compact AAC/M4A audio...")
                val encoded = encodePcmToM4a(targetFile, pcm, SAMPLE_RATE)
                if (!encoded) {
                    // Safe fallback to WAV if device codec rejects sample rate in software emulators
                    val wavFallback = File(outDir, "${safeName}_${duration.seconds}s.wav")
                    writeWavFile(wavFallback, pcm, SAMPLE_RATE)
                    onProgress(1f, "Export ready (WAV fallback)")
                    return@withContext wavFallback
                }
            }
        }
        onProgress(1f, "Export ready!")
        targetFile
    }

    suspend fun saveToDeviceMusic(
        context: Context,
        sourceFile: File,
        songTitle: String,
        format: ExportFormat,
    ): String = withContext(Dispatchers.IO) {
        val safeBase = songTitle.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "sonora_track" }
        val fileName = "${safeBase}_${System.currentTimeMillis() / 1000}.${sourceFile.extension}"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Audio.Media.MIME_TYPE, if (sourceFile.extension == "wav") "audio/wav" else format.mimeType)
                put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/Sonora")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
                put(MediaStore.Audio.Media.IS_MUSIC, 1)
            }
            val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create MediaStore entry.")
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(sourceFile).use { input -> input.copyTo(out) }
            } ?: throw IllegalStateException("Could not write audio file.")
            values.clear()
            values.put(MediaStore.Audio.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "Music/Sonora/$fileName"
        } else {
            val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), "Sonora").apply { mkdirs() }
            val dest = File(dir, fileName)
            sourceFile.copyTo(dest, overwrite = true)
            dest.absolutePath
        }
    }

    fun shareAudioFile(
        context: Context,
        file: File,
        song: Song,
        targetPackage: String? = null,
    ) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val mime = if (file.extension.equals("wav", ignoreCase = true)) "audio/wav" else "audio/mp4"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, song.title)
            putExtra(Intent.EXTRA_TEXT, buildShareCaption(song))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (targetPackage != null) setPackage(targetPackage)
        }
        launchWithFallback(context, intent, "Share \"${song.title}\" Audio")
    }

    fun shareTextToPlatform(
        context: Context,
        song: Song,
        includeLyrics: Boolean,
        targetPackage: String? = null,
    ) {
        val text = buildString {
            appendLine(buildShareCaption(song))
            if (song.chordProgression.isNotEmpty()) {
                appendLine("Chords: ${song.chordProgression.joinToString(" - ")}")
            }
            if (includeLyrics && song.lyrics.isNotBlank()) {
                appendLine()
                appendLine(song.lyrics)
            }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, song.title)
            putExtra(Intent.EXTRA_TEXT, text)
            if (targetPackage != null) setPackage(targetPackage)
        }
        launchWithFallback(context, intent, "Share \"${song.title}\"")
    }

    private fun launchWithFallback(context: Context, intent: Intent, chooserTitle: String) {
        val canResolve = intent.`package` == null ||
            context.packageManager.resolveActivity(intent, 0) != null
        val launchIntent = if (canResolve && intent.`package` != null) {
            intent
        } else {
            Intent(intent).apply {
                `package` = null
            }.let { Intent.createChooser(it, chooserTitle) }
        }
        context.startActivity(launchIntent)
    }

    private fun writeWavFile(file: File, pcm: ShortArray, sampleRate: Int) {
        val pcmBytes = ByteArray(pcm.size * 2)
        ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN).apply {
            for (s in pcm) putShort(s)
        }
        FileOutputStream(file).use { out ->
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray())
                putInt(36 + pcmBytes.size)
                put("WAVE".toByteArray())
                put("fmt ".toByteArray())
                putInt(16)
                putShort(1) // PCM
                putShort(1) // Mono
                putInt(sampleRate)
                putInt(sampleRate * 2)
                putShort(2)
                putShort(16)
                put("data".toByteArray())
                putInt(pcmBytes.size)
            }
            out.write(header.array())
            out.write(pcmBytes)
        }
    }

    private fun encodePcmToM4a(outputFile: File, pcm: ShortArray, sampleRate: Int): Boolean {
        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        return try {
            val mime = MediaFormat.MIMETYPE_AUDIO_AAC
            val mediaFormat = MediaFormat.createAudioFormat(mime, sampleRate, 1).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, 96_000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16 * 1024)
            }
            codec = MediaCodec.createEncoderByType(mime)
            codec.configure(mediaFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()

            if (outputFile.exists()) outputFile.delete()
            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val bufferInfo = MediaCodec.BufferInfo()
            var trackIndex = -1
            var inputOffset = 0
            var eosSent = false
            var outputDone = false
            val timeoutUs = 10_000L

            while (!outputDone) {
                if (!eosSent) {
                    val inIdx = codec.dequeueInputBuffer(timeoutUs)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx) ?: continue
                        inBuf.clear()
                        val maxShorts = inBuf.remaining() / 2
                        val toCopy = minOf(maxShorts, pcm.size - inputOffset)
                        if (toCopy <= 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, (inputOffset.toLong() * 1_000_000L) / sampleRate, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            eosSent = true
                        } else {
                            for (i in 0 until toCopy) {
                                inBuf.putShort(pcm[inputOffset + i])
                            }
                            val ptsUs = (inputOffset.toLong() * 1_000_000L) / sampleRate
                            codec.queueInputBuffer(inIdx, 0, toCopy * 2, ptsUs, 0)
                            inputOffset += toCopy
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, timeoutUs)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        if (!muxerStarted) {
                            trackIndex = muxer.addTrack(codec.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0 && muxerStarted &&
                            (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                        ) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(trackIndex, outBuf, bufferInfo)
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }
            outputFile.exists() && outputFile.length() > 100L
        } catch (_: Exception) {
            false
        } finally {
            try { codec?.stop() } catch (_: Exception) {}
            try { codec?.release() } catch (_: Exception) {}
            try { if (muxerStarted) muxer?.stop() } catch (_: Exception) {}
            try { muxer?.release() } catch (_: Exception) {}
        }
    }

    fun formatBytes(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${bytes / 1024} KB"
        else -> "%.2f MB".format(bytes / (1024f * 1024f))
    }
}
