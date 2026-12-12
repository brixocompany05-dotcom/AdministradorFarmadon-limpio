package com.app.administradorfarmadon.configuracion.tutoriales.logica

import com.app.administradorfarmadon.configuracion.tutoriales.modelo.EstadoOperativoFarmacia
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.PermisosUsuarioTutorial
import com.app.administradorfarmadon.modulos.domain.ModuloResuelto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias puras del motor de Tutoriales:
 * - Filtrado real según el plan contratado.
 * - Filtrado según permisos del rol.
 * - Evaluación en vivo de puesta en marcha (APISUNAT, pagos, productos).
 * - Cobertura completa e independiente de Caja, Ventas, Devoluciones, Productos, Lotes y Compras.
 */
class MotorTutorialesTest {

    private fun modulo(codigo: String, nombre: String = codigo): ModuloResuelto =
        ModuloResuelto(
            modulo = codigo,
            nombre = nombre,
            categoria = "OPERACION",
            orden = 1,
            icono = codigo
        )

    private val permisosDueno = PermisosUsuarioTutorial(esDueno = true)
    private val permisosCajero = PermisosUsuarioTutorial(
        esDueno = false,
        configurarPos = false,
        configurarPagos = false,
        configurarFacturacion = false,
        gestionarPersonal = false,
        gestionarSedes = false,
        operarDinero = false
    )

    @Test
    fun `plan basico sin facturacion ni compras oculta esos tutoriales`() {
        val modulosPlanBasico = listOf(
            modulo("inventario"),
            modulo("ventas"),
            modulo("pos")
        )

        val resueltos = MotorTutoriales.resolver(
            catalogoBase = CatalogoTutorialesBase.todos,
            modulosDelPlan = modulosPlanBasico,
            modulosVisiblesUsuario = modulosPlanBasico,
            permisos = permisosDueno,
            estadoOperativo = EstadoOperativoFarmacia()
        )
        val ids = resueltos.map { it.definicion.id }.toSet()

        assertTrue("metodos_pago" in ids)
        assertTrue("crear_producto_normal" in ids)
        assertTrue("crear_medicamento" in ids)
        assertTrue("cobrar_venta" in ids)
        assertTrue("caja_abrir_turno" in ids)
        assertTrue("caja_movimientos_cierre" in ids)
        assertFalse("pos_listo" in ids)
        assertFalse("config_apisunat" in ids)
        assertFalse("compras_crear_proveedor" in ids)
        assertFalse("compras_hacer_pedido" in ids)
        assertFalse("compras_recibir_con_factura" in ids)
        assertFalse("compras_facturas_anular" in ids)
        assertFalse("clientes_crm" in ids)
        assertFalse("analitica_reportes" in ids)
    }

    @Test
    fun `plan completo con facturacion muestra apisunat y detecta campos faltantes`() {
        val modulosPlanFull = listOf(
            modulo("inventario"),
            modulo("ventas"),
            modulo("pos"),
            modulo("facturacion_electronica"),
            modulo("compras"),
            modulo("clientes"),
            modulo("analitica")
        )

        val estadoPendiente = EstadoOperativoFarmacia(
            nombreSede = "Sede Central",
            emisorCompleto = false,
            emisorFaltantes = listOf("Persona ID (APISUNAT)", "Token (APISUNAT)"),
            metodosPagoActivosCount = 1,
            cajaAbiertaHoy = true
        )

        val resueltos = MotorTutoriales.resolver(
            catalogoBase = CatalogoTutorialesBase.todos,
            modulosDelPlan = modulosPlanFull,
            modulosVisiblesUsuario = modulosPlanFull,
            permisos = permisosDueno,
            estadoOperativo = estadoPendiente
        )

        val guiaApisunat = resueltos.first { it.definicion.id == "config_apisunat" }
        assertTrue(guiaApisunat.estaPendiente)
        assertTrue(guiaApisunat.estadoVivo!!.detalleEstado.contains("Persona ID (APISUNAT)"))
    }

    @Test
    fun `cajero sin permisos administrativos no ve guias de configuracion reservadas`() {
        val modulosPlan = listOf(
            modulo("inventario"),
            modulo("ventas"),
            modulo("facturacion")
        )
        val modulosCajero = listOf(
            modulo("inventario"),
            modulo("ventas")
        )

        val resueltos = MotorTutoriales.resolver(
            catalogoBase = CatalogoTutorialesBase.todos,
            modulosDelPlan = modulosPlan,
            modulosVisiblesUsuario = modulosCajero,
            permisos = permisosCajero,
            estadoOperativo = EstadoOperativoFarmacia(
                metodosPagoActivosCount = 2,
                cajaAbiertaHoy = true
            )
        )
        val ids = resueltos.map { it.definicion.id }.toSet()

        assertTrue("cobrar_venta" in ids)
        assertTrue("caja_abrir_turno" in ids)
        assertFalse("config_apisunat" in ids)
        assertFalse("metodos_pago" in ids)
        assertFalse("personal_permisos" in ids)
        assertFalse("reglas_caja_admin" in ids)
    }

    @Test
    fun `resumen de puesta en marcha se deriva en vivo y llega a todo listo`() {
        val modulosPlan = listOf(
            modulo("inventario"),
            modulo("ventas"),
            modulo("facturacion")
        )
        val estadoTodoOk = EstadoOperativoFarmacia(
            nombreSede = "Principal",
            emisorCompleto = true,
            metodosPagoActivosCount = 2,
            impresoraConfigurada = true,
            nombreImpresora = "Xprinter XP-80",
            tieneProductosEnSede = true,
            cajaAbiertaHoy = true
        )

        val resueltos = MotorTutoriales.resolver(
            catalogoBase = CatalogoTutorialesBase.todos,
            modulosDelPlan = modulosPlan,
            modulosVisiblesUsuario = modulosPlan,
            permisos = permisosDueno,
            estadoOperativo = estadoTodoOk
        )
        val resumen = MotorTutoriales.calcularResumenPuestaEnMarcha(resueltos)

        assertEquals(resumen.total, resumen.completados)
        assertTrue(resumen.todoListo)
        assertEquals(null, resumen.siguienteTutorialId)
    }

    @Test
    fun `cada flujo operativo y de compras tiene su propia guia independiente`() {
        val modulosPlan = listOf(modulo("inventario"), modulo("ventas"), modulo("pos"), modulo("compras"))
        val resueltos = MotorTutoriales.resolver(
            catalogoBase = CatalogoTutorialesBase.todos,
            modulosDelPlan = modulosPlan,
            modulosVisiblesUsuario = modulosPlan,
            permisos = permisosDueno,
            estadoOperativo = EstadoOperativoFarmacia()
        )
        val ids = resueltos.map { it.definicion.id }.toSet()

        // Inventario separado y guías contextuales de producto/lote
        assertTrue("crear_producto_normal" in ids)
        assertTrue("crear_medicamento" in ids)
        assertTrue("lotes_vencimientos" in ids)
        assertTrue("lote_ajustar_conteo" in ids)
        assertTrue("lote_sacar_stock" in ids)
        assertTrue("lote_retener_unidades" in ids)
        assertTrue("lote_retirar_lote" in ids)
        assertTrue("producto_precios_presentaciones" in ids)
        assertTrue("producto_kardex" in ids)
        assertTrue("producto_demanda" in ids)
        assertTrue("producto_ajustes" in ids)

        // POS y Caja separados
        assertTrue("caja_abrir_turno" in ids)
        assertTrue("caja_movimientos_cierre" in ids)
        assertTrue("ventas_ver_y_reimprimir" in ids)
        assertTrue("ventas_anular" in ids)
        assertTrue("devoluciones_reembolso" in ids)
        assertTrue("devoluciones_cambio" in ids)

        // Compras completamente desglosado
        assertTrue("compras_crear_proveedor" in ids)
        assertTrue("compras_hacer_pedido" in ids)
        assertTrue("compras_recibir_con_factura" in ids)
        assertTrue("compras_recibir_sin_factura" in ids)
        assertTrue("compras_recibir_pendiente" in ids)
        assertTrue("compras_aplicar_saldo_recepcion" in ids)
        assertTrue("compras_historial_ordenes" in ids)
        assertTrue("compras_facturas_pagar" in ids)
        assertTrue("compras_facturas_nota_credito" in ids)
        assertTrue("compras_facturas_anular" in ids)
        assertTrue("compras_saldo_favor_proveedor" in ids)
    }
}
