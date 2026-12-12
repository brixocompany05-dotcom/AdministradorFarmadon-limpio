package com.app.administradorfarmadon.inventario.compartido.ui.producto.modelo

import com.app.administradorfarmadon.inventario.compartido.logica.CondicionVenta
import com.app.administradorfarmadon.inventario.compartido.modelo.EstadoCatalogo
import com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoGlobal
import com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoProducto

/**
 * Datos de la ficha clínica y farmacológica en el lenguaje visual compartido.
 *
 * Crear Producto y Editar Producto dibujan la misma sección. Las diferencias de
 * cada pantalla llegan como datos: errores, catálogos disponibles, resaltado de
 * la ayuda y si el registro sanitario es obligatorio. El layout es uno solo.
 *
 * @property principioActivo Principio activo principal.
 * @property principiosAdicionales Principios extra con su concentración.
 * @property concentracionFarmaceutica Dosis del principio principal.
 * @property unidadesConcentracionDisponibles Unidades válidas para esa forma.
 * @property estadoPrincipiosActivosGlobales Catálogo real de principios.
 * @property creandoPrincipioActivoGlobal true mientras se crea uno nuevo.
 * @property errorPrincipioActivoGlobal Causa honesta si la creación falló.
 * @property errorPrincipioActivo Error visible del principio principal.
 * @property errorConcentracion Error visible de la dosis.
 * @property errorPrincipiosAdicionales Error visible de los principios extra.
 * @property formaFarmaceutica Forma elegida.
 * @property formasDisponibles Formas que el selector puede ofrecer.
 * @property errorFormaFarmaceutica Error visible de la forma.
 * @property laboratorio Fabricante elegido.
 * @property laboratoriosDisponibles Nombres del catálogo de laboratorios.
 * @property errorLaboratorio Error visible del laboratorio.
 * @property registroSanitario Registro escrito.
 * @property errorRegistroSanitario Error visible del registro.
 * @property registroRequerido true si la ficha exige el registro.
 * @property condicionVenta Condición de dispensación elegida.
 * @property resaltadoCondicionVenta true si la ayuda IA propuso la condición.
 * @property errorCondicionVenta Error visible de la condición.
 * @property condicionComercial Régimen comercial elegido.
 * @property errorCondicionComercial Error visible del régimen.
 * @property esRefrigerado true si exige cadena de frío.
 */
data class FarmacologicoProductoUi(
    val principioActivo: String,
    val principiosAdicionales: List<PrincipioActivoProducto>,
    val concentracionFarmaceutica: String,
    val unidadesConcentracionDisponibles: List<String>,
    val estadoPrincipiosActivosGlobales: EstadoCatalogo<PrincipioActivoGlobal>,
    val creandoPrincipioActivoGlobal: Boolean,
    val errorPrincipioActivoGlobal: String?,
    val errorPrincipioActivo: String?,
    val errorConcentracion: String?,
    val errorPrincipiosAdicionales: String?,
    val formaFarmaceutica: String,
    val formasDisponibles: List<String>,
    val errorFormaFarmaceutica: String?,
    val laboratorio: String,
    val laboratoriosDisponibles: List<String>,
    val errorLaboratorio: String?,
    val registroSanitario: String,
    val errorRegistroSanitario: String?,
    val registroRequerido: Boolean,
    val condicionVenta: CondicionVenta?,
    val resaltadoCondicionVenta: Boolean,
    val errorCondicionVenta: String?,
    val condicionComercial: String,
    val errorCondicionComercial: String?,
    val esRefrigerado: Boolean
)
