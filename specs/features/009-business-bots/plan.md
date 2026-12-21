# PLAN-009: Business Bots

- **Estado:** Implementado
- **Spec asociada:** `specs/features/009-business-bots/spec.md` (Aprobada)
- **Depende de:** SPEC-006 y SPEC-007

## 1. Diseño Técnico

### Alcance de esta iteración

- Conectar el bot a una o varias cuentas Business del asesor.
- Recibir mensajes de texto Business y reflejarlos en el panel.
- Responder en nombre del asesor respetando permisos y ventana de 24 h.
- Marcar lecturas y reflejar borrados.
- Mostrar el estado de las conexiones.
- Sin medios, botones, checklists, pagos ni grupos.

### Arquitectura propuesta

```text
domain/
├── BusinessConnection.java          conexión Business (telegram id, usuario, permisos)
├── ConversationChannel.java         BOT | BUSINESS
├── Client.java                      + channel + businessConnection
└── Message.java                     + telegramMessageId + deletedAt

repository/
├── BusinessConnectionRepository.java
├── ClientRepository.java            búsquedas por canal
└── MessageRepository.java           mensajes por ids de Telegram

service/business/
├── BusinessConnectionService.java   alta/actualización/estado + getBusinessConnection
├── BusinessMessageService.java      recepción, aislamiento y persistencia
├── BusinessReplyPolicy.java         ventana 24 h + permisos
├── BusinessReadReceiptService.java  readBusinessMessage degradable
└── BusinessDeletionService.java     marca de borrado

service/event/
├── BusinessConnectionChangedEvent.java
└── MessageDeletedEvent.java

telegram/
├── TelegramBotApiClient.java        sendBusinessMessage, readBusinessMessage,
│                                    getBusinessConnection
└── TelegramApiResponse.java         resultado tipado cuando haga falta

web/telegram/TelegramWebhookDtos.java  business_connection, business_message,
                                      deleted_business_messages
web/business/BusinessConnectionController.java  GET /api/v1/business/connections
config/ClockConfig.java               reloj inyectable para la ventana
db/migration/V3__business_bots.sql
```

### Modelo de datos

- `business_connections`:
  - `id UUID` (interno), `business_connection_id VARCHAR` único,
  - `user_id BIGINT`, `username`, `enabled BOOLEAN`,
  - `can_reply BOOLEAN`, `can_read_messages BOOLEAN`,
  - `connected_at`, `updated_at`.
- `clients`:
  - `channel VARCHAR` con `BOT` o `BUSINESS` (por defecto `BOT`),
  - `business_connection_id UUID NULL` con clave ajena.
  - Se elimina la unicidad global de `telegram_chat_id` y se sustituye por:
    - índice único parcial `(telegram_chat_id) WHERE channel = 'BOT'`,
    - índice único parcial `(business_connection_id, telegram_chat_id)
      WHERE channel = 'BUSINESS'`.
- `messages`:
  - `telegram_message_id BIGINT NULL` (necesario para recibos y borrados),
  - `deleted_at TIMESTAMP WITH TIME ZONE NULL` (borrado lógico).

### Flujo entrante Business

1. Telegram envía `business_connection`, `business_message` o
   `deleted_business_messages` al mismo webhook.
2. El controlador valida secreto y reclama `update_id` dentro de la misma
   transacción (ya resuelto en SPEC-006/008).
3. **Conexión:** se guarda o actualiza por su id; si falta y hace falta, se
   consulta `getBusinessConnection` al Bot API.
4. **Mensaje:** solo chat privado.
5. Si `from.id` es el usuario de la conexión → es el asesor: se ignora y se
   marca `IGNORED_ADVISOR`.
6. Si no, se busca o crea el cliente por conexión + chat.
7. Se persiste como `CLIENT` con el id de mensaje de Telegram.
8. Tras el commit se emite `message.created` por SSE.
9. **Duplicados:** el mismo `update_id` no se procesa dos veces.

### Flujo saliente y ventana de 24 h

1. El panel crea el mensaje con `POST /clients/{id}/messages`.
2. Antes de persistir, `BusinessReplyPolicy` comprueba:
   - conexión habilitada,
   - `can_reply`,
   - último mensaje `CLIENT` dentro de las últimas 24 h.
3. Si no se permite: `409` con `ProblemDetail` explicativo y sin guardar el
   mensaje.
4. Si se permite: se guarda `PENDING` y tras el commit se envía con
   `sendBusinessMessage(business_connection_id, chat_id, texto)`.
5. Éxito: `SENT` y evento `message.delivery_changed`.
6. Fallo: ciclo de reintentos existente, respetando `retry_after`; tras cinco
   intentos, `FAILED`.
7. Para el bot dedicado se mantiene `sendMessage` sin cambios.

### Recibos y borrados

- **Lectura:** al abrir la conversación el panel marca cada mensaje del cliente.
  Para Business, un listener después del commit intenta `readBusinessMessage`
  solo si hay `can_read_messages` y `telegram_message_id`. Un fallo se registra
  y no bloquea.
- **Borrado:** `deleted_business_messages` trae ids de Telegram; se marcan las
  filas correspondientes con `deleted_at` y se emite `message.deleted` por SSE.
  Nunca se elimina la fila.
- **Conexión:** al deshabilitarse se actualiza su estado y se emite
  `business.connection_changed`.

### Resumen del panel

`ClientSummary` añade:

- `channel` (`BOT` | `BUSINESS`),
- `canReply` (calculado: bot siempre; Business exige conexión habilitada,
  `can_reply` y ventana abierta).

`MessageResponse` añade `deletedAt`. El panel deshabilita el compositor cuando
`canReply` es falso y muestra el motivo, y pinta los mensajes borrados.

### Contrato propuesto

- `GET /api/v1/business/connections` → lista de conexiones con estado y permisos.
- `ClientSummary` con `channel` y `canReply`.
- `MessageResponse` con `deletedAt`.
- SSE:
  - `business.connection_changed` → `BusinessConnectionResponse`.
  - `message.deleted` → `{ message, client }` (mensaje con `deletedAt`).
  - Se reutilizan `message.created` y `message.delivery_changed`.
- OpenAPI sube de versión.

### Decisiones de diseño

1. **Canal explícito.** `BOT` y `BUSINESS` no comparten clave única; una misma
   persona podría coincidir por chat id en dos canales.
2. **Conexión como entidad.** Permite varias cuentas y guardar permisos/estado.
3. **Remitente por identidad.** `from.id` contra el usuario de la conexión.
4. **Solo el panel escribe.** Los mensajes del asesor desde su app Business se
   ignoran; se puede cambiar más adelante.
5. **Ventana validada en el backend.** El frontend la muestra, pero no es la
   autoridad.
6. **Recibos tras el commit y tolerantes a fallos.** No bloquean la conversación.
7. **Borrado lógico.** Conserva trazabilidad.
8. **Reloj inyectable.** La ventana de 24 h se prueba con `Clock` fijo.
9. **Idempotencia reutilizada.** Sin un segundo mecanismo de deduplicación.
10. **Permisos mínimos.** `can_reply` obligatorio; lectura degradable.

### Estrategia de pruebas

- Migración y arranque con datos existentes `BOT`.
- Búsqueda de cliente por canal y por conexión + chat; aislamiento.
- Clasificación de remitente (asesor vs cliente).
- Varias conexiones: mensajes no se mezclan.
- Ventana: dentro, justo en el límite y fuera con `Clock` fijo.
- Conexión deshabilitada y sin `can_reply` → `409` sin persistir.
- Recibos con/sin permiso y con error.
- Borrado lógico y evento SSE.
- Duplicados por `update_id`.
- SSE de conexión, mensaje, entrega y borrado.
- Suite backend, suite frontend y build.

### Protocolo de implementación

- Una tarea atómica por bloque, tests primero.
- Diff exacto y aprobación antes de aplicar.
- Suite completa al cerrar cada tarea.

## 2. Checklist de Tareas Atómicas

- [x] **T01 — Contrato y migración:** OpenAPI (canal, `canReply`, `deletedAt`, conexiones y SSE), Flyway V3 y esquema SQL sincronizado. *Hecho:* migración V3 aplicada por Flyway, esquema global sincronizado y OpenAPI 1.4.0 validado con 8 rutas; suite completa (140 tests) en verde.
- [x] **T02 — Modelo y repositorios:** entidades de conexión, canal en cliente, campos de mensaje y búsquedas nuevas; adaptar llamadas existentes a `BOT`. *Hecho:* `BusinessConnection`, canal `BOT/BUSINESS`, id de Telegram y borrado lógico mapeados; búsquedas por canal probadas con el mismo chat id en ambos canales; suite completa (141 tests) en verde.
- [x] **T03 — Conexiones Business:** servicio de alta/actualización/estado, `getBusinessConnection`, endpoint de listado y SSE de conexión. *Hecho:* cliente Bot API, alta/actualización sin duplicar, resolución remota solo si falta, `GET /api/v1/business/connections` y evento SSE tras commit probados; suite completa (149 tests) en verde.
- [x] **T04 — Recepción Business:** DTOs del update, enrutado, clasificación de remitente, cliente por conexión + chat, persistencia y SSE. *Hecho:* aviso de conexión y mensaje Business enrutados; mensajes del usuario Business ignorados; cliente Business aislado del bot; id de mensaje de Telegram guardado; suite completa (155 tests) en verde.
- [x] **T05 — Envío y ventana:** `sendBusinessMessage`, política de 24 h/permisos, `409` sin persistir y estados de entrega. *Hecho:* ventana de 24 h y permisos comprobados antes de persistir (`409`), envío Business por la conexión correcta y transición a `SENT`; suite completa (163 tests) en verde.
- [x] **T06 — Recibos de lectura:** listener after-commit con `readBusinessMessage` degradable y pruebas de permiso/error. *Hecho:* recibo enviado solo a Business con permiso e id de Telegram, omitido en bot o sin permiso, y error tolerado sin bloquear; listener probado con commit y rollback; suite completa (171 tests) en verde.
- [x] **T07 — Borrados:** marca `deleted_at` por ids de Telegram, evento SSE y pruebas. *Hecho:* `MessageResponse.deletedAt`, borrado lógico por conexión + chat + ids de Telegram, evento SSE `message.deleted` tras commit y pruebas de servicio, listener y webhook; suite completa (174 tests) en verde.
- [ ] **T08 — Frontend Business:** estado de conexión, compositor deshabilitado por `canReply`, marca de borrado y eventos nuevos.
- [x] **T09 — Operativa:** documentar cuenta Business, Secretary Mode, permisos y `allowed_updates` del webhook. *Hecho:* sección en `MEMORY.md` con requisitos, alta, `setWebhook`, verificación de estado y limitaciones (ventana, permisos, varias conexiones y mensajes del asesor).
- [x] **T10 — Integración y cierre:** E2E manual Business si hay cuenta disponible, suites completas, `MEMORY.md` y `ROADMAP.md`. *Hecho:* E2E Business real verificado (entrada, respuesta, lectura y `/start`), suites backend (177) y frontend (54) y build en verde; memoria y roadmap actualizados.
- [x] **T11 — Bienvenida Business:** responder `/start` con bienvenida y teclado por la conexión Business, sin persistir el comando. *Hecho:* `/start` crea/reutiliza el cliente, envía bienvenida con teclado por Business y no guarda el comando; probado en cliente y servicio.

## 3. Archivos Afectados

| Archivo | Acción |
|---|---|
| `specs/contracts/openapi.yaml` | Ampliar contrato |
| `specs/contracts/database-schema.sql` | Esquema Business |
| `backend/src/main/resources/db/migration/V3__business_bots.sql` | Nueva |
| `backend/src/main/java/.../domain/BusinessConnection.java` | Nuevo |
| `backend/src/main/java/.../domain/ConversationChannel.java` | Nuevo |
| `backend/src/main/java/.../domain/Client.java` | Canal y conexión |
| `backend/src/main/java/.../domain/Message.java` | Id de Telegram y borrado |
| `backend/src/main/java/.../repository/BusinessConnectionRepository.java` | Nuevo |
| `backend/src/main/java/.../repository/ClientRepository.java` | Búsquedas por canal |
| `backend/src/main/java/.../service/business/*.java` | Nuevos |
| `backend/src/main/java/.../telegram/TelegramBotApiClient.java` | Métodos Business |
| `backend/src/main/java/.../web/telegram/*.java` | Enrutado Business |
| `backend/src/main/java/.../web/business/BusinessConnectionController.java` | Nuevo |
| `backend/src/main/java/.../config/ClockConfig.java` | Nuevo |
| `frontend/src/app/**` | Estados y eventos Business |
| `backend/src/test/java/...` | Pruebas nuevas y adaptadas |
| `specs/features/009-business-bots/*` | Documentación |

## 4. Criterio de "Hecho"

1. Varias conexiones Business se registran y muestran su estado.
2. Un mensaje Business de texto aparece en el panel y se aísla por conexión.
3. Los mensajes del asesor desde su app Business se ignoran.
4. La respuesta desde el panel sale en nombre del asesor si hay ventana y permiso.
5. La ventana cerrada o la conexión deshabilitada bloquean el envío con `409`.
6. Los recibos de lectura se envían solo con permiso y no bloquean si fallan.
7. Los borrados quedan marcados sin eliminar historial.
8. No hay duplicados por `update_id`.
9. SSE cubre mensaje, entrega, borrado y conexión.
10. Suite backend, suite frontend y build en verde.
11. `MEMORY.md` y `ROADMAP.md` actualizados.

## 5. Riesgos y Mitigaciones

| Riesgo | Mitigación |
|---|---|
| Mezcla de canales | Canal explícito e índices únicos parciales |
| Varias conexiones mal asociadas | Clave por conexión + chat y pruebas con dos |
| Ventana mal calculada | `Clock` inyectable y casos límite |
| Enviar sin permiso | `BusinessReplyPolicy` antes de persistir |
| Recibos bloqueantes | Listener after-commit y error tolerado |
| Borrado destructivo | Marca `deleted_at`, nunca `DELETE` |
| Regresión en el bot dedicado | Mantener el flujo y adaptar búsquedas a `BOT` |
| Complejidad del update Business | DTOs mínimos y Bot API simulada |
| Secretos en logs | Registrar solo tipos de excepción |
