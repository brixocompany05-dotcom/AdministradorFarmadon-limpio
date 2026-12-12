package com.app.administradorfarmadon.inventario.compartido.modelo

import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.inventario.compartido.logica.ProveedorContrato
import java.util.Locale

/**
 * Movimiento del saldo a favor con un proveedor (dinero que el proveedor nos debe,
 * nacido de anulaciones con pagos o notas de crédito). Historial append-only: jamás se edita ni se borra.
 */
data class MovimientoSaldoProveedor(
    val id: String = "",
    val creditoId: String = "",
    val tipo: String = "", // "SALDO_A_FAVOR_ANULACION" | "SALDO_A_FAVOR_NOTA_CREDITO" | "SALDO_USADO_RECEPCION" | "USO_SALDO_A_FAVOR" | "REEMBOLSO_SALDO_A_FAVOR"
    val monto: Double = 0.0,
    val facturaId: String = "",
    val facturaNumero: String = "",
    val facturaOrigen: String = "",
    val motivo: String = "",
    val documento: String = "",
    val notaCreditoId: String = "",
    val numeroDocumento: String = "",
    val origenNota: String = "",
    val fechaLegible: String = "",
    val fechaMs: Long = 0L,
    val usuarioNombre: String = "",
    val usuarioEmail: String = ""
)

/**
 * Entrada del historial de estados de un proveedor (una baja o una reactivación).
 *
 * Historial append-only (F4): cada entrada nace en su transacción y jamás se edita ni
 * se borra, de modo que "quién archivó y cuándo" sobrevive a reactivaciones y a nuevas
 * bajas. El contrato que la escribe es [com.app.administradorfarmadon.inventario.compartido.logica.ProveedorContrato].
 *
 * @param accion Qué ocurrió ("ARCHIVADO" o "REACTIVADO").
 * @param usuarioEmail Quién lo hizo (vacío en registros antiguos sin responsable).
 * @param fechaMs Momento del cambio (reloj oficial del servidor, en milisegundos).
 * @param modo Decisión tomada sobre los productos ("CONSERVAR", "TRANSFERIR", "DESVINCULAR");
 *             vacío en una reactivación o en registros antiguos.
 * @param destinoId Proveedor que recibió los productos cuando la decisión fue transferir.
 */
data class EntradaHistorialEstadoProveedor(
    val accion: String = "",
    val usuarioEmail: String = "",
    val fechaMs: Long = 0L,
    val modo: String = "",
    val destinoId: String = ""
)

data class CreditoDisponibleNota(
    val creditoId: String,
    val notaCreditoId: String = "",
    val numeroDocumento: String,
    val facturaOrigen: String,
    val montoOriginal: Double,
    val montoDisponible: Double,
    val fechaLegible: String,
    val usuarioNombre: String
)

data class Proveedor(
    val id: String = "",
    val nombre: String = "",
    val idFiscal: String = "",
    val contacto: String = "",
    val telefono: String = "",
    val email: String = "",
    val direccion: String = "",
    val montoMinimoPedido: Double = 0.0,
    // ── SALDO A FAVOR (el proveedor nos debe esta plata; nace de anulaciones con pagos o NCs) ──
    val saldoAFavor: Double = 0.0,
    val historialSaldoAFavor: List<MovimientoSaldoProveedor> = emptyList(),
    // ── ARCHIVO (desactivado): oculto de pedidos y listas, historia intacta.
    // Documento sin campo "activo" = activo (sin migración).
    val activo: Boolean = true,
    val desactivadoElMs: Long = 0L,
    val desactivadoPorEmail: String = "",
    // ── HISTORIAL DE ESTADOS (F4): cada baja y cada reactivación con su responsable. ──
    val historialEstado: List<EntradaHistorialEstadoProveedor> = emptyList(),
    // ── AGENDA GLOBAL POR FARMACIA (R25) ──
    /**
     * Cuántas sedes de la farmacia tienen esta identidad activa.
     *
     * 1 = solo se conoce en esta sede. Mayor que 1 = la misma ficha madre se
     * comparte en varias sedes, sin mezclar saldo, facturas ni historial.
     */
    val sedesCompartidas: Int = 1,
    /**
     * true cuando la identidad llega de la agenda global y esta sede todavía
     * no tiene su ficha local. Se muestra para poder usarla aquí; al primer
     * pedido nace su ficha local con saldo e historial propios.
     */
    val soloEnAgenda: Boolean = false,
    /**
     * true cuando la identidad fue archivada para toda la farmacia.
     *
     * La ficha local puede seguir activa por compatibilidad, pero la verdad
     * global manda: un proveedor archivado globalmente no admite pedidos en
     * ninguna sede.
     */
    val archivadoGlobal: Boolean = false
) {
    /**
     * Calcula el saldo disponible por cada nota de crédito individual (R1, R3, R14).
     * Cada nota mantiene su propio crédito disponible restando sus consumos y reembolsos.
     * Créditos históricos sin nota identificada se muestran como "Crédito anterior".
     */
    fun calcularCreditosDisponibles(): List<CreditoDisponibleNota> {
        val notas = historialSaldoAFavor.filter {
            it.tipo == "SALDO_A_FAVOR_NOTA_CREDITO" && it.monto > 0.0
        }
        // Índice por factura para atribuir ajustes viejos que no traen creditoId.
        val notasPorFactura = notas
            .filter { it.facturaId.isNotBlank() }
            .groupBy { it.facturaId.trim().lowercase() }
        val idsNotas = notas.map { it.creditoId.ifBlank { it.id }.trim().lowercase() }.toSet()

        val consumosPorCredito = mutableMapOf<String, Double>()
        var consumosSinOrigen = 0.0

        for (mov in historialSaldoAFavor) {
            val esEgreso = mov.tipo == "SALDO_USADO_RECEPCION" ||
                    mov.tipo == "USO_SALDO_A_FAVOR" ||
                    mov.tipo == "USO_CREDITO_FACTURA" ||
                    mov.tipo == "REEMBOLSO_SALDO_A_FAVOR" ||
                    mov.tipo == "REEMBOLSO_CREDITO" ||
                    mov.tipo == "SALDO_COBRADO_EFECTIVO" ||
                    mov.tipo == "COBRO_EFECTIVO" ||
                    mov.tipo == "SALDO_DECLARADO_PERDIDO" ||
                    mov.tipo == "PERDIDA" ||
                    mov.tipo == "RECONCILIACION_SALDO_A_FAVOR" ||
                    // Un movimiento negativo SIEMPRE reduce el crédito, sin
                    // importar cómo se llame: ocultarlo inflaría el saldo.
                    mov.monto < 0.0
            if (!esEgreso) continue
            // Los egresos restan aunque el registro venga con signo negativo
            // (ajuste de reconciliación); nunca se suman.
            val montoConsumo = kotlin.math.abs(mov.monto)
            var cId = mov.creditoId.ifBlank { mov.notaCreditoId }.trim().lowercase()
            if (cId.isBlank() || cId !in idsNotas) {
                // Atribución segura: solo si esa factura tiene UNA sola nota.
                val candidatos = notasPorFactura[mov.facturaId.trim().lowercase()].orEmpty()
                if (candidatos.size == 1) {
                    cId = candidatos.first().creditoId
                        .ifBlank { candidatos.first().id }
                        .trim()
                        .lowercase()
                }
            }
            if (cId.isNotBlank()) {
                consumosPorCredito[cId] = (consumosPorCredito[cId] ?: 0.0) + montoConsumo
            } else {
                consumosSinOrigen += montoConsumo
            }
        }

        val resultado = mutableListOf<CreditoDisponibleNota>()

        // 1. Créditos identificados por cada nota formal
        for (nota in notas) {
            val cIdNorm = nota.creditoId.ifBlank { nota.id }.trim().lowercase()
            val consumido = consumosPorCredito[cIdNorm] ?: 0.0
            val disponible = (nota.monto - consumido).coerceAtLeast(0.0)
            if (disponible > 0.001) {
                resultado.add(
                    CreditoDisponibleNota(
                        creditoId = nota.creditoId.ifBlank { nota.id },
                        notaCreditoId = nota.notaCreditoId.ifBlank { nota.documento },
                        numeroDocumento = nota.numeroDocumento.ifBlank { nota.origenNota }.ifBlank { nota.documento }.ifBlank { "NC sin número" },
                        facturaOrigen = nota.facturaOrigen.ifBlank { nota.facturaNumero }.ifBlank { nota.facturaId },
                        montoOriginal = nota.monto,
                        montoDisponible = MonedaHelper.redondearMoneda(disponible),
                        fechaLegible = nota.fechaLegible,
                        usuarioNombre = nota.usuarioNombre
                    )
                )
            }
        }

        // 2. Créditos históricos sin origen identificado (ej: anulación anterior)
        val ingresosSinOrigen = historialSaldoAFavor
            .filter { it.tipo != "SALDO_A_FAVOR_NOTA_CREDITO" && (it.tipo.startsWith("SALDO_A_FAVOR") || it.tipo.contains("INGRESO")) }
        val totalIngresosSinOrigen = ingresosSinOrigen.sumOf { it.monto }
        val consumosCreditoAnterior = consumosPorCredito.filter {
            it.key == "credito_anterior" || it.key == "credito anterior" || it.key.startsWith("anulacion-")
        }.values.sum()
        val consumosHistoricos = consumosSinOrigen + consumosCreditoAnterior
        val disponibleSinOrigen = (totalIngresosSinOrigen - consumosHistoricos).coerceAtLeast(0.0)
        if (disponibleSinOrigen > 0.001) {
            resultado.add(
                CreditoDisponibleNota(
                    creditoId = "CREDITO_ANTERIOR",
                    numeroDocumento = "Crédito anterior",
                    facturaOrigen = ingresosSinOrigen.firstOrNull()?.facturaNumero.orEmpty(),
                    montoOriginal = MonedaHelper.redondearMoneda(totalIngresosSinOrigen),
                    montoDisponible = MonedaHelper.redondearMoneda(disponibleSinOrigen),
                    fechaLegible = ingresosSinOrigen.firstOrNull()?.fechaLegible.orEmpty(),
                    usuarioNombre = ingresosSinOrigen.firstOrNull()?.usuarioNombre.orEmpty()
                )
            )
        }

        // Recorte de seguridad (R1, R3, R14): la suma de créditos disponibles por desglose
        // nunca puede prometer más dinero del saldo a favor real confirmado del proveedor.
        val saldoLimite = if (saldoAFavor > 0.0001) {
            saldoAFavor
        } else if (id.isBlank() && nombre.isBlank()) {
            val totalEgresos = consumosPorCredito.values.sum() + consumosSinOrigen
            val totalIngresos = notas.sumOf { it.monto } + totalIngresosSinOrigen
            (totalIngresos - totalEgresos).coerceAtLeast(0.0)
        } else {
            saldoAFavor
        }

        if (saldoLimite <= 0.0001) {
            return emptyList()
        }

        val totalDisponible = resultado.sumOf { it.montoDisponible }
        if (totalDisponible > saldoLimite) {
            var exceso = MonedaHelper.redondearMoneda(totalDisponible - saldoLimite)
            val filtrado = mutableListOf<CreditoDisponibleNota>()
            for (item in resultado) {
                if (exceso > 0.0001) {
                    val aDescontar = minOf(item.montoDisponible, exceso)
                    val nuevoDisponible = MonedaHelper.redondearMoneda(item.montoDisponible - aDescontar)
                    exceso = MonedaHelper.redondearMoneda(exceso - aDescontar)
                    if (nuevoDisponible > 0.001) {
                        filtrado.add(item.copy(montoDisponible = nuevoDisponible))
                    }
                } else {
                    filtrado.add(item)
                }
            }
            return filtrado
        }

        return resultado
    }
}

/**
 * Devuelve de forma canónica el proveedor que ya posee esa razón social o nombre comercial.
 *
 * Usa la misma [ProveedorContrato.llaveNombre] que el candado global de Firestore para
 * detectar colisiones por mayúsculas, espacios repetidos o barras (`/`).
 *
 * @param nombre Nombre escrito por la persona, con o sin espacios.
 * @param idActual Id del proveedor que se está editando, o null al crear uno nuevo.
 * @param existentes Proveedores ya registrados.
 * @return El proveedor existente dueño de ese nombre, o null si está disponible.
 */
fun proveedorConNombre(
    nombre: String,
    idActual: String?,
    existentes: List<Proveedor>
): Proveedor? {
    val llave = ProveedorContrato.llaveNombre(nombre)
    if (llave.isBlank()) return null
    return existentes.firstOrNull {
        it.id != idActual && ProveedorContrato.llaveNombre(it.nombre) == llave
    }
}

/**
 * Valida de forma canónica si ya existe otro proveedor con el mismo nombre (SSOT R25).
 *
 * @param nombre Nombre escrito por la persona, con o sin espacios.
 * @param idActual Id del proveedor que se está editando, o null al crear uno nuevo.
 * @param existentes Proveedores ya registrados.
 * @return true si el nombre ya pertenece a otro proveedor.
 */
fun esNombreDuplicadoProveedor(
    nombre: String,
    idActual: String?,
    existentes: List<Proveedor>
): Boolean = proveedorConNombre(nombre, idActual, existentes) != null

/**
 * Devuelve de forma canónica el proveedor que ya usa ese documento fiscal (RUC/DNI).
 *
 * Es la ÚNICA pieza que responde "¿este documento ya está ocupado?" sobre la lista
 * local: el formulario la consulta para avisar a la persona ANTES de guardar, con
 * el nombre de quien lo registró. La escritura en Firebase vuelve a validarlo dentro
 * de su transacción, que es quien decide si dos tablets llegan a la vez (R25, F1).
 *
 * @param idFiscal Documento fiscal escrito, con o sin espacios.
 * @param idActual Id del proveedor que se está editando, o null al crear uno nuevo.
 * @param existentes Proveedores ya registrados.
 * @return El proveedor que ya posee ese documento, o null si el documento está libre.
 */
fun proveedorConDocumentoFiscal(
    idFiscal: String,
    idActual: String?,
    existentes: List<Proveedor>
): Proveedor? {
    val limpio = idFiscal.trim()
    if (limpio.isEmpty()) return null
    return existentes.firstOrNull { it.id != idActual && it.idFiscal.trim() == limpio }
}

/**
 * Normaliza un número telefónico de proveedor conservando solo dígitos
 * y retirando el prefijo `+51` cuando viene acompañado de los 9 dígitos locales.
 *
 * @param telefono Número ingresado por el usuario.
 * @return Secuencia numérica normalizada para comparar unicidad.
 */
fun normalizarTelefonoProveedor(telefono: String): String {
    val soloDigitos = telefono.filter { it.isDigit() }
    return if (soloDigitos.length == 11 && soloDigitos.startsWith("51")) {
        soloDigitos.drop(2)
    } else {
        soloDigitos
    }
}

/**
 * Devuelve el proveedor existente que ya tiene vinculado el mismo teléfono o WhatsApp.
 * Solo evalúa cuando el teléfono normalizado tiene al menos 6 dígitos.
 *
 * @param telefono Teléfono ingresado por el usuario.
 * @param idActual Id del proveedor que se está editando, o null al crear uno nuevo.
 * @param existentes Proveedores ya registrados.
 * @return El proveedor existente dueño de ese teléfono, o null si está libre.
 */
fun proveedorConTelefono(
    telefono: String,
    idActual: String?,
    existentes: List<Proveedor>
): Proveedor? {
    val norm = normalizarTelefonoProveedor(telefono)
    if (norm.length < 6) return null
    return existentes.firstOrNull {
        it.id != idActual && normalizarTelefonoProveedor(it.telefono) == norm
    }
}

/**
 * Normaliza un correo electrónico para comparación sin sensibilidad a mayúsculas ni espacios.
 *
 * @param email Correo ingresado por el usuario.
 * @return Correo limpio en minúsculas.
 */
fun normalizarEmailProveedor(email: String): String =
    email.trim().lowercase(Locale.ROOT)

/**
 * Devuelve el proveedor existente que ya tiene vinculado el mismo correo electrónico.
 *
 * @param email Correo electrónico ingresado por el usuario.
 * @param idActual Id del proveedor que se está editando, o null al crear uno nuevo.
 * @param existentes Proveedores ya registrados.
 * @return El proveedor existente dueño de ese correo, o null si está libre.
 */
fun proveedorConEmail(
    email: String,
    idActual: String?,
    existentes: List<Proveedor>
): Proveedor? {
    val norm = normalizarEmailProveedor(email)
    if (norm.isEmpty()) return null
    return existentes.firstOrNull {
        it.id != idActual && normalizarEmailProveedor(it.email) == norm
    }
}
