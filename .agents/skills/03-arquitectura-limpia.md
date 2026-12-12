---
name: 03-arquitectura-limpia
description: Contrato obligatorio de Clean Architecture (R5 · R5.1) para Kotlin/Compose/Firebase: 3 capas desacopladas por responsabilidad real, validadores puros en JVM, puerta canónica única en datos/, cero sobreingeniería (R6) y eliminación de monolitos o código muerto.
---

# 03 — Responsabilidad y Arquitectura Limpia (R5)

## Regla madre
Cada archivo y capa tiene una sola responsabilidad real. Prohibido mezclar dibujo en pantalla, reglas de negocio y llamadas a Firebase en el mismo archivo; prohibido también inventar capas abstractas o DataSource vacíos solo "por protocolo".

---

## 1. Estímulos y Frenos Automáticos
Si durante tu trabajo detectas cualquiera de estas señales, DETENTE y corrige de inmediato:

| Señal / Estímulo detectado | Acción obligatoria |
| :--- | :--- |
| Un `@Composable` importa `FirebaseFirestore`, `FirebaseAuth` o `FirebaseStorage` | **STOP.** Mueve el acceso a `datos/` y expone únicamente `UiState` inmutable desde el ViewModel. |
| Un archivo UI supera 400–500 líneas o mezcla 2+ secciones visuales (cabecera, formulario, resumen, visor) | **DIVIDE.** Extrae cada sección visual a su propio archivo en `ui/componentes/`. |
| Una función de mutación recibe más de 4 parámetros sueltos | **ENCAPSULA.** Crea un objeto comando inmutable en `modelo/` (ej. `ReportarPagoComando`). |
| Un validador o regla de negocio importa `android.*` o `androidx.compose.*` | **DESACOPLA.** Muévelo a Kotlin/JVM puro en `logica/` para que sea 100 % testeable sin emulador. |
| Estás por escribir una regla, cálculo o mensaje que ya existe en otro archivo | **REUTILIZA (R25).** Haz búsqueda quirúrgica (02) e importa la pieza única; prohibido copiar-pegar. |
| Estás creando un `DataSource`, interfaz o `UseCase` que solo reenvía 1 llamada sin aportar lógica ni aislar SDK | **ELIMINA.** Cero sobreingeniería: usa el Repositorio directo. |
| Reemplazaste una función, estado o repositorio viejo por la puerta canónica | **BORRA EL LEGADO.** Elimina el código muerto en el mismo cambio; nunca dejes caminos paralelos. |

---

## 2. Contrato de las 3 Capas (con Proporcionalidad)

```text
modulo/
 ├── modelo/          # Entidades de dominio y Comandos DTO inmutables
 ├── logica/          # Validadores puros (JVM), ViewModel y UiState (UDF)
 ├── datos/           # Puerta canónica única (R5.1) + DataSources solo si aíslan SDK externo
 └── ui/              # Presentación pura en Compose (dibuja y emite eventos)
      └── componentes/ # Secciones visuales modulares por responsabilidad
```

- **`ui/` (Presentación pura):** Dibuja la pantalla, captura eventos del usuario y refleja `StateFlow<UiState>`. Cero lógica de negocio, cero cálculos financieros, cero acceso a Firebase y cero copias locales paralelas al UiState Padre.
- **`logica/` + `modelo/` (Dominio puro):**
  - **Validadores puros (`Validador...`):** Reglas de aprobación/rechazo en Kotlin/JVM puro, 100 % probables con tests unitarios sin emulador.
  - **Comandos de intención:** Objetos DTO claros (`ReportarPagoComando`) en lugar de listas largas de parámetros propensas a error.
  - **ViewModel y UiState:** Recibe eventos de UI, delega validaciones, despacha comandos a la puerta canónica y expone `StateFlow<UiState>` inmutable.
- **`datos/` (Puerta canónica R5.1):**
  - Toda lectura y escritura oficial pasa por el Repositorio único del módulo.
  - SDKs de infraestructura (ej. Firebase Storage, APIs externas) se aíslan en un DataSource dedicado cuando aportan aislamiento real.
  - Mutaciones multi-documento o concurrentes usan obligatoriamente `runTransaction` o `writeBatch` con `serverTimestamp()`.

---

## 3. Pieza Única Compartida vs. Excepción Honesta (R25 · R6)
- **Detectar y ubicar:** Antes de duplicar una regla, cuenta, validación o formato, buscar quirúrgicamente (02 · R24) si ya existe en el módulo o sus hermanos. La pieza única vive en la capa que le corresponde y todos los usos la importan.
- **Excepción honesta (R6):** Si dos pantallas tienen campos y reglas genuinamente distintos, mantienen dueñas separadas. Forzar una abstracción común artificial crea maraña y acoplamiento falso.

---

## 4. Contraste Directo (Monolito vs. Arquitectura Limpia)
- **Mal:** `DialogoPago.kt` de 680 líneas que valida el monto dentro del `onClick`, arma un `hashMapOf` y llama directo a `FirebaseFirestore.getInstance()`.
- **Bien:** `DialogoPago.kt` (<250 líneas) delega secciones a `ui/componentes/`, dispara `onConfirmar(ReportarPagoComando(...))`, `ValidadorPago` valida en Kotlin/JVM puro y `PagosRepositorio` ejecuta la transacción atómica en `datos/`.

---

## 5. Fronteras entre Skills (Cero Solapamiento)
- Alcance de búsqueda y edición sin escanear el repo ➔ `02-inspeccion-quirurgica` (R24).
- Estilo interno, KDoc, nombres y estado efímero local ➔ `04-codigo-limpio-modular`.
- Escritura multirrama desde Clase Padre de Contratos (`ParametrosPadre ➔ PaqueteContrato`) ➔ `06-ssot-padre-hijos` (R25).
- Estado derivado y flujo unidireccional en pantalla ➔ `07-ssot-derived-state-udf`.

---

## 6. Gate de Auditoría Pre-Entrega
- [ ] **Imports limpios:** 0 imports de Firestore, Auth o Storage dentro de `ui/`.
- [ ] **Modularidad real:** Ningún archivo nuevo o editado quedó como monolito (>500 líneas) ni fragmentado artificialmente.
- [ ] **Pureza y tests JVM:** Validaciones críticas de dinero, estados y permisos viven en Kotlin puro con test unitario en JVM.
- [ ] **Puerta única y limpieza:** Una sola puerta canónica (R5.1), sin lógica copiada (R25) y sin código muerto heredado.
