package com.app.administradorfarmadon.inventario.compartido.logica

import org.junit.Assert.*
import org.junit.Test

/**
 * Padre de proveedor: ficha, reservas, baja y reactivación con la misma forma.
 */
class ProveedorContratoTest {

    @Test
    fun `la ficha local nace solo con operacion y saldo cero`() {
        val ficha = ProveedorContrato.fichaLocalCreacion("p1", 80.0)

        assertEquals(ProveedorContrato.LLAVES_FICHA_LOCAL_CREACION, ficha.keys.toList())
        assertEquals("p1", ficha["maestroId"])
        assertEquals(80.0, ficha["montoMinimoPedido"])
        assertEquals(0.0, ficha["saldoAFavor"])
        assertEquals(true, ficha["activo"])
        assertFalse(ficha.containsKey("nombre"))
        assertFalse(ficha.containsKey("nombreKey"))
        assertFalse(ficha.containsKey("idFiscal"))
        assertFalse(ficha.containsKey("contacto"))
        assertFalse(ficha.containsKey("telefono"))
        assertFalse(ficha.containsKey("email"))
        assertFalse(ficha.containsKey("direccion"))
    }

    @Test
    fun `la edicion local solo envia el minimo si cambio`() {
        val foto = mapOf<String, Any?>("montoMinimoPedido" to 80.0)

        val sinCambio = ProveedorContrato.fichaLocalEdicionParcial("p1", 80.0, foto)
        assertEquals(setOf("maestroId", "actualizadoEl"), sinCambio.keys)

        val cambiado = ProveedorContrato.fichaLocalEdicionParcial("p1", 120.0, foto)
        assertEquals(setOf("maestroId", "actualizadoEl", "montoMinimoPedido"), cambiado.keys)
        assertEquals(120.0, cambiado["montoMinimoPedido"])
        assertFalse(cambiado.containsKey("nombre"))
        assertFalse(cambiado.containsKey("saldoAFavor"))
    }

    @Test
    fun `reservas marcan creacion o actualizacion`() {
        val ahora = com.google.firebase.Timestamp.now()
        val nombreNueva = ProveedorContrato.reservaNombre("p1", ahora, true)
        assertEquals(setOf("proveedorId", "creadoEl"), nombreNueva.keys)
        val nombreEditada = ProveedorContrato.reservaNombre("p1", ahora, false)
        assertEquals(setOf("proveedorId", "actualizadoEl"), nombreEditada.keys)
        val rucNueva = ProveedorContrato.reservaRuc("p1", "X", ahora, true)
        assertEquals(setOf("proveedorId", "nombre", "creadoEl"), rucNueva.keys)
        val rucEditada = ProveedorContrato.reservaRuc("p1", "X", ahora, false)
        assertEquals(setOf("proveedorId", "nombre", "actualizadoEl"), rucEditada.keys)
    }

    @Test
    fun `baja archiva y reactivar limpia el espejo sin borrar el historial`() {
        val baja = ProveedorContrato.fichaBaja(
            modo = ProveedorContrato.ModoBaja.TRANSFERIR,
            destinoId = "prov-destino",
            operacionId = "op-900",
            totalProductos = 900,
            ahoraMs = 7L,
            usuarioEmail = "a@f.pe"
        )
        assertEquals(ProveedorContrato.LLAVES_BAJA, baja.keys.toList())
        assertEquals(false, baja["activo"])
        assertEquals(7L, baja["desactivadoElMs"])
        assertEquals("TRANSFERIR", baja["bajaModo"])
        assertEquals("prov-destino", baja["bajaDestinoId"])
        assertEquals("op-900", baja["bajaOperacionId"])
        assertEquals(900, baja["bajaTotalProductos"])
        assertTrue(baja.containsKey(ProveedorContrato.CAMPO_HISTORIAL_ESTADO))

        val alta = ProveedorContrato.fichaReactivar(ahoraMs = 9L, usuarioEmail = "b@f.pe")
        assertEquals(ProveedorContrato.LLAVES_REACTIVAR, alta.keys.toList())
        assertEquals(true, alta["activo"])
        assertEquals(0L, alta["desactivadoElMs"])
        assertTrue(alta.containsKey(ProveedorContrato.CAMPO_HISTORIAL_ESTADO))
    }

    @Test
    fun `entrada de historial de estado guarda quien cuando y que paso`() {
        val entrada = ProveedorContrato.entradaHistorialEstado(
            accion = ProveedorContrato.ACCION_ARCHIVADO,
            usuarioEmail = "  a@f.pe ",
            ahoraMs = 7L,
            modo = "CONSERVAR"
        )
        assertEquals(ProveedorContrato.ACCION_ARCHIVADO, entrada["accion"])
        assertEquals("a@f.pe", entrada["usuarioEmail"])
        assertEquals("CONSERVAR", entrada["modo"])
        assertEquals("", entrada["destinoId"])
        assertTrue(entrada["fecha"] is com.google.firebase.Timestamp)
        assertEquals(
            7L,
            (entrada["fecha"] as com.google.firebase.Timestamp).toDate().time
        )
    }

    @Test
    fun `llave de nombre es la misma para todos los caminos`() {
        assertEquals("DISTRIBUIDORA - SANITAS", ProveedorContrato.llaveNombre("  distribuidora /  sanitas "))
    }
}
