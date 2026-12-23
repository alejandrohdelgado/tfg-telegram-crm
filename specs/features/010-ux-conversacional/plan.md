# PLAN-010: UX conversacional

- **Estado:** Implementado
- **Spec asociada:** `specs/features/010-ux-conversacional/spec.md` (Aprobada)
- **Depende de:** SPEC-006, SPEC-007 y SPEC-009

## 1. Diseño Técnico

### Alcance de esta iteración

- Menú inline con callbacks informativos.
- Deep links que guardan el origen del cliente.
- Acción de escritura hacia el cliente con límite de frecuencia.
- Solicitud y almacenamiento del contacto del cliente.
- Menú de comandos documentado.
- Sin grupos, medios, encuestas, ediciones ni IA.

### Arquitectura propuesta

```text
domain/
├── MenuAction.java                 catálogo cerrado de botones
├── Client.java                    + origin + contactPhone
└── ...

service/
├── MenuService.java               teclado inline y respuestas
├── CallbackService.java           valida, responde, registra y avisa
├── DeepLinkService.java           parsea y valida el payload de /start
├── TypingService.java             throttling + sendChatAction
└── ContactService.java            valida y guarda el teléfono

telegram/
├── TelegramBotApiClient.java      inline keyboard, answerCallbackQuery,
│                                  sendChatAction, business variants
└── TelegramCallbackContact.java   callback/contacto normalizados

web/
├── telegram/TelegramWebhookDtos.java   callback_query + contact
├── telegram/TelegramWebhookController.java
└── messages/TypingController.java     POST /api/v1/clients/{id}/typing

config/TypingProperties.java         intervalo mínimo (4 s por defecto)
db/migration/V4__ux_conversacional.sql
```

### Modelo de datos

En `clients`:

- `origin VARCHAR(64) NULL`: payload validado del deep link.
- `contact_phone VARCHAR(32) NULL`: teléfono compartido y validado.

Sin tablas nuevas para el prototipo. Ambos campos se añaden al resumen del
panel (`ClientSummaryResponse`) para que el asesor los vea.

### Flujos

**Menú y callback**

1. La bienvenida envía un teclado inline con opciones del catálogo
   `MenuAction` (`menu:consulta`, `menu:asesor`).
2. El cliente pulsa; llega `callback_query` con `id`, `from`, `message.chat.id`
   y `data`.
3. El controlador valida secreto e idempotencia por `update_id`.
4. `CallbackService` busca el código en el catálogo:
   - desconocido → respuesta genérica,
   - válido → respuesta informativa al cliente.
5. Siempre se llama a `answerCallbackQuery` (aunque la acción falle).
6. La pulsación se guarda como mensaje del cliente con una etiqueta legible
   (sin exponer datos del payload crudo) y se emite `message.created` por SSE.
7. Un callback repetido por `update_id` no se procesa dos veces.

**Deep link**

1. `/start <payload>` llega como texto.
2. `DeepLinkService` valida `^[A-Za-z0-9_-]{1,64}$`.
3. Válido: si el cliente no tiene origen, se guarda; si ya tiene, se conserva.
4. Inválido o vacío: se ignora el origen, el alta sigue.
5. El payload no autentica ni autoriza; es contexto.

**Typing**

1. El compositor del panel llama `POST /api/v1/clients/{id}/typing` al escribir.
2. El frontend no repite antes de 4 s.
3. `TypingService` vuelve a limitar en backend por cliente con un mapa en
   memoria del último envío.
4. Si el cliente es Business, se exige `canReply()` y se usa
   `sendChatAction` con `business_connection_id`; si no, `sendChatAction`
   normal.
5. Cualquier fallo se registra por tipo y no se propaga al asesor.

**Contacto**

1. La bienvenida incluye `request_contact`.
2. Llega `message.contact` con `phone_number` y `user_id`.
3. `ContactService` rechaza el contacto si `user_id` no coincide con `from.id`.
4. Se normaliza el teléfono y se guarda en el cliente (idempotente).
5. Se registra un mensaje del cliente “Contacto compartido” (sin teléfono) para
   avisar al panel y se responde una confirmación fija.
6. El teléfono no se escribe en logs.

### Contrato propuesto

- `ClientSummaryResponse`: `origin` y `contactPhone` (nullable).
- `POST /api/v1/clients/{clientId}/typing`: `204`; `404`; `409` si no se puede
  responder; `500` genérico.
- Actualizaciones Telegram documentadas: `callback_query` y `contact`.
- OpenAPI sube de versión.
- Sin nuevos eventos SSE: el callback y el contacto generan `message.created`.

### Decisiones de diseño

1. **Catálogo cerrado de acciones.** `MenuAction` es un enum con código, etiqueta
   y respuesta; nunca se ejecuta texto arbitrario.
2. **Callback persistido como mensaje de cliente etiquetado.** Reutiliza el
   flujo de panel y SSE existente sin inventar un remitente nuevo.
3. **Responder siempre al callback.** Evita el spinner eterno en Telegram.
4. **Origen conservado.** El primer deep link que llega con éxito no se pisa.
5. **Typing limitado en dos capas.** Frontend y backend evitan saturar.
6. **Typing best-effort.** Un fallo de Telegram no bloquea la escritura.
7. **Contacto con identidad.** Se compara `contact.user_id` con `from.id`.
8. **Teléfono fuera de logs.** Solo se guarda en la ficha.
9. **Business sujeto a la política existente.** `canReply` manda.
10. **Idempotencia reutilizada.** `telegram_updates` cubre mensajes y callbacks.

### Estrategia de pruebas

- Callback válido: respuesta, mensaje persistido y evento SSE.
- Callback desconocido y repetido.
- `answerCallbackQuery` llamado incluso si falla la acción.
- Deep link válido, vacío, inválido y cliente con origen previo.
- Typing: envío, throttling y omisión si Business no puede responder.
- Contacto propio guardado; contacto ajeno rechazado; duplicado idempotente.
- Menú y comandos documentados.
- Suite backend, suite frontend y build.

### Protocolo de implementación

- Una tarea atómica por bloque, tests primero.
- Diff exacto y aprobación antes de aplicar.
- Suite completa al cerrar cada tarea.

## 2. Checklist de Tareas Atómicas

- [x] **T01 — Contrato y migración:** OpenAPI (callback, contacto, typing, `origin`, `contactPhone`), Flyway V4 y esquema SQL sincronizado. *Hecho:* columnas `origin` y `contact_phone` con restricción de origen, contrato 1.5.0 validado con 9 rutas y migración aplicada por Flyway; suite completa (177 tests) en verde.
- [x] **T02 — Menú y callbacks:** catálogo `MenuAction`, teclado inline, DTO/routing de `callback_query`, `answerCallbackQuery` y persistencia etiquetada. *Hecho:* menú inline en bienvenida bot/Business, callback válido/desconocido/fallido probado, persistencia etiquetada en bot y Business, y enrutado MVC; suite completa (185 tests) en verde.
- [x] **T03 — Deep links:** parseo y validación del payload, guardado del origen y pruebas de límites. *Hecho:* payload validado (64 caracteres, `A-Z a-z 0-9 _ -`), origen guardado solo en el primer alta y conservado si ya existía; seis pruebas del parser y tres del onboarding; suite completa (194 tests) en verde.
- [x] **T04 — Typing:** endpoint, throttling en backend, `sendChatAction` bot/Business y tolerancia a errores. *Hecho:* `sendChatAction` normal y Business, límite de 4 s probado, `409` en Business sin ventana, fallos de Telegram tolerados y endpoint MVC `204/404/409`; suite completa (203 tests) en verde.
- [x] **T05 — Contacto:** DTO, validación de identidad, normalización y guardado del teléfono, mensaje al panel. *Hecho:* contacto propio normalizado y guardado, contacto ajeno rechazado, duplicado idempotente, teléfono inválido ignorado, soporte Business y enrutado del webhook probado; suite completa (209 tests) en verde.
- [x] **T06 — Frontend:** menú informativo, notificación de typing al escribir, visualización de origen y contacto, pruebas. *Hecho:* resumen con `origin`/`contactPhone`, endpoint de typing con límite de frecuencia (corregido un borde del primer envío), origen y contacto en la cabecera, y 59 tests de frontend más build en verde.
- [x] **T07 — Operativa y cierre:** documentar comandos y menú, suites completas, `MEMORY.md`, `ROADMAP.md` y commit. *Hecho:* documentación operativa añadida, suites backend (210) y frontend (59) y build en verde.

## 3. Archivos Afectados

| Archivo | Acción |
|---|---|
| `specs/contracts/openapi.yaml` | Ampliar contrato |
| `specs/contracts/database-schema.sql` | Origen y contacto |
| `backend/src/main/resources/db/migration/V4__ux_conversacional.sql` | Nueva |
| `backend/src/main/java/.../domain/MenuAction.java` | Nuevo |
| `backend/src/main/java/.../domain/Client.java` | Origen y contacto |
| `backend/src/main/java/.../service/MenuService.java` | Nuevo |
| `backend/src/main/java/.../service/CallbackService.java` | Nuevo |
| `backend/src/main/java/.../service/DeepLinkService.java` | Nuevo |
| `backend/src/main/java/.../service/TypingService.java` | Nuevo |
| `backend/src/main/java/.../service/ContactService.java` | Nuevo |
| `backend/src/main/java/.../telegram/TelegramBotApiClient.java` | Métodos nuevos |
| `backend/src/main/java/.../web/telegram/*.java` | Callback y contacto |
| `backend/src/main/java/.../web/messages/TypingController.java` | Nuevo |
| `backend/src/main/java/.../config/TypingProperties.java` | Nuevo |
| `frontend/src/app/**` | Menú, typing, origen y contacto |
| `backend/src/test/java/...` | Pruebas nuevas |
| `MEMORY.md`, `specs/ROADMAP.md` | Cierre |

## 4. Criterio de "Hecho"

1. La bienvenida muestra botones inline y un callback válido responde y aparece en el panel.
2. Un callback desconocido o repetido no rompe ni duplica.
3. Un deep link válido guarda el origen y uno inválido no rompe el alta.
4. El typing se envía con límite de frecuencia y se omite en Business sin ventana.
5. El contacto propio se guarda; el ajeno se rechaza.
6. El teléfono no aparece en logs.
7. Menú de comandos documentado.
8. Suite backend, suite frontend y build en verde.
9. `MEMORY.md` y `ROADMAP.md` actualizados.

## 5. Riesgos y Mitigaciones

| Riesgo | Mitigación |
|---|---|
| Callback data manipulada | Catálogo cerrado |
| Spinner eterno en Telegram | Responder siempre al callback |
| Deep link usado para suplantar | Es contexto, no autenticación |
| Spam de typing | Límite en frontend y backend |
| Typing en Business sin ventana | Política `canReply` existente |
| Contacto falso | `contact.user_id` igual a `from.id` |
| Teléfono en logs | No registrar contenido ni datos de contacto |
| Duplicados por reintento | Idempotencia por `update_id` |
| Regresión en bot/Business | Suite completa en cada bloque |
