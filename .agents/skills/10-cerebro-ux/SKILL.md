---
name: 10-cerebro-ux
description: Regla más importante de Farmadon: la persona nunca debe sentirse presionada, incómoda ni cansada. Un aviso informa, no regaña ni persigue. Úsala SIEMPRE, en cada pantalla, mensaje y aviso.
---

# 10 — Cerebro de experiencia (UX)

## Propósito

La persona usa Farmadon para trabajar: vender, atender, cobrar. El sistema existe para
ayudarla, no para ponerle presión encima. Esta skill es la regla más importante del proyecto
y se aplica **siempre**, en cada pantalla, cada mensaje y cada aviso.

## La regla de oro de la experiencia

> **La persona debe sentirse bien. Nunca presionada, incómoda ni cansada.**

Si un aviso, un color, un sonido o un mensaje hace que alguien piense "otra vez esto, me tiene
cansado" o "me están correteando", **está mal**, aunque la función sirva. La experiencia se
cuida antes que la insistencia.

## Un aviso informa, no obliga ni persigue

- **Informa, no regaña.** Dice lo que pasa en palabras tranquilas ("tu plan vence el día X,
  coordina tu renovación"). Nunca "¡paga ya!", ni colores de alarma, ni palabras que asusten.
- **No persigue.** Un mismo aviso aparece **una sola vez** por ciclo. Cuando la persona toca
  "Entendido" (o "ya lo vi"), desaparece y **no vuelve** hasta el siguiente ciclo natural.
- **Nunca "otra vez esto".** Repetir el mismo aviso a quien ya lo vio es el peor resultado
  posible y está prohibido. El sistema recuerda que ya se avisó.
- **Lo ve cualquiera**, no solo el dueño: el personal de caja también necesita estar al tanto.
- **No bloquea ni estorba.** Es un mensaje que se va con un toque. No tapa lo que la persona
  está haciendo ni interrumpe la venta. Lo que de verdad impide operar (suscripción vencida,
  sesión revocada) es otra cosa y se muestra aparte, con calma y con salida.
- **Da salida, no solo problema.** Todo aviso dice qué pasó **y** qué puede hacer la persona
  después ("coordiná tu renovación con BRIXO", "revisar la conexión y reintentar").
- **Error de verdad, no ruido.** Solo internet caído, sesión cerrada, vencida o revocada, o permiso denegado se
  muestran como error operativo, con su causa y su salida. Cualquier otro fallo es un defecto
  que se corrige; no se convierte en un aviso repetitivo ni en un "intenta de nuevo" que no
  resuelve nada (R28).

## Antes de mostrar cualquier aviso o mensaje

- [ ] ¿Suena a ayuda o a regaño? Si regaña, se cambia el texto.
- [ ] ¿Se le va a repetir a alguien que ya lo vio? Si sí, se evita.
- [ ] ¿Lo puede cerrar la persona cuando quiera? Debe poder.
- [ ] ¿Tapa o interrumpe lo que está haciendo? No debe.
- [ ] ¿Dice qué pasó y qué hacer después? Debe decirlo.
- [ ] ¿Es un error real de internet, sesión o permiso? Si no, es un defecto que se corrige, no un aviso para repetir (R28).
- [ ] ¿Lo entiende alguien que no sabe nada técnico? Debe entenderse.

## Ejemplos

- **Bien:** "Tu plan vence el 15 de octubre. Coordiná tu renovación con BRIXO." + botón
  "Entendido". Se ve una vez, se cierra, y el mes que viene, si aplica, avisa de nuevo.
- **Mal:** "¡ATENCIÓN! Pague ahora o perderá el acceso 🔴" repitiéndose cada vez que se abre
  la app. Eso cansa y avergüenza.

## Relación con otras reglas

Esta regla no reemplaza la honestidad (R3, R19): un error real se muestra con su causa y su
siguiente paso. Lo que prohíbe es el **tono** y la **insistencia**, no la verdad. Se complementa
con `06-cerebro-diseno` (estados honestos, sin ruido) y `09-cerebro-comunicacion` (lenguaje de
persona, sin tecnicismo).
