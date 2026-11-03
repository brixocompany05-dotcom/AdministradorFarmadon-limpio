# Contrato ecosistema: suscripción y catálogo (BrixoPanel ↔ Farmadon)

Los dos sistemas comparten base de datos pero no código. Este documento es la
única fuente acordada de llaves y valores compartidos. Cambiar una llave de
acá sin actualizar AMBOS lados + sus pruebas = incidencia grave (ya pasó:
menú vacío post-aprobación e iconos caídos).

## 1. Contrato de suscripción (`farmacias/{id}/suscripciones/{id}`)

Lo escribe BrixoPanel (alta crea, aprobación/cambio de plan/beneficios
actualizan con `update`: jamás borran llaves ajenas). Lo lee Farmadon.

| Llave | Escribe | Lee (Farmadon) | Notas |
|---|---|---|---|
| `planHerramientasContratadas: List<String>` | alta | menú, plan, herramientas | Congelado del plan. NUNCA `features` (muerta). |
| `maxSucursalesAlContratar: Long` | alta, cambio de plan | topes (1ª opción) | Decide multi-sede, no el nombre. |
| `fechaFin` (+`fechaVencimiento`, `venceEn`, `finVigencia`) | alta, aprobación, cambio de plan | gate, alertas, reporte | El gate decide por fecha, no por etiqueta. |
| `fechaInicio` | alta, aprobación, cambio de plan | alertas (ventana), reporte | |
| `estado: String` (minúsculas) | alta, aprobación, beneficios | elegirVigente, gate | Ver §3. |
| `planId`, `planNombre` | alta, cambio de plan | sucursales, reporte, alertas | Etiquetas + resolución. |
| `precioAlContratar: Double` | alta, aprobación, cambio de plan | plan, reporte | |
| `precioProximaRenovacion` | panel (oferta) | reporte | La aprobación la consume y borra. |
| `esPrueba`, `diasPruebaContratados`, `periodo` | alta | alertas | |
| `beneficioTipo/Valor/Motivo/FechaOtorgamiento`, `fechaFinOriginal` | beneficios | alertas, cortesía | La aprobación los consume y borra. |
| `pagosRealizados`, `ultimoPagoFecha`, `historialCambios` | alta, aprobación | auditoría | |
| `updatedAt`, `fechaCreacion` | alta, flujos | desempates | |

## 2. Catálogo (`compartido/ecosistema/herramientas_plan/{id}`)

Lo siembra/gestiona BrixoPanel (`MODULO_ICONOS` + seed). Lo lee Farmadon.

| Llave | Notas |
|---|---|
| `nombre`, `modulo`, `categoria`, `orden`, `estado` | Identidad y orden del menú. `modulo` acepta alias viejo `nombre` (transición documentada en `ModulosResueltos`). |
| `icono: String` | Nombres MATERIAL PascalCase (`PointOfSale`, `Inventory2`...). Farmadon los traduce a Feather (`resolverIconoFeather`); llave desconocida = círculo neutro, jamás crash. |

## 3. Estados de suscripción (vocabulario del panel, minúsculas)

Operan (Farmadon los acepta en `elegirVigente`): `activa`, `vigente`,
`pagada`, `prueba`, `cortesia`, `por_vencer`. No operan: `pendiente`,
`vencida`, `expirada`, `cancelada`, `inhabilitada`. El gate de bloqueo decide
por `fechaFin`, no por etiqueta (robusto a etiquetas futuras).

## 4. Protocolo de cambio (obligatorio)

1. Cambiar el escritor (panel) y TODOS los lectores (ambos lados) en el mismo
   paso; nada de "la app vieja lo ignora" cuando el dato impide trabajar.
2. Actualizar este documento en el mismo cambio.
3. Pruebas que clavan el contrato (hoy):
   - `SuscripcionContratoMapperTest` — llaves del alta tal cual las escribe el panel.
   - `PermisoSedeTest` — estados que ganan y tope contratado.
   - `IconosSidebarTest` — cada icono del catálogo resuelve.
   - `AvisoMenuSinHerramientasTest` — vacío cargado = aviso visible, jamás silencio.
4. Lado panel (pendiente de ejecutar): prueba que clave el SET de llaves que
   escribe el alta + refresco de herramientas en cambio de plan
   (ver `docs/plan-brixopanel-refrescar-herramientas-cambio-plan.md`).
