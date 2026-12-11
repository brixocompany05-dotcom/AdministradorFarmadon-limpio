package com.app.administradorfarmadon.notificaciones

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic.AlertaProducto
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic.Severidad
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic.TipoAlerta
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.stock.logica.DetectorStock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class EvaluadorAlertasInventarioTest {

    private fun productoBase(
        id: String = "p1",
        activo: Boolean = true,
        stock: Int = 5,
        stockFisico: Double = 5.0,
        stockBloqueado: Int = 0,
        minStock: Int = 2,
        lotes: List<LoteProducto> = listOf(LoteProducto(numero = "L1", cantidad = stockFisico))
    ) = PharmProduct(
        id = id,
        name = "Amoxicilina 500 mg",
        presentation = "Caja",
        code = "123",
        category = "Antibióticos",
        stock = stock,
        stockBloqueado = stockBloqueado,
        stockFisico = stockFisico,
        minStock = minStock,
        expiryDate = "12/2028",
        status = "Disponible",
        lotes = lotes,
        activo = activo
    )

    @Test
    fun `producto pausado no genera alerta de stock bajo ni agotado`() {
        val pausado = productoBase(activo = false, stock = 0, stockFisico = 0.0, minStock = 5)
        assertTrue(DetectorStock.detectar(pausado).isEmpty())
    }

    @Test
    fun `fraccion mayor al minimo no dispara falsa alerta por redondeo`() {
        val producto = productoBase(stock = 1, stockFisico = 1.4, minStock = 1)
        assertTrue(DetectorStock.detectar(producto).isEmpty())
    }

    @Test
    fun `stock exacto en minimo y por debajo disparan STOCK_BAJO en panel`() {
        val enMinimo = productoBase(id = "p_min", stock = 2, stockFisico = 2.0, minStock = 2)
        val bajoMinimo = productoBase(id = "p_bajo", stock = 1, stockFisico = 1.0, minStock = 2)

        val alertas = InventarioAlertasLogic.calcularAlertas(listOf(enMinimo, bajoMinimo))
        assertEquals(2, alertas.size)
        assertEquals(TipoAlerta.STOCK_BAJO, alertas.first { it.productId == "p_min" }.tipo)
        assertEquals(TipoAlerta.STOCK_BAJO, alertas.first { it.productId == "p_bajo" }.tipo)
    }

    @Test
    fun `retener todo en cuarentena deja disponible en cero y dispara STOCK_AGOTADO`() {
        val retenido = productoBase(
            id = "p_ret",
            stock = 0,
            stockFisico = 0.0,
            stockBloqueado = 4,
            minStock = 2,
            lotes = listOf(LoteProducto(numero = "L1", cantidad = 0.0, cantidadBloqueada = 4.0))
        )
        val alertas = InventarioAlertasLogic.calcularAlertas(listOf(retenido))
        assertEquals(1, alertas.size)
        assertEquals(TipoAlerta.STOCK_AGOTADO, alertas.first().tipo)
        assertEquals(Severidad.CRITICA, alertas.first().severidad)
    }

    @Test
    fun `producto nuevo sin historial de lotes no genera ruido en panel`() {
        val nuevo = productoBase(
            id = "p_nuevo",
            stock = 0,
            stockFisico = 0.0,
            minStock = 5,
            lotes = emptyList()
        )
        assertTrue(InventarioAlertasLogic.calcularAlertas(listOf(nuevo)).isEmpty())
    }

    @Test
    fun `transicion de alertas no duplica en mismo nivel pero escala y se limpia al reponer`() {
        val alertaBajo = AlertaProducto(
            productId = "p1",
            productName = "Amoxicilina",
            tipo = TipoAlerta.STOCK_BAJO,
            mensaje = "Stock por debajo del mínimo",
            severidad = Severidad.ALTA,
            valorActual = "2",
            valorReferencia = "Mín: 3"
        )
        val alertaAgotado = alertaBajo.copy(
            tipo = TipoAlerta.STOCK_AGOTADO,
            mensaje = "Sin stock disponible (se agotó)",
            severidad = Severidad.CRITICA,
            valorActual = "0"
        )

        // 1. Primera caída a STOCK_BAJO -> notifica
        val paso1 = EvaluadorTransicionAlertas.evaluar(
            alertasActuales = listOf(alertaBajo),
            estadosPrevios = emptyMap()
        )
        assertEquals(1, paso1.porNotificar.size)
        assertEquals("STOCK_BAJO", paso1.nuevosEstados["p1"])

        // 2. Sigue en STOCK_BAJO -> NO duplica
        val paso2 = EvaluadorTransicionAlertas.evaluar(
            alertasActuales = listOf(alertaBajo.copy(valorActual = "1")),
            estadosPrevios = paso1.nuevosEstados
        )
        assertTrue(paso2.porNotificar.isEmpty())

        // 3. Escala a STOCK_AGOTADO -> SÍ notifica
        val paso3 = EvaluadorTransicionAlertas.evaluar(
            alertasActuales = listOf(alertaAgotado),
            estadosPrevios = paso2.nuevosEstados
        )
        assertEquals(1, paso3.porNotificar.size)
        assertEquals(TipoAlerta.STOCK_AGOTADO, paso3.porNotificar.first().tipo)

        // 4. Se repone (desaparece de alertas) -> limpia estado previo
        val paso4 = EvaluadorTransicionAlertas.evaluar(
            alertasActuales = emptyList(),
            estadosPrevios = paso3.nuevosEstados,
            evaluadosIds = setOf("p1"),
            esUniversoCompleto = false
        )
        assertFalse(paso4.nuevosEstados.containsKey("p1"))

        // 5. Si ya estaba marcada como vista en sede -> no dispara push
        val keyLeida = InventarioAlertasLogic.claveVisto("p1", TipoAlerta.STOCK_BAJO.name, "")
        val paso5 = EvaluadorTransicionAlertas.evaluar(
            alertasActuales = listOf(alertaBajo),
            estadosPrevios = emptyMap(),
            readAlertKeys = setOf(keyLeida)
        )
        assertTrue(paso5.porNotificar.isEmpty())
    }

    @Test
    fun `proximo a vencer dentro del plazo aparece en el panel como ALTA`() {
        val en60Dias = SimpleDateFormat("dd/MM/yyyy", Locale.US)
            .format(Date(System.currentTimeMillis() + 60L * 86_400_000L))
        val producto = productoBase(
            id = "p_prox",
            lotes = listOf(
                LoteProducto(loteId = "lote-60", numero = "L-60", vencimiento = en60Dias, cantidad = 5.0)
            )
        )

        val alertas = InventarioAlertasLogic.calcularAlertas(listOf(producto))

        assertEquals(1, alertas.size)
        assertEquals(TipoAlerta.VENCIMIENTO_PROXIMO, alertas.first().tipo)
        assertEquals(Severidad.ALTA, alertas.first().severidad)
    }

    @Test
    fun `proximo a vencer va despues del stock bajo en el orden del panel`() {
        val en60Dias = SimpleDateFormat("dd/MM/yyyy", Locale.US)
            .format(Date(System.currentTimeMillis() + 60L * 86_400_000L))
        val proximo = productoBase(
            id = "p_prox",
            lotes = listOf(
                LoteProducto(loteId = "lote-60", numero = "L-60", vencimiento = en60Dias, cantidad = 5.0)
            )
        )
        val bajo = productoBase(id = "p_bajo", stock = 1, stockFisico = 1.0)

        val alertas = InventarioAlertasLogic.calcularAlertas(listOf(proximo, bajo))

        assertEquals(listOf("p_bajo", "p_prox"), alertas.map { it.productId })
    }

    @Test
    fun `transicion proximo a vencer notifica una vez y escala a vencido`() {
        val proximo = AlertaProducto(
            productId = "p1",
            productName = "Amoxicilina",
            tipo = TipoAlerta.VENCIMIENTO_PROXIMO,
            mensaje = "Vence en 60 días",
            severidad = Severidad.ALTA,
            valorActual = "15/02/2027",
            valorReferencia = "< 90 días",
            subclave = "lote-60"
        )

        // 1. Primera vez en ventana de aviso -> sí notifica (entra al resumen agrupado)
        val paso1 = EvaluadorTransicionAlertas.evaluar(
            alertasActuales = listOf(proximo),
            estadosPrevios = emptyMap()
        )
        assertEquals(1, paso1.porNotificar.size)
        assertEquals("VENCIMIENTO_PROXIMO", paso1.nuevosEstados["p1|VENCIMIENTO_PROXIMO|lote-60"])

        // 2. Sigue en próximo (solo cambió el conteo de días) -> NO duplica
        val paso2 = EvaluadorTransicionAlertas.evaluar(
            alertasActuales = listOf(proximo.copy(mensaje = "Vence en 59 días")),
            estadosPrevios = paso1.nuevosEstados
        )
        assertTrue(paso2.porNotificar.isEmpty())
        assertEquals("VENCIMIENTO_PROXIMO", paso2.nuevosEstados["p1|VENCIMIENTO_PROXIMO|lote-60"])

        // 3. Escala a vencido -> vuelve a notificar, esta vez como individual
        val paso3 = EvaluadorTransicionAlertas.evaluar(
            alertasActuales = listOf(
                proximo.copy(
                    tipo = TipoAlerta.VENCIDO,
                    mensaje = "Vencido hace 1 día",
                    severidad = Severidad.CRITICA
                )
            ),
            estadosPrevios = paso2.nuevosEstados
        )
        assertEquals(1, paso3.porNotificar.size)
        assertEquals(TipoAlerta.VENCIDO, paso3.porNotificar.first().tipo)

        // 4. Ya vista en la sede -> el próximo no empuja de nuevo
        val keyLeida = InventarioAlertasLogic.claveVisto("p1", TipoAlerta.VENCIMIENTO_PROXIMO.name, "lote-60")
        val paso4 = EvaluadorTransicionAlertas.evaluar(
            alertasActuales = listOf(proximo),
            estadosPrevios = emptyMap(),
            readAlertKeys = setOf(keyLeida)
        )
        assertTrue(paso4.porNotificar.isEmpty())
    }

    @Test
    fun `dos lotes vencidos del mismo producto son dos alertas del panel`() {
        val producto = productoBase(
            id = "p_doble",
            stock = 10,
            stockFisico = 10.0,
            minStock = 2,
            lotes = listOf(
                LoteProducto(loteId = "lote-a", numero = "L-A", vencimiento = "01/01/2020", cantidad = 5.0),
                LoteProducto(loteId = "lote-b", numero = "L-B", vencimiento = "02/01/2020", cantidad = 5.0)
            )
        )

        val alertas = InventarioAlertasLogic.calcularAlertas(listOf(producto))

        assertEquals(2, alertas.size)
        assertTrue(alertas.all { it.tipo == TipoAlerta.VENCIDO })
        assertEquals(setOf("lote-a", "lote-b"), alertas.map { it.subclave }.toSet())
    }

    @Test
    fun `lote vencido y lote proximo del mismo producto conviven en el panel`() {
        val en60Dias = SimpleDateFormat("dd/MM/yyyy", Locale.US)
            .format(Date(System.currentTimeMillis() + 60L * 86_400_000L))
        val producto = productoBase(
            id = "p_mixto",
            stock = 10,
            stockFisico = 10.0,
            minStock = 2,
            lotes = listOf(
                LoteProducto(loteId = "lote-vencido", numero = "L-V", vencimiento = "01/01/2020", cantidad = 5.0),
                LoteProducto(loteId = "lote-proximo", numero = "L-P", vencimiento = en60Dias, cantidad = 5.0)
            )
        )

        val alertas = InventarioAlertasLogic.calcularAlertas(listOf(producto))

        assertEquals(
            setOf(TipoAlerta.VENCIDO, TipoAlerta.VENCIMIENTO_PROXIMO),
            alertas.map { it.tipo }.toSet()
        )
        assertEquals(setOf("lote-vencido", "lote-proximo"), alertas.map { it.subclave }.toSet())
    }

    private fun alertaVencida(subclave: String) = AlertaProducto(
        productId = "p1",
        productName = "Amoxicilina",
        tipo = TipoAlerta.VENCIDO,
        mensaje = "Vencido hace 10 días",
        severidad = Severidad.CRITICA,
        valorActual = "01/01/2020",
        valorReferencia = "Vencido",
        subclave = subclave
    )

    @Test
    fun `transicion por lote dos lotes vencidos notifican por separado y no se repiten`() {
        val loteA = alertaVencida("lote-a")
        val loteB = alertaVencida("lote-b")

        // 1. Ambos lotes aparecen -> notifican los dos, cada uno con su estado
        val paso1 = EvaluadorTransicionAlertas.evaluar(
            alertasActuales = listOf(loteA, loteB),
            estadosPrevios = emptyMap()
        )
        assertEquals(2, paso1.porNotificar.size)
        assertEquals(
            setOf("p1|VENCIDO|lote-a", "p1|VENCIDO|lote-b"),
            paso1.nuevosEstados.keys
        )

        // 2. Mismos lotes otra vez -> ninguna repetición
        val paso2 = EvaluadorTransicionAlertas.evaluar(
            alertasActuales = listOf(loteA, loteB),
            estadosPrevios = paso1.nuevosEstados
        )
        assertTrue(paso2.porNotificar.isEmpty())

        // 3. Se retira el lote B (universo completo) -> solo queda el estado de A
        val paso3 = EvaluadorTransicionAlertas.evaluar(
            alertasActuales = listOf(loteA),
            estadosPrevios = paso2.nuevosEstados
        )
        assertTrue(paso3.porNotificar.isEmpty())
        assertEquals(setOf("p1|VENCIDO|lote-a"), paso3.nuevosEstados.keys)

        // 4. Evaluación parcial del producto con solo el lote A -> B también se limpia
        val paso4 = EvaluadorTransicionAlertas.evaluar(
            alertasActuales = listOf(loteA),
            estadosPrevios = paso1.nuevosEstados,
            evaluadosIds = setOf("p1"),
            esUniversoCompleto = false
        )
        assertEquals(setOf("p1|VENCIDO|lote-a"), paso4.nuevosEstados.keys)
    }

    @Test
    fun `transicion por lote lo visto de un lote no apaga el otro y la clave legada no repite`() {
        val loteA = alertaVencida("lote-a")
        val loteB = alertaVencida("lote-b")

        // 1. El lote A ya fue visto en la sede; el B no -> solo empuja B
        val keyVistaA = InventarioAlertasLogic.claveVisto("p1", TipoAlerta.VENCIDO.name, "lote-a")
        val paso1 = EvaluadorTransicionAlertas.evaluar(
            alertasActuales = listOf(loteA, loteB),
            estadosPrevios = emptyMap(),
            readAlertKeys = setOf(keyVistaA)
        )
        assertEquals(1, paso1.porNotificar.size)
        assertEquals("lote-b", paso1.porNotificar.first().subclave)

        // 2. Estado guardado con la clave vieja por producto -> no repite tras actualizar
        val paso2 = EvaluadorTransicionAlertas.evaluar(
            alertasActuales = listOf(loteA),
            estadosPrevios = mapOf("p1" to "VENCIDO")
        )
        assertTrue(paso2.porNotificar.isEmpty())
    }

    @Test
    fun `transicion critico avisa al entrar a 30 dias una vez por lote y escala a vencido`() {
        fun enLote(tipo: TipoAlerta, mensaje: String, severidad: Severidad) = AlertaProducto(
            productId = "p1",
            productName = "Amoxicilina",
            tipo = tipo,
            mensaje = mensaje,
            severidad = severidad,
            valorActual = "15/02/2027",
            valorReferencia = "≤ 30 días",
            subclave = "lote-x"
        )
        val proximo = enLote(TipoAlerta.VENCIMIENTO_PROXIMO, "Vence en 45 días", Severidad.ALTA)
        val critico = enLote(TipoAlerta.VENCIMIENTO_CRITICO, "Vence en 20 días", Severidad.CRITICA)
        val vencido = enLote(TipoAlerta.VENCIDO, "Vencido hace 1 día", Severidad.CRITICA)

        // 1. Próximo a vencer -> avisa (resumen agrupado)
        val paso1 = EvaluadorTransicionAlertas.evaluar(
            alertasActuales = listOf(proximo),
            estadosPrevios = emptyMap()
        )
        assertEquals(1, paso1.porNotificar.size)

        // 2. Entra a ≤30 días (mismo lote) -> vuelve a avisar, ya como crítico
        val paso2 = EvaluadorTransicionAlertas.evaluar(
            alertasActuales = listOf(critico),
            estadosPrevios = paso1.nuevosEstados
        )
        assertEquals(1, paso2.porNotificar.size)
        assertEquals(TipoAlerta.VENCIMIENTO_CRITICO, paso2.porNotificar.first().tipo)
        assertEquals(
            setOf("p1|VENCIMIENTO_CRITICO|lote-x"),
            paso2.nuevosEstados.keys
        )

        // 3. Sigue crítico (solo bajó el conteo) -> NO duplica
        val paso3 = EvaluadorTransicionAlertas.evaluar(
            alertasActuales = listOf(critico.copy(mensaje = "Vence en 19 días")),
            estadosPrevios = paso2.nuevosEstados
        )
        assertTrue(paso3.porNotificar.isEmpty())

        // 4. Vence de verdad -> escala y avisa como vencido
        val paso4 = EvaluadorTransicionAlertas.evaluar(
            alertasActuales = listOf(vencido),
            estadosPrevios = paso3.nuevosEstados
        )
        assertEquals(1, paso4.porNotificar.size)
        assertEquals(TipoAlerta.VENCIDO, paso4.porNotificar.first().tipo)

        // 5. El crítico ya visto en la sede no empuja otra vez
        val keyVista = InventarioAlertasLogic.claveVisto("p1", TipoAlerta.VENCIMIENTO_CRITICO.name, "lote-x")
        val paso5 = EvaluadorTransicionAlertas.evaluar(
            alertasActuales = listOf(critico),
            estadosPrevios = emptyMap(),
            readAlertKeys = setOf(keyVista)
        )
        assertTrue(paso5.porNotificar.isEmpty())
    }
}
