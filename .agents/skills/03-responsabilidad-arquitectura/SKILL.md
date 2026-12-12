---
name: 03-responsabilidad-arquitectura
description: Mantiene responsabilidades claras entre interfaz, estado, lógica y datos, bajo el estándar obligatorio de Clean Architecture modular. Úsala en cualquier creación o cambio de código.
---

# 03 — Responsabilidad y Arquitectura Limpia (Clean Architecture)

## Objetivo

Garantizar que todo módulo, pantalla o cambio en el sistema sea **mantenible, limpio y desacoplado**.
Cada parte del código debe tener un solo trabajo y no mezclarse con el resto.
Prohibido terminantemente el código espagueti y los monolitos de cientos de líneas donde se mezcla dibujo en pantalla, Firebase y lógica de negocio.

---

## 1. Las 3 Capas y sus Límites Reales

La arquitectura debe basarse en **límites de responsabilidad reales, no en crear capas vacías por cumplir una cuota fija de archivos**:

- **Límites innegociables:**
  1. La **interfaz (UI)** nunca accede directamente a Firebase, Storage ni APIs externas.
  2. Las **reglas de negocio y validaciones** son código Kotlin/JVM puro, sin dependencias de Android ni de Jetpack Compose.
  3. Las **escrituras y mutaciones** pasan por una puerta canónica de datos (Repositorio/Contrato R5.1) con garantías de atomicidad.
- **Proporcionalidad (Cero Sobreingeniería):**
  Un módulo complejo organiza sus 3 capas formalmente (`modelo/`, `logica/`, `datos/`, `ui/`). Sin embargo, para flujos sencillos no se inventan intermediarios, DataSources vacíos o capas abstractas artificiales que solo reenvíen datos sin aportar valor real.

```
modulo/
 ├── modelo/                      # Entidades de dominio y comandos DTO
 ├── logica/                      # Reglas de negocio puras, ViewModel y UiState (UDF)
 ├── datos/                       # Puerta canónica oficial (R5.1) y persistencia
 └── ui/                          # Presentación pura (Compose)
      └── componentes/            # Componentes visuales modulares según responsabilidad
```

---

## 2. Responsabilidades por Capa

### A. Capa de Interfaz (`ui/`)
- **Qué hace:** Dibuja la pantalla, captura eventos del usuario (toques, texto escrito, scrolls) y refleja el `UiState`.
- **Regla estricta:** Cero lógica de negocio, cero cálculos financieros y **PROHIBIDO interactuar con Firebase, Firestore o Storage**.
- **Modularidad:** Las pantallas no deben ser monolitos gigantes. Si una pantalla tiene varias secciones (cabecera, formulario, resumen, visor), cada sección vive en su propio archivo en `ui/componentes/`.

### B. Capa de Lógica y Dominio (`logica/` y `modelo/`)
- **Validadores de Negocio Puros:** Las condiciones para permitir o rechazar una acción viven en clases u objetos validadores (ej. `Validador...`). Son código Kotlin puro, sin dependencias de Compose ni de Android, probables al 100% con tests unitarios en JVM.
- **Comandos de Intención:** Las mutaciones reciben objetos comando claros (ej. `ReportarPagoComando`), eliminando funciones con 8 parámetros sueltos propensos a error.
- **ViewModel y UiState:** El ViewModel recibe eventos de la UI, delega la validación, despacha los comandos a la puerta canónica y expone un `StateFlow<UiState>` inmutable.

### C. Capa de Datos e Infraestructura (`datos/`)
- **Puerta Canónica Oficial (R5.1):** Las lecturas y escrituras atómicas pasan exclusivamente por el Repositorio. Ninguna pantalla escribe directamente en Firestore.
- **Aislamiento de Infraestructura:** El uso de SDKs como Firebase Storage vive en clases DataSource específicas, aislando al resto del sistema de detalles de red y archivos.
- **Transacciones Atómicas:** Toda mutación multi-documento o concurrente utiliza `runTransaction` o `writeBatch` con `serverTimestamp()`.

---

## 3. Lista de Control para Cualquier Cambio

Antes de dar por terminado cualquier archivo o refactor, verifica:

- [ ] **¿La UI está limpia?** Ningún archivo Compose importa Firestore, Auth ni Storage.
- [ ] **¿La pantalla está modularizada?** Las secciones visuales están separadas en `ui/componentes/`.
- [ ] **¿La validación es pura?** Las reglas de rechazo/aprobación están aisladas y son testeables sin emulador.
- [ ] **¿Hay una sola puerta canónica (R5.1)?** Las operaciones no están duplicadas en dos repositorios o pantallas distintas.
- [ ] **¿Se probó la lógica crítica?** Las validaciones de dinero, estados y permisos tienen pruebas unitarias.
- [ ] **¿El código huérfano fue eliminado?** Si una función o clase fue reemplazada, se borró por completo sin dejar código muerto.
- [ ] **¿La lógica compartida tiene una sola dueña (R25)?** Ninguna regla, cuenta o mensaje vive copiado en dos archivos; todos los usos llaman a la misma pieza.

---

## 4. Modelo Padre-Hijos (SSOT) y Pieza Única Compartida (R25)

El R25 (escritura multirrama que nace de una Clase Padre de Contratos y viaja en una sola transacción atómica, con UDF estricto en la UI y cero huérfanos) **vive en su skill dueña**: [`06-ssot-padre-hijos`](../06-ssot-padre-hijos/SKILL.md). Esta skill conserva únicamente lo que le pertenece:

- **Detectar:** antes de escribir una regla o guardar un dato, buscar si ya existe en el repo (misma cuenta, mismo mensaje, misma validación, mismo dato). Si existe, se reutiliza; no se copia. La búsqueda es precisa (la pieza que se toca y sus hermanas), nunca un escaneo masivo: R24 sigue vigente.
- **Ubicar:** la pieza vive en el módulo que le corresponde (lógica pura en `logica/`, validación de negocio en su validador, formato en su helper) y cada uso la importa.
- **Excepción honesta (R6):** pantallas con campos y reglas genuinamente distintos mantienen dueñas separadas; forzar una pieza común que no existe es maraña.

> Capas y límites de arquitectura: sección 1 y 2. Contrato Padre y escritura multirrama: [`06-ssot-padre-hijos`](../06-ssot-padre-hijos/SKILL.md). Estado derivado y UDF en la pantalla: [`07-ssot-derived-state-udf`](../07-ssot-derived-state-udf/SKILL.md).

---

## Prohibiciones Innegociables

- **PROHIBIDO** crear archivos monolíticos gigantes (>500 líneas) que junten UI, llamadas a base de datos y validaciones.
- **PROHIBIDO** llamar a `FirebaseFirestore`, `FirebaseStorage` o `FirebaseAuth` desde funciones `@Composable`.
- **PROHIBIDO** inventar capas abstractas vacías "por si acaso" que solo pasen datos de un lado a otro sin aportar valor.
- **PROHIBIDO** mantener métodos o repositorios legados duplicados cuando ya existe la puerta canónica.
- **PROHIBIDO** copiar-pegar una regla, cuenta o mensaje en un segundo lugar pudiendo llamar a la pieza única; el cambio posterior dejaría una copia vieja mintiendo.
- **PROHIBIDO** escribir en múltiples colecciones o ramas de Firebase armando mapas separados a mano sin una clase Padre de contrato que garantice consistencia y cero huérfanos.
- **PROHIBIDO** mantener copias locales de datos o banderas de negocio en componentes hijos de UI paralelas al UiState Padre del ViewModel.
