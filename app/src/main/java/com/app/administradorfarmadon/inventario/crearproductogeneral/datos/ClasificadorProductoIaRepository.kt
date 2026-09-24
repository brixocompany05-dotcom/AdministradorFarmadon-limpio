package com.app.administradorfarmadon.inventario.crearproductogeneral.datos

import android.util.Log
import com.app.administradorfarmadon.BuildConfig
import com.app.administradorfarmadon.compartido.ia.DeepSeekApi
import com.app.administradorfarmadon.compartido.ia.DeepSeekChatRequest
import com.app.administradorfarmadon.compartido.ia.DeepSeekMessage
import com.app.administradorfarmadon.compartido.ia.DeepSeekResponseFormat
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.ReglaCategoriaIa
import com.squareup.moshi.Json
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Sugerencia estructurada devuelta por la IA.
 * La IA solo recibe el nombre del producto y autorellena lo que sabe.
 * Nada inventado: lo que el nombre no dice, queda vacío.
 * Emplea nomenclatura canónica abreviada (ml, L, mg, g, kg, Tab, Cáp, Und).
 */
data class ProductoIaSugerencia(
    val nombreCorregido: String = "",
    val categoriaNombre: String = "",
    val principioActivo: String = "",
    val empaque: String = "",
    val cantidadContenido: String = "", // "500", "1.5", etc. Solo si el nombre lo dice.
    val unidadMedida: String = "",       // "ml", "L", "mg", "g", "kg", "Cáp", "Tab", etc.
    val requiereReceta: Boolean = false,
    val esRefrigerado: Boolean = false,
    val clasificacionControl: String = "VENTA_LIBRE", // "PSICOTROPICO" | "CONTROLADO" | "ANTIBIOTICO" | "VENTA_LIBRE"
    val exitoIa: Boolean = true,
    val motivoFallo: String = ""
) {
    val medidaConcentracion: String
        get() = if (cantidadContenido.isBlank()) "" else if (unidadMedida.isBlank()) cantidadContenido else "$cantidadContenido $unidadMedida".trim()
}

private data class AiProductJsonResponse(
    @field:Json(name = "nombreCorregido") val nombreCorregido: String = "",
    @field:Json(name = "categoriaNombre") val categoriaNombre: String = "",
    @field:Json(name = "principioActivo") val principioActivo: String = "",
    @field:Json(name = "empaque") val empaque: String = "",
    @field:Json(name = "cantidadContenido") val cantidadContenido: String = "",
    @field:Json(name = "unidadMedida") val unidadMedida: String = "",
    @field:Json(name = "requiereReceta") val requiereReceta: Boolean = false,
    @field:Json(name = "esRefrigerado") val esRefrigerado: Boolean = false,
    @field:Json(name = "clasificacionControl") val clasificacionControl: String = "VENTA_LIBRE"
)

object ClasificadorProductoIaRepository {

    private const val TAG = "ClasificadorProductoIA"
    private const val DEEPSEEK_MODEL = "deepseek-chat"
    private const val DEEPSEEK_BASE_URL = "https://api.deepseek.com/v1/"

    /**
     * Causa real en palabras de farmacia, sin jerga técnica.
     * Nunca devuelve nombres de clases ni códigos crudos: la verdad
     * (sin internet, tardó, error de la IA) con el siguiente paso
     * lo pone quien llama ("puedes llenar los campos a mano").
     */
    fun causaHumana(e: Throwable): String {
        if (e is retrofit2.HttpException) return "la IA respondió con error ${e.code()}"
        if (e is java.net.UnknownHostException || e is java.net.ConnectException) {
            return "sin conexión a internet"
        }
        if (e is java.net.SocketTimeoutException) return "la IA tardó demasiado"
        if (e is javax.net.ssl.SSLException) return "la conexión con la IA no es segura"
        val msg = e.message?.trim()
        if (!msg.isNullOrBlank()) return msg
        return "falla no especificada"
    }

    private val moshi: Moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val api: DeepSeekApi by lazy {
        val client = OkHttpClient.Builder()
            .connectTimeout(3500, TimeUnit.MILLISECONDS)
            .readTimeout(4500, TimeUnit.MILLISECONDS)
            .build()

        Retrofit.Builder()
            .baseUrl(DEEPSEEK_BASE_URL)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(DeepSeekApi::class.java)
    }

    suspend fun clasificarProducto(nombreRaw: String): ProductoIaSugerencia {
        val q = nombreRaw.trim()
        if (q.isBlank()) return ProductoIaSugerencia(exitoIa = false, motivoFallo = "Escribe el nombre del producto primero.")

        val apiKey = BuildConfig.DEEPSEEK_API_KEY
        if (apiKey.isBlank()) {
            return ProductoIaSugerencia(exitoIa = false, motivoFallo = "el servicio de IA no está configurado en esta terminal")
        }
        try {
            val systemPrompt = """
                Eres el asistente de catálogo de una farmacia (2026).
                Solo recibes el NOMBRE que el usuario escribió. No conoces listas internas.
                Autorrellena lo que sabes. Nada inventado: lo que el nombre no dice, queda vacío.

                    REGLAS OBLIGATORIAS:
                    1. 'nombreCorregido': Corrige ÚNICAMENTE faltas de ortografía o tipeo del texto exacto ("amoxisilina 500mg" -> "Amoxicilina 500mg", "champu pantene" -> "Shampoo Pantene"). PROHIBIDO agregar presentaciones o palabras no escritas.
                    2. 'categoriaNombre': La categoría correcta y detallada para ESE producto, una sola idea, corta (máx. 40 letras), en español. PROHIBIDO: "General", "Medicamentos", "Productos", "Varios", "Otros" y frases redundantes como "Categoría de...". Si el nombre es ambiguo ("crema") o casero ("vino casero"), responde una categoría honesta y simple ("Cremas", "Caseros") o vacío (""). Jamás inventes una precisión que el nombre no da.
                    3. 'empaque': Detecta el envase que el nombre dice de verdad. Pistas que sí valen: "jarabe" -> "Frasco", "ampolla" -> "Ampolla", "gotas" -> "Gotero", "spray"/"aerosol" -> "Spray", "inhalador" -> "Inhalador", "sobre" -> "Sobre", "sachet" -> "Sachet", "tubo"/"crema"/"pomada"/"gel" -> "Tubo", "pasta dental"/"dentífrico" -> "Tubo", "shampoo"/"champú"/"acondicionador" -> "Botella", "botella" -> "Botella", "lata" -> "Lata", "tira" -> "Tira", "pote" -> "Pote". Si el nombre no dice el envase con claridad (ej: solo "Amoxicilina", "Paracetamol"), vacío (""). PROHIBIDO asumir ("Caja") o adivinar entre dos opciones.
                    4. 'cantidadContenido' y 'unidadMedida': SOLO si el nombre lo dice ("500mg" -> "500" + "mg"; "Botella 1.5L" -> "1.5" + "L"). Lo no escrito queda vacío ("").
                5. Unidades canónicas abreviadas: "ml", "L", "mg", "g", "kg", "mcg", "Tab", "Cáp", "Sob", "Und", "Par", "Dosis", "Got".
                6. 'principioActivo': Solo cuando el producto es medicamento (requiere receta, refrigerado o principio conocido) y estás seguro. Marcas conocidas (solo si estás seguro): "Panadol" -> "Paracetamol", "Advil" -> "Ibuprofeno", "Aspirina" -> "Ácido acetilsalicílico", "Amoxil" -> "Amoxicilina", "Voltaren" -> "Diclofenaco", "Claritin" -> "Loratadina", "Zyrtec" -> "Cetirizina", "Sal de Andrews" -> "Bicarbonato", "Vick Vaporub" -> "Mentol", "Doloflam" -> "Naproxeno". Si no estás seguro o es mostrador, vacío ("").
                7. 'requiereReceta': true solo si el producto lo exige (ej: antibióticos como amoxicilina, controlados, psicotrópicos). Analgésicos de venta libre (paracetamol, ibuprofeno común), vitaminas y todo mostrador -> false. 'esRefrigerado': true solo si exige cadena de frío (2°C-8°C, ej: insulina, algunas vacunas).
                8. 'clasificacionControl': "VENTA_LIBRE", "ANTIBIOTICO", "PSICOTROPICO" o "CONTROLADO".

                Responde ÚNICAMENTE en JSON válido con este formato:
                {
                  "nombreCorregido": "Amoxicilina 500mg",
                  "categoriaNombre": "Antibióticos",
                  "principioActivo": "Amoxicilina",
                  "empaque": "",
                      "cantidadContenido": "500",
                      "unidadMedida": "mg",
                  "requiereReceta": true,
                  "esRefrigerado": false,
                  "clasificacionControl": "ANTIBIOTICO"
                }
            """.trimIndent()

            val request = DeepSeekChatRequest(
                model = DEEPSEEK_MODEL,
                messages = listOf(
                    DeepSeekMessage("system", systemPrompt),
                    DeepSeekMessage("user", "Clasifica este producto para el inventario: \"$q\"")
                ),
                temperature = 0.1,
                responseFormat = DeepSeekResponseFormat("json_object")
            )

            val response = api.createChatCompletion("Bearer $apiKey", request)
            if (!response.isSuccessful) {
                return ProductoIaSugerencia(
                    exitoIa = false,
                    motivoFallo = "la IA respondió con error ${response.code()}"
                )
            }
            val rawContent = response.body()?.choices?.firstOrNull()?.message?.content ?: ""

            val firstBrace = rawContent.indexOf('{')
            val lastBrace = rawContent.lastIndexOf('}')
            val cleanedJson = if (firstBrace != -1 && lastBrace != -1 && lastBrace >= firstBrace) {
                rawContent.substring(firstBrace, lastBrace + 1).trim()
            } else {
                rawContent
                    .removePrefix("```json")
                    .removePrefix("```")
                    .removeSuffix("```")
                    .trim()
            }

            if (cleanedJson.isNotBlank()) {
                val parsed = try {
                    moshi.adapter(AiProductJsonResponse::class.java).fromJson(cleanedJson)
                } catch (e: Exception) {
                    Log.w(TAG, "Respuesta de IA no válida (${e.message}). No se toca nada del formulario.")
                    null
                }
                if (parsed == null) {
                    return ProductoIaSugerencia(exitoIa = false, motivoFallo = "la IA devolvió una respuesta no válida")
                }
                val empaqueValido = if (parsed.empaque.isBlank()) "" else CatalogoEmpaques.normalizarEmpaque(parsed.empaque)
                val categoriaLimpia = CatalogoEmpaques.limpiarCategoria(parsed.categoriaNombre)
                val categoriaFinal = if (ReglaCategoriaIa.esProhibida(categoriaLimpia)) "" else categoriaLimpia
                val unidadValida = if (parsed.unidadMedida.isBlank()) "" else CatalogoEmpaques.normalizarUnidad(parsed.unidadMedida)
                val esControl = parsed.clasificacionControl.uppercase() in listOf("PSICOTROPICO", "CONTROLADO", "ESTUPEFACIENTE", "ANTIBIOTICO")

                return ProductoIaSugerencia(
                    nombreCorregido = parsed.nombreCorregido.trim(),
                    categoriaNombre = categoriaFinal,
                    principioActivo = parsed.principioActivo.trim(),
                    empaque = empaqueValido,
                        cantidadContenido = parsed.cantidadContenido.trim(),
                        unidadMedida = unidadValida,
                        requiereReceta = parsed.requiereReceta || esControl,
                    esRefrigerado = parsed.esRefrigerado,
                    clasificacionControl = parsed.clasificacionControl.uppercase().ifBlank { "VENTA_LIBRE" },
                    exitoIa = true
                )
            }
            return ProductoIaSugerencia(exitoIa = false, motivoFallo = "la IA devolvió una respuesta vacía")
        } catch (e: Exception) {
            Log.w(TAG, "Clasificación IA no disponible (${e.message}). No se toca nada del formulario.")
            return ProductoIaSugerencia(exitoIa = false, motivoFallo = causaHumana(e))
        }
    }
}
