# SPEC-009: Business Bots

- **Estado:** Implementada
- **Fecha:** 2026-12-17
- **Implementada:** 2026-12-21
- **Depende de:** SPEC-006 (webhook y onboarding) y SPEC-007 (panel)
- **Habilita:** SPEC-012 (checklists, que exigen Business) y SPEC-013 (trazabilidad)
- **Referencia de alcance:** `ALCANCE.md` (R1, R7, R9, R10 y R11)

## 1. Objetivo y Contexto (Por qué)

Hasta ahora el asesor habla con el cliente a través del bot dedicado. En una
asesoría real, muchas conversaciones llegan a la cuenta Business del asesor, y
Telegram permite al bot conectarse a esa cuenta para recibir y responder en su
nombre. Sin esta integración, el asesor tendría que copiar mensajes entre su
Telegram y el panel.

Esta iteración conecta el bot con una o varias cuentas Business, incorpora sus
mensajes al panel, permite responder en nombre del asesor respetando la ventana
de 24 horas, marca lecturas y refleja borrados. También deja el estado de cada
conexión visible para que el asesor sepa cuándo puede responder.

## 2. Alcance

### Incluye (In-Scope)

- Recibir actualizaciones de conexiones Business (`business_connection`).
- Soportar **varias conexiones** Business, identificadas por su id.
- Guardar cuenta, estado habilitado/deshabilitado y permisos relevantes.
- Recibir mensajes de texto Business (`business_message`).
- Clasificar el remitente comparando `from.id` con el usuario de la conexión.
- Ignorar los mensajes que el asesor envíe desde su propia app Business: el
  asesor opera solo desde el panel.
- Crear o reutilizar el cliente por **conexión + chat del cliente**, sin mezclar
  con las conversaciones del bot dedicado.
- Responder desde el panel con `business_connection_id`, en nombre del asesor.
- Respetar la ventana de 24 horas desde el último mensaje del cliente.
- Bloquear el envío con un aviso claro si la ventana está cerrada o la conexión
  no está habilitada.
- Marcar como leídos los mensajes Business con `readBusinessMessage` cuando el
  asesor abre la conversación y la conexión lo permite.
- Reflejar los borrados notificados por Telegram sin eliminar el historial.
- Enviar bienvenida y teclado al recibir `/start` en una conversación Business.
- Mostrar el estado de las conexiones en el panel y avisar si una se deshabilita.
- Publicar por SSE los mensajes, cambios de entrega, borrados y estado de
  conexión.
- Mantener la idempotencia por `update_id` ya existente.
- Actualizar contratos y esquema de datos.
- Pruebas con el Bot API simulado, ventana de tiempo controlable y varias
  conexiones.

### No Incluye (Out-of-Scope)

- Medios en Business (documentos, fotos, voz) → SPEC-011.
- Botones inline, callbacks o deep links → SPEC-010.
- Checklists, encuestas o rich messages → SPEC-012.
- Gestión completa de permisos por API; se configuran en BotFather y se
  documentan.
- Pagos, Stars, gifts o TON.
- Grupos, canales o comunidades.
- Autenticación de asesores o datos reales.
- Recibos de entrega distintos de los que confirme Telegram.
- Ediciones y reacciones de mensajes Business → SPEC-013.
- Despliegue en AWS o Terraform.

## 3. Historias de Usuario y Flujos

### HU-01: Conectar la cuenta Business

- **Como** asesor
- **Quiero** que el bot se conecte a mi cuenta Business
- **Para** atender desde el panel los chats que llegan a mi cuenta.

**Criterios de aceptación:**

- **Dado** un aviso de conexión habilitada, **cuando** llega, **entonces** se
  guarda la conexión con su cuenta y permisos.
- **Dado** un aviso de conexión deshabilitada, **cuando** llega, **entonces** la
  conexión queda inactiva y el panel lo muestra.
- **Dado** el asesor con varias cuentas Business, **cuando** llega un mensaje,
  **entonces** se asocia a la conexión correcta por su identificador.
- **Dado** una conexión guardada, **cuando** se consulta desde el panel,
  **entonces** se ve su estado y si permite responder y leer.

### HU-02: Recibir conversaciones Business

- **Como** asesor
- **Quiero** ver en el panel los mensajes que los clientes escriben a mi cuenta Business
- **Para** atenderlos junto al resto de conversaciones.

**Criterios de aceptación:**

- **Dado** un `business_message` de texto, **cuando** se procesa, **entonces**
  se guarda como mensaje del cliente en la conversación de esa conexión.
- **Dado** un `business_message` enviado por el propio usuario Business, **cuando**
  se procesa, **entonces** se ignora y no se persiste.
- **Dado** un mensaje repetido, **cuando** Telegram lo reenvía, **entonces** no
  se duplica.
- **Dado** un chat de grupo o canal, **cuando** llega, **entonces** no se
  incorpora a una conversación privada.
- **Dado** un mensaje nuevo, **cuando** se confirma, **entonces** el panel lo
  recibe por SSE sin recargar.
- **Dado** un cliente que envía `/start` a la cuenta Business, **cuando** se
  procesa, **entonces** recibe bienvenida y teclado por la conexión Business y
  el comando no se guarda como mensaje.

### HU-03: Responder respetando la ventana

- **Como** asesor
- **Quiero** responder al cliente en nombre de mi cuenta Business
- **Para** dar continuidad a la conversación desde el panel.

**Criterios de aceptación:**

- **Dado** un cliente con un mensaje reciente y conexión habilitada, **cuando**
  el asesor responde, **entonces** el mensaje se envía con la conexión correcta
  y se guarda como `ADVISOR`.
- **Dado** más de 24 horas desde el último mensaje del cliente, **cuando** el
  asesor intenta responder, **entonces** el panel impide el envío y explica el
  motivo.
- **Dado** una conexión deshabilitada, **cuando** el asesor intenta responder,
  **entonces** se impide el envío con un aviso.
- **Dado** un envío aceptado, **cuando** Telegram lo confirma, **entonces** el
  estado de entrega se refleja en el panel.
- **Dado** un `429`, **cuando** Telegram indica `retry_after`, **entonces** se
  respeta antes de reintentar.

### HU-04: Leer y borrar

- **Como** asesor
- **Quiero** que las lecturas y los borrados se reflejen correctamente
- **Para** no perder trazabilidad ni mostrar mensajes que ya no existen.

**Criterios de aceptación:**

- **Dado** una conexión con permiso de lectura, **cuando** el asesor abre la
  conversación, **entonces** los mensajes del cliente se marcan como leídos.
- **Dado** una conexión sin permiso de lectura, **cuando** se abre, **entonces**
  los mensajes se muestran igualmente y no se intenta el recibo.
- **Dado** un error al marcar lectura, **cuando** ocurre, **entonces** no se
  bloquea la conversación y se informa.
- **Dado** un aviso de mensajes borrados, **cuando** llega, **entonces** esos
  mensajes se marcan como borrados en el historial y el panel lo refleja.

### HU-05: Estado de conexión y errores

- **Como** asesor
- **Quiero** saber si mi conexión Business funciona
- **Para** no intentar responder cuando no es posible.

**Criterios de aceptación:**

- **Dado** una conexión caída, **cuando** el panel la muestra, **entonces**
  aparece como inactiva y el compositor queda deshabilitado.
- **Dado** un webhook con secreto inválido, **cuando** llega, **entonces** se
  responde `401` sin procesar.
- **Dado** un error inesperado, **cuando** se responde, **entonces** no se
  exponen trazas, SQL ni secretos.

## 4. Reglas de Negocio y Casos Borde

- **Identidad del cliente:** clave compuesta por `business_connection_id` y
  `chat.id`; una conversación Business no se mezcla con el bot dedicado.
- **Remitente:** si `from.id` coincide con el usuario de la conexión, el
  mensaje procede del asesor y se ignora; en otro caso es del cliente.
- **Solo el panel escribe:** el asesor no debe usar su app Business para
  responder dentro de este prototipo.
- **Ventana de 24 h:** se cuenta desde el último mensaje del cliente. Caducada,
  no se envía y se explica.
- **Conexión habilitada:** si `is_enabled` es falso, no se envía.
- **Permisos:** `can_reply` es obligatorio para responder; `can_read_messages`
  solo condiciona los recibos de lectura.
- **Varias conexiones:** cada una tiene su estado y sus conversaciones; un
  usuario Business puede tener más de una.
- **Idempotencia:** por `update_id`, igual que el bot dedicado.
- **Borrados:** se marcan en el historial; el panel deja de mostrarlos como
  vigentes, pero no se borra la fila.
- **Orden:** por fecha de creación y, a igualdad, por id.
- **Límites de texto:** recorte, no vacío y máximo 4096 caracteres.
- **Secretos:** token y secreto solo por entorno; nunca en logs ni respuestas.
- **Datos sintéticos:** toda la prueba usa chats y mensajes inventados.

## 5. Impacto en Contratos y Datos

- **API (`specs/contracts/openapi.yaml`):** nuevos DTOs y endpoints para listar
  el estado de las conexiones Business; los endpoints de mensajes admiten
  conversaciones Business. Nuevos eventos SSE para mensajes, borrados y estado
  de conexión.
- **Base de datos (`specs/contracts/database-schema.sql`):**
  - Tabla de conexiones Business (id, usuario, estado, permisos, fechas).
  - Distinción de canal y conexión en clientes/conversaciones.
  - Marca de borrado en mensajes.
  - Migración Flyway aditiva.
- **Backend:** nuevos manejadores de updates Business, servicio de conexiones,
  envío Business, control de la ventana de 24 h y recibos de lectura.
- **Frontend:** estado de conexión, aviso de ventana cerrada y marca visual de
  mensajes borrados.
- **Documentación:** alta de la cuenta Business y Secretary Mode en BotFather.

## 6. Estrategia de Pruebas

- Clasificación de remitente con `from.id` igual y distinto al usuario Business.
- Alta, actualización y deshabilitación de varias conexiones.
- Recepción de texto Business y deduplicación por `update_id`.
- Aislamiento entre conexiones y entre Business y bot dedicado.
- Ventana de 24 h: justo dentro, justo fuera y con reloj controlado.
- Conexión deshabilitada: no se envía.
- Recibos de lectura con y sin permiso; error sin bloqueo.
- Borrados reflejados sin eliminar historial.
- `429` con `retry_after` y agotamiento de intentos.
- SSE de mensaje, entrega, borrado y conexión.
- Suite backend y frontend completas; build del frontend.

## 7. Riesgos

| Riesgo | Mitigación |
|---|---|
| Confundir cliente y asesor | Comparar `from.id` con el usuario de la conexión y probarlo |
| Mezclar conversaciones de canales distintos | Clave conexión + chat y pruebas de aislamiento |
| Ventana de 24 h mal calculada | Reloj controlable en tests y usar el último mensaje del cliente |
| Conexión deshabilitada sin aviso | Estado visible y compositor deshabilitado |
| Borrados destructivos | Marca de borrado, nunca `DELETE` del historial |
| Permisos insuficientes | Comprobar `can_reply`/`can_read_messages` y degradar |
| Varias conexiones inconsistentes | Una fila por conexión y pruebas con al menos dos |
| Secretos en logs | Registrar solo tipos de excepción |
| Complejidad Business | Spec aislada y Bot API simulada en tests |
