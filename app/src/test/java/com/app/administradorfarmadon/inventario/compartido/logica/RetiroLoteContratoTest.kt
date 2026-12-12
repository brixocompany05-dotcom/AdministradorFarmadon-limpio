package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.stockBloqueadoFisico
import com.app.administradorfarmadon.inventario.compartido.modelo.stockDisponibleFisico
import com.app.administradorfarmadon.inventario.compartido.modelo.stockVendible
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Pruebas unitarias JVM del contrato SSOT de retiro sanitario de lotes (R25).
 */
class RetiroLoteContratoTest {

    private val formato = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val hoy = LocalDate.now()

    @Test
    fun `clave determinista normaliza lote y fecha`() {
        val k1 = RetiroLoteContrato.clave("master_1", "  ab-100  ", "2027-08-15")
        val k2 = RetiroLoteContrato.clave("master_1", "AB-100", "08/2027")

        assertEquals(k1, k2)
    }

    @Test
    fun `validaciones puras rechazan parametros incompletos y aceptan completos`() {
        assertNotNull(RetiroLoteContrato.validarParametrosRetiro("f1", "s1", "p1", "L1", "", "DIGEMID"))
        assertNotNull(RetiroLoteContrato.validarParametrosRetiro("f1", "s1", "p1", "L1", "Alerta sanitaria", ""))
        assertNull(RetiroLoteContrato.validarParametrosRetiro("f1", "s1", "p1", "L1", "Alerta sanitaria", "DIGEMID"))

        assertNotNull(RetiroLoteContrato.validarParametrosLiberacion("f1", "s1", "p1", "L1", ""))
        assertNull(RetiroLoteContrato.validarParametrosLiberacion("f1", "s1", "p1", "L1", "Orden actualizada"))
    }

    @Test
    fun `aplicarMarcaLote limpia campos de liberacion previa y activar-liberar mantiene estado honesto`() {
        val data = mutableMapOf<String, Any>(
            "numero" to "L-01",
            "cantidad" to 12.0,
            "cantidadBloqueada" to 3.0,
            "retiroLoteLiberadoEnMs" to 123456L,
            "retiroLoteLiberadoPor" to "Admin Anterior"
        )

        RetiroLoteContrato.aplicarMarcaLote(
            loteData = data,
            clave = "clave_1",
            motivo = "Lote defectuoso",
            fuente = "LABORATORIO",
            responsable = "Supervisor",
            ahoraMs = 999L
        )

        assertTrue(RetiroLoteContrato.estaRetirado(data))
        assertEquals(15.0, RetiroLoteContrato.cantidadFisica(data), 0.001)
        assertEquals("LABORATORIO", data["retiroLoteFuente"])
        assertFalse(data.containsKey("retiroLoteLiberadoEnMs"))
        assertFalse(data.containsKey("retiroLoteLiberadoPor"))

        RetiroLoteContrato.aplicarLiberacionLote(data, responsable = "Dueño", ahoraMs = 2000L)
        assertFalse(RetiroLoteContrato.estaRetirado(data))
        assertEquals(2000L, data["retiroLoteLiberadoEnMs"])
        assertEquals("Dueño", data["retiroLoteLiberadoPor"])
    }

    @Test
    fun `debeLimpiarPrioridad detecta coincidencia por clave id o numero`() {
        val data = mapOf("loteId" to "id_lote_1", "numero" to "L-10")
        assertTrue(RetiroLoteContrato.debeLimpiarPrioridad("L-10", "k_lote", data))
        assertTrue(RetiroLoteContrato.debeLimpiarPrioridad("id_lote_1", "k_lote", data))
        assertFalse(RetiroLoteContrato.debeLimpiarPrioridad("OTRO", "k_lote", data))
    }

    @Test
    fun `resumenStockYFefo excluye lote retirado del disponible y del proximo vencimiento`() {
        val vencRetirado = hoy.plusDays(15).format(DateTimeFormatter.ofPattern("MM/yyyy"))
        val vencActivo = hoy.plusDays(180).format(DateTimeFormatter.ofPattern("MM/yyyy"))
        val lotes = mapOf(
            "L1" to mapOf(
                "numero" to "L1",
                "vencimiento" to vencRetirado,
                "cantidad" to 10.0,
                "cantidadBloqueada" to 0.0,
                "retiroLoteActivo" to true
            ),
            "L2" to mapOf(
                "numero" to "L2",
                "vencimiento" to vencActivo,
                "cantidad" to 5.0,
                "cantidadBloqueada" to 2.0,
                "retiroLoteActivo" to false
            )
        )

        val (disponible, total, proximo) = FechaVencimientoHelper.resumenStockYFefo(lotes)
        assertEquals(5.0, disponible, 0.001)
        assertEquals(17.0, total, 0.001)
        assertEquals(vencActivo, proximo)
    }

    @Test
    fun `molde y valor vendible excluyen lotes retirados`() {
        val loteRetirado = LoteProducto(
            loteId = "L1",
            numero = "L1",
            vencimiento = hoy.plusDays(20).format(formato),
            cantidad = 8.0,
            costoCompraUnitario = 10.0,
            retiroLoteActivo = true
        )
        val loteSano = LoteProducto(
            loteId = "L2",
            numero = "L2",
            vencimiento = hoy.plusDays(120).format(formato),
            cantidad = 4.0,
            costoCompraUnitario = 10.0,
            retiroLoteActivo = false
        )
        val molde = MoldeProductos(
            indice = "prod_1",
            nombre = "Jarabe",
            lotes = mapOf("L1" to loteRetirado, "L2" to loteSano)
        )

        assertFalse(VendibilidadLote.esVendible(loteRetirado))
        assertEquals(VendibilidadLote.MOTIVO_RETIRADO, VendibilidadLote.motivoNoVendible(loteRetirado))
        assertEquals(4.0, molde.stockDisponibleFisico, 0.001)
        assertEquals(4.0, molde.stockVendible, 0.001)
        assertEquals(8.0, molde.stockBloqueadoFisico, 0.001)
        assertEquals(40.0, ValorInventarioHelper.valorDeLotesVendibles(molde.lotes), 0.001)
    }

    @Test
    fun `opcionesParaLoteRetirado excluye volver a venta y conserva devolucion o baja`() {
        val opcionesComercial = ReglasResolucionRetencion.opcionesParaLoteRetirado(
            esMuestra = false,
            puedeDevolverProveedor = true
        )
        assertFalse(OpcionResolucionRetencion.LIBERAR in opcionesComercial)
        assertTrue(OpcionResolucionRetencion.DEVOLVER_PROVEEDOR in opcionesComercial)
        assertTrue(OpcionResolucionRetencion.DAR_DE_BAJA in opcionesComercial)

        val opcionesMuestra = ReglasResolucionRetencion.opcionesParaLoteRetirado(
            esMuestra = true,
            puedeDevolverProveedor = true
        )
        assertFalse(OpcionResolucionRetencion.LIBERAR in opcionesMuestra)
        assertTrue(OpcionResolucionRetencion.DEVOLVER_LABORATORIO in opcionesMuestra)
        assertTrue(OpcionResolucionRetencion.DESCARTAR_MUESTRA in opcionesMuestra)
    }
}
