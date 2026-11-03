package com.app.administradorfarmadon.sesion.modelo

/**
 * Aviso de cambio de sede que espera a la persona (R18, R22).
 *
 * Cuando a alguien le cambia la sucursal —la reubican en vivo, su sede cae y
 * el sistema la mueve sola, o entra después de que la movieron— se le muestra
 * un diálogo con botón "Entendido" que NO se esconde solo por tiempo: la
 * persona confirma con un toque cuando termina de leer.
 *
 * Los textos nacen acá (F1): la sesión en vivo y el aviso al entrar usan estas
 * mismas fábricas, sin copiar mensajes en dos lugares.
 *
 * @param titulo encabezado corto del diálogo.
 * @param mensaje explicación Origen → Destino en lenguaje de persona.
 * @param textoBoton texto del único botón ("Entendido, operar en ...").
 */
data class AvisoCambioSede(
    val titulo: String,
    val mensaje: String,
    val textoBoton: String
) {
    companion object {
        /**
         * La administración cambió la sede fija de la persona mientras operaba.
         * Si tenía una venta en curso, el POS ya la guardó en el borrador local
         * (cada cambio del carrito se persiste solo), así que se le dice con
         * honestidad dónde quedó.
         */
        fun porReubicacion(origenNombre: String, destinoNombre: String): AvisoCambioSede {
            val origen = origenNombre.ifBlank { "tu sede anterior" }
            val destino = destinoNombre.ifBlank { "tu nueva sede" }
            return AvisoCambioSede(
                titulo = "Fuiste asignado a otra sede",
                mensaje = "La administración cambió tu sede de trabajo de $origen a $destino. " +
                    "A partir de este momento, el mostrador, la caja y el inventario que ves " +
                    "pertenecen a $destino. Si tenías una venta en curso, quedó guardada en el borrador.",
                textoBoton = "Entendido, operar en $destino"
            )
        }

        /**
         * La sede donde estaba parada la persona cayó (mantenimiento o cierre)
         * y el sistema ya la movió a otra sede para que siga trabajando.
         *
         * @param origenEnMantenimiento true si la sede de origen existe pero
         * está en pausa (tono tranquilo); false si fue cerrada.
         */
        fun porSedeCaida(
            origenNombre: String,
            destinoNombre: String,
            origenEnMantenimiento: Boolean
        ): AvisoCambioSede {
            val origen = origenNombre.ifBlank { "Tu sede" }
            val destino = destinoNombre.ifBlank { "tu nueva sede" }
            val causa = if (origenEnMantenimiento) {
                "$origen entró en mantenimiento temporal."
            } else {
                "$origen fue cerrada."
            }
            return AvisoCambioSede(
                titulo = "Tu sede dejó de estar disponible",
                mensaje = "$causa Para que puedas seguir trabajando, ahora estás operando " +
                    "en $destino. Si tenías una venta en curso, quedó guardada en el borrador.",
                textoBoton = "Entendido, operar en $destino"
            )
        }

        /**
         * La persona entra a la app y su sede cambió mientras estaba
         * desconectada. El texto ya trae el Origen → Destino armado por la
         * regla única de sede; acá solo se le da el marco del diálogo.
         */
        fun alEntrar(mensaje: String): AvisoCambioSede = AvisoCambioSede(
            titulo = "Cambio de sede",
            mensaje = mensaje,
            textoBoton = "Entendido"
        )
    }
}
