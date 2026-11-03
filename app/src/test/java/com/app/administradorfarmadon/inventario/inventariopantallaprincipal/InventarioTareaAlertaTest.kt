package com.app.administradorfarmadon.inventario.inventariopantallaprincipal

import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Regla única de "qué tarea resuelve esta alerta" (R14/R18).
 *
 * Cada aviso del panel tiene UNA tarea concreta y una pestaña con la que se
 * abre la ficha. Sin esta regla, todos los avisos abrían la misma ficha y la
 * persona tenía que descubrir sola qué pestaña tocaba.
 */
class InventarioTareaAlertaTest {

    private fun tarea(tipo: InventarioAlertasLogic.TipoAlerta) =
        InventarioAlertasLogic.tareaDe(tipo)

    @Test
    fun faltaMercaderia_pideRegistrarEntrada() {
        assertEquals(
            InventarioAlertasLogic.TareaAlerta.REGISTRAR_ENTRADA,
            tarea(InventarioAlertasLogic.TipoAlerta.STOCK_AGOTADO)
        )
        assertEquals(
            InventarioAlertasLogic.TareaAlerta.REGISTRAR_ENTRADA,
            tarea(InventarioAlertasLogic.TipoAlerta.STOCK_BAJO)
        )
        assertEquals(
            InventarioAlertasLogic.TareaAlerta.REGISTRAR_ENTRADA,
            tarea(InventarioAlertasLogic.TipoAlerta.PENDIENTE_DE_ABASTECIMIENTO)
        )
        assertEquals(
            InventarioAlertasLogic.TareaAlerta.REGISTRAR_ENTRADA,
            tarea(InventarioAlertasLogic.TipoAlerta.PRESENTACION_AGOTADA)
        )
    }

    @Test
    fun loteVencidoOPorVencer_pideRetirarEseLote() {
        assertEquals(
            InventarioAlertasLogic.TareaAlerta.RETIRAR_LOTE,
            tarea(InventarioAlertasLogic.TipoAlerta.VENCIDO)
        )
        assertEquals(
            InventarioAlertasLogic.TareaAlerta.RETIRAR_LOTE,
            tarea(InventarioAlertasLogic.TipoAlerta.VENCIMIENTO_CRITICO)
        )
        assertEquals(
            InventarioAlertasLogic.TareaAlerta.RETIRAR_LOTE,
            tarea(InventarioAlertasLogic.TipoAlerta.VENCIMIENTO_PROXIMO)
        )
    }

    @Test
    fun fechaIlegible_pideRevisarElLote() {
        assertEquals(
            InventarioAlertasLogic.TareaAlerta.CORREGIR_LOTE,
            tarea(InventarioAlertasLogic.TipoAlerta.VENCIMIENTO_ILEGIBLE)
        )
    }

    @Test
    fun precioAusenteOMargenBajo_pideAjustarPrecio() {
        assertEquals(
            InventarioAlertasLogic.TareaAlerta.AJUSTAR_PRECIO,
            tarea(InventarioAlertasLogic.TipoAlerta.PRESENTACION_SIN_PRECIO)
        )
        assertEquals(
            InventarioAlertasLogic.TareaAlerta.AJUSTAR_PRECIO,
            tarea(InventarioAlertasLogic.TipoAlerta.MARGEN_BAJO)
        )
    }

    @Test
    fun pausadoConStock_pideRevisarLaFicha() {
        assertEquals(
            InventarioAlertasLogic.TareaAlerta.REVISAR_FICHA,
            tarea(InventarioAlertasLogic.TipoAlerta.DESACTIVADO_CON_STOCK)
        )
    }

    @Test
    fun cadaTarea_abreSuPestana() {
        assertEquals(0, InventarioAlertasLogic.TareaAlerta.REGISTRAR_ENTRADA.tabFicha)
        assertEquals(0, InventarioAlertasLogic.TareaAlerta.RETIRAR_LOTE.tabFicha)
        assertEquals(1, InventarioAlertasLogic.TareaAlerta.AJUSTAR_PRECIO.tabFicha)
        assertEquals(4, InventarioAlertasLogic.TareaAlerta.REVISAR_FICHA.tabFicha)
    }

    @Test
    fun cadaTarea_tieneSuBotonEnPalabrasDePersona() {
        assertEquals("Registrar entrada", InventarioAlertasLogic.TareaAlerta.REGISTRAR_ENTRADA.etiqueta)
        assertEquals("Retirar lote", InventarioAlertasLogic.TareaAlerta.RETIRAR_LOTE.etiqueta)
        assertEquals("Ajustar precio", InventarioAlertasLogic.TareaAlerta.AJUSTAR_PRECIO.etiqueta)
    }
}
