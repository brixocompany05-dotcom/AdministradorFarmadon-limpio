package com.app.administradorfarmadon.compartido.datos

import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Rutas canónicas de Farmadon (base nueva, sin migración).
 *
 * Modelo limpio:
 * - clientes/{clienteId}          → SOLO identidad del cliente (dueño): dueno, nombre, email, dni.
 * - farmacias/{farmaciaId}        → LA FARMACIA (farmaciaId == clienteId, vínculo 1:1 por uid del dueño,
 *                                    con su campo clienteId adentro): nombreFarmacia, ruc, plan, estado.
 *   - farmacias/{f}/proveedores_maestros → AGENDA GLOBAL de proveedores: UNA identidad fiscal
 *     (nombre, RUC, contacto, teléfono, email, dirección) visible en todas las sedes.
 *   - farmacias/{f}/sucursales/{sucursalId} → LAS TIENDAS, y debajo TODO el operativo de esa sede:
 *     inventario, movimientos, alertasInventario, compras_facturas, proveedores, indices_codigos,
 *     reclamos_proveedores, canjes_proveedores, catalogos, auditoria, auditorias.
 *     La ficha de proveedor de la sede conserva SOLO su estado local: mínimo de pedido, saldo a
 *     favor, facturas, historial de compras y pausa operativa. Nunca se mezcla dinero entre sedes.
 *
 * R1: cada farmacia ve y toca SOLO sus datos; la regla del servidor aísla por farmaciaId.
 */
object FarmadonPaths {

    fun farmacias(db: FirebaseFirestore): CollectionReference =
        db.collection("farmaciapp").document("app").collection("farmacias")

    /** La farmacia. farmaciaId == clienteId (el uid del dueño es el id de su farmacia). */
    fun farmacia(db: FirebaseFirestore, farmaciaId: String): DocumentReference =
        farmacias(db).document(farmaciaId)

    fun suscripciones(db: FirebaseFirestore, farmaciaId: String): CollectionReference =
        farmacia(db, farmaciaId).collection("suscripciones")

    fun usuarios(db: FirebaseFirestore, farmaciaId: String): CollectionReference =
        farmacia(db, farmaciaId).collection("usuarios")

    /** Respaldo aislado de acceso inicial de colaboradores (solo lectura desde BrixoPanel). */
    fun accesosBrixo(db: FirebaseFirestore, farmaciaId: String): CollectionReference =
        farmacia(db, farmaciaId).collection("accesos_brixo")

    fun sucursales(db: FirebaseFirestore, farmaciaId: String): CollectionReference =
        farmacia(db, farmaciaId).collection("sucursales")

    fun sucursal(db: FirebaseFirestore, farmaciaId: String, sucursalId: String): DocumentReference =
        sucursales(db, farmaciaId).document(sucursalId)

    fun inventario(db: FirebaseFirestore, farmaciaId: String, sucursalId: String): CollectionReference =
        sucursal(db, farmaciaId, sucursalId).collection("inventario")

    fun movimientos(db: FirebaseFirestore, farmaciaId: String, sucursalId: String): CollectionReference =
        sucursal(db, farmaciaId, sucursalId).collection("movimientos")

    fun alertasInventario(db: FirebaseFirestore, farmaciaId: String, sucursalId: String): CollectionReference =
        sucursal(db, farmaciaId, sucursalId).collection("alertasInventario")

    fun comprasFacturas(db: FirebaseFirestore, farmaciaId: String, sucursalId: String): CollectionReference =
        sucursal(db, farmaciaId, sucursalId).collection("compras_facturas")

    fun proveedores(db: FirebaseFirestore, farmaciaId: String, sucursalId: String): CollectionReference =
        sucursal(db, farmaciaId, sucursalId).collection("proveedores")

    /**
     * Agenda maestra de proveedores: UNA identidad por farmacia, compartida por todas sus sedes.
     *
     * Documento: farmacias/{f}/proveedores_maestros/{proveedorId}
     * - Identidad compartida: nombre, nombreKey, idFiscal, contacto, teléfono, email y dirección.
     * - `sedes`: mapa {sedeId: {nombre, activo}} para saber dónde se usa y contar "X sedes".
     * - `activo`: false solo cuando la identidad fue archivada para toda la farmacia.
     *
     * El saldo a favor, las facturas y el historial siguen viviendo en la ficha de cada sede.
     */
    fun proveedoresMaestros(db: FirebaseFirestore, farmaciaId: String): CollectionReference =
        farmacia(db, farmaciaId).collection("proveedores_maestros")

    /** Candado único de nombre en TODA la farmacia (misma transacción que la identidad maestra). */
    fun proveedoresMaestrosNombres(db: FirebaseFirestore, farmaciaId: String): CollectionReference =
        farmacia(db, farmaciaId).collection("proveedores_maestros_nombres")

    /** Candado único de RUC/DNI en TODA la farmacia: impide duplicar el mismo proveedor entre sedes. */
    fun proveedoresMaestrosRuc(db: FirebaseFirestore, farmaciaId: String): CollectionReference =
        farmacia(db, farmaciaId).collection("proveedores_maestros_ruc")

    /** Diccionario propio de categorías: UNO por farmacia, compartido entre sus sucursales. */
    fun categorias(db: FirebaseFirestore, farmaciaId: String): CollectionReference =
        farmacia(db, farmaciaId).collection("categorias")

    /**
     * Catálogo maestro de productos: UNA identidad por farmacia, compartida por
     * todas sus sedes.
     *
     * Documento: farmacias/{f}/productos_maestros/{productoMaestroId}
     * - Identidad compartida: nombre, código(s), categoría, principio activo,
     *   laboratorio, forma farmacéutica, concentración, presentaciones, receta.
     * - `sedes`: mapa {sedeId: productoId} con las fichas hijas activas.
     * - `archivadoGlobal`: campo reservado. El archivado global todavía no
     *   tiene flujo de UI; no se debe presentar como una función disponible.
     *
     * El stock, los lotes, el costo de compra, el mínimo, la ubicación y el
     * proveedor siguen viviendo en la ficha de cada sede. El precio de venta se
     * gobierna desde la cédula maestra y se comparte entre las sedes.
     */
    fun productosMaestros(db: FirebaseFirestore, farmaciaId: String): CollectionReference =
        farmacia(db, farmaciaId).collection("productos_maestros")

    fun productoMaestro(
        db: FirebaseFirestore,
        farmaciaId: String,
        productoMaestroId: String
    ): DocumentReference = productosMaestros(db, farmaciaId).document(productoMaestroId)

    /** Candado único de código de barras en TODA la farmacia. */
    fun productosMaestrosCodigos(db: FirebaseFirestore, farmaciaId: String): CollectionReference =
        farmacia(db, farmaciaId).collection("productos_maestros_codigos")

    /** Candado único de identidad (nombre + presentación + laboratorio + dosis). */
    fun productosMaestrosIdentidad(db: FirebaseFirestore, farmaciaId: String): CollectionReference =
        farmacia(db, farmaciaId).collection("productos_maestros_identidad")

    /**
     * Retiros de lote compartidos por toda la farmacia (R25).
     *
     * Documento: farmacias/{f}/retiros_lote/{clave}
     * La clave es producto maestro + lote + vencimiento. Es el Padre; cada
     * ficha de lote de cada sede lleva la marca local para bloquear la venta.
     */
    fun retirosLote(db: FirebaseFirestore, farmaciaId: String): CollectionReference =
        farmacia(db, farmaciaId).collection("retiros_lote")

    fun indicesCodigos(db: FirebaseFirestore, farmaciaId: String, sucursalId: String): CollectionReference =
        sucursal(db, farmaciaId, sucursalId).collection("indices_codigos")

    fun indicesFichas(db: FirebaseFirestore, farmaciaId: String, sucursalId: String): CollectionReference =
        sucursal(db, farmaciaId, sucursalId).collection("indices_fichas")

    /** Demanda perdida anotada desde el mostrador POS (agotados o sin ficha) por sede (R1, R7). */
    fun demandaPerdida(db: FirebaseFirestore, farmaciaId: String, sucursalId: String): CollectionReference =
        sucursal(db, farmaciaId, sucursalId).collection("demanda_perdida")

    /** Marca de mantenimiento de identidad de la sede (una sola, por sede). */
    fun marcaIdentidadSede(db: FirebaseFirestore, farmaciaId: String, sucursalId: String): DocumentReference =
        sucursal(db, farmaciaId, sucursalId).collection("configuracion").document("identidad")

    fun reclamosProveedores(db: FirebaseFirestore, farmaciaId: String, sucursalId: String): CollectionReference =
        sucursal(db, farmaciaId, sucursalId).collection("reclamos_proveedores")

    fun canjesProveedores(db: FirebaseFirestore, farmaciaId: String, sucursalId: String): CollectionReference =
        sucursal(db, farmaciaId, sucursalId).collection("canjes_proveedores")

    fun catalogos(db: FirebaseFirestore, farmaciaId: String, sucursalId: String): CollectionReference =
        sucursal(db, farmaciaId, sucursalId).collection("catalogos")

    fun auditoria(db: FirebaseFirestore, farmaciaId: String, sucursalId: String): CollectionReference =
        sucursal(db, farmaciaId, sucursalId).collection("auditoria")

    fun auditorias(db: FirebaseFirestore, farmaciaId: String, sucursalId: String): CollectionReference =
        sucursal(db, farmaciaId, sucursalId).collection("auditorias")

    /** Órdenes de compra ABIERTAS: ENVIADO, ENTREGA_PARCIAL. Nodo corto en español. */
    fun pedidosAbiertos(db: FirebaseFirestore, farmaciaId: String, sucursalId: String): CollectionReference =
        sucursal(db, farmaciaId, sucursalId).collection("pedidosAbiertos")

    /** Órdenes de compra RESUELTAS: RECIBIDO, CANCELADO, COMPLETADA_AJUSTE. Nodo corto en español. */
    fun pedidosHistorial(db: FirebaseFirestore, farmaciaId: String, sucursalId: String): CollectionReference =
        sucursal(db, farmaciaId, sucursalId).collection("pedidosHistorial")

    /**
     * Registro durable e inmutable de operaciones de compras y facturas (puerta única).
     * Garantiza idempotencia de extremo a extremo en reintentos y fallas de red (R1, R3, R14).
     * Documento: sucursales/{s}/operaciones_compras/{operacionId}
     */
    fun operacionesCompras(db: FirebaseFirestore, farmaciaId: String, sucursalId: String): CollectionReference =
        sucursal(db, farmaciaId, sucursalId).collection("operaciones_compras")

    /**
     * Puntero determinista de la orden de compra viva (ENVIADO o ENTREGA_PARCIAL) por proveedor.
     * Permite que dos terminales que intentan emitir una orden al mismo milisegundo se serialicen
     * mediante runTransaction sobre este documento único (P2).
     * Documento: sucursales/{s}/orden_viva/{claveProveedor}
     */
    fun ordenViva(
        db: FirebaseFirestore,
        farmaciaId: String,
        sucursalId: String,
        proveedorId: String,
        proveedorNombre: String = ""
    ): DocumentReference {
        val docName = com.app.administradorfarmadon.compras.logica.claveOrdenVivaProveedor(proveedorId, proveedorNombre)
        return sucursal(db, farmaciaId, sucursalId).collection("orden_viva").document(docName)
    }

    fun carritoReposicion(db: FirebaseFirestore, farmaciaId: String, sucursalId: String): CollectionReference =
        sucursal(db, farmaciaId, sucursalId).collection("carrito_reposicion")

    /**
     * Reserva única del número de orden de compra por sede: candado en la MISMA transacción que la orden (R-D).
     * Garantiza que dos terminales no puedan emitir órdenes con el mismo número en la misma sucursal.
     * Documento: sucursales/{s}/numeros_orden/{numeroOrden}
     */
    fun numeroOrdenUsado(
        db: FirebaseFirestore,
        farmaciaId: String,
        sucursalId: String,
        numeroOrden: String
    ): DocumentReference =
        sucursal(db, farmaciaId, sucursalId).collection("numeros_orden").document(numeroOrden.trim())

    // ── MÓDULO POS / VENTAS (todo aislado por farmacia + sucursal, R1) ──

    /** Ventas emitidas por la caja de la sucursal. */
    fun ventas(db: FirebaseFirestore, farmaciaId: String, sucursalId: String): CollectionReference =
        sucursal(db, farmaciaId, sucursalId).collection("ventas")

    /** Ventas parqueadas (suspendidas) en vivo; se recuperan desde cualquier terminal de la sede. */
    fun ventasSuspendidas(db: FirebaseFirestore, farmaciaId: String, sucursalId: String): CollectionReference =
        sucursal(db, farmaciaId, sucursalId).collection("ventas_suspendidas")

    /** Turnos de caja (aperturas/cierres). Cada cajero abre, opera y cierra su propio turno. */
    fun cajaSesiones(db: FirebaseFirestore, farmaciaId: String, sucursalId: String): CollectionReference =
        sucursal(db, farmaciaId, sucursalId).collection("caja_sesiones")

    /**
     * Puntero atómico del turno de caja vigente por cajero.
     * Regla de Producto: La caja y el turno son INDIVIDUALES POR CAJERO (R1).
     * Documento: `actual_${cajeroId}` (o `actual` si cajeroId es vacío).
     * Toda venta/devolución/movimiento lo lee DENTRO de su transacción:
     * cajero A + caja A + turno A opera únicamente sobre su propio turno.
     */
    fun estadoCaja(db: FirebaseFirestore, farmaciaId: String, sucursalId: String, cajeroId: String = ""): DocumentReference {
        val idLimpio = cajeroId.trim()
        val docName = if (idLimpio.isNotBlank()) "actual_$idLimpio" else "actual"
        return sucursal(db, farmaciaId, sucursalId).collection("caja_sesiones").document(docName)
    }

    /** Entradas/salidas de dinero de la caja (ventas, devoluciones, ingresos, retiros). */
    fun cajaMovimientos(db: FirebaseFirestore, farmaciaId: String, sucursalId: String): CollectionReference =
        sucursal(db, farmaciaId, sucursalId).collection("caja_movimientos")

    /** Contadores atómicos de series de comprobantes (doc `ventas`: ultimaBoleta/ultimaFactura). */
    fun contadores(db: FirebaseFirestore, farmaciaId: String, sucursalId: String): CollectionReference =
        sucursal(db, farmaciaId, sucursalId).collection("contadores")

    /** Devoluciones de ventas (notas de crédito internas). */
    fun devoluciones(db: FirebaseFirestore, farmaciaId: String, sucursalId: String): CollectionReference =
        sucursal(db, farmaciaId, sucursalId).collection("devoluciones")

    /** Directorio de clientes de la farmacia (a nivel farmacia: compran en cualquier sede). */
    fun clientesDirectorio(db: FirebaseFirestore, farmaciaId: String): CollectionReference =
        farmacia(db, farmaciaId).collection("clientes")

    /** Bandeja e índice fiscal de comprobantes electrónicos (FASE 12). */
    fun facturacionDocumentos(db: FirebaseFirestore, farmaciaId: String): CollectionReference =
        farmacia(db, farmaciaId).collection("facturacion_documentos")

    /** Configuración fiscal a nivel farmacia (emisor, series, credenciales). */
    fun facturacionConfig(db: FirebaseFirestore, farmaciaId: String): CollectionReference =
        farmacia(db, farmaciaId).collection("facturacion_config")

    /** Documento asignador de índices secuenciales de series de sucursales. */
    fun facturacionSeries(db: FirebaseFirestore, farmaciaId: String): DocumentReference =
        facturacionConfig(db, farmaciaId).document("series")

    /** Documento único del emisor fiscal APISUNAT de la farmacia. */
    fun facturacionEmisor(db: FirebaseFirestore, farmaciaId: String): DocumentReference =
        facturacionConfig(db, farmaciaId).document("emisor")

    /** Historial append-only de cambios del emisor (auditoría: qué cambió, quién, cuándo). */
    fun facturacionEmisorHistorial(db: FirebaseFirestore, farmaciaId: String): CollectionReference =
        facturacionConfig(db, farmaciaId).document("emisor").collection("historial")

    /** Configuración fiscal aislada de una sucursal específica (emisor, auditoría propia). */
    fun facturacionConfigSede(db: FirebaseFirestore, farmaciaId: String, sucursalId: String): CollectionReference =
        sucursal(db, farmaciaId, sucursalId).collection("facturacion_config")

    /** Documento del emisor fiscal exclusivo de la sucursal indicada. */
    fun facturacionEmisorSede(db: FirebaseFirestore, farmaciaId: String, sucursalId: String): DocumentReference =
        facturacionConfigSede(db, farmaciaId, sucursalId).document("emisor")

    /** Historial append-only de auditoría fiscal exclusivo de la sucursal indicada. */
    fun facturacionEmisorHistorialSede(
        db: FirebaseFirestore,
        farmaciaId: String,
        sucursalId: String
    ): CollectionReference =
        facturacionEmisorSede(db, farmaciaId, sucursalId).collection("historial")

    /** Tickets de soporte e incidencias de la farmacia dirigidos a BRIXO Central (R1). */
    fun soporteTickets(db: FirebaseFirestore, farmaciaId: String): CollectionReference =
        farmacia(db, farmaciaId).collection("soporte_tickets")

    /** Traslados de mercadería entre sucursales de la misma farmacia (R1, R25). */
    fun traslados(db: FirebaseFirestore, farmaciaId: String): CollectionReference =
        farmacia(db, farmaciaId).collection("traslados")

    /**
     * Mensajes de una conversación de soporte como SUBCOLECCIÓN (contrato oficial).
     * Nada de arrays: cada mensaje es un documento con ID = clientMessageId para
     * idempotencia real (doble clic / reintento / offline no duplican).
     * Los tickets antiguos con campo `mensajes` (array) se siguen leyendo por
     * compatibilidad, pero todo lo nuevo se escribe aquí.
     */
    fun soporteMensajes(db: FirebaseFirestore, farmaciaId: String, ticketId: String): CollectionReference =
        soporteTickets(db, farmaciaId).document(ticketId).collection("mensajes")

    /** Auditoría append-only de acciones sobre el caso (quién cambió qué, cuándo, por qué). */
    fun soporteAuditoria(db: FirebaseFirestore, farmaciaId: String, ticketId: String): CollectionReference =
        soporteTickets(db, farmaciaId).document(ticketId).collection("auditoria")

    // ── Catálogos globales compartidos entre TODOS los clientes ──
    // No son datos de inventario: no tienen farmaciaId ni sucursalId, y jamás
    // mezclan stock, precios, lotes ni ventas. Son diccionarios de vocabulario
    // clínico que cualquier farmacia autenticada puede leer y alimentar.
    // La regla del servidor permite leer a cualquier sesión y crear nombres
    // nuevos; no permite editar ni borrar (la curaduría central va aparte).

    /** Principios activos globales: "Amoxicilina", "Ácido clavulánico", etc. */
    fun principiosActivosGlobales(db: FirebaseFirestore): CollectionReference =
        db.collection("compartido").document("ecosistema").collection("principios_activos")

    /** Categorías globales: "Analgésicos", "Antibióticos", etc. */
    fun categoriasGlobales(db: FirebaseFirestore): CollectionReference =
        db.collection("compartido").document("ecosistema").collection("categorias_globales")

    /** Laboratorios globales: "Genfar", "Medifarma", "Bayer", etc. */
    fun laboratoriosGlobales(db: FirebaseFirestore): CollectionReference =
        db.collection("compartido").document("ecosistema").collection("laboratorios_globales")
}
