package com.app.administradorfarmadon.inventario.ajustesinventario

import com.app.administradorfarmadon.inventario.ajustesinventario.datos.IntentoAjustePendienteStore
import com.app.administradorfarmadon.inventario.ajustesinventario.datos.IntentoAjustePersistido
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * La memoria local del intento sin confirmar conserva ida y vuelta todos sus
 * campos: tras cerrarse la app, el reintento sigue siendo exactamente el mismo
 * y la nube puede reconocerlo en vez de duplicarlo (R9, R26).
 */
class IntentoAjustePendienteStoreTest {

    @Test
    fun `ida y vuelta conserva una salida pendiente`() {
        val intento = salidaPendiente()
        val vuelta = IntentoAjustePendienteStore.decodificarIntento(
            IntentoAjustePendienteStore.codificarIntento(intento)
        )
        assertEquals(intento, vuelta)
    }

    @Test
    fun `ida y vuelta conserva una entrada con vencimiento y costo`() {
        val intento = IntentoAjustePersistido(
            esSalida = false,
            idem = "idem-entrada",
            farmaciaId = "FARMACIA_TEST",
            productoId = "prod-2",
            sucursalId = "SUC_CENTRAL",
            mensajeError = "No se pudo confirmar si se guardó el ajuste.",
            loteNumero = "L7",
            cantidad = 12.0,
            tipo = "INGRESO",
            motivo = "Carga inicial",
            vencimiento = "12/2030",
            costoUnitario = 3.5
        )
        val vuelta = IntentoAjustePendienteStore.decodificarIntento(
            IntentoAjustePendienteStore.codificarIntento(intento)
        )
        assertEquals(intento, vuelta)
    }

    @Test
    fun `una linea danada o incompleta se descarta`() {
        val sep = "\u001F"
        assertNull(IntentoAjustePendienteStore.decodificarIntento(""))
        assertNull(IntentoAjustePendienteStore.decodificarIntento("S${sep}solo${sep}tres"))
        assertNull(
            IntentoAjustePendienteStore.decodificarIntento(
                "Z${sep}idem${sep}FARMACIA${sep}prod${sep}SUC${sep}aviso${sep}L1${sep}2.0${sep}MERMA${sep}Rotura${sep}${sep}0.0"
            )
        )
        assertNull(
            IntentoAjustePendienteStore.decodificarIntento(
                "S${sep}idem${sep}FARMACIA${sep}prod${sep}SUC${sep}aviso${sep}L1${sep}no-numero${sep}MERMA${sep}Rotura${sep}${sep}0.0"
            )
        )
    }

    @Test
    fun `un texto con el separador interno no parte el campo`() {
        val intento = salidaPendiente().copy(motivo = "Ro\u001Ftura")
        val vuelta = IntentoAjustePendienteStore.decodificarIntento(
            IntentoAjustePendienteStore.codificarIntento(intento)
        )
        assertEquals("Ro tura", vuelta?.motivo)
    }

    @Test
    fun `descarta numeros invalidos y un contexto incompleto`() {
        val sep = "\u001F"
        fun linea(
            flujo: String = "E",
            idem: String = "idem",
            farmacia: String = "FARMACIA",
            producto: String = "prod",
            sucursal: String = "SUC",
            mensaje: String = "aviso",
            lote: String = "L1",
            cantidad: String = "2.0",
            tipo: String = "SOBRANTE",
            motivo: String = "Rotura",
            vencimiento: String = "12/2030",
            costo: String = "0.0"
        ): String = listOf(
            flujo, idem, farmacia, producto, sucursal, mensaje,
            lote, cantidad, tipo, motivo, vencimiento, costo
        ).joinToString(sep)

        // Números que romperían el stock o la contabilidad (R3).
        assertNull(IntentoAjustePendienteStore.decodificarIntento(linea(cantidad = "NaN")))
        assertNull(IntentoAjustePendienteStore.decodificarIntento(linea(cantidad = "Infinity")))
        assertNull(IntentoAjustePendienteStore.decodificarIntento(linea(cantidad = "0.0")))
        assertNull(IntentoAjustePendienteStore.decodificarIntento(linea(cantidad = "-2.0")))
        assertNull(IntentoAjustePendienteStore.decodificarIntento(linea(costo = "NaN")))
        assertNull(IntentoAjustePendienteStore.decodificarIntento(linea(costo = "Infinity")))
        assertNull(IntentoAjustePendienteStore.decodificarIntento(linea(costo = "-1.0")))

        // Sin contexto, lote, tipo, motivo o vencimiento no hay intento reconstruible (R1).
        assertNull(IntentoAjustePendienteStore.decodificarIntento(linea(farmacia = "")))
        assertNull(IntentoAjustePendienteStore.decodificarIntento(linea(producto = " ")))
        assertNull(IntentoAjustePendienteStore.decodificarIntento(linea(sucursal = "")))
        assertNull(IntentoAjustePendienteStore.decodificarIntento(linea(lote = "")))
        assertNull(IntentoAjustePendienteStore.decodificarIntento(linea(tipo = "")))
        assertNull(IntentoAjustePendienteStore.decodificarIntento(linea(motivo = "")))
        assertNull(IntentoAjustePendienteStore.decodificarIntento(linea(vencimiento = "")))

        // Una salida no lleva vencimiento: sigue siendo válida.
        assertNotNull(
            IntentoAjustePendienteStore.decodificarIntento(
                linea(flujo = "S", tipo = "MERMA", vencimiento = "")
            )
        )
    }

    private fun salidaPendiente(): IntentoAjustePersistido =
        IntentoAjustePersistido(
            esSalida = true,
            idem = "idem-salida",
            farmaciaId = "FARMACIA_TEST",
            productoId = "prod-1",
            sucursalId = "SUC_CENTRAL",
            mensajeError = "No se pudo confirmar si se guardó el ajuste.",
            loteNumero = "L1",
            cantidad = 2.5,
            tipo = "MERMA",
            motivo = "Rotura"
        )
}
