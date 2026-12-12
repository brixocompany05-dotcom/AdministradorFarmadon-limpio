package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.logica.VendibilidadLote
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Pruebas unitarias para el ordenamiento y resolución del lote a consumir (R25, F2, F10).
 *
 * Garantiza que:
 * 1. El lote a consumir siempre se posicione de PRIMERO en la lista de lotes.
 * 2. Un lote agotado o vencido antiguo sin stock jamás le quite el puesto #1 al lote vendible en dispensación.
 * 3. La prioridad manual fije al lote de primero, y al quitarla el lote FEFO retome el primer lugar.
 */
class ProductDetailOrdenLotesTest {

    private val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val hoy = LocalDate.now()

    private fun crearLote(
        id: String,
        numero: String,
        diasOffset: Long,
        cantidad: Double,
        cantidadBloqueada: Double = 0.0,
        costo: Double = 5.0,
        noValorizado: Boolean = false
    ): LoteProducto {
        val fecha = hoy.plusDays(diasOffset).format(fmt)
        return LoteProducto(
            loteId = id,
            numero = numero,
            vencimiento = fecha,
            cantidad = cantidad,
            cantidadBloqueada = cantidadBloqueada,
            costoCompraUnitario = costo,
            costoUltimoIngreso = costo,
            noValorizado = noValorizado
        )
    }

    @Test
    fun `lote a consumir en FEFO automatico se posiciona de primero sobre lotes vencidos o agotados`() {
        val loteAgotadoViejo = crearLote("L-VIEJO", "L001", diasOffset = -180, cantidad = 0.0)
        val loteVencidoSinVenta = crearLote("L-VENCIDO", "L002", diasOffset = -30, cantidad = 0.0)
        val loteFefoVendible1 = crearLote("L-FEFO-1", "L003", diasOffset = 15, cantidad = 20.0)
        val loteFefoVendible2 = crearLote("L-FEFO-2", "L004", diasOffset = 60, cantidad = 50.0)

        val lotes = listOf(loteAgotadoViejo, loteFefoVendible2, loteVencidoSinVenta, loteFefoVendible1)

        val ordenados = ProductDetailMapper.ordenarLotesParaConsumo(
            lotes = lotes,
            prioridadId = "",
            fefoAutomatico = true
        )

        // El lote a consumir activo (FEFO con stock) DEBE ser el puesto #1.
        // El resto queda por vencimiento más cercano; los agotados/vencidos
        // conservan su fecha real y la tabla los oculta con sus filtros.
        assertEquals("El lote vendible más próximo debe estar de primero", "L-FEFO-1", ordenados[0].loteId)
        assertEquals("El agotado más antiguo sigue por su fecha", "L-VIEJO", ordenados[1].loteId)
        assertEquals("El vencido sin venta sigue por su fecha", "L-VENCIDO", ordenados[2].loteId)
        assertEquals("El segundo vendible queda después por su fecha", "L-FEFO-2", ordenados[3].loteId)
    }

    @Test
    fun `lote prioritario manual se posiciona de primero sobre lote FEFO`() {
        val loteFefo = crearLote("L-FEFO", "L001", diasOffset = 10, cantidad = 30.0)
        val lotePrioritario = crearLote("L-PRIORITARIO", "L002", diasOffset = 90, cantidad = 15.0)
        val loteTercero = crearLote("L-3", "L003", diasOffset = 120, cantidad = 40.0)

        val lotes = listOf(loteFefo, lotePrioritario, loteTercero)

        val ordenados = ProductDetailMapper.ordenarLotesParaConsumo(
            lotes = lotes,
            prioridadId = "L-PRIORITARIO",
            fefoAutomatico = false
        )

        assertEquals("El lote asignado como prioritario debe estar de primero", "L-PRIORITARIO", ordenados[0].loteId)
        assertEquals("El lote FEFO debe estar de segundo", "L-FEFO", ordenados[1].loteId)
        assertEquals("El lote más lejano debe estar de tercero", "L-3", ordenados[2].loteId)
    }

    @Test
    fun `al volver a FEFO automatico el lote mas proximo vuelve al puesto 1`() {
        val loteFefo = crearLote("L-FEFO", "L001", diasOffset = 10, cantidad = 30.0)
        val loteAnteriorPrioridad = crearLote("L-EX-PRIORITARIO", "L002", diasOffset = 90, cantidad = 15.0)

        val lotes = listOf(loteAnteriorPrioridad, loteFefo)

        val ordenados = ProductDetailMapper.ordenarLotesParaConsumo(
            lotes = lotes,
            prioridadId = "",
            fefoAutomatico = true
        )

        assertEquals("Al volver a FEFO, L-FEFO debe volver al puesto 1", "L-FEFO", ordenados[0].loteId)
        assertEquals("L-EX-PRIORITARIO pasa a la segunda posición", "L-EX-PRIORITARIO", ordenados[1].loteId)
    }

    @Test
    fun `un lote nuevo con vencimiento mas cercano pasa a primero y el anterior baja a segundo`() {
        val loteAnterior = crearLote("L-ANTES", "L001", diasOffset = 60, cantidad = 20.0)
        val loteLejano = crearLote("L-LEJOS", "L002", diasOffset = 200, cantidad = 20.0)

        val antesDelIngreso = ProductDetailMapper.ordenarLotesParaConsumo(
            lotes = listOf(loteAnterior, loteLejano),
            prioridadId = "",
            fefoAutomatico = true
        )
        assertEquals("Sin nada nuevo, sale primero el de 60 días", "L-ANTES", antesDelIngreso[0].loteId)

        val loteNuevo = crearLote("L-NUEVO", "L003", diasOffset = 10, cantidad = 15.0)
        val despuesDelIngreso = ProductDetailMapper.ordenarLotesParaConsumo(
            lotes = listOf(loteAnterior, loteLejano, loteNuevo),
            prioridadId = "",
            fefoAutomatico = true
        )

        assertEquals("El ingreso con vencimiento más cercano toma el primer lugar", "L-NUEVO", despuesDelIngreso[0].loteId)
        assertEquals("El que era primero baja a segundo sin perder su lugar de espera", "L-ANTES", despuesDelIngreso[1].loteId)
        assertEquals("El más lejano queda último", "L-LEJOS", despuesDelIngreso[2].loteId)
    }

    @Test
    fun `si el lote en uso se agota el siguiente mas cercano toma el turno`() {
        val agotado = crearLote("L-AGOTADO", "L001", diasOffset = 10, cantidad = 0.0)
        val siguiente = crearLote("L-SIGUIENTE", "L002", diasOffset = 40, cantidad = 12.0)
        val lejano = crearLote("L-LEJANO", "L003", diasOffset = 90, cantidad = 12.0)

        val enUso = ProductDetailMapper.resolverLoteEnConsumo(
            lotes = listOf(agotado, siguiente, lejano),
            prioridadId = "",
            fefoAutomatico = true
        )

        assertEquals("El lote vacío ya no puede ser el que sale", "L-SIGUIENTE", enUso?.loteId)

        val ordenados = ProductDetailMapper.ordenarLotesParaConsumo(
            lotes = listOf(agotado, siguiente, lejano),
            prioridadId = "",
            fefoAutomatico = true
        )
        assertEquals("El siguiente más cercano se dibuja de primero", "L-SIGUIENTE", ordenados[0].loteId)
    }

    @Test
    fun `una muestra mas proxima a vencer no se anuncia como la que sale primero`() {
        val muestra = crearLote(
            id = "L-MUESTRA",
            numero = "L001",
            diasOffset = 5,
            cantidad = 10.0,
            costo = 0.0,
            noValorizado = true
        )
        val comercial = crearLote("L-COMERCIAL", "L002", diasOffset = 30, cantidad = 10.0)

        val enUso = ProductDetailMapper.resolverLoteEnConsumo(
            lotes = listOf(muestra, comercial),
            prioridadId = "",
            fefoAutomatico = true
        )
        assertEquals("La caja entrega el lote comercial, no la muestra", "L-COMERCIAL", enUso?.loteId)

        val ordenados = ProductDetailMapper.ordenarLotesParaConsumo(
            lotes = listOf(muestra, comercial),
            prioridadId = "",
            fefoAutomatico = true
        )
        assertEquals("El lote que sí se vende va de primero", "L-COMERCIAL", ordenados[0].loteId)
        assertEquals("La muestra queda visible pero después", "L-MUESTRA", ordenados[1].loteId)
    }

    @Test
    fun `un lote sin costo propio depende del costo de referencia del producto`() {
        val sinCosto = crearLote(
            id = "L-SIN-COSTO",
            numero = "L001",
            diasOffset = 5,
            cantidad = 10.0,
            costo = 0.0
        )

        val sinReferencia = ProductDetailMapper.resolverLoteEnConsumo(
            lotes = listOf(sinCosto),
            prioridadId = "",
            fefoAutomatico = true,
            precioCompraReferencia = 0.0
        )
        assertEquals("Sin costo real ni de referencia no hay lote vendible", null, sinReferencia)

        val conReferencia = ProductDetailMapper.resolverLoteEnConsumo(
            lotes = listOf(sinCosto),
            prioridadId = "",
            fefoAutomatico = true,
            precioCompraReferencia = 3.50
        )
        assertEquals("Con costo de referencia del producto sí se vende", "L-SIN-COSTO", conReferencia?.loteId)
    }

    @Test
    fun `el primer lote vendible de la tabla coincide con el que resuelve la caja`() {
        val agotado = crearLote("L-AGOTADO", "L001", diasOffset = 5, cantidad = 0.0)
        val muestra = crearLote(
            id = "L-MUESTRA",
            numero = "L002",
            diasOffset = 10,
            cantidad = 10.0,
            costo = 0.0,
            noValorizado = true
        )
        val comercial = crearLote("L-COMERCIAL", "L003", diasOffset = 30, cantidad = 12.0)
        val prioritario = crearLote("L-PRIORITARIO", "L004", diasOffset = 90, cantidad = 8.0)
        val sinCosto = crearLote(
            id = "L-SIN-COSTO",
            numero = "L005",
            diasOffset = 20,
            cantidad = 6.0,
            costo = 0.0
        )

        val casos = listOf(
            listOf(agotado, muestra, comercial) to Triple("", true, 0.0),
            listOf(comercial, prioritario, muestra) to Triple("L-PRIORITARIO", false, 0.0),
            listOf(comercial, prioritario, muestra) to Triple("L-MUESTRA", false, 0.0),
            listOf(sinCosto) to Triple("", true, 0.0),
            listOf(sinCosto, comercial) to Triple("", true, 3.50)
        )

        casos.forEach { (lotes, configuracion) ->
            val (prioridad, fefo, referencia) = configuracion
            val esperado = ProductDetailMapper.resolverLoteEnConsumo(
                lotes = lotes,
                prioridadId = prioridad,
                fefoAutomatico = fefo,
                precioCompraReferencia = referencia
            )
            val ordenados = ProductDetailMapper.ordenarLotesParaConsumo(
                lotes = lotes,
                prioridadId = prioridad,
                fefoAutomatico = fefo,
                precioCompraReferencia = referencia
            )
            val derivado = ordenados.firstOrNull {
                VendibilidadLote.esVendible(it, referencia)
            }

            assertEquals(
                "La tabla debe señalar el mismo lote activo que la caja",
                esperado?.loteId,
                derivado?.loteId
            )
        }
    }
}
