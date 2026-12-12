package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.CategoriaProducto
import com.app.administradorfarmadon.inventario.compartido.logica.ReglaMantenimientoCategoria
import org.junit.Assert.*
import org.junit.Test

/**
 * Mantenimiento del diccionario: renombrar y unir se deciden en seco aquí.
 * Los repositorios solo ejecutan. Sin huecos: lo inválido se bloquea con motivo.
 */
class ReglaMantenimientoCategoriaTest {

    private val cremas = CategoriaProducto(id = "cremas", nombre = "Cremas")
    private val antibioticos = CategoriaProducto(id = "antibioticos", nombre = "Antibióticos")
    private val diccionario = listOf(cremas, antibioticos)

    @Test
    fun `renombre misma llave es solo texto`() {
        val plan = ReglaMantenimientoCategoria.planRenombre(cremas, "cremas", diccionario)
        assertTrue(plan is ReglaMantenimientoCategoria.PlanRenombre.SoloTexto)
        assertEquals("Cremas", (plan as ReglaMantenimientoCategoria.PlanRenombre.SoloTexto).canonico)
    }

    @Test
    fun `renombre que choca es mover a existente`() {
        val plan = ReglaMantenimientoCategoria.planRenombre(cremas, "antibiotico", diccionario)
        assertTrue(plan is ReglaMantenimientoCategoria.PlanRenombre.MoverAExistente)
        assertEquals("antibioticos", (plan as ReglaMantenimientoCategoria.PlanRenombre.MoverAExistente).destino.id)
    }

    @Test
    fun `renombre nuevo es crear y mover`() {
        val plan = ReglaMantenimientoCategoria.planRenombre(cremas, "Caseros", diccionario)
        assertTrue(plan is ReglaMantenimientoCategoria.PlanRenombre.CrearYMover)
        val crear = plan as ReglaMantenimientoCategoria.PlanRenombre.CrearYMover
        assertEquals("caseros", crear.llaveNueva)
        assertEquals("Caseros", crear.canonico)
    }

    @Test
    fun `renombre vacio se bloquea con motivo`() {
        val plan = ReglaMantenimientoCategoria.planRenombre(cremas, "   ", diccionario)
        assertTrue(plan is ReglaMantenimientoCategoria.PlanRenombre.Bloqueado)
        assertTrue((plan as ReglaMantenimientoCategoria.PlanRenombre.Bloqueado).motivo.isNotBlank())
    }

    @Test
    fun `unir consigo misma se bloquea`() {
        assertNotNull(ReglaMantenimientoCategoria.validarUnion(cremas, cremas))
    }

    @Test
    fun `unir distintas vale`() {
        assertNull(ReglaMantenimientoCategoria.validarUnion(cremas, antibioticos))
    }

    @Test
    fun `destinos excluyen origen y filtran`() {
        val todos = ReglaMantenimientoCategoria.destinosParaUnir(cremas, "", diccionario)
        assertEquals(1, todos.size)
        assertEquals("antibioticos", todos.first().id)
        val filtrados = ReglaMantenimientoCategoria.destinosParaUnir(cremas, "antib", diccionario)
        assertEquals(1, filtrados.size)
        val ninguno = ReglaMantenimientoCategoria.destinosParaUnir(cremas, "zzz", diccionario)
        assertTrue(ninguno.isEmpty())
    }
}
