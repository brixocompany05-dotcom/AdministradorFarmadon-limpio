package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadLaboratorio
import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques

/**
 * Padre único de las guardas de la ficha de producto (R25).
 *
 * Cada decisión pequeña que protege el guardado (¿se puede guardar?, ¿este
 * aviso de código sigue vigente?, ¿qué se limpia al terminar?) vive aquí una
 * sola vez, sin copiar la regla en otro archivo. Solo viven aquí las reglas
 * puras: sin red, sin reloj y sin tipos propios de Crear; se prueban sin
 * Firebase. Las decisiones atadas al ciclo de guardado de Crear viven en
 * `GuardasCrearProducto` (crearproductogeneral).
 */
object GuardasFichaProducto {

    /**
     * Nombre listo para guardar: EXACTAMENTE como la persona lo escribió,
     * con los espacios de más colapsados y nada más.
     *
     * No se fuerzan mayúsculas ni se "corrige" nada: la identidad y el
     * buscador ignoran mayúsculas y tildes, así que no hay gemelos por
     * esto, y nadie ve reescrita su marca ("ABC Farma" se queda
     * "ABC Farma"). La usan crear y editar para que una ficha se lea
     * igual en los dos flujos.
     *
     * @param nombre Texto tal como lo escribió la persona.
     * @return El nombre limpio para guardar (vacío si no queda nada).
     */
    fun nombreParaGuardar(nombre: String): String =
        nombre.trim().split("\\s+".toRegex()).filter { it.isNotBlank() }.joinToString(" ")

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
     * forma contra envase o unidad aparece en la forma, y uno de dosis en la
     * concentración.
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
        empaque: String = "",
        permitirParejaHeredada: Boolean = false
    ): Map<String, String> = buildMap {
        if (!esMedicamento) return@buildMap
        if (formaFarmaceutica.isBlank()) return@buildMap
        if (empaque.isNotBlank() && unidadMedida.isNotBlank()) {
            // La pareja exacta manda: evita que "Frasco + Und" pase solo
            // porque "Und" existe para otro envase de la misma forma.
            //
            // Una ficha vieja conserva su pareja ya guardada al editarse: no se
            // la bloquea por una regla nueva. Si la persona cambia envase o
            // unidad, la validación estricta vuelve a aplicar.
            if (!permitirParejaHeredada) {
                CatalogoFarmaceutico.errorFormaEmpaqueYUnidad(
                    formaFarmaceutica,
                    empaque,
                    unidadMedida
                )?.let { put("formaFarmaceutica", it) }
            }
        } else {
            CatalogoFarmaceutico.errorFormaYEmpaque(formaFarmaceutica, empaque)
                ?.let { put("formaFarmaceutica", it) }
            CatalogoFarmaceutico.errorFormaYUnidad(formaFarmaceutica, unidadMedida)
                ?.let { put("formaFarmaceutica", it) }
        }
        val unidadDosis = CatalogoFarmaceutico.separarDosis(concentracionFarmaceutica).second
        CatalogoFarmaceutico.errorFormaYConcentracion(formaFarmaceutica, unidadDosis)
            ?.let { put("concentracionFarmaceutica", it) }
    }

    /** Mensaje único del tope de contenido, con el número real del tope. */
    fun mensajeContenidoSuperaTope(): String =
        "El contenido no puede pasar de ${CatalogoFarmaceutico.CONTENIDO_ENVASE_MAXIMO.toInt()}. Revisa la cantidad."

    /**
     * Errores de ficha que deben bloquear el guardado antes de tocar la nube.
     *
     * El medicamento nace con lo esencial: laboratorio y registro sanitario se
     * completan cuando la persona los tiene a mano y no bloquean el alta. Lo
     * que sí se valida siempre: un laboratorio escrito debe ser un nombre real
     * (no un resto de teclas), el contenido respeta el tope lógico del envase,
     * las unidades contables exigen números enteros y el código de barras debe
     * respetar la longitud del lector. Mensajes y reglas salen de sus dueños
     * únicos ([CatalogoEmpaques], [CodigoBarraHelper]).
     *
     * @param laboratorio Laboratorio o fabricante elegido del catálogo (opcional).
     * @param codigoBarras Código de barras escrito o escaneado (puede estar vacío).
     * @param cantidadContenido Contenido del envase tal como se escribió.
     * @param unidadMedida Unidad del contenido del envase.
     * @return Errores por campo; vacío cuando la ficha puede intentar guardarse.
     */
    fun erroresDeFicha(
        laboratorio: String,
        codigoBarras: String,
        cantidadContenido: String,
        unidadMedida: String = ""
    ): Map<String, String> = buildMap {
        if (laboratorio.isNotBlank() && !laboratorioEsNombreValido(laboratorio)) {
            put("laboratorio", "Escribe el nombre completo del laboratorio")
        }
        if (contenidoSuperaTope(cantidadContenido)) {
            put("cantidadContenido", mensajeContenidoSuperaTope())
        } else {
            CatalogoEmpaques.errorCantidadYUnidad(cantidadContenido, unidadMedida)?.let {
                put("cantidadContenido", it)
            }
        }
        val codigoLimpio = CodigoBarraHelper.limpiar(codigoBarras)
        if (codigoLimpio.isNotBlank()) {
            CodigoBarraHelper.problemaDeLongitud(codigoLimpio)?.let {
                put("codigoBarras", it)
            }
        }
    }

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
}
