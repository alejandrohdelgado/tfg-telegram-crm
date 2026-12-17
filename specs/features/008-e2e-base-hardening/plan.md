# PLAN-008: E2E base y hardening mínimo

- **Estado:** Implementado
- **Spec asociada:** `specs/features/008-e2e-base-hardening/spec.md` (Aprobada)
- **Depende de:** SPEC-004 a SPEC-007

## 1. Diseño Técnico

### Alcance de esta iteración

- Ejecutar un E2E manual guiado con Telegram real, ngrok, backend y panel.
- Endurecer errores HTTP, timeouts, entradas, límites, CORS, secretos y logs.
- Corregir los hallazgos con pruebas.
- Cerrar la Fase 1 con un informe documentado.

### Decisiones de diseño

1. **E2E manual, sin Playwright.** Se documenta un guion reproducible; la parte
   del cliente Telegram no se puede automatizar y la Fase 1 es un prototipo.
2. **Entorno real local.** Docker + backend en 8080 + Angular en 4200 + ngrok
   + bot de Telegram.
3. **Hardening dirigido.** Se revisan los puntos de entrada y los límites ya
   conocidos; no se reescribe la arquitectura.
4. **Timeouts explícitos.** Las llamadas a Telegram tendrán connect/read
   timeout configurables; sin ellos una red colgada bloquea hilos.
5. **Errores completos.** Además de los mapeos actuales, `405` y `415` deben
   responder `ProblemDetail` y no `500`.
6. **CORS ya restringido.** Se verifica con el origen permitido y uno ajeno.
7. **Logs silenciosos en datos sensibles.** Nunca token, secreto ni contenido
   de mensaje.
8. **Checklist como fuente de verdad.** El E2E se ejecuta siguiendo
   `e2e.md`; cada paso registra resultado esperado y obtenido.
9. **El informe separa producto, entorno y deuda.** Un fallo de ngrok no es un
   bug de la app.
10. **Cierre de fase.** Solo con el checklist completo se marca la Fase 1 como
    terminada en `ROADMAP.md`.

### Arquitectura de los cambios previstos

```text
backend/
├── config/TelegramProperties.java          connect/read timeout
├── telegram/TelegramBotApiClient.java      request factory con timeouts
└── web/error/GlobalExceptionHandler.java    405 y 415

specs/features/008-e2e-base-hardening/
├── spec.md
├── plan.md
└── e2e.md                                 guion manual y evidencias

MEMORY.md                                  informe de la Fase 1
ROADMAP.md                                 Fase 1 cerrada
```

### Guion E2E (resumen de `e2e.md`)

1. `docker compose up -d`.
2. Backend con el `.env` cargado.
3. `ngrok http 8080` y `setWebhook` con la URL vigente.
4. `setMyCommands` para `/start`.
5. Panel en `http://localhost:4200`.
6. Cliente: `/start` → bienvenida + teclado.
7. Cliente: texto → panel en vivo, contador de no leídos.
8. Asesor: abrir conversación → mensajes leídos.
9. Asesor: responder → llega al Telegram del cliente.
10. Estado de entrega visible (`PENDING` → `SENT`).
11. Fallo forzado → cinco intentos → `FAILED` → reintento manual.
12. Actualización repetida → sin duplicados.
13. Cerrar y reabrir el panel → snapshot correcto.
14. Revisar logs sin token, secreto ni contenido.

### Estrategia de pruebas

- Suite backend completa con PostgreSQL.
- Suite frontend completa y build.
- Test de timeout con servidor HTTP local lento (JDK), sin dependencias nuevas.
- Pruebas MVC de `405` y `415`.
- Pruebas de validación ya existentes: UUID inválido, contenido vacío/largo,
  secreto ausente o erróneo y chat de grupo.
- Verificación manual de CORS y de logs durante el E2E.

### Protocolo de implementación

- Una tarea atómica por bloque, con tests primero.
- Bloques con diff exacto y aprobación explícita.
- Al cerrar cada tarea: suite completa en verde.
- T05 requiere la participación del usuario para enviar mensajes desde su Telegram.

## 2. Checklist de Tareas Atómicas

- [x] **T01 — Errores HTTP faltantes:** mapear `405` y `415` a `ProblemDetail` con pruebas MVC. *Hecho:* `GET` sobre endpoint solo `POST` devuelve `405` y `text/plain` sobre cuerpo JSON devuelve `415`, ambos con `ProblemDetail`; suite completa (139 tests) en verde.
- [x] **T02 — Timeouts de Telegram:** añadir propiedades connect/read, aplicarlas al `RestClient` y probar el corte con un servidor lento. *Hecho:* customizer de `RestClient` con timeouts configurables (5 s conexión / 10 s lectura por defecto) y prueba con socket que acepta y no responde; suite completa (140 tests) en verde.
- [x] **T03 — Auditoría de hardening:** revisar entradas, límites, CORS, secretos y logs; corregir hallazgos con pruebas. *Hecho:* 405/415 y timeouts corregidos y probados; entradas, CORS, secretos, logs y actuador verificados; deuda de red-en-transacción documentada.
- [x] **T04 — Guion E2E:** escribir `e2e.md` con pasos, resultados esperados y espacio para evidencias. *Hecho:* diez casos (onboarding, entrada, lectura, respuesta, entrega, duplicados, reconexión, fallo, reintento y logs), procedimiento de fallo y tablas de evidencias e incidencias.
- [x] **T05 — Ejecución manual E2E:** levantar el entorno real y recorrer el guion con el usuario; registrar resultados. *Hecho:* E1–E10 en ✅; E8 `FAILED` a los 42 s tras cinco intentos y E9 `PENDING → SENT` en 2 s; evidencias en `e2e.md`.
- [x] **T06 — Informe y cierre:** informe de Fase 1 en `MEMORY.md`, `ROADMAP.md` actualizado, suite y build finales. *Hecho:* Fase 1 documentada y cerrada; suite backend (140 tests), frontend (47 tests) y build en verde.

## 3. Archivos Afectados

| Archivo | Acción |
|---|---|
| `backend/src/main/java/.../web/error/GlobalExceptionHandler.java` | Añadir 405 y 415 |
| `backend/src/main/java/.../config/TelegramProperties.java` | Timeouts |
| `backend/src/main/java/.../telegram/TelegramBotApiClient.java` | Timeouts |
| `backend/src/main/resources/application.properties` | Propiedades de timeout |
| `backend/src/test/java/.../web/error/GlobalExceptionHandlerTest.java` | Ampliar |
| `backend/src/test/java/.../telegram/TelegramBotApiClientTest.java` | Timeout |
| `specs/features/008-e2e-base-hardening/e2e.md` | Nuevo |
| `MEMORY.md` | Informe de Fase 1 |
| `specs/ROADMAP.md` | Fase 1 cerrada |

## 4. Criterio de "Hecho"

1. El guion E2E está documentado y ejecutado con Telegram real.
2. El cliente recibe bienvenida, respuestas y estados de entrega.
3. El panel muestra, marca leído, responde y reintenta en vivo.
4. No hay duplicados ante la misma actualización.
5. El hardening confirmado: entradas, límites, timeouts, errores, CORS y logs.
6. Los hallazgos corregidos tienen pruebas.
7. `.\mvnw.cmd test`, `npm.cmd test -- --watch=false` y `npm.cmd run build` en verde.
8. Informe de Fase 1 y roadmap actualizados.

## 5. Riesgos y Mitigaciones

| Riesgo | Mitigación |
|---|---|
| ngrok cambia de URL | Re-registrar webhook y comprobar con `getWebhookInfo` |
| El E2E depende del teléfono del usuario | Guion claro y puerta explícita en T05 |
| Confundir fallo de entorno con bug | Informe separado por categorías |
| Timeout flaky en el test | Servidor lento con margen amplio y timeout corto |
| Hardening sin límites | Revisión por áreas con estado OK/corregido/deuda |
| `405`/`415` siguen en 500 | Pruebas MVC específicas |
| Fase 1 cerrada sin demo | Checklist completo como criterio de hecho |
