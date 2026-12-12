package com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes

import com.app.administradorfarmadon.inventario.compartido.ui.componentes.CampoActivoCrearProducto
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contrato de los campos de Crear Producto frente al teclado Viora único.
 *
 * Viora es el único modo de escribir en Crear Producto (el teclado de
 * Android no se abre). Este test fija qué campos aceptan texto libre y cuáles
 * se eligen del catálogo: en los de catálogo, escribir a mano crearía
 * variantes que después nadie encuentra.
 */
class CampoActivoCrearProductoTest {

    @Test
    fun `los datos que escribe la persona aceptan texto libre`() {
        assertTrue(CampoActivoCrearProducto.NOMBRE.aceptaTextoLibre)
        assertTrue(CampoActivoCrearProducto.CONCENTRACION.aceptaTextoLibre)
        assertTrue(CampoActivoCrearProducto.LABORATORIO.aceptaTextoLibre)
        assertTrue(CampoActivoCrearProducto.PRESENTACION.aceptaTextoLibre)
        assertTrue(CampoActivoCrearProducto.CODIGO_BARRAS.aceptaTextoLibre)
    }

    @Test
    fun `los datos de catalogo no aceptan texto libre`() {
        assertFalse(CampoActivoCrearProducto.PRINCIPIO_ACTIVO.aceptaTextoLibre)
        assertFalse(CampoActivoCrearProducto.FORMA_FARMACEUTICA.aceptaTextoLibre)
        assertFalse(CampoActivoCrearProducto.CATEGORIA.aceptaTextoLibre)
    }

    @Test
    fun `cantidad, concentracion y codigo de barras se muestran como campos numericos`() {
        assertTrue(CampoActivoCrearProducto.PRESENTACION.esNumerico)
        assertTrue(CampoActivoCrearProducto.CODIGO_BARRAS.esNumerico)
        assertTrue(CampoActivoCrearProducto.CONCENTRACION.esNumerico)
        assertFalse(CampoActivoCrearProducto.NOMBRE.esNumerico)
    }
}
