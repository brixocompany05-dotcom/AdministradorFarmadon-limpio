package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.ClasificadorProductoIaRepository
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.ProductoIaSugerencia
import org.junit.Assert.*
import org.junit.Test

/**
 * Puerta única de la IA: la IA autorellena lo que sabe.
 * Nada inventado. Nunca borra. Nunca pisa lo escrito.
 */
class ReglaAplicacionIaTest {

    private fun estadoBase() = CrearProductoUiState(
        nombre = "Amoxicilina 500mg"
    )

    private fun sugerenciaBase() = ProductoIaSugerencia(
        nombreCorregido = "Amoxicilina 500mg",
        categoriaNombre = "Antibióticos",
        principioActivo = "Amoxicilina",
        empaque = "Caja",
        cantidadContenido = "20",
        unidadMedida = "Tab",
        requiereReceta = true,
        esRefrigerado = false,
        clasificacionControl = "ANTIBIOTICO",
        exitoIa = true
    )

    @Test
    fun `rellena campos vacios sin borrar nada`() {
        val res = ReglaAplicacionIa.aplicar(estadoBase(), sugerenciaBase(), "Amoxicilina 500mg")
        assertEquals("Antibióticos", res.categoriaNombre)
        assertEquals("Amoxicilina", res.principioActivo)
        assertEquals("Caja", res.empaque)
        assertEquals("20", res.cantidadContenido)
        assertEquals("Tab", res.unidadMedida)
        assertTrue(res.requiereReceta)
        assertTrue(res.esMedicamento)
        // Rastreo del brillo: todo lo rellenado queda marcado.
        assertTrue(res.camposRellenadosIa.contains(ReglaAplicacionIa.CAMPO_CATEGORIA))
        assertTrue(res.camposRellenadosIa.contains(ReglaAplicacionIa.CAMPO_PRINCIPIO))
        assertTrue(res.camposRellenadosIa.contains(ReglaAplicacionIa.CAMPO_EMPAQUE))
        assertTrue(res.camposRellenadosIa.contains(ReglaAplicacionIa.CAMPO_CANTIDAD))
        assertTrue(res.camposRellenadosIa.contains(ReglaAplicacionIa.CAMPO_UNIDAD))
        assertTrue(res.camposRellenadosIa.contains(ReglaAplicacionIa.CAMPO_CLASIFICACION))
        assertEquals("ANTIBIOTICO", res.clasificacionControl)
    }

    @Test
    fun `no pisa lo que la persona ya escribio`() {
        val estado = estadoBase().copy(
            categoriaNombre = "Caseros",
            principioActivo = "Mío",
            empaque = "Frasco",
            cantidadContenido = "120",
            unidadMedida = "ml"
        )
        val res = ReglaAplicacionIa.aplicar(estado, sugerenciaBase(), "Amoxicilina 500mg")
        assertEquals("Caseros", res.categoriaNombre)
        assertEquals("Mío", res.principioActivo)
        assertEquals("Frasco", res.empaque)
        assertEquals("120", res.cantidadContenido)
        assertEquals("ml", res.unidadMedida)
    }

    @Test
    fun `sin señales de medicamento todo queda en mostrador`() {
        val sug = ProductoIaSugerencia(
            categoriaNombre = "Bebidas",
            empaque = "Botella",
            cantidadContenido = "20",
            unidadMedida = "ml",
            exitoIa = true
        )
        val res = ReglaAplicacionIa.aplicar(estadoBase(), sug, "Sprite")
        assertFalse(res.esMedicamento)
        assertEquals("Bebidas", res.categoriaNombre)
        assertEquals("", res.principioActivo)
        assertFalse(res.requiereReceta)
        assertFalse(res.esRefrigerado)
        assertEquals("VENTA_LIBRE", res.clasificacionControl)
    }

    @Test
    fun `receta y refrigerado solo encienden nunca apagan`() {
        val estado = estadoBase().copy(requiereReceta = true, esRefrigerado = true)
        val sug = sugerenciaBase().copy(requiereReceta = false, esRefrigerado = false)
        val res = ReglaAplicacionIa.aplicar(estado, sug, "Amoxicilina 500mg")
        assertTrue(res.requiereReceta)
        assertTrue(res.esRefrigerado)
    }

    @Test
    fun `no pisa la condicion de venta elegida por la persona`() {
        val estado = estadoBase().copy(
            principioActivo = "Amoxicilina",
            clasificacionControl = "RECETA_MEDICA",
            requiereReceta = true
        )
        val res = ReglaAplicacionIa.aplicar(estado, sugerenciaBase(), "Amoxicilina 500mg")
        assertEquals("RECETA_MEDICA", res.clasificacionControl)
        assertTrue(res.requiereReceta)
        assertFalse(res.camposRellenadosIa.contains(ReglaAplicacionIa.CAMPO_CLASIFICACION))
    }

    @Test
    fun `falla no toca nada`() {
        val estado = estadoBase().copy(
            categoriaNombre = "Mía",
            camposRellenadosIa = setOf(ReglaAplicacionIa.CAMPO_CATEGORIA)
        )
        val sug = ProductoIaSugerencia(exitoIa = false, motivoFallo = "timeout")
        val res = ReglaAplicacionIa.aplicar(estado, sug, "Amoxicilina 500mg")
        assertEquals("Mía", res.categoriaNombre)
        assertEquals("", res.cantidadContenido)
        assertFalse(res.sugerenciaIaAplicada)
        // El rastreo anterior se conserva: la falla no borra marcas.
        assertEquals(setOf(ReglaAplicacionIa.CAMPO_CATEGORIA), res.camposRellenadosIa)
    }

    @Test
    fun `categoria prohibida General no entra`() {
        val sug = sugerenciaBase().copy(categoriaNombre = "General")
        val res = ReglaAplicacionIa.aplicar(estadoBase(), sug, "X")
        assertEquals("", res.categoriaNombre)
    }

    @Test
    fun `categoria prohibida Medicamentos no entra`() {
        assertTrue(ReglaCategoriaIa.esProhibida("Medicamentos"))
        assertTrue(ReglaCategoriaIa.esProhibida("Productos"))
        assertTrue(ReglaCategoriaIa.esProhibida("Varios"))
        assertTrue(ReglaCategoriaIa.esProhibida("Otros"))
        assertTrue(ReglaCategoriaIa.esProhibida("Categoría de Cremas"))
        assertFalse(ReglaCategoriaIa.esProhibida("Antibióticos"))
        assertFalse(ReglaCategoriaIa.esProhibida("Cremas"))
        assertFalse(ReglaCategoriaIa.esProhibida(""))
    }

    @Test
    fun `limpieza de categoria corta larga y mayuscula`() {
        assertEquals("Antibióticos", CatalogoEmpaques.limpiarCategoria("  antibióticos  "))
        assertEquals("Cremas", CatalogoEmpaques.limpiarCategoria("cremas"))
        assertEquals("", CatalogoEmpaques.limpiarCategoria("   "))
        val larga = "a".repeat(50)
        assertEquals(40, CatalogoEmpaques.limpiarCategoria(larga).length)
    }

    @Test
    fun `correccion solo como aviso nunca automatica`() {
        val sug = sugerenciaBase().copy(nombreCorregido = "Amoxicilina 500mg")
        val res = ReglaAplicacionIa.aplicar(estadoBase(), sug, "amoxisilina 500mg")
        assertEquals("Amoxicilina 500mg", res.nombreSugeridoCorregido)
        assertEquals("amoxisilina 500mg".let { estadoBase().nombre }, res.nombre)
    }

    @Test
    fun `nombre comercial interpretado se propone sin cambiar la ficha`() {
        // "coca" es un término corto: la ayuda propone el producto concreto y su
        // categoría, pero no cambia el nombre hasta que la persona toca "Usar".
        val sug = ProductoIaSugerencia(
            nombreComercialSugerido = "Coca Cola",
            categoriaNombre = "Bebidas",
            exitoIa = true
        )
        val res = ReglaAplicacionIa.aplicar(CrearProductoUiState(nombre = "coca"), sug, "coca")
        assertEquals("Coca Cola", res.nombreSugeridoCorregido)
        assertEquals("Bebidas", res.categoriaNombre)
        assertEquals("coca", res.nombre)
    }

    @Test
    fun `nunca toca fraccionable es decision de farmacia`() {
        val estado = estadoBase().copy(permiteFraccionar = true)
        val res = ReglaAplicacionIa.aplicar(estado, sugerenciaBase(), "Amoxicilina 500mg")
        assertTrue(res.permiteFraccionar)
        val estado2 = estadoBase().copy(permiteFraccionar = false)
        val res2 = ReglaAplicacionIa.aplicar(estado2, sugerenciaBase(), "Amoxicilina 500mg")
        assertFalse(res2.permiteFraccionar)
    }

    @Test
    fun `exito totalmente vacio no enciende badge`() {
        val vacia = ProductoIaSugerencia(exitoIa = true)
        val res = ReglaAplicacionIa.aplicar(estadoBase(), vacia, "Xyz")
        assertFalse(res.sugerenciaIaAplicada)
        assertEquals("", res.categoriaNombre)
    }

    @Test
    fun `receta sola enciende badge y marca medicamento`() {
        val soloReceta = ProductoIaSugerencia(requiereReceta = true, exitoIa = true)
        val res = ReglaAplicacionIa.aplicar(estadoBase(), soloReceta, "Amoxicilina")
        assertTrue(res.sugerenciaIaAplicada)
        assertTrue(res.requiereReceta)
        assertTrue(res.esMedicamento)
        assertTrue(res.camposRellenadosIa.contains(ReglaAplicacionIa.CAMPO_CLASIFICACION))
        assertEquals("CONTROLADO", res.clasificacionControl)
    }

    @Test
    fun `principio solo tambien es aporte y enciende badge`() {
        val soloPrincipio = ProductoIaSugerencia(
            principioActivo = "Amoxicilina",
            exitoIa = true
        )
        val res = ReglaAplicacionIa.aplicar(estadoBase(), soloPrincipio, "Amoxicilina")
        assertTrue(res.sugerenciaIaAplicada)
        assertEquals("Amoxicilina", res.principioActivo)
        // Presentación sigue vacía: se elige en los selectores, la IA no inventa.
        assertEquals("", res.empaque)
        assertEquals("", res.cantidadContenido)
    }

    @Test
    fun `segunda pasada conserva marcas anteriores y suma nuevas`() {
        val primera = ReglaAplicacionIa.aplicar(estadoBase(), sugerenciaBase(), "Amoxicilina 500mg")
        assertTrue(primera.camposRellenadosIa.isNotEmpty())
        val otra = ProductoIaSugerencia(
            principioActivo = "Amoxicilina",
            exitoIa = true
        )
        val segunda = ReglaAplicacionIa.aplicar(primera, otra, "Amoxicilina 500mg")
        assertTrue(segunda.camposRellenadosIa.containsAll(primera.camposRellenadosIa))
    }

    @Test
    fun `pareja incompatible de la ayuda se descarta entera`() {
        // La ayuda propone un envase que no puede contener esa unidad: el
        // formulario quedaría trabado por culpa de la propia app. Se aplica la
        // pareja completa o nada (la cantidad sí se conserva).
        val sug = ProductoIaSugerencia(
            empaque = "Gotero",
            cantidadContenido = "30",
            unidadMedida = "Tab",
            exitoIa = true
        )
        val res = ReglaAplicacionIa.aplicar(estadoBase(), sug, "Amoxicilina")
        assertEquals("", res.empaque)
        assertEquals("", res.unidadMedida)
        assertEquals("30", res.cantidadContenido)
        assertTrue(res.envaseYUnidadCombinan)
    }

    @Test
    fun `ayuda no mete una cantidad rota`() {
        // La ayuda puede devolver "1,5 L" aunque el campo pida solo el número:
        // pasa por la misma limpieza que la persona y queda un valor guardable.
        val sug = ProductoIaSugerencia(
            empaque = "Frasco",
            cantidadContenido = "1,5 L",
            unidadMedida = "L",
            exitoIa = true
        )
        val res = ReglaAplicacionIa.aplicar(estadoBase(), sug, "Jarabe")
        assertEquals("1.5", res.cantidadContenido)
        assertEquals("L", res.unidadMedida)
        assertTrue(res.envaseYUnidadCombinan)
    }

    @Test
    fun `causaHumana sin internet sin jerga`() {
        val causa = ClasificadorProductoIaRepository.causaHumana(java.net.UnknownHostException("dns"))
        assertEquals("sin conexión a internet", causa)
        assertFalse(causa.contains("Exception"))
    }

    @Test
    fun `causaHumana tardanza sin jerga`() {
        val causa = ClasificadorProductoIaRepository.causaHumana(java.net.SocketTimeoutException("read timed out"))
        assertEquals("la IA tardó demasiado", causa)
        assertFalse(causa.contains("Exception"))
    }

    @Test
    fun `causaHumana conserva mensaje real cuando lo hay`() {
        val causa = ClasificadorProductoIaRepository.causaHumana(RuntimeException("boom real"))
        assertEquals("boom real", causa)
    }

    @Test
    fun `causaHumana sin mensaje no muestra clase tecnica`() {
        val causa = ClasificadorProductoIaRepository.causaHumana(RuntimeException())
        assertEquals("falla no especificada", causa)
        assertFalse(causa.contains("Exception"))
    }
}
