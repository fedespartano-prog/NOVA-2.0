package com.novatwo.assistant

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.github.csukuangfj.piper.phonemize.piperPhonemizeInitialize
import com.github.csukuangfj.piper.phonemize.piperPhonemizeText
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.GenerationConfig
import com.k2fsa.sherpa.onnx.getOfflineTtsConfig
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Paola Italian Piper voice. The model is downloaded only after the user
 * explicitly taps the install button; synthesis then runs entirely offline.
 */
class PaolaVoiceEngine(private val context: Context) {
    companion object {
        const val MODEL_URL =
            "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-it_IT-paola-medium.tar.bz2"
        const val DOWNLOAD_BYTES = 67_221_173L
        private const val MODEL_DIR = "paola-voice"
    }

    private val modelDirectory = File(context.filesDir, MODEL_DIR)
    private val stopRequested = AtomicBoolean(false)
    @Volatile private var audioTrack: AudioTrack? = null
    @Volatile private var tts: OfflineTts? = null
    @Volatile private var phonemizerReady = false

    fun isInstalled(): Boolean {
        val model = modelDirectory.listFiles()?.firstOrNull {
            it.isFile && it.extension == "onnx" && it.length() > 1024L
        }
        val tokens = File(modelDirectory, "tokens.txt")
        // Current Piper phonemizer bundles its own eSpeak data; sherpa-onnx
        // receives phonemeCodepoints, so the model's legacy dataDir is optional.
        return model != null && tokens.isFile && tokens.length() > 0L
    }

    fun install(onProgress: (Int) -> Unit, onComplete: (Boolean, String) -> Unit) {
        Thread {
            var connection: HttpURLConnection? = null
            val archive = File(context.cacheDir, "paola-voice.tar.bz2")
            try {
                modelDirectory.deleteRecursively()
                modelDirectory.mkdirs()
                connection = (URL(MODEL_URL).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20000
                    readTimeout = 30000
                    instanceFollowRedirects = true
                    requestMethod = "GET"
                }
                connection.connect()
                if (connection.responseCode !in 200..299) {
                    throw IllegalStateException("Download non riuscito: HTTP ${connection.responseCode}")
                }
                val total = connection.contentLength.toLong().takeIf { it > 0 } ?: DOWNLOAD_BYTES
                connection.inputStream.use { input ->
                    FileOutputStream(archive).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var copied = 0L
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            copied += count
                            onProgress(((copied * 100L) / total).toInt().coerceIn(0, 100))
                        }
                    }
                }

                var foundModel = false
                var foundTokens = false
                TarArchiveInputStream(
                    BZip2CompressorInputStream(BufferedInputStream(FileInputStream(archive)))
                ).use { tar ->
                    while (true) {
                        val entry = tar.nextTarEntry ?: break
                        if (entry.isDirectory) continue
                        val archivePath = entry.name.replace('\\', '/')
                        val espeakMarker = "espeak-ng-data/"
                        val espeakIndex = archivePath.indexOf(espeakMarker)
                        val relativeEspeakPath = if (espeakIndex >= 0) {
                            archivePath.substring(espeakIndex + espeakMarker.length)
                        } else {
                            ""
                        }
                        val name = archivePath.substringAfterLast('/')
                        val isEspeakData = relativeEspeakPath.isNotEmpty()
                        if (name == "tokens.txt" || name.endsWith(".onnx") || isEspeakData) {
                            val output = if (isEspeakData) {
                                File(modelDirectory, "espeak-ng-data/$relativeEspeakPath")
                            } else {
                                File(modelDirectory, name)
                            }
                            if (entry.isDirectory) {
                                output.mkdirs()
                            } else {
                                output.parentFile?.mkdirs()
                                FileOutputStream(output).use { stream -> tar.copyTo(stream) }
                            }
                            if (name == "tokens.txt") foundTokens = true
                            if (name.endsWith(".onnx")) foundModel = true
                        }
                    }
                }
                if (!foundModel || !foundTokens || !isInstalled()) {
                    modelDirectory.deleteRecursively()
                    throw IllegalStateException("Il pacchetto della voce non contiene un modello ONNX e i tokens validi")
                }
                archive.delete()
                onProgress(100)
                onComplete(true, "Voce Paola installata. Da ora funziona offline.")
            } catch (e: Exception) {
                archive.delete()
                onComplete(false, e.message ?: "Errore durante l'installazione della voce")
            } finally {
                connection?.disconnect()
            }
        }.apply { name = "NOVA-Paola-Install"; isDaemon = true; start() }
    }

    fun speak(
        text: String,
        onStarted: () -> Unit,
        onFinished: () -> Unit,
        onError: (String) -> Unit
    ) {
        stop()
        stopRequested.set(false)
        Thread {
            try {
                if (!isInstalled()) throw IllegalStateException("Installa prima la voce Paola")
                val engine = getOrCreateTts()
                val phonemes = piperPhonemizeText(text, engine.lang())
                    ?: throw IllegalStateException("Conversione fonetica non riuscita")
                val phonemeCodepoints = try {
                    (0 until phonemes.numSentences)
                        .map { index -> phonemes.getPhonemes(index) }
                        .filter { sentence -> sentence.isNotEmpty() }
                        .toTypedArray()
                } finally {
                    phonemes.close()
                }
                if (phonemeCodepoints.isEmpty()) {
                    throw IllegalStateException("La voce non ha generato fonemi per il testo")
                }

                val sampleRate = engine.sampleRate()
                val floatMinBuffer = AudioTrack.getMinBufferSize(
                    sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT
                )
                val useFloatAudio = floatMinBuffer > 0
                val audioEncoding = if (useFloatAudio) {
                    AudioFormat.ENCODING_PCM_FLOAT
                } else {
                    AudioFormat.ENCODING_PCM_16BIT
                }
                val minBuffer = if (useFloatAudio) floatMinBuffer else AudioTrack.getMinBufferSize(
                    sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
                )
                if (minBuffer <= 0) throw IllegalStateException("Audio non supportato dal dispositivo")
                val bytesPerSample = if (useFloatAudio) 4 else 2
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(audioEncoding)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(maxOf(minBuffer, sampleRate / 2 * bytesPerSample))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                if (track.state != AudioTrack.STATE_INITIALIZED) {
                    track.release()
                    throw IllegalStateException("AudioTrack non inizializzato sul dispositivo")
                }
                audioTrack = track

                val config = GenerationConfig(
                    sid = 0,
                    speed = 1.0f,
                    phonemeCodepoints = phonemeCodepoints
                )
                var playbackStarted = false
                var audioWriteFailed = false
                engine.generateWithConfigAndCallback("", config) { samples ->
                    var offset = 0
                    while (offset < samples.size && !stopRequested.get()) {
                        val remaining = samples.size - offset
                        val written = if (useFloatAudio) {
                            track.write(samples, offset, remaining, AudioTrack.WRITE_BLOCKING)
                        } else {
                            val pcm16 = ShortArray(remaining) { index ->
                                (samples[offset + index].coerceIn(-1.0f, 1.0f) * 32767.0f).toInt().toShort()
                            }
                            track.write(pcm16, 0, pcm16.size, AudioTrack.WRITE_BLOCKING)
                        }
                        if (written < 0) {
                            audioWriteFailed = true
                            return@generateWithConfigAndCallback 0
                        }
                        if (written == 0) continue
                        offset += written
                        if (!playbackStarted) {
                            track.play()
                            playbackStarted = true
                            onStarted()
                        }
                    }
                    if (stopRequested.get()) 0 else 1
                }
                if (audioWriteFailed) throw IllegalStateException("Errore durante la scrittura dell'audio.")
                if (!playbackStarted && !stopRequested.get()) {
                    throw IllegalStateException("La voce non ha generato audio riproducibile.")
                }
                try { track.pause() } catch (_: Exception) {}
                try { track.flush() } catch (_: Exception) {}
                try { track.stop() } catch (_: Exception) {}
                track.release()
                audioTrack = null
                onFinished()
            } catch (e: LinkageError) {
                audioTrack?.let {
                    try { it.pause() } catch (_: Exception) {}
                    try { it.flush() } catch (_: Exception) {}
                    try { it.release() } catch (_: Exception) {}
                }
                audioTrack = null
                onError("Libreria nativa Sherpa/Piper non caricabile: " +
                    (e.message ?: e.javaClass.simpleName))
            } catch (e: Exception) {
                audioTrack?.let {
                    try { it.pause() } catch (_: Exception) {}
                    try { it.flush() } catch (_: Exception) {}
                    try { it.release() } catch (_: Exception) {}
                }
                audioTrack = null
                onError(e.message ?: "Errore della voce Paola")
            }
        }.apply { name = "NOVA-Paola-TTS"; isDaemon = true; start() }
    }

    private fun getOrCreateTts(): OfflineTts {
        tts?.let { return it }
        synchronized(this) {
            tts?.let { return it }
            if (!phonemizerReady) {
                piperPhonemizeInitialize(context.applicationContext)
                phonemizerReady = true
            }
            val modelFile = modelDirectory.listFiles()?.firstOrNull { it.extension == "onnx" }
                ?: throw IllegalStateException("File modello Paola mancante")
            val config = getOfflineTtsConfig(
                modelDir = modelDirectory.absolutePath,
                modelName = modelFile.name,
                numThreads = 1
            )
            config.maxNumSentences = 8
            return OfflineTts(assetManager = null, config = config).also { tts = it }
        }
    }

    fun stop() {
        stopRequested.set(true)
        audioTrack?.let {
            try { it.pause() } catch (_: Exception) {}
            try { it.flush() } catch (_: Exception) {}
        }
    }

    fun release() {
        stop()
        synchronized(this) {
            try { tts?.free() } catch (_: Exception) {}
            tts = null
        }
    }
}
