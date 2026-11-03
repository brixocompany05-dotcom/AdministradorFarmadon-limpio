package com.app.administradorfarmadon.compras.casos

import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.logica.HuellaOperacionCompras
import com.app.administradorfarmadon.compras.logica.OperacionComprasContexto
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos.LotesDevolucionCanjeRepository
import com.google.firebase.firestore.FirebaseFirestore

/**
 * PUERTA CANÓNICA: AplicarCanjeProducto (R1, R3, R5.1, R13, R14).
 * Única entrada pública autorizada para procesar canjes de mercadería con proveedores.
 */
class AplicarCanjeProducto(
    private val db: FirebaseFirestore = FarmadonFirestore.db,
    private val canjeRepo: LotesDevolucionCanjeRepository = LotesDevolucionCanjeRepository(db)
) {
    suspend fun ejecutar(
        comando: ComandoOperacionCompras.RegistrarCanjeProducto
    ): ResultadoOperacionFinanciera {
        val contextoRes = OperacionComprasContexto.validar(comando)
        if (contextoRes.isFailure) {
            val err = contextoRes.exceptionOrNull() ?: IllegalStateException("Contexto inválido.")
            return ResultadoOperacionFinanciera.ErrorPermanente(err, err.message ?: "Contexto de operación inválido.")
        }

        // Autorización en la puerta (R5.1, Fase 2 item 8)
        val rolUsuario = comando.usuarioRol.ifBlank {
            try { com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.rol } catch (_: Exception) { "" }
        }
        if (!PuertaDueno.puedeOperarDinero(rolUsuario)) {
            val err = SecurityException("Solo el dueño o administración puede registrar canjes de mercadería.")
            return ResultadoOperacionFinanciera.ErrorPermanente(err, "Solo el dueño o administración puede registrar canjes de mercadería.")
        }

        if (comando.cantidadCanjeada <= 0.0) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("La cantidad a canjear debe ser mayor a 0."),
                "La cantidad a canjear debe ser mayor a 0."
            )
        }
        if ((comando.cantidadCanjeada % 1.0) != 0.0) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("La cantidad canjeada debe ser un número entero (no se admiten fracciones: ${comando.cantidadCanjeada})."),
                "La cantidad canjeada debe ser un número entero."
            )
        }
        if (comando.nuevoLoteNumero.trim().isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("Indica el número del nuevo lote entregado en el canje."),
                "Indica el número del nuevo lote."
            )
        }
        if (comando.nuevoVencimiento.trim().isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("Indica el vencimiento del nuevo lote."),
                "Indica el vencimiento del nuevo lote."
            )
        }

        val huella = HuellaOperacionCompras.calcular(comando.calcularPayloadHuella())
        val loteOrigenDummy = LoteProducto(numero = comando.loteOrigenNumero.trim())

        // Delegación canónica atómica: lectura y escritura de opRef dentro de la misma transacción (R9, R14)
        return canjeRepo.registrarCanjeProducto(
            clienteId = comando.farmaciaId,
            sucursalId = comando.sucursalId,
            productId = comando.productId,
            loteOrigen = loteOrigenDummy,
            cantidadCanjeada = comando.cantidadCanjeada,
            nuevoLoteNumero = comando.nuevoLoteNumero.trim(),
            nuevoVencimiento = comando.nuevoVencimiento.trim(),
            guiaCanje = comando.guiaCanje.trim(),
            motivo = comando.motivo.trim(),
            usuarioEmail = comando.usuarioEmail,
            operacionId = comando.operacionId,
            huella = huella,
            usuarioNombre = comando.usuarioNombre
        )
    }
}
