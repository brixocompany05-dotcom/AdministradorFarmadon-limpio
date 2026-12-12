package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.compras.ui.componentes.proveedores.etiquetaMovimientoSaldo
import com.app.administradorfarmadon.inventario.compartido.datos.mapearMovimientoHistorial
import com.app.administradorfarmadon.inventario.compartido.modelo.MovimientoSaldoProveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Pruebas unitarias de blindaje para el cierre de Compras, Facturas y Mercancía (R1, R3, R11, R14).
 * Valida los 6 bloques del plan:
 * 1. Cuadre real del crédito: desglose nunca supera saldo a favor real.
 * 2. Mensaje honesto de anexo de factura: contado sin comprobante queda PENDIENTE.
 * 3. Directorio de facturas distingue estado cargando de 'Sin resultados'.
 * 5. MonedaHelper sin moneda configurada nunca retorna 'S/'.
 * 6. Etiqueta de saldo proveedor no adivina método de pago desde texto libre.
 */
class CierreComprasEjecucionTest {

    @Before
    fun setUp() {
        SessionManager.testClienteId = "FARMACIA_TEST"
        SessionManager.testSucursalId = "SUCURSAL_TEST"
        SessionManager.testMonedaSimbolo = ""
        SessionManager.testMonedaCodigo = ""
    }

    @After
    fun tearDown() {
        SessionManager.testClienteId = null
        SessionManager.testSucursalId = null
        SessionManager.testMonedaSimbolo = null
        SessionManager.testMonedaCodigo = null
    }

    // ── BLOQUE 1: CUADRE REAL DEL CRÉDITO ──

    @Test
    fun `bloque 1 - nota de 100 mas reembolso de 100 sin nota deja lista vacia y saldoAFavor cero`() {
        val historial = listOf(
            MovimientoSaldoProveedor(
                id = "mov-1",
                tipo = "SALDO_A_FAVOR_NOTA_CREDITO",
                monto = 100.0,
                numeroDocumento = "NC-001"
            ),
            MovimientoSaldoProveedor(
                id = "mov-2",
                tipo = "REEMBOLSO_CREDITO",
                monto = 100.0,
                // Sin creditoId ni notaCreditoId: reembolso sin nota asignada
                creditoId = "",
                notaCreditoId = ""
            )
        )

        val proveedor = Proveedor(
            id = "prov-1",
            nombre = "Droguería Test",
            saldoAFavor = 0.0,
            historialSaldoAFavor = historial
        )

        val disponibles = proveedor.calcularCreditosDisponibles()

        assertTrue(
            "Con saldoAFavor = 0.0, el desglose de notas disponibles debe ser vacio",
            disponibles.isEmpty()
        )
    }

    @Test
    fun `bloque 1 - exceso en desglose se descuenta de notas mas antiguas y elimina las que llegan a cero`() {
        // Dos notas: Nota 1 (40.0) y Nota 2 (60.0). Total en notas = 100.0.
        // Pero saldoAFavor real del servidor es 50.0 (debido a egresos sin nota).
        val historial = listOf(
            MovimientoSaldoProveedor(
                id = "mov-nc-1",
                tipo = "SALDO_A_FAVOR_NOTA_CREDITO",
                monto = 40.0,
                numeroDocumento = "NC-001"
            ),
            MovimientoSaldoProveedor(
                id = "mov-nc-2",
                tipo = "SALDO_A_FAVOR_NOTA_CREDITO",
                monto = 60.0,
                numeroDocumento = "NC-002"
            )
        )

        val proveedor = Proveedor(
            id = "prov-1",
            nombre = "Droguería Test",
            saldoAFavor = 50.0,
            historialSaldoAFavor = historial
        )

        val disponibles = proveedor.calcularCreditosDisponibles()

        // El exceso es 100 - 50 = 50.
        // La más antigua (NC-001, 40) debe eliminarse totalmente (40 consumidos).
        // La siguiente (NC-002, 60) debe absorber los 10 restantes, quedando en 50.
        assertEquals(1, disponibles.size)
        assertEquals("NC-002", disponibles[0].numeroDocumento)
        assertEquals(50.0, disponibles[0].montoDisponible, 0.0001)
        assertEquals(proveedor.saldoAFavor, disponibles.sumOf { it.montoDisponible }, 0.0001)
    }

    @Test
    fun `bloque 1 - reparto con creditoId real asigna consumo a la nota especifica y mantiene saldo total`() {
        val historial = listOf(
            MovimientoSaldoProveedor(
                id = "mov-nc-1",
                tipo = "SALDO_A_FAVOR_NOTA_CREDITO",
                monto = 100.0,
                creditoId = "nc-1",
                notaCreditoId = "nc-1",
                numeroDocumento = "NC-001"
            ),
            MovimientoSaldoProveedor(
                id = "mov-nc-2",
                tipo = "SALDO_A_FAVOR_NOTA_CREDITO",
                monto = 100.0,
                creditoId = "nc-2",
                notaCreditoId = "nc-2",
                numeroDocumento = "NC-002"
            ),
            MovimientoSaldoProveedor(
                id = "mov-uso",
                tipo = "USO_CREDITO_FACTURA",
                monto = 50.0,
                creditoId = "nc-2"
            )
        )

        val proveedor = Proveedor(
            id = "prov-1",
            nombre = "Droguería Test",
            saldoAFavor = 150.0,
            historialSaldoAFavor = historial
        )

        val disponibles = proveedor.calcularCreditosDisponibles()

        assertEquals(2, disponibles.size)
        val nota1 = disponibles.find { it.numeroDocumento == "NC-001" }
        val nota2 = disponibles.find { it.numeroDocumento == "NC-002" }
        requireNotNull(nota1)
        requireNotNull(nota2)
        assertEquals(100.0, nota1.montoDisponible, 0.0001)
        assertEquals(50.0, nota2.montoDisponible, 0.0001)
        assertEquals(150.0, disponibles.sumOf { it.montoDisponible }, 0.0001)
    }

    @Test
    fun `bloque 1 - mapearMovimientoHistorial mapea los 16 campos sin omitir trazabilidad`() {
        val map = mapOf(
            "id" to "mov-123",
            "tipo" to "SALDO_A_FAVOR_NOTA_CREDITO",
            "monto" to 150.50,
            "facturaId" to "fact-456",
            "facturaNumero" to "F001-99",
            "motivo" to "Devolución mercadería",
            "documento" to "NC-0099",
            "fechaLegible" to "26/09/2026",
            "fechaMs" to 1700000000000L,
            "usuarioNombre" to "Juan Pérez",
            "usuarioEmail" to "juan@farmadon.pe",
            "creditoId" to "cred-789",
            "notaCreditoId" to "nc-789",
            "numeroDocumento" to "NC-0099-B",
            "facturaOrigen" to "F001-99-ORIG",
            "origenNota" to "NOTA_DEVOLUCION"
        )

        val mov = mapearMovimientoHistorial(map)
        requireNotNull(mov)
        assertEquals("mov-123", mov.id)
        assertEquals("SALDO_A_FAVOR_NOTA_CREDITO", mov.tipo)
        assertEquals(150.50, mov.monto, 0.0001)
        assertEquals("fact-456", mov.facturaId)
        assertEquals("F001-99", mov.facturaNumero)
        assertEquals("Devolución mercadería", mov.motivo)
        assertEquals("NC-0099", mov.documento)
        assertEquals("26/09/2026", mov.fechaLegible)
        assertEquals(1700000000000L, mov.fechaMs)
        assertEquals("Juan Pérez", mov.usuarioNombre)
        assertEquals("juan@farmadon.pe", mov.usuarioEmail)
        assertEquals("cred-789", mov.creditoId)
        assertEquals("nc-789", mov.notaCreditoId)
        assertEquals("NC-0099-B", mov.numeroDocumento)
        assertEquals("F001-99-ORIG", mov.facturaOrigen)
        assertEquals("NOTA_DEVOLUCION", mov.origenNota)
    }

    @Test
    fun `bloque 1 - consumo con prefijo anulacion descuenta saldo historico sin origen`() {
        val historial = listOf(
            MovimientoSaldoProveedor(
                id = "mov-ingreso-anulacion",
                tipo = "SALDO_A_FAVOR_ANULACION",
                monto = 80.0,
                facturaNumero = "F001-100"
            ),
            MovimientoSaldoProveedor(
                id = "mov-consumo-anulacion",
                tipo = "USO_CREDITO_FACTURA",
                monto = 30.0,
                creditoId = "anulacion-f001-100"
            )
        )

        val proveedor = Proveedor(
            id = "prov-anulacion",
            nombre = "Proveedor Anulado",
            saldoAFavor = 50.0,
            historialSaldoAFavor = historial
        )

        val disponibles = proveedor.calcularCreditosDisponibles()
        assertEquals(1, disponibles.size)
        assertEquals("CREDITO_ANTERIOR", disponibles[0].creditoId)
        assertEquals(50.0, disponibles[0].montoDisponible, 0.0001)
    }

    @Test
    fun `reconciliacion negativa se atribuye a la unica nota de su factura`() {
        // Caso real: una nota quedó registrada por S/ 20.00 y un ajuste
        // posterior de −S/ 19.90 corrigió el excedente. El detalle debe
        // mostrar la nota con S/ 0.10 disponible, no S/ 20.00.
        val historial = listOf(
            MovimientoSaldoProveedor(
                id = "RECLAMO-1",
                tipo = "SALDO_A_FAVOR_NOTA_CREDITO",
                monto = 20.0,
                creditoId = "RECLAMO-1",
                facturaId = "fact-1",
                facturaNumero = "F001-0001",
                numeroDocumento = "NC-TEST-008",
                fechaLegible = "07/11/2026",
                usuarioNombre = "Ana"
            ),
            MovimientoSaldoProveedor(
                id = "RECLAMO-1-reconciliacion",
                tipo = "RECONCILIACION_SALDO_A_FAVOR",
                monto = -19.90,
                // El ajuste viejo no trae el creditoId de la nota.
                creditoId = "RECLAMO-1-reconciliacion",
                facturaId = "fact-1",
                facturaNumero = "F001-0001",
                numeroDocumento = "NC-TEST-008"
            )
        )

        val proveedor = Proveedor(
            id = "prov-1",
            nombre = "Droguería Test",
            saldoAFavor = 0.10,
            historialSaldoAFavor = historial
        )

        val disponibles = proveedor.calcularCreditosDisponibles()

        assertEquals(1, disponibles.size)
        assertEquals("NC-TEST-008", disponibles[0].numeroDocumento)
        assertEquals(20.0, disponibles[0].montoOriginal, 0.0001)
        assertEquals(0.10, disponibles[0].montoDisponible, 0.0001)
    }

    // ── BLOQUE 2: MENSAJE HONESTO DE FACTURA ANEXADA ──

    @Test
    fun `bloque 2 - condicion Contado sin comprobante anuncia quedo PENDIENTE`() {
        val mensajeVacio = ComprasHelper.describirEstadoCuentaAnexo(
            condicionPago = "Contado",
            numeroComprobantePago = ""
        )
        val mensajeEspacios = ComprasHelper.describirEstadoCuentaAnexo(
            condicionPago = "Contado",
            numeroComprobantePago = "   "
        )

        assertEquals("quedó PENDIENTE (no se registró comprobante de pago)", mensajeVacio)
        assertEquals("quedó PENDIENTE (no se registró comprobante de pago)", mensajeEspacios)
    }

    @Test
    fun `bloque 2 - condicion Contado con comprobante registrado anuncia quedo PAGADA`() {
        val mensaje = ComprasHelper.describirEstadoCuentaAnexo(
            condicionPago = "Contado",
            numeroComprobantePago = "OP-98765"
        )
        assertEquals("quedó PAGADA", mensaje)
    }

    @Test
    fun `bloque 2 - otra condicion anuncia que aparece en Cuentas por Pagar`() {
        val mensaje = ComprasHelper.describirEstadoCuentaAnexo(
            condicionPago = "Crédito 30 días",
            numeroComprobantePago = ""
        )
        assertEquals("ya aparece en Cuentas por Pagar", mensaje)
    }

    // ── BLOQUE 3: DISTINCIÓN DE CARGANDO EN DIRECTORIO DE FACTURAS ──

    @Test
    fun `bloque 3 - cargando true con lista vacia clasifica como CARGANDO y no como SIN_RESULTADOS`() {
        val estado = clasificarEstadoVacioDirectorioFacturas(
            cargando = true,
            errorEscucha = null
        )
        assertEquals(
            "Durante la carga remota debe mostrarse el estado CARGANDO",
            EstadoDirectorioFacturasVacio.CARGANDO,
            estado
        )
        assertNotEquals(EstadoDirectorioFacturasVacio.SIN_RESULTADOS, estado)
    }

    @Test
    fun `bloque 3 - errorEscucha clasifica como ERROR independientemente de cargando`() {
        val estado = clasificarEstadoVacioDirectorioFacturas(
            cargando = true,
            errorEscucha = "Fallo de conexión"
        )
        assertEquals(EstadoDirectorioFacturasVacio.ERROR, estado)
    }

    @Test
    fun `bloque 3 - cargando false sin error clasifica como SIN_RESULTADOS`() {
        val estado = clasificarEstadoVacioDirectorioFacturas(
            cargando = false,
            errorEscucha = null
        )
        assertEquals(EstadoDirectorioFacturasVacio.SIN_RESULTADOS, estado)
    }

    // ── BLOQUE 5: MONEDA SIN CONFIGURACIÓN NUNCA DEVUELVE S BARRA ──

    @Test
    fun `bloque 5 - sin moneda configurada simboloMoneda devuelve guion y no S barra`() {
        SessionManager.testMonedaSimbolo = ""
        SessionManager.testMonedaCodigo = ""

        val simbolo = MonedaHelper.simboloMoneda()

        assertEquals("—", simbolo)
        assertFalse(
            "Sin moneda configurada nunca debe asumir soles (S/)",
            simbolo.contains("S/")
        )
    }

    @Test
    fun `bloque 5 - formatear y formatearSimple no inventan S barra cuando no hay configuracion`() {
        SessionManager.testMonedaSimbolo = ""
        SessionManager.testMonedaCodigo = ""

        val conCodigo = MonedaHelper.formatear(150.0)
        val simple = MonedaHelper.formatearSimple(150.0)

        assertEquals("— 150.00", conCodigo)
        assertEquals("— 150.00", simple)
    }

    @Test
    fun `bloque 5 - formatear con codigo y sin simbolo devuelve USD 150_00 y no USD 150_00 USD`() {
        SessionManager.testMonedaSimbolo = ""
        SessionManager.testMonedaCodigo = "USD"

        val formateado = MonedaHelper.formatear(150.0)
        assertEquals("USD 150.00", formateado)
    }

    @Test
    fun `bloque 5 - formatearConSigno sin moneda no produce texto roto`() {
        SessionManager.testMonedaSimbolo = ""
        SessionManager.testMonedaCodigo = ""

        val positivo = MonedaHelper.formatearConSigno(50.0)
        val negativo = MonedaHelper.formatearConSigno(-20.0)
        val cero = MonedaHelper.formatearConSigno(0.0)

        assertEquals("+ — 50.00", positivo)
        assertEquals("- — 20.00", negativo)
        assertEquals("— 0.00", cero)
    }

    @Test
    fun `bloque 5 - formatear con simbolo y codigo incluye codigo entre parentesis`() {
        SessionManager.testMonedaSimbolo = "$"
        SessionManager.testMonedaCodigo = "USD"

        val formateado = MonedaHelper.formatear(150.0)
        assertEquals("$ 150.00 (USD)", formateado)
    }

    // ── BLOQUE 6: NO ADIVINAR MÉTODO DE PAGO EN SALDO PROVEEDOR ──

    @Test
    fun `bloque 6 - etiquetaMovimientoSaldo mapea tipos sin inventar metodo de pago`() {
        val etiquetaReembolso = etiquetaMovimientoSaldo("REEMBOLSO_CREDITO")
        val etiquetaCobro = etiquetaMovimientoSaldo("SALDO_COBRADO_EFECTIVO")

        assertFalse(
            "No debe adivinar método desde el texto del motivo",
            etiquetaReembolso.contains("por transferencia")
        )
        assertEquals("Reembolsado", etiquetaReembolso)
        assertEquals("Cobrado", etiquetaCobro)
    }

    @Test
    fun `bloque 6 - tipos de movimiento estandar usan rotulos claros y respaldados`() {
        assertEquals("Reembolsado", etiquetaMovimientoSaldo("REEMBOLSO_SALDO_A_FAVOR"))
        assertEquals("Cobrado", etiquetaMovimientoSaldo("COBRO_EFECTIVO"))
        assertEquals("Crédito por nota de crédito", etiquetaMovimientoSaldo("SALDO_A_FAVOR_NOTA_CREDITO"))
        assertEquals("Saldo a favor por anulación", etiquetaMovimientoSaldo("SALDO_A_FAVOR_ANULACION"))
        assertEquals("Crédito aplicado a factura", etiquetaMovimientoSaldo("USO_CREDITO_FACTURA"))
        assertEquals("Crédito aplicado a factura", etiquetaMovimientoSaldo("USO_SALDO_A_FAVOR"))
        assertEquals("Usado en recepción", etiquetaMovimientoSaldo("SALDO_USADO_RECEPCION"))
        assertEquals("Declarado perdido", etiquetaMovimientoSaldo("SALDO_DECLARADO_PERDIDO"))
        assertEquals("Declarado perdido", etiquetaMovimientoSaldo("PERDIDA"))
        assertEquals("Movimiento", etiquetaMovimientoSaldo(""))
    }
}
