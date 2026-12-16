# PLAN-006: Webhook y onboarding de Telegram

- **Estado:** Implementado
- **Spec asociada:** `specs/features/006-webhook-onboarding/spec.md` (Borrador)
- **Depende de:** SPEC-003, SPEC-004 y SPEC-005

## 1. Diseño Técnico

### Protocolo obligatorio de aprobación

Antes de aplicar cada tarea:

1. Mostrar el código o diff exacto que se va a crear o modificar.
2. Explicar qué hace cada fichero afectado y por qué cambia.
3. Indicar los tests nuevos o modificados y las verificaciones previstas.
4. Esperar aprobación explícita antes de aplicar el bloque.
5. Dividir bloques grandes en partes aproximadas de 50 líneas.

No se marcará una tarea como `[x]` antes de aplicar sus cambios aprobados y ejecutar sus verificaciones.

### Alcance de esta iteración

- Exponer el webhook privado de Telegram y validar el secreto compartido.
- Registrar clientes y mensajes entrantes con idempotencia persistente por `update_id`.
- Enviar bienvenida, teclado de respuestas, confirmaciones y mensajes no soportados.
- Enviar las respuestas del asesor a Telegram y mantener su estado de entrega.
- Persistir reintentos automáticos y permitir reintento manual nuevo desde la API.
- Publicar cambios de entrega por SSE sin alterar el flujo REST existente.
- Sin Business Bots, medios, callbacks, deep links, pagos ni grupos.

### Arquitectura propuesta

```text
web/telegram/
├── TelegramWebhookController.java       POST /api/v1/telegram/webhook
├── TelegramWebhookDtos.java             DTO mínimos del Update
└── TelegramRetryController.java         POST /api/v1/messages/{messageId}/retry

telegram/
├── TelegramBotApiClient.java            RestClient a Bot API
├── TelegramUpdateService.java           validación y enrutado
├── TelegramOnboardingService.java        bienvenida y teclado
└── TelegramSendService.java              envío y reintentos

service/event/
├── MessageDeliveryStatusChangedEvent.java
└── MessageDeliveryStatusChangedListener.java

domain/repository/
├── TelegramUpdate.java                   idempotencia persistente
├── TelegramUpdateRepository.java
├── MessageRetryState.java                contador y siguiente intento
└── MessageRetryRepository.java

config/
├── TelegramProperties.java               token, secreto y textos
└── TelegramRetryProperties.java          5 intentos, intervalo/backoff
```

### Flujo entrante

1. Telegram entrega `update_id`, `message.chat` y el texto o tipo recibido.
2. El controlador valida el secreto HTTP contra la configuración.
3. Se registra el `update_id` de forma transaccional antes de procesarlo.
4. Si ya existía, se devuelve `200` sin efectos secundarios.
5. Se rechazan chats distintos de `PRIVATE`.
6. `/start` reutiliza el cliente si existe y vuelve a enviar bienvenida y teclado.
7. El primer mensaje normal crea o reutiliza el cliente y envía bienvenida y teclado una sola vez.
8. Los textos normales se persistirán como `MessageSender.CLIENT`, `DELIVERED` y no leídos por el asesor.
9. La confirmación fija se enviará después de guardar el mensaje.
10. Los tipos no soportados reciben una respuesta fija y no se persisten como mensajes de texto.

### Flujo saliente y reintentos

1. `POST /api/v1/clients/{clientId}/messages` seguirá creando un único mensaje `PENDING`.
2. Después del commit, se intentará enviar el mensaje con `sendMessage` a su chat Telegram.
3. Un resultado exitoso cambiará el mensaje a `SENT`, fijará `sentAt` y emitirá `message.delivery_changed`.
4. Un fallo temporal se registrará con contador incrementado y siguiente intento persistido.
5. Un fallo permanente ya conocido se marcará `FAILED` y finalizará ese ciclo.
6. Cada ciclo tendrá como máximo cinco intentos. Los reintentos respetarán `retry_after` cuando Telegram lo proporcione.
7. Un reinicio del backend podrá reprogramar o ejecutar los reintentos pendientes.
8. `POST /api/v1/messages/{messageId}/retry` solo aceptará mensajes `FAILED` de remitente `ADVISOR`.
9. El reintento manual reinicia el contador de ese ciclo y conserva el mismo `Message`.

### Persistencia propuesta

- Tabla `telegram_updates`: `update_id BIGINT PRIMARY KEY`, `received_at`, `processed_at`, `outcome`.
- Tabla `message_retry_states`: referencia al mensaje, `cycle_attempt_count`, `last_attempt_at`, `next_attempt_at`, `last_error_code`, `cycle_status`.
- La tabla de reintentos es aditiva y no implica borrar ni duplicar mensajes.
- Se actualizan `sent_at`, `delivered_at`, `read_at`, `delivery_status` existentes en `messages`.
- Las migraciones usarán índices sobre `next_attempt_at` y `delivery_status`.

### Contrato propuesto

Añadir a OpenAPI una versión nueva:

- `POST /api/v1/telegram/webhook`: recibido de Telegram.
  - `200` siempre para una actualización válida o ya procesada; Telegram no debe reintentarla.
  - `401` si falta o no coincide el secreto.
  - `400` si el cuerpo no contiene una actualización válida.
- `POST /api/v1/messages/{messageId}/retry`: inicia un ciclo manual.
  - `200` con el estado actualizado o la planificación creada.
  - `404` mensaje inexistente.
  - `409` si no es un mensaje fallido del asesor.
- Evento SSE adicional `message.delivery_changed`: `{ message, client }`, reutilizando los DTO existentes.
- El contrato seguirá describiendo secretos mediante propiedades, nunca por la API.

## 2. Decisiones de diseño

1. **Bot dedicado primero.** Solo se implementará una integración con el bot propio; el Business Bot queda fuera hasta SPEC-009.
2. **RestClient.** Spring provee el cliente HTTP necesario sin introducir una dependencia Telegram adicional.
3. **Idempotencia persistente.** Se guarda `update_id` antes o dentro del procesamiento transaccional. Un reintento de Telegram no puede crear dos mensajes.
4. **Webhook validado por secreto.** Telegram debe enviar `X-Telegram-Bot-Api-Secret-Token`; la cabecera ausente o incorrecta no ejecuta lógica de negocio.
5. **Respuesta rápida.** Telegram recibe `200` sin esperas largas de reintento. Las respuestas fallidas se gestionan de forma persistente.
6. **Cinco intentos por ciclo.** `cycle_attempt_count` se reinicia solo al iniciar un reintento manual confirmado.
7. **Backoff configurable.** Intervalo inicial y máximo por propiedades; se usa `retry_after` si Telegram lo devuelve.
8. **Errores sin datos internos.** No se exponen token, secreto, URL, SQL ni el payload completo de Telegram en respuestas o logs.
9. **Solo texto privado.** Chats de grupo/canal y medios se aceptan como actualizaciones conocidas, pero no se incorporan a conversaciones.
10. **Bienvenida por primer contacto.** Primer `/start` o primer texto normal activa la bienvenida. `/start` posterior la repite.
11. **Textos fijos por configuración.** Bienvenida, confirmación y mensaje no soportado se externalizan sin hacerlo secretos.
12. **Comandos registrados.** `/start` se registra con `setMyCommands`; nuevos comandos podrán ampliarse en SPEC-010.
13. **Cierre de ciclos.** Un mensaje fallido finaliza el ciclo automático hasta recibir una acción manual de reintento.

## 3. Estrategia de pruebas

- TDD unitario para validación de secreto, tipos de chat, texto válido y derivación del nombre.
- TDD de idempotencia con el mismo `update_id` procesado dos veces.
- Prueba de `/start` y primer mensaje normal; comprobar bienvenida solo en el primer contacto y repetición tras `/start`.
- Prueba de botones de texto como mensajes normales.
- Prueba de grupos/canales y tipos no soportados sin persistencia de texto.
- Prueba de envío exitoso: `PENDING` → `SENT`, `sentAt` y evento SSE.
- Prueba de fallo temporal: contador, siguiente intento y ausencia de duplicado.
- Prueba de cinco intentos automáticos y estado final `FAILED`.
- Prueba de reintento manual: solo `FAILED`/`ADVISOR`, reinicio de ciclo y misma entidad de mensaje.
- Prueba de recuperación tras reinicio con reintentos pendientes.
- Pruebas con `RestClient` simulado: éxito, error HTTP, `429` con `retry_after` y caída de red.
- Prueba de integración webhook con servidor aleatorio y PostgreSQL.
- Suite completa al cerrar cada bloque y al finalizar la spec.

## 4. Checklist de tareas

- [x] **T01 — Contrato y migración:** actualizar OpenAPI a 1.3.0, crear Flyway para `telegram_updates` y `message_retry_states`, y sincronizar el esquema SQL.
- [x] **T02 — Configuración y cliente Telegram:** añadir propiedades sin secretos versionados y un cliente `RestClient` para `sendMessage`, `setMyCommands`, `setWebhook` y respuestas básicas. *Hecho:* cinco pruebas del cliente y suite completa (102 tests) en verde.
- [x] **T03 — Idempotencia:** persistir y consultar `update_id`, garantizar procesamiento único y un resultado `200` ante duplicados. *Hecho:* `INSERT ... ON CONFLICT DO NOTHING` probado con el mismo `update_id` dos veces y suite completa (104 tests) en verde; el `200` HTTP se verifica con el controlador en T04.
- [x] **T04 — Validación del webhook:** validar secreto, chat privado, cuerpo mínimo y errores controlados sin filtrar detalles internos. *Hecho:* seis pruebas MVC (401, duplicado, grupo, texto privado y 400 sin update_id) y suite completa (110 tests) en verde.
- [x] **T05 — Onboarding:** alta/reutilización del cliente, nombre por perfil, bienvenida fija y teclado con las dos opciones acordadas. *Hecho:* cinco pruebas del servicio (alta, no repetir bienvenida, `/start`, respaldo de nombre y recorte) y suite completa (115 tests) en verde.
- [x] **T06 — Mensajes entrantes:** persistir texto válido, confirmar al cliente y publicar `message.created` mediante el flujo SSE existente. *Hecho:* tres pruebas del servicio (texto privado, `/start` sin mensaje y texto vacío) más el controlador actualizado; suite completa (118 tests) en verde.
- [x] **T07 — Tipos no soportados:** ignorar medios/grupos/canales y responder con el texto fijo sin crear mensaje de texto. *Hecho:* pruebas de medio, texto vacío y texto demasiado largo sin persistencia y con respuesta fija; grupos/canales ya cubiertos por el controlador; suite completa (120 tests) en verde.
- [x] **T08 — Envío saliente:** enviar mensajes del asesor después del commit y actualizar `PENDING` → `SENT` o preparar `FAILED/PENDING_RETRY`. *Hecho:* listener asíncrono after-commit probado con commit y rollback; envío con éxito (`SENT` + `sentAt`), fallo (sigue `PENDING`) e ignorado para mensajes de cliente; suite completa (125 tests) en verde.
- [x] **T09 — Persistencia de reintentos:** registrar intento, contador, siguiente ejecución y errores controlados sin duplicar mensajes. *Hecho:* entidad, repositorio y servicio probados (backoff, `retry_after` y cierre en éxito), conectados al resultado del envío; suite completa (128 tests) en verde.
- [x] **T10 — Ciclo automático:** ejecutar como máximo cinco intentos con backoff y respetar `retry_after`; finalizar en `FAILED`. *Hecho:* planificador probado (reenvío vencido, cierre en `FAILED` al agotar cinco intentos e ignorar no vencidos); suite completa (131 tests) en verde.
- [x] **T11 — Reintento manual:** añadir el endpoint, validar `FAILED`/`ADVISOR`, iniciar nuevo ciclo de cinco intentos y mantener el mismo mensaje. *Hecho:* endpoint probado; el ciclo se reinicia a cero sobre el mismo mensaje y se rechaza uno no fallido; suite completa (134 tests) en verde.
- [x] **T12 — SSE de entrega:** publicar `message.delivery_changed` después del commit y probar éxito, fallo y reintento. *Hecho:* evento difundido tras commit y nunca tras rollback; anunciado en éxito (`SENT`), agotamiento (`FAILED`) y reintento manual (`PENDING`); suite completa (136 tests) en verde.
- [x] **T13 — Registro operativo:** documentar `setWebhook`, `setMyCommands`, variables de entorno y cambio manual de URL de ngrok. *Hecho:* `.env.example` sin secretos y sección operativa en `MEMORY.md`; la prueba real de entrega queda para T14.
- [x] **T14 — Integración y cierre:** probar el webhook real en entorno local controlado, ejecutar suite completa y actualizar memoria/roadmap. *Hecho:* prueba de integración con la misma actualización dos veces (un cliente, un mensaje, una bienvenida y una confirmación); suite completa (137 tests) en verde; la prueba con Telegram real queda manual por requerir token y ngrok.

## 5. Archivos previstos

| Archivo | Acción |
|---|---|
| `specs/contracts/openapi.yaml` | Subir a 1.3.0 y documentar webhook/reintento/SSE |
| `specs/contracts/database-schema.sql` | Añadir tablas e índices de Telegram/reintentos |
| `backend/src/main/resources/application.properties` | Añadir propiedades Telegram y reintentos |
| `backend/src/main/resources/db/migration/V*.sql` | Crear tablas aditivas |
| `config/TelegramProperties.java` | Nuevo |
| `config/TelegramRetryProperties.java` | Nuevo |
| `telegram/TelegramBotApiClient.java` | Nuevo |
| `telegram/TelegramUpdateService.java` | Nuevo |
| `telegram/TelegramOnboardingService.java` | Nuevo |
| `telegram/TelegramSendService.java` | Nuevo |
| `web/telegram/TelegramWebhookController.java` | Nuevo |
| `web/telegram/TelegramWebhookDtos.java` | Nuevo |
| `domain/TelegramUpdate.java` | Nuevo |
| `domain/MessageRetryState.java` | Nuevo |
| `repository/TelegramUpdateRepository.java` | Nuevo |
| `repository/MessageRetryRepository.java` | Nuevo |
| `web/MessageController.java` | Añadir reintento manual |
| `service/MessageService.java` | Añadir envío/reintento/estado de entrega |
| `service/event/*Delivery*` | Nuevo evento/listener o ampliación del existente |
| Tests unitarios, MVC e integración | Nuevos o ampliados |

## 6. Criterio de Hecho

1. El webhook acepta una actualización válida una sola vez y valida el secreto.
2. Un cliente nuevo recibe bienvenida/teclado en el primer contacto; `/start` vuelve a enviarlos.
3. Los textos válidos quedan persistidos y visibles por SSE/API.
4. Los tipos no soportados reciben respuesta fija sin persistirse.
5. Los mensajes del asesor salen por Telegram y pasan a `SENT` o `FAILED` según el resultado.
6. Cada ciclo hace como máximo cinco intentos y puede reintentar manualmente desde un nuevo ciclo.
7. Los reintentos sobreviven a reinicios del backend.
8. Los cambios de entrega aparecen en SSE sin duplicar mensajes.
9. Contratos, migraciones y memoria quedan sincronizados.
10. Backend y frontend existentes siguen pasando pruebas; el frontend no se modifica en esta spec salvo cambios futuros acordados para SPEC-007.

## 7. Riesgos y mitigaciones

| Riesgo | Mitigación |
|---|---|
| Telegram entrega dos veces una actualización | Clave única `update_id` y prueba dedicada de duplicado |
| Fallos antes de persistir el cliente/mensaje | Procesamiento transaccional y `200` solo después de confirmar |
| Reintentos duplicados tras reinicio | Estado persistente y bloqueo/límite transaccional |
| Telegram devuelve `429` | Guardar `retry_after`, respetarlo y no lanzar intentos en bucle |
| Un reintento manual duplica la respuesta | Conserva el mismo `Message` y crea solo un ciclo nuevo |
| El token o secreto se filtra | Variables de entorno, logs sin secretos y sin respuestas con detalles internos |
| Respuesta lenta al webhook | Persistir y responder rápido; envío/reintentos fuera del hilo crítico |
| Desbordamiento por muchos suscriptores | Reutilizar el broadcaster de SPEC-005 y payload con DTO existente |
| Cambio de URL de ngrok | Registro manual documentado y variables/configuración externalizadas |
| Bot mal configurado | Validar token y secreto al arrancar; pruebas con cliente falso |
