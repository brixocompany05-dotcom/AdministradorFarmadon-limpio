package com.app.administradorfarmadon.inventario.compartido.datos

import com.google.firebase.Timestamp
import io.mockk.mockk
import org.junit.Assert.*
import org.junit.Test
import java.util.Date

/**
 * Forma única del vínculo con proveedor: la puerta y la auto-vinculación
 * escriben los mismos campos y el mismo historial, sin divergir.
 */
class VinculoProveedorFormaTest {

    private val repo = ProveedorRepository(mockk(relaxed = true))

    @Test
    fun `historial trae sus seis datos`() {
        val entrada = ProveedorRepository.entradaHistorialVinculo(
            proveedorId = "p1",
            proveedorNombre = "Droguería X",
            hastaEl = Timestamp(Date(1L)),
            cambiadoPorEmail = "a@f.pe",
            accion = "ASIGNACION_PROVEEDOR",
            operacionId = "op-1"
        )
        assertEquals(setOf("proveedorId", "proveedorNombre", "hastaEl", "cambiadoPorEmail", "accion", "operacionId"), entrada.keys)
        assertEquals("p1", entrada["proveedorId"])
        assertEquals("Droguería X", entrada["proveedorNombre"])
        assertEquals("ASIGNACION_PROVEEDOR", entrada["accion"])
        assertEquals("op-1", entrada["operacionId"])
    }

    @Test
    fun `campos traen espejos limpieza e historial`() {
        val entrada = ProveedorRepository.entradaHistorialVinculo(
            proveedorId = "p1",
            proveedorNombre = "Droguería X",
            hastaEl = Timestamp(Date(1L)),
            cambiadoPorEmail = "a@f.pe",
            accion = "ASIGNACION_PROVEEDOR",
            operacionId = "op-1"
        )
        val campos = ProveedorRepository.camposVinculo("p1", "Droguería X", entrada)
        assertEquals(
            setOf("proveedorId", "proveedorNombre", "proveedor", "proveedorBaseNombre", "distribuidor", "historialProveedores"),
            campos.keys
        )
        assertEquals("p1", campos["proveedorId"])
        assertEquals("Droguería X", campos["proveedorNombre"])
        assertEquals("Droguería X", campos["proveedor"])
        assertNotNull(campos["proveedorBaseNombre"])
        assertNotNull(campos["distribuidor"])
        assertNotNull(campos["historialProveedores"])
    }

    @Test
    fun `auditoria repite el mismo id cuando se reintenta el mismo bloque`() {
        val primero = repo.idAuditoriaBloque("op-abc", 0)
        val reintento = repo.idAuditoriaBloque("op-abc", 0)

        assertEquals("op-abc-bloque-0", primero)
        assertEquals(primero, reintento)
    }

    @Test
    fun `auditoria distingue cada bloque del mismo intento`() {
        val bloque0 = repo.idAuditoriaBloque("op-abc", 0)
        val bloque1 = repo.idAuditoriaBloque("op-abc", 1)

        assertEquals("op-abc-bloque-1", bloque1)
        assertNotEquals(bloque0, bloque1)
    }
}
