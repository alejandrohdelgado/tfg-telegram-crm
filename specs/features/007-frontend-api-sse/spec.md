# SPEC-007: Panel Angular conectado a API y SSE

- **Estado:** Implementada
- **Fecha:** 2026-12-16
- **Implementada:** 2026-12-17
- **Depende de:** SPEC-004 (API REST), SPEC-005 (SSE) y SPEC-006 (webhook de Telegram)
- **Habilita:** SPEC-008 (E2E base y hardening)

## 1. Objetivo y Contexto (Por qué)

El panel Angular sigue mostrando conversaciones sintéticas guardadas en memoria
(`MOCK_CONVERSATIONS`) y no refleja nada de lo que ocurre en el backend. El asesor
no ve los mensajes reales de Telegram, no puede responder contra la API ni
aprovecha el stream SSE que ya existe.

Esta iteración conecta el panel con la API REST y el SSE reales, elimina los mocks
de la ruta de datos y mejora la interfaz para que sea clara, legible y de aspecto
profesional. Al terminarla, el asesor podrá leer conversaciones reales, recibir
mensajes en vivo, responder, marcar como leído y reintentar envíos fallidos desde
el navegador.

## 2. Alcance

### Incluye (In-Scope)

- Consumir `GET /api/v1/clients` para la lista de conversaciones.
- Consumir `GET /api/v1/clients/{clientId}/messages` al abrir una conversación.
- Enviar respuestas con `POST /api/v1/clients/{clientId}/messages`.
- Marcar como leídos los mensajes del cliente con `PATCH /api/v1/messages/{id}/read`.
- Reintentar un mensaje fallido con `POST /api/v1/messages/{id}/retry`.
- Suscribirse a `GET /api/v1/events` con `EventSource`.
- Aplicar `snapshot`, `message.created`, `message.read` y `message.delivery_changed`.
- Deduplicar mensajes por `id` cuando lleguen a la vez por REST y por SSE.
- Mostrar el estado de entrega de los mensajes del asesor (`PENDING`, `SENT`, `FAILED`).
- Mostrar un botón de reintento solo para mensajes `FAILED` del asesor.
- Mostrar estados de carga, lista vacía, conversación vacía y error de red.
- Ofrecer un botón de reintento cuando falle una carga.
- Marcar como leídos los mensajes del cliente al abrir su conversación.
- Mejorar la interfaz: jerarquía visual, espaciado, legibilidad, diseño adaptable
  a escritorio y móvil, foco visible y contraste suficiente.
- Mantener un único `EventSource` por pestaña y liberarlo al destruir el componente.
- Conservar el borrador del asesor si falla el envío.
- Pruebas del estado, del almacén, de los servicios HTTP/SSE y de los componentes.

### No Incluye (Out-of-Scope)

- Autenticación o autorización del asesor.
- Medios, botones inline, Business Bots, encuestas, checklists, ediciones,
  borrados o reacciones → Fase 2.
- Cambios en el backend o en los contratos, salvo corregir un fallo encontrado
  durante la integración (se anotaría en la especificación).
- Paginación, búsqueda, filtros o historial infinito.
- Envío optimista con reconciliación; se espera la respuesta del backend.
- Notificaciones de escritorio o sonido.
- Mini App.
- Prueba de extremo a extremo con Telegram real → SPEC-008.

## 3. Historias de Usuario y Flujos

### HU-01: Ver mis conversaciones reales

- **Como** asesor
- **Quiero** ver en el panel las conversaciones que existen en el backend
- **Para** trabajar con los clientes reales y no con datos de ejemplo.

**Criterios de aceptación:**

- **Dado** el panel recién abierto, **cuando** termina la carga, **entonces** la
  lista muestra las conversaciones de `GET /api/v1/clients` en su mismo orden.
- **Dado** una conversación con mensajes sin leer, **cuando** se muestra la
  lista, **entonces** su contador coincide con el `unreadCount` del servidor.
- **Dado** que no hay conversaciones, **cuando** termina la carga, **entonces**
  se muestra un estado vacío explicativo, no una lista en blanco.
- **Dado** que la API falla, **cuando** termina la petición, **entonces** se
  muestra un aviso de error con una acción para reintentar.

### HU-02: Abrir una conversación y leer su historial

- **Como** asesor
- **Quiero** abrir un cliente y ver todos sus mensajes
- **Para** entender la consulta antes de responder.

**Criterios de aceptación:**

- **Dado** un cliente seleccionado, **cuando** se abre, **entonces** se cargan
  sus mensajes por REST en orden cronológico.
- **Dado** un cliente sin mensajes, **cuando** se abre, **entonces** se muestra
  un estado vacío propio de la conversación.
- **Dado** un mensaje del cliente sin leer, **cuando** se abre la conversación,
  **entonces** se marca como leído y el contador de la lista lo refleja.
- **Dado** que el marcado de lectura falla, **cuando** ocurre, **entonces** la
  conversación sigue usable y se informa del error sin bloquear la vista.

### HU-03: Recibir cambios en vivo

- **Como** asesor
- **Quiero** que el panel se actualice sin recargar
- **Para** atender los mensajes según llegan.

**Criterios de aceptación:**

- **Dado** el panel conectado, **cuando** llega `snapshot`, **entonces** la lista
  se reemplaza con ese estado.
- **Dado** el panel conectado, **cuando** llega `message.created`, **entonces**
  el mensaje aparece una sola vez y la conversación sube al primer puesto.
- **Dado** un mensaje enviado desde el propio panel, **cuando** llega su evento
  SSE con el mismo `id`, **entonces** no se duplica.
- **Dado** `message.read`, **cuando** llega, **entonces** el contador de no
  leídos del cliente se actualiza.
- **Dado** `message.delivery_changed`, **cuando** llega, **entonces** el estado
  de entrega del mensaje se actualiza en la vista.
- **Dado** una desconexión del stream, **cuando** el navegador reconecta,
  **entonces** se aplica un nuevo `snapshot` sin perder la vista actual.

### HU-04: Responder y reintentar

- **Como** asesor
- **Quiero** responder desde el panel y reintentar si falla
- **Para** completar la atención sin salir de la aplicación.

**Criterios de aceptación:**

- **Dado** un texto válido, **cuando** se envía, **entonces** se crea por `POST`
  y aparece en la conversación al confirmarse.
- **Dado** un envío fallido, **cuando** termina la petición, **entonces** el
  borrador se conserva y se muestra el error.
- **Dado** un mensaje del asesor en `FAILED`, **cuando** se pulsa reintentar,
  **entonces** se llama a `POST .../retry` y su estado se refresca.
- **Dado** un mensaje `PENDING` o `SENT`, **cuando** se muestra, **entonces** no
  ofrece la acción de reintento.
- **Dado** un texto vacío o de más de 4096 caracteres, **cuando** se intenta
  enviar, **entonces** no se llama a la API y se indica el motivo.

### HU-05: Interfaz clara y profesional

- **Como** asesor
- **Quiero** una pantalla ordenada y legible
- **Para** trabajar cómodamente durante la jornada.

**Criterios de aceptación:**

- **Dado** un escritorio, **cuando** se abre el panel, **entonces** la lista y la
  conversación se distinguen con jerarquía clara y sin solapamientos.
- **Dado** una pantalla estrecha, **cuando** se abre, **entonces** el panel se
  adapta y permite alternar entre lista y conversación.
- **Dado** cualquier estado (carga, vacío, error), **cuando** aparece,
  **entonces** tiene un mensaje comprensible y una acción cuando procede.
- **Dado** navegación por teclado, **cuando** se recorre la interfaz,
  **entonces** el foco es visible y los botones son accesibles.
- **Dado** los textos del panel, **cuando** se leen, **entonces** no hay
  contenido de ejemplo ni marcadores de mock.

## 4. Reglas de Negocio y Casos Borde

- **Una sola fuente de verdad:** el estado del servidor manda; el panel no
  inventa contadores ni conversaciones.
- **Snapshot reemplaza la lista:** al abrir o reconectar el stream se sustituye
  por completo, no se fusiona.
- **Deduplicación por `id`:** si un mensaje llega por REST y por SSE, se muestra
  una única vez.
- **Un `EventSource` por pestaña:** se crea una vez y se cierra al destruir el
  componente.
- **Reconexión del navegador:** `EventSource` reconecta solo; el servidor manda
  un snapshot nuevo.
- **Lectura idempotente:** al abrir una conversación solo se marcan mensajes
  `CLIENT` no leídos; repetir la apertura no genera llamadas innecesarias.
- **Orden:** los mensajes se muestran por `createdAt` y, a igualdad, por `id`.
- **Límites del texto:** se recorta; no vacío; máximo 4096 caracteres.
- **Errores visibles:** un fallo de carga o envío no deja la pantalla bloqueada;
  se informa y se puede reintentar.
- **Sin datos sensibles:** los errores del backend se muestran con su mensaje
  controlado; nunca se pinta el token ni el secreto.
- **CORS:** el frontend local (`http://localhost:4200`) es el único origen
  previsto.
- **Sin mocks en la ruta de datos:** los datos de ejemplo se retiran del camino
  de producción; si se conservan fixtures, solo son para tests.

## 5. Impacto en Contratos y Datos

- **API (`specs/contracts/openapi.yaml`):** sin cambios; el panel consume la
  versión 1.3.0 ya existente.
- **Base de datos (`specs/contracts/database-schema.sql`):** sin cambios.
- **Frontend:** se sustituye la fuente de datos en `conversation-store.ts` y se
  conecta con los endpoints y el SSE; se retira `mock-conversations.ts` de la
  ruta de producción.
- **Configuración:** la URL base de la API se resuelve por entorno para el
  desarrollo local (`http://localhost:8080`).
- **Panel:** se incorporan estados de carga, vacío, error y reintento, además de
  la acción de reintento de envío para mensajes fallidos.

## 6. Estrategia de Pruebas

- Pruebas unitarias de las funciones de estado (aplicar snapshot, mensaje
  creado, leído, cambio de entrega, deduplicación y unread).
- Pruebas del almacén con servicios HTTP/SSE simulados.
- `HttpTestingController` para cada endpoint, incluidos errores 4xx/5xx.
- Doble de `EventSource` para snapshot y cada tipo de evento, más reconexión.
- Pruebas de componente para estados de carga, vacío, error y conversación.
- Prueba de que el borrador se conserva si falla el envío.
- Prueba de que no se duplica un mensaje presente en REST y SSE.
- `npm.cmd test -- --watch=false` y `npm.cmd run build` en verde al cerrar.

## 7. Riesgos

| Riesgo | Mitigación |
|---|---|
| `EventSource` difícil de probar | Encapsularlo en un servicio inyectable con doble en tests |
| Duplicados por REST + SSE | Deduplicación por `id` en el estado |
| Varias conexiones SSE | Una instancia única por pestaña, cerrada al destruir |
| Contadores desincronizados | Usar el resumen del servidor en cada evento |
| Marcar leídos en exceso | Solo `CLIENT` no leídos y operación idempotente |
| CORS bloquea el panel | Origen `http://localhost:4200` ya configurado |
| Rediseño sin criterio | Cambios de interfaz con pruebas de estados y revisión visual |
| Errores silenciosos | Estado de error visible con reintento |
