# SPEC-003: Persistencia PostgreSQL

- **Estado:** Implementada
- **Fecha:** 2026-11-27

## 1. Objetivo y Contexto (Por qué)
El panel necesita dejar de depender exclusivamente de datos sintéticos en memoria. Esta iteración introduce la persistencia local con PostgreSQL y prepara el backend Spring Boot para almacenar clientes y mensajes, de modo que las siguientes specs puedan integrar webhook y SSE sobre una base de datos real.

## 2. Alcance
### Incluye (In-Scope)
- PostgreSQL local mediante Docker Compose con volumen persistente.
- Credenciales por variables de entorno (`.env` local no versionado y `.env.example` como plantilla).
- Backend Spring Boot con Java 21, Maven Wrapper, Spring Web, Data JPA, Flyway, PostgreSQL y Actuator.
- Migración Flyway con el esquema `clients` y `messages`.
- Entidades JPA, enums de remitente y estado de entrega, repositorios y servicios de negocio.
- Pruebas de integración de servicios y persistencia contra PostgreSQL.
- `spring.jpa.hibernate.ddl-auto=validate`: el esquema lo controla Flyway.

### No Incluye (Out-of-Scope)
- Endpoints REST o SSE.
- Webhook de Telegram.
- Integración con Angular.
- IA, grupos, archivos o datos reales.

## 3. Historias de Usuario y Flujos
### HU-01: Persistir clientes y mensajes
- **Como** asesor
- **Quiero** que los clientes y mensajes se guarden en PostgreSQL
- **Para** conservarlos entre reinicios y preparar la integración real.

**Criterios de Aceptación:**
- **Dado** un cliente nuevo con `telegram_chat_id` único, **cuando** se crea, **entonces** se persiste con identificador UUID y marcas de tiempo.
- **Dado** un `telegram_chat_id` ya existente, **cuando** se intenta crear otro cliente, **entonces** la operación falla de forma explícita.
- **Dado** un mensaje del cliente, **cuando** se registra, **entonces** se guarda como `CLIENT`, estado `DELIVERED` y no leído por el asesor.
- **Dado** un mensaje del asesor, **cuando** se registra, **entonces** se guarda como `ADVISOR` y estado `PENDING`.
- **Dado** un mensaje, **cuando** se marca como leído por su destinatario, **entonces** se actualizan el flag, el estado `READ` y `read_at`.
- **Dado** un cliente, **cuando** se consulta su conversación, **entonces** los mensajes se devuelven en orden cronológico determinista.

## 4. Reglas de Negocio y Casos Borde
- `telegram_chat_id` es único.
- El contenido de un mensaje no puede ser nulo ni estar compuesto solo por espacios.
- El nombre del cliente no puede estar vacío.
- Los enums de PostgreSQL son `message_sender` y `message_delivery_status`.
- `read_at` solo puede existir cuando el estado es `READ`.
- Las lecturas de asesor y cliente son independientes (`read_by_advisor` y `read_by_client`).
- Ninguna contraseña se versiona; se lee de `.env`/variables de entorno.

## 5. Impacto en Contratos y Datos
- **API (`openapi.yaml`):** Sin cambios; no se exponen endpoints en esta iteración.
- **Base de datos (`database-schema.sql`):** Es la fuente de verdad del esquema; la migración `V1__initial_schema.sql` lo replica.
- **Backend:** Nuevo módulo Maven en `backend/` con dominio, repositorios y servicios.

## 6. Pruebas
- `contextLoads` valida que Spring arranca, conecta a PostgreSQL y aplica Flyway.
- `ClientServiceTest`: creación, normalización, duplicados, validaciones y cliente inexistente.
- `MessageServiceTest`: registro de mensajes, orden de conversación, marcado de lectura, contadores y validaciones.
- Verificación final con `mvn clean verify` y comprobación del contenedor PostgreSQL.
