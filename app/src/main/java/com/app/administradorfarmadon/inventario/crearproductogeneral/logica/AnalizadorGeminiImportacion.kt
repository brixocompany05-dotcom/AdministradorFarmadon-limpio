package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/**
 * Respaldo con Gemini para archivos de otros software que lo determinístico
 * no alcanza a entender. Mismo patrón que el Doctor de inventario
 * ([com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnalizadorGeminiProducto]):
 * Firebase AI Logic, JSON estricto y la IA solo **propone** el significado
 * de cada columna — nunca crea productos ni escribe Firestore. La fusión y
 * validación final las hace [ImportacionListaContrato.fusionarPropuestaIa].
 *
 * Solo se envían los encabezados y una muestra breve de filas, truncada:
 * el archivo completo jamás sale del dispositivo por este camino.
 */
object AnalizadorGeminiImportacion {

    private const val TAG = "ImportacionIA"
    private const val MODELO = "gemini-3.5-flash-lite"
    private const val MAX_FILAS_MUESTRA = 12
    private const val MAX_CARACTERES_CELDA = 40
    private const val LIMITE_MS = 20_000L

    /**
     * Pide a Gemini qué campo de Farmadon es cada columna del archivo.
     *
     * @param encabezados Encabezados tal como vinieron en el archivo.
     * @param filasDatos Muestra de filas de datos (se truncan aquí).
     * @return Campo por columna, o null si la IA no respondió usable
     *   (sin red, sin activación, JSON inválido): el llamador sigue con el
     *   mapeo determinístico, nunca se bloquea por la IA.
     */
    suspend fun proponerMapeo(
        encabezados: List<String>,
        filasDatos: List<List<String>>
    ): List<CampoImportacion>? {
        // Carrera REAL contra el reloj: la llamada interna de Firebase no
        // siempre obedece la cancelación, así que corre en un alcance
        // separado y se espera como máximo LIMITE_MS; si gana el reloj, la
        // llamada queda huérfana y su resultado se ignora: jamás bloquea.
        val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val llamado = alcance.async { solicitarPropuesta(encabezados, filasDatos) }
        val ganador = withTimeoutOrNull(LIMITE_MS) { llamado.await() }
        if (ganador == null) {
            llamado.cancel()
            Log.w(TAG, "Gemini tardó más de ${LIMITE_MS / 1000} s; se usa lo determinístico.")
        }
        return ganador
    }

    private suspend fun solicitarPropuesta(
        encabezados: List<String>,
        filasDatos: List<List<String>>
    ): List<CampoImportacion>? {
        try {
            val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = MODELO,
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    temperature = 0.1f
                }
            )
            val prompt = construirPrompt(encabezados, filasDatos)
            val rawText = model.generateContent(prompt).text?.trim().orEmpty()
            if (rawText.isBlank()) {
                Log.w(TAG, "Gemini no devolvió propuesta; se usa lo determinístico.")
                return null
            }
            return parsearPropuesta(rawText, encabezados.size)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Gemini no disponible para interpretar el archivo: ${e.message}")
            return null
        }
    }

    /**
     * Lee el JSON de la IA con mano dura: índices fuera de rango, campos
     * desconocidos o JSON roto se descartan; lo que falta queda NO_USAR.
     *
     * @return Lista del tamaño de [cantidadColumnas], o null si no es JSON usable.
     */
    fun parsearPropuesta(crudo: String, cantidadColumnas: Int): List<CampoImportacion>? {
        if (cantidadColumnas <= 0) return null
        val arreglo = runCatching { JSONObject(crudo).getJSONArray("columnas") }
            .getOrNull() ?: return null
        val resultado = MutableList(cantidadColumnas) { CampoImportacion.NO_USAR }
        var reconocidas = 0
        for (i in 0 until arreglo.length()) {
            val objeto = arreglo.optJSONObject(i) ?: continue
            val indice = objeto.optInt("indice", -1)
            if (indice !in resultado.indices) continue
            val campo = runCatching {
                CampoImportacion.valueOf(objeto.optString("campo").trim().uppercase())
            }.getOrNull() ?: continue
            resultado[indice] = campo
            reconocidas++
        }
        return if (reconocidas > 0) resultado else null
    }

    private fun construirPrompt(encabezados: List<String>, filasDatos: List<List<String>>): String {
        val camposValidos = CampoImportacion.entries.joinToString(", ") { it.name }
        val muestra = filasDatos.take(MAX_FILAS_MUESTRA).joinToString("\n") { fila ->
            fila.joinToString(" | ") { celda ->
                celda.trim().replace("\n", " ").take(MAX_CARACTERES_CELDA)
            }
        }.ifBlank { "(sin filas de datos)" }
        return """
            Eres el intérprete de archivos Excel de otros programas para una farmacia peruana.
            Te doy los encabezados de las columnas (numeradas desde 0) y unas filas de muestra.
            Dime qué campo de Farmadon representa cada columna. Campos válidos: $camposValidos.
            Devuelve SOLO un JSON con esta forma exacta:
            {"columnas":[{"indice":0,"campo":"NOMBRE"}]}
            Reglas: una entrada por columna, en orden; si no estás seguro usa NO_USAR;
            NOMBRE es el nombre del producto; CODIGO es código de barras o interno;
            PRECIO es precio de venta al público (no costo); PRESENTACION es el envase
            con cantidad y unidad juntas («Caja x 20 Tab»); EMPAQUE, CONTENIDO y UNIDAD
            son esas piezas por separado; EXISTENCIA, STOCK y COSTO van como NO_USAR.
            No inventes columnas que no existan.

            ENCABEZADOS:
            ${encabezados.mapIndexed { indice, titulo -> "$indice: $titulo" }.joinToString("\n")}

            FILAS DE MUESTRA:
            $muestra
        """.trimIndent()
    }
}
