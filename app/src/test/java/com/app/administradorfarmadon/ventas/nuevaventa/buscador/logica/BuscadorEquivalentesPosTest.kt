package com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteInfo
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PrecioStock
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.ProductoBase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BuscadorEquivalentesPosTest {

    private fun productoClinico(
        id: String,
        nombre: String,
        laboratorio: String = "Genfar",
        principioActivo: String = "",
        principiosActivos: List<PrincipioActivoProducto> = emptyList(),
        concentracion: String = "",
        concentracionUnidad: String = "",
        formaFarmaceutica: String = "Tableta",
        activo: Boolean = true,
        stock: Double = 20.0,
        precioVenta: Double = 5.0,
        cantidadPres: Double = 10.0,
        precioCompra: Double = 2.0
    ): MoldeProductos {
        val pres = PresentacionProducto(
            presentacionId = "pres_$id",
            nombre = if (cantidadPres > 1) "Caja x ${cantidadPres.toInt()}" else "Unidad",
            empaque = "Caja",
            cantidad = cantidadPres,
            unidadMedida = "Und",
            precioventa = precioVenta
        )
        return MoldeProductos(
            productoBase = ProductoBase(
                indice = id,
                nombre = nombre,
                laboratorio = laboratorio,
                principioActivo = principioActivo,
                principiosActivos = principiosActivos,
                concentracion = concentracion,
                concentracionUnidad = concentracionUnidad,
                formaFarmaceutica = formaFarmaceutica,
                activo = activo
            ),
            precioStock = PrecioStock(
                precioCompra = precioCompra,
                unidadBase = "Und",
                empaque = "Caja",
                presentacionPrincipalId = pres.presentacionId,
                presentaciones = mutableListOf(pres)
            ),
            loteInfo = LoteInfo(
                lotes = if (stock > 0.0) {
                    mapOf(
                        "L1" to LoteProducto(
                            numero = "L1",
                            vencimiento = "2030-12-31",
                            cantidad = stock * cantidadPres,
                            costoCompraUnitario = precioCompra
                        )
                    )
                } else {
                    emptyMap()
                }
            )
        )
    }

    @Test
    fun encuentraExactosOrdenadosPorMenorPrecioPorUnidadYExcluyeSinStock() {
        val origen = productoClinico(
            id = "p_panadol",
            nombre = "Panadol 500 mg",
            laboratorio = "GSK",
            principioActivo = "Paracetamol",
            concentracion = "500",
            concentracionUnidad = "mg",
            formaFarmaceutica = "Tableta",
            stock = 0.0,
            precioVenta = 12.0,
            cantidadPres = 10.0
        )
        val genericoCaro = productoClinico(
            id = "p_gen_caro",
            nombre = "Paracetamol Portgal 500 mg",
            laboratorio = "Portugal",
            principioActivo = "Paracetamol",
            concentracion = "0.5",
            concentracionUnidad = "g",
            formaFarmaceutica = "Comprimido",
            stock = 30.0,
            precioVenta = 4.0,
            cantidadPres = 10.0
        )
        val genericoEconomico = productoClinico(
            id = "p_gen_eco",
            nombre = "Paracetamol Genfar 500 mg",
            laboratorio = "Genfar",
            principioActivo = "Paracetamol",
            concentracion = "500",
            concentracionUnidad = "mg",
            formaFarmaceutica = "Cápsula",
            stock = 100.0,
            precioVenta = 10.0,
            cantidadPres = 100.0
        )
        val agotado = productoClinico(
            id = "p_agotado",
            nombre = "Paracetamol Sin Stock",
            principioActivo = "Paracetamol",
            concentracion = "500",
            concentracionUnidad = "mg",
            stock = 0.0
        )
        val pausado = productoClinico(
            id = "p_pausado",
            nombre = "Paracetamol Pausado",
            principioActivo = "Paracetamol",
            concentracion = "500",
            concentracionUnidad = "mg",
            activo = false,
            stock = 50.0
        )

        val res = BuscadorEquivalentesPos.buscarEquivalentes(
            origen = origen,
            candidatos = listOf(origen, genericoCaro, genericoEconomico, agotado, pausado)
        )

        assertEquals(2, res.exactos.size)
        assertTrue(res.relacionados.isEmpty())
        assertEquals("p_gen_caro", res.exactos[0].producto.indice)
        assertEquals(4.0, res.exactos[0].precioPresentacion, 0.001)
        assertEquals("p_gen_eco", res.exactos[1].producto.indice)
    }

    @Test
    fun noMezclaMonodrogaConCombinadoYNuncaSugiereDistintaConcentracionComoExacto() {
        val origen = productoClinico(
            id = "p_amoxi",
            nombre = "Amoxicilina 500 mg",
            principiosActivos = listOf(
                PrincipioActivoProducto(nombre = "Amoxicilina", concentracion = "500 mg", principal = true)
            ),
            formaFarmaceutica = "Cápsula",
            stock = 0.0
        )
        val combinado = productoClinico(
            id = "p_amoxi_clav",
            nombre = "Amoxicilina + Ácido Clavulánico",
            principiosActivos = listOf(
                PrincipioActivoProducto(nombre = "Amoxicilina", concentracion = "500 mg", principal = true),
                PrincipioActivoProducto(nombre = "Ácido Clavulánico", concentracion = "125 mg", principal = false)
            ),
            formaFarmaceutica = "Tableta",
            stock = 20.0
        )
        val distintaDosis = productoClinico(
            id = "p_amoxi_1g",
            nombre = "Amoxicilina 1 g",
            principiosActivos = listOf(
                PrincipioActivoProducto(nombre = "Amoxicilina", concentracion = "1 g", principal = true)
            ),
            formaFarmaceutica = "Tableta",
            stock = 20.0
        )
        val jarabe = productoClinico(
            id = "p_amoxi_jbe",
            nombre = "Amoxicilina Suspensión",
            principiosActivos = listOf(
                PrincipioActivoProducto(nombre = "Amoxicilina", concentracion = "500 mg", principal = true)
            ),
            formaFarmaceutica = "Suspensión",
            stock = 15.0
        )

        val res = BuscadorEquivalentesPos.buscarEquivalentes(
            origen = origen,
            candidatos = listOf(combinado, distintaDosis, jarabe)
        )

        assertTrue(res.exactos.isEmpty())
        assertEquals(2, res.relacionados.size)
        assertFalse(res.relacionados.any { it.producto.indice == "p_amoxi_clav" })
        assertTrue(res.relacionados.any { it.producto.indice == "p_amoxi_1g" && it.etiquetaDiferencia == "1 g" })
        assertTrue(res.relacionados.any { it.producto.indice == "p_amoxi_jbe" && it.etiquetaDiferencia == "Suspensión" })
    }

    @Test
    fun normalizaConcentracionLiquidaYExcluyeNoMedicamentos() {
        val origen = productoClinico(
            id = "p_jbe1",
            nombre = "Ibuprofeno 100 mg/5 ml",
            principioActivo = "Ibuprofeno",
            concentracion = "100 mg/5 ml",
            formaFarmaceutica = "Suspensión",
            stock = 0.0
        )
        val equivalente = productoClinico(
            id = "p_jbe2",
            nombre = "Doloral 20 mg/ml",
            principioActivo = "Ibuprofeno",
            concentracion = "20 mg/ml",
            formaFarmaceutica = "Jarabe",
            stock = 10.0,
            precioVenta = 8.5,
            cantidadPres = 1.0
        )
        val bebida = productoClinico(
            id = "p_coca",
            nombre = "Coca Cola Zero 500 ml",
            principioActivo = "",
            formaFarmaceutica = "",
            stock = 40.0
        )

        val res = BuscadorEquivalentesPos.buscarEquivalentes(
            origen = origen,
            candidatos = listOf(equivalente, bebida)
        )

        assertFalse(BuscadorEquivalentesPos.puedeBuscarEquivalentes(bebida))
        assertEquals(1, res.exactos.size)
        assertEquals("p_jbe2", res.exactos.first().producto.indice)
    }

    @Test
    fun ignoraTextoDeEmpaqueEnConcentracionYExtraeDosisRealDelNombre() {
        val origen = productoClinico(
            id = "p_panadol",
            nombre = "Panadol antigripal",
            principioActivo = "Paracetamol",
            concentracion = "500 mg",
            formaFarmaceutica = "Tableta",
            stock = 0.0
        )
        val candidatoLegacyEmpaque = productoClinico(
            id = "p_paracetamol_legacy",
            nombre = "Paracetamol 500 mg",
            principioActivo = "Paracetamol",
            concentracion = "10 Tab",
            formaFarmaceutica = "Tableta",
            stock = 15.0,
            precioVenta = 8.5,
            cantidadPres = 10.0
        )

        val res = BuscadorEquivalentesPos.buscarEquivalentes(
            origen = origen,
            candidatos = listOf(origen, candidatoLegacyEmpaque)
        )

        assertEquals(1, res.exactos.size)
        assertTrue(res.relacionados.isEmpty())
        assertEquals("500 mg · Tableta", res.exactos.first().formaVisible)
    }

    @Test
    fun exponeTodasLasPresentacionesYOrdenaMayorAMenorYMenorAMayor() {
        val origen = productoClinico(
            id = "p_orig",
            nombre = "Panadol 500 mg",
            principioActivo = "Paracetamol",
            concentracion = "500 mg",
            formaFarmaceutica = "Tableta",
            stock = 0.0
        )
        val barato = productoClinico(
            id = "p_barato",
            nombre = "Paracetamol Eco",
            principioActivo = "Paracetamol",
            concentracion = "500 mg",
            formaFarmaceutica = "Tableta",
            stock = 50.0,
            precioVenta = 3.0,
            cantidadPres = 10.0
        )
        val multiPres = productoClinico(
            id = "p_multi",
            nombre = "Paracetamol Plus",
            principioActivo = "Paracetamol",
            concentracion = "500 mg",
            formaFarmaceutica = "Tableta",
            stock = 10.0,
            precioVenta = 8.0,
            cantidadPres = 10.0
        ).apply {
            presentaciones.add(
                PresentacionProducto(
                    presentacionId = "pres_caja_100",
                    nombre = "Caja x 100 Tab",
                    empaque = "Caja",
                    cantidad = 100.0,
                    unidadMedida = "Und",
                    precioventa = 55.0
                )
            )
        }

        val res = BuscadorEquivalentesPos.buscarEquivalentes(
            origen = origen,
            candidatos = listOf(origen, barato, multiPres)
        )
        val multi = res.exactos.first { it.producto.indice == "p_multi" }
        assertEquals(2, multi.presentacionesVendibles.size)

        val menorAMayor = BuscadorEquivalentesPos.ordenarPorPrecio(res.exactos, OrdenPrecioEquivalentes.MENOR_A_MAYOR)
        val mayorAMenor = BuscadorEquivalentesPos.ordenarPorPrecio(res.exactos, OrdenPrecioEquivalentes.MAYOR_A_MENOR)
        assertEquals("p_barato", menorAMayor.first().producto.indice)
        assertEquals("p_multi", mayorAMenor.first().producto.indice)
        assertEquals(55.0, mayorAMenor.first().presentacionParaOrden(OrdenPrecioEquivalentes.MAYOR_A_MENOR).precioPresentacion, 0.001)
    }
}
