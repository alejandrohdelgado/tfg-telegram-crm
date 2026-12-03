# PLAN-003: Persistencia PostgreSQL

- **Estado:** Implementada
- **Spec asociada:** `specs/features/003-persistencia-postgresql/spec.md`

## 1. Diseño Técnico

### Alcance de esta iteración
- Levantar PostgreSQL local con Docker Compose.
- Crear el backend Spring Boot con Maven Wrapper.
- Versionar el esquema con Flyway y validarlo con Hibernate.
- Implementar entidades, repositorios y servicios sin endpoints HTTP.

### Diseño propuesto
- `compose.yaml` define `postgres:18`, healthcheck y volumen `postgres_data`.
- `.env` (no versionado) aporta `POSTGRES_*`; `.env.example` documenta la plantilla.
- `application.properties` importa `../.env` de forma opcional y resuelve la contraseña desde variables de entorno.
- `spring.jpa.hibernate.ddl-auto=validate` evita que Hibernate modifique el esquema.
- Flyway aplica `db/migration/V1__initial_schema.sql`.
- Dominio: `Client`, `Message`, `MessageSender`, `MessageDeliveryStatus`.
- Repositorios Spring Data con consultas por cliente, remitente y lectura.
- Servicios `ClientService` y `MessageService` con validaciones y transacciones.
- Pruebas de integración con `@SpringBootTest` y `@Transactional` para revertir cambios.

### Estrategia de pruebas
- Aplicar TDD a la lógica de servicios.
- Verificar la validación del esquema con Hibernate.
- Ejecutar la suite Maven al completar cada tarea y `mvn clean verify` al final.

## 2. Checklist de Tareas Atómicas

- [x] **T01 — Docker Compose:** PostgreSQL 18 con volumen persistente, healthcheck y variables de entorno; contenedor healthy.
- [x] **T02 — Backend Spring Boot:** Maven Wrapper, dependencias, clase principal, configuración y `contextLoads`.
- [x] **T03 — Migración Flyway:** esquema `clients` y `messages`, enums, constraints e índices.
- [x] **T04 — Entidades JPA:** mapeo de clientes, mensajes, enums y relaciones.
- [x] **T05 — Repositorios JPA:** consultas por cliente, remitente y estado de lectura.
- [x] **T06 — Servicios:** creación de clientes, registro de mensajes, marcado de lectura y contadores.
- [x] **T07 — Pruebas de persistencia:** pruebas de servicios contra PostgreSQL real.
- [x] **T08 — Verificación final:** `mvn clean verify`, contenedor healthy y esquema aplicado.
