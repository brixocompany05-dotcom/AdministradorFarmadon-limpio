package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos

import android.util.Log
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.compartido.logica.RotacionStockHelper
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnaliticaRotacionHelper
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.CalculadoraRitmoReposicion
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ConfiguracionAutomaticaProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProveedorHabitualProducto
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

/**
 * Resultado de revisar un producto dentro del barrido del catálogo.
 *
 * No es un error: describe qué hizo el revisor con esa ficha para poder
 * contar y diagnosticar la corrida sin inventar un estado de éxito.
 */
enum class ResultadoRevisionProducto {
    /** Se aplicó un nuevo mínimo o aviso de vencimiento. */
    APLICADO,

    /** Se revisó y la configuración ya estaba correcta. */
    SIN_CAMBIO,

    /** La ficha no se pudo interpretar. */
    SIN_DATOS,

    /** El ajuste automático está apagado en la ficha. */
    APAGADO,

    /** El producto está pausado o inactivo. */
    INACTIVO,

    /** Todavía no le toca revisión. */
    NO_TOCA,

    /** Otro equipo cambió la configuración durante la revisión. */
    CONFLICTO,

    /** La revisión no se pudo guardar. */
    ERROR
}

/**
 * Revisa el catálogo sin depender de que alguien abra una ficha.
 *
 * El barrido no inventa datos: usa las mismas ventas, devoluciones, pedidos
 * y motor que la pantalla de Ajustes. Solo procesa productos activos, con el
 * ajuste encendido y con la fecha de revisión vencida. Cada revisión se
 * agenda de nuevo para no repetir lecturas todos los días.
 *
 * @param db Firestore inyectable para pruebas.
 * @param lecturaRepo Lectura puntual del Kardex.
 * @param ritmoRepo Lectura de pedidos del proveedor.
 * @param preciosRepo Puerta canónica de la configuración del producto.
 */
class RevisorCatalogoAutomatico(
    private val db: FirebaseFirestore = FarmadonFirestore.db,
    private val lecturaRepo: ProductoDetalleLecturaRepository = ProductoDetalleLecturaRepository(db),
    private val ritmoRepo: ProveedorRitmoRepository = ProveedorRitmoRepository(db),
    private val preciosRepo: PreciosEtiquetasRepository = PreciosEtiquetasRepository(db)
) {

    companion object {
        /**
         * Tope de fichas que se miran por corrida.
         *
         * No es un límite de negocio: evita que una farmacia con miles de
         * productos convierta el trabajo diario en una lectura masiva.
         */
        const val LIMITE_PRODUCTOS = 100
    }

    /**
     * Lee el siguiente lote de fichas en orden estable por id de documento.
     *
     * El cursor es el último id revisado. Cuando el catálogo termina, el
     * llamador lo reinicia y la próxima corrida vuelve a empezar.
     *
     * @param clienteId Farmacia activa.
     * @param sucursalId Sucursal activa.
     * @param despuesDeId Último id de la corrida anterior; vacío para empezar.
     * @param limite Cantidad máxima de fichas.
     * @return Documentos del lote en orden de id.
     */
    suspend fun leerLote(
        clienteId: String,
        sucursalId: String,
        despuesDeId: String = "",
        limite: Int = LIMITE_PRODUCTOS
    ): List<DocumentSnapshot> {
        if (clienteId.isBlank() || sucursalId.isBlank() || limite <= 0) return emptyList()

        var consulta = FarmadonPaths.inventario(db, clienteId, sucursalId)
            .orderBy(FieldPath.documentId())
            .limit(limite.toLong())
        if (despuesDeId.isNotBlank()) consulta = consulta.startAfter(despuesDeId)
        // El barrido no puede confundir "caché vacía" con "catálogo vacío":
        // se lee del servidor y, si no hay red, el worker reintenta.
        val documentos = consulta.get(Source.SERVER).await().documents
        Log.i(
            "RevisorCatalogo",
            "inventario=$clienteId/$sucursalId cursor='$despuesDeId' docs=${documentos.size}"
        )
        return documentos
    }

    /**
     * Revisa una ficha y, si corresponde, aplica el ajuste automático.
     *
     * @param doc Documento de inventario.
     * @param clienteId Farmacia activa.
     * @param sucursalId Sucursal activa.
     * @param ahoraMs Hora corregida del servidor.
     * @param usuarioEmail Persona o proceso que deja el rastro.
     * @return Qué hizo la revisión con esta ficha.
     */
    suspend fun revisarProducto(
        doc: DocumentSnapshot,
        clienteId: String,
        sucursalId: String,
        ahoraMs: Long,
        usuarioEmail: String
    ): ResultadoRevisionProducto {
        val producto = ProductoParser.parseToMolde(doc)
            ?: return ResultadoRevisionProducto.SIN_DATOS

        if (!producto.activo) return ResultadoRevisionProducto.INACTIVO
        if (!producto.configuracionAutomatica) return ResultadoRevisionProducto.APAGADO
        if (!ConfiguracionAutomaticaProducto.debeRevisarse(producto, ahoraMs)) {
            return ResultadoRevisionProducto.NO_TOCA
        }

        val proximaRevisionMs = ahoraMs + ConfiguracionAutomaticaProducto.INTERVALO_MINIMO_MS
        val movimientos = lecturaRepo.leerMovimientosVentana(
            clienteId = clienteId,
            productId = producto.indice,
            desdeMs = RotacionStockHelper.inicioVentanaMs(ahoraMs),
            sucursalId = sucursalId
        )
        val resumen = AnaliticaRotacionHelper.calcular(producto, movimientos, ahoraMs)
        val demandaDiaria = resumen.promedioVentaDiaria
        val mapaConsumo = AnaliticaRotacionHelper.construirMapaConsumo(producto, movimientos, ahoraMs)
        val mapaConsumoEsperado = RotacionStockHelper.normalizarMapaConsumo(
            mapaConsumo = doc.get(RotacionStockHelper.CAMPO_CONSUMO_POR_DIA) as? Map<*, *>,
            ahoraMs = ahoraMs
        )

        val proveedorId = ProveedorHabitualProducto.resolver(producto)
        // El proveedor es OPCIONAL: sin él se usa la cobertura operativa de
        // 15 días y la rotación real. Nunca se abandona el ajuste por no
        // tener proveedor fijo (compra libre).
        val pedidos = if (proveedorId.isBlank()) {
            emptyList()
        } else {
            ritmoRepo.cargarPedidos(
                farmaciaId = clienteId,
                sucursalId = sucursalId,
                proveedorId = proveedorId,
                soloServidor = true
            )
        }
        val ritmo = CalculadoraRitmoReposicion.calcular(pedidos)
        val decision = ConfiguracionAutomaticaProducto.decidirAuto(
            producto = producto,
            resumen = resumen,
            ritmo = ritmo,
            ahoraMs = ahoraMs
        )

        val stockMinimo = decision.stockMinimoBase
        val diasAlerta = decision.diasAlertaVencimiento
        if (!decision.aplicar || stockMinimo == null || diasAlerta == null) {
            val marcado = preciosRepo.marcarRevisionAutomatica(
                clienteId = clienteId,
                productId = producto.indice,
                proximaRevisionMs = proximaRevisionMs,
                demandaDiariaFisica = demandaDiaria,
                tiempoReposicionDias = ritmo.tiempoReposicionDias ?: 0,
                cicloCompraDias = ritmo.cicloCompraDias ?: 0,
                reposicionActualizadaMs = ahoraMs,
                mapaConsumo = mapaConsumo,
                mapaConsumoEsperado = mapaConsumoEsperado,
                sucursalId = sucursalId
            )
            return if (marcado.isSuccess) {
                ResultadoRevisionProducto.SIN_CAMBIO
            } else {
                ResultadoRevisionProducto.ERROR
            }
        }

        val aplicado = preciosRepo.aplicarConfiguracionAutomatica(
            clienteId = clienteId,
            productId = producto.indice,
            stockMinimo = stockMinimo,
            diasAlertaVencimiento = diasAlerta,
            esperadoStock = producto.stockMinimoBase,
            esperadoDias = producto.diasAlertaVencimiento,
            motivo = decision.motivo,
            usuarioEmail = usuarioEmail,
            proximaRevisionMs = proximaRevisionMs,
            demandaDiariaFisica = demandaDiaria,
            tiempoReposicionDias = ritmo.tiempoReposicionDias ?: 0,
            cicloCompraDias = ritmo.cicloCompraDias ?: 0,
            reposicionActualizadaMs = ahoraMs,
            mapaConsumo = mapaConsumo,
            mapaConsumoEsperado = mapaConsumoEsperado,
            sucursalId = sucursalId
        )
        return if (aplicado.isSuccess) {
            ResultadoRevisionProducto.APLICADO
        } else {
            ResultadoRevisionProducto.CONFLICTO
        }
    }
}
