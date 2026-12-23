# SPEC-010: UX conversacional

- **Estado:** Implementada
- **Fecha:** 2026-12-22
- **Implementada:** 2026-12-23
- **Depende de:** SPEC-006 (webhook y onboarding), SPEC-007 (panel) y SPEC-009 (Business)
- **Habilita:** SPEC-011 (medios) y SPEC-012 (estructurados)

## 1. Objetivo y Contexto (Por qué)

El cliente ya puede escribir texto y el asesor responder, pero la conversación
sigue siendo plana: no hay menús, el enlace de inicio no identifica a nadie, el
asesor no sabe si el cliente está esperando y el teléfono de contacto no se
recoge. Eso hace que el canal se sienta como un chat genérico y no como la
entrada a una asesoría.

Esta iteración mejora la experiencia conversacional con botones inline y
callbacks, deep links que vinculan al cliente con su origen, indicador de
escritura hacia el cliente y petición de contacto en el onboarding. Todo debe
funcionar tanto en el bot dedicado como en Business cuando la ventana lo permita.

## 2. Alcance

### Incluye (In-Scope)

- Teclado inline en la bienvenida y en el menú del bot.
- Acciones de callback informativas con datos cortos y estables.
- Respuesta al callback (`answerCallbackQuery`) y confirmación al cliente.
- Registro de la pulsación en la conversación y aviso al panel por SSE.
- Deep links `/start <payload>` para vincular al cliente con un origen.
- Validación y almacenamiento del origen del alta.
- Endpoint del panel para notificar que el asesor está escribiendo.
- Envío de `sendChatAction("typing")` al chat del cliente, con límite de
  frecuencia.
- Botón `request_contact` en el onboarding y almacenamiento del teléfono.
- Registro del menú de comandos (`setMyCommands`) con `/start` y menú.
- Funcionamiento en bot dedicado y en Business sujeto a `canReply`.
- Contrato y migración de datos si hacen falta columnas nuevas.
- Pruebas de callbacks, deep links, typing, contacto y duplicados.

### No Incluye (Out-of-Scope)

- Grupos, canales o comunidades.
- Medios, documentos, voz o álbumes → SPEC-011.
- Encuestas, checklists o rich messages → SPEC-012.
- Edición, borrado y reacciones → SPEC-013.
- Mini App → SPEC-014.
- IA que decida respuestas o clasifique documentos.
- Streaming de borradores o mensajes en tiempo real del asesor.
- Pagos, Stars o gifts.
- Autenticación de asesores.
- Nuevas cuentas Business o cambios de permisos.

## 3. Historias de Usuario y Flujos

### HU-01: Usar un menú con botones

- **Como** cliente
- **Quiero** pulsar opciones en lugar de escribirlo todo
- **Para** llegar antes a lo que necesito.

**Criterios de aceptación:**

- **Dado** un cliente que inicia el chat, **cuando** recibe la bienvenida,
  **entonces** ve el teclado inline con las opciones del menú.
- **Dado** un cliente que pulsa una opción, **cuando** Telegram envía el
  callback, **entonces** recibe una respuesta informativa y el callback se
  confirma para quitar el indicador de carga.
- **Dado** ese callback, **cuando** se procesa, **entonces** el asesor lo ve en
  la conversación y se avisa por SSE.
- **Dado** un callback con datos desconocidos, **cuando** llega, **entonces** se
  responde con un aviso genérico y no se ejecuta nada.
- **Dado** el mismo callback entregado dos veces, **cuando** se procesa,
  **entonces** no se duplica.

### HU-02: Llegar al bot desde un origen concreto

- **Como** asesor
- **Quiero** que el enlace de inicio identifique el origen del cliente
- **Para** saber de qué campaña o expediente viene.

**Criterios de aceptación:**

- **Dado** un enlace `?start=<payload>`, **cuando** el usuario inicia el chat,
  **entonces** el payload válido se guarda como origen del cliente.
- **Dado** un payload vacío, **cuando** se inicia, **entonces** el alta funciona
  sin origen.
- **Dado** un payload con caracteres o longitud no permitidos, **cuando** se
  inicia, **entonces** se descarta y se registra como inválido sin romper el
  alta.
- **Dado** un cliente ya existente que vuelve con otro payload, **cuando**
  inicia, **entonces** no se duplica el cliente y se conserva el origen
  registrado o se actualiza según la regla acordada en el plan.

### HU-03: Ver que el asesor está escribiendo

- **Como** cliente
- **Quiero** ver “escribiendo…” cuando el asesor redacta
- **Para** saber que hay alguien al otro lado.

**Criterios de aceptación:**

- **Dado** el asesor escribiendo en el panel, **cuando** se notifica, **entonces**
  el cliente recibe la acción de escritura.
- **Dado** varias pulsaciones seguidas, **cuando** se notifican, **entonces** no
  se envía una acción por cada tecla; se limita la frecuencia.
- **Dado** una conversación Business sin ventana de respuesta, **cuando** el
  asesor escribe, **entonces** no se intenta enviar la acción.
- **Dado** un fallo al enviar la acción, **cuando** ocurre, **entonces** no se
  interrumpe la escritura del asesor.

### HU-04: Compartir el contacto en el onboarding

- **Como** asesor
- **Quiero** recibir el teléfono del cliente
- **Para** poder contactarle fuera del chat si hace falta.

**Criterios de aceptación:**

- **Dado** un cliente nuevo, **cuando** recibe la bienvenida, **entonces** se le
  ofrece compartir su contacto.
- **Dado** el cliente que comparte su propio contacto, **cuando** llega,
  **entonces** se guarda el teléfono asociado a su ficha.
- **Dado** un contacto que no coincide con el usuario que lo envía, **cuando**
  llega, **entonces** se rechaza por posible suplantación.
- **Dado** que comparte el contacto dos veces, **cuando** llega, **entonces** no
  duplica la ficha ni genera un mensaje duplicado.

### HU-05: Menú de comandos

- **Como** cliente
- **Quiero** ver los comandos disponibles
- **Para** saber cómo moverme.

**Criterios de aceptación:**

- **Dado** el bot configurado, **cuando** se consulta su menú, **entonces**
  muestra `/start` y el comando de menú.
- **Dado** un comando desconocido, **cuando** se envía, **entonces** recibe la
  bienvenida o un aviso de ayuda, sin error interno.

## 4. Reglas de Negocio y Casos Borde

- **Callback data** corto, estable y validado contra un catálogo conocido; nunca
  se interpreta como código o consulta.
- **Callback saludable:** siempre se responde a Telegram; si la acción falla, se
  responde un aviso y se registra el error.
- **Deep link:** payload máximo 64 caracteres y solo `A-Z a-z 0-9 _ -`; el resto
  se descarta.
- **Origen:** se guarda como dato de contexto, no como identificador de
  seguridad; el cliente no se autentica con el payload.
- **Typing:** máximo una acción cada ~4 segundos por conversación; se ignora si
  no se puede responder en Business.
- **Contacto:** solo se acepta si `contact.user_id` coincide con el remitente;
  el teléfono se normaliza y no se muestra en logs.
- **Datos personales:** teléfono y payload son datos sintéticos en el prototipo.
- **Idempotencia:** por `update_id` para mensajes, callbacks y contacto.
- **Business:** callbacks, typing y solicitud de contacto respetan la conexión y
  la ventana de 24 h.
- **Sin grupos:** los callbacks de grupo se ignoran.
- **SSE:** callbacks y cambios de contacto actualizan el panel sin recargar.
- **Errores:** sin trazas, SQL ni secretos en respuestas.

## 5. Impacto en Contratos y Datos

- **API (`specs/contracts/openapi.yaml`):**
  - Documentar los tipos de update `callback_query` y la acción de escritura.
  - Endpoint del panel para notificar typing.
  - Campos nuevos en el resumen/mensaje si se exponen origen o contacto.
  - Eventos SSE para callback y contacto si aplica.
- **Base de datos (`specs/contracts/database-schema.sql`):**
  - Columna de origen del alta en clientes.
  - Columna de teléfono de contacto (o tabla de contactos).
  - Migración Flyway aditiva.
- **Backend:** manejador de callbacks, servicio de menú, deep link en onboarding,
  acción de escritura y recepción de contacto.
- **Frontend:** botón de menú con opciones, indicador de escritura en el
  compositor y visualización del origen/contacto.
- **Documentación:** menú de comandos y comportamiento de los botones.

## 6. Estrategia de Pruebas

- Callback válido: respuesta al cliente, registro y SSE.
- Callback desconocido o repetido: respuesta controlada y sin duplicados.
- Deep link válido, vacío, inválido y cliente existente.
- Typing: se envía, se limita por frecuencia y se omite en Business sin ventana.
- Contacto propio: se guarda; contacto ajeno: se rechaza.
- Menú de comandos registrado.
- Webhook con secreto inválido sigue en `401`.
- Suite backend, suite frontend y build.

## 7. Riesgos

| Riesgo | Mitigación |
|---|---|
| Callback data manipulada | Catálogo cerrado y validación |
| Botones obsoletos tras cambiar el menú | Códigos estables y aviso genérico |
| Deep link usado para suplantar | Es contexto, no autenticación |
| Spam de typing | Límite de frecuencia |
| Typing en Business sin ventana | Comprobar `canReply` |
| Contacto falso | Comparar `contact.user_id` con el remitente |
| Datos personales en logs | No registrar teléfono ni payload |
| Callback sin responder y spinner eterno | Responder siempre a Telegram |
