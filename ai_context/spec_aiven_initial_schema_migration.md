# Aiven Initial Schema Migration Specification

## Feature

Switch LawConnect 2.0 from the current Neon PostgreSQL database to a fresh Aiven PostgreSQL database and replace the historical Flyway migration sequence with one consolidated initial schema migration.

## Goals

- Keep `spring.jpa.hibernate.ddl-auto=validate`.
- Start the Aiven database from an empty schema with no Neon data migration.
- Replace the current baseline-plus-repair migration history with one real initial schema migration.
- Fold the UUID/string id changes from `V2__uuid_migration.sql` into the initial table definitions.
- Fold the chat/profile indexes from `V3__add_chat_inbox_indexes.sql` into the initial migration.
- Preserve the current PostgreSQL engine, PostgreSQL dialect, PostgreSQL JDBC driver, Flyway PostgreSQL module, and PostgreSQL-specific chat inbox query.
- Make local validation happen against Aiven before changing Render environment variables.

## Non-Goals

- No data migration from Neon to Aiven.
- No switch from PostgreSQL to MySQL or another database engine.
- No behavior changes to authentication, profiles, representation requests, cases, updates, uploads, or chat.
- No refactor of repositories, services, DTOs, controllers, or frontend API usage.
- No production cutover before local startup and validation succeed against Aiven.

## Current State

The backend currently uses Spring Boot, Spring Data JPA, Flyway, and PostgreSQL:

- `server/src/main/resources/application.yaml` has Flyway enabled and keeps Hibernate at `ddl-auto: validate`.
- `server/pom.xml` includes the PostgreSQL JDBC driver and `flyway-database-postgresql`.
- `ChatMessageRepository.findInboxItems` uses PostgreSQL `DISTINCT ON`, so the database engine must remain PostgreSQL for this change.
- Current Flyway migrations are:
  - `V1__baseline.sql`: no-op baseline marker with `SELECT 1`.
  - `V2__uuid_migration.sql`: mutates an already-existing JPA-created schema from old id columns into string UUID-style ids.
  - `V3__add_chat_inbox_indexes.sql`: adds chat inbox and profile lookup indexes.

This history only works when the initial tables already exist. It is not suitable for a brand-new empty database because `V2__uuid_migration.sql` alters tables that will not exist.

## Data Model Requirements

The consolidated migration must create the full current schema expected by the JPA entities.

### Tables

- `users`
- `advocate_profiles`
- `client_profiles`
- `representation_requests`
- `legal_cases`
- `case_updates`
- `case_update_documents`
- `chat_messages`
- `refresh_tokens`
- `password_reset_tokens`
- `blacklisted_tokens`

### Identifier Strategy

- Most entity ids are Java-generated `String` UUID values, not database-generated UUID columns.
- The initial migration should create those ids as `varchar(255)` primary keys.
- `blacklisted_tokens.id` should remain database-generated because the entity uses `@GeneratedValue(strategy = GenerationType.IDENTITY)` with `Long`.
- `CREATE EXTENSION pgcrypto` is not required for current id generation because ids are generated in Java. Avoiding it also avoids requiring extension permissions on Aiven.

### Important Columns

The migration must match Hibernate's physical naming strategy and explicit `@Column` names:

- `users`: `id`, `username`, `password`, `email`, `phone`, `first_name`, `last_name`, `password_changed_at`, `role`
- `advocate_profiles`: `id`, `user_id`, `gender`, `category`, `law_firm`, `county`, `address`, `postal_address`, `experience`, `bio`, `profile_picture`, `practicing_certificate`
- `client_profiles`: `id`, `user_id`, `gender`, `county`, `address`, `postal_address`, `profile_picture`
- `representation_requests`: `id`, `client_id`, `advocate_id`, `first_name`, `last_name`, `client_role`, `case_description`, `status`, `requested_at`
- `legal_cases`: `id`, `advocate_id`, `client_id`, `case_name`, `case_number`, `client_role`, `case_description`, `status`, `date_launched`
- `case_updates`: `id`, `case_id`, `title`, `description`, `created_at`
- `case_update_documents`: `id`, `case_update_id`, `document_url`, `document_name`
- `chat_messages`: `id`, `conversation_id`, `sender_id`, `receiver_id`, `content`, `sent_at`, `is_read`
- `refresh_tokens`: `id`, `token`, `user_id`, `created_at`, `expires_at`, `revoked`, `revoked_at`
- `password_reset_tokens`: `id`, `token_hash`, `expires_at`, `used_at`, `created_at`, `request_ip`, `user_id`
- `blacklisted_tokens`: `id`, `token`, `expires_at`

### Constraints

The initial migration should define current constraints directly:

- Primary keys for every table.
- Unique constraints for:
  - `users.username`
  - `users.email`
  - `users.phone`
  - `legal_cases.case_number`
  - `refresh_tokens.token`
  - `password_reset_tokens.token_hash`
  - `blacklisted_tokens.token`
- Foreign keys for:
  - `advocate_profiles.user_id -> users.id`
  - `client_profiles.user_id -> users.id`
  - `representation_requests.client_id -> users.id`
  - `representation_requests.advocate_id -> users.id`
  - `legal_cases.advocate_id -> users.id`
  - `legal_cases.client_id -> users.id`
  - `case_updates.case_id -> legal_cases.id`
  - `case_update_documents.case_update_id -> case_updates.id`
  - `chat_messages.sender_id -> users.id`
  - `chat_messages.receiver_id -> users.id`
  - `refresh_tokens.user_id -> users.id`
  - `password_reset_tokens.user_id -> users.id`
- Required/not-null columns must follow the entity annotations.
- Text-heavy fields with `columnDefinition = "TEXT"` should be `text`.

### Indexes

The initial migration must include:

- Entity-declared chat indexes:
  - `idx_conversation_id` on `chat_messages(conversation_id)`
  - `idx_sender_id` on `chat_messages(sender_id)`
  - `idx_receiver_id` on `chat_messages(receiver_id)`
- Existing `V3` performance indexes:
  - `idx_chat_messages_conversation_sent_at_id` on `chat_messages(conversation_id, sent_at DESC, id DESC)`
  - `idx_chat_messages_sender_sent_at` on `chat_messages(sender_id, sent_at DESC)`
  - `idx_chat_messages_receiver_sent_at` on `chat_messages(receiver_id, sent_at DESC)`
  - `idx_chat_messages_unread_receiver_conversation` on `chat_messages(receiver_id, conversation_id)` with `WHERE is_read = false`
  - `idx_advocate_profiles_user_id` on `advocate_profiles(user_id)`
  - `idx_client_profiles_user_id` on `client_profiles(user_id)`

Additional simple foreign-key indexes may be added where useful, but they should be deliberate and named.

## API Contracts

No API contract changes are intended.

Existing endpoints must continue to see the same entity and column shape after Flyway creates the schema:

- `/users/*`
- `/profile/*`
- `/representation-requests/*`
- `/cases/*`
- `/chat/*`
- STOMP `/ws`

## UI/UX Changes

No frontend UI changes are intended.

## Implementation Plan

1. Create a consolidated PostgreSQL initial migration.
   - Replace the current migration history with a single file such as `V1__initial_schema.sql`.
   - The file should create all tables, constraints, and indexes directly.
   - Do not keep the historical no-op baseline and alter-table UUID repair migration for the fresh Aiven path.

2. Keep runtime configuration engine-compatible.
   - Keep `ddl-auto: validate`.
   - Keep `PostgreSQLDialect`.
   - Keep PostgreSQL JDBC and Flyway PostgreSQL dependencies.
   - Do not change repository SQL for this Aiven PostgreSQL switch.

3. Update documentation references that currently say Neon when appropriate.
   - `.env.docker.example` and `DOCKER.md` currently describe Neon-specific database setup.
   - These can be changed to refer to an external PostgreSQL database or Aiven PostgreSQL so future setup is not misleading.

4. Test locally against the new Aiven PostgreSQL database.
   - Update local backend environment variables to use Aiven connection details.
   - In practice this likely means updating `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD`, not only the URL.
   - Start the backend locally.
   - Flyway should apply only the new initial migration.
   - Hibernate validation should pass immediately after Flyway completes.

5. Verify application behavior on the fresh database.
   - Register a client and advocate.
   - Log in and refresh tokens.
   - Create/update profiles.
   - Submit and accept/reject a representation request.
   - Create a case and case update.
   - Send a chat message and load the chat inbox.

6. Cut over Render only after local validation succeeds.
   - Deploy the code containing the consolidated migration at the same time Render points to the fresh Aiven database.
   - Do not deploy the consolidated migration while Render still points at the existing Neon database.
   - Do not point the old migration code at the fresh Aiven database.

## Cutover Risks

- Changing or deleting applied Flyway migrations breaks validation for any database that already has those migration versions recorded in `flyway_schema_history`.
- The existing Neon database should not be used with the consolidated migration unless Flyway history is intentionally reset or the old migrations are restored.
- The fresh Aiven database should not be used with the current migration files because `V2__uuid_migration.sql` expects tables that do not exist.
- Render must not boot a mismatched combination of old code/new database or new code/old database during cutover.
- If the Aiven service is MySQL instead of PostgreSQL, this spec is not sufficient; the repository SQL, dialect, JDBC dependency, Flyway database module, and DDL would all need a separate engine migration plan.

## Acceptance Criteria

- The migration directory contains one initial schema migration for the fresh PostgreSQL database path.
- A brand-new Aiven PostgreSQL database starts successfully from empty schema.
- Flyway applies the initial migration without depending on pre-existing application tables.
- Hibernate `ddl-auto: validate` passes after Flyway runs.
- The `chat_messages` inbox indexes from the old `V3` migration exist in the new database.
- Existing backend tests or startup validation pass against a fresh PostgreSQL database.
- Basic auth, profile, request, case, case update, and chat flows work against the fresh Aiven database.
- No Neon data is migrated.
- No local `.env`, `.env.docker`, Render secret, or database credential is committed.
