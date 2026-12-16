# SPEC-006: Webhook y bienvenida de Telegram

- **Estado:** Implementada
- **Fecha:** 2026-12-03
- **Implementada:** 2026-12-16
- **Depende de:** SPEC-003 (persistencia), SPEC-004 (API REST) y SPEC-005 (SSE)
- **Habilita:** SPEC-007 (frontend conectado); prepara SPEC-009 (Business Bots)

## 1. Objetivo y Contexto (Por qué)

Hasta ahora, el backend puede gestionar conversaciones, pero los mensajes se incorporan mediante llamadas manuales. Esta spec conecta el bot de Telegram con el sistema para que los mensajes privados de texto de los clientes lleguen al asesor sin intervención manual.

El cliente recibirá una bienvenida fija y genérica, podrá iniciar la conversación con respuestas sencillas y recibirá una confirmación cuando escriba. El asesor podrá responder desde el sistema y, si Telegram no acepta el envío tras varios intentos automáticos, podrá solicitar un nuevo ciclo de intentos.

## 2. Alcance

### Incluye (In-Scope)

- Recibir actualizaciones de Telegram y procesar mensajes de chats privados.
- Validar que las actualizaciones provienen del webhook configurado.
- Evitar procesar dos veces la misma actualización.
- Crear el cliente al recibir su primer contacto, sea `/start` o un mensaje de texto normal.
- Enviar bienvenida fija y teclado de respuestas al primer contacto.
- Reenviar la bienvenida y el teclado cuando un cliente existente vuelva a enviar `/start`.
- No enviar la bienvenida en cada mensaje normal posterior.
- Guardar los mensajes de texto del cliente y mostrarlos al asesor en el panel.
- Responder a los mensajes de texto del cliente con una confirmación fija.
- Incluir las opciones «Tengo una consulta» y «Quiero hablar con el asesor»; al pulsarlas, se procesan como mensajes normales del cliente.
- Dar una respuesta fija cuando el cliente envíe un tipo de mensaje todavía no soportado, sin guardarlo como mensaje de texto.
- Enviar a Telegram los mensajes escritos por el asesor desde el sistema.
- Ante un fallo de envío, conservar el mensaje, permitir hasta cinco intentos automáticos y marcarlo como fallido al agotarlos.
- Permitir que el asesor solicite un nuevo ciclo de hasta cinco intentos para un mensaje fallido.
- Registrar los comandos disponibles del bot.
- Actualizar los contratos y la documentación del proyecto para reflejar el webhook, los reintentos y los cambios de datos necesarios.

### No Incluye (Out-of-Scope)

- Conexiones Telegram Business, permisos Business y respuestas en nombre de la cuenta del asesor; corresponden a SPEC-009.
- Documentos, fotos, voz u otros medios.
- Botones inline, callbacks y deep links; corresponden a SPEC-010.
- Recibos de lectura, ediciones, borrados, reacciones, encuestas, quizzes y checklists.
- Autenticación del asesor o uso de datos reales de clientes.
- El botón visual del panel para solicitar el reintento; se implementará al conectar el frontend en SPEC-007. Esta spec define la acción que deberá invocar.
- Registro automático del webhook cuando cambie la dirección de ngrok; el registro se documentará para realizarse manualmente.

## 3. Historias de Usuario y Flujos

### HU-01: Recibir mensajes privados de texto

- **Como** cliente
- **Quiero** escribir al bot desde un chat privado
- **Para** que mi mensaje llegue al asesor sin tener que contactar por otro canal.

**Criterios de aceptación:**

- **Dado** un primer mensaje de texto, **cuando** llega al sistema, **entonces** se registra al cliente si es nuevo, se guarda el mensaje y el asesor puede verlo en el panel.
- **Dado** un mensaje de texto válido, **cuando** se procesa, **entonces** el cliente recibe la confirmación fija.
- **Dado** un mensaje que ya se procesó, **cuando** Telegram lo vuelve a entregar, **entonces** no se duplica el cliente ni el mensaje.
- **Dado** un mensaje de un grupo o canal, **cuando** llega al webhook, **entonces** no se incorpora a una conversación privada.

### HU-02: Recibir la bienvenida y usar las respuestas rápidas

- **Como** cliente
- **Quiero** recibir una bienvenida y opciones sencillas para iniciar la conversación
- **Para** saber cómo contactar con el asesor.

**Criterios de aceptación:**

- **Dado** un cliente nuevo, **cuando** inicia con `/start` o escribe su primer mensaje normal, **entonces** recibe la bienvenida fija y el teclado de respuestas.
- **Dado** un cliente existente, **cuando** vuelve a enviar `/start`, **entonces** recibe de nuevo la bienvenida y el teclado, sin crear otro cliente.
- **Dado** un cliente que ya inició la conversación, **cuando** envía otro mensaje normal, **entonces** recibe la confirmación fija, no una nueva bienvenida.
- **Dado** que el cliente pulsa «Tengo una consulta» o «Quiero hablar con el asesor», **cuando** Telegram envía el texto del botón, **entonces** se procesa como un mensaje normal del cliente.

### HU-03: Responder al cliente desde el sistema

- **Como** asesor
- **Quiero** responder a un mensaje desde el sistema
- **Para** que mi respuesta llegue al chat privado del cliente.

**Criterios de aceptación:**

- **Dado** un mensaje del asesor para un cliente, **cuando** se acepta, **entonces** queda guardado en la conversación e intenta enviarse a Telegram.
- **Dado** que Telegram acepta el envío, **cuando** termina el intento, **entonces** el mensaje aparece como enviado.
- **Dado** un fallo de envío, **cuando** quedan intentos automáticos, **entonces** el sistema vuelve a intentarlo sin crear otro mensaje de conversación.
- **Dado** que se agotan los cinco intentos automáticos, **cuando** el envío sigue fallando, **entonces** el mensaje queda marcado como fallido y el asesor puede solicitar otro ciclo de hasta cinco intentos.
- **Dado** un mensaje fallido, **cuando** el asesor solicita el reintento, **entonces** el sistema vuelve a intentar enviar ese mismo mensaje; si se agotan los nuevos intentos, queda fallido.

### HU-04: Manejar mensajes y errores no compatibles

- **Como** cliente
- **Quiero** recibir una respuesta clara cuando envío algo que el bot todavía no admite
- **Para** saber que el sistema recibió mi contacto.

**Criterios de aceptación:**

- **Dado** un mensaje que no es de texto, **cuando** se procesa, **entonces** el cliente recibe la respuesta fija de tipo no soportado y ese contenido no se guarda como mensaje de texto.
- **Dado** un mensaje de texto vacío o demasiado largo, **cuando** se procesa, **entonces** no se guarda un mensaje inválido y el sistema devuelve una respuesta controlada.
- **Dado** que la solicitud no supera la validación del webhook, **cuando** llega al sistema, **entonces** no se procesa ni altera conversaciones.

## 4. Reglas de Negocio y Casos Borde

- Solo se gestionan chats privados; grupos y canales quedan fuera de alcance.
- Un cliente se identifica por su chat de Telegram. Un contacto nuevo crea un solo cliente aunque Telegram reenvíe la misma actualización.
- Un primer contacto puede ser `/start` o un mensaje de texto normal.
- La bienvenida es fija y genérica: no revela datos internos ni información de otros clientes.
- La bienvenida se envía en el primer contacto y en cada `/start` posterior; no se repite en cada mensaje normal.
- La confirmación fija se envía después de procesar un mensaje de texto normal.
- Los textos de los botones son mensajes normales y siguen el mismo flujo de persistencia que cualquier otro mensaje del cliente.
- Los mensajes salientes conservan un único registro aunque haya varios intentos de envío.
- Cada ciclo de envío tiene un máximo de cinco intentos. Un reintento manual comienza un nuevo ciclo con ese mismo límite.
- Cuando un envío termina correctamente, el mensaje se considera enviado. Si se agotan los intentos sin éxito, queda fallido.
- Un reintento no debe crear una segunda respuesta del asesor en la conversación.
- Los nombres incompletos de Telegram se resuelven usando los datos disponibles del perfil o un nombre de respaldo.
- Los secretos del bot y la validación del webhook no se exponen en respuestas ni registros visibles al cliente.
- Los mensajes entrantes y las respuestas del bot se limitan a datos sintéticos durante el prototipo.

## 5. Impacto en Contratos y Datos

- **API (`specs/contracts/openapi.yaml`):** documentar la recepción de actualizaciones y la acción para solicitar un nuevo ciclo de reintentos de un mensaje fallido. Reflejar los estados de envío y sus resultados.
- **Base de datos (`specs/contracts/database-schema.sql`):** documentar los datos necesarios para reconocer actualizaciones ya procesadas y gestionar los intentos de envío.
- **Panel:** SPEC-007 deberá mostrar el estado de envío y ofrecer al asesor el botón de reintento cuando un mensaje esté fallido.
- **Configuración:** las credenciales y el secreto del webhook se proporcionan mediante variables de entorno; el webhook se registra manualmente y se documenta cómo renovarlo cuando cambie la URL de ngrok.

**Nota de alcance:** la spec ya puede revisarse como borrador funcional. La política exacta de espera entre intentos y el texto literal de bienvenida, confirmación y respuesta para mensajes no compatibles pueden concretarse en el plan, sin cambiar las decisiones de comportamiento anteriores.
