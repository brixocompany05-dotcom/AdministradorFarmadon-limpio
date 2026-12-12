---
name: 06-ssot-padre-hijos
description: Contrato obligatorio de Fuente Única de Verdad (SSOT) y escritura multirrama atómica en Firestore (R25): modelo ParametrosPadre ➔ PaqueteContrato inmutable, determinismo testeable en JVM, cero huérfanos, idempotencia y reglas duras de runTransaction/writeBatch.
---

# 06 — SSOT Padre-Hijos y Cero Huérfanos (R25)

## Regla madre
Toda operación que escriba en dos o más colecciones o ramas de Firestore (ej. venta + stock + kardex + caja) nace de un único modelo Padre inmutable que proyecta determinísticamente todos sus hijos y se persiste en una sola transacción atómica. Prohibido armar mapas sueltos a mano por colección o dejar ramas con datos contradictorios.

---

## 1. Estímulos y Frenos Automáticos
Si durante el diseño o la codificación detectas cualquiera de estas señales, DETENTE y corrige de inmediato:

| Señal / Estímulo detectado | Acción obligatoria |
| :--- | :--- |
| Estás armando `mapOf(...)` o `hashMapOf(...)` separados a mano en el Repositorio para cada colección | **STOP.** Centraliza la proyección en un `ContratoPadre` puro que reciba `ParametrosPadre` y devuelva un `PaqueteContrato`. |
| Usas `writeBatch` para descontar stock, modificar caja o validar un estado previo en BD | **CAMBIA A `runTransaction`.** `writeBatch` no lee estado actual y permite sobrescribir concurrencia. |
| Dentro de `runTransaction` hay un `transaction.get(...)` después de un `transaction.set/update(...)` | **REORDENA.** En Firestore, el 100% de las lecturas van estrictamente antes que cualquier escritura. |
| Una escritura multirrama supera 500 operaciones o mezcla Firestore con Storage/API externa | **APLICA PROTOCOLO NO-ATÓMICO.** Nunca dejes escrituras sueltas sin recuperación; usa estado intermedio + `operationId` o consulta al dueño. |
| Dos ramas calculan el mismo total, fecha o moneda por separado (ej. `System.currentTimeMillis()` en dos sitios) | **CONGELA EN EL PADRE.** Calcula una sola vez en `ParametrosPadre` y usa `FieldValue.serverTimestamp()` compartido en todas las ramas. |
| Existe un segundo repositorio o método viejo que también escribe en las mismas colecciones | **ELIMINA EL LEGADO.** Una sola puerta canónica (R5.1); migra consumidores (R24) y borra el camino viejo. |

---

## 2. Arquitectura Canónica: ParametrosPadre ➔ PaqueteContrato
Toda escritura multirrama sigue un flujo unidireccional de 4 pasos que separa proyección pura de infraestructura Firebase:

- **ParametrosPadre (Inmutable y Congelado):** `data class` que concentra la verdad única de la operación: `operationId` (clave de idempotencia), `negocioId`, `sedeId`, `usuarioId`, `moneda`, totales ya validados e ítems.
- **FabricaContrato (Kotlin/JVM puro):** Función pura y determinística que transforma `ParametrosPadre` en un `PaqueteContrato`. No depende de Android ni de Firestore, por lo que sus invariantes se prueban al 100% con tests unitarios en JVM.
- **PaqueteContrato (Hijos coherentes):** Contenedor inmutable con las representaciones exactas de cada rama hija, garantizando por construcción que IDs, moneda, sede, fechas y totales sean idénticos entre hermanos.
- **PuertaCanonica (Capa datos/ · R5.1):** Recibe el `PaqueteContrato` y lo persiste de forma atómica en Firestore.

---

## 3. Reglas Duras de Atomicidad en Firestore (Cero Huérfanos)

### A. Elección obligatoria del mecanismo
- **runTransaction (Obligatorio cuando hay lectura previa):** Descuento de stock, movimientos de caja, saldos, numeración secuencial o cualquier validación contra el estado actual del servidor.
- **Regla estricta:** Primero todas las lecturas (`get`), luego las validaciones en memoria, al final todas las escrituras (`set/update`).
- **Idempotencia:** Verificar o registrar `operationId` para que un reintento automático de Firestore nunca duplique movimientos de dinero o stock.
- **writeBatch (Solo escrituras puras sin lectura previa):** Cuando los datos ya están validados y no dependen del estado concurrente en BD. Límite duro: máximo 500 operaciones por batch.

### B. Protocolo cuando la atomicidad nativa NO es posible
(Ej. subir comprobante a Firebase Storage + registrar pago en Firestore, o lotes >500 documentos).

No improvisar escrituras ciegas.

- Si existe patrón aprobado en el módulo: escribir primero el documento padre en estado explícito `PENDIENTE` con `operationId` único, ejecutar la acción externa idempotente y cerrar el estado a `CONFIRMADO` (con limpieza o reintento verificable si falla).
- Si involucra dinero, inventario o fiscalidad y no existe patrón aprobado, detenerse y consultar al dueño (R16).

---

## 4. Molde Canónico en Kotlin (Referencia de Implementación)

```kotlin
// 1. PADRE CONGELADO: una sola fuente de verdad para todas las ramas
data class ParametrosVentaPadre(
    val operationId: String,
    val negocioId: String,
    val sedeId: String,
    val cajeroId: String,
    val moneda: String,
    val total: BigDecimal,
    val items: List<ItemVenta>
)

// 2. PAQUETE DE CONTRATOS: todos los hijos ya coherentes y tipados
data class PaqueteContratoVenta(
    val ventaDocId: String,
    val payloadVenta: Map<String, Any>,
    val payloadMovimientoCaja: Map<String, Any>,
    val payloadsKardex: List<Pair<String, Map<String, Any>>>
)

// 3. FÁBRICA PURA (100% testeable en JVM sin emulador ni Firebase)
object ContratoVentaPadre {

    fun construir(
        padre: ParametrosVentaPadre,
        marcaTiempo: Any // En producción: FieldValue.serverTimestamp(); en test: constante fija
    ): PaqueteContratoVenta {
        val totalTexto = padre.total.toPlainString()
        val cabeceraComun = mapOf(
            "operationId" to padre.operationId,
            "negocioId" to padre.negocioId,
            "sedeId" to padre.sedeId,
            "usuarioId" to padre.cajeroId,
            "moneda" to padre.moneda,
            "creadoEn" to marcaTiempo
        )

        val payloadVenta = cabeceraComun + mapOf(
            "total" to totalTexto,
            "cantidadItems" to padre.items.size
        )

        val payloadCaja = cabeceraComun + mapOf(
            "ventaId" to padre.operationId,
            "tipo" to "INGRESO_VENTA",
            "monto" to totalTexto
        )

        val payloadsKardex = padre.items.mapIndexed { indice, item ->
            val kardexId = "${padre.operationId}_$indice"
            kardexId to (cabeceraComun + mapOf(
                "ventaId" to padre.operationId,
                "productoId" to item.productoId,
                "deltaStock" to -item.cantidad
            ))
        }

        return PaqueteContratoVenta(
            ventaDocId = padre.operationId,
            payloadVenta = payloadVenta,
            payloadMovimientoCaja = payloadCaja,
            payloadsKardex = payloadsKardex
        )
    }
}
```

En la Puerta Canónica (`datos/`): Se ejecuta `firestore.runTransaction { tx -> ... }` leyendo primero el stock real de cada producto, validando suficiencia, construyendo el `PaqueteContratoVenta` y escribiendo venta, caja, stock y kardex juntos dentro de la misma transacción.

---

## 5. Propagación y Delegación Estricta
- **Propagación completa:** Al modificar un campo compartido en el Padre, buscar todos los consumidores mediante búsqueda dirigida por símbolo (`02-inspeccion-quirurgica` · R24), actualizarlos y eliminar implementaciones obsoletas.
- **Sin duplicar otras skills:**
  - Separación de capas y límites de archivos ➔ `03-arquitectura-limpia` (R5).
  - Estado derivado y UDF en pantalla (contadores, filtros, proyecciones UI) ➔ `07-ssot-derived-state-udf`.
  - Concurrencia, bloqueos y reintentos avanzados ➔ `09-blindaje-concurrencia`.

---

## 6. Freno de Auditoría Pre-Entrega (Verificable)
Antes de dar por cerrada cualquier escritura multirrama, comprobar con evidencia real:

- [ ] **Origen único:** Una sola clase Padre construye el `PaqueteContrato` de todas las ramas.
- [ ] **Coherencia garantizada:** Moneda, sede, negocio, usuario, `operationId`, totales y `serverTimestamp()` salen de las mismas variables congeladas del Padre.
- [ ] **Atomicidad real:** Todas las ramas se persisten juntas en un solo `runTransaction` (lecturas antes que escrituras) o `writeBatch` (≤ 500 ops).
- [ ] **Test unitario en JVM:** Existe al menos una prueba unitaria sobre la fábrica del contrato verificando que los campos compartidos de todas las ramas hijas coinciden al 100% con el Padre.
- [ ] **Cero huérfanos y cero legados:** Ninguna rama puede quedar escrita sola ante un fallo ni existe un método paralelo antiguo escribiendo en las mismas colecciones.
