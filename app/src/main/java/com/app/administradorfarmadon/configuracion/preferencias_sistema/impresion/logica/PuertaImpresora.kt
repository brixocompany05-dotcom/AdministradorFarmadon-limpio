package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica

import android.content.Context
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.ImpresoraOwnershipRepository
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Verifica que la impresora siga siendo de ESTA caja antes de mandar un byte.
 * Null = puedo imprimir. Texto = bloqueado con motivo humano.
 * Sin red no bloquea: la caché local manda (Firebase decide, R11).
 */
object PuertaImpresora {

    suspend fun verificar(context: Context, mac: String): String? {
        val duena = withTimeoutOrNull(4_000) {
            ImpresoraOwnershipRepository.obtenerDuena(mac)
        } ?: return null
        if (duena.tabletId.isBlank()) return null
        if (duena.tabletId == ImpresoraOwnershipRepository.miTabletId(context)) return null
        return "Esta impresora ahora está en ${duena.descripcionCaja()}. Elige otra en Configuración."
    }
}
