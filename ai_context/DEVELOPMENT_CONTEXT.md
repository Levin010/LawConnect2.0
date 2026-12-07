# LawConnect 2.0 Development Context

## 1. Project Overview

LawConnect 2.0 is a full-stack legal services platform for clients, advocates, and administrators. It allows users to register and authenticate, maintain role-specific profiles, browse advocates, submit legal representation requests, convert accepted requests into legal cases, track case progress, attach documents to case updates, communicate through realtime one-to-one chat, issue immutable case bills, collect verified M-Pesa payments, and track advocate earnings and payout requests. The backend is a Java 21 Spring Boot 3.5 API with Spring Security, JWT access tokens, refresh-token rotation, PostgreSQL persistence through Spring Data JPA, Flyway migrations, Cloudinary-backed file uploads, email-driven password reset, STOMP WebSocket messaging, and a sandbox-only Daraja integration boundary. The frontend is a Next.js 16 / React 19 application using Redux Toolkit, RTK Query, Tailwind CSS, local token persistence, protected API calls through a `/api` rewrite, and STOMP clients for realtime chat. The browser talks to protected REST endpoints for normal application state, sends JWTs through the `Authorization` header, connects to `/ws` for WebSocket messaging, stores case, billing, ledger, payout, and message state in PostgreSQL, and uses Cloudinary URLs or profile image payloads to display uploaded media.

**Spec-driven development**

All non-trivial features, enhancements, refactors, or architectural changes must follow a spec-driven development workflow.

Before writing implementation code:

1. Read the relevant project documentation and existing code of target area to understand the current architecture.
2. Create a specification document describing the proposed change.
3. Never overwrite an existing specification. If a specification already exists, create a new one using the format:
   - `spec_<feature-name>.md`
   - Examples:
     - `spec_chat_archiving.md`
     - `spec_password_reset_v2.md`
     - `spec_case_notifications.md`
4. The specification should be reviewed against the existing architecture before implementation begins.
5. Only begin implementation after the specification is complete.

Each specification should include, where applicable:

- Feature
- Goals
- Functional Requirements
- Data Model Changes
- API Contracts
- UI/UX Changes
- Implementation Plan
- Acceptance criteria

### Specification Required

A specification is required for:

- New features
- Feature enhancements
- Architectural changes
- Database changes
- API changes
- Authentication or authorization changes
- UI workflows
- Performance optimizations
- Refactors affecting multiple modules

A specification is NOT required for:

- Typo fixes
- Formatting changes
- Small bug fixes
- Comments
- Dependency version bumps
- Simple one-file fixes with no behavioral change

### Recommended Workflow

1. Inspect the current relevant component and nearby patterns.
2. Search for existing specifications related to the feature.
3. Create a new specification document (`spec_<feature>.md`) if none exists for the proposed work.
4. Keep the smallest possible component boundary that matches the existing structure.
5. Produce an implementation plan for human approval.
6. Implement the feature incrementally.

## 2. Project Structure

The actual repository has two main applications: `server` for the Spring Boot backend and `client` for the Next.js frontend.

```txt
LawConnect2.0/
|-- .env.docker                                      <- Local Docker environment values; contains secrets and should stay private.
|-- .env.docker.example                              <- Template for Docker environment variables.
|-- .git/                                            <- Git repository metadata; not expanded because it is VCS internals, not project source.
|-- .gitignore                                       <- Root Git ignore rules.
|-- DOCKER.md                                        <- Docker setup and run instructions.
|-- docker-compose.yml                               <- Compose file for the Next.js client and Spring Boot server containers.
|-- .vscode/
|   `-- settings.json                                <- Workspace editor settings.
|-- ai_context/
|   `-- DEVELOPMENT_CONTEXT.md                       <- Developer/AI Agent onboarding and architecture documentation.
|-- client/
|   |-- .next/                                       <- Generated Next.js build output; not expanded because it is build output.
|   |-- .dockerignore                                <- Files excluded from frontend Docker build context.
|   |-- .env                                         <- Local frontend environment variables; contains local config/secrets.
|   |-- .gitignore                                   <- Frontend-specific Git ignore rules.
|   |-- Dockerfile                                   <- Multi-stage standalone Next.js container build.
|   |-- README.md                                    <- Default/frontend project README.
|   |-- eslint.config.mjs                            <- ESLint configuration for the frontend.
|   |-- next-env.d.ts                                <- Next.js generated TypeScript environment declarations.
|   |-- next.config.ts                               <- Next.js standalone output, Cloudinary image config, and API rewrites.
|   |-- node_modules/                                <- Installed npm dependencies; not expanded because it is vendor output.
|   |-- package-lock.json                            <- Locked npm dependency graph.
|   |-- package.json                                 <- Frontend dependencies and npm scripts.
|   |-- postcss.config.mjs                           <- PostCSS/Tailwind processing configuration.
|   |-- tsconfig.json                                <- Frontend TypeScript compiler options.
|   |-- tsconfig.tsbuildinfo                         <- TypeScript incremental build cache metadata.
|   |-- app/
|   |   |-- favicon.ico                               <- Browser favicon asset.
|   |   |-- globals.css                               <- Global styles and Tailwind CSS imports.
|   |   |-- layout.tsx                                <- Root app layout and provider wrapper.
|   |   |-- page.tsx                                  <- Public landing page.
|   |   |-- forgot-password/
|   |   |   `-- page.tsx                              <- Forgot-password route page.
|   |   |-- login/
|   |   |   `-- page.tsx                              <- Login route page.
|   |   |-- reset-password/
|   |   |   `-- page.tsx                              <- Password-reset completion route page.
|   |   |-- signup/
|   |   |   `-- page.tsx                              <- Signup route page.
|   |   |-- advocate/
|   |   |   |-- layout.tsx                             <- Advocate route layout and user-id hydration.
|   |   |   |-- cases/
|   |   |   |   |-- page.tsx                             <- Advocate cases listing page.
|   |   |   |   |-- [id]/
|   |   |   |   |   `-- page.tsx                          <- Advocate case detail page.
|   |   |   |   `-- new/
|   |   |   |       `-- page.tsx                          <- Standalone advocate case creation page.
|   |   |   |-- chat/
|   |   |   |   `-- [userId]/
|   |   |   |       `-- page.tsx                          <- Advocate one-to-one chat page.
|   |   |   |-- chats/
|   |   |   |   `-- page.tsx                              <- Advocate chat inbox page.
|   |   |   |-- dashboard/
|   |   |   |   `-- page.tsx                              <- Advocate dashboard page.
|   |   |   |-- profile/
|   |   |   |   `-- page.tsx                              <- Advocate profile page.
|   |   |   `-- requests/
|   |   |       `-- page.tsx                              <- Incoming representation requests page.
|   |   |-- advocates/
|   |   |   |-- page.tsx                                  <- Public advocate search/listing page.
|   |   |   `-- [username]/
|   |   |       `-- page.tsx                              <- Public advocate detail page.
|   |   `-- client/
|   |       |-- cases/
|   |       |   |-- page.tsx                                  <- Client cases listing page.
|   |       |   `-- [id]/
|   |       |       `-- page.tsx                              <- Client case detail page.
|   |       |-- chat/
|   |       |   `-- [userId]/
|   |       |       `-- page.tsx                              <- Client one-to-one chat page.
|   |       |-- chats/
|   |       |   `-- page.tsx                                  <- Client chat inbox page.
|   |       |-- dashboard/
|   |       |   `-- page.tsx                                  <- Client dashboard page.
|   |       |-- profile/
|   |       |   `-- page.tsx                                  <- Client profile page.
|   |       `-- requests/
|   |           `-- page.tsx                              <- Client sent representation requests page.
|   |-- components/
|   |   |-- Categories.tsx                            <- Landing-page legal categories section.
|   |   |-- Footer.tsx                                <- Site footer component.
|   |   |-- HeroSection.tsx                           <- Landing-page hero section.
|   |   |-- HowItWorks.tsx                            <- Landing-page process explainer section.
|   |   |-- Navbar.tsx                                <- Public navigation component.
|   |   |-- advocate/
|   |   |   |-- AdvocateNavbar.tsx                       <- Advocate navigation component.
|   |   |   |-- DashboardStats.tsx                        <- Advocate dashboard statistic cards.
|   |   |   |-- OpenCasesTable.tsx                        <- Advocate open-cases dashboard table.
|   |   |   |-- cases/
|   |   |   |   |-- CaseCard.tsx                            <- Advocate case summary card.
|   |   |   |   |-- CaseDetail.tsx                          <- Advocate case detail view.
|   |   |   |   |-- CaseUpdateModal.tsx                     <- Advocate case-update creation/edit modal.
|   |   |   |   |-- CaseUpdates.tsx                         <- Advocate case updates timeline.
|   |   |   |   |-- CasesList.tsx                           <- Advocate cases list component.
|   |   |   |   |-- DocumentRepository.tsx                  <- Advocate case document listing.
|   |   |   |   |-- EditCaseModal.tsx                       <- Advocate case editing modal.
|   |   |   |   `-- StandaloneCaseForm.tsx                <- Advocate standalone case creation form.
|   |   |   |-- profile/
|   |   |   |   |-- ProfileForm.tsx                         <- Advocate profile form and update UI.
|   |   |   |   `-- ProfilePicture.tsx                    <- Advocate Cloudinary profile-image uploader.
|   |   |   `-- requests/
|   |   |       |-- LaunchCaseModal.tsx                     <- Converts accepted requests into legal cases.
|   |   |       `-- ReceivedRequestsList.tsx             <- Advocate incoming requests list.
|   |   |-- advocates/
|   |   |   |-- AdvocateCard.tsx                         <- Public advocate result card.
|   |   |   |-- AdvocateSearch.tsx                       <- Public advocate filtering/search component.
|   |   |   `-- view/
|   |   |       |-- AdvocateDetail.tsx                       <- Advocate public detail information.
|   |   |       |-- AdvocateView.tsx                         <- Public advocate profile page composition.
|   |   |       |-- PostReview.tsx                           <- Frontend review submission UI.
|   |   |       |-- RepresentationRequest.tsx                <- Client representation-request form.
|   |   |       `-- ReviewsList.tsx                         <- Frontend advocate reviews list UI.
|   |   |-- chat/
|   |   |   |-- ChatPage.tsx                             <- Chat page wrapper for role-specific routes.
|   |   |   |-- ChatView.tsx                             <- Conversation UI with optimistic sending and read icons.
|   |   |   `-- ChatsListPage.tsx                        <- Global inbox list with previews and unread badges.
|   |   |-- client/
|   |   |   |-- DashboardStats.tsx                       <- Client dashboard statistic cards.
|   |   |   |-- OpenCasesTable.tsx                       <- Client open-cases dashboard table.
|   |   |   |-- cases/
|   |   |   |   |-- CaseCard.tsx                            <- Client case summary card.
|   |   |   |   |-- CaseDetail.tsx                          <- Client case detail view.
|   |   |   |   |-- CaseUpdates.tsx                         <- Client case updates timeline.
|   |   |   |   |-- CasesList.tsx                           <- Client cases list component.
|   |   |   |   `-- ViewUpdateModal.tsx                   <- Client read-only case-update modal.
|   |   |   |-- profile/
|   |   |   |   |-- ProfileForm.tsx                         <- Client profile form and update UI.
|   |   |   |   `-- ProfilePicture.tsx                    <- Client profile image picker/base64 reader.
|   |   |   `-- requests/
|   |   |       `-- SentRequestsList.tsx                 <- Client sent representation requests list.
|   |   |-- login/
|   |   |   |-- LoginForm.tsx                            <- Login form, JWT decode, and role redirect.
|   |   |   `-- LogoutButton.tsx                         <- Logout button and auth-state clearing.
|   |   |-- password-reset/
|   |   |   |-- ForgotPasswordForm.tsx                   <- Password reset request form.
|   |   |   `-- ResetPasswordForm.tsx                    <- Password reset completion form.
|   |   |-- providers/
|   |   |   |-- AuthHydrator.tsx                         <- Restores current user id from `/users/me`.
|   |   |   `-- StoreProvider.tsx                       <- Redux store provider.
|   |   `-- signup/
|   |       `-- SignUpForm.tsx                         <- Signup form with client-side validation.
|   |-- hooks/
|   |   `-- useChat.ts                                <- STOMP WebSocket hook for messages and read receipts.
|   |-- lib/
|   |   |-- auth.ts                                    <- Token storage, JWT decoding, and expiry helpers.
|   |   `-- user.ts                                    <- User display-name helper functions.
|   |-- public/
|   |   |-- file.svg                                   <- Default Next.js file icon asset.
|   |   |-- globe.svg                                  <- Default Next.js globe icon asset.
|   |   |-- next.svg                                   <- Default Next.js logo asset.
|   |   |-- vercel.svg                                 <- Default Vercel logo asset.
|   |   |-- window.svg                                 <- Default Next.js window icon asset.
|   |   `-- images/
|   |       |-- hero_bg.png                               <- Landing page background image.
|   |       `-- lawconnect_logo.png                       <- LawConnect logo image.
|   `-- store/
|       |-- index.ts                                    <- Redux store setup and typed store exports.
|       |-- api/
|       |   |-- advocateApi.ts                            <- Advocate/profile/request/case/update RTK Query endpoints.
|       |   |-- authApi.ts                                <- Login, register, logout, refresh, and password-reset endpoints.
|       |   |-- baseApi.ts                                <- Shared RTK Query base query with auth header and refresh retry.
|       |   |-- chatApi.ts                                <- Chat history, inbox, unread, read, and current-user endpoints.
|       |   `-- clientApi.ts                              <- Client profile, request, review, and case RTK Query endpoints.
|       `-- slices/
|           `-- authSlice.ts                            <- Redux auth state, token persistence, and logout reducers.
`-- server/
    |-- .dockerignore                                  <- Files excluded from backend Docker build context.
    |-- .env                                           <- Local backend environment variables; contains local config/secrets.
    |-- .gitattributes                                 <- Git line-ending and attribute rules for the backend.
    |-- .gitignore                                     <- Backend-specific Git ignore rules.
    |-- Dockerfile                                     <- Multi-stage Maven build and Java runtime image.
    |-- mvnw                                           <- Unix Maven wrapper script.
    |-- mvnw.cmd                                       <- Windows Maven wrapper script.
    |-- pom.xml                                        <- Spring Boot dependencies and build configuration.
    |-- target/                                        <- Generated Maven build output; not expanded because it is build output.
    |-- .idea/
    |   |-- .gitignore                                  <- IntelliJ project ignore rules.
    |   |-- compiler.xml                                <- IntelliJ compiler settings.
    |   |-- encodings.xml                               <- IntelliJ file encoding settings.
    |   |-- jarRepositories.xml                         <- IntelliJ Maven repository settings.
    |   |-- misc.xml                                    <- IntelliJ project metadata.
    |   |-- vcs.xml                                     <- IntelliJ VCS mapping settings.
    |   |-- workspace.xml                               <- IntelliJ workspace metadata.
    |   `-- inspectionProfiles/
    |       `-- Project_Default.xml                     <- IntelliJ inspection profile.
    |-- .mvn/
    |   `-- wrapper/
    |       `-- maven-wrapper.properties                <- Maven wrapper distribution configuration.
    `-- src/
        |-- main/
        |   |-- java/
        |   |   `-- com/
        |   |       `-- lawconnect/
        |   |           `-- server/
        |   |               |-- ServerApplication.java  <- Spring Boot backend entry point.
        |   |               |-- config/
        |   |               |   |-- CloudinaryConfig.java <- Cloudinary client bean configuration.
        |   |               |   |-- CORSFilter.java      <- Global CORS filter bean.
        |   |               |   |-- JwtAuthenticationFilter.java <- JWT validation filter for REST requests.
        |   |               |   |-- PasswordConfig.java  <- Password encoder bean configuration.
        |   |               |   |-- TokenProvider.java   <- JWT creation, parsing, and validation logic.
        |   |               |   |-- UnauthorizedEntryPoint.java <- 401 handler for unauthenticated requests.
        |   |               |   |-- WebSecurityConfig.java <- Spring Security route, CORS, CSRF, and stateless-session config.
        |   |               |   |-- WebSocketAuthInterceptor.java <- STOMP CONNECT JWT authentication.
        |   |               |   |-- WebSocketConfig.java <- STOMP endpoint, broker, and user-queue configuration.
        |   |               |   `-- WsDebugFilter.java <- WebSocket request debugging filter.
        |   |               |-- controller/
        |   |               |   |-- CaseUpdateController.java <- Case update and document REST endpoints.
        |   |               |   |-- ChatController.java <- Chat STOMP handler and chat REST endpoints.
        |   |               |   |-- LegalCaseController.java <- Legal case CRUD/status/dashboard endpoints.
        |   |               |   |-- ProfileController.java <- Client and advocate profile endpoints.
        |   |               |   |-- RepresentationRequestController.java <- Representation request lifecycle endpoints.
        |   |               |   `-- UserController.java <- Auth, user lookup, token refresh, logout, and password reset endpoints.
        |   |               |-- dto/
        |   |               |   |-- AdvocateProfileDto.java <- Advocate profile request/response payload.
        |   |               |   |-- AuthToken.java <- Access-token and refresh-token response payload.
        |   |               |   |-- CaseUpdateDto.java <- Case update data transfer object.
        |   |               |   |-- ChatInboxItemDto.java <- Chat inbox row response object.
        |   |               |   |-- ChatInboxProjection.java <- Native-query projection for chat inbox rows.
        |   |               |   |-- ChatMessageDto.java <- Chat message request/response payload.
        |   |               |   |-- ClientProfileDto.java <- Client profile request/response payload.
        |   |               |   |-- DashboardStats.java <- Dashboard metric response object.
        |   |               |   |-- ForgotPasswordRequest.java <- Forgot-password request payload.
        |   |               |   |-- LegalCaseDto.java <- Legal case create/update payload.
        |   |               |   |-- LoginUser.java <- Login credentials payload.
        |   |               |   |-- ReadReceiptDto.java <- Chat read-receipt payload.
        |   |               |   |-- RefreshTokenRequest.java <- Refresh-token request payload.
        |   |               |   |-- RepresentationRequestDto.java <- Representation-request submission payload.
        |   |               |   |-- ResetPasswordRequest.java <- Password-reset completion payload.
        |   |               |   `-- UserDto.java <- Registration/user transfer object.
        |   |               |-- exception/
        |   |               |   `-- GlobalExceptionHandler.java <- Central validation, runtime, and upload error responses.
        |   |               |-- model/
        |   |               |   |-- AdvocateProfile.java <- Advocate profile JPA entity.
        |   |               |   |-- BlacklistedToken.java <- Logged-out access-token blacklist entity.
        |   |               |   |-- CaseStatus.java <- Legal case status enum.
        |   |               |   |-- CaseUpdate.java <- Case update/timeline JPA entity.
        |   |               |   |-- CaseUpdateDocument.java <- Case-update document metadata JPA entity.
        |   |               |   |-- ChatMessage.java <- Persisted chat message JPA entity.
        |   |               |   |-- ClientProfile.java <- Client profile JPA entity.
        |   |               |   |-- ClientRole.java <- Client party-role enum.
        |   |               |   |-- LegalCase.java <- Legal case JPA entity.
        |   |               |   |-- PasswordResetToken.java <- Password reset token JPA entity.
        |   |               |   |-- RefreshToken.java <- Refresh-token JPA entity.
        |   |               |   |-- RepresentationRequest.java <- Representation request JPA entity.
        |   |               |   |-- RequestStatus.java <- Representation request status enum.
        |   |               |   |-- Role.java <- User role enum.
        |   |               |   `-- User.java <- Core user/account JPA entity.
        |   |               |-- repository/
        |   |               |   |-- AdvocateProfileRepository.java <- Advocate profile persistence and search queries.
        |   |               |   |-- BlacklistedTokenRepository.java <- Access-token blacklist persistence.
        |   |               |   |-- CaseUpdateDocumentRepository.java <- Case-update document persistence.
        |   |               |   |-- CaseUpdateRepository.java <- Case update persistence.
        |   |               |   |-- ChatMessageRepository.java <- Chat message persistence, unread counts, and inbox query.
        |   |               |   |-- ClientProfileRepository.java <- Client profile persistence.
        |   |               |   |-- LegalCaseRepository.java <- Legal case persistence and dashboard count queries.
        |   |               |   |-- PasswordResetTokenRepository.java <- Password reset token persistence and cleanup queries.
        |   |               |   |-- RefreshTokenRepository.java <- Refresh-token persistence and cleanup queries.
        |   |               |   |-- RepresentationRequestRepository.java <- Representation request persistence.
        |   |               |   `-- UserRepository.java <- User lookup and persistence.
        |   |               |-- scheduler/
        |   |               |   `-- TokenCleanupScheduler.java <- Scheduled expired/revoked refresh-token cleanup.
        |   |               `-- service/
        |   |                   |-- CaseUpdateService.java <- Case update service contract.
        |   |                   |-- ChatMessageService.java <- Chat message service contract.
        |   |                   |-- CloudinaryService.java <- Cloudinary upload service.
        |   |                   |-- LegalCaseService.java <- Legal case service contract.
        |   |                   |-- PasswordResetEmailService.java <- Password reset email sender contract.
        |   |                   |-- PasswordResetRateLimiter.java <- Password reset rate limiter contract.
        |   |                   |-- PasswordResetService.java <- Password reset service contract.
        |   |                   |-- ProfileService.java <- Profile service contract.
        |   |                   |-- RefreshTokenService.java <- Refresh-token service contract.
        |   |                   |-- RepresentationRequestService.java <- Representation request service contract.
        |   |                   |-- UserService.java <- User lookup/registration service contract.
        |   |                   `-- impl/
        |   |                       |-- CaseUpdateServiceImpl.java <- Case update, ownership check, and document upload logic.
        |   |                       |-- ChatMessageServiceImpl.java <- Message persistence, inbox mapping, unread/read-receipt logic.
        |   |                       |-- InMemoryPasswordResetRateLimiter.java <- In-memory password reset throttling.
        |   |                       |-- LegalCaseServiceImpl.java <- Legal case creation, update, status, list, and dashboard logic.
        |   |                       |-- PasswordResetServiceImpl.java <- Secure token generation, hashing, expiry, and password update logic.
        |   |                       |-- ProfileServiceImpl.java <- Client/advocate profile update and search logic.
        |   |                       |-- RefreshTokenServiceImpl.java <- Refresh-token creation, rotation, revocation, and cleanup logic.
        |   |                       |-- RepresentationRequestServiceImpl.java <- Representation request creation, lookup, and status logic.
        |   |                       |-- SmtpPasswordResetEmailService.java <- SMTP password reset email sender.
        |   |                       `-- UserServiceImpl.java <- User registration, BCrypt hashing, and UserDetails loading.
        |   |-- resources/
        |   |   |-- application-docker.yaml                 <- Docker Spring profile overrides.
        |   |   |-- application.yaml                        <- Main Spring configuration and env variable bindings.
        |   |   `-- db/
        |   |       `-- migration/
        |   |           `-- V1__initial_schema.sql           <- Flyway initial PostgreSQL schema with tables, constraints, and indexes.
        `-- test/
            `-- java/
                `-- com/
                    `-- lawconnect/
                        `-- server/
                            |-- ServerApplicationTests.java       <- Spring Boot context test.
                            |-- TestServerApplication.java        <- Test application bootstrap class.
                            `-- TestcontainersConfiguration.java  <- Testcontainers PostgreSQL test configuration.
```

### Backend Package Map

| Package | Purpose |
| --- | --- |
| `config` | Wires Spring Security, JWT generation/validation, CORS, WebSocket/STOMP authentication, password encoding, and Cloudinary client configuration. |
| `controller` | Defines HTTP and STOMP entry points for users/auth, profiles, requests, cases, updates, and chat. |
| `dto` | Keeps transport payloads separate from persistence entities and holds projection interfaces such as `ChatInboxProjection`. |
| `exception` | Converts validation errors, runtime failures, and upload size failures into API responses. |
| `model` | Contains the JPA domain model: users, profiles, representation requests, legal cases, updates, documents, messages, tokens, and enums. |
| `repository` | Encapsulates database access through Spring Data JPA and native queries for chat inbox performance. |
| `service` / `service.impl` | Holds business logic so controllers remain thin and security-sensitive logic stays centralized. |
| `scheduler` | Cleans expired/revoked refresh tokens on a schedule. |

## 3. Module Documentation

### A. Application Bootstrap

**Purpose:** Bootstrap the backend API, load environment-specific configuration, initialize Spring beans, and expose the frontend application.

**Main responsibilities:**

- `server/src/main/java/com/lawconnect/server/ServerApplication.java` starts the Spring Boot application.
- `server/src/main/resources/application.yaml` loads database, JWT, mail, Flyway, CORS, frontend URL, Cloudinary, JPA, and server-port settings from environment variables.
- `server/src/main/resources/application-docker.yaml` activates when `SPRING_PROFILES_ACTIVE=docker` and adjusts Docker-specific defaults.
- `client/app/layout.tsx` and `components/providers/StoreProvider.tsx` initialize the React/Redux frontend shell.
- `client/next.config.ts` rewrites frontend `/api/:path*` requests to `SERVER_API_URL` or `NEXT_PUBLIC_API_URL`.

**How backend and frontend connect:** Frontend RTK Query calls target `/api/...`. Next.js rewrites those calls to the Spring Boot server, so components can call stable relative URLs while deployment-specific server URLs remain in env variables. The backend reads the same style of env-driven configuration for PostgreSQL, JWT signing, CORS, Cloudinary, email, and frontend reset-link URLs.

**Technical decisions and why:**

- Environment variables are used for secrets and deployment-specific values so database credentials, JWT signing keys, mail passwords, and Cloudinary keys are not hardcoded.
- Spring profile separation allows the Docker runtime to keep different defaults without changing normal local development.
- Central bootstrap matters because security, CORS, WebSocket, Flyway, JPA, and file upload behavior must agree at startup. A broken env var can otherwise produce runtime failures that are difficult to diagnose.

**Security considerations:** `.env.docker` contains secrets and should not be committed publicly. `application.yaml` currently enables `jpa.show-sql: true`, which is useful during development but should generally be disabled in production to reduce log noise and avoid accidental sensitive data exposure.

**Known limitations / improvements:** The frontend has no visible `middleware.ts`, so route protection appears to rely mainly on client-side state and backend authorization. Backend enforcement is present and should remain the source of truth.

### B. Authentication, Signup, Login, Logout, Password Reset

**Purpose:** Authenticate users, issue JWT access tokens and refresh tokens, register clients/advocates, log users out, and reset passwords safely.

**Key backend files:**

- `UserController.java` exposes `/users/register`, `/users/auth`, `/users/logout`, `/users/refresh`, `/users/forgot-password`, `/users/reset-password`, and `/users/me`.
- `UserServiceImpl.java` hashes passwords with `BCryptPasswordEncoder` and loads users for Spring Security with `ROLE_...` authorities.
- `TokenProvider.java` creates and validates signed JWTs containing the username and role claim.
- `RefreshTokenServiceImpl.java` creates, rotates, revokes, and deletes refresh tokens.
- `PasswordResetServiceImpl.java` creates secure reset tokens, hashes reset tokens before storage, expires them after 30 minutes, and invalidates active reset tokens after use.
- `BlacklistedToken`, `RefreshToken`, and `PasswordResetToken` persist token state.

**Key frontend files:**

- `components/signup/SignUpForm.tsx` validates signup inputs and calls `useRegisterMutation`.
- `components/login/LoginForm.tsx` calls `useLoginMutation`, decodes the JWT, saves credentials, and redirects by role.
- `components/password-reset/ForgotPasswordForm.tsx` and `ResetPasswordForm.tsx` call password reset endpoints.
- `store/api/authApi.ts` defines auth RTK Query mutations.
- `store/slices/authSlice.ts` stores token, refresh token, username, role, user id, and auth status.
- `lib/auth.ts` stores tokens in `localStorage` and decodes JWT claims.
- `store/api/baseApi.ts` attaches `Authorization: Bearer <token>` and performs refresh on 401 responses.

**Flow:** The signup form sends `UserDto`-compatible data to `/users/register`; the backend maps it to `User`, hashes the password, and saves the user. Login posts credentials to `/users/auth`; Spring AuthenticationManager verifies the password, `TokenProvider` creates an access token, `RefreshTokenServiceImpl` creates a refresh token, and the frontend stores both. Protected requests include the access token. When an API call returns 401, `baseApi.ts` attempts `/users/refresh`; the backend rotates the refresh token and returns a new pair. Logout blacklists the current access token when possible and revokes the provided refresh token.

**Technical decisions and why:**

- JWT suits the separated frontend/backend architecture because the API can remain stateless for access-token validation.
- Password hashing is required because plain-text passwords would make any database exposure catastrophic.
- DTOs keep auth payloads explicit and avoid exposing persistence entities directly.
- Password reset tokens expire and are stored as hashes so a leaked database row is not immediately usable as a reset link.
- Auth logic belongs in services and config because controllers should coordinate requests, not own security rules.

**Security considerations:** Access tokens are blacklisted on logout, refresh tokens are rotated, and password changes invalidate older refresh tokens/access tokens by comparing token creation/issue time with `passwordChangedAt`. Tokens are stored in `localStorage`, which is simple but vulnerable to token theft if XSS is introduced; HTTP-only cookies would be a stronger future option.

**Known limitations / improvements:** Signup has strong client-side validation, but backend DTO validation should be checked and extended wherever rules are only enforced in React.

### C. Security Infrastructure

**Purpose:** Centralize authentication, authorization, stateless session policy, public routes, protected routes, and unauthenticated error handling.

**Key files/classes:**

- `WebSecurityConfig.java`
- `JwtAuthenticationFilter.java`
- `TokenProvider.java`
- `UnauthorizedEntryPoint.java`
- `PasswordConfig.java`
- Controller-level `@PreAuthorize` rules.

**Current route policy:**

- Public backend routes: `/users/auth`, `/users/register`, `/users/logout`, `/users/refresh`, `/users/forgot-password`, `/users/reset-password`, `/profile/advocates`, `/profile/advocates/**`, `/ws`, and `/ws/**`.
- All other HTTP routes require authentication.
- Method-level role checks enforce advocate/client/admin permissions on controller methods.

**Request authentication flow:**

```txt
Browser sends REST request with Authorization header
    |
JwtAuthenticationFilter extracts bearer token
    |
TokenProvider parses username and validates signature/expiry
    |
BlacklistedTokenRepository rejects logged-out access tokens
    |
UserServiceImpl loads Spring Security user and authorities
    |
SecurityContext is populated
    |
Controller @PreAuthorize and endpoint logic run
```

**Technical decisions and why:**

- `SessionCreationPolicy.STATELESS` is suitable for this API because each request carries its own bearer token.
- Security rules are centralized in `WebSecurityConfig` while role restrictions live close to endpoints through `@PreAuthorize`.
- Public auth routes are necessary so users can register, log in, reset passwords, and establish the WebSocket handshake before STOMP-level authentication.
- Backend authorization is mandatory because frontend route checks can be bypassed.

**Security considerations:** CSRF is disabled, which is typical for token-based APIs that do not rely on browser cookies for authentication.

### D. CORS

**Purpose:** Allow the deployed/local frontend to call the backend while rejecting unauthorized browser origins.

**Key files/classes:**

- `WebSecurityConfig.corsConfigurationSource()`
- `CORSFilter.java`
- `WebSocketConfig.registerStompEndpoints()`
- `application.yaml` and `application-docker.yaml` under `app.cors.allowed-origins`

**Current behavior:** Allowed origins come from `APP_CORS_ALLOWED_ORIGINS`, defaulting to `http://localhost:3000` and `https://law-connect2-0.vercel.app` in the main config. CORS allows credentials, common REST methods, and all headers. WebSocket endpoint `/ws` uses the same allowed origin patterns.

**How it connects frontend and backend:** The Next.js app runs from one origin and the Spring Boot API may run from another. CORS allows the browser to send `Authorization` headers to the backend and allows STOMP/WebSocket handshakes from approved frontend domains.

**Technical decisions and why:**

- Production should use explicit origins because wildcard origins are risky when credentials or authorization headers are involved.
- Deployed frontend domains must be added to `APP_CORS_ALLOWED_ORIGINS`; otherwise the browser blocks calls before they reach application logic.
- WebSocket handshakes can fail with CORS-like errors because `/ws` also checks origin patterns.

**Known limitations / improvements:** Several controllers still have `@CrossOrigin(origins = "*")`. The central CORS config is stricter and should be the preferred source of truth; controller-level wildcards should be removed or aligned with the centralized configuration.

### E. Profiles

**Purpose:** Store role-specific user details separately from authentication credentials and expose public advocate discovery.

**Key backend files/classes:**

- `ProfileController.java`
- `ProfileServiceImpl.java`
- `AdvocateProfile.java`, `ClientProfile.java`
- `AdvocateProfileDto.java`, `ClientProfileDto.java`
- `AdvocateProfileRepository.java`, `ClientProfileRepository.java`

**Key frontend files/components:**

- `components/advocate/profile/ProfileForm.tsx`
- `components/client/profile/ProfileForm.tsx`
- `components/advocate/profile/ProfilePicture.tsx`
- `components/client/profile/ProfilePicture.tsx`
- `store/api/advocateApi.ts`
- `store/api/clientApi.ts`
- `components/advocates/AdvocateSearch.tsx`, `AdvocateCard.tsx`, `AdvocateView.tsx`, `AdvocateDetail.tsx`

**Flow:** Authenticated clients call `/profile/client` to get or update client profile fields such as gender, county, address, postal address, and profile picture. Authenticated advocates call `/profile/advocate` to manage category, law firm, county, experience, bio, profile picture, and practicing certificate. Public advocate search uses `/profile/advocates` with optional `search`, `category`, and `county` query params; public advocate detail uses `/profile/advocates/{username}`.

**Technical decisions and why:**

- Profile data is separated from `User` because auth identity fields and role-specific professional/personal details change for different reasons.
- `User` still owns shared fields such as first name, last name, phone, email, username, password, and role.
- Authenticated users should update only their own profile; the backend uses `Principal.getName()` instead of trusting a username sent from the client.

**Security considerations:** Profile update routes require the correct role. Public advocate listing intentionally exposes advocate profile information for discovery. Client profile routes are protected.

**Known limitations / improvements:** Advocate profile pictures upload directly from the frontend to Cloudinary using unsigned upload preset env vars, then save the URL through `/profile/advocate`. Client profile pictures are read as base64 and stored in the profile field through `/profile/client`; this is inconsistent and can bloat database rows. A unified upload strategy should store Cloudinary URLs for both roles.

### F. Representation Requests

**Purpose:** Let clients ask advocates for legal representation before a formal legal case exists.

**Key backend files/classes:**

- `RepresentationRequestController.java`
- `RepresentationRequestServiceImpl.java`
- `RepresentationRequest.java`
- `RepresentationRequestDto.java`
- `RequestStatus.java` with `PENDING`, `ACCEPTED`, `REJECTED`
- `ClientRole.java` with `PLAINTIFF_PETITIONER`, `DEFENDANT_RESPONDENT`

**Key frontend files/components:**

- `components/advocates/view/RepresentationRequest.tsx`
- `components/client/requests/SentRequestsList.tsx`
- `components/advocate/requests/ReceivedRequestsList.tsx`
- `components/advocate/requests/LaunchCaseModal.tsx`
- `store/api/clientApi.ts`
- `store/api/advocateApi.ts`

**Flow:** A client views an advocate profile and submits first name, last name, client role, and case description to `/representation-requests`. The backend resolves the client from the JWT principal, resolves the advocate from `advocateUsername`, sets the request to `PENDING`, and saves it. Advocates fetch incoming requests from `/representation-requests/incoming`; clients fetch their sent requests from `/representation-requests/my-requests`. Advocates update status through `/representation-requests/{requestId}/status?status=...`.

**Technical decisions and why:**

- Representation requests are modeled separately from legal cases because not every inquiry should become a case.
- Status tracking supports advocate review and client transparency.
- Validation is important before a request becomes a case because legal cases require more controlled identifiers such as `caseNumber`.
- The request record provides a basic audit trail of who asked whom, when, and what was requested.

**Security considerations:** Only clients can submit requests. Only advocates can view incoming requests and update status. The service verifies the authenticated advocate owns the request before changing status.

**Known limitations / improvements:** The current status-to-case transition is orchestrated from the frontend in `LaunchCaseModal`: it first accepts the request, then creates a case. A backend transaction that accepts the request and creates the case atomically would prevent partial success.

### G. Legal Cases

**Purpose:** Track formal legal matters after they are created by advocates.

**Key backend files/classes:**

- `LegalCaseController.java`
- `LegalCaseServiceImpl.java`
- `LegalCase.java`
- `LegalCaseDto.java`
- `LegalCaseRepository.java`
- `CaseStatus.java` with `OPEN`, `CLOSED`

**Key frontend files/components:**

- `components/advocate/cases/CasesList.tsx`
- `components/advocate/cases/CaseDetail.tsx`
- `components/advocate/cases/StandaloneCaseForm.tsx`
- `components/advocate/cases/EditCaseModal.tsx`
- `components/advocate/requests/LaunchCaseModal.tsx`
- `components/client/cases/CasesList.tsx`
- `components/client/cases/CaseDetail.tsx`
- `store/api/advocateApi.ts`
- `store/api/clientApi.ts`

**Flow:** Advocates create cases through `POST /cases`, either from a standalone form or after accepting a representation request. The backend resolves the advocate from the JWT principal, optionally links the case to a client username, and stores case name, unique case number, client role, description, status, and launch date. Advocates fetch `/cases/my-cases`; clients fetch `/cases/my-cases/client`; dashboards call `/cases/dashboard/stats` or `/cases/dashboard/stats/client`. Advocates can update, close, and reopen cases.

**Technical decisions and why:**

- Legal cases are a core domain module because they are the main business record after representation begins.
- Cases have explicit advocate and optional client relationships so ownership and dashboard stats can be calculated.
- Case status is controlled through service methods (`closeCase`, `reopenCase`) instead of arbitrary frontend writes.
- Case updates and documents are separated from the main case table to preserve a timeline without rewriting the core case record.

**Security considerations:** Create, update, close, reopen, and advocate list endpoints require `ROLE_ADVOCATE`; client case list requires `ROLE_CLIENT`. Service methods verify advocate ownership for modifications.

**Known limitations / improvements:** `GET /cases/{caseId}` is authenticated but does not visibly check whether the caller is the advocate, linked client, or admin. This should be fixed before production use with sensitive legal data.

### H. Case Updates and Documents

**Purpose:** Maintain a chronological case history and attach supporting documents to case updates.

**Key backend files/classes:**

- `CaseUpdateController.java`
- `CaseUpdateServiceImpl.java`
- `CaseUpdate.java`
- `CaseUpdateDocument.java`
- `CaseUpdateRepository.java`
- `CaseUpdateDocumentRepository.java`
- `CloudinaryService.java`

**Key frontend files/components:**

- `components/advocate/cases/CaseUpdates.tsx`
- `components/advocate/cases/CaseUpdateModal.tsx`
- `components/advocate/cases/DocumentRepository.tsx`
- `components/client/cases/CaseUpdates.tsx`
- `components/client/cases/ViewUpdateModal.tsx`
- `store/api/advocateApi.ts`

**Flow:** Advocates create updates by sending multipart form data to `/cases/{caseId}/updates` with `title`, `description`, and optional `documents`. The backend checks that the authenticated advocate owns the case, saves the update, uploads each file to Cloudinary under the `case-updates` folder, and stores document URLs plus original names in `case_update_documents`. Frontend case detail pages fetch updates with `GET /cases/{caseId}/updates` and render the timeline and documents.

**Technical decisions and why:**

- Updates are separated from cases so case history remains appendable and auditable.
- Documents are stored externally in Cloudinary while the database stores URLs and metadata. This keeps the application server and database from storing large binary payloads.
- Multipart requests are appropriate because update metadata and files are submitted together.
- Case timelines improve traceability for both advocates and clients.

**Security considerations:** Create, edit, and delete update routes require advocate role and enforce advocate ownership. Document access should be restricted to case participants at the application level because Cloudinary URLs may be directly accessible depending on Cloudinary settings.

**Known limitations / improvements:** `GET /cases/{caseId}/updates` is authenticated but not role/participant restricted in the controller. File type validation is not visible in `CloudinaryService`; it uses `resource_type: auto`, which is flexible but should be paired with content-type/size rules.

### I. Chats and Messaging

**Purpose:** Provide persisted one-to-one realtime messaging between users, with inbox previews, unread counts, and read receipts.

**Key backend files/classes:**

- `ChatController.java`
- `ChatMessageServiceImpl.java`
- `ChatMessage.java`
- `ChatMessageRepository.java`
- `ChatInboxItemDto.java`
- `ChatInboxProjection.java`
- `ReadReceiptDto.java`
- `WebSocketConfig.java`
- `WebSocketAuthInterceptor.java`

**Key frontend files/components:**

- `hooks/useChat.ts`
- `components/chat/ChatView.tsx`
- `components/chat/ChatsListPage.tsx`
- `components/chat/ChatPage.tsx`
- `store/api/chatApi.ts`
- `app/client/chats/page.tsx`, `app/advocate/chats/page.tsx`
- `app/client/chat/[userId]/page.tsx`, `app/advocate/chat/[userId]/page.tsx`

**Flow:** The frontend first fetches message history through `GET /chat/conversation/{otherUserId}`. It then opens a STOMP connection to `/ws` using `NEXT_PUBLIC_WS_URL` and sends the JWT in the STOMP `Authorization` connect header. Sending a message publishes to `/app/chat.send`; the backend resolves the sender from the WebSocket principal, uses the receiver id from the payload, builds a deterministic conversation id from the sorted user ids, saves the message, and sends it to `/user/queue/messages` for both receiver and sender. Read receipts are triggered through `POST /chat/conversation/{conversationId}/read` and delivered to `/user/queue/read-receipts`.

**Inbox behavior:** `GET /chat/inbox` uses a native PostgreSQL query with `DISTINCT ON` to return the latest message per conversation, unread count, other user name, role, and profile picture. `ChatsListPage.tsx` formats today/yesterday/date timestamps, shows unread counts for latest incoming unread messages, and uses check/check-check icons for sent/read status.

**Technical decisions and why:**

- Messages are persisted so conversation history survives refreshes, reconnects, and device changes.
- WebSocket/STOMP provides realtime delivery while REST remains useful for history, inbox, and read-state operations.
- Deterministic conversation ids make lookup independent of who started the chat.
- User-specific queues keep private messages out of public topics.
- Optimistic UI in `ChatView.tsx` makes sending feel immediate while replacing temporary messages when the server echo arrives.

**Security considerations:** The server does not trust a client-supplied sender id. `WebSocketAuthInterceptor` validates the JWT on STOMP CONNECT and sets the authenticated principal. REST chat endpoints require authentication through normal Spring Security. The service should continue to enforce participant checks for message history and read updates.

**Known limitations / improvements:** `useChat.ts` sets `reconnectDelay: 0`, so it does not automatically reconnect after a dropped WebSocket. A production chat client should use controlled reconnect with backoff and visible connection state.

### J. File Upload / Cloudinary

**Purpose:** Store uploaded media externally and persist references in application records.

**Key backend files/classes:**

- `CloudinaryConfig.java`
- `CloudinaryService.java`
- `CaseUpdateServiceImpl.java`
- `CaseUpdateDocument.java`
- `application.yaml` Cloudinary env keys.

**Key frontend files/components:**

- `components/advocate/profile/ProfilePicture.tsx`
- `components/client/profile/ProfilePicture.tsx`
- `components/advocate/cases/CaseUpdateModal.tsx`
- `next.config.ts` Cloudinary image remote pattern.

**Current upload paths:**

- Case update documents go through the backend as multipart files, are uploaded to Cloudinary, and persist `documentUrl` plus `documentName`.
- Advocate profile pictures upload directly from the browser to Cloudinary using `NEXT_PUBLIC_CLOUDINARY_CLOUD_NAME` and `NEXT_PUBLIC_CLOUDINARY_UPLOAD_PRESET`; the resulting URL is saved in the advocate profile.
- Client profile pictures are currently converted to base64 in the browser and saved as `profilePicture` through the client profile update endpoint.

**Technical decisions and why:**

- Cloudinary avoids storing large or user-provided files on the Spring Boot server filesystem.
- Storing URLs/metadata in PostgreSQL keeps domain records small and lets Cloudinary handle delivery.
- Env vars keep Cloudinary credentials and upload preset configuration out of source code.

**Security considerations:** Backend Cloudinary credentials must remain server-side. Unsigned frontend upload presets should be restricted in Cloudinary by folder, file type, size, and transformation rules. Backend file upload should validate file type and size before upload.

**Known limitations / improvements:** There is no dedicated backend endpoint for profile image upload. Client and advocate profile image handling should be unified. Document upload currently lacks explicit file-type validation in application code.

### K. Validation and Error Handling

**Purpose:** Validate request data before business logic and return consistent API errors to the frontend.

**Key files/classes:**

- DTOs under `server/src/main/java/com/lawconnect/server/dto`
- `GlobalExceptionHandler.java`
- `@Valid` annotations in controllers
- Frontend form validation in `SignUpForm.tsx`, `LoginForm.tsx`, `RepresentationRequest.tsx`, and `LaunchCaseModal.tsx`

**Current behavior:** Controllers use `@Valid` on several request DTOs, and `GlobalExceptionHandler` converts `MethodArgumentNotValidException` into field-error maps. Runtime exceptions are returned as `400` with an `error` key. Upload size exceptions return `413` with a generic size message. The frontend catches RTK Query errors and maps known field errors or general messages into UI banners.

**Technical decisions and why:**

- Validation should run before service logic so invalid data does not reach domain operations.
- A global exception handler avoids repeating try/catch blocks in every controller.
- Consistent errors improve frontend integration because forms can display field messages predictably.
- Sensitive production errors should be generic enough not to reveal internals.

**Known limitations / improvements:** Runtime exceptions currently expose `ex.getMessage()` directly. This helps during development but should be replaced with safer structured domain exceptions for production. Frontend and backend validation rules should be aligned so client-side checks are convenience, not the only enforcement.

### L. Persistence / Database Layer

**Purpose:** Persist users, roles, profiles, requests, cases, updates, documents, messages, and token state in PostgreSQL.

**Key files/classes:**

- JPA entities under `model`
- Spring Data repositories under `repository`
- Flyway scripts under `server/src/main/resources/db/migration`
- `application.yaml` JPA/Flyway settings

**Database and relationships:**

- `User` is the central identity table and owns unique username, email, phone, password hash, role, and password change timestamp.
- `ClientProfile` and `AdvocateProfile` are one-to-one profile extensions of `User`.
- `RepresentationRequest` has many-to-one links to client and advocate users.
- `LegalCase` has many-to-one links to advocate and optional client users.
- `CaseUpdate` belongs to a `LegalCase`.
- `CaseUpdateDocument` belongs to a `CaseUpdate`.
- `ChatMessage` belongs to sender and receiver users and stores `conversationId`.
- `RefreshToken`, `PasswordResetToken`, and `BlacklistedToken` support auth lifecycle state.

**Migrations:** Flyway is enabled with `baseline-on-migrate: true`, `baseline-version: 0`, and migrations in `classpath:db/migration`. `V1__initial_schema.sql` creates the fresh PostgreSQL schema, constraints, and chat/profile indexes directly. `V2__add_case_billing_and_mpesa.sql` adds case bills, M-Pesa payment attempts, payment allocations, advocate payouts, and the append-only advocate ledger together with idempotency, one-active-attempt, reconciliation, and balance-query indexes. JPA uses `ddl-auto: validate`, so entity/schema mismatch should fail startup rather than silently changing the schema.

**Technical decisions and why:**

- Repositories separate persistence from business logic and keep services focused on workflows and authorization checks.
- DTOs avoid exposing entities directly for write operations and reduce API coupling to database shape.
- Relational modeling fits this domain because users, cases, requests, documents, and messages have strong relationships and ownership rules.
- Indexing is important for inbox lookups, unread counts, case lists, and dashboard stats. `V1__initial_schema.sql` creates chat/profile indexes specifically for `/chat/inbox`.

**Known limitations / improvements:** Some controllers still return entities directly, which can create API coupling and accidental data exposure. Consider response DTOs for cases, requests, updates, and profiles.

### M. Realtime WebSocket Security

**Purpose:** Authenticate STOMP connections and deliver private messages/read receipts safely.

**Key files/classes:**

- `WebSocketConfig.java`
- `WebSocketAuthInterceptor.java`
- `ChatController.java`
- `hooks/useChat.ts`

**Configuration:**

- STOMP endpoint: `/ws`
- Application destination prefix: `/app`
- Simple broker destinations: `/topic`, `/queue`
- User destination prefix: `/user`
- Send message destination: `/app/chat.send`
- Private message subscription: `/user/queue/messages`
- Read receipt subscription: `/user/queue/read-receipts`

**Authentication flow:**

```txt
Frontend creates STOMP client
    |
CONNECT includes Authorization: Bearer <jwt>
    |
WebSocketAuthInterceptor validates token and blacklist state
    |
Interceptor sets the STOMP user principal
    |
ChatController receives Principal on @MessageMapping
    |
Backend resolves sender from principal, not request body
    |
SimpMessagingTemplate sends only to user queues
```

**Technical decisions and why:**

- WebSocket is used because chat needs live delivery without polling.
- STOMP adds structured destinations and integrates cleanly with Spring messaging.
- The handshake endpoint can be public at HTTP security level while STOMP CONNECT still requires JWT validation.
- User-specific queues are safer than public topics for private legal conversations.

**Known limitations / improvements:** The code registers a native WebSocket endpoint at `/ws`; despite having `sockjs-client` installed, the backend does not call `.withSockJS()`. Remove SockJS instances, the app is using native Websocket.

### N. Docker Configuration

**Purpose:** Run the full stack in containers while preserving env-driven configuration and the external PostgreSQL database connection.

**Key files:**

- `docker-compose.yml`
- `server/Dockerfile`
- `client/Dockerfile`
- `server/src/main/resources/application-docker.yaml`
- `.env.docker.example`
- `DOCKER.md`

**Current behavior:** `docker-compose.yml` builds a `lawconnect-server` container and a `lawconnect-client` container. The server receives Spring profile, database, JWT, Cloudinary, mail, frontend URL, and CORS env vars. The client receives public runtime/build values such as `NEXT_PUBLIC_API_URL`, `NEXT_PUBLIC_WS_URL`, Cloudinary public config, and `SERVER_API_URL`. The client depends on the server and uses Next standalone output.

**Technical decisions and why:**

- Docker improves environment consistency by making Java, Maven, Node, and runtime commands repeatable.
- Secrets are passed as env vars at runtime/build time instead of copied into Docker images.
- Docker Compose is useful locally because the backend and frontend need coordinated URLs and startup order.
- The project does not define a database container; it expects the configured external PostgreSQL database.

**Security considerations:** Do not bake `.env.docker` into images. Keep production images minimal, disable noisy SQL logging, and ensure production CORS origins match deployed frontend domains.

### O. M-Pesa Case Billing and Advocate Payouts

**Purpose:** Let assigned advocates issue immutable case bills, let assigned clients initiate full-bill M-Pesa Express sandbox payments, allocate verified receipts 10% to LawConnect and 90% to advocate earnings, and let advocates request sandbox B2C withdrawals from an internal append-only ledger.

**Key backend files/classes:**

- `BillingController.java`, `MpesaCallbackController.java`, and `AdvocateWalletController.java`
- `BillingService.java`, `MpesaPaymentService.java`, `AdvocateWalletService.java`, and `MpesaClient.java`
- `MpesaTariffService.java`, `MpesaPhoneService.java`, `BillingAllocationCalculator.java`, `BillingRateLimiter.java`, and `BillingProperties.java`
- `MpesaReconciliationScheduler.java`
- `CaseBill`, `MpesaPaymentAttempt`, `PaymentAllocation`, `AdvocatePayout`, and `AdvocateLedgerEntry` plus their status/type enums and repositories
- `V2__add_case_billing_and_mpesa.sql`
- `BillingAllocationCalculatorTests.java`, `MpesaPhoneServiceTests.java`, and `MpesaTariffServiceTests.java`

**Key frontend files/components:**

- `store/api/billingApi.ts`
- Advocate case bill modals under `components/advocate/cases`
- Client payment components under `components/client/billing`
- Advocate balance/payout components under `components/advocate/billing`
- `/client/cases/[id]/bills` and `/advocate/billing`

**Current behavior:** Only an assigned advocate can bill an open case with an assigned client; existing pending bills remain payable after case closure. Bills require a whole-KES amount of at least KES 1,000. M-Pesa charge quotes come from backend-controlled tariff bands. STK acknowledgement leaves the attempt processing; only validated callback/reconciliation logic can mark a bill paid and create its single 10/90 allocation and earning credit. Withdrawals require a whole-KES amount of at least KES 100, reserve the receive amount plus B2C charge atomically, and release it once after definitive failure. Timeout payouts remain reserved for reconciliation to prevent double payment.

**Security and environment boundary:** Daraja is disabled by default and this release refuses non-sandbox environment/base-URL configuration. Provider credentials stay backend-only. Callback routes use a high-entropy environment token, idempotent transactional processing, unique provider identifiers, masked logs, and no raw callback persistence. Local V2 migration/startup and frontend production build were verified on 2026-08-06. The feature commit is `f670e20` (`feat: Implement billing and M-Pesa payment services`). Full STK/B2C provider testing still requires configured Daraja sandbox credentials and the public Render callback deployment; the successful application deployment described below is not proof of provider E2E behavior or live-money readiness.

### P. Render and Aiven PostgreSQL Deployment Operations

**Current hosting shape:** The Spring Boot service is deployed on Render and connects to the Aiven PostgreSQL service used by `lawconnectdb`. The observed Aiven plan exposes a connection limit of 15. Render uses rolling/zero-downtime replacement where the old live instance can remain connected while the replacement starts.

**Required Render pool configuration:** Keep these environment variables on the Render web service:

```txt
SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE=3
SPRING_DATASOURCE_HIKARI_MINIMUM_IDLE=1
```

The source `application.yaml` currently configures PostgreSQL driver properties but does not hardcode these two pool limits, so production depends on the Render environment values. Without them, Hikari defaults can maintain ten idle connections per running instance, which is too large for this Aiven plan during a rolling deployment.

**Failure signature and diagnosis:** On 2026-08-27, the first two Render deployments of `f670e20` failed while Flyway was obtaining its migration connection. The decisive errors were SQL state `53300`, `HikariPool-1 - Connection is not available, request timed out after 30000ms`, and `FATAL: remaining connection slots are reserved for roles with the SUPERUSER attribute`. This means connection capacity was exhausted before Flyway could run; later Spring/Tomcat dependency errors were consequences, not evidence that `V2__add_case_billing_and_mpesa.sql` was invalid. Aiven Current Queries showed ten idle PostgreSQL JDBC sessions from the still-live old Render revision.

**Why adding the pool variables was not initially enough:** Render preserved the old live revision, which still held its ten-connection default pool, while attempting to start the replacement with the new environment. Environment changes cannot resize the already-running old JVM. The old pool plus provider-reserved connections left the new instance with insufficient startup capacity, so the replacement failed and the old instance remained live. Terminating those Aiven sessions alone is not a durable fix because the running Hikari pool recreates them.

**Verified recovery procedure:**

1. Suspend the Render web service, accepting a short outage.
2. In Aiven **Observe -> Current queries**, wait until all old Render JDBC sessions disappear; do not resume while stale application sessions remain.
3. Resume the Render service. Resume may immediately deploy the latest commit, so do not trigger a duplicate manual deployment if a deployment is already in progress.
4. Verify the deployment logs show Hikari starting, Flyway validating both migrations, V2 applying successfully, JPA initializing, `Started ServerApplication`, and Render marking the service live.
5. Recheck Aiven Current Queries. After the verified recovery it showed two idle JDBC sessions, within the configured maximum of three.

**Verified production result:** Resuming the service triggered Render deployment `dep-da7vqaqjnfac739ii8f0` for commit `f670e20`. Flyway reported schema version 1, successfully applied `2 - add case billing and mpesa`, and advanced `public` to version 2. Spring Boot started on Render port 10000 and Render marked the deployment live on 2026-08-27. This verifies application startup and the production schema migration against Aiven; it does not replace Daraja sandbox STK Push, callback/status-query, B2C, and reconciliation E2E testing.

## 4. System Flows

### Signup / Login Flow

```txt
Frontend signup form
    |
POST /api/users/register
    |
Next.js rewrite to Spring /users/register
    |
DTO validation
    |
UserServiceImpl maps UserDto to User
    |
BCryptPasswordEncoder hashes password
    |
User saved in PostgreSQL
    |
User logs in through POST /api/users/auth
    |
AuthenticationManager verifies credentials
    |
JWT access token and refresh token returned
    |
Frontend stores tokens in Redux/localStorage
    |
RTK Query sends Bearer token on protected requests
```

### Token Refresh / Logout Flow

```txt
Protected request returns 401
    |
baseApi.ts reads refresh token from localStorage
    |
POST /api/users/refresh
    |
RefreshTokenServiceImpl validates and revokes old refresh token
    |
New access token and refresh token are returned
    |
Frontend retries the original request
```

```txt
User logs out
    |
Frontend calls POST /api/users/logout with refresh token
    |
Backend blacklists current access token if readable
    |
Backend revokes refresh token
    |
Frontend clears Redux/localStorage auth state
```

### Representation Request to Case Flow

```txt
Client views public advocate profile
    |
RepresentationRequest.tsx submits request form
    |
POST /api/representation-requests
    |
Backend resolves client from JWT and advocate from username
    |
RepresentationRequest saved with PENDING status
    |
Advocate views /representation-requests/incoming
    |
LaunchCaseModal accepts request
    |
PUT /api/representation-requests/{id}/status?status=ACCEPTED
    |
LaunchCaseModal creates legal case
    |
POST /api/cases with clientUsername and case details
    |
Advocate and client can track the case in their case lists
```

### Legal Case and Update Flow

```txt
Advocate opens case detail page
    |
Frontend fetches GET /api/cases/{caseId}
    |
Frontend fetches GET /api/cases/{caseId}/updates
    |
Advocate adds update with title, description, documents
    |
POST multipart /api/cases/{caseId}/updates
    |
Backend checks advocate owns case
    |
CaseUpdate saved
    |
Documents uploaded to Cloudinary
    |
Document URLs saved in case_update_documents
    |
Client/advocate timeline displays update history
```

### Messaging Flow

```txt
User opens chat
    |
Frontend fetches GET /api/chat/conversation/{otherUserId}
    |
Frontend connects to WebSocket /ws with JWT in STOMP headers
    |
Frontend subscribes to /user/queue/messages and /user/queue/read-receipts
    |
User sends message to /app/chat.send
    |
Backend validates sender from STOMP Principal
    |
Backend saves ChatMessage in PostgreSQL
    |
Backend sends message to receiver private queue
    |
Backend echoes message to sender private queue
    |
Receiver and sender UIs update in realtime
```

### Chat Inbox Flow

```txt
User opens Chats page
    |
ChatsListPage calls GET /api/chat/inbox
    |
ChatMessageRepository native query selects latest message per conversation
    |
Unread counts and other-user profile pictures are joined
    |
Frontend renders timestamp, preview, unread badge, and read icons
    |
Incoming WebSocket messages trigger inbox refetch
```

### File Upload Flow

```txt
Advocate adds case-update document
    |
Frontend sends multipart request with documents
    |
Backend validates authenticated advocate owns the case
    |
CloudinaryService uploads file to Cloudinary
    |
Cloudinary returns secure URL
    |
Backend stores URL and original filename
    |
Frontend renders document link in case update timeline
```

## 5. Technical Decisions Summary

| Area | Decision | Reason |
| --- | --- | --- |
| Frontend framework | Next.js App Router with React | Provides route-based UI organization and production standalone builds. |
| Frontend data | Redux Toolkit and RTK Query | Centralizes API calls, token injection, cache invalidation, and refresh retry behavior. |
| Backend framework | Spring Boot 3.5 / Java 21 | Mature API stack with security, validation, JPA, WebSocket, and mail support. |
| Authentication | JWT access tokens plus refresh tokens | Supports stateless API auth while allowing token renewal. |
| Passwords | BCrypt hashing | Avoids plain-text password storage. |
| Refresh tokens | Persisted and rotated | Allows logout/revocation and reduces replay risk. |
| Password reset | Hashed reset tokens with 30-minute expiry | Reduces risk if reset-token rows leak. |
| Authorization | `@PreAuthorize` role checks | Keeps role rules close to protected controller operations. |
| Database | PostgreSQL with Spring Data JPA | Fits relational legal domain data and repository pattern. |
| Migrations | Flyway with `ddl-auto: validate` | Makes schema changes explicit and prevents silent production schema drift. |
| File storage | Cloudinary | Avoids storing user files in app containers or database blobs. |
| Realtime messaging | WebSocket/STOMP | Enables live chat with structured destinations and private queues. |
| Chat inbox query | Native PostgreSQL `DISTINCT ON` projection | Efficiently returns latest-message inbox rows and unread counts. |
| CORS | Env-driven allowed origins | Supports local/deployed frontends without hardcoding environments. |
| Docker | Separate server/client containers | Improves local consistency while keeping secrets external. |

## 6. Security Notes

- JWT access tokens are signed with `JWT_SIGNING_KEY` and validated on every protected REST request.
- Passwords are hashed using BCrypt before persistence.
- Refresh tokens are persisted, rotated, revocable, and checked against password-change timestamps.
- Logout blacklists access tokens and revokes refresh tokens.
- Password reset tokens are random, hashed before storage, invalidated after use, and expire after 30 minutes.
- Protected API routes use Spring Security and controller-level `@PreAuthorize`.
- CORS allowed origins are configured through `APP_CORS_ALLOWED_ORIGINS`; production should not rely on wildcards.
- WebSocket STOMP CONNECT validates JWTs through `WebSocketAuthInterceptor`.
- Private chat delivery uses `/user/queue/...` destinations, not shared public topics.
- File upload credentials are environment-driven; backend Cloudinary credentials should never be exposed to the browser.
- Case update document upload needs stronger file-type validation and malware scanning before production.
- Backend should enforce case/update read ownership checks for clients and advocates.
- Production error responses should avoid exposing raw exception messages.
- `.env.docker` and any local `.env` files must remain private.

## 7. Current Gaps and Implementation Notes

- Frontend references `GET /reviews/{username}` and `POST /reviews`, but no backend review controller/model/repository exists in the inspected server code.
- Frontend references `GET /users/clients/search?query=...`, but no matching backend endpoint exists in `UserController`.
- Client and advocate profile image handling is inconsistent: advocate image upload uses Cloudinary directly, while client profile image handling stores base64 data.
- `GET /cases/{caseId}` and `GET /cases/{caseId}/updates` should enforce participant access, not only authentication.
- Controller-level `@CrossOrigin(origins = "*")` should be aligned with centralized strict CORS configuration.
- The WebSocket client does not auto-reconnect because `reconnectDelay` is set to `0`.
- SockJS client dependency exists, but backend does not register SockJS fallback.
- Some backend endpoints return entities directly; response DTOs would reduce coupling and accidental data exposure.

## 8. Future Improvements

- Add email verification during registration.
- Add audit logs for representation request status changes, case creation, case edits, case closure/reopen, and document upload/delete.
- Add notification system for accepted/rejected requests, case updates, unread messages, and password/security events.
- Add CI/CD for linting, frontend build, backend tests, Docker build, and migration validation.
- Add production monitoring, structured logging, health checks, and alerting.
- Replace raw runtime exception responses with typed domain exceptions and production-safe messages.
- Add test coverage for auth token rotation, password reset expiry, case ownership checks, request-to-case conversion, chat inbox query behavior, and WebSocket auth.
