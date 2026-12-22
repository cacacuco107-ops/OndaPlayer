package com.onda.player.data

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Generates lightweight playable studio chord WAV files + synchronized .lrc lyrics
 * on demand when the user's device has no audio files yet and wants to test playback & EQ.
 */
object SampleGenerator {
    private data class Spec(
        val fileName: String,
        val title: String,
        val artist: String,
        val album: String,
        val genre: String,
        val freqs: DoubleArray,
        val durationSec: Int,
        val lyrics: String,
    )

    private val specs = listOf(
        Spec(
            fileName = "horizonte_analogico_demo.wav",
            title = "Horizonte Analógico (Prueba)",
            artist = "Onda Lab",
            album = "Sesiones de Referencia",
            genre = "Jazz Acústico",
            freqs = doubleArrayOf(220.0, 277.18, 329.63, 415.30),
            durationSec = 24,
            lyrics = """
                [00:00.00]Señal de referencia Onda · Estudio Cobalto
                [00:04.00]Acorde La mayor séptima · 16-bit / 44.1 kHz
                [00:08.50]Prueba los deslizadores del ecualizador en vivo
                [00:13.00]Ajusta Graves Hi-Fi o Virtualizador en la pestaña EQ
                [00:17.50]Toca cualquier verso para saltar a ese instante
                [00:21.00]Listo para cargar tus propios archivos MP3 y FLAC
            """.trimIndent(),
        ),
        Spec(
            fileName = "sesion_nocturna_demo.wav",
            title = "Sesión Nocturna (Prueba)",
            artist = "Cuarteto de Prueba",
            album = "Sesiones de Referencia",
            genre = "Electrónica Ambiental",
            freqs = doubleArrayOf(174.61, 220.0, 261.63, 329.63),
            durationSec = 24,
            lyrics = """
                [00:00.00]Fa mayor séptima · Textura armónica suave
                [00:05.00]Ideal para probar el preajuste Vocal o Acústico
                [00:10.00]Esta pista es WAV sin pérdida generada localmente
                [00:15.50]Agrega tus carpetas desde Buscar o el botón superior
                [00:20.00]Onda reproduce FLAC, MP3, WAV, ALAC, OGG y Opus
            """.trimIndent(),
        ),
        Spec(
            fileName = "cinta_maestra_demo.wav",
            title = "Cinta Maestra (Prueba)",
            artist = "Laboratorio Audio",
            album = "Tonos de Calibración",
            genre = "Clásica y Cámara",
            freqs = doubleArrayOf(146.83, 220.0, 293.66, 369.99),
            durationSec = 24,
            lyrics = """
                [00:00.00]Re mayor abierto · Barrido armónico continuo
                [00:05.00]Escucha la respuesta en graves y agudos al cambiar EQ
                [00:10.50]Las letras sincronizadas siguen el tiempo exacto
                [00:16.00]Vincula tus propios archivos .lrc desde el menú de pista
                [00:20.50]Reproducción en segundo plano activa con Media3
            """.trimIndent(),
        ),
    )

    fun generate(context: Context): List<Track> {
        val dir = File(context.filesDir, "demo_tracks").apply { mkdirs() }
        val sampleRate = 44100
        return specs.mapIndexed { idx, spec ->
            val wavFile = File(dir, spec.fileName)
            val lrcFile = File(dir, spec.fileName.replace(".wav", ".lrc"))
            if (!wavFile.exists()) {
                writeWarmChordWav(wavFile, sampleRate, spec.durationSec, spec.freqs)
            }
            if (!lrcFile.exists()) {
                lrcFile.writeText(spec.lyrics)
            }
            Track(
                id = "demo_$idx",
                uri = Uri.fromFile(wavFile),
                title = spec.title,
                artist = spec.artist,
                album = spec.album,
                durationMs = spec.durationSec * 1000L,
                sizeBytes = wavFile.length(),
                mimeType = "audio/wav",
                format = "WAV",
                sampleRateHz = sampleRate,
                bitDepth = 16,
                bitrateKbps = 1411,
                channels = 2,
                genre = spec.genre,
                folderPath = "/Onda/Pruebas_Estudio",
                filePath = wavFile.absolutePath,
                dateAddedSec = System.currentTimeMillis() / 1000L - (idx * 60),
                lrcUri = Uri.fromFile(lrcFile),
                hasLyrics = true,
                isLossless = true,
                isHiRes = false,
                isDemo = true,
            )
        }
    }

    private fun writeWarmChordWav(file: File, sampleRate: Int, durationSec: Int, freqs: DoubleArray) {
        val numSamples = sampleRate * durationSec
        val numChannels = 2
        val bytesPerSample = 2
        val dataSize = numSamples * numChannels * bytesPerSample
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + dataSize)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1) // PCM
            putShort(numChannels.toShort())
            putInt(sampleRate)
            putInt(sampleRate * numChannels * bytesPerSample)
            putShort((numChannels * bytesPerSample).toShort())
            putShort(16)
            put("data".toByteArray())
            putInt(dataSize)
        }

        FileOutputStream(file).use { out ->
            out.write(header.array())
            val chunkSamples = 4096
            val buf = ByteBuffer.allocate(chunkSamples * numChannels * bytesPerSample)
                .order(ByteOrder.LITTLE_ENDIAN)
            var i = 0
            while (i < numSamples) {
                buf.clear()
                val end = minOf(i + chunkSamples, numSamples)
                for (s in i until end) {
                    val t = s.toDouble() / sampleRate
                    val fadeIn = (t / 0.6).coerceIn(0.0, 1.0)
                    val fadeOut = ((durationSec - t) / 1.0).coerceIn(0.0, 1.0)
                    val barCycle = t % 4.0
                    val pulse = 0.72 + 0.28 * exp(-barCycle * 1.1)
                    var left = 0.0
                    var right = 0.0
                    for (fIdx in freqs.indices) {
                        val f = freqs[fIdx]
                        val detune = if (fIdx % 2 == 0) 0.9985 else 1.0015
                        val tone = sin(2.0 * PI * f * t) + 0.22 * sin(4.0 * PI * f * t)
                        val toneDet = sin(2.0 * PI * (f * detune) * t) + 0.18 * sin(4.0 * PI * f * t)
                        val pan = fIdx.toDouble() / (freqs.size - 1).coerceAtLeast(1)
                        left += tone * (1.0 - pan * 0.45) + toneDet * 0.2
                        right += toneDet * (0.55 + pan * 0.45) + tone * 0.2
                    }
                    // Subtle warm sub-bass pulse so EQ bass slider is clearly audible
                    val sub = 0.35 * sin(2.0 * PI * (freqs[0] / 2.0) * t) * exp(-(t % 2.0) * 1.8)
                    val env = fadeIn * fadeOut * pulse * 0.14
                    val lVal = ((left + sub) * env * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    val rVal = ((right + sub) * env * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    buf.putShort(lVal.toShort())
                    buf.putShort(rVal.toShort())
                }
                out.write(buf.array(), 0, (end - i) * numChannels * bytesPerSample)
                i = end
            }
        }
    }
}
