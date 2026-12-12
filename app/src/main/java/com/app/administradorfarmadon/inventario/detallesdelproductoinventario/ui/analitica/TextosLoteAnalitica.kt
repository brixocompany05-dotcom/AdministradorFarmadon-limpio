package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.analitica

import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProyeccionLote

/**
 * Traduce los días restantes de un lote a una medida humana.
 *
 * "787 días" no dice nada en el mostrador; "2 años y 1 mes" sí. Es el mismo
 * texto en el resumen y en el detalle para no contar dos versiones distintas.
 *
 * @param lote Proyección real del lote.
 * @return "2 años y 1 mes", "26 meses", "12 días" o "Vencido".
 */
internal fun textoVencimientoHumano(lote: ProyeccionLote): String {
    val dias = lote.diasRestantes ?: return "Sin fecha"
    return when {
        dias <= 0 -> "Vencido"
        dias >= 365 -> {
            val anios = dias / 365
            val meses = (dias % 365) / 30
            buildString {
                append("$anios ${if (anios == 1) "año" else "años"}")
                if (meses > 0) append(" y $meses ${if (meses == 1) "mes" else "meses"}")
            }
        }
        dias >= 60 -> "${dias / 30} meses"
        dias == 1 -> "1 día"
        else -> "$dias días"
    }
}
