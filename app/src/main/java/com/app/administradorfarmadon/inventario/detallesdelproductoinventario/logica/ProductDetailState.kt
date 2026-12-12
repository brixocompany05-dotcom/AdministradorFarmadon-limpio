package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PrecioCompartido

/**
 * Estado inmutable de la ficha de detalle de producto en inventario.
 * Sigue la regla R6: estado separado de la lógica del ViewModel.
 */
sealed class ProductDetailState {
    object Loading : ProductDetailState()
    data class Success(
        val product: MoldeProductos,
        val isPrivileged: Boolean = true,
        val isDeleted: Boolean = false,
        val precioCompartido: PrecioCompartido = PrecioCompartido(),
        val precioCompartidoError: String? = null,
        val mostrarAlcanceMultisede: Boolean = false,
        val lotesCargando: Boolean = false
    ) : ProductDetailState()
    data class Error(val message: String) : ProductDetailState()
}

/**
 * Aviso de una acción en la ficha que sobrevive al giro (lote9, corrección 1).
 *
 * Vive en el ViewModel, no en la pantalla: girar la tablet no lo borra.
 * La persona lo cierra cuando lo lee; nada se auto-oculta.
 *
 * @param mensaje Texto completo en palabras de persona.
 * @param esError Verdadero si fue un fallo, falso si fue un éxito.
 */
data class AvisoOperacion(
    val mensaje: String,
    val esError: Boolean
)

/**
 * Banderas observables de acciones en curso (lote9, corrección 4).
 *
 * Cada botón mira su bandera y se deshabilita con certeza mientras su
 * acción trabaja. Todo vive en el estado: cero banderas privadas invisibles.
 *
 * @param bloqueoLote Cambio de cuarentena en curso.
 * @param definirPrioritario Elección de lote prioritario en curso.
 * @param devolucion Devolución a proveedor en curso.
 * @param canje Canje de producto en curso.
 * @param correccionVencimiento Corrección de vencimiento en curso.
 * @param correccionCosto Corrección de costo unitario en curso.
 * @param correccionProveedor Corrección de proveedor del lote en curso.
 * @param guardandoObservaciones Guardado de la nota del lote en curso.
 * @param anular Anulación de ingreso en curso.
 * @param guardandoPrecios Guardado de precios en curso.
 * @param guardandoConfig Guardado de configuración en curso.
 * @param eliminando Eliminación definitiva en curso.
 * @param cargandoMasKardex Carga de más historial en curso.
 */
data class OperacionesEnCurso(
    val bloqueoLote: Boolean = false,
    val definirPrioritario: Boolean = false,
    val devolucion: Boolean = false,
    val canje: Boolean = false,
    val correccionVencimiento: Boolean = false,
    val correccionCosto: Boolean = false,
    val correccionProveedor: Boolean = false,
    val guardandoObservaciones: Boolean = false,
    val anular: Boolean = false,
    val entregaMuestra: Boolean = false,
    val bajaRetenido: Boolean = false,
    val guardandoPrecios: Boolean = false,
    val guardandoConfig: Boolean = false,
    val eliminando: Boolean = false,
    val cargandoMasKardex: Boolean = false
) {
    /**
     * Dice si alguna acción trabaja en este momento.
     *
     * @return Verdadero cuando al menos una bandera está encendida.
     */
    fun hayAlgunaEnCurso(): Boolean =
        bloqueoLote || definirPrioritario || devolucion || canje ||
            correccionVencimiento || correccionCosto || correccionProveedor ||
            guardandoObservaciones || anular || entregaMuestra || bajaRetenido ||
            guardandoPrecios || guardandoConfig || eliminando || cargandoMasKardex
}

/**
 * Ayudas puras de la ficha de detalle (lote9, 10 correcciones).
 *
 * Toda decisión pequeña y testeable vive aquí: qué aviso mostrar, si el
 * cartel de borrado es del producto pedido, si el Kardex tiene más páginas,
 * si hay filtros activos y qué textos simples ve la persona. Cero red, cero
 * Firebase: 100% unitarias.
 */
object AyudasDetalleProducto {

    /**
     * Arma el aviso de una acción que sobrevive al giro (corrección 1).
     *
     * El éxito usa el mensaje dado; el fallo se traduce a palabras de
     * persona con su siguiente paso. Nunca sale texto crudo en inglés.
     *
     * @param esExito Verdadero cuando la acción terminó bien.
     * @param mensajeExito Texto de éxito en palabras de persona.
     * @param error Falla tal como llegó (nula si fue éxito).
     * @param accion Qué se intentaba, en infinitivo ("registrar el canje").
     * @return Aviso listo para guardar en el estado.
     */
    fun resolverAvisoResultado(
        esExito: Boolean,
        mensajeExito: String,
        error: Throwable?,
        accion: String
    ): AvisoOperacion =
        if (esExito) {
            AvisoOperacion(mensaje = mensajeExito, esError = false)
        } else {
            AvisoOperacion(
                mensaje = TraductorErroresHumanos.traducir(error, accion).texto(),
                esError = true
            )
        }

    /**
     * Dice si el cartel de borrado pertenece al producto pedido (corrección 2).
     *
     * Evita mostrar el "quién lo borró" de otro producto cuando la persona
     * navega rápido entre fichas.
     *
     * @param infoProductoId Producto al que pertenece la ficha de borrado.
     * @param solicitadoId Producto que la persona pidió ver.
     * @return Verdadero solo cuando ambos coinciden y no están vacíos.
     */
    fun esInfoEliminacionVigente(infoProductoId: String, solicitadoId: String): Boolean =
        infoProductoId.isNotBlank() && infoProductoId == solicitadoId

    /**
     * Traduce un fallo del Kardex a palabras de persona (corrección 3).
     *
     * @param error Falla tal como llegó (puede ser nula).
     * @return Causa simple más su siguiente paso, lista para mostrar.
     */
    fun traducirErrorKardex(error: Throwable?): String =
        TraductorErroresHumanos.traducir(error, "cargar los movimientos del Kardex").texto()

    /**
     * Decide si el Kardex tiene más páginas por traer (corrección 5).
     *
     * Si la nube devolvió la página llena, puede haber más; si vino corta,
     * se llegó al final y no se pide de nuevo.
     *
     * @param recibidos Cuántos movimientos trajo la última página.
     * @param limite Cuántos se pidieron en esa página.
     * @return Verdadero cuando conviene ofrecer "ver más".
     */
    fun resolverHayMasKardex(recibidos: Int, limite: Long): Boolean =
        limite > 0 && recibidos >= limite

    /**
     * Cursor simple del Kardex: la fecha más vieja ya vista (corrección 5).
     *
     * Marca hasta dónde se leyó para pedir la siguiente página sin repetir.
     *
     * @param fechasMs Fechas en milisegundos de lo ya mostrado.
     * @return La menor fecha, o nula si no hay nada.
     */
    fun cursorKardexUltimo(fechasMs: List<Long>): Long? =
        fechasMs.filter { it > 0L }.minOrNull()

    /**
     * Acción en palabras de persona para cargar la ficha (corrección 6).
     *
     * Alimenta al traductor cuando la ficha no abre.
     *
     * @return Texto en infinitivo para el aviso.
     */
    fun accionCargarFicha(): String = "cargar la ficha del producto"

    /**
     * El aviso se queda hasta que la persona lo cierre (corrección 7).
     *
     * Documenta que nada se auto-oculta a los segundos: la persona lee
     * tranquila y cierra con su botón.
     *
     * @return Siempre verdadero.
     */
    fun debePersistirAviso(): Boolean = true

    /**
     * Traduce cualquier falla de la ficha a texto completo (corrección 8).
     *
     * Atajo al dueño único [TraductorErroresHumanos]: cero "Error:" seco y
     * cero mensajes crudos en inglés en la pantalla.
     *
     * @param error Falla tal como llegó (puede ser nula).
     * @param accion Qué se intentaba, en infinitivo.
     * @return Causa simple más su siguiente paso.
     */
    fun traducirFallaDetalle(error: Throwable?, accion: String): String =
        TraductorErroresHumanos.traducir(error, accion).texto()

    /**
     * Texto de carga con contexto de la ficha (corrección 9).
     *
     * La espera dice qué se carga en vez de un círculo mudo.
     *
     * @return Texto listo para mostrar bajo el indicador.
     */
    fun mensajeCargaFicha(): String = "Cargando ficha del producto…"

    /**
     * Dice si el Kardex tiene filtros activos que esconden filas (corrección 10).
     *
     * Cuando la lista filtrada sale vacía pero hay movimientos, se ofrece
     * limpiar filtros en vez de un callejón sin salida.
     *
     * @param filtroTipo Filtro de tipo ("TODOS" es sin filtro).
     * @param filtroPresentacion Filtro de presentación ("TODAS" es sin filtro).
     * @param busqueda Texto buscado (vacío es sin filtro).
     * @return Verdadero cuando algún filtro esconde filas.
     */
    fun hayFiltrosKardexActivos(
        filtroTipo: String,
        filtroPresentacion: String,
        busqueda: String
    ): Boolean =
        filtroTipo != "TODOS" || filtroPresentacion != "TODAS" || busqueda.isNotBlank()

    /**
     * Título simple de la columna de fecha (corrección 10).
     *
     * La persona ve "Fecha y hora", sin tecnicismos de servidor.
     *
     * @return Título listo para la cabecera.
     */
    fun tituloFechaSimple(): String = "Fecha y hora"

    /**
     * Muestra la cantidad exacta con sus decimales, sin recortar nada.
     *
     * Sigue la convención compartida del módulo (igual que el stepper y el
     * formulario de devolución): redondea a dos decimales para limpiar el
     * ruido del cálculo y quita los ceros sobrantes, así 3.0 se ve "3" y
     * 2.50 se ve "2.5". Vive aquí —y no importa al formateador de la UI—
     * para que la lógica siga siendo pura y testeable sin Compose.
     *
     * @param cantidad Cantidad a mostrar.
     * @return Texto exacto listo para la persona.
     */
    fun formatearCantidadExacta(cantidad: Double): String {
        if (!cantidad.isFinite()) return "0"
        val redondeada = kotlin.math.round(cantidad * 100.0) / 100.0
        if (redondeada == kotlin.math.floor(redondeada)) return redondeada.toLong().toString()
        return String.format(java.util.Locale.US, "%.2f", redondeada).trimEnd('0').trimEnd('.')
    }

    /**
     * Arma el aviso de cuarentena con la cantidad honesta (alta de detalle).
     *
     * Dueña única del texto que ven la ficha y el workspace de lotes. Cuando
     * existe la ficha del producto habla en presentaciones reales ("1 tableta
     * en cuarentena", "1 blíster liberado"), nunca en cajas decimales. Sin
     * producto se conserva la cifra exacta para no inventar una presentación.
     *
     * @param cantidadAfectada Unidades congeladas o liberadas (puede traer decimales).
     * @param producto Ficha del producto, si está disponible.
     * @param ponerEnCuarentena Verdadero para congelar, falso para liberar.
     * @return Aviso completo en lenguaje de persona.
     */
    fun mensajeCuarentena(
        cantidadAfectada: Double,
        producto: MoldeProductos? = null,
        ponerEnCuarentena: Boolean
    ): String {
        val cantidadTexto = producto?.let {
            FormatoCantidadInventario.formatear(cantidadAfectada, it)
        } ?: "${formatearCantidadExacta(cantidadAfectada)} unidades"
        val singular = producto != null &&
            FormatoCantidadInventario.esUnaUnidad(cantidadAfectada, producto)
        return if (ponerEnCuarentena) {
            "$cantidadTexto en cuarentena"
        } else {
            if (singular) "$cantidadTexto liberada" else "$cantidadTexto liberadas"
        }
    }

    /**
     * Nombre honesto del responsable de un movimiento del Kardex (alta de detalle).
     *
     * Si el movimiento no trae autor registrado, muestra "Sin registrar":
     * jamás inventa un nombre (F6). Dueña única para que ninguna fila del
     * historial presente un responsable falso.
     *
     * @param usuarioNombre Autor guardado en el movimiento (puede venir vacío).
     * @return Nombre real o "Sin registrar" cuando no hay dato.
     */
    fun nombreResponsableKardex(usuarioNombre: String): String =
        usuarioNombre.ifBlank { "Sin registrar" }
}
