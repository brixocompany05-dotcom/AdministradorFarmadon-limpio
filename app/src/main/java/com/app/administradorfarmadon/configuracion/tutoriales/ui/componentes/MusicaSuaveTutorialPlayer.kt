package com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Reproductor de ambiente musical cálido y fresco (0 KB de assets, 100% offline).
 *
 * Usa transmisión continua (`AudioTrack.MODE_STREAM`) con acumuladores de fase continuos:
 * cero bucles estáticos, cero saltos de disco rayado y cero timbre de campanas o cuna.
 * Emite acordes cálidos de piano eléctrico suave en frecuencias medias audibles en tablet (220–587 Hz).
 */
class MusicaSuaveTutorialPlayer {

    companion object {
        private const val TAG = "MusicaTutorial"
        private const val SAMPLE_RATE = 44100
        private const val CHUNK_SAMPLES = 2048
        private const val CHORD_DURATION_SEC = 2.6
        private const val GAIN_MASTER = 0.52
    }

    private var streamJob: Job? = null
    @Volatile
    private var audioTrack: AudioTrack? = null
    @Volatile
    private var volumenNivel: Float = 0.45f
    @Volatile
    private var silenciado: Boolean = false
    @Volatile
    private var reproduciendoActivo: Boolean = false

    /** Actualiza el volumen en tiempo real o aplica silencio sin reiniciar ni cortar la transmisión. */
    fun aplicarVolumen(volumen: Float, mute: Boolean) {
        volumenNivel = volumen.coerceIn(0f, 1f)
        silenciado = mute
        val ganancia = if (silenciado) 0f else volumenNivel
        try {
            audioTrack?.setVolume(ganancia)
        } catch (_: Throwable) {
        }
    }

    /** Inicia la pista ambiental continua sin interferir con ejecuciones previas. */
    fun iniciar(scope: CoroutineScope, volumen: Float = volumenNivel, mute: Boolean = silenciado) {
        aplicarVolumen(volumen, mute)
        if (reproduciendoActivo && streamJob?.isActive == true) return
        reproduciendoActivo = true

        val jobAnterior = streamJob
        streamJob = scope.launch(Dispatchers.Default) {
            try {
                jobAnterior?.cancelAndJoin()
            } catch (_: Throwable) {
            }
            if (!isActive || !reproduciendoActivo) return@launch

            var track: AudioTrack? = null
            try {
                val minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(CHUNK_SAMPLES * 4)

                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                val gananciaInicial = if (silenciado) 0f else volumenNivel
                track.setVolume(gananciaInicial)
                track.play()
                audioTrack = track

                // Progresión fresca estilo Lo-Fi chill (Fmaj7 -> Em7 -> Dm7 -> Cmaj7) en rango medio claro
                val acordes = listOf(
                    doubleArrayOf(220.00, 261.63, 329.63, 440.00), // Am7/F feel cálido
                    doubleArrayOf(246.94, 293.66, 392.00, 493.88), // Em7 / G abierto
                    doubleArrayOf(220.00, 261.63, 349.23, 440.00), // Dm7 cálido
                    doubleArrayOf(196.00, 261.63, 329.63, 392.00)  // Cmaj7 limpio
                )

                val chunk = ShortArray(CHUNK_SAMPLES)
                val samplesPerChord = (SAMPLE_RATE * CHORD_DURATION_SEC).toInt()
                val attackSamples = (SAMPLE_RATE * 0.14).toInt()
                val releaseSamples = (SAMPLE_RATE * 0.35).toInt()

                // Acumuladores de fase continuos por voz: jamás saltan de ángulo ni chasquean
                val fases = DoubleArray(4)
                val fasesSub = DoubleArray(4)
                var indiceMuestra = 0L

                while (isActive && reproduciendoActivo) {
                    for (i in 0 until CHUNK_SAMPLES) {
                        val posEnCiclo = (indiceMuestra % (samplesPerChord * acordes.size)).toInt()
                        val acordeIdx = posEnCiclo / samplesPerChord
                        val posEnAcorde = posEnCiclo % samplesPerChord
                        val freqs = acordes[acordeIdx]

                        // Envolvente suave de teclado cálido (ataque lento de pad, sin golpe seco ni campana)
                        val ataque = if (posEnAcorde < attackSamples) {
                            0.5 * (1.0 - cos(PI * posEnAcorde / attackSamples))
                        } else {
                            1.0
                        }
                        val restante = samplesPerChord - 1 - posEnAcorde
                        val cierre = if (restante < releaseSamples) {
                            0.5 * (1.0 - cos(PI * restante / releaseSamples))
                        } else {
                            1.0
                        }
                        val tAcorde = posEnAcorde.toDouble() / SAMPLE_RATE
                        val sostenidoSuave = 0.55 + 0.45 * exp(-0.85 * tAcorde)
                        val envTotal = ataque * cierre * sostenidoSuave

                        var suma = 0.0
                        val pesos = doubleArrayOf(0.32, 0.28, 0.24, 0.16)
                        for (v in 0 until 4) {
                            val step = 2.0 * PI * freqs[v] / SAMPLE_RATE
                            fases[v] = (fases[v] + step) % (2.0 * PI)
                            fasesSub[v] = (fasesSub[v] + step * 0.5) % (2.0 * PI)
                            // Timbre cálido fundamental + leve cuerpo grave (0% armónicos metálicos)
                            val voz = sin(fases[v]) * 0.84 + sin(fasesSub[v]) * 0.16
                            suma += voz * pesos[v]
                        }

                        val nivel = (suma * envTotal * GAIN_MASTER).coerceIn(-0.92, 0.92)
                        chunk[i] = (nivel * Short.MAX_VALUE).toInt().toShort()
                        indiceMuestra++
                    }

                    val escritos = track.write(chunk, 0, CHUNK_SAMPLES, AudioTrack.WRITE_BLOCKING)
                    if (escritos < 0) break
                }
            } catch (_: CancellationException) {
                // Cancelación normal al pausar o cambiar de tutorial
            } catch (e: Throwable) {
                Log.w(TAG, "Audio no disponible en este entorno: ${e.message}")
            } finally {
                audioTrack = null
                try {
                    track?.apply {
                        setVolume(0f)
                        if (playState == AudioTrack.PLAYSTATE_PLAYING) {
                            pause()
                        }
                        flush()
                        release()
                    }
                } catch (_: Throwable) {
                }
            }
        }
    }

    /** Detiene la transmisión de audio de inmediato sin bloquear la interfaz. */
    fun detener() {
        reproduciendoActivo = false
        val job = streamJob
        streamJob = null
        val track = audioTrack
        audioTrack = null
        try {
            track?.setVolume(0f)
        } catch (_: Throwable) {
        }
        job?.cancel()
    }
}
