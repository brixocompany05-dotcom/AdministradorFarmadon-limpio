package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadLaboratorio
import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques

/**
 * Padre único de las guardas de la ficha de producto nuevo (R25).
 *
 * Cada decisión pequeña que antes vivía suelta en la pantalla o el guardado
 * (¿se puede guardar?, ¿este aviso de código sigue vigente?, ¿qué se limpia
 * al terminar?) vive aquí una sola vez, sin copiar la regla en otro archivo.
 * Todo es puro y sin red ni reloj: se prueba sin Firebase.
 */
object GuardasCrearProducto {

    /** Aviso único cuando un medicamento llega sin laboratorio. */
    const val MENSAJE_LABORATORIO_OBLIGATORIO = "Elige el laboratorio del medicamento"

    /**
     * Dice si el contenido escrito supera el tope lógico de un envase.
     *
     * Un texto vacío o no numérico no cuenta: esos casos ya tienen su propio
     * aviso. Solo atrapa cantidades numéricas desproporcionadas.
     *
     * @param cantidad Contenido tal como lo escribió la persona.
     * @return true si es un número mayor a [CatalogoFarmaceutico.CONTENIDO_ENVASE_MAXIMO].
     */
    fun contenidoSuperaTope(cantidad: String): Boolean {
        val numero = cantidad.trim().replace(',', '.').toDoubleOrNull() ?: return false
        return numero > CatalogoFarmaceutico.CONTENIDO_ENVASE_MAXIMO
    }

    /**
     * Dice si un laboratorio escrito es un nombre real y no un resto de teclas.
     *
     * Pide al menos 2 caracteres y alguna letra o número: "A" o "..." no son un
     * laboratorio y el catálogo global compartido los rechazaría, dejando a la
     * ficha con un nombre que nadie más puede elegir.
     *
     * @param laboratorio Nombre escrito o elegido (con o sin espacios en los bordes).
     * @return true si el nombre puede entrar a la ficha y al catálogo.
     */
    fun laboratorioEsNombreValido(laboratorio: String): Boolean =
        IdentidadLaboratorio.esNombreValido(laboratorio)

    /**
     * Contradicciones entre la forma farmacéutica, el envase, el contenido y la dosis.
     *
     * Solo aplica a medicamentos. Las reglas viven en [CatalogoFarmaceutico];
     * aquí solo se ponen en el campo donde la persona las corrige: un error de
     * forma contra envase o unidad aparece en la forma, y uno de dosis en la concentración.
     *
     * @param esMedicamento true si la ficha es de un medicamento.
     * @param formaFarmaceutica Forma elegida.
     * @param unidadMedida Unidad del contenido del envase.
     * @param concentracionFarmaceutica Dosis completa ("500 mg", "5 mg/mL").
     * @param empaque Envase elegido ("Caja", "Botella", "Tubo"...).
     * @return Errores por campo; vacío cuando no hay contradicción.
     */
    fun erroresDeCoherencia(
        esMedicamento: Boolean,
        formaFarmaceutica: String,
        unidadMedida: String,
        concentracionFarmaceutica: String,
        empaque: String = ""
    ): Map<String, String> = buildMap {
        if (!esMedicamento) return@buildMap
        CatalogoFarmaceutico.errorFormaYEmpaque(formaFarmaceutica, empaque)
            ?.let { put("formaFarmaceutica", it) }
        CatalogoFarmaceutico.errorFormaYUnidad(formaFarmaceutica, unidadMedida)
            ?.let { put("formaFarmaceutica", it) }
        val unidadDosis = CatalogoFarmaceutico.separarDosis(concentracionFarmaceutica).second
        CatalogoFarmaceutico.errorFormaYConcentracion(formaFarmaceutica, unidadDosis)
            ?.let { put("concentracionFarmaceutica", it) }
    }

    /** Mensaje único del tope de contenido, con el número real del tope. */
    fun mensajeContenidoSuperaTope(): String =
        "El contenido no puede pasar de ${CatalogoFarmaceutico.CONTENIDO_ENVASE_MAXIMO.toInt()}. Revisa la cantidad."

    /**
     * Dice si se puede intentar el guardado según en qué punto está la ficha.
     *
     * Solo se guarda desde el reposo o tras un error visible. Mientras la app
     * está guardando, o cuando ya guardó, el intento se ignora: así un doble
     * toque o un "Guardar" repetido jamás crea el producto dos veces.
     *
     * @param estado Punto actual del ciclo de guardado.
     * @return true si corresponde intentar el guardado.
     */
    fun puedeIntentarGuardado(estado: EstadoGuardadoProducto): Boolean =
        estado == EstadoGuardadoProducto.IDLE || estado == EstadoGuardadoProducto.ERROR

    /**
     * Limpia los errores de nombre y código cuando el código queda libre.
     *
     * Cuando la verificación confirma que el código no pertenece a nadie, los
     * errores viejos de "nombre" y "codigoBarras" ya no valen: se retiran para
     * no dejar un error pegado que confunda a la persona. Los demás errores
     * (categoría, envase, etc.) se respetan tal cual.
     *
     * @param errores Mapa actual de errores por campo.
     * @return El mismo mapa sin las llaves "nombre" ni "codigoBarras".
     */
    fun erroresTrasCodigoLibre(errores: Map<String, String>): Map<String, String> =
        errores - "nombre" - "codigoBarras"

    /**
     * Dice si una respuesta de verificación de código sigue vigente.
     *
     * La ficha verifica el código por dos caminos (pistoleo en el nombre y
     * campo de código con pausa). Cada verificación toma un número de turno;
     * si al volver su turno ya no es el actual, su aviso está viejo y se
     * descarta en silencio en vez de pisar lo más nuevo.
     *
     * @param secuenciaRespuesta Turno que tomó la verificación al partir.
     * @param secuenciaActual Turno más reciente pedido por la ficha.
     * @return true solo si la respuesta es la más nueva.
     */
    fun esRespuestaVerificacionVigente(secuenciaRespuesta: Int, secuenciaActual: Int): Boolean =
        secuenciaRespuesta == secuenciaActual

    /**
     * Detecta si el campo de nombre recibió un código de barras de golpe.
     *
     * Un lector o un pegado inserta varios dígitos en una sola entrada; una
     * persona que escribe un nombre numérico los agrega de uno en uno. Así el
     * formulario no borra un nombre escrito a mano por parecer un código.
     *
     * @param nombreNuevo Texto completo que llegó al campo.
     * @param nombreAnterior Texto que tenía el campo antes de este cambio.
     * @return true solo si parece una inserción masiva de 8 a 20 dígitos.
     */
    fun esCodigoBarrasEscaneadoEnNombre(
        nombreNuevo: String,
        nombreAnterior: String
    ): Boolean {
        val nuevo = nombreNuevo.trim()
        val anterior = nombreAnterior.trim()
        if (nuevo.length !in 8..20 || nuevo.any { !it.isDigit() }) return false
        return nuevo.length - anterior.length >= 6
    }

    /**
     * Devuelve el nombre intacto después de un escaneo.
     *
     * La ráfaga de la pistola la detecta el teclado físico y nunca llega a
     * escribirse en el nombre. Una coincidencia entre el último carácter del
     * nombre y el primero del código es casual y jamás debe recortar el nombre.
     *
     * @param nombreActual Nombre escrito por la persona.
     * @param codigoEscaneado Código recibido; no participa en el recorte.
     * @return El mismo nombre, sin cambios.
     */
    fun nombreTrasEscaneo(nombreActual: String, codigoEscaneado: String): String = nombreActual

    /**
     * Devuelve solo el valor numérico de una concentración.
     *
     * La ficha guarda la dosis completa ("500 mg"); el panel derecho edita el
     * valor y conserva la unidad elegida en el selector.
     *
     * @param concentracion Concentración completa de la ficha.
     * @return Valor numérico sin la unidad.
     */
    fun valorConcentracion(concentracion: String): String =
        CatalogoFarmaceutico.separarDosis(concentracion).first

    /**
     * Reemplaza el valor de una concentración conservando su unidad.
     *
     * @param concentracionActual Concentración completa actual ("500 mg").
     * @param valorNuevo Valor numérico nuevo ("50").
     * @return Concentración con la unidad anterior ("50 mg").
     */
    fun concentracionConValor(
        concentracionActual: String,
        valorNuevo: String
    ): String = CatalogoFarmaceutico.unirDosis(
        valorNuevo,
        CatalogoFarmaceutico.separarDosis(concentracionActual).second
    )

    /**
     * Errores de ficha que deben bloquear el guardado antes de tocar la nube.
     *
     * La condición comercial es obligatoria para medicamentos, las unidades
     * contables exigen números enteros y el código de barras debe respetar la
     * longitud del lector. Mensajes y reglas salen de sus dueños únicos
     * ([CatalogoFarmaceutico], [CatalogoEmpaques], [CodigoBarraHelper]).
     *
     * @param esMedicamento true si la ficha es de un medicamento.
     * @param condicionComercial Condición comercial elegida (COMERCIAL o GENERICO).
     * @param codigoBarras Código de barras escrito o escaneado (puede estar vacío).
     * @param laboratorio Laboratorio o fabricante; obligatorio para medicamentos.
     * @param registroSanitario Registro sanitario; obligatorio para medicamentos.
     * @param cantidadContenido Contenido del envase tal como se escribió.
     * @param unidadMedida Unidad del contenido del envase.
     * @return Errores por campo; vacío cuando la ficha puede intentar guardarse.
     */
    fun erroresDeFicha(
        esMedicamento: Boolean,
        condicionComercial: String,
        codigoBarras: String,
        laboratorio: String,
        registroSanitario: String,
        cantidadContenido: String,
        unidadMedida: String = ""
    ): Map<String, String> = buildMap {
        if (esMedicamento && registroSanitario.isBlank()) {
            put("registroSanitario", "Escribe el registro sanitario del medicamento")
        }
        if (esMedicamento && laboratorio.isBlank()) {
            put("laboratorio", MENSAJE_LABORATORIO_OBLIGATORIO)
        } else if (laboratorio.isNotBlank() && !laboratorioEsNombreValido(laboratorio)) {
            put("laboratorio", "Escribe el nombre completo del laboratorio")
        }
        if (contenidoSuperaTope(cantidadContenido)) {
            put("cantidadContenido", mensajeContenidoSuperaTope())
        } else {
            CatalogoEmpaques.errorCantidadYUnidad(cantidadContenido, unidadMedida)?.let {
                put("cantidadContenido", it)
            }
        }
        if (esMedicamento &&
            CatalogoFarmaceutico.normalizarCondicionComercial(condicionComercial).isBlank()
        ) {
            put("condicionComercial", "Elige si el producto es Comercial o Genérico")
        }
        val codigoLimpio = CodigoBarraHelper.limpiar(codigoBarras)
        if (codigoLimpio.isNotBlank()) {
            CodigoBarraHelper.problemaDeLongitud(codigoLimpio)?.let {
                put("codigoBarras", it)
            }
        }
    }

    /**
     * Construye el estado de ficha guardada con éxito.
     *
     * Marca el ciclo como logrado, anota el producto creado y cierra el
     * checklist completo. Además limpia el aviso de categoría parecida: si la
     * persona confirmó crearla y el guardado salió bien, ese aviso ya cumplió
     * y no debe quedar pegado para el siguiente producto.
     *
     * @param base Estado actual de la ficha.
     * @param nuevoId Identificador del producto creado en la nube.
     * @param nombreGuardado Nombre tal como quedó guardado.
     * @param yaExistia true si el borrador ya se había guardado antes.
     * @return Estado en éxito, con advertencia de categoría limpia.
     */
    fun aplicarExitoGuardado(
        base: CrearProductoUiState,
        nuevoId: String,
        nombreGuardado: String,
        yaExistia: Boolean = false
    ): CrearProductoUiState = base.copy(
        estadoGuardado = EstadoGuardadoProducto.EXITO,
        productoGuardadoId = nuevoId,
        productoGuardadoNombre = nombreGuardado,
        productoYaExistia = yaExistia,
        // El checklist se cierra completo: el último paso también ocurrió.
        fasesCompletadas = base.fasesCompletadas + listOfNotNull(base.faseVerificacionActual),
        faseVerificacionActual = null,
        faseFallida = null,
        advertenciaCategoriaPara = null,
        avisoCategoriaParecida = null
    )



    /**
     * Dice si al querer salir hay que avisar que el guardado sigue en curso.
     *
     * Solo durante el guardado: en reposo, éxito o error la salida sigue su
     * camino normal sin avisos de más.
     *
     * @param estado Punto actual del ciclo de guardado.
     * @return true solo mientras se está guardando.
     */
    fun debeAvisarGuardandoEnCurso(estado: EstadoGuardadoProducto): Boolean =
        estado == EstadoGuardadoProducto.GUARDANDO

    /**
     * Aviso breve para quien toca atrás mientras la ficha se está guardando.
     *
     * En lenguaje de persona, sin tecnicismos: pide un momento y promete que
     * la salida sigue sola al terminar.
     *
     * @return Texto listo para mostrar en pantalla.
     */
    fun mensajeGuardandoEnCurso(): String =
        "Guardando un momento… al terminar sales solo."
}
