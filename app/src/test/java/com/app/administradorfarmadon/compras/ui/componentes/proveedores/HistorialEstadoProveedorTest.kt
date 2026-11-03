package com.app.administradorfarmadon.compras.ui.componentes.proveedores

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pruebas de las etiquetas puras del historial de estados: lo que se muestra a la
 * persona dice exactamente lo que pasó, y lo que no se conoce no se rellena ni se
 * disfraza (R3, F11).
 */
class HistorialEstadoProveedorTest {

    private val formato = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US)

    @Test
    fun `las acciones conocidas se muestran con su etiqueta humana`() {
        assertEquals("Archivado", etiquetaAccionHistorialEstado("ARCHIVADO"))
        assertEquals("Reactivado", etiquetaAccionHistorialEstado("REACTIVADO"))
    }

    @Test
    fun `una accion desconocida se muestra tal cual sin disfrazarla`() {
        assertEquals("SUSPENDIDO", etiquetaAccionHistorialEstado(" SUSPENDIDO "))
    }

    @Test
    fun `la decision sobre los productos se detalla segun el modo`() {
        assertEquals(
            "Productos: conservados con el proveedor",
            detalleProductosHistorialEstado("CONSERVAR", "")
        )
        assertEquals(
            "Productos: transferidos a Droguería Beta",
            detalleProductosHistorialEstado("TRANSFERIR", "Droguería Beta")
        )
        assertEquals(
            "Productos: desvinculados (quedaron sin proveedor)",
            detalleProductosHistorialEstado("DESVINCULAR", "")
        )
    }

    @Test
    fun `sin nombre de destino no se inventa ninguno`() {
        assertEquals(
            "Productos: transferidos a otro proveedor",
            detalleProductosHistorialEstado("TRANSFERIR", "")
        )
    }

    @Test
    fun `sin modo no hay detalle que meter`() {
        assertNull(detalleProductosHistorialEstado("", "Droguería Beta"))
    }

    @Test
    fun `un modo desconocido se muestra tal cual`() {
        assertEquals("Productos: PAUSAR", detalleProductosHistorialEstado("PAUSAR", ""))
    }

    @Test
    fun `una entrada sin fecha se dice tal cual y no se rellena con la de hoy`() {
        assertEquals("sin fecha registrada", textoFechaHistorialEstado(0L, formato))
    }

    @Test
    fun `la fecha registrada se formatea con el formato de la ficha`() {
        val fechaMs = 1_700_000_000_000L

        assertEquals(formato.format(Date(fechaMs)), textoFechaHistorialEstado(fechaMs, formato))
    }
}
