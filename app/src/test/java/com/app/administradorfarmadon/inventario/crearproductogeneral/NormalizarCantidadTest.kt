package com.app.administradorfarmadon.inventario.crearproductogeneral

import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Limpieza única de la cantidad del contenido.
 *
 * La usan el campo del formulario y la ayuda: lo escrito a mano y lo sugerido
 * por la IA tienen que terminar exactamente igual antes de guardarse.
 */
class NormalizarCantidadTest {

    @Test
    fun `coma decimal se vuelve punto`() {
        assertEquals("1.5", CatalogoEmpaques.normalizarCantidad("1,5"))
        assertEquals("500", CatalogoEmpaques.normalizarCantidad("500"))
    }

    @Test
    fun `unidad pegada por la ayuda se descarta`() {
        assertEquals("1.5", CatalogoEmpaques.normalizarCantidad("1.5 L"))
        assertEquals("500", CatalogoEmpaques.normalizarCantidad("500mg"))
    }

    @Test
    fun `solo queda un separador decimal`() {
        assertEquals("1.55", CatalogoEmpaques.normalizarCantidad("1.5.5"))
        assertEquals(".", CatalogoEmpaques.normalizarCantidad("."))
    }

    @Test
    fun `sin numeros queda vacio y viejo tope de quince`() {
        assertEquals("", CatalogoEmpaques.normalizarCantidad("mucho"))
        assertEquals("", CatalogoEmpaques.normalizarCantidad(""))
        assertEquals(15, CatalogoEmpaques.normalizarCantidad("1".repeat(30)).length)
    }
}
