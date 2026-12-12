package com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica

import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteInfo
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PrecioStock
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.ProductoBase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class VencimientoPrioridadBuscadorPosTest {

    private fun fechaEnDias(diasDesdeHoy: Long): String {
        val hoy = Instant.ofEpochMilli(HoraServidor.ahoraMs())
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        return hoy.plusDays(diasDesdeHoy).format(DateTimeFormatter.ISO_LOCAL_DATE)
    }

    private fun productoConLotes(
        id: String,
        nombre: String,
        precioVenta: Double = 8.50,
        principioActivo: String = "Paracetamol",
        concentracion: String = "500",
        concentracionUnidad: String = "mg",
        lotes: Map<String, LoteProducto>,
        diasAlertaVencimiento: Int = 90
    ): MoldeProductos {
        val pres = PresentacionProducto(
            presentacionId = "pres_$id",
            nombre = "Caja x 10",
            empaque = "Caja",
            cantidad = 10.0,
            unidadMedida = "Und",
            precioventa = precioVenta
        )
        return MoldeProductos(
            productoBase = ProductoBase(
                indice = id,
                nombre = nombre,
                laboratorio = "LabTest",
                principioActivo = principioActivo,
                concentracion = concentracion,
                concentracionUnidad = concentracionUnidad,
                formaFarmaceutica = "Tableta",
                activo = true
            ),
            precioStock = PrecioStock(
                precioCompra = 2.0,
                unidadBase = "Und",
                empaque = "Caja",
                presentacionPrincipalId = pres.presentacionId,
                presentaciones = mutableListOf(pres)
            ),
            loteInfo = LoteInfo(
                lotes = lotes,
                diasAlertaVencimiento = diasAlertaVencimiento
            )
        )
    }

    @Test
    fun detectaProntoAVencerEnBuscadorSoloParaPrimerLoteVendible() {
        val fechaCorta = fechaEnDias(35)
        val prod = productoConLotes(
            id = "p_cerca",
            nombre = "Paracetamol Pronto",
            lotes = mapOf(
                "L_PRONTO" to LoteProducto(
                    loteId = "L_PRONTO",
                    numero = "L1",
                    vencimiento = fechaCorta,
                    cantidad = 20.0,
                    costoCompraUnitario = 2.0
                ),
                "L_LEJOS" to LoteProducto(
                    loteId = "L_LEJOS",
                    numero = "L2",
                    vencimiento = fechaEnDias(400),
                    cantidad = 40.0,
                    costoCompraUnitario = 2.0
                )
            )
        )

        val estado = calcularEstadoVentaPresentacionBuscador(
            producto = prod,
            presentacion = prod.presentaciones.first(),
            carrito = emptyList(),
            simboloMoneda = "S/"
        )

        val esperadoMesAnio = FechaVencimientoHelper.normalizar(fechaCorta)!!
        assertTrue(estado.habilitadoParaAgregar)
        assertEquals("Vence $esperadoMesAnio", estado.prontoAVencerTexto)
        assertNotNull(estado.diasParaVencer)
        assertTrue(estado.diasParaVencer!! in 34..36)
    }

    @Test
    fun ignoraLoteNoVendibleSinStockOMuestraYNoFalsaAlarmaEnVencidos() {
        val prodConMuestraCorta = productoConLotes(
            id = "p_muestra",
            nombre = "Paracetamol Muestra",
            lotes = mapOf(
                "L_MUESTRA" to LoteProducto(
                    loteId = "L_MUESTRA",
                    numero = "LM",
                    vencimiento = fechaEnDias(15),
                    cantidad = 10.0,
                    noValorizado = true
                ),
                "L_NORMAL" to LoteProducto(
                    loteId = "L_NORMAL",
                    numero = "LN",
                    vencimiento = fechaEnDias(500),
                    cantidad = 30.0,
                    costoCompraUnitario = 2.0
                )
            )
        )
        val estadoMuestra = calcularEstadoVentaPresentacionBuscador(
            producto = prodConMuestraCorta,
            presentacion = prodConMuestraCorta.presentaciones.first(),
            carrito = emptyList(),
            simboloMoneda = "S/"
        )
        assertTrue(estadoMuestra.habilitadoParaAgregar)
        assertNull(estadoMuestra.prontoAVencerTexto)

        val prodSoloVencido = productoConLotes(
            id = "p_vencido",
            nombre = "Paracetamol Vencido",
            lotes = mapOf(
                "L_EXP" to LoteProducto(
                    loteId = "L_EXP",
                    numero = "LE",
                    vencimiento = fechaEnDias(-5),
                    cantidad = 20.0,
                    costoCompraUnitario = 2.0
                )
            )
        )
        val estadoVencido = calcularEstadoVentaPresentacionBuscador(
            producto = prodSoloVencido,
            presentacion = prodSoloVencido.presentaciones.first(),
            carrito = emptyList(),
            simboloMoneda = "S/"
        )
        assertFalse(estadoVencido.habilitadoParaAgregar)
        assertNull(estadoVencido.prontoAVencerTexto)
    }

    @Test
    fun equivalentesAlMismoPrecioPriorizanElProximoAVencerYOrdenPorVencerSubeUrgentes() {
        val origen = productoConLotes(
            id = "p_origen",
            nombre = "Panadol 500 mg",
            lotes = emptyMap()
        )
        val eqMismoPrecioLargo = productoConLotes(
            id = "p_largo",
            nombre = "A-Paracetamol Largo",
            precioVenta = 8.50,
            lotes = mapOf(
                "L1" to LoteProducto(
                    numero = "L1",
                    vencimiento = fechaEnDias(600),
                    cantidad = 30.0,
                    costoCompraUnitario = 2.0
                )
            )
        )
        val eqMismoPrecioCorto = productoConLotes(
            id = "p_corto",
            nombre = "Z-Paracetamol Pronto",
            precioVenta = 8.50,
            lotes = mapOf(
                "L2" to LoteProducto(
                    numero = "L2",
                    vencimiento = fechaEnDias(45),
                    cantidad = 30.0,
                    costoCompraUnitario = 2.0
                )
            )
        )
        val eqMasCaroPeroMuyUrgente = productoConLotes(
            id = "p_urgente",
            nombre = "M-Paracetamol Muy Urgente",
            precioVenta = 12.00,
            lotes = mapOf(
                "L3" to LoteProducto(
                    numero = "L3",
                    vencimiento = fechaEnDias(15),
                    cantidad = 30.0,
                    costoCompraUnitario = 2.0
                )
            )
        )

        val res = BuscadorEquivalentesPos.buscarEquivalentes(
            origen = origen,
            candidatos = listOf(origen, eqMismoPrecioLargo, eqMismoPrecioCorto, eqMasCaroPeroMuyUrgente),
            carrito = emptyList(),
            simboloMoneda = "S/"
        )

        assertTrue(res.tieneProximoAVencer)
        assertEquals(3, res.exactos.size)

        // En menor precio (empate S/ 8.50), Z-Paracetamol Pronto (45 días) gana a A-Paracetamol Largo (600 días)
        val porMenorPrecio = BuscadorEquivalentesPos.ordenarPorPrecio(
            res.exactos,
            OrdenPrecioEquivalentes.MENOR_A_MAYOR
        )
        assertEquals(
            listOf("p_corto", "p_largo", "p_urgente"),
            porMenorPrecio.map { it.producto.indice }
        )

        // En "Por vencer", los próximos a vencer suben en orden de urgencia (15 días -> 45 días -> normal)
        val porVencer = BuscadorEquivalentesPos.ordenarPorPrecio(
            res.exactos,
            OrdenPrecioEquivalentes.PROXIMO_A_VENCER
        )
        assertEquals(
            listOf("p_urgente", "p_corto", "p_largo"),
            porVencer.map { it.producto.indice }
        )
    }
}
