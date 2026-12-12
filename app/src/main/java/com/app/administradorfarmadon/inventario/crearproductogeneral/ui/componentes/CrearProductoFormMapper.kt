package com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes

import com.app.administradorfarmadon.inventario.compartido.logica.CondicionVenta
import com.app.administradorfarmadon.inventario.compartido.ui.producto.modelo.AyudaIaUi
import com.app.administradorfarmadon.inventario.compartido.ui.producto.modelo.FarmacologicoProductoUi
import com.app.administradorfarmadon.inventario.compartido.ui.producto.modelo.IdentificacionProductoUi
import com.app.administradorfarmadon.inventario.compartido.ui.producto.modelo.PresentacionProductoUi
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.CrearProductoUiState
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.ReglaAplicacionIa

/**
 * Adapta el estado de Crear Producto al contrato visual compartido.
 *
 * Son funciones puras: no tocan Firebase ni Compose. La sección compartida solo
 * ve los modelos; la ayuda inteligente se enciende aquí porque es una capacidad
 * exclusiva de Crear.
 */

/**
 * @return Datos de la sección 01 listos para dibujar.
 */
fun CrearProductoUiState.toIdentificacionProductoUi(): IdentificacionProductoUi =
    IdentificacionProductoUi(
        nombre = nombre,
        categoriaNombre = categoriaNombre,
        categoriasDisponibles = categoriasParaResolver.map { it.nombre },
        esMedicamento = esMedicamento,
        errorNombre = errores["nombre"],
        errorCategoria = errores["categoria"],
        ayudaIa = AyudaIaUi(
            clasificando = clasificandoIa,
            puedeEjecutar = nombre.trim().length >= 2
        ),
        mensajeErrorAyudaIa = mensajeErrorIa
    )

/**
 * @return Datos de la presentación física listos para dibujar.
 */
fun CrearProductoUiState.toPresentacionProductoUi(): PresentacionProductoUi =
    PresentacionProductoUi(
        empaque = empaque,
        cantidadContenido = cantidadContenido,
        unidadMedida = unidadMedida,
        empaquesDisponibles = empaquesCompatiblesFicha,
        unidadesDisponibles = unidadesContenidoCompatiblesFicha,
        codigoBarras = codigoBarras,
        permiteFraccionar = permiteFraccionar,
        puedeFraccionar = puedeFraccionarPresentacion,
        errorPresentacion = errores["empaque"]
            ?: errores["cantidadContenido"]
            ?: errores["unidadMedida"],
        errorCodigoBarras = errores["codigoBarras"],
        mensajeErrorOtraSede = mensajeErrorOtraSede
    )

/**
 * @return Datos de la ficha clínica y farmacológica listos para dibujar.
 */
fun CrearProductoUiState.toFarmacologicoProductoUi(): FarmacologicoProductoUi =
    FarmacologicoProductoUi(
        principioActivo = principioActivo,
        principiosAdicionales = principiosActivosAdicionales,
        concentracionFarmaceutica = concentracionFarmaceutica,
        unidadesConcentracionDisponibles = unidadesConcentracionDisponibles,
        estadoPrincipiosActivosGlobales = estadoPrincipiosActivosGlobales,
        creandoPrincipioActivoGlobal = creandoPrincipioActivoGlobal,
        errorPrincipioActivoGlobal = errorPrincipioActivoGlobal,
        errorPrincipioActivo = errores["principioActivo"],
        errorConcentracion = errores["concentracionFarmaceutica"],
        errorPrincipiosAdicionales = errores["principiosAdicionales"],
        formaFarmaceutica = formaFarmaceutica,
        formasDisponibles = formasFarmaceuticasDisponibles,
        errorFormaFarmaceutica = errores["formaFarmaceutica"],
        laboratorio = laboratorio,
        laboratoriosDisponibles = estadoLaboratoriosEnTexto.valoresConfirmados(),
        errorLaboratorio = errores["laboratorio"],
        registroSanitario = registroSanitario,
        errorRegistroSanitario = errores["registroSanitario"],
        registroRequerido = true,
        condicionVenta = CondicionVenta.desdeClave(clasificacionControl),
        resaltadoCondicionVenta = camposRellenadosIa.contains(ReglaAplicacionIa.CAMPO_CLASIFICACION),
        errorCondicionVenta = errores["condicionVenta"],
        condicionComercial = condicionComercial,
        errorCondicionComercial = errores["condicionComercial"],
        esRefrigerado = esRefrigerado
    )
