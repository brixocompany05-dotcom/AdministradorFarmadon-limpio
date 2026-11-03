package com.app.administradorfarmadon.inventario.ajustesinventario.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos

/**
 * Estado inmutable de la operación de Ajuste de Inventario (Entrada/Salida no comercial).
 * Sigue la regla R6: estado separado de la lógica del ViewModel.
 *
 * @property mensajeError Causa real y visible del último fallo de guardado.
 * @property reintentoDisponible Verdadero solo cuando reintentar con la misma
 *   identidad es seguro (red caída o respuesta sin confirmar). Un rechazo
 *   definitivo lo deja en falso para no repetir el mismo rechazo.
 * @property errorRequiereReabrir Verdadero cuando el fallo se resuelve cerrando
 *   el registro y volviendo a empezar (choque con un intento ya guardado o
 *   producto no identificable).
 * @property mensajeAviso Aviso no bloqueante y honesto para la persona
 *   ("espera al guardado", "el lote cambió"). Vive aquí para sobrevivir al
 *   giro y para que el botón atrás y la barra visible compartan mensaje.
 */
data class AjusteInventarioUiState(
    val producto: MoldeProductos? = null,
    val mostrandoDialogo: Boolean = false,
    val procesando: Boolean = false,
    val mensajeError: String? = null,
    val exito: Boolean = false,
    val reintentoDisponible: Boolean = false,
    val errorRequiereReabrir: Boolean = false,
    val mensajeAviso: String? = null
)
