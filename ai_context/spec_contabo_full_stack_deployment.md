# Contabo Full-Stack Deployment Specification

## Status

- Approved for implementation by the project owner on 2026-12-07.
- Repository preparation and Contabo deployment are authorized.
- Frontend cutover, Render retirement, and Aiven retirement remain separately verified operational steps.

## Feature

Move the LawConnect 2.0 Spring Boot backend and its PostgreSQL database from Render and Aiven to one Contabo Cloud VPS 6 with Auto Backup, while keeping the Next.js frontend on its existing frontend host.

The Contabo PostgreSQL database will start completely fresh. No users, profiles, representation requests, legal cases, case updates, chat messages, authentication tokens, bills, M-Pesa payment attempts, allocations, advocate ledger entries, or payout records will be copied from Aiven.

## Confirmed Decisions

- Target server: Contabo Cloud VPS 6 with Auto Backup.
- Target operating system: Ubuntu 24.04 LTS.
- Container runtime: Docker Engine with Docker Compose.
- Public entry point: host-installed Nginx providing HTTPS and WebSocket proxying.
- Public API hostname: `lawconnect-api.levinoyugi.com`.
- Spring Boot and PostgreSQL run on the same server but in separate containers.
- PostgreSQL is reachable only through a private Docker network and is not published to the internet.
- The existing Next.js frontend remains outside Contabo.
- The Contabo database starts empty and is initialized through the existing Flyway migrations.
- No Aiven application data is migrated.
- A future project may be added to the server later, but that project is not deployed under this specification.

## Goals

- Replace the Render backend and Aiven database with a self-managed Contabo deployment.
- Preserve the current Spring Boot, PostgreSQL, Flyway, JPA, WebSocket, Cloudinary, mail, and sandbox M-Pesa behavior.
- Keep all database traffic private to the server's Docker network.
- Expose only the reverse proxy over HTTPS.
- Enforce explicit memory boundaries so Java or PostgreSQL cannot consume the whole VPS.
- Reserve substantial unused memory for filesystem cache, traffic spikes, backup activity, and a future project.
- Initialize a fresh schema using the current `V1` and `V2` migrations while retaining `ddl-auto: validate`.
- Establish reproducible container deployment, rollback, monitoring, Contabo Auto Backup, and restore verification.
- Validate the full deployment before retiring Render and Aiven.

## Non-Goals

- No migration or replication of Aiven data.
- No hosting of the Next.js frontend on Contabo in this change.
- No implementation of the future project.
- No sharing of LawConnect's database or database role with a future project.
- No PostgreSQL engine change.
- No functional changes to authentication, profiles, representation requests, cases, chat, billing, payouts, or M-Pesa rules.
- No production/live Daraja enablement.
- No Kubernetes, Docker Swarm, automatic horizontal scaling, PostgreSQL replication, or automatic failover.
- No public pgAdmin installation.
- No claim that a single-server architecture is highly available.
- No overwrite or deletion of the prior Aiven or Hetzner specification documents.

## Current State

- The Spring Boot backend runs on Render.
- The backend connects to Aiven PostgreSQL through environment-provided datasource settings.
- The Next.js frontend uses `SERVER_API_URL` or `NEXT_PUBLIC_API_URL` for its `/api` rewrite and uses `NEXT_PUBLIC_WS_URL` for STOMP/WebSocket connections.
- `server/src/main/resources/application.yaml` reads:
  - `SPRING_DATASOURCE_URL`
  - `SPRING_DATASOURCE_USERNAME`
  - `SPRING_DATASOURCE_PASSWORD`
- Flyway is enabled and Hibernate uses `ddl-auto: validate`.
- The valid fresh-database migration chain is:
  - `V1__initial_schema.sql`
  - `V2__add_case_billing_and_mpesa.sql`
- The verified Render/Aiven pool settings are:
  - `SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE=3`
  - `SPRING_DATASOURCE_HIKARI_MINIMUM_IDLE=1`
- The backend already has a multi-stage Java 21 Dockerfile.
- The current root Docker Compose file contains backend and frontend services but does not contain a PostgreSQL service or production reverse proxy.
- Cloudinary stores uploaded files externally; PostgreSQL stores their URLs and metadata.
- M-Pesa remains sandbox-only and depends on a stable public HTTPS callback base URL.

## Target Server Baseline

The planned Contabo Cloud VPS 6 baseline is:

- 6 shared vCPU cores.
- 12 GB RAM.
- 200 GB SSD storage.
- Public IPv4 and IPv6 as supplied by the selected offer.
- 300 Mbit/s network port under the provider's fair-use terms.
- Contabo network firewall and DDoS protection.
- Contabo Auto Backup with daily off-server provider backups and up to 10 retained recovery points, subject to the purchased offer.
- A data-center location selected after checking availability, latency from Kenya, and applicable data-transfer safeguards.

The final checkout price, billing term, renewal price, taxes, selected region, storage type, and Auto Backup inclusion must be recorded before purchase. Promotional pricing must not be treated as a permanent infrastructure cost.

## Resource Allocation

### Approved RAM Budget

The 12 GB VPS memory budget is:

| Area | Budget | Purpose |
| --- | ---: | --- |
| Ubuntu, Docker, reverse proxy, and monitoring | 1.5 GB | Host OS, Docker daemon, HTTPS proxy, security agents, lightweight metrics, and routine system services. |
| PostgreSQL | 2 GB | PostgreSQL container and database working memory. |
| LawConnect Spring Boot | 1.5 GB | JVM heap, metaspace, thread stacks, direct buffers, and application overhead. |
| Filesystem cache and safety headroom | 7 GB | Linux page cache, transient deployment/backup work, traffic bursts, and capacity reserved before a future project is approved. |
| **Total** | **12 GB** | |

These figures are operational budgets, not a promise that each component continuously consumes that amount. Linux should use otherwise-free memory as filesystem cache and reclaim it when containers need memory.

The 7 GB remainder must not be immediately allocated to more containers. Before adding the future project, actual peak memory, swap use, PostgreSQL activity, JVM behavior, disk latency, and backup behavior must be observed.

### Host and Infrastructure Budget

- The host operating system, Docker daemon, reverse proxy, firewall tooling, log rotation, backup scheduler, and monitoring agents collectively target no more than 1.5 GB during normal operation.
- Monitoring must remain lightweight. An external uptime check is required because a monitor running only on the same VPS cannot report a complete server outage.
- A small emergency swap file may be configured with conservative swappiness, but swap does not increase the approved RAM budget and sustained swap use is an alert condition.
- Docker build jobs should preferably run in CI rather than on the production VPS so Maven compilation does not compete with PostgreSQL and the live JVM.

### PostgreSQL Budget

- The PostgreSQL container receives a hard memory limit of 2 GB.
- Initial tuning must be conservative and validated under load. Proposed starting values are:
  - `shared_buffers`: approximately 512 MB.
  - `work_mem`: approximately 8 MB, reviewed against concurrent operations.
  - `maintenance_work_mem`: approximately 128 MB.
  - `max_connections`: approximately 40, leaving room for LawConnect, administration, backups, and a future isolated project.
- `effective_cache_size` is a planner estimate and must not be treated as reserved memory. It may reflect PostgreSQL's expected share of the 7 GB host filesystem cache after measurement.
- Autovacuum remains enabled.
- Connection and query monitoring must detect connection leaks, long transactions, lock contention, and slow queries.
- LawConnect initially preserves its verified Hikari maximum of 3 and minimum idle of 1.

PostgreSQL memory settings multiply across concurrent operations. The 2 GB container limit must be validated with concurrent queries and maintenance work rather than calculated from `shared_buffers` alone.

### LawConnect Budget

- The LawConnect backend container receives a hard memory limit of 1.5 GB.
- The initial JVM target is:
  - Minimum heap around 256 MB.
  - Maximum heap around 1 GB.
  - Remaining container memory reserved for metaspace, thread stacks, direct buffers, TLS, native libraries, and JVM overhead.
- The exact Java option mechanism may use `JAVA_TOOL_OPTIONS` or container-aware JVM percentage settings, but the resulting effective heap must be verified from startup/runtime metrics.
- The container must have a health check and a restart policy that does not create an uncontrolled restart loop.
- An out-of-memory event must be observable in logs and monitoring.

### CPU and Disk Controls

- CPU is shared at the provider level, so advertised vCPU count is not equivalent to dedicated physical cores.
- LawConnect and PostgreSQL should receive Docker CPU shares/limits that prevent a runaway process from starving the other service while allowing normal bursts.
- The 200 GB SSD must hold the OS, Docker layers, PostgreSQL data, logs, deployment artifacts, and temporary backup files.
- Alert at 70% disk use and treat 80% as urgent.
- Docker JSON logs must use size and file-count rotation.
- Old images, stopped containers, package caches, and temporary database dumps require controlled cleanup.
- Cleanup commands must never remove the active PostgreSQL volume or unverified backups.

## Target Architecture

```text
Users
  |
  v
Existing Next.js frontend
  |
  | HTTPS REST and WSS/STOMP
  v
lawconnect-api.levinoyugi.com on Contabo
  |
  v
Host Nginx
  |-- TLS termination
  |-- HTTP to HTTPS redirect
  |-- WebSocket upgrade forwarding
  |-- request-size and timeout policy
  v
LawConnect Spring Boot container :8080
  |
  | private Docker network only
  v
PostgreSQL container :5432
  |
  v
Persistent Docker volume
```

Only the reverse proxy publishes public web ports. Spring Boot port `8080` and PostgreSQL port `5432` must not be published to the host's public interfaces.

## Docker Deployment Design

### Production Services

The production Compose deployment should contain:

- `server`
- `postgres`
- Optional lightweight metrics/logging services approved during implementation

Nginx runs as an Ubuntu system service outside Compose so it can serve future projects without coupling their lifecycles to the LawConnect stack.

The existing frontend service is not required on the Contabo host because the Next.js frontend remains externally hosted.

### Networks

Use separate Docker networks where practical:

- An application network joined only by Spring Boot, allowing required outbound Cloudinary, SMTP, and approved provider traffic.
- A database network shared only by LawConnect and PostgreSQL.
- Spring Boot publishes port 8080 only on host loopback for Nginx.
- PostgreSQL must not publish a host port.

### Persistent Storage

- PostgreSQL data must use a named volume or an explicitly managed host path.
- The volume location and ownership must be documented.
- Recreating the PostgreSQL container must not recreate or delete database data.
- Compose teardown procedures must prohibit accidental volume deletion.
- Nginx and Certbot certificate state is stored and backed up through the host filesystem.

### Image Build and Registry

- Production should run an immutable, versioned backend image.
- Preferred flow: CI builds and tests the image, pushes it to a private or appropriately controlled registry, and the VPS pulls the approved tag or digest.
- Do not deploy a floating unverified image without a recorded commit identity.
- The current Dockerfile should be hardened during implementation to run the application as a non-root user.
- Secrets must not be included in image layers or build arguments that become image metadata.

## Reverse Proxy and Public Endpoint

The implementation uses host-installed Nginx and Certbot.

The reverse proxy must:

- Serve `lawconnect-api.levinoyugi.com`.
- Obtain and renew a publicly trusted TLS certificate.
- Redirect HTTP to HTTPS.
- Proxy normal API requests to `lawconnect-server:8080`.
- Correctly forward WebSocket upgrades for `/ws`.
- Preserve required `Host`, `X-Forwarded-For`, `X-Forwarded-Proto`, and WebSocket headers.
- Apply upload limits compatible with the application's case-update document limits.
- Apply timeouts compatible with normal API calls, STOMP connections, and provider callbacks.
- Avoid logging authorization headers, JWTs, callback tokens, credentials, or sensitive request bodies.
- Expose a safe health endpoint for external monitoring without exposing internal diagnostics.

Spring's forwarded-header behavior must be tested so generated links, redirects, security decisions, and logs correctly recognize HTTPS behind the proxy.

## DNS and Frontend Integration

- Create a DNS record for the Contabo API hostname pointing to the VPS.
- Lower DNS TTL before cutover where provider controls permit it.
- Update the frontend deployment configuration to use the Contabo HTTPS API and secure WebSocket endpoints.
- Review these variables and their build/runtime behavior:
  - `SERVER_API_URL`
  - `NEXT_PUBLIC_API_URL`
  - `NEXT_PUBLIC_WS_URL`
- A frontend redeployment is required for build-time public environment changes.
- `APP_CORS_ALLOWED_ORIGINS` must contain only approved frontend origins.
- Both REST and WebSocket origin handling must be tested from the deployed frontend.
- The existing frontend remains the public user interface; only its backend destination changes.

## Database Configuration

### Database Identity

- Database: for example `lawconnect_prod`.
- Runtime/Flyway role: for example `lawconnect_app`.
- The application role must not be a PostgreSQL superuser and must not have role creation, database creation, replication, or bypass-RLS privileges.
- The role needs only the schema privileges required for Flyway and application operation.
- Database administrator credentials must not be supplied to the application.

### Internal Datasource Contract

The containerized backend should use values equivalent to:

```text
SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/lawconnect_prod
SPRING_DATASOURCE_USERNAME=<dedicated-lawconnect-role>
SPRING_DATASOURCE_PASSWORD=<secret>
SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE=3
SPRING_DATASOURCE_HIKARI_MINIMUM_IDLE=1
```

The Docker network is the connection boundary; no public PostgreSQL JDBC URL is required.

### Fresh Schema Initialization

The final production database starts without manually created LawConnect application tables and without a manually fabricated `flyway_schema_history` table.

On first controlled startup:

1. PostgreSQL becomes healthy.
2. LawConnect connects using the non-superuser application role.
3. Flyway creates its history table.
4. Flyway applies `V1__initial_schema.sql`.
5. Flyway applies `V2__add_case_billing_and_mpesa.sql`.
6. Hibernate validates the schema with `ddl-auto: validate`.
7. The backend becomes healthy only after migration and validation succeed.

Do not use Hibernate `create`, `create-drop`, or `update`. Do not modify an already committed migration to solve infrastructure configuration. An actual schema change requires a new migration.

## Data Consequences

Starting fresh means:

- Existing Aiven users cannot log in on Contabo until they register again.
- Existing profiles, requests, cases, case updates, documents, chats, tokens, bills, payment attempts, allocations, advocate earnings, and payouts do not exist on Contabo.
- Cloudinary objects may remain stored, but no Contabo database rows reference the old objects.
- Old usernames, emails, phone numbers, and case numbers can be reused because the fresh database has no corresponding rows.
- A callback for an M-Pesa attempt that exists only in Aiven is unknown to Contabo and must be acknowledged safely without creating financial records.
- The cutover must be communicated as an application data reset, not as a migration.

Explicit stakeholder acceptance of these consequences is required before production cutover.

## M-Pesa and External Integrations

### Daraja Boundary

- M-Pesa remains disabled by default.
- The deployed environment remains sandbox-only until a separate production go-live specification is approved.
- Provider credentials stay backend-only.
- The public callback base URL changes from Render to the Contabo API hostname.
- Callback token entropy, masked logging, idempotency, reconciliation, and transaction boundaries remain unchanged.
- The reverse proxy must forward STK and B2C callbacks without modifying required payloads.
- Full sandbox callback and reconciliation tests must be repeated after the endpoint changes.

### Cloudinary

- Existing Cloudinary integration remains external.
- Cloudinary credentials remain server-side except for the existing intentionally public browser-upload configuration.
- File upload size and proxy timeout behavior must be verified.

### Email

- SMTP credentials remain secrets.
- Outbound SMTP connectivity from the selected Contabo location must be verified.
- Password reset links must use the correct deployed frontend URL.

## Security Requirements

### Network Firewall

Both the Contabo network firewall and Ubuntu host firewall must implement the intended policy:

- TCP `80`: public for redirect and certificate issuance.
- TCP `443`: public for HTTPS, WebSocket, and provider callbacks.
- TCP `22`: limited to an approved administrator source or VPN wherever practical.
- TCP `5432`: not public.
- TCP `8080`: not public.
- All other unsolicited inbound traffic: denied unless explicitly justified.

### Host Hardening

- Use SSH keys.
- Disable SSH password login after key access is verified.
- Disable direct remote root login after creating an administrative user.
- Configure automatic security patching with controlled reboot handling.
- Configure time synchronization.
- Protect sensitive files with restrictive ownership and permissions.
- Do not mount the Docker socket into internet-facing containers.
- Do not expose Docker's remote API.
- Record security update and incident-response procedures.

### Secret Management

- Production secrets must not be committed.
- A root-readable deployment environment file or approved secret mechanism may supply runtime values.
- Environment files must not be copied into container images.
- Logs, process listings, backup scripts, CI output, and shell history must not expose secrets.
- Rotate Aiven and Render credentials after the observation/rollback period ends.

### Container Hardening

- Run the LawConnect process as a non-root user.
- Use minimal runtime images.
- Pin or record image versions.
- Add health checks.
- Apply memory limits and suitable CPU controls.
- Avoid privileged mode and unnecessary Linux capabilities.
- Scan application images and update base images regularly.

## Backup and Recovery

### Accepted Initial Backup Strategy

Contabo Auto Backup is the accepted and only backup destination for the initial deployment. No independent object-storage destination, PostgreSQL logical backup, WAL archive, or point-in-time recovery system is required by this initial specification.

Auto Backup provides a provider-level VPS recovery layer:

- Initial full backup followed by daily incremental backups.
- Up to 10 daily recovery points under the advertised service.
- Backup data stored off the VPS host.
- Restoring overwrites the VPS and causes downtime.

The following limitations are explicitly accepted for the initial release:

- The practical Recovery Point Objective is approximately 24 hours because backups run daily.
- There is no point-in-time PostgreSQL recovery.
- Individual tables, rows, or one database cannot be restored independently through this strategy.
- Restore is a full-VPS operation that overwrites the current server state.
- The API and database are unavailable during restoration.
- The server and its only backups remain within the same provider and customer account.
- Provider-level, account-level, backup-service, or access failures may leave no independent recovery copy.
- A completed backup does not by itself prove that PostgreSQL will recover successfully from the captured disk state.

These limitations must be reconsidered before LawConnect handles live financial transactions, irreplaceable legal records, or a volume of production activity for which losing up to one day of data is unacceptable.

### Recovery Objectives

The accepted initial recovery objectives are:

- Backup destination: Contabo Auto Backup only.
- Backup frequency: daily, on Contabo's managed schedule.
- Retention: up to 10 daily recovery points.
- Recovery Point Objective: approximately 24 hours.
- Recovery Time Objective: 4 to 8 hours for a complete service restoration.
- Who receives alerts and performs recovery.
- How DNS, proxy, application, database, and secrets are rebuilt on a replacement VPS.

The 4-to-8-hour RTO is a target until a timed restore proves it. The single-VPS architecture has no automatic failover. Failure of the VPS takes both API and database offline until restoration or replacement.

### Restore Verification

- Perform at least one controlled Auto Backup restoration before production cutover while the VPS contains disposable validation data.
- Confirm the restore overwrites the VPS as documented and record the elapsed recovery time.
- After restoration, verify Docker volumes, PostgreSQL startup, `flyway_schema_history`, Hibernate validation, backend health, HTTPS, WebSocket behavior, and representative read/write operations.
- Document the exact Contabo control-panel recovery procedure and the operator responsible for invoking it.
- Repeat a controlled restore after material changes to storage layout, PostgreSQL major version, Docker volume configuration, or the backup service.
- A restore test must not overwrite production data without an approved maintenance and recovery plan.

## Monitoring and Logging

Monitoring must cover:

- External HTTPS availability from outside Contabo.
- WebSocket connection success.
- Container health and restart count.
- CPU steal/contention, load, RAM, swap, and OOM events.
- Disk capacity, inode usage, and disk latency.
- PostgreSQL availability, active connections, locks, deadlocks, and long-running queries.
- JVM heap, non-heap memory, garbage collection, threads, and process restarts.
- Reverse-proxy status and TLS certificate expiry.
- Contabo Auto Backup status, most recent recovery-point age, and restore-test status.
- M-Pesa callback and reconciliation failures without sensitive payload logging.

Logs must be rotated and retained according to an explicit policy. Application logs must not contain JWTs, passwords, complete financial credentials, callback tokens, or sensitive legal documents/content.

## Future Project Capacity

The additional project is intentionally deferred.

When it is proposed:

- Create a separate specification for its deployment and resource allocation.
- Create a separate backend container.
- Create a separate PostgreSQL database and login role.
- Do not grant it access to `lawconnect_prod`.
- Assign its own domain/subdomain, secrets, health check, logs, backup verification, and connection-pool limit.
- Measure LawConnect's peak resource use before taking memory from the 7 GB cache/headroom budget.
- Preserve at least 2 GB of uncommitted safety headroom after all explicit container limits unless measurements justify otherwise.
- Scale the VPS rather than overcommitting memory if sustained swap, OOM events, high disk wait, or CPU contention appears.

Linux filesystem cache is reclaimable memory. Adding the future project will reduce cache available to PostgreSQL and Docker even if no process is visibly using the full 7 GB, so performance must be measured rather than inferred only from container limits.

## Deployment and Release Strategy

### Image Release

1. Build and test the backend image in CI.
2. Tag it with the source commit or immutable version.
3. Push it to the selected registry.
4. Pull the approved image on Contabo.
5. Run database migration through controlled backend startup.
6. Verify health before directing production traffic.
7. Retain the previous application image for rollback.

### Zero-Downtime Expectation

The initial single-instance deployment does not promise zero downtime. A controlled short maintenance window is acceptable for the fresh cutover. Future zero-downtime deployment would require at least multiple backend instances, coordinated migrations, and proxy health-based traffic switching, and is outside this specification.

## Implementation Plan

### Phase 1: Confirm Purchase and Environment Decisions

1. Confirm Cloud VPS 6 specifications in the final checkout.
2. Confirm Auto Backup inclusion, retention, region, initial term, renewal price, and total charge.
3. Select the Contabo data-center location after latency and data-protection review.
4. Record Ubuntu 24.04 LTS as the selected operating system.
5. Record Nginx as the selected reverse proxy.
6. Record `lawconnect-api.levinoyugi.com` and Vercel DNS.
7. Select the container registry and external monitoring service.
8. Record the accepted 24-hour RPO, 4-to-8-hour RTO, and Render/Aiven observation period.

### Phase 2: Provision and Harden Ubuntu

1. Provision the VPS with Auto Backup enabled.
2. Add administrator SSH keys.
3. Create a non-root administrative user.
4. Patch the operating system.
5. Configure key-only SSH, host firewall, time synchronization, and automatic security updates.
6. Apply the Contabo network firewall policy.
7. Install Docker Engine and Docker Compose from an approved source.
8. Configure Docker log rotation and daemon settings.
9. Configure monitored emergency swap if approved.

### Phase 3: Prepare Production Deployment Assets

1. Add a production-specific Compose definition without changing unrelated local-development behavior.
2. Add PostgreSQL, health-check, network, volume, and resource-limit definitions plus a host Nginx configuration.
3. Harden the backend Dockerfile to run as non-root.
4. Configure JVM memory options for the 1.5 GB container limit.
5. Configure PostgreSQL for the 2 GB container limit.
6. Add `.env` templates containing placeholders only.
7. Update provider-specific documentation without committing secrets.
8. Establish CI image build and registry publishing.

### Phase 4: Configure DNS, TLS, and Proxy

1. Point a non-production validation hostname to Contabo.
2. Start the reverse proxy and obtain a trusted TLS certificate.
3. Verify HTTPS redirect and forwarded headers.
4. Verify `/ws` WebSocket upgrade behavior.
5. Verify upload limits and callback routes.
6. Confirm only intended public ports are reachable.

### Phase 5: Initialize and Validate the Fresh Database

1. Start an empty PostgreSQL container with its persistent volume.
2. Start LawConnect with M-Pesa disabled.
3. Confirm Flyway applies V1 and V2 in order.
4. Confirm Hibernate validation succeeds.
5. Confirm `flyway_schema_history` records both migrations successfully.
6. Confirm a second startup applies no migration again.
7. Verify database memory, connections, disk path, and volume persistence.
8. Recreate the final empty database after destructive tests if production must launch without test records.

### Phase 6: Functional and Operational Validation

1. Register test client and advocate accounts.
2. Test login, refresh, logout, and password reset.
3. Test profiles and advocate search.
4. Test representation request and case creation.
5. Test case updates and Cloudinary document metadata.
6. Test chat history, inbox, realtime messages, and read receipts through the proxy.
7. Test billing creation and database constraints with M-Pesa disabled.
8. Test resource limits, restart behavior, and volume persistence.
9. Complete one controlled Contabo Auto Backup restore test while all validation data is disposable.
10. Verify external monitoring and alerts.
11. Run controlled concurrency/load tests appropriate to the expected launch traffic.

### Phase 7: Cut Over Frontend and Integrations

1. Announce the fresh-data reset and maintenance window.
2. Take a final Aiven backup for temporary rollback/reference without importing it.
3. Confirm the final Contabo database is empty and infrastructure checks pass.
4. Configure the production API hostname and TLS.
5. Update the frontend API and WebSocket environment variables.
6. Redeploy the frontend if build-time values changed.
7. Update CORS and frontend/reset-link URLs.
8. Update sandbox M-Pesa callback configuration only when callback testing is approved.
9. Run production smoke tests before opening normal use.
10. Keep Render and Aiven unchanged during the approved observation period.

### Phase 8: Acceptance and Retirement

1. Observe availability, latency, JVM memory, PostgreSQL memory/connections, disk, backups, and errors.
2. Confirm that a new Contabo Auto Backup recovery point exists after cutover and that its status is successful.
3. Obtain explicit acceptance of the Contabo deployment.
4. Remove active frontend and callback dependencies on Render.
5. Remove Aiven/Render credentials from active configuration.
6. Retire Render and Aiven only after the observation period and rollback decision.
7. Update `DEVELOPMENT_CONTEXT.md` with the verified final architecture without overwriting unrelated user changes.

## Validation Matrix

### Infrastructure

- Only ports 80 and 443 are publicly reachable, plus approved restricted SSH.
- Ports 5432 and 8080 are not publicly reachable.
- The reverse proxy serves a valid trusted certificate.
- WebSocket upgrade and long-lived connection behavior work.
- Restarting the backend does not restart or remove PostgreSQL data.
- Recreating the PostgreSQL container preserves its volume.
- Docker and system logs rotate.

### Resource Boundaries

- Infrastructure remains within the planned 1.5 GB normal budget.
- PostgreSQL cannot exceed its 2 GB container limit.
- LawConnect cannot exceed its 1.5 GB container limit.
- Effective JVM maximum heap is approximately 1 GB or less as approved during testing.
- Normal operation leaves substantial reclaimable cache/headroom.
- No sustained swap activity occurs.
- No OOM kills occur during startup, migration, backup, smoke tests, or expected concurrency.

### Schema and Persistence

- V1 and V2 apply successfully to the empty database.
- Hibernate validation passes.
- Second startup leaves the schema unchanged.
- Billing tables, indexes, and constraints exist.
- PostgreSQL volume persists through container replacement.
- No Aiven records appear.

### Application

- Authentication and token lifecycle work.
- Profiles and advocate discovery work.
- Representation request and case workflows work.
- Case updates and Cloudinary-backed document metadata work.
- Chat REST and STOMP/WebSocket behavior work.
- Billing operates with M-Pesa disabled by default.
- Approved sandbox callback and reconciliation testing succeeds after callback configuration changes.

### Backup and Recovery

- Contabo Auto Backup is enabled and visible in the control panel.
- A recent provider backup exists.
- Up to 10 daily recovery points are available according to the purchased service.
- One controlled pre-production full-VPS restore succeeds.
- Restored PostgreSQL starts and passes schema/application validation.
- The measured restoration time supports or revises the stated 4-to-8-hour RTO.
- Restore documentation covers the full-VPS overwrite procedure and post-restore checks.
- Backup failure and stale-backup conditions alert an operator.

## Risks and Mitigations

### Single Failure Domain

Risk: One VPS failure takes down the proxy, backend, and database.

Mitigation: Contabo Auto Backup, tested full-VPS restoration, infrastructure documentation, external monitoring, and explicit acceptance of the 24-hour RPO and 4-to-8-hour RTO.

### Shared CPU Variability

Risk: Core VPS CPU performance may vary due to shared host contention.

Mitigation: Monitor CPU steal/load and API/database latency; move to a performance or dedicated plan when measured behavior requires it.

### Memory Contention

Risk: Java, PostgreSQL, Docker, backups, and future services compete for RAM.

Mitigation: Hard container limits, bounded JVM heap, conservative PostgreSQL tuning, no future project before measurement, and at least 2 GB future residual headroom.

### Disk Exhaustion

Risk: PostgreSQL growth, Docker layers, logs, and temporary deployment files consume the 200 GB disk.

Mitigation: Disk alerts, log rotation, controlled cleanup, Contabo Auto Backup status monitoring, and capacity review before 80% usage.

### Backup Inconsistency

Risk: A VPS image backup exists but PostgreSQL cannot be restored consistently.

Mitigation: Perform a controlled full-VPS restoration before production cutover and verify PostgreSQL, Flyway, Hibernate, and representative application reads/writes. Accept that no independent PostgreSQL backup exists in the initial release.

### Backup Provider Concentration

Risk: The live server and the only backups are controlled through the same Contabo provider/account boundary.

Mitigation: Protect the Contabo account with strong unique credentials and MFA, restrict account access, monitor backup status, preserve infrastructure code and application images outside Contabo, and explicitly accept that a Contabo account/provider failure may exceed the RTO or prevent recovery.

### Daily Recovery Gap

Risk: Up to approximately 24 hours of users, cases, messages, bills, payment state, and ledger activity may be lost.

Mitigation: Make the 24-hour RPO explicit to stakeholders, keep M-Pesa sandbox-only under the current release boundary, and require a new approved backup-hardening specification before the loss window becomes unacceptable.

### Bad Deployment or Migration

Risk: A new image or migration prevents startup.

Mitigation: CI tests, immutable version tags, pre-cutover validation, migration review, health checks, previous image retention, and maintenance-window rollback.

### Callback and WebSocket Proxy Errors

Risk: Reverse-proxy configuration breaks STOMP connections, document uploads, or M-Pesa callbacks.

Mitigation: Explicit proxy tests for upgrade headers, timeouts, payload limits, callback paths, and HTTPS behavior before cutover.

### Fresh-Data Misunderstanding

Risk: Users expect Aiven accounts and legal records to remain available.

Mitigation: Explicit stakeholder acceptance and clear communication that Contabo starts fresh.

### Cross-Border Data Obligations

Risk: Hosting Kenyan personal and potentially sensitive legal data outside Kenya creates legal and contractual obligations.

Mitigation: Select and document the hosting jurisdiction, execute appropriate processor/data-transfer terms, document safeguards and lawful basis, and obtain professional compliance review before handling production data.

## Rollback Plan

### Before Public Writes on Contabo

- Restore the frontend API/WebSocket configuration to Render.
- Restore any callback configuration to Render.
- Redeploy the frontend if required.
- Confirm Render and Aiven startup and core behavior.
- Keep Contabo available for diagnosis without deleting its volumes or backups.

This rollback is safe only while no required production records exist exclusively on Contabo.

### After Public Writes Begin on Contabo

- Aiven is no longer a current-data rollback target.
- Switching back to Aiven loses Contabo-only users, cases, chats, and financial records.
- Recover from an available Contabo Auto Backup recovery point, accepting that all changes after that recovery point may be lost, or use a separately approved data-transfer/recovery plan.
- Do not perform an unplanned provider rollback that discards legal or financial records.

## Documentation Changes Expected During Implementation

- Add production Compose and deployment environment templates without secrets.
- Update `.env.docker.example` to remove provider-specific Aiven/Render assumptions where appropriate.
- Update `DOCKER.md` with the Contabo deployment and restore workflow.
- Update `DEVELOPMENT_CONTEXT.md` only after deployment is verified, preserving current unrelated modifications.
- Keep real IP addresses, passwords, API keys, callback tokens, and private operational details out of committed documentation.
- Preserve this specification as the approved design record rather than converting it into a secret-bearing runbook.

## Acceptance Criteria

- The purchased Contabo Cloud VPS 6 matches the approved checkout details and has Auto Backup enabled.
- Ubuntu, Docker, Compose, firewalling, reverse proxy, monitoring, and backup scheduling are configured securely.
- The 12 GB RAM plan is represented by the approved 1.5 GB infrastructure, 2 GB PostgreSQL, 1.5 GB LawConnect, and 7 GB cache/headroom budgets.
- PostgreSQL and LawConnect have enforced 2 GB and 1.5 GB container limits respectively.
- The JVM maximum heap leaves sufficient non-heap room within the 1.5 GB container.
- PostgreSQL is not exposed publicly.
- Spring Boot port 8080 is not exposed publicly.
- HTTPS and WebSocket traffic work through the reverse proxy.
- The frontend communicates successfully with the Contabo API and WebSocket endpoint.
- The empty PostgreSQL database is initialized by V1 and V2.
- Hibernate `ddl-auto: validate` passes.
- Hikari starts with maximum pool size 3 and minimum idle 1.
- The functional validation matrix passes.
- No Aiven data is copied.
- M-Pesa remains disabled by default and sandbox-only when enabled for approved testing.
- Contabo Auto Backup is the recorded and accepted sole initial backup destination.
- The accepted initial retention is up to 10 daily recovery points.
- The accepted initial RPO is approximately 24 hours.
- The accepted initial RTO is 4 to 8 hours, subject to revision after the timed restore test.
- At least one controlled full-VPS Auto Backup restore succeeds before production cutover.
- PostgreSQL, Flyway, Hibernate, and representative application behavior pass after that restore.
- External monitoring and disk/memory/backup alerts are active.
- No secrets are committed or baked into images.
- The future project is not deployed under this specification.
- Render and Aiven are retired only after explicit post-cutover acceptance.

## Approval Gate

Implementation must not begin until this specification is explicitly approved.

Approval must also confirm:

- The final Contabo checkout, contract term, renewal price, Auto Backup inclusion, and location.
- The selected Ubuntu LTS release.
- Nginx as the reverse proxy.
- The API hostname and DNS provider.
- The accepted loss of all existing Aiven application data in the fresh environment.
- Acceptance of Contabo Auto Backup as the sole initial destination, up to 10 days of retention, an approximately 24-hour RPO, and a 4-to-8-hour RTO.
- The external monitoring approach.
- The Render/Aiven observation period before retirement.
- The maintenance-window and rollback decision owners.
