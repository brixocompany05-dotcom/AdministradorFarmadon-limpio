package com.app.administradorfarmadon.autenticacion.registro.contenedor.datos

/**
 * Estados con solicitud VIVA en cola: un reenvío los pisaría. Única fuente:
 * la lee el filtro previo al envío y la exige la transacción de escritura.
 */
internal val ESTADOS_SOLICITUD_ACTIVA = setOf("pendiente", "en_revision", "observada")
