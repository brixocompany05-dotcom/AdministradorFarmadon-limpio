package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.PermisosSesion
import com.app.administradorfarmadon.compartido.logica.PuertaDueno

/**
 * Nivel de información/acción que una respuesta del chatbot necesita.
 *
 * No crea permisos nuevos: reutiliza las dos puertas que ya mandan en la app:
 * - el módulo asignado a la persona (`permisosModulos`, el mismo mapa que
 *   decide qué ve en el menú lateral), y
 * - `operar_dinero` vía [PuertaDueno], que ya gobierna costos visibles,
 *   ajustes de stock, edición de productos/precios e historial de caja.
 *
 * El chat jamás es una puerta trasera: si la persona no puede abrir el
 * módulo en el menú, por el chat tampoco lo ve ni lo ejecuta.
 */
enum class CapacidadChatbot {
    /** Datos de inventario ya visibles en la pantalla de Inventario. */
    INVENTARIO,

    /** Costos, márgenes, valor a costo y mutaciones de ficha/stock/lotes. */
    COSTOS,

    /** Pedidos, proveedores, devoluciones/canjes y reclamos (módulo Compras). */
    COMPRAS
}

/** Puerta única del chatbot: clasifica cada acción y consulta la sesión. */
object PermisosChatbot {

    const val MODULO_INVENTARIO = "inventario"
    const val MODULO_COMPRAS = "compras"
    const val MODULO_VENTAS = "ventas"
    const val MODULO_FACTURACION = "facturacion"

    /**
     * Misma resolución que el menú lateral (plan × asignación):
     * `ModulosResueltos.resolver` + `filtrarPorPermisos`, delegada a la
     * puerta de sesión para que nunca haya dos verdades. Con
     * [featuresPlan] en null (plan aún no publicado) no hay pierna de plan.
     */
    fun puedeVerModulo(
        permisos: Map<String, Boolean>,
        esDueno: Boolean,
        inicializado: Boolean,
        codigo: String,
        featuresPlan: Set<String>? = null,
        overrides: Map<String, Boolean> = emptyMap()
    ): Boolean = PermisosSesion.puedeVerModuloCon(
        permisos = permisos,
        esDueno = esDueno,
        inicializado = inicializado,
        codigo = codigo,
        featuresPlan = featuresPlan,
        overrides = overrides
    )

    /** ¿La persona de la sesión puede ver la herramienta [codigo]? */
    fun tieneModulo(codigo: String): Boolean =
        PermisosSesion.puedeVerModulo(codigo)

    /**
     * ¿Puede ver costos y tocar ficha/stock? La puerta canónica de dinero,
     * fail-closed: sin permisos de sesión publicados no hay costos, aunque
     * la etiqueta del rol diga supervisor (el respaldo por rol de la puerta
     * queda para las pantallas previas a cargar la sesión, no para el chat).
     */
    fun puedeCostos(): Boolean =
        PermisosSesion.estaInicializado() &&
            PuertaDueno.puedeOperarDinero(SessionManager.rol)

    /** Capacidad que exige ejecutar la acción [tipo]. */
    fun capacidadParaAccion(tipo: TipoAccionChatbot): CapacidadChatbot = when (tipo) {
        TipoAccionChatbot.ARMAR_PEDIDO,
        TipoAccionChatbot.ASIGNAR_PROVEEDOR,
        TipoAccionChatbot.CREAR_PROVEEDOR,
        TipoAccionChatbot.DEVOLVER_LOTE_PROVEEDOR,
        TipoAccionChatbot.CANJEAR_LOTE,
        TipoAccionChatbot.RESOLVER_RECLAMO_PROVEEDOR -> CapacidadChatbot.COMPRAS

        TipoAccionChatbot.PAUSAR_PRODUCTOS,
        TipoAccionChatbot.UNIFICAR_CATEGORIA,
        TipoAccionChatbot.REACTIVAR_PRODUCTOS,
        TipoAccionChatbot.ACTUALIZAR_MINIMO,
        TipoAccionChatbot.ACTUALIZAR_PRECIO,
        TipoAccionChatbot.AJUSTAR_STOCK,
        TipoAccionChatbot.SACAR_STOCK,
        TipoAccionChatbot.RETENER_LOTE,
        TipoAccionChatbot.LIBERAR_LOTE,
        TipoAccionChatbot.PRIORIZAR_LOTE,
        TipoAccionChatbot.DAR_DE_BAJA_LOTE,
        TipoAccionChatbot.ELIMINAR_LOTE,
        TipoAccionChatbot.CORREGIR_VENCIMIENTO_LOTE,
        TipoAccionChatbot.INGRESAR_SIN_COMPRA,
        TipoAccionChatbot.EDITAR_PRESENTACION -> CapacidadChatbot.COSTOS

        else -> CapacidadChatbot.INVENTARIO
    }

    /** ¿La acción [tipo] está permitida con estas tres capacidades? */
    fun tieneCapacidad(
        tipo: TipoAccionChatbot,
        verInventario: Boolean,
        puedeCostos: Boolean,
        verCompras: Boolean
    ): Boolean = when (capacidadParaAccion(tipo)) {
        CapacidadChatbot.INVENTARIO -> verInventario
        CapacidadChatbot.COSTOS -> verInventario && puedeCostos
        CapacidadChatbot.COMPRAS -> verCompras
    }

    /** ¿La persona de la sesión puede ejecutar la acción [tipo]? */
    fun tieneCapacidadSesion(tipo: TipoAccionChatbot): Boolean = tieneCapacidad(
        tipo = tipo,
        verInventario = tieneModulo(MODULO_INVENTARIO),
        puedeCostos = puedeCostos(),
        verCompras = tieneModulo(MODULO_COMPRAS)
    )

    /** Mensaje humano y breve cuando la capacidad no alcanza. */
    fun mensajeSinPermiso(capacidad: CapacidadChatbot): String = when (capacidad) {
        CapacidadChatbot.INVENTARIO ->
            "Eso no me lo deja ver tu usuario por aquí. Ábrelo en Inventario y lo revisamos juntos."

        CapacidadChatbot.COSTOS ->
            "Eso pide tu permiso de costos y ajustes, y tu usuario no lo trae. Lo que sí puedes ver es el precio de venta y el stock."

        CapacidadChatbot.COMPRAS ->
            "Eso es del módulo de Compras, y tu usuario no lo tiene asignado. Por aquí no lo puedo mostrar ni preparar."
    }
}
