package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reglas puras de la agenda global: la identidad manda, el dinero se queda en
 * cada sede y un proveedor de otra sede se puede usar aquí sin copiar saldo.
 */
class AgendaProveedoresTest {

    private fun proveedor(
        id: String,
        nombre: String,
        ruc: String = "",
        saldo: Double = 0.0,
        minimo: Double = 0.0,
        activo: Boolean = true,
        sedes: Int = 1
    ): Proveedor = Proveedor(
        id = id,
        nombre = nombre,
        idFiscal = ruc,
        montoMinimoPedido = minimo,
        saldoAFavor = saldo,
        activo = activo,
        sedesCompartidas = sedes
    )

    @Test
    fun `la identidad global manda y el dinero local se conserva`() {
        val maestro = proveedor(
            id = "prov_20999999999",
            nombre = "Distribuidora XYZ",
            ruc = "20999999999",
            sedes = 3
        )
        val local = proveedor(
            id = "prov_20999999999",
            nombre = "Nombre viejo de la sede",
            ruc = "11111111",
            saldo = 17.5,
            minimo = 80.0
        )

        val resultado = AgendaProveedores.combinar(listOf(maestro), listOf(local)).single()

        assertEquals("Distribuidora XYZ", resultado.nombre)
        assertEquals("20999999999", resultado.idFiscal)
        assertEquals(17.5, resultado.saldoAFavor, 0.0)
        assertEquals(80.0, resultado.montoMinimoPedido, 0.0)
        assertEquals(3, resultado.sedesCompartidas)
        assertFalse(resultado.soloEnAgenda)
        assertTrue(resultado.activo)
        assertFalse(resultado.archivadoGlobal)
    }

    @Test
    fun `un proveedor que solo esta en la agenda aparece con saldo cero`() {
        val maestro = proveedor(
            id = "prov_1",
            nombre = "Droguería Central",
            ruc = "20100000001",
            sedes = 1
        )

        val resultado = AgendaProveedores.combinar(listOf(maestro), emptyList()).single()

        assertEquals(0.0, resultado.saldoAFavor, 0.0)
        assertEquals(0.0, resultado.montoMinimoPedido, 0.0)
        assertTrue(resultado.soloEnAgenda)
        assertTrue(resultado.activo)
    }

    @Test
    fun `una pausa en esta sede se ve archivada sin archivar la identidad global`() {
        val maestro = proveedor(id = "prov_1", nombre = "Droguería Central", sedes = 2)
        val local = proveedor(id = "prov_1", nombre = "Droguería Central", activo = false)

        val resultado = AgendaProveedores.combinar(listOf(maestro), listOf(local)).single()

        assertFalse(resultado.activo)
        assertFalse(resultado.archivadoGlobal)
        assertEquals(2, resultado.sedesCompartidas)
    }

    @Test
    fun `una identidad archivada globalmente se ve archivada en todas las sedes`() {
        val maestro = proveedor(id = "prov_1", nombre = "Droguería Central", activo = false, sedes = 0)
        val local = proveedor(id = "prov_1", nombre = "Droguería Central", activo = true)

        val resultado = AgendaProveedores.combinar(listOf(maestro), listOf(local)).single()

        assertFalse(resultado.activo)
        assertTrue(resultado.archivadoGlobal)
    }

    @Test
    fun `una ficha hija sin maestro no se inventa`() {
        val local = proveedor(id = "prov_suelto", nombre = "Proveedor legado", saldo = 5.0)

        val resultado = AgendaProveedores.combinar(emptyList(), listOf(local))

        assertTrue(resultado.isEmpty())
    }

    @Test
    fun `la lista se ordena por nombre sin importar mayusculas`() {
        val lista = AgendaProveedores.combinar(
            maestros = listOf(
                proveedor(id = "b", nombre = "zeta"),
                proveedor(id = "a", nombre = "Alfa")
            ),
            locales = emptyList()
        )

        assertEquals(listOf("Alfa", "zeta"), lista.map { it.nombre })
    }

    @Test
    fun `cuenta solo las sedes activas`() {
        val sedes = mapOf(
            "principal" to mapOf("activo" to true),
            "sede2" to mapOf("activo" to false),
            "sede3" to mapOf("nombre" to "Sede 3")
        )

        assertEquals(2, AgendaProveedores.contarSedesActivas(sedes))
        assertEquals(0, AgendaProveedores.contarSedesActivas(null))
    }

    @Test
    fun `detecta si otra sede sigue usando el proveedor`() {
        val sedes = mapOf(
            "principal" to mapOf("activo" to false),
            "sede2" to mapOf("activo" to true)
        )

        assertTrue(AgendaProveedores.algunaOtraSedeActiva(sedes, "principal"))
        assertFalse(AgendaProveedores.algunaOtraSedeActiva(sedes, "sede2"))
        assertFalse(AgendaProveedores.algunaOtraSedeActiva(mapOf("principal" to mapOf("activo" to false)), "principal"))
    }
}
