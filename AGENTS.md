# Contexto del Proyecto: Pre-Proyecto TFG (Investigación Telegram)

## Resumen
- **Objetivo:** Proyecto de investigación para evaluar funciones, arquitectura, viabilidad y límites de Telegram Bot API como canal conversacional para un futuro CRM de asesorías (fiscal, laboral y contable).
- **Alcance actual:** Panel web externo para un asesor. El cliente envía mensajes privados de texto al bot de prueba; el bot responde con una confirmación fija y el asesor recibe los mensajes en el panel. Solo datos sintéticos; sin IA, grupos ni archivos.

## Stack Tecnológico
- **Backend:** Java + Spring Boot.
- **Frontend:** Angular + TypeScript.
- **Persistencia:** PostgreSQL local para los mensajes de prueba.
- **Integración:** Telegram Bot API mediante webhook HTTPS.
- **Actualización del panel:** SSE desde Spring Boot hacia Angular.
- **Túnel HTTPS local:** ngrok para exponer el webhook de Spring Boot durante las pruebas.

## Comandos Frecuentes
- **Compilar / Build:** Desde `frontend/`: `fnm exec --using=24.15.0 npm.cmd run build`
- **Ejecutar tests:** Desde `frontend/`: `fnm exec --using=24.15.0 npm.cmd test -- --watch=false`

## Mapa del Repositorio
- `specs/contracts/` — Contratos de API (`openapi.yaml`) y esquema de datos (`database-schema.sql`).
- `specs/features/` — Especificaciones (`spec.md`) y planes (`plan.md`) de cada iteración.
- `MEMORY.md` — Hallazgos de la investigación, decisiones técnicas y estado vivo.

## Reglas de Implementación por Plan
- Antes de modificar cualquier fichero, mostrar el código o diff exacto que se va a aplicar.
- Explicar cada fichero afectado: qué cambia y por qué.
- Mostrar también los tests nuevos o modificados cuando la tarea los tenga.
- Esperar aprobación explícita antes de aplicar cada bloque.
- Dividir bloques grandes en partes aproximadas de 50 líneas y aprobar una por una.
- No marcar una tarea como completada hasta ejecutar las verificaciones correspondientes.

## Reglas Locales
1. Las reglas globales, agentes (`Ask`, `Review`) y comandos (`/spec`, `/plan`, `/implement`, `/tdd`, `/quick`, `/review`) residen en `~/.config/opencode/`.
2. Prohibido usar datos reales de clientes o hardcodear el token del bot de Telegram (usar siempre variables de entorno).
3. **Un commit por spec:** al cerrar cada spec (después de `/review` y con tests en verde), hacer un commit propio que incluya solo los cambios de esa spec. Formato del mensaje: `feat: cierra SPEC-00X <título breve>`. No mezclar varias specs en un mismo commit.
