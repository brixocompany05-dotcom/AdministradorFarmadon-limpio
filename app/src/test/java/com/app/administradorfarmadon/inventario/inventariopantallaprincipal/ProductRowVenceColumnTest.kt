package com.app.administradorfarmadon.inventario.inventariopantallaprincipal

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class ProductRowVenceColumnTest {

    private fun fmtCant(v: Double): String =
        if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.US, "%.1f", v)

    private fun calcularTextoVence(
        tienePorRetirar: Boolean,
        cantPorRetirar: Double,
        tieneIlegible: Boolean,
        cantIlegible: Double,
        hayVendibles: Boolean,
        expiryDate: String
    ): String {
        return when {
            tienePorRetirar && tieneIlegible -> {
                val totalNoVendible = cantPorRetirar + cantIlegible
                "⚠ ${fmtCant(totalNoVendible)} no vendibles"
            }
            tienePorRetirar && !tieneIlegible -> {
                val cantStr = fmtCant(cantPorRetirar)
                if (hayVendibles) {
                    "⚠ $cantStr por retirar"
                } else {
                    "⚠ $cantStr por retirar · 0 vendibles"
                }
            }
            !tienePorRetirar && tieneIlegible -> {
                val cantStr = fmtCant(cantIlegible)
                "Fecha por revisar · $cantStr"
            }
            expiryDate.isNotBlank() && expiryDate != "—" -> expiryDate
            else -> "—"
        }
    }

    @Test
    fun `soloVencidasConVendibles_muestraPorRetirar`() {
        val txt = calcularTextoVence(
            tienePorRetirar = true,
            cantPorRetirar = 10.0,
            tieneIlegible = false,
            cantIlegible = 0.0,
            hayVendibles = true,
            expiryDate = "01/2024"
        )
        assertEquals("⚠ 10 por retirar", txt)
    }

    @Test
    fun `soloVencidasSinVendibles_muestraPorRetirar0Vendibles`() {
        val txt = calcularTextoVence(
            tienePorRetirar = true,
            cantPorRetirar = 12.0,
            tieneIlegible = false,
            cantIlegible = 0.0,
            hayVendibles = false,
            expiryDate = "01/2024"
        )
        assertEquals("⚠ 12 por retirar · 0 vendibles", txt)
    }

    @Test
    fun `soloIlegibles_muestraFechaPorRevisar`() {
        val txt = calcularTextoVence(
            tienePorRetirar = false,
            cantPorRetirar = 0.0,
            tieneIlegible = true,
            cantIlegible = 3.0,
            hayVendibles = true,
            expiryDate = "—"
        )
        assertEquals("Fecha por revisar · 3", txt)
    }

    @Test
    fun `vencidasEIlegibles_muestraTotalNoVendibles`() {
        val txt = calcularTextoVence(
            tienePorRetirar = true,
            cantPorRetirar = 10.0,
            tieneIlegible = true,
            cantIlegible = 3.0,
            hayVendibles = true,
            expiryDate = "01/2024"
        )
        assertEquals("⚠ 13 no vendibles", txt)
    }

    @Test
    fun `sinAnomalias_muestraFechaNormal`() {
        val txt = calcularTextoVence(
            tienePorRetirar = false,
            cantPorRetirar = 0.0,
            tieneIlegible = false,
            cantIlegible = 0.0,
            hayVendibles = true,
            expiryDate = "05/2028"
        )
        assertEquals("05/2028", txt)
    }
}
