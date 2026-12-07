# Hetzner Fresh PostgreSQL Cutover Specification

## Status

- Proposed.
- This specification authorizes no implementation by itself.
- Infrastructure provisioning, repository changes, secret changes, and the Render cutover begin only after explicit approval.

## Feature

Replace the Aiven PostgreSQL database used by the Render-hosted LawConnect 2.0 backend with a new, empty PostgreSQL database hosted on a Hetzner Cloud server.

This is a fresh-database cutover. No users, profiles, representation requests, cases, case updates, chat messages, authentication tokens, bills, payment attempts, allocations, advocate ledger entries, or payout records will be copied from Aiven.

## Confirmed Decision

- The Hetzner database starts empty.
- Existing Aiven application data is intentionally not migrated.
- Flyway creates the complete current schema from the migration files in the deployed application.
- Aiven remains unchanged during preparation and validation and is retired only after the Hetzner cutover is accepted.

## Goals

- Run PostgreSQL on a dedicated Hetzner Cloud server controlled by the project owner.
- Keep the Spring Boot backend on Render.
- Keep PostgreSQL as the database engine.
- Initialize the empty database through the existing Flyway sequence.
- Keep Hibernate at `ddl-auto: validate` so schema drift fails startup instead of silently changing production tables.
- Encrypt all Render-to-Hetzner database traffic and verify the database server identity.
- Restrict PostgreSQL network access to authorized Render egress ranges and approved administration paths.
- Use a dedicated, non-superuser database role for LawConnect.
- Establish monitoring, logical backups, off-server retention, and restore testing before production cutover.
- Validate the fresh database locally or from a controlled validation environment before updating Render.
- Preserve a clear rollback path until the new empty environment has been accepted.

## Non-Goals

- No transfer, replication, or synchronization of Aiven data.
- No PostgreSQL-to-MySQL or other database-engine conversion.
- No changes to JPA entities, repositories, API contracts, authentication behavior, WebSocket behavior, frontend workflows, or M-Pesa business rules.
- No modification or renumbering of already committed Flyway migrations solely for the provider switch.
- No high-availability PostgreSQL cluster, automatic failover, or read replica in the initial release.
- No hosting of the Spring Boot backend or Next.js frontend on Hetzner as part of this change.
- No public database administration interface such as pgAdmin exposed to the internet.
- No production Daraja or live-money enablement.

## Current State

- The Next.js frontend and Spring Boot backend remain on their existing hosting platforms.
- The Spring Boot backend runs on Render and currently connects to Aiven over a provider-supplied public PostgreSQL endpoint.
- `server/src/main/resources/application.yaml` reads:
  - `SPRING_DATASOURCE_URL`
  - `SPRING_DATASOURCE_USERNAME`
  - `SPRING_DATASOURCE_PASSWORD`
- Flyway is enabled with migrations under `classpath:db/migration`.
- Hibernate uses `spring.jpa.hibernate.ddl-auto=validate`.
- The current migration chain is:
  - `V1__initial_schema.sql`
  - `V2__add_case_billing_and_mpesa.sql`
- The PostgreSQL JDBC driver and Flyway PostgreSQL module are already present.
- The chat inbox query uses PostgreSQL-specific `DISTINCT ON`; the engine must remain PostgreSQL.
- Docker configuration already treats PostgreSQL as an external service.

## Target Architecture

```text
Browser
   |
   v
Next.js frontend
   |
   v
Render Spring Boot backend
   |
   | PostgreSQL JDBC over TLS with certificate verification
   | TCP 5432 allowed only from approved Render outbound ranges
   v
Hetzner Cloud Firewall
   |
   v
Host firewall
   |
   v
PostgreSQL pg_hba.conf
   |
   v
lawconnect_prod database owned/accessed by a non-superuser app role
```

The Render service and Hetzner server should be placed in geographically close regions. If the Render backend is in Frankfurt, the preferred Hetzner locations are Nuremberg or Falkenstein. If the current Render service is elsewhere, region latency must be measured before the Hetzner location is finalized.

## Infrastructure Requirements

### Server Baseline

The initial database server should use:

- A supported Ubuntu LTS release.
- At least 2 vCPU and 4 GB RAM for a comfortable production starting point.
- At least 40 GB SSD storage, adjusted upward after estimating expected growth and backup workspace.
- A public IPv4 address because Render must reach the server over the public internet.
- A stable DNS hostname such as `db.<project-domain>` rather than embedding a raw IP in the JDBC URL.
- Deletion protection for the server and protected snapshots where available.
- Automatic security updates for appropriate OS security patches, with controlled reboot handling.
- Time synchronization and log rotation.

Sizing must be reviewed after observing real connection count, database size, CPU, memory, disk latency, and query behavior. Vertical scaling is the initial growth strategy.

### PostgreSQL Version

- Install a currently supported PostgreSQL major version compatible with the project's PostgreSQL JDBC driver and Flyway version.
- Prefer the same major version currently used by Aiven when practical, even though no data is being migrated, to minimize provider-specific behavioral differences.
- Pin the selected major version in operational documentation.
- Major-version upgrades require a separate tested upgrade procedure.

### Database and Roles

Create separate PostgreSQL identities for administration and application runtime:

- `postgres` or another privileged administrator remains for server administration only.
- A dedicated application database, for example `lawconnect_prod`.
- A dedicated application login role, for example `lawconnect_app`.
- The application role must not be a superuser and must not have role creation, database creation, replication, or bypass-RLS privileges.
- The role receives only the ownership or schema privileges necessary for Flyway and normal application operation.
- The application password must be randomly generated, stored only in approved secret stores, and never committed or written into the specification.
- An optional separate backup role should have only the privileges required for logical backups.

Because Flyway runs from the application at startup, the selected role must be able to create and alter the LawConnect schema objects required by versioned migrations. If a separate Flyway role is introduced later, that is a separate hardening change and must be tested with Render's deployment process.

## Network Security Requirements

### Render Outbound Allowlist

- Obtain the current outbound CIDR list from the specific Render backend service's **Connect > Outbound** view.
- Record the selected Render region and the complete current CIDR list in private deployment documentation.
- Allow TCP port `5432` at the Hetzner Cloud Firewall only from those CIDRs.
- Repeat the same restriction in the host firewall.
- Repeat the database/user/source restriction in `pg_hba.conf` using `hostssl` rules.
- Do not configure `0.0.0.0/0` or `::/0` access to PostgreSQL.
- Render's outbound ranges may change. The deployment owner must monitor Render notices and update all three allowlist layers before an announced change takes effect.

Render's normal outbound ranges are shared by services in the same region. Database authentication and TLS remain mandatory even after IP allowlisting. Dedicated Render outbound IPs may be considered later if their additional cost and workspace-plan requirements are justified.

### Administrative Access

- SSH must use keys; password authentication and direct root login should be disabled after initial provisioning.
- SSH should be restricted to a trusted administrator IP or a controlled VPN path.
- Local database administration should use an SSH tunnel or VPN rather than opening port `5432` to a home or office network permanently.
- Do not expose pgAdmin or a similar web administration tool publicly.
- Fail2ban or equivalent SSH protection may be enabled as defense in depth, but it does not replace network allowlisting and key-only access.

### Defense in Depth

The connection must pass all of the following independent checks:

1. Hetzner Cloud Firewall source-CIDR rule.
2. Host firewall source-CIDR rule.
3. PostgreSQL `pg_hba.conf` database, role, source, TLS, and SCRAM rule.
4. Valid application username and password.
5. TLS certificate and hostname verification by the JDBC client.

## TLS Requirements

- PostgreSQL TLS must be enabled before Render is permitted to connect.
- The certificate must be issued for the database hostname used in the JDBC URL.
- Render must use full certificate and hostname verification, not encryption without identity verification.
- The JDBC target state is equivalent to `sslmode=verify-full`.
- If a private certificate authority is used, its CA certificate must be supplied to Render through a secret-file mechanism and referenced by the PostgreSQL JDBC configuration.
- Private keys remain readable only by the PostgreSQL service account and are never committed.
- Certificate renewal and expiry monitoring must be documented and tested.
- `pg_hba.conf` must use `hostssl` for the application connection.
- PostgreSQL password storage and authentication must use SCRAM-SHA-256.
- Non-TLS remote database access must be rejected.

## Application Configuration Contract

No application-code change is expected for the provider switch unless validation reveals an undocumented provider assumption.

Render will eventually receive new values for:

```text
SPRING_DATASOURCE_URL=jdbc:postgresql://<verified-db-hostname>:5432/lawconnect_prod?sslmode=verify-full
SPRING_DATASOURCE_USERNAME=<dedicated-non-superuser-role>
SPRING_DATASOURCE_PASSWORD=<secret>
SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE=5
SPRING_DATASOURCE_HIKARI_MINIMUM_IDLE=1
```

The final JDBC URL may include a CA certificate path or additional timeout properties after TLS validation. Secrets and real hostnames should be set in Render's secret configuration and must not be committed.

Connection-pool defaults for the first release:

- Maximum pool size: `5`.
- Minimum idle: `1`.
- One backend instance unless the total cross-instance pool size has been recalculated.
- If Render scales to multiple instances, total possible Hikari connections equal pool size multiplied by active instances, plus migration and administrative connections.

The pool must remain comfortably below PostgreSQL's connection capacity with reserved room for maintenance and backup operations.

## Fresh Schema Initialization

The Hetzner database must begin with no LawConnect application tables and no manually created `flyway_schema_history` table.

On the first controlled backend startup:

1. Flyway connects using the configured application role.
2. Flyway creates its history table.
3. Flyway applies `V1__initial_schema.sql`.
4. Flyway applies `V2__add_case_billing_and_mpesa.sql`.
5. Hibernate runs schema validation.
6. Startup succeeds only if the migrated schema matches the JPA model.

Do not manually create application tables. Do not use Hibernate `create`, `create-drop`, or `update`. Do not edit an already committed migration merely to accommodate server configuration; create a new migration if an actual schema change is required.

## Data Consequences

The fresh-database decision intentionally means:

- Existing users cannot log in until they register again.
- Existing refresh tokens and password reset tokens become irrelevant.
- Existing advocate and client profiles do not exist in the new environment.
- Existing requests, cases, case updates, documents, and chat history do not exist in the new environment.
- Existing billing records, payment attempts, allocations, ledger entries, and payout records do not exist in the new environment.
- Cloudinary files may remain physically present, but the new database has no references to them.
- Any M-Pesa callback for an attempt created only in Aiven will be unknown to the new database and must be handled safely by the existing idempotent callback behavior.
- Usernames, emails, phone numbers, and case numbers previously used in Aiven can be reused because the new database has no corresponding rows.

The cutover must not be presented as a migration of existing accounts or legal records. Stakeholders must explicitly accept this loss of application-visible history before production cutover.

## Backup and Recovery Requirements

Hetzner server backups or snapshots are not sufficient as the only PostgreSQL backup mechanism.

Before cutover, establish:

- Hetzner automatic server backups.
- Nightly PostgreSQL custom-format logical backups.
- Encryption for backup data at rest and in transit.
- Off-server storage so deletion or compromise of the database server does not delete every backup.
- Daily, weekly, and monthly retention appropriate to project policy and legal-data obligations.
- Automated success/failure reporting for backup jobs.
- A documented restore command and recovery runbook.
- A restore test into a separate database before production cutover.
- Periodic restore drills after launch.

The backup job must avoid embedding secrets in world-readable scripts, shell history, process arguments where practical, or committed files. Backup storage access credentials must be isolated from the application role.

Recovery objectives must be agreed before production use:

- Recovery Point Objective: maximum acceptable amount of lost data.
- Recovery Time Objective: maximum acceptable time to restore service.

The initial single-server design has no automatic failover. A server or disk failure causes downtime until PostgreSQL is restored or the server is rebuilt.

## Monitoring and Operations

Monitoring must cover:

- Server reachability.
- PostgreSQL process availability.
- Disk usage and inode usage.
- CPU, memory, swap, and disk I/O pressure.
- Active and waiting database connections.
- Long-running transactions and slow queries.
- Deadlocks and database errors.
- Failed authentication attempts.
- Backup completion and backup age.
- TLS certificate expiry.
- OS and PostgreSQL security updates.

Operational thresholds should alert before disk exhaustion, connection exhaustion, certificate expiry, or backup-retention failure becomes an outage.

Logs must not expose database passwords, complete JDBC URLs containing credentials, JWTs, M-Pesa credentials, callback tokens, or sensitive legal content.

## Documentation Changes Expected During Implementation

After approval, update provider-specific references where necessary:

- Change `.env.docker.example` from Aiven-specific placeholders to provider-neutral or Hetzner-compatible PostgreSQL placeholders.
- Update `DOCKER.md` to describe the external PostgreSQL TLS requirement without adding secrets.
- Update `ai_context/DEVELOPMENT_CONTEXT.md` only after the new architecture has been implemented and verified.
- Add a private operational runbook outside committed public documentation if it must contain real hostnames, IP ranges, account identifiers, or secret-file locations.

No existing specification is overwritten by this document.

## Implementation Plan

### Phase 1: Record Environment Decisions

1. Confirm the Render backend region.
2. Select the nearest suitable Hetzner location.
3. Select the Ubuntu LTS and PostgreSQL major versions.
4. Select the server size and storage allocation.
5. Select the database DNS hostname.
6. Record Render's current outbound CIDRs privately.
7. Define backup destination, retention, RPO, and RTO.

### Phase 2: Provision and Harden Hetzner

1. Create a dedicated Hetzner project for the production database.
2. Create and attach a restrictive Hetzner Cloud Firewall before exposing services.
3. Provision the server with deletion protection and backups enabled.
4. Create a non-root administrator with key-only SSH access.
5. Disable direct root and password SSH login after access is verified.
6. Apply OS updates, configure time synchronization, host firewall, and log rotation.
7. Install PostgreSQL from an approved package source.

### Phase 3: Configure PostgreSQL and TLS

1. Configure PostgreSQL network listening explicitly.
2. Configure the verified database DNS hostname.
3. Install and protect the TLS certificate and private key.
4. Enable PostgreSQL TLS and SCRAM-SHA-256.
5. Create the application database and non-superuser role.
6. Add narrow `hostssl` rules for the Render outbound CIDRs.
7. Keep administrative database access local, tunneled, or VPN-only.
8. Validate that unencrypted, wrong-hostname, wrong-source, and wrong-password connections fail.

### Phase 4: Establish Backup and Monitoring

1. Enable Hetzner automatic backups.
2. Configure encrypted nightly logical PostgreSQL backups to off-server storage.
3. Configure retention and failure alerts.
4. Restore a backup into an isolated test database.
5. Configure server, PostgreSQL, disk, connection, and certificate monitoring.
6. Document recovery and credential-rotation procedures.

### Phase 5: Pre-Cutover Application Validation

1. Point a controlled local or isolated backend environment at the empty Hetzner database using TLS verification.
2. Confirm Flyway applies V1 and V2 in order.
3. Confirm `flyway_schema_history` records both successful migrations.
4. Confirm Hibernate validation succeeds.
5. Confirm the backend reaches `Started ServerApplication` without datasource or migration errors.
6. Verify schema tables, constraints, indexes, and billing objects exist.
7. Run backend tests that do not mutate Aiven.
8. Run the fresh-environment smoke-test matrix below.
9. Recreate the empty Hetzner database after destructive validation if production must begin with no test accounts or records.
10. Repeat Flyway startup once against that final empty database to prove deterministic initialization.

### Phase 6: Render Cutover

1. Announce that existing Aiven accounts and data will not appear after cutover.
2. Take a final Aiven backup for temporary rollback/reference even though it will not be imported.
3. Confirm the final Hetzner database is empty before first production startup.
4. Confirm all three network allowlist layers are active.
5. Add any required CA certificate as a Render secret file.
6. Update Render datasource username, password, JDBC URL, and Hikari pool variables together.
7. Redeploy one Render backend instance.
8. Verify TLS connection, Flyway V1/V2 application, Hibernate validation, and complete startup from logs.
9. Run production smoke tests.
10. Keep Aiven running and unchanged during the defined observation period.

### Phase 7: Acceptance and Aiven Retirement

1. Observe error rate, latency, connection usage, disk, and backup status for the agreed period.
2. Complete a post-cutover backup and isolated restore test.
3. Obtain explicit acceptance of the Hetzner environment.
4. Remove Aiven credentials from active Render and local configuration.
5. Retain or delete Aiven only according to the agreed retention and rollback policy.
6. Update durable architecture documentation with verified final settings, excluding secrets.

## Validation Matrix

### Infrastructure and Security

- Render can establish a TLS-verified PostgreSQL connection.
- A connection without TLS is rejected.
- A connection using an untrusted certificate or wrong hostname is rejected.
- A source outside approved firewall ranges cannot reach port `5432`.
- The application role cannot create roles, create databases, replicate, or become superuser.
- SSH password authentication and direct root login are disabled after provisioning.
- PostgreSQL and SSH are not open globally.

### Schema and Startup

- `V1__initial_schema.sql` applies successfully to an empty database.
- `V2__add_case_billing_and_mpesa.sql` applies successfully after V1.
- `flyway_schema_history` records both versions as successful.
- Hibernate `ddl-auto: validate` passes.
- A second backend startup reports the schema as current and applies no migration again.
- Chat inbox indexes and billing constraints exist.

### Functional Smoke Tests

- Register and authenticate one client and one advocate.
- Refresh and revoke authentication tokens.
- Create and update client and advocate profiles.
- Search and view an advocate profile.
- Submit, accept, and reject representation requests as appropriate.
- Create a legal case and case update.
- Upload and retrieve case-update document metadata through the existing Cloudinary flow.
- Send a chat message, load conversation history, mark messages read, and load the inbox query.
- Create a valid case bill and verify expected database records.
- Keep M-Pesa disabled unless an explicitly approved sandbox test is being performed.
- Verify no old Aiven users or application records appear.

### Backup and Recovery

- A scheduled logical backup completes.
- The backup is present in off-server storage.
- A restore into an isolated database succeeds.
- Restored Flyway history and representative tables are readable.
- Backup failure generates an alert.

## Cutover Risks and Mitigations

### Public Network Exposure

Risk: PostgreSQL is reachable across the public internet.

Mitigation: Render CIDR allowlisting at three layers, TLS verification, SCRAM, non-superuser credentials, key-only SSH, monitoring, and no global `5432` rule.

### Shared Render Egress Ranges

Risk: Shared regional CIDRs are broader than a dedicated source IP.

Mitigation: Treat IP filtering as one control only; retain strict database authentication and TLS. Evaluate dedicated Render outbound IPs later if justified.

### Render Outbound Range Changes

Risk: A Render egress change can block new database connections.

Mitigation: Record all ranges, monitor Render notices, update Hetzner firewall, host firewall, and `pg_hba.conf` together, then test before old ranges are removed.

### Single-Server Failure

Risk: The initial design has no automatic failover.

Mitigation: Enable server backups, maintain off-server logical backups, protect resources from deletion, monitor aggressively, and prove the rebuild/restore runbook.

### Accidental Fresh-Data Expectation

Risk: Users expect Aiven accounts or legal records to exist after cutover.

Mitigation: Obtain explicit stakeholder acceptance that this is a fresh start and communicate the reset before changing Render.

### Connection Exhaustion

Risk: Render instances consume all PostgreSQL connections.

Mitigation: Start with Hikari maximum `5`, minimum idle `1`, one backend instance, reserve administrative capacity, and monitor total connections before scaling.

### TLS Renewal Failure

Risk: An expired or mismatched certificate prevents backend startup or reconnection.

Mitigation: Automate renewal where possible, alert well before expiry, and test PostgreSQL certificate reload/restart behavior.

### Backup Illusion

Risk: Snapshots exist but cannot restore a consistent PostgreSQL service.

Mitigation: Use logical backups in addition to server backups and perform isolated restore drills.

### Provider Rollback After New Writes

Risk: Switching Render back to Aiven after users write to Hetzner discards all new Hetzner data because there is no replication.

Mitigation: Roll back immediately during initial smoke testing before public writes, or explicitly accept loss of Hetzner test writes. After production acceptance, recovery must use Hetzner backups rather than Aiven.

## Rollback Plan

Rollback is divided into two windows.

### Before Public Use of Hetzner

- Restore the previous Aiven datasource variables in Render.
- Redeploy the backend.
- Confirm startup and core flows against Aiven.
- Investigate Hetzner without deleting it.

This rollback is safe because no production records should yet exist only on Hetzner.

### After Public Writes Begin on Hetzner

- Aiven is no longer a current-data rollback target.
- Switching back to Aiven would lose Hetzner-only records.
- Recover from a Hetzner logical backup or server backup, or perform a separately planned data transfer.
- Any provider rollback involving preservation of Hetzner-created records requires a new approved migration plan.

## Acceptance Criteria

- A new Hetzner Cloud PostgreSQL server is provisioned in an approved location and size.
- The database DNS hostname resolves correctly.
- Render-to-PostgreSQL traffic uses TLS with certificate and hostname verification.
- Port `5432` is restricted to approved Render outbound ranges at Hetzner firewall, host firewall, and `pg_hba.conf` layers.
- SSH is key-only and is not globally exposed without an approved reason.
- The application uses a dedicated non-superuser database role.
- A completely empty database is initialized by the existing V1 and V2 Flyway migrations.
- Hibernate schema validation passes and the backend starts successfully.
- The complete smoke-test matrix passes on the fresh environment.
- No Aiven application data is copied to Hetzner.
- Existing Aiven users and records do not appear in the new database.
- Render runs with explicit, bounded Hikari pool settings.
- Automated off-server logical backups are operational.
- At least one isolated restore test succeeds before production cutover.
- Monitoring covers availability, disk, connections, backups, and TLS expiry.
- No database password, private key, real secret, or credential-bearing JDBC URL is committed.
- Aiven remains available through the agreed observation period and is retired only after explicit acceptance.
- `DEVELOPMENT_CONTEXT.md` and deployment documentation are updated only after the final architecture is verified.

## Approval Gate

Implementation must not begin until this specification is reviewed and explicitly approved. Approval should also confirm:

- The Render and Hetzner regions.
- The Hetzner server size and PostgreSQL major version.
- The database hostname.
- The accepted loss of all existing Aiven application data in the new environment.
- The backup destination, retention, RPO, and RTO.
- The observation period before Aiven retirement.
