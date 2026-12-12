package com.app.administradorfarmadon.inventario.editarproductosinventario.ui

import com.app.administradorfarmadon.inventario.compartido.ui.componentes.CampoActivoCrearProducto
import com.app.administradorfarmadon.inventario.editarproductosinventario.logica.EditarProductoUiState
import com.app.administradorfarmadon.inventario.editarproductosinventario.logica.ProductoFichaSnapshot
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * La secuencia de teclado de Editar debe salir del mismo estado que dibuja la
 * pantalla: nunca puede entrar a un campo clínico oculto ni a una presentación
 * bloqueada por stock o historial.
 */
class CamposDisponiblesParaEdicionTest {

    @Test
    fun `general sin stock recorre identificacion presentacion y codigo`() {
        val campos = camposDisponiblesParaEdicion(
            EditarProductoUiState(tipoProducto = "GENERAL")
        )

        assertEquals(
            listOf(
                CampoActivoCrearProducto.NOMBRE,
                CampoActivoCrearProducto.CATEGORIA,
                CampoActivoCrearProducto.PRESENTACION,
                CampoActivoCrearProducto.CODIGO_BARRAS
            ),
            campos
        )
    }

    @Test
    fun `medicamento sin stock incluye ficha clinica y presentacion`() {
        val campos = camposDisponiblesParaEdicion(
            EditarProductoUiState(tipoProducto = "MEDICAMENTO")
        )

        assertEquals(
            listOf(
                CampoActivoCrearProducto.NOMBRE,
                CampoActivoCrearProducto.CATEGORIA,
                CampoActivoCrearProducto.PRINCIPIO_ACTIVO,
                CampoActivoCrearProducto.CONCENTRACION,
                CampoActivoCrearProducto.UNIDAD_CONCENTRACION,
                CampoActivoCrearProducto.FORMA_FARMACEUTICA,
                CampoActivoCrearProducto.LABORATORIO,
                CampoActivoCrearProducto.REGISTRO_SANITARIO,
                CampoActivoCrearProducto.PRESENTACION,
                CampoActivoCrearProducto.CODIGO_BARRAS
            ),
            campos
        )
    }

    @Test
    fun `medicamento con stock y ficha completa no recorre clinicos ni presentacion`() {
        val campos = camposDisponiblesParaEdicion(
            EditarProductoUiState(
                tipoProducto = "MEDICAMENTO",
                stockDocFisico = 3.0,
                baselineSnapshot = fichaCompleta()
            )
        )

        assertEquals(
            listOf(
                CampoActivoCrearProducto.NOMBRE,
                CampoActivoCrearProducto.CATEGORIA,
                CampoActivoCrearProducto.CODIGO_BARRAS
            ),
            campos
        )
    }

    @Test
    fun `medicamento con stock y ficha incompleta permite reparar sin presentacion`() {
        val campos = camposDisponiblesParaEdicion(
            EditarProductoUiState(
                tipoProducto = "MEDICAMENTO",
                stockDocFisico = 3.0,
                baselineSnapshot = fichaIncompleta()
            )
        )

        assertEquals(
            listOf(
                CampoActivoCrearProducto.NOMBRE,
                CampoActivoCrearProducto.CATEGORIA,
                CampoActivoCrearProducto.PRINCIPIO_ACTIVO,
                CampoActivoCrearProducto.CONCENTRACION,
                CampoActivoCrearProducto.UNIDAD_CONCENTRACION,
                CampoActivoCrearProducto.FORMA_FARMACEUTICA,
                CampoActivoCrearProducto.LABORATORIO,
                CampoActivoCrearProducto.REGISTRO_SANITARIO,
                CampoActivoCrearProducto.CODIGO_BARRAS
            ),
            campos
        )
    }

    @Test
    fun `general con stock no recorre presentacion`() {
        val campos = camposDisponiblesParaEdicion(
            EditarProductoUiState(
                tipoProducto = "GENERAL",
                stockDocFisico = 3.0
            )
        )

        assertEquals(
            listOf(
                CampoActivoCrearProducto.NOMBRE,
                CampoActivoCrearProducto.CATEGORIA,
                CampoActivoCrearProducto.CODIGO_BARRAS
            ),
            campos
        )
    }

    private fun fichaCompleta() = ProductoFichaSnapshot(
        nombre = "Panadol",
        principioActivo = "Paracetamol",
        concentracionFarmaceutica = "500 mg",
        formaFarmaceutica = "Tableta",
        laboratorio = "Genfar",
        registroSanitario = "EE-1",
        clasificacionControl = "VENTA_LIBRE",
        condicionComercial = "GENERICO"
    )

    private fun fichaIncompleta() = ProductoFichaSnapshot(
        nombre = "Panadol",
        principioActivo = "",
        concentracionFarmaceutica = "",
        formaFarmaceutica = "",
        laboratorio = "",
        registroSanitario = "",
        condicionComercial = ""
    )
}
