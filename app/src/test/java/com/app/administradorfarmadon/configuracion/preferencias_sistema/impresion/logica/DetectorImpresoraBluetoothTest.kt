package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias puras de [DetectorImpresoraBluetooth] (Padre canónico R25).
 */
class DetectorImpresoraBluetoothTest {

    @Test
    fun `adopta automaticamente la impresora Bluetooth al conectarse si la caja no tenia ninguna`() {
        val impresoraConectada = CandidatoImpresoraBt(
            nombre = "MTP-II Thermal Printer",
            mac = "AA:BB:CC:DD:EE:01",
            majorDeviceClass = DetectorImpresoraBluetooth.BT_MAJOR_IMAGING,
            vinculado = true
        )

        val decision = DetectorImpresoraBluetooth.evaluarEstadoTerminal(
            macGuardada = "",
            nombreGuardado = "",
            anchoPapelMm = 80,
            impresionAutomatica = true,
            bluetoothDisponible = true,
            bluetoothEncendido = true,
            permisoConcedido = true,
            vinculados = listOf(impresoraConectada),
            candidatoRecienConectado = impresoraConectada
        )

        assertNotNull(decision.impresoraAutoAdoptada)
        assertEquals("AA:BB:CC:DD:EE:01", decision.estado.mac)
        assertEquals("MTP-II Thermal Printer", decision.estado.nombre)
        assertEquals(EstadoConexionImpresora.CONECTADA, decision.estado.estadoConexion)
        assertFalse(decision.estado.tieneProblemaConexion)
    }

    @Test
    fun `no confunde audifonos teclados ni pistolas lectoras con una impresora`() {
        val audifono = CandidatoImpresoraBt(
            nombre = "Galaxy Buds2",
            mac = "11:22:33:44:55:01",
            majorDeviceClass = DetectorImpresoraBluetooth.BT_MAJOR_AUDIO_VIDEO
        )
        val teclado = CandidatoImpresoraBt(
            nombre = "Logitech K380 Keyboard",
            mac = "11:22:33:44:55:02",
            majorDeviceClass = DetectorImpresoraBluetooth.BT_MAJOR_PERIPHERAL
        )
        val pistola = CandidatoImpresoraBt(
            nombre = "Honeywell Barcode Scanner",
            mac = "11:22:33:44:55:03",
            majorDeviceClass = DetectorImpresoraBluetooth.BT_MAJOR_IMAGING
        )

        assertFalse(DetectorImpresoraBluetooth.esImpresoraTermica(audifono))
        assertFalse(DetectorImpresoraBluetooth.esImpresoraTermica(teclado))
        assertFalse(DetectorImpresoraBluetooth.esImpresoraTermica(pistola))
    }

    @Test
    fun `busqueda manual muestra impresoras reales y excluye celulares televisores y audifonos`() {
        val impresoraTermica = CandidatoImpresoraBt(
            nombre = "PT-210",
            mac = "AA:BB:CC:DD:EE:10",
            majorDeviceClass = DetectorImpresoraBluetooth.BT_MAJOR_UNCATEGORIZED
        )
        val celular = CandidatoImpresoraBt(
            nombre = "Galaxy S23",
            mac = "AA:BB:CC:DD:EE:11",
            majorDeviceClass = DetectorImpresoraBluetooth.BT_MAJOR_PHONE
        )
        val televisor = CandidatoImpresoraBt(
            nombre = "[TV] Samsung 55",
            mac = "AA:BB:CC:DD:EE:12",
            majorDeviceClass = DetectorImpresoraBluetooth.BT_MAJOR_UNCATEGORIZED
        )
        val sinNombre = CandidatoImpresoraBt(
            nombre = "AA:BB:CC:DD:EE:13",
            mac = "AA:BB:CC:DD:EE:13",
            majorDeviceClass = DetectorImpresoraBluetooth.BT_MAJOR_IMAGING
        )

        assertTrue(DetectorImpresoraBluetooth.esCandidatoMostrableEnBusqueda(impresoraTermica))
        assertFalse(DetectorImpresoraBluetooth.esCandidatoMostrableEnBusqueda(celular))
        assertFalse(DetectorImpresoraBluetooth.esCandidatoMostrableEnBusqueda(televisor))
        assertFalse(DetectorImpresoraBluetooth.esCandidatoMostrableEnBusqueda(sinNombre))
    }

    @Test
    fun `informa conexion perdida cuando la impresora asignada deja de responder`() {
        val miImpresora = CandidatoImpresoraBt(
            nombre = "Xprinter XP-365B",
            mac = "AA:BB:CC:DD:EE:99",
            majorDeviceClass = DetectorImpresoraBluetooth.BT_MAJOR_IMAGING,
            vinculado = true
        )

        val decision = DetectorImpresoraBluetooth.evaluarEstadoTerminal(
            macGuardada = "AA:BB:CC:DD:EE:99",
            nombreGuardado = "Xprinter XP-365B",
            anchoPapelMm = 80,
            impresionAutomatica = true,
            bluetoothDisponible = true,
            bluetoothEncendido = true,
            permisoConcedido = true,
            vinculados = listOf(miImpresora),
            macConFalloReciente = "AA:BB:CC:DD:EE:99",
            motivoFalloReciente = "Se perdió la conexión con Xprinter XP-365B. Verifica que esté encendida."
        )

        assertNull(decision.impresoraAutoAdoptada)
        assertTrue(decision.estado.tieneImpresoraAsignada)
        assertTrue(decision.estado.tieneProblemaConexion)
        assertEquals(EstadoConexionImpresora.CONEXION_PERDIDA, decision.estado.estadoConexion)
    }

    @Test
    fun `informa bluetooth apagado cuando se apaga el bluetooth de la tablet`() {
        val decision = DetectorImpresoraBluetooth.evaluarEstadoTerminal(
            macGuardada = "AA:BB:CC:DD:EE:99",
            nombreGuardado = "Xprinter XP-365B",
            anchoPapelMm = 80,
            impresionAutomatica = false,
            bluetoothDisponible = true,
            bluetoothEncendido = false,
            permisoConcedido = true,
            vinculados = emptyList()
        )

        assertTrue(decision.estado.tieneImpresoraAsignada)
        assertTrue(decision.estado.tieneProblemaConexion)
        assertEquals(EstadoConexionImpresora.BLUETOOTH_APAGADO, decision.estado.estadoConexion)
    }
}
