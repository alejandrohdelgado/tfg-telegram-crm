# SPEC-005: Actualización en vivo del panel mediante SSE

- **Estado:** Implementada
- **Fecha:** 2026-12-02
- **Implementada:** 2026-12-03
- **Depende de:** SPEC-004 (API REST de conversaciones y mensajes)
- **Habilita:** SPEC-007 (frontend contra API y SSE); SPEC-006 publicará aquí los mensajes entrantes

## 1. Objetivo y Contexto (Por qué)

La API REST de SPEC-004 permite cargar la lista de conversaciones y los mensajes, pero el panel solo descubre los cambios cuando el asesor recarga o vuelve a consultar. Eso obliga a hacer polling y provoca que un mensaje nuevo del cliente tarde en aparecer, además de mantener contadores de no leídos desactualizados entre pestañas.

Esta iteración añade un canal **SSE (Server-Sent Events)** de solo lectura: el servidor mantiene la conexión abierta y empuja un estado inicial y cada cambio relevante. El asesor ve conversaciones, mensajes y no leídos actualizados sin recargar, y varias pestañas permanecen coherentes. Es también la infraestructura que SPEC-006 usará para publicar los mensajes que lleguen por el webhook de Telegram.

## 2. Alcance

### Incluye (In-Scope)

- Endpoint `GET /api/v1/events` con `Content-Type: text/event-stream`.
- Evento `snapshot` al abrir cada conexión con el estado actual de conversaciones.
- Evento `message.created` para todo mensaje persistido, tanto `CLIENT` como `ADVISOR`.
- Evento `message.read` cuando un mensaje `CLIENT` pasa a leído por el asesor por primera vez.
- Payloads construidos con los DTOs existentes `MessageResponse` y `ClientSummaryResponse`.
- Latido periódico para mantener viva la conexión a través de ngrok y proxies.
- Reconexión automática del navegador y resincronización mediante un nuevo `snapshot`.
- Soporte de varias conexiones simultáneas (varias pestañas o navegadores).
- Aislamiento de suscriptores lentos: un panel que no consume no bloquea al resto.
- Actualización de `specs/contracts/openapi.yaml` con el endpoint y los eventos.
- Pruebas de publicación, suscripción, reconexión y consistencia.

### No Incluye (Out-of-Scope)

- Persistencia, historial o replay de eventos; no se usa `Last-Event-ID`.
- Autenticación o autorización de asesores, y filtrado por asesor.
- Filtros por cliente, tipo de evento o parámetros de consulta.
- Webhook de Telegram y envío real de mensajes → SPEC-006.
- Implementación del frontend Angular → SPEC-007.
- Recibos de entrega o lectura procedentes de Telegram → specs posteriores.
- Notificación del alta de un cliente sin mensajes; llegará con SPEC-006.
- Escalado horizontal, broker externo o sincronización entre instancias.
- Confirmaciones de recepción (acks) por parte del panel.
- Cambios en el esquema de base de datos.

## 3. Historias de Usuario y Flujos

### HU-01: Ver los cambios en vivo

- **Como** asesor
- **Quiero** que el panel se actualice solo cuando hay mensajes o cambios de lectura
- **Para** atender a los clientes sin recargar la página.

**Criterios de aceptación:**

- **Dado** un panel conectado a `GET /api/v1/events`, **cuando** se abre la conexión, **entonces** recibe un evento `snapshot` con la lista de conversaciones en el mismo esquema y orden que `GET /api/v1/clients`.
- **Dado** un panel conectado, **cuando** se persiste un mensaje de cliente, **entonces** todos los paneles conectados reciben `message.created` con el mensaje y el resumen actualizado del cliente; la conversación sube al primer puesto y su `unreadCount` aumenta.
- **Dado** un panel conectado, **cuando** el asesor envía un mensaje con `POST`, **entonces** todos los paneles reciben `message.created` con el mensaje `ADVISOR`; la pestaña que lo envió lo deduplica por `id` y no lo muestra dos veces.
- **Dado** un mensaje `CLIENT` no leído, **cuando** el asesor lo marca como leído por primera vez, **entonces** todos los paneles reciben `message.read` con el mensaje actualizado y el resumen del cliente; el `unreadCount` disminuye.
- **Dado** un mensaje ya leído, **cuando** se repite `PATCH .../read`, **entonces** no se emite ningún evento nuevo.
- **Dado** un intento de marcar como leído un mensaje `ADVISOR`, **cuando** la API responde `409`, **entonces** no se emite ningún evento.

### HU-02: Recuperarse de una desconexión

- **Como** asesor
- **Quiero** que el panel se reconecte y recupere el estado correcto tras un corte
- **Para** no quedarme con datos antiguos ni perder mensajes.

**Criterios de aceptación:**

- **Dado** un panel cuya conexión se corta, **cuando** el navegador reconecta, **entonces** recibe primero un `snapshot` fresco y después los eventos nuevos.
- **Dado** un panel conectado, **cuando** pasan 15 segundos sin actividad, **entonces** el servidor envía un latido que no altera el estado del panel.
- **Dado** que el servidor cierra la conexión, **cuando** el navegador reintenta, **entonces** lo hace de forma automática (intervalo de reintento de 5 segundos).
- **Dado** que la base de datos no está disponible al abrir el stream, **cuando** se intenta conectar, **entonces** la petición responde `503` con un `ProblemDetail` genérico y no se abre un stream parcial.

### HU-03: Coherencia entre varias pestañas

- **Como** asesor
- **Quiero** que todas mis pestañas muestren el mismo estado
- **Para** evitar responder dos veces o ver contadores distintos.

**Criterios de aceptación:**

- **Dado** el mismo asesor con dos pestañas conectadas, **cuando** llega un mensaje, **entonces** ambas reciben el mismo evento de forma independiente.
- **Dado** el mismo asesor con dos pestañas conectadas, **cuando** una marca un mensaje como leído, **entonces** la otra actualiza su contador sin recargar.
- **Dado** que se cierra una pestaña, **cuando** se produce un cambio, **entonces** las pestañas restantes siguen recibiéndolo.

### HU-04: Consistencia y errores controlados

- **Como** operador del sistema
- **Quiero** que el canal no invente ni pierda cambios
- **Para** confiar en lo que muestra el panel.

**Criterios de aceptación:**

- **Dado** un `POST` o un `PATCH` que termina en error o rollback, **cuando** la transacción no se confirma, **entonces** no se emite ningún evento.
- **Dado** un panel lento que deja de consumir, **cuando** su cola se llena, **entonces** se cierra solo esa conexión y el resto sigue recibiendo eventos.
- **Dado** un error al abrir el stream, **cuando** se devuelve la respuesta, **entonces** no incluye stacktrace, SQL ni detalles internos.
- **Dado** un panel que se desconecta, **cuando** el servidor lo detecta, **entonces** libera sus recursos y deja de encolar eventos para él.

## 4. Reglas de Negocio y Casos Borde

- **Un solo canal global:** `GET /api/v1/events` emite los cambios de todas las conversaciones; no hay streams por cliente.
- **Nombres de evento estables:** `snapshot`, `message.created` y `message.read`. Añadir tipos nuevos es compatible; renombrar o cambiar la forma de un payload existente es un cambio incompatible.
- **Payload de `snapshot`:** array JSON con el mismo esquema y orden que `GET /api/v1/clients` (`ClientSummaryResponse`).
- **Payload de `message.created` y `message.read`:** objeto JSON con dos campos, `message` (`MessageResponse`) y `client` (`ClientSummaryResponse` actualizado). Así el panel actualiza la conversación abierta y la lista sin otra llamada REST.
- **Todos los remitentes:** los mensajes `CLIENT` y `ADVISOR` emiten `message.created`.
- **Solo cambios reales:** `message.read` se emite únicamente cuando el mensaje pasa de no leído a leído; las llamadas idempotentes no generan evento.
- **Después del commit:** los eventos se publican solo cuando la transacción de base de datos se ha confirmado. Un rollback no deja rastro en el canal.
- **Sin historial:** los eventos son efímeros. Si no hay ningún panel conectado, se descartan. Al reconectar, el `snapshot` reconstruye el estado.
- **Sin `Last-Event-ID`:** el servidor no guarda eventos ni reproduce los perdidos; cada conexión empieza con un `snapshot`.
- **Consistencia en la conexión inicial:** entre el `snapshot` y la suscripción a los cambios no puede haber ni pérdidas ni duplicados. Si un cambio aparece en ambos, el panel lo deduplica por `id`.
- **Orden:** los eventos de una misma conversación respetan el orden de confirmación en base de datos. No se garantiza un orden total entre conversaciones distintas.
- **Latido:** cada 15 segundos se envía un comentario SSE (`: keep-alive`) que no genera evento en el panel. Si el envío falla, se cierra esa conexión.
- **Reintento:** el servidor indica al navegador un `retry` de 5000 ms; la reconexión la gestiona `EventSource`.
- **Suscriptores lentos:** cada conexión tiene una cola acotada. Si se llena, se cierra esa conexión y se libera su cola; las demás no se ven afectadas.
- **Concurrencia:** varias peticiones pueden publicar a la vez; el registro de suscriptores debe ser seguro entre hilos y cada suscriptor recibe los eventos de forma independiente.
- **Formato:** cada evento viaja como una línea `data:` con JSON UTF-8; las respuestas usan `text/event-stream;charset=UTF-8`, `Cache-Control: no-cache` y sin buffering intermedio.
- **CORS:** se aplican los orígenes configurados en SPEC-004; `EventSource` no usa credenciales.
- **Sin autenticación:** el MVP no identifica al asesor; cualquier cliente del origen permitido puede abrir el stream.
- **Alcance de la lista:** el alta de un cliente sin mensajes no se notifica en esta spec; aparecerá en el siguiente `snapshot` o cuando emita su primer mensaje.
- **Errores antes del stream:** si el `snapshot` inicial falla, se responde `503` con `ProblemDetail` genérico. Una vez abierto el stream, los errores cierran la conexión y el navegador reintenta.

## 5. Impacto en Contratos y Datos

### `specs/contracts/openapi.yaml`

- Subir `version` a `1.2.0`.
- Añadir `GET /api/v1/events` con `operationId` estable y respuesta `200` de tipo `text/event-stream`.
- Documentar los eventos `snapshot`, `message.created` y `message.read` y sus payloads; OpenAPI no modela SSE de forma nativa, así que se describirán en la descripción de la operación y en esquemas auxiliares.
- Reutilizar `MessageResponse` y `ClientSummaryResponse`; no se crean DTOs de salida distintos para los mismos datos.
- Documentar que no hay replay ni `Last-Event-ID` y que la reconexión se resuelve con un nuevo `snapshot`.
- Documentar la respuesta `503` con `ProblemDetail` para el fallo al construir el estado inicial.

### `specs/contracts/database-schema.sql`

- Sin cambios: los eventos no se persisten y no se añaden tablas ni columnas.

### Backend

- Nuevo endpoint SSE y un servicio de publicación/suscripción en memoria, con registro seguro entre hilos y colas acotadas por conexión.
- La publicación se engancha a los casos de uso existentes de alta y marcado de lectura, después del commit.
- Se reutilizan `ConversationMapper`, `MessageResponse` y `ClientSummaryResponse`.
- Propiedades configurables para el intervalo de latido y el tamaño de cola; valores por defecto: 15 s y una cola pequeña y acotada.
- Sin cambios en las firmas públicas de los servicios actuales salvo la publicación de eventos.

### Frontend

- No se implementa en esta spec. SPEC-007 consumirá el stream con `EventSource`, aplicará el `snapshot` y deduplicará por `id` los mensajes que también lleguen por la respuesta del `POST`.

## 6. Estrategia de Pruebas

- **TDD en el publicador/suscriptor:** suscripción, publicación, varios suscriptores, baja al desconectar y cierre de un suscriptor lento sin afectar al resto.
- **Prueba de la conexión inicial:** el primer evento es `snapshot`, con el mismo esquema y orden que `GET /api/v1/clients`.
- **Prueba de publicación después del commit:** un alta o un marcado de lectura confirmado emite evento; un rollback o una validación fallida no emite nada.
- **Prueba de lectura idempotente:** la segunda llamada a `PATCH .../read` no emite `message.read`.
- **Prueba de mensajes del asesor:** el `POST` emite `message.created` con remitente `ADVISOR` y el resumen actualizado.
- **Prueba de múltiples paneles:** dos suscriptores reciben el mismo evento y cerrar uno no afecta al otro.
- **Prueba de latido:** con un intervalo corto configurable se comprueba que llega el comentario sin generar evento.
- **Prueba de error inicial:** si el `snapshot` no se puede construir, la respuesta es `503` con `ProblemDetail` y sin detalles internos.
- **Suite completa** al cerrar la spec: `.\mvnw.cmd test` con PostgreSQL activo.

## 7. Riesgos

| Riesgo | Mitigación |
|---|---|
| Pérdida o duplicado entre el `snapshot` y los eventos en vivo | Suscribir antes de construir el snapshot, encolar mientras se genera y deduplicar por `id`; prueba de conexión inicial |
| Fuga de memoria por paneles que no consumen | Cola acotada por conexión y cierre del suscriptor lento; prueba dedicada |
| Eventos emitidos antes del commit y luego un rollback | Publicación después del commit; prueba con transacción revertida |
| Buffering de ngrok o del proxy y conexión "muerta" | Latido cada 15 s, `Cache-Control: no-cache` y cierre al fallar la escritura |
| Deriva entre los DTOs REST y los payloads SSE | Reutilizar los mismos DTOs y el mismo mapper; pruebas de forma del JSON |
| Demasiadas conexiones SSE por navegador | Una conexión por pestaña; documentar el límite y aceptarlo en el prototipo |
| Varias instancias del backend no comparten suscriptores | Fuera de alcance: una sola instancia en el MVP; se documenta la limitación |
| Cambios futuros en los tipos de evento | Nombres estables y añadidos compatibles; cambios de payload se tratan como ruptura de contrato |
