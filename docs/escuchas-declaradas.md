# Inventario oficial de escuchas declaradas (R35)

| Módulo | Ruta escuchada | Esquema | Qué lee | Estado |
|---|---|---|---|---|
| Soporte · Bandeja | `farmaciapp/app/farmacias/{farmaciaId}/soporte_tickets` | Nuevo | Conversaciones activas e históricas ordenadas por `actualizadoMs`, reiniciada por contexto autenticado (`authUid + farmaciaId`) | Declarada |
| Soporte · Mensajes | `farmaciapp/app/farmacias/{farmaciaId}/soporte_tickets/{ticketId}/mensajes` | Nuevo | Mensajes en vivo de la conversación seleccionada, filtrada por `farmaciaId` explícito | Declarada |
| Ventas · Libro de Recetas | `farmaciapp/app/farmacias/{farmaciaId}/sucursales/{sedeId}/libro_recetas` (vía `FarmadonPaths.sucursal`) | Nuevo | Asientos del mes en vivo para la pantalla oficial del Libro de Control de Recetas; solo se abre tras `PuertaLibroRecetas` y se reinicia al cambiar de sesión/sede (`sessionEpoch`) | Declarada |
| Clientes · Directorio y Puntos | `farmaciapp/app/farmacias/{farmaciaId}/clientes` (`ClientesRepository.kt:42`) | Nuevo | Fichas compartidas de clientes de la farmacia, datos de contacto y saldo de puntos (`puntos`, `fidelizacionVersion`) | Declarada |
| Clientes · Historial de Compras | `farmaciapp/app/farmacias/{farmaciaId}/sucursales/{sedeId}/ventas` (`ClientesRepository.kt:280` → `VentasRepository.observarHistorialCliente`) | Nuevo | Ventas emitidas al cliente seleccionado dentro de la sede activa | Declarada |
| Sesión · Farmacia y Reglas de Puntos | `farmaciapp/app/farmacias/{farmaciaId}` (`SesionRepository.kt:141`) | Nuevo | Datos vivos de la farmacia en sesión (incluyendo `fidelizacion` compartida en `SessionManager` sin duplicar listeners) | Declarada |
| Compras · Demanda perdida POS | `farmaciapp/app/farmacias/{farmaciaId}/sucursales/{sedeId}/demanda_perdida` (`DemandaPerdidaRepository.kt:211`) | Nuevo | Solicitudes de faltantes anotadas desde POS (`estado == PENDIENTE`) para la sede activa, ligada al cambio de sede vía `flatMapLatest` | Declarada |
| Ventas · Historial de Turnos POS | `farmaciapp/app/farmacias/{farmaciaId}/sucursales/{sedeId}/caja_sesiones` (`CajaRepository.kt:857` ← `GestorHistorialCaja.kt:24`) | Nuevo | Turnos cerrados filtrados estrictamente por `abiertoPorId == SessionManager.idCajera` del usuario en mostrador (bloquea lectura si `idCajera` está vacío y reinicia al cambiar sede o cajero vía `flatMapLatest`) | Declarada |
| Inventario · Páginas vivas | `farmaciapp/app/farmacias/{farmaciaId}/sucursales/{sucursalId}/inventario` | Nuevo | Fichas paginadas en vivo (orden por nombre, límite y cursor) que alimentan la lista y pisan la foto de la sede para alertas (`InventarioFirestoreRepository.kt:420`) | Declarada |
| POS · Frescura por IDs | `farmaciapp/app/farmacias/{farmaciaId}/sucursales/{sucursalId}/inventario` | Nuevo | Productos puntuales del buscador/carrito por IDs (chunks de 30, deltas en vivo) para ver precio/stock al instante (`InventarioFirestoreRepository.kt:524` ← `VigilanteFrescuraPos.kt:100`) | Declarada |
| Compras · Workspace por IDs | `farmaciapp/app/farmacias/{farmaciaId}/sucursales/{sucursalId}/inventario` | Nuevo | Productos de la orden/workspace por IDs en vivo ante ventas y cambios (`InventarioFirestoreRepository.kt:595` ← `GestionProveedoresCoordinador.kt:112`) | Declarada |
| Compras · Productos de proveedor | `farmaciapp/app/farmacias/{farmaciaId}/sucursales/{sucursalId}/inventario` | Nuevo | Productos asignados a un proveedor en vivo; por `proveedorId` y, si falta, por nombre comercial legado como respaldo (`InventarioFirestoreRepository.kt:666` ← `GestionProveedoresCoordinador.kt:114`) | Declarada |

> **Eliminadas por sin consumidor (2026-12-11):** `observarInventarioPaginadoMolde` y el legado `observarInventario` de `InventarioFirestoreRepository.kt` no tenían llamadores fuera de pruebas; fueron retirados junto con su tope `LIMITE_ESCUCHA_LEGACY` y sus casos de prueba. Ya no existen en el repositorio.

## Cierre de sesión: desmontaje total (ninguna escucha sobrevive)

`PantallaPrincipal.cerrarSesionTotal()` es la única puerta de salida. Orden:
presencia (autenticado) → `alCerrarSesion()` de cada ViewModel anclado a la
Activity (Sesión, Suscripción, Sidebar, Alertas, Reportar Pago, Plan e
Inventario: cancela trabajos/escuchas y devuelve estados a su valor inicial)
+ Soporte → cancela el worker único de facturación de la farmacia, el worker
periódico/de arranque de configuración automática y el de evaluación diaria
de alertas de inventario (solo se programan con sesión activa) y la
notificación resumen → `signOut()` → limpieza de
`SessionManager` → vigilancia y login detenidos → `terminate()` +
`clearPersistence()` de Firestore (caché local purgada) → reinicio de
proceso. Tras cerrar sesión no queda ninguna escucha, consumo ni
notificación viva, y nada de la cuenta anterior puede mezclarse con la
siguiente en la misma tablet. Única excepción deliberada: el listener de
auth y el colector de red del propio login (sin lecturas de datos; son la
puerta de entrada) y el colector de conectividad de la Application, que
solo actúa si hay farmacia en sesión.
