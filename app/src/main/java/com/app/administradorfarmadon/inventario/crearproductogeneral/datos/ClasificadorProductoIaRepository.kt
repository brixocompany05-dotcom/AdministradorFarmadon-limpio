package com.app.administradorfarmadon.inventario.crearproductogeneral.datos

import android.util.Log
import com.app.administradorfarmadon.BuildConfig
import com.app.administradorfarmadon.compartido.ia.DeepSeekApi
import com.app.administradorfarmadon.compartido.ia.DeepSeekChatRequest
import com.app.administradorfarmadon.compartido.ia.DeepSeekMessage
import com.app.administradorfarmadon.compartido.ia.DeepSeekResponseFormat
import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.CatalogoCategoriasBase
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.FiltroSugerenciaPresentacion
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
    /**
     * Producto concreto que la ayuda cree que es cuando el nombre es corto o
     * coloquial (ej. "coca" -> "Coca Cola"). Vacío si hay duda real: es una
     * propuesta que la persona confirma, nunca un cambio automático.
     */
    val nombreComercialSugerido: String = "",
    val categoriaNombre: String = "",
    val principioActivo: String = "",
    val empaque: String = "",
    val cantidadContenido: String = "", // "500", "1.5", etc. Solo si el nombre lo dice.
    val unidadMedida: String = "",       // "ml", "L", "mg", "g", "kg", "Cáp", "Tab", etc.
    val requiereReceta: Boolean = false,
    val esRefrigerado: Boolean = false,
    val clasificacionControl: String = "VENTA_LIBRE", // "VENTA_LIBRE" | "RECETA_MEDICA" | "ANTIBIOTICO" | "CONTROLADO" | "PSICOTROPICO" | "ESTUPEFACIENTE"
    val presentacionesSugeridas: List<PresentacionSugeridaIa> = emptyList(),
    val exitoIa: Boolean = true,
    val motivoFallo: String = ""
) {
    val medidaConcentracion: String
        get() = if (cantidadContenido.isBlank()) "" else if (unidadMedida.isBlank()) cantidadContenido else "$cantidadContenido $unidadMedida".trim()
}

private data class AiProductJsonResponse(
    @field:Json(name = "nombreCorregido") val nombreCorregido: String = "",
    @field:Json(name = "nombreComercialSugerido") val nombreComercialSugerido: String = "",
    @field:Json(name = "categoriaNombre") val categoriaNombre: String = "",
    @field:Json(name = "principioActivo") val principioActivo: String = "",
    @field:Json(name = "empaque") val empaque: String = "",
    @field:Json(name = "cantidadContenido") val cantidadContenido: String = "",
    @field:Json(name = "unidadMedida") val unidadMedida: String = "",
    @field:Json(name = "requiereReceta") val requiereReceta: Boolean = false,
    @field:Json(name = "esRefrigerado") val esRefrigerado: Boolean = false,
    @field:Json(name = "clasificacionControl") val clasificacionControl: String = "VENTA_LIBRE",
    @field:Json(name = "presentacionesSugeridas") val presentacionesSugeridas: List<AiPresentacionJsonResponse> = emptyList()
)

private data class AiPresentacionJsonResponse(
    @field:Json(name = "empaque") val empaque: String = "",
    @field:Json(name = "cantidadContenido") val cantidadContenido: String = "",
    @field:Json(name = "unidadMedida") val unidadMedida: String = ""
)

/**
 * Presentación conocida que ofrece la ayuda cuando el nombre no trae presentación.
 *
 * Es una idea opcional del conocimiento general de la ayuda, no un dato del
 * inventario: la persona puede elegirla o seguir llenando a mano sin problema.
 * Solo sobrevive al [FiltroSugerenciaPresentacion] si envase y unidad son del
 * catálogo, combinan entre sí y la cantidad es mayor a cero.
 */
data class PresentacionSugeridaIa(
    val empaque: String = "",
    val cantidadContenido: String = "",
    val unidadMedida: String = ""
) {
    /**
     * Texto corto para mostrar en pantalla (ej: "Botella · 600 ml").
     *
     * @return Presentación legible para la persona.
     */
    fun textoVisible(): String = "$empaque · $cantidadContenido $unidadMedida".trim()
}

object ClasificadorProductoIaRepository {

    private const val TAG = "ClasificadorProductoIA"
    private const val DEEPSEEK_MODEL = "deepseek-chat"
    private const val DEEPSEEK_BASE_URL = "https://api.deepseek.com/v1/"

    /**
     * Tope de categorías que viajan en el prompt: alcanza para reutilizar el
     * vocabulario de la farmacia sin inflar la llamada.
     */
    private const val MAX_CATEGORIAS_EN_PROMPT = 60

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

    /**
     * Pide a la ayuda que reconozca un producto por su nombre.
     *
     * La ayuda no decide nada: devuelve una propuesta que la persona confirma.
     * Para que el catálogo no se llene de categorías hermanas ("Bebidas",
     * "Bebidas gaseosas", "Gaseosas"), recibe las categorías que la farmacia ya
     * usa y [ReglaCategoriaIa.canonica] unifica lo que devuelva.
     *
     * @param nombreRaw Nombre tal como lo escribió la persona.
     * @param categoriasExistentes Nombres de las categorías que la farmacia ya usa.
     * @return Propuesta de la ayuda, o el fallo con su causa en palabras simples.
     */
    suspend fun clasificarProducto(
        nombreRaw: String,
        categoriasExistentes: List<String> = emptyList()
    ): ProductoIaSugerencia {
        val q = nombreRaw.trim()
        if (q.isBlank()) return ProductoIaSugerencia(exitoIa = false, motivoFallo = "Escribe el nombre del producto primero.")

        val apiKey = BuildConfig.DEEPSEEK_API_KEY
        if (apiKey.isBlank()) {
            return ProductoIaSugerencia(exitoIa = false, motivoFallo = "el servicio de IA no está configurado en esta terminal")
        }
        try {
            // La lista viaja como dato, no como orden: la ayuda la lee para
            // reutilizar el vocabulario de esta farmacia antes de inventar uno.
            val listaCategorias = categoriasExistentes
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinctBy { CatalogoEmpaques.llaveCategoria(it) }
                .take(MAX_CATEGORIAS_EN_PROMPT)
            val categoriasTexto = if (listaCategorias.isEmpty()) {
                "(esta farmacia todavía no tiene categorías)"
            } else {
                listaCategorias.joinToString(" · ")
            }

            val systemPrompt = """
                Eres el asistente de catálogo de una farmacia (2026).
                Solo recibes el NOMBRE que el usuario escribió. No conoces listas internas.
                Autorrellena lo que sabes. Nada inventado: lo que el nombre no dice, queda vacío.

                    REGLAS OBLIGATORIAS:
                    1. 'nombreCorregido': Corrige ÚNICAMENTE faltas de ortografía o tipeo del texto exacto ("amoxisilina 500mg" -> "Amoxicilina 500mg", "champu pantene" -> "Shampoo Pantene"). PROHIBIDO agregar presentaciones o palabras no escritas.
                    1b. 'nombreComercialSugerido': Si el nombre es un término corto, coloquial o incompleto de un producto MUY conocido y estás seguro (ej. "coca" -> "Coca Cola", "agua san luis" -> "Agua San Luis", "panadol" -> "Panadol"), escribe el nombre comercial completo. Va SEPARADO de 'nombreCorregido' y es solo una propuesta. Si hay duda real (ej. "crema", "vino casero"), vacío (""). PROHIBIDO inventar marcas o completar nombres que no conoces.
                    2. 'categoriaNombre': La categoría de la góndola a la que pertenece ESE producto, elegida de las FAMILIAS BASE de abajo cuando encaje: una sola idea, en plural, sin adjetivos ni subtipos. Coca Cola, Pepsi, Fanta, Sprite, Inca Kola y cualquier gaseosa van SIEMPRE en "Gaseosas"; el agua, los jugos y los rehidratantes van en "Bebidas"; un paracetamol va en "Analgésicos". Si la farmacia ya usa una categoría que encaja (lista de abajo), escribe ESE NOMBRE EXACTO con su misma tilde y plural: jamás inventes una variante de una que ya existe. PROHIBIDO: "General", "Medicamentos", "Productos", "Varios", "Otros" y frases redundantes como "Categoría de...". Si el nombre es ambiguo ("crema") o casero ("vino casero"), responde una categoría honesta y simple ("Cremas", "Caseros") o vacío (""). Jamás inventes una precisión que el nombre no da.
                    3. 'empaque': Detecta el envase que el nombre dice de verdad. Pistas que sí valen: "jarabe" -> "Frasco", "ampolla" -> "Ampolla", "gotas" -> "Gotero", "spray"/"aerosol" -> "Spray", "inhalador" -> "Inhalador", "sobre" -> "Sobre", "sachet" -> "Sachet", "tubo"/"crema"/"pomada"/"gel" -> "Tubo", "pasta dental"/"dentífrico" -> "Tubo", "shampoo"/"champú"/"acondicionador" -> "Botella", "botella" -> "Botella", "lata" -> "Lata", "tira" -> "Tira", "pote" -> "Pote". Si el nombre no dice el envase con claridad (ej: solo "Amoxicilina", "Paracetamol"), vacío (""). PROHIBIDO asumir ("Caja") o adivinar entre dos opciones.
                    4. 'cantidadContenido' y 'unidadMedida': SOLO si el nombre lo dice ("500mg" -> "500" + "mg"; "Botella 1.5L" -> "1.5" + "L"). Lo no escrito queda vacío ("").
                5. Unidades canónicas abreviadas: "ml", "L", "mg", "g", "kg", "mcg", "Tab", "Cáp", "Sob", "Und", "Par", "Dosis", "Got".
                6. 'principioActivo': Solo cuando el producto es medicamento (requiere receta, refrigerado o principio conocido) y estás seguro. Marcas conocidas (solo si estás seguro): "Panadol" -> "Paracetamol", "Advil" -> "Ibuprofeno", "Aspirina" -> "Ácido acetilsalicílico", "Amoxil" -> "Amoxicilina", "Voltaren" -> "Diclofenaco", "Claritin" -> "Loratadina", "Zyrtec" -> "Cetirizina", "Sal de Andrews" -> "Bicarbonato", "Vick Vaporub" -> "Mentol", "Doloflam" -> "Naproxeno". Si no estás seguro o es mostrador, vacío ("").
                7. 'requiereReceta': true solo si el producto lo exige (ej: antibióticos como amoxicilina, controlados, psicotrópicos). Analgésicos de venta libre (paracetamol, ibuprofeno común), vitaminas y todo mostrador -> false. 'esRefrigerado': true solo si exige cadena de frío (2°C-8°C, ej: insulina, algunas vacunas).
                8. 'clasificacionControl': "VENTA_LIBRE", "RECETA_MEDICA", "ANTIBIOTICO", "PSICOTROPICO", "CONTROLADO" o "ESTUPEFACIENTE".
                9. 'presentacionesSugeridas': SOLO cuando el nombre NO trae presentación (sin cantidad, unidad ni envase claro, ej: solo "Coca Cola") Y conoces con seguridad las presentaciones estándar de ese producto (ej: "Botella" + "600" + "ml", "Botella" + "1.5" + "L"). Máximo ${FiltroSugerenciaPresentacion.MAX_SUGERENCIAS}, las más comunes. Si en 'nombreComercialSugerido' interpretaste un producto conocido, ofrece sus presentaciones estándar. Si el nombre ya trae presentación, si dudas, o si no es un producto con presentaciones estándar -> lista vacía ([]). PROHIBIDO inventar presentaciones que no conoces con seguridad.

                FAMILIAS BASE (mismos nombres para la misma familia, siempre):
                ${CatalogoCategoriasBase.textoParaAyuda()}

                CATEGORÍAS QUE ESTA FARMACIA YA USA (si una encaja, escribe su nombre exacto):
                $categoriasTexto

                Responde ÚNICAMENTE en JSON válido con este formato:
                {
                  "nombreCorregido": "Amoxicilina 500mg",
                  "nombreComercialSugerido": "",
                  "categoriaNombre": "Antibióticos",
                  "principioActivo": "Amoxicilina",
                  "empaque": "",
                      "cantidadContenido": "500",
                      "unidadMedida": "mg",
                  "requiereReceta": true,
                  "esRefrigerado": false,
                  "clasificacionControl": "ANTIBIOTICO",
                  "presentacionesSugeridas": []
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
                // Coherencia con el catálogo de esta farmacia: si ya existe una
                // categoría que dice lo mismo, manda esa y no se estrena una variante.
                val categoriaFinal = if (ReglaCategoriaIa.esProhibida(categoriaLimpia)) {
                    ""
                } else {
                    ReglaCategoriaIa.canonica(categoriaLimpia, listaCategorias)
                }
                val unidadValida = if (parsed.unidadMedida.isBlank()) "" else CatalogoEmpaques.normalizarUnidad(parsed.unidadMedida)
                val esControl = parsed.clasificacionControl.uppercase() in listOf("PSICOTROPICO", "CONTROLADO", "ESTUPEFACIENTE", "ANTIBIOTICO", "RECETA_MEDICA")
                val presentacionesFiltradas = FiltroSugerenciaPresentacion.filtrar(
                    parsed.presentacionesSugeridas.map {
                        PresentacionSugeridaIa(
                            empaque = it.empaque.trim(),
                            cantidadContenido = it.cantidadContenido.trim(),
                            unidadMedida = it.unidadMedida.trim()
                        )
                    }
                )

                return ProductoIaSugerencia(
                    nombreCorregido = parsed.nombreCorregido.trim(),
                    nombreComercialSugerido = parsed.nombreComercialSugerido.trim(),
                    categoriaNombre = categoriaFinal,
                    principioActivo = parsed.principioActivo.trim(),
                    empaque = empaqueValido,
                        cantidadContenido = parsed.cantidadContenido.trim(),
                        unidadMedida = unidadValida,
                        requiereReceta = parsed.requiereReceta || esControl,
                    esRefrigerado = parsed.esRefrigerado,
                    clasificacionControl = parsed.clasificacionControl.uppercase().ifBlank { "VENTA_LIBRE" },
                    presentacionesSugeridas = presentacionesFiltradas,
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
