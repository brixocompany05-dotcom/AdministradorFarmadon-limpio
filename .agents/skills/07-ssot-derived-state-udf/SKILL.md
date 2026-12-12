---
name: 07-ssot-derived-state-udf
description: Contrato técnico obligatorio de Fuente Única de Verdad en estado, derivación pura y flujo unidireccional (UDF) para ViewModel, StateFlow y Jetpack Compose. Elimina estados duplicados, copias locales paralelas y bugs de sincronización manual.
---

# 07 — SSOT, Estado Derivado y UDF (ViewModel · Compose)

## Regla madre
Cada dato de negocio tiene una única fuente autoritativa y fluye en una sola dirección. Todo dato calculable (contadores, totales, listas filtradas/ordenadas, banderas y objetos seleccionados) se deriva; nunca se almacena ni se sincroniza a mano.

```text
DATOS:       Firestore ➔ Repository ➔ StateFlow (ViewModel) ➔ UI Compose
INTENCIONES: UI Compose ➔ Evento ➔ ViewModel ➔ Repository ➔ Firestore
```

---

## 1. Estímulos y Frenos Automáticos
Si al escribir o revisar código detectas cualquiera de estas señales, DETENTE y corrige de raíz:

| Señal / Estímulo detectado | Acción obligatoria |
| :--- | :--- |
| Un `data class UiState` tiene en su constructor `totalX`, `countX`, `hasX`, `isEmpty`, `filteredX` o `sortedX` junto a la colección fuente | **ELIMINA EL CAMPO.** Conviértelo en propiedad calculada (`val totalX get() = ...`) o derívalo en un `combine(...)` del ViewModel. |
| Guardas un objeto completo seleccionado (`selectedProduct: Producto?`) junto a `products: List<Producto>` | **GUARDA SOLO EL ID.** Almacena `selectedProductId: String?` y resuelve el objeto con `products.firstOrNull { it.id == selectedProductId }`. |
| Un `@Composable` usa `remember { mutableStateOf(...) }` para guardar datos de negocio o copiar campos del `UiState` | **BORRA LA COPIA.** La UI lee directo del `StateFlow` con `collectAsStateWithLifecycle()` y emite eventos hacia arriba. |
| Usas `collectAsState()` en lugar de `collectAsStateWithLifecycle()` | **CAMBIA.** Usa siempre `collectAsStateWithLifecycle()` para no mantener colectores activos en segundo plano. |
| Un `LaunchedEffect` copia cambios de estado de la UI de vuelta al ViewModel o dispara sincronización circular | **ROMPE EL CICLO.** La UI solo dispara eventos explícitos de interacción; nunca sincroniza estado hacia atrás. |
| Existe `contador++` / `contador--` o actualización manual de 2+ campos al agregar/quitar un elemento de una lista | **EXTIRPA.** Si modificar un dato obliga a actualizar N estados relacionados, hay duplicación de verdad. |
| El `UiState` expone `MutableList` o `MutableMap` | **INMUTABILIZA.** Usa exclusivamente colecciones inmutables (`List`, `Map`, `Set`) y actualiza con `.update { it.copy(...) }`. |

---

## 2. Clasificación Estricta de Estado (Verdad vs. Consecuencia)
Antes de declarar cualquier variable de estado, clasifícala aquí:

| Tipo | Qué es | Ejemplos | Dónde vive |
| :--- | :--- | :--- | :--- |
| 1. Verdad de negocio | Dato con existencia propia proveniente del backend o entrada activa | `productos`, `searchQuery`, `selectedId`, `isLoading`, `error` | ViewModel (StateFlow) |
| 2. Estado derivado | Consecuencia calculable de una o más verdades | `totalProductos`, `productosFiltrados`, `hayResultados`, `productoSeleccionado`, `montoTotal` | Nunca se almacena: getter `get()` en `UiState` o `combine(...)` |
| 3. UI efímero | Interacción puramente visual sin impacto en negocio | `menuExpandido`, `mostrarSheetFiltros`, estado de scroll | `remember` dentro del `@Composable` dueño |
| 4. Borrador temporal (Draft) | Copia en edición de un formulario o pedido antes de confirmar | `borradorPedido`, texto en edición de un campo | ViewModel / borrador local (R33). Nunca es verdad confirmada hasta respuesta del servidor |

**Regla anti-absurdo:** `productos`, `searchQuery` e `isLoading` son verdades distintas e independientes; coexisten sin violar SSOT. SSOT significa una sola verdad por concepto, no una sola variable global.

---

## 3. Reglas Técnicas Obligatorias (Kotlin · Coroutines · Compose)
- **Derivaciones baratas → propiedad calculada (`get()`):** Contadores, banderas y búsquedas por ID en listas pequeñas viven como `val` con `get()` fuera del constructor del `data class`. Así `equals`/`copy` no los duplican y jamás se desincronizan.
- **Filtros, ordenamientos y cruces pesados → `combine` + `stateIn`:** Combinar el flujo del repositorio con `searchQuery` y filtros en el ViewModel usando `combine(...)` y exponer un único `StateFlow<UiState>` con `SharingStarted.WhileSubscribed(5_000)`.
- **Derivaciones de alta frecuencia en Compose → `derivedStateOf`:** Para cálculos ligados a eventos rápidos de UI (ej. `listState.firstVisibleItemIndex > 0` para mostrar un botón flotante), usar `remember { derivedStateOf { ... } }` y evitar recomposiciones innecesarias.
- **Cachés y paginación justificados:** Solo se permite almacenar un resultado derivado o paginado si existe una política de invalidación determinística atada a la fuente de verdad. Sin política de invalidación, es un bug latente.
- **Borradores (Drafts) vs. Verdad del servidor (alineado con R33):** Al editar un formulario o pedido, el borrador local evita perder trabajo, pero jamás sustituye la verificación del servidor antes de asentar dinero o stock.

---

## 4. Molde Canónico (Referencia Directa)

```kotlin
// 1. UiState: SOLO verdades en el constructor. Todo lo calculable usa get().
data class InventarioUiState(
    val productos: List<Producto> = emptyList(),
    val busqueda: String = "",
    val productoSeleccionadoId: String? = null,
    val cargando: Boolean = false,
    val error: String? = null
) {
    // Derivaciones puras: imposibles de desincronizar
    val totalProductos: Int get() = productos.size
    val hayProductos: Boolean get() = productos.isNotEmpty()
    val productoSeleccionado: Producto?
        get() = productos.firstOrNull { it.id == productoSeleccionadoId }
}

// 2. ViewModel: combina fuentes en un único StateFlow inmutable (UDF)
class InventarioViewModel(
    repositorio: InventarioRepositorio
) : ViewModel() {

    private val busqueda = MutableStateFlow("")
    private val seleccionadoId = MutableStateFlow<String?>(null)

    val uiState: StateFlow<InventarioUiState> = combine(
        repositorio.observarProductos(),
        busqueda,
        seleccionadoId
    ) { productos, query, idSeleccionado ->
        val visibles = if (query.isBlank()) {
            productos
        } else {
            productos.filter { it.nombre.contains(query, ignoreCase = true) }
        }
        InventarioUiState(
            productos = visibles,
            busqueda = query,
            productoSeleccionadoId = idSeleccionado
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = InventarioUiState(cargando = true)
    )

    fun onCambiarBusqueda(texto: String) {
        busqueda.value = texto
    }

    fun onSeleccionarProducto(id: String?) {
        seleccionadoId.value = id
    }
}

// 3. UI Compose: función pura del estado, cero copias locales de negocio
@Composable
fun PantallaInventario(viewModel: InventarioViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Solo lee uiState y dispara viewModel::onCambiarBusqueda / onSeleccionarProducto
}
```

---

## 5. Procedimiento al Modificar Código Existente
1. **Identifica la verdad:** Localiza dónde nace el dato autoritativo (repositorio/flujo).
2. **Caza duplicados:** Busca campos con nombres sospechosos (`totalX`, `countX`, `hasX`, `filteredX`, `sortedX`, `selectedX`) y copias en `remember`.
3. **Reemplaza por derivación:** Mueve los cálculos a `get()` o `combine(...)` y elimina los campos redundantes y sus actualizaciones manuales.
4. **Verifica la dirección única:** Confirma que no existen caminos laterales ni `LaunchedEffect` escribiendo estado derivado de vuelta al ViewModel.

---

## 6. Fronteras entre Skills (Cero Solapamiento)
- Escrituras multirrama atómicas en Firestore (`ParametrosPadre ➔ PaqueteContrato`) ➔ `06-ssot-padre-hijos` (R25).
- Concurrencia, bloqueos, reintentos y protección de mutaciones ➔ `09-blindaje-concurrencia`.
- Separación de carpetas y capas (`ui/`, `logica/`, `datos/`) ➔ `03-arquitectura-limpia` (R5).
- Precarga de historial confirmado y borradores locales sin fricción ➔ `14-ahorro-trabajo-usuario` (R33).

---

## 7. Gate de Auditoría Pre-Entrega (Usado también por 16-auditoria-verdad)
Antes de entregar, verificar en el código real:

- [ ] **Cero campos derivados almacenados:** El constructor del `UiState` no contiene `totalX`, `countX`, `hasX`, `filteredX` ni `sortedX`.
- [ ] **Selección por referencia:** Se guarda solo el id seleccionado, nunca una copia paralela del objeto completo.
- [ ] **UI sin copias de negocio:** Ningún `@Composable` duplica datos del `UiState` en `remember { mutableStateOf(...) }` y toda observación usa `collectAsStateWithLifecycle()`.
- [ ] **Flujo estrictamente unidireccional:** Agregar o modificar un elemento en la colección fuente actualiza contadores, filtros y selección automáticamente sin tocar código adicional.
- [ ] **Borradores aislados:** Cualquier estado de edición temporal (Draft) está claramente separado de la verdad confirmada por el servidor.
