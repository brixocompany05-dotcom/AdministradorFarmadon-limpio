package com.app.administradorfarmadon.inventario.inventariopantallaprincipal

import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.EscuchasPaginasExtra
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.DecisionPaginaBusqueda
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioBusquedaEstado
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioSortColumn
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioSortDirection
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PieInventario
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.SortOption
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioUiState
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.ReintentoVistos
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.VistoPendiente
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.coincideBusquedaLocal
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.combinarResultadosBusqueda
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.confirmadosParaSalirDeFoto
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.debeMostrarVacioInventario
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.derivarOpcionOrden
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.esCambioSede
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.fusionarPaginaInicial
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.fusionarUniversoAlertas
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.ordenarProductosInventario
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.reiniciarEstadoPorSede
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.resolverErrorPie
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.resolverFinDeListaVisible
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.resolverIndiceInicialLista
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.resolverPaginaBusqueda
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.resolverPie
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.resolverReintentoVistos
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.siguientePasoOrden
import kotlinx.coroutines.Job
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reglas de lista y estado de la pantalla de inventario: una prueba por cada
 * corrección del lote (dueña única de la lista, fusión de páginas, correlación
 * de búsqueda, una sola carga viva, fin de lista por modo, orden único y
 * métricas sin parpadeo).
 */
class InventarioListaEstadoTest {

    private fun ficha(
        id: String,
        nombre: String,
        codigo: String = "cod-$id",
        categoria: String = "General",
        stockFisico: Double = 1.0,
        venceMs: Long = 0L,
        creadoMs: Long = 0L
    ) = PharmProduct(
        id = id,
        name = nombre,
        presentation = "Caja",
        code = codigo,
        category = categoria,
        stock = 1,
        minStock = 1,
        expiryDate = "—",
        status = "Disponible",
        stockFisico = stockFisico,
        expiryTimestamp = venceMs,
        createdAtTimestamp = creadoMs
    )

    @Test
    fun busquedaLocal_coincideSinTildes_yPorCodigoYCategoria() {
        val cafe = ficha("1", "Café aspirina", codigo = "X-100", categoria = "Analgésicos")

        assertTrue(coincideBusquedaLocal(cafe, "cafe"))
        assertTrue(coincideBusquedaLocal(cafe, "x-100"))
        assertTrue(coincideBusquedaLocal(cafe, "analgesicos"))
        assertFalse(coincideBusquedaLocal(cafe, "jarabe"))
        assertFalse(coincideBusquedaLocal(cafe, ""))
        assertFalse(coincideBusquedaLocal(cafe, "   "))
    }

    @Test
    fun busquedaLocal_loteRetiradoNoCoincide_loteVigenteSi() {
        val para = ficha("p1", "Paracetamol 500 mg").copy(
            lotes = listOf(
                LoteProducto(numero = "PRUEBA-LOTE-01", vencimiento = "12/2027", cantidad = 0.0),
                LoteProducto(numero = "L2612-001", vencimiento = "12/2027", cantidad = 21.0)
            )
        )

        // El lote retirado no arrastra al producto aunque el texto calce exacto.
        assertFalse(coincideBusquedaLocal(para, "prueba"))
        assertFalse(coincideBusquedaLocal(para, "prueba-lote-01"))
        // El lote vigente sí se encuentra por su código.
        assertTrue(coincideBusquedaLocal(para, "l2612"))
    }

    @Test
    fun fusionPaginaInicial_conservaPaginas2N_yRefrescaPagina1() {
        val pagina1ViejaA = ficha("p1a", "Amoxicilina")
        val pagina1ViejaB = ficha("p1b", "Borraja vieja")
        val pagina2 = ficha("p2a", "Zinc jarabe")
        val acumulada = listOf(pagina1ViejaA, pagina1ViejaB, pagina2)

        val pagina1Fresca = listOf(
            ficha("p1b", "Borraja nueva"),
            ficha("p1c", "Calcio tabletas")
        )

        val fusionada = fusionarPaginaInicial(acumulada, setOf("p1a", "p1b"), pagina1Fresca)

        // La página 2 se conserva (no se tira lo ya cargado).
        assertTrue(fusionada.any { it.id == "p2a" })
        // La ficha refrescada trae el dato nuevo.
        assertEquals("Borraja nueva", fusionada.first { it.id == "p1b" }.name)
        // La ficha nueva entra y la borrada sale.
        assertTrue(fusionada.any { it.id == "p1c" })
        assertFalse(fusionada.any { it.id == "p1a" })
        // Ordenada por nombre para una lista estable.
        assertEquals(
            listOf("Borraja nueva", "Calcio tabletas", "Zinc jarabe"),
            fusionada.map { it.name }
        )
    }

    @Test
    fun fusionPaginaInicial_primeraEmisionTrasRecarga_reemplazaSinMezclar() {
        val vieja = listOf(ficha("v1", "Vieja uno"), ficha("v2", "Vieja dos"))
        // Al recargar se siembran TODAS las fichas viejas: la primera emisión las suelta.
        val fusionada = fusionarPaginaInicial(vieja, setOf("v1", "v2"), listOf(ficha("n1", "Nueva")))

        assertEquals(listOf("n1"), fusionada.map { it.id })
    }

    @Test
    fun paginaBusqueda_aplicaVigente_yDescartaViejaSinMezclar() {
        // Página de la búsqueda vigente: se aplica.
        assertEquals(
            DecisionPaginaBusqueda.APLICAR,
            resolverPaginaBusqueda(7L, 7L, "cola", "cola", "sede1", "sede1", true)
        )
        // Llegó tarde y ya arrancó otra búsqueda: se tira sin tocar la carga nueva.
        assertEquals(
            DecisionPaginaBusqueda.DESCARTAR_SIN_TOCAR,
            resolverPaginaBusqueda(7L, 8L, "cola", "colageno", "sede1", "sede1", true)
        )
        // La persona siguió escribiendo con la misma solicitud: se tira y se apaga el pie.
        assertEquals(
            DecisionPaginaBusqueda.DESCARTAR_LIBERAR_CARGA,
            resolverPaginaBusqueda(7L, 7L, "cola", "colageno", "sede1", "sede1", true)
        )
        // Cambió la sede a mitad del viaje: no se mezcla con lo nuevo.
        assertEquals(
            DecisionPaginaBusqueda.DESCARTAR_LIBERAR_CARGA,
            resolverPaginaBusqueda(7L, 7L, "cola", "cola", "sede1", "sede2", true)
        )
        // Ya se salió de la búsqueda: se tira y se apaga el pie.
        assertEquals(
            DecisionPaginaBusqueda.DESCARTAR_LIBERAR_CARGA,
            resolverPaginaBusqueda(7L, 7L, "cola", "cola", "sede1", "sede1", false)
        )
    }

    @Test
    fun escuchasPaginasExtra_acumulanYSeCierranTodasJuntas() {
        val duena = EscuchasPaginasExtra()
        assertEquals(0, duena.activas)

        val pagina2 = Job()
        val pagina3 = Job()
        duena.agregar(2, pagina2)
        duena.agregar(3, pagina3)

        // Bajar a la página 3 NO apaga la escucha de la página 2 (stock siempre vivo).
        assertTrue("La página 2 debe seguir escuchando", pagina2.isActive)
        assertTrue(pagina3.isActive)
        assertEquals(2, duena.activas)

        // Reintentar la misma página cierra su escucha anterior, nunca dos de la misma.
        val pagina3Reintentada = Job()
        duena.agregar(3, pagina3Reintentada)
        assertTrue("La escucha vieja de la misma página se cierra", pagina3.isCancelled)
        assertTrue(pagina3Reintentada.isActive)
        assertEquals(2, duena.activas)

        // Al recargar, cambiar de sede o salir, se cierran TODAS juntas.
        duena.cancelarTodas()
        assertTrue(pagina2.isCancelled)
        assertTrue(pagina3Reintentada.isCancelled)
        assertEquals(0, duena.activas)
    }

    @Test
    fun finDeListaVisible_respetaModoVigente() {
        assertTrue(resolverFinDeListaVisible(false, true, false))
        assertFalse(resolverFinDeListaVisible(true, true, false))
        assertTrue(resolverFinDeListaVisible(true, false, true))
        assertFalse(resolverFinDeListaVisible(false, false, false))
    }

    @Test
    fun orden_columnaDireccion_esFuenteUnica() {
        val productos = listOf(
            ficha("a", "Zinc", stockFisico = 5.0, venceMs = 300L, creadoMs = 3L),
            ficha("b", "Amoxicilina", stockFisico = 1.0, venceMs = 100L, creadoMs = 1L),
            ficha("c", "Borraja", stockFisico = 9.0, venceMs = 0L, creadoMs = 2L)
        )

        assertEquals(
            listOf("b", "c", "a"),
            ordenarProductosInventario(productos, InventarioSortColumn.PRODUCTO, InventarioSortDirection.ASC).map { it.id }
        )
        assertEquals(
            listOf("a", "c", "b"),
            ordenarProductosInventario(productos, InventarioSortColumn.PRODUCTO, InventarioSortDirection.DESC).map { it.id }
        )
        // Vence: con fecha primero (próximos), sin fecha al final.
        assertEquals(
            listOf("b", "a", "c"),
            ordenarProductosInventario(productos, InventarioSortColumn.VENCE, InventarioSortDirection.ASC).map { it.id }
        )
        // Stock: por cantidad física.
        assertEquals(
            listOf("b", "a", "c"),
            ordenarProductosInventario(productos, InventarioSortColumn.STOCK, InventarioSortDirection.ASC).map { it.id }
        )
        // Sin columna: por fecha de creación según dirección.
        assertEquals(
            listOf("b", "c", "a"),
            ordenarProductosInventario(productos, InventarioSortColumn.NONE, InventarioSortDirection.ASC).map { it.id }
        )
        assertEquals(
            listOf("a", "c", "b"),
            ordenarProductosInventario(productos, InventarioSortColumn.NONE, InventarioSortDirection.DESC).map { it.id }
        )
    }

    @Test
    fun orden_pasosDelEncabezado_yEtiquetaDerivadaSinEspejo() {
        // Ciclo: ASC -> DESC -> fecha, y otra columna empieza en ASC.
        assertEquals(
            InventarioSortColumn.PRODUCTO to InventarioSortDirection.DESC,
            siguientePasoOrden(InventarioSortColumn.PRODUCTO, InventarioSortDirection.ASC, InventarioSortColumn.PRODUCTO)
        )
        assertEquals(
            InventarioSortColumn.NONE to InventarioSortDirection.ASC,
            siguientePasoOrden(InventarioSortColumn.PRODUCTO, InventarioSortDirection.DESC, InventarioSortColumn.PRODUCTO)
        )
        assertEquals(
            InventarioSortColumn.VENCE to InventarioSortDirection.ASC,
            siguientePasoOrden(InventarioSortColumn.PRODUCTO, InventarioSortDirection.ASC, InventarioSortColumn.VENCE)
        )
        // Derivada: opción exacta cuando existe…
        assertEquals(
            SortOption.ALFABETICO_AZ,
            derivarOpcionOrden(InventarioSortColumn.PRODUCTO, InventarioSortDirection.ASC)
        )
        assertEquals(
            SortOption.FECHA_ANTIGUOS,
            derivarOpcionOrden(InventarioSortColumn.NONE, InventarioSortDirection.ASC)
        )
        assertEquals(
            SortOption.FECHA_CREACION,
            derivarOpcionOrden(InventarioSortColumn.NONE, InventarioSortDirection.DESC)
        )
        // …y null (sin orden falso) cuando el orden viene de la tabla.
        assertNull(derivarOpcionOrden(InventarioSortColumn.VENCE, InventarioSortDirection.ASC))
        assertNull(derivarOpcionOrden(InventarioSortColumn.STOCK, InventarioSortDirection.DESC))
        assertNull(derivarOpcionOrden(InventarioSortColumn.PRODUCTO, InventarioSortDirection.DESC))
    }

    @Test
    fun cambioSede_soloCuandoHayAnteriorDistinta() {
        // La primera sede no es cambio: entra sin cerrar ni reiniciar nada.
        assertFalse(esCambioSede(null, "sede1"))
        // Sede vacía no es sede.
        assertFalse(esCambioSede("sede1", ""))
        assertFalse(esCambioSede(null, ""))
        // Misma sede: no pasa nada.
        assertFalse(esCambioSede("sede1", "sede1"))
        // Sede distinta: se suelta todo y se carga lo nuevo.
        assertTrue(esCambioSede("sede1", "sede2"))
    }

    @Test
    fun universoAlertas_sinFotoDevuelveFrescas_yConFotoFusionaPorId() {
        val fotoA = ficha("a", "Amoxicilina vieja")
        val fotoB = ficha("b", "Borraja")
        val frescaA = ficha("a", "Amoxicilina nueva")
        val frescaC = ficha("c", "Calcio")

        // Sin foto (en viaje o fallida): lo fresco tal cual (parcial, se avisa).
        assertEquals(
            listOf("a", "c"),
            fusionarUniversoAlertas(null, listOf(frescaA, frescaC)).map { it.id }
        )
        // Foto vacía: también cae a lo fresco.
        assertEquals(
            listOf("a"),
            fusionarUniversoAlertas(emptyList(), listOf(frescaA)).map { it.id }
        )
        // Con foto: lo fresco pisa por id y lo nuevo entra.
        val universo = fusionarUniversoAlertas(listOf(fotoA, fotoB), listOf(frescaA, frescaC))
        assertEquals(setOf("a", "b", "c"), universo.map { it.id }.toSet())
        assertEquals("Amoxicilina nueva", universo.first { it.id == "a" }.name)
        assertEquals("Borraja", universo.first { it.id == "b" }.name)
    }

    @Test
    fun salientesDePagina_soloSalenDeFotoLosConfirmadosInexistentes() {
        // «empujado» salió de la primera página porque otros ordenan antes,
        // pero existe: purgarlo bajaba costo y conteo sin motivo.
        // «borrado» el servidor lo confirma inexistente: ese sí sale.
        // «sinDato» no se pudo confirmar: ante la duda, se queda.
        val salieron = setOf("empujado", "borrado", "sinDato")
        val existen = mapOf("empujado" to true, "borrado" to false)
        assertEquals(setOf("borrado"), confirmadosParaSalirDeFoto(salieron, existen))
        assertTrue(confirmadosParaSalirDeFoto(emptySet(), existen).isEmpty())
        assertTrue(confirmadosParaSalirDeFoto(salieron, emptyMap()).isEmpty())
    }

    @Test
    fun reinicioPorSede_noDejaRastrosDeLaSedeAnterior() {
        val anterior = InventarioUiState(
            isLoading = false,
            productsList = listOf(ficha("a", "Amoxicilina")),
            searchQuery = "amox",
            isEnBusqueda = true,
            busquedaEstado = InventarioBusquedaEstado.Exito,
            resultadosBusqueda = listOf(ficha("a", "Amoxicilina")),
            finListaBase = true,
            finListaBusqueda = true,
            totalProductsCount = 120,
            activeProductsCount = 100,
            totalInventoryValue = 999.0,
            outOfStockCount = 3,
            lowStockCount = 4,
            nearExpiryCount = 5,
            expiredCount = 6,
            illegibleDateCount = 7,
            totalPresentacionesCount = 8,
            metricasCompletas = true,
            errorMetricas = TraductorErroresHumanos.AvisoHumano("Falló.", "Reintenta."),
            errorVistos = TraductorErroresHumanos.AvisoHumano("Falló.", "Reintenta."),
            errorCargaInicial = TraductorErroresHumanos.AvisoHumano("Falló.", "Reintenta."),
            errorCargarMas = TraductorErroresHumanos.AvisoHumano("Falló.", "Reintenta."),
            sortColumn = InventarioSortColumn.VENCE,
            sortDirection = InventarioSortDirection.DESC
        )

        val limpio = reiniciarEstadoPorSede(anterior)

        // Lista, búsqueda y paginación sueltas; la carga nueva va en viaje.
        assertTrue(limpio.isLoading)
        assertFalse(limpio.isLoadingMore)
        assertTrue(limpio.productsList.isEmpty())
        assertEquals("", limpio.searchQuery)
        assertFalse(limpio.isEnBusqueda)
        assertEquals(InventarioBusquedaEstado.Idle, limpio.busquedaEstado)
        assertTrue(limpio.resultadosBusqueda.isEmpty())
        assertFalse(limpio.finListaBase)
        assertFalse(limpio.finListaBusqueda)
        assertFalse(limpio.endOfListReached)
        // Métricas de la sede vieja en cero y marcadas parciales.
        assertEquals(0, limpio.totalProductsCount)
        assertEquals(0, limpio.activeProductsCount)
        assertEquals(0.0, limpio.totalInventoryValue, 0.0)
        assertEquals(0, limpio.outOfStockCount)
        assertEquals(0, limpio.lowStockCount)
        assertEquals(0, limpio.nearExpiryCount)
        assertEquals(0, limpio.expiredCount)
        assertEquals(0, limpio.illegibleDateCount)
        assertEquals(0, limpio.totalPresentacionesCount)
        assertFalse(limpio.metricasCompletas)
        // Errores viejos fuera; orden de vuelta al inicio.
        assertNull(limpio.errorMetricas)
        assertNull(limpio.errorVistos)
        assertNull(limpio.errorCargaInicial)
        assertNull(limpio.errorCargarMas)
        assertEquals(InventarioSortColumn.PRODUCTO, limpio.sortColumn)
        assertEquals(InventarioSortDirection.ASC, limpio.sortDirection)
    }

    @Test
    fun reintentoVistos_repiteMarcasPendientes_oRecargaSiFueLectura() {
        val pendientes = listOf(VistoPendiente("p1", "STOCK_BAJO", "Quedan 2.", ""))

        // Con marcas pendientes: repite esas marcas exactas.
        val conPendientes = resolverReintentoVistos(pendientes)
        assertTrue(conPendientes is ReintentoVistos.MarcarPendientes)
        assertEquals(pendientes, (conPendientes as ReintentoVistos.MarcarPendientes).pendientes)

        // Sin pendientes (falló leer): el reintento vuelve a leer.
        assertEquals(ReintentoVistos.RecargarVistos, resolverReintentoVistos(null))
        assertEquals(ReintentoVistos.RecargarVistos, resolverReintentoVistos(emptyList()))
    }

    @Test
    fun vacio_nuncaAnteErrorNiCargaEnViaje() {
        // La falla manda: jamás se pinta "vacío" cuando la carga falló.
        assertFalse(debeMostrarVacioInventario(true, false, false, true))
        // Ni con cargas en viaje.
        assertFalse(debeMostrarVacioInventario(true, true, false, false))
        assertFalse(debeMostrarVacioInventario(true, false, true, false))
        // Ni con lista en pantalla.
        assertFalse(debeMostrarVacioInventario(false, false, false, false))
        // Solo el vacío de verdad se pinta vacío.
        assertTrue(debeMostrarVacioInventario(true, false, false, false))
    }

    @Test
    fun busqueda_enViajeConservaLocales_yConExitoSumaSinRepetir() {
        val localA = ficha("a", "Zinc jarabe")
        val localB = ficha("b", "Amoxicilina")
        val servidorB = ficha("b", "Amoxicilina nueva")
        val servidorC = ficha("c", "Calcio tabletas")

        // En viaje: conserva los locales ordenados, sin vaciar por tecla.
        val enViaje = combinarResultadosBusqueda(
            listOf(localA, localB), listOf(servidorC),
            InventarioBusquedaEstado.Cargando,
            InventarioSortColumn.PRODUCTO, InventarioSortDirection.ASC
        )
        assertEquals(listOf("b", "a"), enViaje.map { it.id })

        // Con éxito: suma ambos por id único (ante duplicado manda el local, como antes).
        val conExito = combinarResultadosBusqueda(
            listOf(localA, localB), listOf(servidorB, servidorC),
            InventarioBusquedaEstado.Exito,
            InventarioSortColumn.PRODUCTO, InventarioSortDirection.ASC
        )
        assertEquals(listOf("b", "c", "a"), conExito.map { it.id })
        assertEquals("Amoxicilina", conExito.first { it.id == "b" }.name)
    }

    @Test
    fun errorPie_cargarMasManda_eInicialBajaSoloConLista() {
        val avisoMas = TraductorErroresHumanos.AvisoHumano("No cargó más.", "Reintenta.")
        val avisoInicial = TraductorErroresHumanos.AvisoHumano("No cargó.", "Reintenta.")

        // El error de "cargar más" manda y su reintento trae más.
        val mandaMas = resolverErrorPie(avisoMas, avisoInicial, listaVacia = false)
        assertEquals(avisoMas, mandaMas?.aviso)
        assertEquals(false, mandaMas?.esDeCargaInicial)

        // El inicial baja al pie solo si ya hay lista (su reintento recarga todo).
        val bajaConLista = resolverErrorPie(null, avisoInicial, listaVacia = false)
        assertEquals(avisoInicial, bajaConLista?.aviso)
        assertEquals(true, bajaConLista?.esDeCargaInicial)

        // Con lista vacía el inicial NO va al pie (va a pantalla completa).
        assertEquals(null, resolverErrorPie(null, avisoInicial, listaVacia = true))
        // Sin errores el pie descansa.
        assertEquals(null, resolverErrorPie(null, null, listaVacia = false))
    }

    @Test
    fun pie_errorManda_luegoBusqueda_luegoCarga() {
        val aviso = TraductorErroresHumanos.AvisoHumano("Falló.", "Reintenta.")

        // Error manda sobre búsqueda y carga.
        val conError = resolverPie(true, true, aviso, null, listaVacia = false)
        assertTrue(conError is PieInventario.Error)
        assertEquals(aviso, (conError as PieInventario.Error).error.aviso)

        // Búsqueda en curso con resultados: ruedita chica.
        assertEquals(
            PieInventario.Buscando,
            resolverPie(false, true, null, null, listaVacia = false)
        )
        // Carga de más: pie "Cargando más…".
        assertEquals(
            PieInventario.CargandoMas,
            resolverPie(true, false, null, null, listaVacia = false)
        )
        // Nada en curso: el pie descansa.
        assertEquals(
            PieInventario.Oculto,
            resolverPie(false, false, null, null, listaVacia = false)
        )
    }

    @Test
    fun indiceGuardado_sobreviveAlGiro_ySeRecortaSiLaListaEncogio() {
        // La posición guardada se respeta.
        assertEquals(7, resolverIndiceInicialLista(7, 20))
        // Si la lista encogió, se recorta a la última fila que existe.
        assertEquals(4, resolverIndiceInicialLista(7, 5))
        // Sin filas o índice raro: arranca al inicio, sin pedir lo imposible.
        assertEquals(0, resolverIndiceInicialLista(7, 0))
        assertEquals(0, resolverIndiceInicialLista(-3, 20))
    }
}
