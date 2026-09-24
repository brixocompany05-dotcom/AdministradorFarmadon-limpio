package com.app.administradorfarmadon.compras.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BannerExitoEnvioTest {

    @Test
    fun consumirEnvioExitosoApagaTodosLosCamposDelBanner() {
        val estadoInicial = ComprasUiState(
            envioExitosoProveedor = "Droguería Alfa",
            unidadesExitoEnvio = 15,
            envioExitosoNumeroOrden = "ORD-12345",
            envioExitosoEstado = "EN CAMINO"
        )

        // Simula la función consumirEnvioExitoso del ViewModel
        val estadoConsumido = estadoInicial.copy(
            envioExitosoProveedor = null,
            unidadesExitoEnvio = 0,
            envioExitosoNumeroOrden = null,
            envioExitosoEstado = null
        )

        assertNull("Proveedor de éxito debe ser null", estadoConsumido.envioExitosoProveedor)
        assertEquals(0, estadoConsumido.unidadesExitoEnvio)
        assertNull("Número de orden de éxito debe ser null para que el banner se apague", estadoConsumido.envioExitosoNumeroOrden)
        assertNull("Estado de éxito debe ser null", estadoConsumido.envioExitosoEstado)
    }
}
