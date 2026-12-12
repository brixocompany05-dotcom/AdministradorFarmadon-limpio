package com.app.administradorfarmadon.configuracion.tutoriales.modelo

/**
 * Agrupación visual de las guías dentro del Centro de Tutoriales.
 */
enum class CategoriaTutorial(
    val id: String,
    val titulo: String,
    val orden: Int
) {
    CONFIGURACION(id = "configuracion", titulo = "Configuración", orden = 1),
    PUNTO_VENTA(id = "punto_venta", titulo = "Punto de Venta", orden = 2),
    INVENTARIO(id = "inventario", titulo = "Inventario", orden = 3),
    FACTURACION(id = "facturacion", titulo = "Facturación SUNAT", orden = 4),
    COMPRAS(id = "compras", titulo = "Compras", orden = 5),
    CLIENTES_ANALITICA(id = "clientes_analitica", titulo = "Clientes y reportes", orden = 6)
}

/**
 * Semántica visual para el cuadrante Apple de cada tutorial.
 */
enum class ColorInsigniaTutorial {
    ACENTO,
    INDIGO,
    VERDE,
    TURQUESA,
    PURPURA,
    AMBAR,
    GRAFITO
}

/**
 * Ícono lógico del catálogo de tutoriales.
 */
enum class IconoTutorial {
    SHOPPING_CART,
    KEY,
    CREDIT_CARD,
    SLIDERS,
    PACKAGE,
    LAYERS,
    SHIELD,
    USERS,
    TRUCK,
    BAR_CHART,
    USER_CHECK,
    HELP,
    FILE_TEXT,
    REFRESH_CW
}

/**
 * Escena visual protagonista dibujada en pantalla para explicar el flujo de un vistazo (cero lectura pesada).
 */
enum class EscenaVisualTutorial {
    POS_LISTO,
    APISUNAT,
    METODOS_PAGO,
    IMPRESORA,
    CREAR_PRODUCTO_NORMAL,
    CREAR_MEDICAMENTO,
    LOTES_FEFO,
    LOTE_AJUSTAR_CONTEO,
    LOTE_SACAR_STOCK,
    LOTE_RETENER_UNIDADES,
    LOTE_RETIRAR_LOTE,
    PRODUCTO_PRECIOS_PRESENTACIONES,
    PRODUCTO_KARDEX,
    PRODUCTO_DEMANDA,
    PRODUCTO_AJUSTES,
    COBRAR_POS,
    CAJA_ABRIR_TURNO,
    CAJA_MOVIMIENTOS_CIERRE,
    VENTAS_VER_REIMPRIMIR,
    VENTAS_ANULAR,
    DEVOLUCIONES_REEMBOLSO,
    DEVOLUCIONES_CAMBIO,
    REGLAS_CAJA,
    PERSONAL_ROLES,
    COMPRAS_CREAR_PROVEEDOR,
    COMPRAS_HACER_PEDIDO,
    COMPRAS_RECIBIR_CON_FACTURA,
    COMPRAS_RECIBIR_SIN_FACTURA,
    COMPRAS_RECIBIR_PENDIENTE,
    COMPRAS_APLICAR_SALDO_RECEPCION,
    COMPRAS_HISTORIAL,
    COMPRAS_FACTURAS_PAGAR,
    COMPRAS_FACTURAS_NOTA_CREDITO,
    COMPRAS_FACTURAS_ANULAR,
    COMPRAS_SALDO_FAVOR,
    CLIENTES_DIRECTORIO,
    ANALITICA_PANEL
}

/**
 * Permiso requerido para ver o abrir la acción directa del tutorial.
 */
enum class PermisoTutorialRequerido {
    NINGUNO,
    CONFIGURAR_POS,
    CONFIGURAR_PAGOS,
    CONFIGURAR_FACTURACION,
    GESTIONAR_PERSONAL,
    GESTIONAR_SEDES,
    OPERAR_DINERO
}

/**
 * Clave de evaluación en tiempo real contra el estado real de la sede.
 */
enum class ClaveEstadoTutorial {
    POS_LISTO,
    METODOS_PAGO_LISTOS,
    REGLAS_CAJA_REVISADAS,
    EMISOR_APISUNAT_LISTO,
    IMPRESORA_LISTA,
    PRIMER_PRODUCTO_LISTO,
    EQUIPO_CREADO,
    CAJA_ABIERTA
}

/**
 * Paso ultra-breve y visual (máximo 1 frase corta por paso para cero fatiga).
 *
 * @property titulo Acción directa en 2-4 palabras.
 * @property accionCorta Explicación visual en 1 línea corta.
 * @property etiquetaDonde Lugar exacto donde tocar (`null` si es obvio).
 */
data class PasoTutorial(
    val titulo: String,
    val accionCorta: String,
    val etiquetaDonde: String? = null
)

/**
 * Definición canónica de una guía visual del Centro de Tutoriales.
 */
data class TutorialDefinicion(
    val id: String,
    val titulo: String,
    val subtitulo: String,
    val categoria: CategoriaTutorial,
    val icono: IconoTutorial,
    val colorInsignia: ColorInsigniaTutorial,
    val escenaVisual: EscenaVisualTutorial,
    val familiasPlanRequeridas: Set<String> = emptySet(),
    val ocultarSiSinPermiso: Boolean = false,
    val permisoRequerido: PermisoTutorialRequerido = PermisoTutorialRequerido.NINGUNO,
    val esPasoPuestaEnMarcha: Boolean = false,
    val rutaAccionDirecta: String? = null,
    val textoBotonAccion: String? = null,
    val claveEstadoVivo: ClaveEstadoTutorial? = null,
    val pasos: List<PasoTutorial>
)

/**
 * Permisos efectivos del usuario activo para filtrar guías y botones.
 */
data class PermisosUsuarioTutorial(
    val esDueno: Boolean = false,
    val configurarPos: Boolean = false,
    val configurarPagos: Boolean = false,
    val configurarFacturacion: Boolean = false,
    val gestionarPersonal: Boolean = false,
    val gestionarSedes: Boolean = false,
    val operarDinero: Boolean = false
)

/**
 * Snapshot en vivo del estado real de la farmacia y sede activa.
 */
data class EstadoOperativoFarmacia(
    val nombreSede: String = "",
    val emisorCompleto: Boolean = false,
    val emisorFaltantes: List<String> = emptyList(),
    val metodosPagoActivosCount: Int = 0,
    val posConfigPersonalizado: Boolean = false,
    val impresoraConfigurada: Boolean = false,
    val nombreImpresora: String = "",
    val tieneProductosEnSede: Boolean = false,
    val tieneColaboradoresAdicionales: Boolean = false,
    val cajaAbiertaHoy: Boolean = false,
    val cajaPendienteCierreAnterior: Boolean = false
)

/**
 * Resultado en vivo de un paso de puesta en marcha.
 */
data class EstadoVivoTutorial(
    val completado: Boolean,
    val etiquetaBadge: String,
    val detalleEstado: String
)

/**
 * Tutorial filtrado para el plan y rol actual junto con su estado en vivo.
 */
data class TutorialResuelto(
    val definicion: TutorialDefinicion,
    val estadoVivo: EstadoVivoTutorial? = null,
    val accionDisponible: Boolean = true
) {
    val estaPendiente: Boolean
        get() = estadoVivo != null && !estadoVivo.completado
}

/**
 * Resumen derivado de los tutoriales que forman la puesta en marcha inicial.
 */
data class ResumenPuestaEnMarcha(
    val completados: Int,
    val total: Int,
    val siguienteTutorialId: String?,
    val siguienteTutorialTitulo: String?,
    val mensajeEstado: String
) {
    val todoListo: Boolean get() = total > 0 && completados >= total
    val progresoFraccion: Float
        get() = if (total <= 0) 0f else (completados.toFloat() / total.toFloat()).coerceIn(0f, 1f)
}
