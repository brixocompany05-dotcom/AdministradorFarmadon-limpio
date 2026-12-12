---
name: 04-codigo-limpio-modular
description: Estándar obligatorio de código limpio en Kotlin/Compose: modularidad con sentido, estado efímero encapsulado, KDoc solo donde aporta valor real, nombres de dominio y estado inicial honesto alineado con R33.
---

# 04 — Código Limpio, Ordenado y Modular

## Regla madre
Todo código creado o modificado en Farmadon debe ser legible a primera vista, modular por responsabilidad real y libre de ruido: sin comentarios obvios, sin nombres crípticos, sin microfunciones artificiales y sin estados iniciales falsos.

---

## 1. Estímulos y Frenos Automáticos
Si detectas cualquiera de estas señales al escribir o revisar código, corrige de inmediato:

| Señal / Estímulo detectado | Acción obligatoria |
| :--- | :--- |
| Un KDoc repite el nombre del parámetro (`@param banco El banco`) o documenta una `private fun` obvia | **BORRA.** Mejora el nombre de la función/parámetro y deja KDoc solo en contratos públicos o reglas no obvias. |
| Estado puramente visual (expandido, hover, mostrarTooltip) vive en el `UiState` del ViewModel | **ENCAPSULA.** Muévelo a `remember { mutableStateOf(...) }` dentro del componente dueño. |
| Estás troceando un archivo solo por bajar líneas, creando funciones de 5 líneas que obligan a saltar entre archivos | **FRENA.** Separa solo por responsabilidad distinta, reutilización real o dificultad para probar. |
| Aparece una abreviatura críptica (`sb`, `btn1`, `tmp`, `dataX`) o un número mágico (`0.18`, `90`) | **RENOMBRA.** Usa lenguaje de negocio (Farmadon/BRIXO) y constantes nombradas (`IGV_PERU`, `DIAS_VIGENCIA_COSTO`). |
| Un selector arranca pre-seleccionado en azul sin historial confirmado del usuario | **LIMPIA (R33).** Déjalo en blanco con guía clara; solo precarga si existe dato real confirmado. |
| Quedan advertencias del compilador, imports sin uso o variables muertas | **DEPURA.** El código debe compilar limpio, sin warnings propios del cambio. |

---

## 2. Reglas de Diseño de Código

### A. Modularidad con sentido
- **El tamaño es una señal, no una cuota:** La cantidad de líneas por sí sola no define si un archivo está bien o mal diseñado. Extrae una función o componente cuando exista una responsabilidad propia, lógica difícil de probar, dependencias excesivas o estado local independiente; nunca para fragmentar artificialmente.
- **Estado efímero local:** El estado de interacción interna (menú desplegado, foco local, confirmación visual breve) vive dentro del componente correspondiente y no contamina el `UiState` principal del formulario o pantalla.

### B. KDoc con valor real (sin ruido)
- **Obligatorio en:** Contratos públicos, interfaces, métodos de repositorios/servicios, validadores de negocio, fórmulas financieras, invariantes y decisiones técnicas no obvias.
- **Prohibido en:** Funciones `private` sencillas o getters autoexplicativos donde el nombre ya comunica todo. Documentar el **por qué** y las restricciones, nunca parafrasear el qué.

Plantilla cuando aporta valor:

```kotlin
/**
 * [Propósito del contrato o regla de negocio].
 *
 * [Explicación de la invariante, restricción o decisión no obvia].
 *
 * @param [parametro] Solo cuando su rol no sea autoevidente por nombre o tipo.
 * @return [Significado del resultado o estado devuelto].
 */
```

### C. Nombres en lenguaje de negocio
- Usar vocabulario exacto del dominio de la farmacia y BRIXO (ej. `CampoSelectorBanco`, `ValidadorReportePago`, `BrixoCanalesPagoCard`).
- Prohibidas las abreviaturas crípticas (`sb`, `btn1`, `dataX`), nombres genéricos (`Helper`, `Manager`, `Util` sin contexto) y números mágicos sin constante explicativa.

### D. Estado inicial honesto (alineado con R33)
- **Sin historial confirmado:** Los campos de selección (dropdowns, listas) inician en blanco con texto guía claro (ej. "Selecciona el banco o canal...") para obligar a una elección consciente y activa. Nunca marcar en azul una opción arbitraria por defecto.
- **Con historial confirmado:** Si la regla `14-ahorro-trabajo-usuario` (R33) aplica y existe un valor real previo confirmado por la persona, se precarga mostrando su origen; nunca se confunde con una pre-selección inventada.

### E. Delegación estricta (sin duplicar reglas)
- Capas, separación `ui/logica/datos` y límites de monolitos ➔ `03-arquitectura-limpia` (R5).
- Precarga de datos confirmados y mínima fricción ➔ `14-ahorro-trabajo-usuario` (R33).
- Espacio de respeto visual en UI (títulos/datos con su fila limpia y acciones en barra dedicada) ➔ `diseno-apple-m3e-tablet`.

---

## 3. Contraste y Ejemplo Canónico

```kotlin
/**
 * Valida si un reporte de pago puede asentarse en caja.
 *
 * Invariante de negocio: el canal debe provenir de una elección consciente o de un
 * dato confirmado vigente (R33); un canal vacío siempre bloquea el envío.
 */
fun validarReportePago(
    monto: BigDecimal,
    canalSeleccionado: String?
): ResultadoValidacion {
    if (monto <= BigDecimal.ZERO) {
        return ResultadoValidacion.Error("El monto debe ser mayor a cero")
    }
    if (canalSeleccionado.isNullOrBlank()) {
        return ResultadoValidacion.Error("Selecciona un canal de pago")
    }
    return ResultadoValidacion.Valido
}

// 1. Contenedor principal: solo orquesta el flujo sin cargar estado efímero
@Composable
fun FormularioReportePago(
    uiState: ReportePagoUiState,
    onCanalSeleccionado: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (uiState.canalesDisponibles.isNotEmpty()) {
            CampoSelectorCanalPago(
                canalSeleccionado = uiState.canalSeleccionado,
                canalesDisponibles = uiState.canalesDisponibles,
                onCanalSeleccionado = onCanalSeleccionado
            )
        }
    }
}

// 2. Función privada autoexplicativa: sin KDoc redundante y con estado efímero encapsulado
@Composable
private fun CampoSelectorCanalPago(
    canalSeleccionado: String?,
    canalesDisponibles: List<String>,
    onCanalSeleccionado: (String) -> Unit
) {
    var menuExpandido by remember { mutableStateOf(false) }

    // Si canalSeleccionado es null, muestra "Selecciona el banco o canal..."
    // sin pre-seleccionar ninguna opción en azul.
}
```

---

## 4. Freno de Auditoría Pre-Entrega
Antes de dar por terminado cualquier cambio de código, verificar:

- [ ] **Modularidad real:** Sin monolitos ni microfunciones innecesarias; estado efímero encapsulado dentro de su componente.
- [ ] **KDoc útil:** Solo en contratos públicos y reglas no obvias; cero comentarios repetitivos en funciones privadas.
- [ ] **Nombres y constantes:** Lenguaje de dominio claro; cero abreviaturas crípticas ni números mágicos.
- [ ] **Estado honesto:** Ningún selector arranca pre-marcado sin historial confirmado (R33).
- [ ] **Espacio de respeto visual:** Verificado contra `diseno-apple-m3e-tablet`.
- [ ] **Compilación limpia:** Cero imports sin uso, variables muertas o warnings nuevos.
