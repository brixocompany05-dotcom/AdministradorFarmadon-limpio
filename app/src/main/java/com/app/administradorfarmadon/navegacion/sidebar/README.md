# Contrato de Arquitectura: navegacion/sidebar/

Este módulo tiene una única misión: **mostrar y organizar las herramientas disponibles en el menú lateral**.

## Reglas Duras de Aislamiento (R5, R5.1)
1. **Solo catálogo compartido:** El único acceso a datos propio es `SidebarRepository.observarCatalogoHerramientas()`.
2. **Cero Firestore ajeno:** Prohibido consultar colecciones de `usuarios_farmacia`, `farmacias`, `suscripciones` o `clientes`.
3. **Todo por parámetro:** El plan, las sucursales, los permisos y la identidad llegan desde `SesionViewModel` y `SuscripcionViewModel`. El sidebar nunca los resuelve por su cuenta.
4. **Prohibido importar:** Este paquete NUNCA debe importar `com.app.administradorfarmadon.sesion.*` ni `com.app.administradorfarmadon.suscripcion.*`.
5. **Un solo sentido:** Sesión y Suscripción alimentan al Contenedor, el Contenedor alimenta al Sidebar.
