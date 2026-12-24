# Memoria Viva - Pre-Proyecto Investigación Telegram

> Última actualización: 2026-12-23

## Estado Actual

- **SPEC-001 a SPEC-011:** implementadas.
- **SPEC-004 (API REST):** cerrada (T01–T09: contrato, DTOs, errores, health, listado, conversación, alta, lectura y CORS). 61 tests en verde.
- **SPEC-005 (SSE):** cerrada (T01–T10: contrato 1.2.0, eventos, payload, suscriptor, broadcaster, endpoint con snapshot, listener after-commit, latido/ciclo de vida e integración real con dos pestañas). 95 tests en verde.
- **SPEC-006 (Webhook y onboarding):** cerrada (T01–T14: contrato 1.3.0, idempotencia, webhook, onboarding, mensajes entrantes, tipos no soportados, envío saliente, reintentos, SSE de entrega y prueba de integración). 137 tests en verde.
- **SPEC-007 (Frontend):** cerrada (T01–T09: modelos, cliente HTTP, reducers, store, SSE, integración, rediseño editorial y accesibilidad). 47 tests de frontend en verde.
- **SPEC-008 (E2E y hardening):** cerrada (T01–T06: errores 405/415, timeouts de Telegram, auditoría, guion E2E, ejecución real E1–E10 e informe). **Fase 1 completada** el 2026-12-17; 140 tests de backend y 47 de frontend en verde.
- **SPEC-009 (Business Bots):** cerrada (T01–T11: contrato 1.4.0, conexiones múltiples, recepción Business, ventana 24 h, recibos de lectura, borrados, panel y bienvenida Business). 177 tests de backend y 54 de frontend en verde; E2E Business real verificado.
- **SPEC-010 (UX conversacional):** cerrada (T01–T07: menú inline, callbacks, deep links, typing, contacto y panel). 210 tests de backend y 59 de frontend en verde.
- **SPEC-011 (Medios):** cerrada (T01–T08: contrato 1.6.0, almacenamiento local, recepción, descarga, envío, reintentos y panel). 246 tests backend y 63 frontend; pendiente la prueba manual con archivos reales.
- **SPEC-012 a SPEC-015:** sin documentar; se abrirán una a una.
- **Código:** backend con la API REST, SSE y el webhook de Telegram de Fase 1, y frontend Angular conectado a la API y al SSE.
- **Alcance:** MVP ampliado en dos fases. Ya no es solo texto: incluye Business Bots, botones, medios, checklists, encuestas, rich messages, ediciones/borrados/reacciones y expedientes internos.

## Método de Trabajo

Una spec cada vez, con puertas de aprobación:

1. `/spec` → preguntas → `spec.md` en Borrador → revisión y aprobación.
2. `/plan` → diseño + tareas atómicas → revisión y aprobación.
3. `/implement` o `/tdd` → 1–2 tareas por iteración, bloques de ~50 líneas con diff y aprobación.
4. `/review` al cerrar cada spec.
5. Tests y build en verde antes de abrir la siguiente.
6. **Un commit por spec:** al cerrar cada spec, un único commit con sus cambios (`feat: cierra SPEC-00X <título breve>`). No se mezclan varias specs. (El primer commit agrupó SPEC-002 a SPEC-005; a partir de SPEC-006 se aplica esta regla.)

## Alcance Confirmado del MVP Ampliado

### Fase 1 — Núcleo operativo

| Spec | Contenido | Estado |
|---|---|---|
| 004 | API REST de conversaciones y mensajes (solo texto) | ✅ Implementada (T01–T09) |
| 005 | SSE para actualizar el panel | ✅ Implementada (T01–T10) |
| 006 | Webhook + bienvenida + teclado de respuestas + comandos + envío/reintentos | ✅ Implementada (T01–T14) |
| 007 | Frontend contra API y SSE | ✅ Implementada (T01–T09) |
| 008 | E2E base + hardening mínimo | ✅ Implementada (T01–T06) |

### Fase 2 — Canal avanzado

| Spec | Contenido | Estado |
|---|---|---|
| 009 | Business Bots: conexión, permisos, mensajes business, responder en nombre del asesor, recibos de lectura, ventana 24 h, borrados | ✅ Implementada (T01–T11) |
| 010 | UX conversacional: botones inline + callbacks, deep links, typing, compartir contacto | ✅ Implementada (T01–T07) |
| 011 | Medios: documentos, fotos y voz; almacenamiento, descarga y visor | ✅ Implementada (T01–T08) |
| 012 | Estructurados: checklists (requiere 009), encuestas/quizzes y rich messages | ⏳ Sin documentar |
| 013 | Trazabilidad y expedientes: ediciones, borrados, reacciones, versiones y casos internos | ⏳ Sin documentar |
| 014 | Mini App de solo lectura (opcional, fuera del MVP) | ⏳ Sin documentar |
| 015 | E2E ampliado + hardening + informe final | ⏳ Sin documentar |

## Decisiones Confirmadas

1. **Dos fases** dentro del MVP ampliado; cada una termina con demo funcional.
2. **Business Bot sí** (Fase 2), además del bot dedicado.
3. **Botones inline y callback queries sí**; el cliente no escribe comandos.
4. **Comandos registrados** en el menú, pero la UX se resuelve con botones y teclados.
5. **Deep links sí**, como mecanismo interno de vinculación cliente ↔ chat.
6. **Medios sí:** documentos, fotos y voz. Límites: descarga 20 MB, envío 50 MB.
7. **Checklists sí**, pero solo a través de Business (`sendChecklist` exige `business_connection_id`).
8. **Encuestas y quizzes sí.**
9. **Rich messages sí**, orientados a informes/plantillas, no al chat diario.
10. **Editar, borrar y reaccionar sí**, con las limitaciones reales de Telegram.
11. **Typing sí** (`sendChatAction`); **streaming drafts no** (solo tiene sentido con IA).
12. **Contacto sí** (`request_contact`); **ubicación no**.
13. **Expedientes internos** en nuestra base de datos; **no se usan topics de Telegram** (serían visibles).
14. **Mini App fuera del MVP**; se documenta como línea futura.
15. **Sin grupos, canales, comunidades, pagos, Stars, gifts ni TON.**

## Restricciones Técnicas de Telegram (verificadas en docs oficiales, Bot API 10.5)

- Los **topics en chats privados son visibles** para el usuario; no se pueden ocultar.
- `sendChecklist` solo funciona con una **Business Connection** activa.
- **Business** requiere cuenta Telegram Business (incluida con Premium) y Secretary Mode en BotFather.
- El bot solo puede responder en chats Business con mensajes entrantes de las **últimas 24 h** (`can_reply`).
- `readBusinessMessage` requiere el permiso `can_read_messages`.
- **Borrados:** en chat directo el bot no recibe aviso; en Business llega `deleted_business_messages`.
- `deleteMessage` funciona en mensajes de menos de **48 h**.
- **Voz:** se recibe como archivo; no hay transcripción oficial para bots.
- **Ficheros:** descarga 20 MB, envío 50 MB (el servidor local de la Bot API permite más).
- **Límites de envío:** ~1 msg/s por chat, ~30/s global, 20/min en grupos; `429` con `retry_after`.
- **Webhook:** SSL válido, puertos 443/80/88/8443, sin redirecciones; `allowed_updates` configurable.

## Decisiones Técnicas Ya Tomadas

- Backend Java 21 + Spring Boot 3.5.7 + Maven Wrapper.
- PostgreSQL 18 en Docker Compose, Flyway como fuente del esquema, `ddl-auto=validate`.
- Frontend Angular 22 + TypeScript, Vitest.
- SSE backend → Angular.
- Medios en disco local (`media/`, fuera de git); 20 MB entrada / 50 MB salida.
- ngrok para el webhook HTTPS local.
- IDs UUID como string; fechas ISO-8601 con offset.
- Errores RFC 7807, sin trazas internas.
- Sin autenticación en el MVP; solo localhost y CORS restringido.
- Secretos solo por variables de entorno.

## Verificación Manual del Stream SSE

Con PostgreSQL arriba y el backend en marcha (`cd backend; .\mvnw.cmd spring-boot:run`):

1. Abrir el stream en una terminal (queda conectada):
   ```powershell
   curl.exe -N http://localhost:8080/api/v1/events
   ```
   El primer evento debe ser `event:snapshot` con la lista de clientes. Cada 15 s aparece un comentario `: keep-alive`.

2. En otra terminal, obtener el id de un cliente:
   ```powershell
   curl.exe http://localhost:8080/api/v1/clients
   ```

3. Crear un mensaje de asesor; en la primera terminal debe aparecer `message.created`:
   ```powershell
   curl.exe -X POST http://localhost:8080/api/v1/clients/<CLIENT_ID>/messages `
     -H "Content-Type: application/json" -d "{\"content\":\"Hola desde la demo\"}"
   ```

4. Marcar como leído un mensaje de cliente; debe aparecer `message.read` una sola vez:
   ```powershell
   curl.exe -X PATCH http://localhost:8080/api/v1/messages/<MESSAGE_ID>/read
   ```

Nota: el webhook de Telegram ya incorpora mensajes de cliente (SPEC-006); la lectura idempotente sigue cubierta por `SseIntegrationTest`.

## Registro del Bot de Telegram

Prerrequisitos: bot creado en BotFather, backend en marcha y túnel ngrok
apuntando al puerto 8080 (`ngrok http 8080`).

1. Guardar en `.env` el token y un secreto propio:
   ```text
   TELEGRAM_BOT_TOKEN=<token del bot>
   TELEGRAM_WEBHOOK_SECRET=<secreto inventado, sin espacios>
   ```

2. Registrar el webhook (repetir cada vez que cambie la URL de ngrok):
   ```powershell
   curl.exe "https://api.telegram.org/bot<BOT_TOKEN>/setWebhook" `
     -H "Content-Type: application/json" `
     -d "{\"url\":\"<NGROK_URL>/api/v1/telegram/webhook\",\"secret_token\":\"<WEBHOOK_SECRET>\",\"allowed_updates\":[\"message\"]}"
   ```

3. Registrar el menú de comandos:
   ```powershell
   curl.exe "https://api.telegram.org/bot<BOT_TOKEN>/setMyCommands" `
     -H "Content-Type: application/json" `
     -d "{\"commands\":[{\"command\":\"start\",\"description\":\"Iniciar conversación\"}]}"
   ```

4. Comprobar el estado:
   ```powershell
   curl.exe "https://api.telegram.org/bot<BOT_TOKEN>/getWebhookInfo"
   ```

La respuesta esperada de `setWebhook` y `setMyCommands` es `{"ok":true,...}`.
Si ngrok reinicia y cambia la URL, el webhook anterior deja de recibir mensajes:
hay que repetir el paso 2. Telegram reintenta las entregas fallidas, y el
backend las deduplica por `update_id`.

## Cuenta Business del Asesor

Requisitos: cuenta **Telegram Business** (incluida con Premium) y el bot
conectado desde la configuración de Telegram Business.

1. En **@BotFather**, activa el modo Business para el bot
   (*Bot Settings → Business Mode*) y revisa los derechos concedidos.
   Para marcar lecturas, el bot necesita el derecho de lectura de mensajes;
   para responder, el derecho de respuesta.
2. En Telegram: *Ajustes → Telegram Business → Chatbots* y conecta el bot
   a la cuenta del asesor. Repite el proceso por cada cuenta Business.
3. Registra el webhook incluyendo los tipos Business:
   ```powershell
   curl.exe "https://api.telegram.org/bot<BOT_TOKEN>/setWebhook" `
     -H "Content-Type: application/json" `
     -d "{\"url\":\"<NGROK_URL>/api/v1/telegram/webhook\",\"secret_token\":\"<WEBHOOK_SECRET>\",\"allowed_updates\":[\"message\",\"business_connection\",\"business_message\",\"deleted_business_messages\"]}"
   ```
4. Comprueba el estado:
   ```powershell
   curl.exe "https://api.telegram.org/bot<BOT_TOKEN>/getWebhookInfo"
   curl.exe http://localhost:8080/api/v1/business/connections
   ```

Limitaciones que se verán en el panel:

- Sin derecho de respuesta o con la ventana de 24 h cerrada, el envío se
  bloquea con un aviso y el backend responde `409`.
- Sin derecho de lectura, no se envían recibos de lectura, pero los mensajes
  se muestran igualmente.
- Varias cuentas Business se soportan a la vez; cada conversación queda
  aislada por conexión y chat.
- Los mensajes que el asesor escriba desde su propia app Business se ignoran:
  el asesor opera desde el panel.
- Solo datos sintéticos para las pruebas.

## Menú y UX conversacional

- La bienvenida incluye botones inline: `menu:consulta` y `menu:asesor`.
- Cada callback se responde siempre a Telegram, se registra como mensaje
  etiquetado del cliente y se difunde al panel por SSE.
- Deep link: `https://t.me/<bot>?start=<payload>`; payload de 1–64 caracteres
  `A-Z a-z 0-9 _ -`. El primer origen válido se conserva.
- El panel notifica “escribiendo” al cliente como máximo una vez cada 4 s.
- El contacto solo se guarda si `contact.user_id` coincide con el remitente.
- `setMyCommands` registra `/start`; las demás opciones son botones inline.
- En Business, botones, typing y contacto respetan la conexión y la ventana
  de 24 h.

## Cómo Retomar una Sesión

1. Leer `MEMORY.md` y `specs/ROADMAP.md`.
2. Abrir el `spec.md` de la spec en curso y comprobar su estado.
3. Si no hay plan, ejecutar `/plan`; si hay plan aprobado, `/implement` o `/tdd`.
4. Actualizar estado en ambos documentos al cerrar cada puerta.

Comandos:

- Backend: `cd backend; .\mvnw.cmd test` y `.\mvnw.cmd spring-boot:run` (requiere `docker compose up -d`).
- Frontend: `cd frontend; fnm exec --using=24.15.0 npm.cmd test -- --watch=false` y `npm.cmd run build`.

## Deuda Técnica / Pendientes

- Sin autenticación de asesor.
- Autenticación de panel de prototipo: login único validado por el backend; la API sigue sin token de sesión, formalizar en una spec futura.
- Llamadas HTTP a Telegram dentro de transacciones de BD, acotadas por el timeout de lectura (10 s por defecto); valorar moverlas fuera si crece la carga.
- Flyway avisa de que PostgreSQL 18 es más reciente que su versión soportada.
- `MessageService.markReadByAdvisor` ya no marca `READ` mensajes de asesor (corregido en SPEC-004).
- Los `spec.md`/`plan.md` de 001–003 tienen mojibake; normalizar cuando se toquen.
- `GlobalExceptionHandler` convierte errores MVC no mapeados (405 método no permitido, 415 contenido no soportado) en 500; valorar handlers específicos si el panel los necesita.
- Los medios y el acceso Business implican RGPD: en el prototipo solo datos sintéticos.
- `MessageRetryState` usa `String` para los estados; valorar un enum si crece.
- Hay campos DTO de Telegram reservados para specs posteriores (`message_id`, `date`) y `receivedAt` para auditoría; no son código muerto.
- La Mini App queda documentada como línea futura, no implementada.
