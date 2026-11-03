package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import org.junit.Assert.*
import org.junit.Test

/**
 * Ficha de detalle: 10 correcciones del lote9 (una prueba por corrección).
 *
 * Todo lo que decide la pantalla vive en [AyudasDetalleProducto]: puro,
 * sin red ni Firebase. Si una ayuda cambia su contrato, su prueba avisa.
 */
class ProductDetailLote9Test {

    @Test
    fun `1 exito y fallo van al aviso que sobrevive al giro`() {
        val ok = AyudasDetalleProducto.resolverAvisoResultado(
            esExito = true,
            mensajeExito = "Precios actualizados",
            error = null,
            accion = "guardar los precios"
        )
        assertEquals("Precios actualizados", ok.mensaje)
        assertFalse(ok.esError)

        val fallo = AyudasDetalleProducto.resolverAvisoResultado(
            esExito = false,
            mensajeExito = "Precios actualizados",
            error = IllegalStateException("PERMISSION_DENIED"),
            accion = "guardar los precios"
        )
        assertTrue(fallo.esError)
        assertTrue(fallo.mensaje.contains("permiso", ignoreCase = true))
        assertFalse(fallo.mensaje.contains("PERMISSION_DENIED"))
    }

    @Test
    fun `2 cartel de borrado solo vale para su producto`() {
        assertTrue(AyudasDetalleProducto.esInfoEliminacionVigente("P1", "P1"))
        assertFalse(AyudasDetalleProducto.esInfoEliminacionVigente("P1", "P2"))
        assertFalse(AyudasDetalleProducto.esInfoEliminacionVigente("", "P1"))
        assertFalse(AyudasDetalleProducto.esInfoEliminacionVigente("", ""))
    }

    @Test
    fun `3 error del kardex sale traducido con siguiente paso`() {
        val texto = AyudasDetalleProducto.traducirErrorKardex(
            java.net.UnknownHostException("nube")
        )
        assertTrue(texto.contains("conexión", ignoreCase = true))
        assertTrue(texto.contains("Reintentar", ignoreCase = true))
    }

    @Test
    fun `4 banderas en curso avisan si algo trabaja`() {
        assertFalse(OperacionesEnCurso().hayAlgunaEnCurso())
        assertTrue(OperacionesEnCurso(bloqueoLote = true).hayAlgunaEnCurso())
        assertTrue(OperacionesEnCurso(devolucion = true).hayAlgunaEnCurso())
        assertTrue(OperacionesEnCurso(eliminando = true).hayAlgunaEnCurso())
        assertTrue(OperacionesEnCurso(cargandoMasKardex = true).hayAlgunaEnCurso())
    }

    @Test
    fun `5 kardex pagina con cursor y detecta el final`() {
        assertTrue(AyudasDetalleProducto.resolverHayMasKardex(50, 50))
        assertFalse(AyudasDetalleProducto.resolverHayMasKardex(12, 50))
        assertFalse(AyudasDetalleProducto.resolverHayMasKardex(0, 50))
        assertFalse(AyudasDetalleProducto.resolverHayMasKardex(50, 0))
        assertEquals(100L, AyudasDetalleProducto.cursorKardexUltimo(listOf(300L, 100L, 200L)))
        assertNull(AyudasDetalleProducto.cursorKardexUltimo(emptyList()))
        assertNull(AyudasDetalleProducto.cursorKardexUltimo(listOf(0L, -5L)))
    }

    @Test
    fun `6 accion de carga habla en palabras de persona`() {
        val accion = AyudasDetalleProducto.accionCargarFicha()
        assertTrue(accion.isNotBlank())
        assertTrue(accion.contains("ficha", ignoreCase = true))
        assertFalse(accion.contains("Exception", ignoreCase = true))
    }

    @Test
    fun `7 aviso persiste hasta que la persona lo cierra`() {
        assertTrue(AyudasDetalleProducto.debePersistirAviso())
    }

    @Test
    fun `8 falla de la ficha sale traducida sin crudo en ingles`() {
        val texto = AyudasDetalleProducto.traducirFallaDetalle(
            IllegalStateException("UNAVAILABLE: sin red"),
            "registrar el canje"
        )
        assertFalse(texto.startsWith("Error:"))
        assertFalse(texto.contains("UNAVAILABLE"))
        assertTrue(texto.contains("Reintentar", ignoreCase = true))
    }

    @Test
    fun `9 carga dice que ficha se carga`() {
        val texto = AyudasDetalleProducto.mensajeCargaFicha()
        assertTrue(texto.contains("ficha", ignoreCase = true))
        assertTrue(texto.contains("Cargando", ignoreCase = true))
    }

    @Test
    fun `10 filtros activos se detectan y fecha habla simple`() {
        assertFalse(AyudasDetalleProducto.hayFiltrosKardexActivos("TODOS", "TODAS", ""))
        assertTrue(AyudasDetalleProducto.hayFiltrosKardexActivos("VENTAS", "TODAS", ""))
        assertTrue(AyudasDetalleProducto.hayFiltrosKardexActivos("TODOS", "Caja", ""))
        assertTrue(AyudasDetalleProducto.hayFiltrosKardexActivos("TODOS", "TODAS", "lote"))
        assertEquals("Fecha y hora", AyudasDetalleProducto.tituloFechaSimple())
    }
}
