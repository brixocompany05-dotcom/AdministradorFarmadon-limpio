package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica

import android.content.Context
import android.content.res.AssetManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.util.Log
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import java.io.File
import java.util.Locale
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Voz neuronal humana en español para Viora (Piper VITS embebido vía Sherpa-ONNX).
 *
 * Funciona 100 % offline desde el primer instante sin que el usuario tenga que descargar
 * paquetes de voz externos, y usa normalización léxica por categorías Unicode para una
 * lectura fluida y natural.
 */
class VozVioraHelper(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "VioraVozNeuronal").apply { isDaemon = true }
    }
    private val synthExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "VioraSintesisPiper").apply { isDaemon = true }
    }
    private val liberado = AtomicBoolean(false)
    private val generacionActualId = AtomicLong(0L)

    @Volatile
    private var motorNeuronal: OfflineTts? = null

    @Volatile
    private var trackActivo: AudioTrack? = null

    @Volatile
    private var ttsFallback: TextToSpeech? = null

    @Volatile
    private var fallbackListo = false

    @Volatile
    private var pendiente: String? = null

    init {
        executor.execute {
            inicializarMotorNeuronal()
        }
    }

    fun hablar(texto: String, onInicioAudio: (() -> Unit)? = null) {
        if (liberado.get()) {
            onInicioAudio?.invoke()
            return
        }
        val limpio = normalizarParaLecturaHumana(texto)
        if (limpio.isBlank()) {
            onInicioAudio?.invoke()
            return
        }

        val nuevaGeneracion = generacionActualId.incrementAndGet()
        detenerAudioEnCurso()

        executor.execute {
            if (liberado.get() || generacionActualId.get() != nuevaGeneracion) {
                notificarEnMain(onInicioAudio)
                return@execute
            }

            val motor = motorNeuronal ?: inicializarMotorNeuronal()
            if (motor != null) {
                reproducirConVozNeuronal(motor, limpio, nuevaGeneracion, onInicioAudio)
            } else {
                notificarEnMain(onInicioAudio)
                hablarConFallback(limpio)
            }
        }
    }

    private fun notificarEnMain(callback: (() -> Unit)?) {
        if (callback == null) return
        if (Looper.myLooper() == Looper.getMainLooper()) {
            callback()
        } else {
            mainHandler.post(callback)
        }
    }

    fun detener() {
        generacionActualId.incrementAndGet()
        pendiente = null
        detenerAudioEnCurso()
        runCatching { ttsFallback?.stop() }
    }

    fun liberar() {
        liberado.set(true)
        detener()
        executor.execute {
            runCatching { motorNeuronal?.release() }
            motorNeuronal = null
            runCatching {
                ttsFallback?.stop()
                ttsFallback?.shutdown()
            }
            ttsFallback = null
        }
        executor.shutdown()
        synthExecutor.shutdown()
    }

    private fun inicializarMotorNeuronal(): OfflineTts? {
        motorNeuronal?.let { return it }
        if (liberado.get()) return null

        return runCatching {
            val baseLocalDir = asegurarModeloLocal()
            val vitsConfig = OfflineTtsVitsModelConfig(
                model = File(baseLocalDir, "model.onnx").absolutePath,
                tokens = File(baseLocalDir, "tokens.txt").absolutePath,
                dataDir = File(baseLocalDir, ESPEAK_DIR).absolutePath,
                noiseScale = 0.50f,
                noiseScaleW = 0.68f,
                lengthScale = 0.91f
            )
            val modelConfig = OfflineTtsModelConfig(
                vits = vitsConfig,
                numThreads = 4,
                debug = false,
                provider = "cpu"
            )
            val config = OfflineTtsConfig(
                model = modelConfig,
                maxNumSentences = 1,
                silenceScale = 0.24f
            )
            OfflineTts(null, config).also {
                motorNeuronal = it
                Log.i(TAG, "Voz neuronal Piper lista (${it.sampleRate()} Hz)")
            }
        }.onFailure { e ->
            Log.e(TAG, "No se pudo inicializar voz neuronal Piper, usando fallback", e)
            inicializarFallbackSiHaceFalta()
        }.getOrNull()
    }

    private fun reproducirConVozNeuronal(
        motor: OfflineTts,
        texto: String,
        generacionId: Long,
        onInicioAudio: (() -> Unit)?
    ) {
        val sampleRate = motor.sampleRate()
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_FLOAT
        ).coerceAtLeast(sampleRate * 4)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        trackActivo = track
        var inicioNotificado = false
        var totalFramesEscritos = 0L
        runCatching {
            track.play()
            val oraciones = dividirEnOracionesNaturales(texto)
            val colaAudio = ArrayBlockingQueue<FloatArray>(4)
            val finSintesis = FloatArray(0)

            synthExecutor.execute {
                try {
                    for (oracion in oraciones) {
                        if (liberado.get() || generacionActualId.get() != generacionId) break
                        val audio = motor.generate(oracion, 0, 1.0f)
                        if (audio.samples.isNotEmpty() && !liberado.get() && generacionActualId.get() == generacionId) {
                            colaAudio.offer(audio.samples, 5, TimeUnit.SECONDS)
                        }
                    }
                } finally {
                    colaAudio.offer(finSintesis, 2, TimeUnit.SECONDS)
                }
            }

            while (!liberado.get() && generacionActualId.get() == generacionId) {
                val samples = colaAudio.poll(120, TimeUnit.MILLISECONDS) ?: continue
                if (samples === finSintesis) break
                if (samples.isNotEmpty()) {
                    suavizarYLimitar(samples, sampleRate)
                    if (!inicioNotificado) {
                        inicioNotificado = true
                        notificarEnMain(onInicioAudio)
                    }
                    val escritos = track.write(samples, 0, samples.size, AudioTrack.WRITE_BLOCKING)
                    if (escritos > 0) {
                        totalFramesEscritos += escritos
                    }
                }
            }

            // Esperar a que AudioTrack termine de reproducir el último tramo en búfer sin cortarlo
            if (totalFramesEscritos > 0 && !liberado.get() && generacionActualId.get() == generacionId) {
                val esperaMaxMs = ((totalFramesEscritos * 1000L) / sampleRate).coerceAtMost(8000L) + 300L
                val inicioEspera = System.currentTimeMillis()
                while (!liberado.get() && generacionActualId.get() == generacionId) {
                    val reproducidos = track.playbackHeadPosition.toLong() and 0xFFFFFFFFL
                    if (reproducidos >= totalFramesEscritos) break
                    if (System.currentTimeMillis() - inicioEspera >= esperaMaxMs) break
                    Thread.sleep(35)
                }
            }
        }.onFailure { e ->
            Log.w(TAG, "Error reproduciendo audio neuronal: ${e.message}")
        }.also {
            if (!inicioNotificado) {
                notificarEnMain(onInicioAudio)
            }
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
            }
            runCatching { track.release() }
            if (trackActivo === track) {
                trackActivo = null
            }
        }
    }

    /**
     * Evita saturación ("ronquera") y clics entre oraciones aplicando un limitador suave
     * y un desvanecimiento corto de 5 ms al inicio y final de cada bloque.
     */
    private fun suavizarYLimitar(samples: FloatArray, sampleRate: Int) {
        val fadeSamples = (sampleRate * 0.005f).toInt().coerceAtMost(samples.size / 2)
        for (i in samples.indices) {
            var s = samples[i].coerceIn(-0.94f, 0.94f)
            if (fadeSamples > 0) {
                if (i < fadeSamples) {
                    s *= i.toFloat() / fadeSamples
                } else if (i >= samples.size - fadeSamples) {
                    s *= (samples.size - 1 - i).toFloat() / fadeSamples
                }
            }
            samples[i] = s
        }
    }

    /**
     * Divide por oraciones completas (. ! ?) para respetar la entonación y pausas naturales
     * de comas y acentos; solo fragmenta en coma si una oración es muy extensa (> 22 palabras).
     */
    private fun dividirEnOracionesNaturales(texto: String): List<String> {
        val oraciones = texto.split(Regex("(?<=[.!?])\\s+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
        if (oraciones.isEmpty()) return listOf(texto)

        val resultado = mutableListOf<String>()
        for (oracion in oraciones) {
            val palabras = oracion.split(' ')
            if (palabras.size <= 22) {
                resultado += oracion
            } else {
                val sub = oracion.split(Regex("(?<=[:;,])\\s+"))
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                if (sub.size <= 1) {
                    resultado += oracion
                } else {
                    val buf = StringBuilder()
                    for (parte in sub) {
                        if (buf.isEmpty()) {
                            buf.append(parte)
                        } else if (buf.toString().split(' ').size < 8) {
                            buf.append(' ').append(parte)
                        } else {
                            resultado += buf.toString()
                            buf.clear()
                            buf.append(parte)
                        }
                    }
                    if (buf.isNotEmpty()) resultado += buf.toString()
                }
            }
        }
        return resultado
    }

    private fun detenerAudioEnCurso() {
        val track = trackActivo ?: return
        trackActivo = null
        runCatching {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                track.pause()
                track.flush()
            }
        }
    }

    private fun asegurarModeloLocal(): File {
        val baseDir = File(appContext.filesDir, ASSET_DIR)
        val marker = File(baseDir, ".piper_v2")
        val modelFile = File(baseDir, "model.onnx")
        val tokensFile = File(baseDir, "tokens.txt")
        val espeakDir = File(baseDir, ESPEAK_DIR)
        if (marker.exists() && modelFile.exists() && tokensFile.exists() && espeakDir.exists()) {
            return baseDir
        }
        copiarCarpetaAssets(appContext.assets, ASSET_DIR, baseDir)
        marker.parentFile?.mkdirs()
        marker.writeText("ok")
        return baseDir
    }

    private fun copiarCarpetaAssets(assets: AssetManager, rutaAsset: String, destino: File) {
        val hijos = assets.list(rutaAsset) ?: emptyArray()
        if (hijos.isEmpty()) {
            destino.parentFile?.mkdirs()
            assets.open(rutaAsset).use { input ->
                destino.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
        } else {
            destino.mkdirs()
            for (hijo in hijos) {
                copiarCarpetaAssets(assets, "$rutaAsset/$hijo", File(destino, hijo))
            }
        }
    }

    private fun inicializarFallbackSiHaceFalta() {
        if (ttsFallback != null) return
        ttsFallback = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = ttsFallback ?: return@TextToSpeech
                val localePe = Locale.Builder().setLanguage("es").setRegion("PE").build()
                val res = engine.setLanguage(localePe)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.Builder().setLanguage("es").setRegion("ES").build())
                }
                fallbackListo = true
                pendiente?.let {
                    pendiente = null
                    hablarConFallback(it)
                }
            }
        }
    }

    private fun hablarConFallback(texto: String) {
        if (!fallbackListo) {
            pendiente = texto
            inicializarFallbackSiHaceFalta()
            return
        }
        runCatching {
            ttsFallback?.speak(texto, TextToSpeech.QUEUE_FLUSH, null, "viora_${System.currentTimeMillis()}")
        }
    }

    companion object {
        private const val TAG = "VozVioraHelper"
        private const val ASSET_DIR = "viora-tts"
        private const val ESPEAK_DIR = "espeak-ng-data"
        private const val PREFS = "viora_prefs"
        private const val KEY_VOZ_RESPUESTA = "viora_voz_respuesta"
        private const val PUNTUACION_PROSODICA = ".,;:?¿!¡"

        /**
         * Algoritmo léxico general basado en categorías Unicode:
         * - Preserva únicamente letras, dígitos y puntuación prosódica real (pausas/entonación).
         * - Convierte cualquier conector o símbolo no prosódico (guiones bajos, barras, markdown,
         *   emojis, decoradores) en separación natural sin listas fijas de símbolos.
         * - Separa transiciones pegadas (letra↔dígito o minúscula→mayúscula) para lectura fluida.
         */
        internal fun normalizarParaLecturaHumana(texto: String): String {
            if (texto.isBlank()) return ""

            val salida = StringBuilder(texto.length + 16)
            var prevCp = 0
            var prevEsEspacio = true

            var i = 0
            while (i < texto.length) {
                val cp = texto.codePointAt(i)
                val step = Character.charCount(cp)
                val nextCp = if (i + step < texto.length) texto.codePointAt(i + step) else 0

                when {
                    Character.isWhitespace(cp) -> {
                        if (!prevEsEspacio) {
                            salida.append(' ')
                            prevEsEspacio = true
                        }
                    }

                    Character.isLetterOrDigit(cp) -> {
                        val transicionTipo = prevCp != 0 && !prevEsEspacio && (
                            (Character.isLetter(prevCp) && Character.isDigit(cp)) ||
                                (Character.isDigit(prevCp) && Character.isLetter(cp)) ||
                                (Character.isLowerCase(prevCp) && Character.isUpperCase(cp))
                            )
                        if (transicionTipo) {
                            salida.append(' ')
                        }
                        salida.appendCodePoint(cp)
                        prevEsEspacio = false
                    }

                    cp in PUNTUACION_PROSODICA.map { it.code } -> {
                        val esDecimal = (cp == '.'.code || cp == ','.code) &&
                            Character.isDigit(prevCp) && Character.isDigit(nextCp)
                        if (esDecimal) {
                            salida.appendCodePoint(cp)
                        } else if (!prevEsEspacio) {
                            salida.appendCodePoint(cp)
                            salida.append(' ')
                            prevEsEspacio = true
                        }
                    }

                    else -> {
                        if (!prevEsEspacio) {
                            salida.append(' ')
                            prevEsEspacio = true
                        }
                    }
                }

                prevCp = cp
                i += step
            }

            return salida.toString().trim()
        }

        fun estaVozRespuestaActiva(context: Context): Boolean =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_VOZ_RESPUESTA, true)

        fun guardarVozRespuestaActiva(context: Context, activa: Boolean) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_VOZ_RESPUESTA, activa).apply()
        }
    }
}
