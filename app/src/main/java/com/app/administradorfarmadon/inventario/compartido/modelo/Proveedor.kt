package com.app.administradorfarmadon.inventario.compartido.modelo

import com.app.administradorfarmadon.base_datos.MonedaHelper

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
    val historialEstado: List<EntradaHistorialEstadoProveedor> = emptyList()
) {
    /**
     * Calcula el saldo disponible por cada nota de crédito individual (R1, R3, R14).
     * Cada nota mantiene su propio crédito disponible restando sus consumos y reembolsos.
     * Créditos históricos sin nota identificada se muestran como "Crédito anterior".
     */
    fun calcularCreditosDisponibles(): List<CreditoDisponibleNota> {
        val notas = historialSaldoAFavor.filter { it.tipo == "SALDO_A_FAVOR_NOTA_CREDITO" }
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
                    mov.tipo == "PERDIDA"
            if (!esEgreso) continue
            val cId = mov.creditoId.ifBlank { mov.notaCreditoId }.trim().lowercase()
            if (cId.isNotBlank()) {
                consumosPorCredito[cId] = (consumosPorCredito[cId] ?: 0.0) + mov.monto
            } else {
                consumosSinOrigen += mov.monto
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
 * Valida de forma canónica si ya existe otro proveedor con el mismo nombre (case-insensitive).
 *
 * Es la ÚNICA pieza que responde "¿este nombre ya está ocupado?" en la aplicación:
 * la pantalla y quien prepara el guardado la usan tal cual, sin reimplementar la
 * comparación. La puerta canónica de escritura vuelve a comprobarlo dentro de la
 * transacción de Firebase, que es quien tiene la última palabra cuando dos
 * terminales guardan al mismo tiempo (R25, F1).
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
): Boolean {
    val limpio = nombre.trim()
    if (limpio.isBlank()) return false
    return existentes.any {
        it.id != idActual && it.nombre.trim().equals(limpio, ignoreCase = true)
    }
}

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
