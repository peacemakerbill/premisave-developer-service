<div align="center">

<img src="docs/assets/banner.svg" alt="Premisave Developer Service. The front door for people who build on Premisave." width="100%"/>

<br/>

[![Java 21](https://img.shields.io/badge/Java-21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot 4.1](https://img.shields.io/badge/Spring_Boot-4.1-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![MongoDB Spring Data](https://img.shields.io/badge/MongoDB-Spring_Data-47A248?style=for-the-badge&logo=mongodb&logoColor=white)](https://www.mongodb.com)
[![JWT Developer tokens](https://img.shields.io/badge/JWT-Developer_tokens-000000?style=for-the-badge&logo=jsonwebtokens&logoColor=white)](https://jwt.io)
[![Maven Wrapper](https://img.shields.io/badge/Maven-Wrapper-C71A36?style=for-the-badge&logo=apachemaven&logoColor=white)](https://maven.apache.org)

![Gmail SMTP](https://img.shields.io/badge/Gmail-SMTP-EA4335?style=flat-square&logo=gmail&logoColor=white)
![Google Sign-In](https://img.shields.io/badge/Google-Sign--In-4285F4?style=flat-square&logo=google&logoColor=white)
![Facebook Login](https://img.shields.io/badge/Facebook-Login-1877F2?style=flat-square&logo=facebook&logoColor=white)
![GitHub OAuth](https://img.shields.io/badge/GitHub-OAuth-181717?style=flat-square&logo=github&logoColor=white)
![Postman Collection](https://img.shields.io/badge/Postman-Collection-FF6C37?style=flat-square&logo=postman&logoColor=white)

[![Last commit](https://img.shields.io/github/last-commit/peacemakerbill/premisave-developer-service?style=flat-square&color=14493B)](https://github.com/peacemakerbill/premisave-developer-service/commits/main)
[![Stars](https://img.shields.io/github/stars/peacemakerbill/premisave-developer-service?style=flat-square&color=14493B)](https://github.com/peacemakerbill/premisave-developer-service/stargazers)
[![Issues](https://img.shields.io/github/issues/peacemakerbill/premisave-developer-service?style=flat-square&color=14493B)](https://github.com/peacemakerbill/premisave-developer-service/issues)
[![Frontend](https://img.shields.io/badge/frontend-premisave__flutter__frontend-0E3B2F?style=flat-square&logo=flutter&logoColor=E3A72F)](https://github.com/peacemakerbill/premisave_flutter_frontend)

**[Getting started](#getting-started)** &nbsp;|&nbsp; **[Where it sits](#where-it-sits)** &nbsp;|&nbsp; **[Flutter app](#connected-to-the-flutter-app)** &nbsp;|&nbsp; **[Architecture](#architecture)** &nbsp;|&nbsp; **[API reference](#api-reference)** &nbsp;|&nbsp; **[Environment](#environment-variables)** &nbsp;|&nbsp; **[Known gaps](#known-gaps)**

</div>

<img src="docs/assets/divider.svg" alt="" width="100%"/>

## Contents

- [Overview](#overview)
- [Features](#features)
- [Tech Stack](#tech-stack)
- [Architecture](#architecture)
- [Sequence Diagrams](#sequence-diagrams)
- [API Reference](#api-reference)
- [Where it sits](#where-it-sits)
- [A request, step by step](#a-request-step-by-step)
- [Connected to the Flutter app](#connected-to-the-flutter-app)
- [Getting Started](#getting-started)
- [Environment Variables](#environment-variables)
- [Profile Pictures](#profile-pictures)
- [Email Setup](#email-setup)
- [Social Sign In Setup](#social-sign-in-setup)
- [Testing](#testing)
- [Project Structure](#project-structure)
- [Security Highlights](#security-highlights)
- [Running More Than One Instance](#running-more-than-one-instance)
- [Database Indexes](#database-indexes)
- [Known Gaps](#known-gaps)
- [Roadmap](#roadmap)
- [Contributing](#contributing)
- [License](#license)
- [Author](#author)

<img src="docs/assets/divider.svg" alt="" width="100%"/>

## Overview

**Premisave Developer Service** is the front door for developers who build on the Premisave payment platform. It owns everything about *who a developer is and what they are allowed to call*: accounts, sign in, email confirmation, password recovery, profiles and usernames, the developer's business, sandbox and production apps, and the API keys and secrets those apps use.

It is also the public entry for payments. A merchant's server calls `https://<developer-service>/v1/live/...` or `/v1/sandbox/...` with its key and secret. This service authenticates the key, applies a rate limit and the app's rules, and forwards the call to the **wallet service**, which does the actual payments. The wallet is never exposed to merchants.

It is a standalone Spring Boot service with its own database (`premisave_developers`), separate from the wallet service.

| Service | Port | Owns |
|---|---|---|
| `premisave-developer-service` (this one) | 8091 | Developers, apps, API keys, the public `/v1` entry |
| `premisave-wallet-service` | 8084 | Merchants, onboarding review, ledger, payments, payouts, settlements |

The design, ownership table and failure behaviour are in [DEVELOPER_SERVICE_SPLIT.md](DEVELOPER_SERVICE_SPLIT.md). Every endpoint, with request and response examples, is in [DEVELOPER_API.md](DEVELOPER_API.md).

<br/>

## Features

**Accounts and Authentication**
- Email and password sign up with first, optional middle and last name, country, optional phone and company, and an accepted-terms record. Sign up leaves the account `PENDING` until the email is confirmed, then it becomes `ACTIVE`. It returns only a message, the next step (`CONFIRM_EMAIL`) and the status: no token and no account data, so the portal tells the developer to open the confirmation link. A `PENDING` account cannot sign in, with a password or through Google, Facebook or GitHub, and no token works for it: the answer is `403 ACCOUNT_PENDING` until the email is confirmed.
- Sign in with Google, Facebook or GitHub through the authorization code flow, so the portal never handles a provider secret
- Stateless HS256 JWT access tokens (`jti`, token version) with real revocation: sign out one device, or sign out everywhere
- Email confirmation and forgot password, using single-use links that are stored only as keyed hashes
- Lockout after 5 failed sign-ins for 15 minutes, PBKDF2 password hashing, and identical answers for unknown email and wrong password
- Change password for signed-in developers, including setting a first password on an account created through a provider
- Join or remove Google, Facebook and GitHub on a signed in account (`/api/v1/me/connections`). A Facebook sign in with an address that already has an account is joined by a single use link emailed to that address, never on Facebook's word alone

**Profiles and Usernames**
- Editable profile: names, country, phone, company, address, city, state or region, postal code, time zone, marketing opt-in
- A username is generated at sign up (`wanjiku.kamau`) and can be changed once every 7 days
- Username checks: ASCII only, 3 to 30 characters, unique whatever the case, reserved words refused, brand names such as `premisave`, `safaricom` and `mpesa` refused even when separators try to hide them
- A live availability check for the profile form
- A profile picture (JPEG, PNG or WebP, up to 5 MB) stored in Cloudinary, replaced by uploading a new one and removed on request

**Account Emails**
- Eleven HTML emails: confirm your account, welcome, new sign in notice (time, method, device, network address), reset your password, the link that joins Facebook to an existing account, password changed, the code that confirms a transfer, a notice to each account when a production app changes hands, the mail check test message, and a notice to each administrator created at startup
- Sent in the background, so a slow mail server never slows an endpoint, and a mail failure never fails a request
- Gmail works out of the box with an App Password; with no mail server configured the service sends nothing and still answers normally

**Apps and API Keys**
- Up to 10 apps per environment for each business, each `sandbox` or `production`, with its own keys
- **Sandbox apps need no business.** A developer who has none gets a personal sandbox workspace on the first sandbox app, so test keys are available at once. Production apps still need an approved business
- Production apps need a linked Premisave wallet and use the business's own merchant number, and one live app per wallet is enforced by a unique index
- Per-app narrowing of payment methods and limits that can never widen what the merchant already has
- Keys come with a secret shown once. Only a keyed hash and the last four characters are stored, so a secret can never be read back; rotate the key to replace a lost one. Rotation keeps the old key working for a grace period, revocation is immediate
- A developer can delete their own app, which removes its keys and frees its wallet link. The wallet service is told first, and if that fails the app stays suspended and the delete is retried
- App suspension by the developer or by staff. A suspension placed by staff cannot be lifted by the developer

**Public API Entry**
- `/v1/{live|sandbox}/**` forwards GET, POST, PUT, PATCH and DELETE to the wallet with the app's context
- API key and secret by HTTP Basic or `X-Client-Key` and `X-Client-Secret` headers
- Per key rate limit, a 1 MB body cap, strict path checks, and a small allow list of headers in both directions
- The wallet's errors are translated into this service's error codes, and an unreachable or slow wallet becomes `503` or `504`

**Business and Onboarding**
- One account can apply for many businesses (10 by default). Each is a merchant in the wallet service with its own onboarding application and, once approved, its own merchant number, and applying needs a confirmed email
- Plain payloads: a business needs only a `name` and a `country`. Every business comes back with a `nextStep` that says what to do next, such as `COMPLETE_APPLICATION` or `CREATE_APP`
- `/api/v1/businesses/{businessId}/application/**` passes the application through to the wallet after checking the business is the caller's own. A document is sent as an ordinary file upload (form data, up to 5 MB)
- An app says which business it belongs to with `businessId`; it can be left out while the account has just one
- The application form names the wallet account to link (`walletAccountNumber`) and whether the developer applies on behalf of the business (`onBehalf`, `applicantRole`, plus an authorisation letter). The owner of that wallet follows the application and sees the merchant number from the wallet once it is approved. A production app defaults to that wallet

**Transfers and Sharing**
- A business is applied for once, and the same merchant number can be used to go live from another developer account with the owner's agreement. Move a production app to another account (`POST /api/v1/apps/{appId}/transfer`), or claim an approved business by its merchant number (`POST /api/v1/transfers/claim`)
- Both are confirmed with a six digit code emailed to the address linked to the business (the wallet account on the application, else the business contact email), never to the developer asking. The code lasts 15 minutes, works once and closes after five wrong tries
- A moved app keeps its merchant number and wallet link, and all its API keys are revoked. The other account is given use of the business (`access: SHARED`); the original account keeps the business and its other apps

**Platform Concerns**
- One response envelope everywhere and an `X-Request-Id` header on every response
- Roles `DEVELOPER` and `ADMIN`, with admin endpoints to manage developers, apps, API keys, business sharing and transfers, every change audited
- Postman collection with 109 requests, ready to import

<br/>

## Tech Stack

| Layer | Technology |
|---|---|
| Language / Runtime | Java 21 |
| Framework | Spring Boot 4.1.1 (Spring Web MVC, Spring Data MongoDB, Bean Validation, Spring Mail) |
| Database | MongoDB (its own database, `premisave_developers`) |
| Authentication | HS256 JSON Web Tokens and PBKDF2WithHmacSHA256 from the JDK. No Spring Security |
| API keys | Secrets hashed with HMAC-SHA256 and a server-side pepper |
| Social Sign-In | Google, Facebook and GitHub over the JDK HTTP client |
| Email | Spring Mail (SMTP) and HTML template files |
| Wallet access | Internal REST client with an internal API key and optional request signing |
| Build Tool | Maven |

<br/>

## Architecture

```mermaid
flowchart TD
    Portal["Developer Portal (browser)"] -->|"Bearer JWT, /api/v1/**"| Dev[Premisave Developer Service]
    Merchant["Merchant server"] -->|"API key + secret, /v1/live or /v1/sandbox"| Dev
    Staff["Premisave staff"] -->|"admin Bearer JWT, /api/v1/admin/**<br/>or X-API-Key, /internal/admin/**"| Dev

    Dev --> Mongo[("MongoDB: developers, apps, api_keys,<br/>email_tokens, revoked_tokens, oauth_identities")]
    Dev --> SMTP[/"SMTP: confirmation, welcome, sign-in, reset emails"/]
    Dev -->|"internal API key"| Wallet["Premisave Wallet Service"]
    Wallet --> Rails[("Ledger, payments, payouts, settlements")]

    Dev -.OAuth.-> Google["Google"]
    Dev -.OAuth.-> Facebook["Facebook"]
    Dev -.OAuth.-> GitHub["GitHub"]
```

Three surfaces share one service:

| Surface | Path | Who calls it | Authentication |
|---|---|---|---|
| Portal API | `/api/v1/**` | The developer portal | `Authorization: Bearer <accessToken>`, except `/api/v1/auth/**` |
| Public API | `/v1/{live\|sandbox}/**` | Merchants' servers | API key and secret |
| Admin API | `/api/v1/admin/**` and `/internal/admin/**` | Premisave staff | An administrator's `Authorization: Bearer <accessToken>`, or `X-API-Key: <DEVELOPER_INTERNAL_API_KEY>` |

<br/>

## Sequence Diagrams

### Sign Up and Email Confirmation

```mermaid
sequenceDiagram
    autonumber
    actor D as Developer
    participant P as Portal
    participant S as Developer Service
    participant M as MongoDB
    participant E as Email (SMTP)

    D->>P: Fill the sign up form
    P->>S: POST /api/v1/auth/signup
    S->>M: Check email, generate a unique username
    alt Email already registered
        S-->>P: 409 EMAIL_TAKEN
    else Available
        S->>M: Save developer (status = PENDING, emailVerified = false)
        S->>M: Save confirmation token (hash only, 24 hours)
        S-->>E: Send confirmation email (background)
        S-->>P: 201 message, next = CONFIRM_EMAIL and status = PENDING (no token, no account data)
    end
    E-->>D: Confirmation email delivered
    D->>P: Open the link in the email
    P->>S: POST /api/v1/auth/verify-email with the token
    S->>M: Delete the token in one atomic step
    alt Unknown, expired or already used
        S-->>P: 400 INVALID_TOKEN
    else Valid
        S->>M: Set emailVerified = true and status = ACTIVE
        S-->>E: Send welcome email (background)
        S-->>P: 200 emailVerified true
    end
```

Sign up issues no token and returns no account data. The account is `PENDING` until the email link is used, which makes it `ACTIVE` (so does a password reset from an email link, or joining through a provider that vouches for the address). The portal shows `data.message` and tells the developer to open the confirmation link. Until then sign in answers `403 ACCOUNT_PENDING`, and a new link can be requested from the sign in page with `POST /api/v1/auth/resend-verification`. Sign up never fails because the email could not be sent. A confirmed email is required before the developer can apply for a business.

### Sign In

```mermaid
sequenceDiagram
    autonumber
    actor D as Developer
    participant P as Portal
    participant S as Developer Service
    participant M as MongoDB
    participant E as Email (SMTP)

    D->>P: Enter email and password
    P->>S: POST /api/v1/auth/login
    S->>M: Load developer by email
    alt Account locked
        S-->>P: 423 ACCOUNT_LOCKED
    else Unknown email or wrong password
        S->>M: Count the failed attempt
        S-->>P: 401 INVALID_CREDENTIALS
    else Account disabled
        S-->>P: 403 ACCOUNT_DISABLED
    else Account pending (password was right)
        S-->>P: 403 ACCOUNT_PENDING, next = CONFIRM_EMAIL
    else Success
        S->>S: Issue JWT with jti and token version
        S-->>E: Send new sign in notice (background)
        S-->>P: 200 accessToken
    end
```

An unknown email still pays for one password hash, so timing does not reveal which emails have accounts. Five failures lock the account for 15 minutes.

### Social Sign In

```mermaid
sequenceDiagram
    autonumber
    actor D as Developer
    participant P as Portal
    participant S as Developer Service
    participant X as Google / Facebook / GitHub
    participant M as MongoDB

    P->>S: GET /api/v1/auth/social/providers
    S-->>P: Providers that are on and their public client IDs
    D->>P: Click Continue with Google
    P->>X: Start the provider login in the browser
    D->>X: Approve access
    X-->>P: Google ID token, Facebook access token or GitHub one-time code
    P->>S: POST /api/v1/auth/social/google with { token }
    S->>X: Check the token (GitHub: trade the code, client secret stays here)
    X-->>S: Who the token belongs to, with the email
    S->>M: Match or create the account
    S-->>P: 200 session, newAccount, provider
```

Each provider has its own endpoint, and the body is JSON with the token the browser got. Google sends an ID token, Facebook a user access token, and GitHub a one-time code (a browser cannot get a GitHub access token without the client secret, so this service trades the code). An existing account is joined at once only when the provider vouches for the email address (Google and GitHub do, Facebook does not). When Facebook brings an address that already has an account, the service emails a single use link to that address instead. The mailbox owner opens it, the identity is joined, and from then on Facebook signs in directly. A signed in developer can also join or remove a provider from Profile through `/api/v1/me/connections`. The full matching table is in [DEVELOPER_API.md](DEVELOPER_API.md) section 1.9.

```mermaid
sequenceDiagram
    autonumber
    actor D as Developer
    participant P as Portal
    participant S as Developer Service
    participant E as Mailbox

    D->>P: Continue with Facebook (address already has an account)
    P->>S: POST /api/v1/auth/social/facebook
    S->>E: Email "Link Facebook to your Premisave developer account"
    S-->>P: 409 ACCOUNT_EXISTS, next CONFIRM_LINK
    D->>E: Open the link
    E->>P: /link-provider?token=...
    P->>S: POST /api/v1/auth/social/link/confirm with { token }
    S-->>P: 200 linked
    D->>P: Continue with Facebook again
    P->>S: POST /api/v1/auth/social/facebook
    S-->>P: 200 session
```

### Logout and Token Revocation

```mermaid
sequenceDiagram
    autonumber
    actor D as Developer
    participant P as Portal
    participant S as Developer Service
    participant M as MongoDB

    D->>P: Click Sign out
    P->>S: POST /api/v1/me/logout (Bearer token)
    S->>M: Store the token jti until the token would have expired
    S-->>P: 200

    Note over P,S: Later, the same token is reused
    P->>S: GET /api/v1/me (old Bearer token)
    S->>M: Is the jti revoked?
    M-->>S: Yes
    S-->>P: 401 UNAUTHENTICATED

    Note over P,S: Sign out everywhere
    P->>S: POST /api/v1/me/logout-all
    S->>M: Raise the account token version
    S-->>P: 200, every earlier token now fails
```

Revoked ids clean themselves up through a TTL index, so there is no cleanup job.

### Forgot Password

```mermaid
sequenceDiagram
    autonumber
    actor D as Developer
    participant P as Portal
    participant S as Developer Service
    participant M as MongoDB
    participant E as Email (SMTP)

    D->>P: Request a password reset
    P->>S: POST /api/v1/auth/forgot-password
    S->>M: Look up the email
    S->>M: Save reset token (hash only, 60 minutes)
    S-->>E: Send reset email (background)
    S-->>P: 200 same message whether or not the email has an account
    D->>P: Open the link, choose a new password
    P->>S: POST /api/v1/auth/reset-password with token and newPassword
    S->>S: Check the password policy before spending the link
    alt Weak password
        S-->>P: 400 VALIDATION_FAILED (the same link still works)
    else Valid
        S->>M: Set the password, end every session, clear any lockout
        S-->>E: Send password changed notice (background)
        S-->>P: 200 (the portal sends the developer to sign in)
    end
```

### Apply for a Business

```mermaid
sequenceDiagram
    autonumber
    actor D as Developer
    participant P as Portal
    participant S as Developer Service
    participant W as Wallet Service
    participant M as MongoDB

    D->>P: Apply for a business
    P->>S: POST /api/v1/businesses {name, country}
    alt Email not confirmed
        S-->>P: 403 EMAIL_NOT_VERIFIED
    else Account already has the maximum
        S-->>P: 422 LIMIT_REACHED
    else
        S->>W: Create the merchant and its draft application
        alt Same name and country already on the account
            S-->>P: 409 BUSINESS_EXISTS with the businessId
        else OK
            S->>M: Add the businessId to the account
            S-->>P: 201 business with its nextStep
        end
    end
    D->>P: Fill in the form, add documents, submit
    P->>S: PUT, POST (file) and POST /api/v1/businesses/{businessId}/application/...
    S->>S: The business must belong to the caller, else 404 BUSINESS_NOT_FOUND
    S->>W: Pass the call on to that business's application
```

Applying for another business is the same call with another name. The wallet service holds the list, so a business the account somehow lost track of is picked up the next time the list is read.

### Create an App and Its First Key

```mermaid
sequenceDiagram
    autonumber
    actor D as Developer
    participant P as Portal
    participant S as Developer Service
    participant W as Wallet Service
    participant M as MongoDB

    D->>P: Create a production app
    P->>S: POST /api/v1/apps with a businessId (Bearer token)
    S->>S: The business must belong to the caller
    S->>W: Resolve the Premisave wallet account
    alt Wallet missing or frozen
        S-->>P: 404 WALLET_NOT_FOUND or 422 WALLET_NOT_USABLE
    else Wallet already linked to a live app
        S-->>P: 409 WALLET_ALREADY_LINKED
    else OK
        S->>M: Save the app and its first key (secret hashed)
        S->>M: Mark the app contextSyncPending
        S-->>P: 201 app and apiKey with the secret, shown once
    end
    Note over S,W: A job every 30 seconds pushes the app context to the wallet until it confirms
```

### Move an App to Another Account

```mermaid
sequenceDiagram
    autonumber
    actor D as Developer (sender)
    actor O as Business owner
    participant S as Developer Service
    participant W as Wallet Service
    participant E as Email
    participant R as Receiving account

    D->>S: POST /api/v1/apps/{appId}/transfer {toEmail}
    S->>S: Production app of the caller, receiver active and with room
    S->>W: Read the business (wallet account and contact email)
    S->>E: Six digit code to the wallet account, else the contact email
    S-->>D: 201 transfer PENDING (code not shown)
    E-->>O: Code, business, merchant number, who asked
    O->>D: Shares the code
    D->>S: POST /api/v1/transfers/{id}/confirm {otp}
    alt Wrong code
        S-->>D: 400 OTP_INVALID with attemptsLeft (5 close the request)
    else Right code in time
        S->>S: Share the business with the receiver
        S->>S: Revoke every key of the app
        S->>S: Move the app to the receiver
        S->>W: Push the app settings
        S->>E: Notices to both accounts
        S-->>D: 200 transfer COMPLETED
        R->>S: Create a new key for the app
    end
```

A claim by merchant number is the same, except that no app moves: the code confirms that the account may use the business.

### A Merchant Calls the Public API

```mermaid
sequenceDiagram
    autonumber
    participant C as Merchant Server
    participant S as Developer Service
    participant W as Wallet Service

    C->>S: POST /v1/live/payments with key and secret
    S->>S: Check the path, hash the secret and compare
    alt Unknown key, wrong secret, revoked or expired
        S-->>C: 401 INVALID_API_KEY
    else Sandbox key on the live path
        S-->>C: 403 ENVIRONMENT_MISMATCH
    else Over the limit
        S-->>C: 429 RATE_LIMITED with Retry-After
    else Accepted
        S->>W: Forward with internal key and app context headers
        W-->>S: Result
        S-->>C: Result with X-RateLimit-Remaining
    end
    Note over S,C: Wallet unreachable gives 503. Wallet slow gives 504, so repeat with the same Idempotency-Key
```

The client's key and secret are never forwarded to the wallet.

<br/>

## API Reference

All endpoints are prefixed with the service's base URL (`http://localhost:8091` locally).

![Public](https://img.shields.io/badge/-Public-4CAF50?style=flat-square) no token needed &nbsp;&nbsp;
![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) valid Bearer token required &nbsp;&nbsp;
![Key](https://img.shields.io/badge/-API%20Key-FB8C00?style=flat-square) API key and secret required &nbsp;&nbsp;
![Internal](https://img.shields.io/badge/-Internal-2196F3?style=flat-square) `X-API-Key` header required, no user token

Every response uses the same envelope, and every response carries an `X-Request-Id` header:

```json
{ "success": true, "message": "Account retrieved", "data": { }, "timestamp": "2026-10-16T09:30:00.123" }
```

**Auth** — `/api/v1/auth`

| Method | Endpoint | Access | Description |
|---|---|---|---|
| POST | `/api/v1/auth/signup` | ![Public](https://img.shields.io/badge/-Public-4CAF50?style=flat-square) | Create an account (no token, sign in next) |
| POST | `/api/v1/auth/login` | ![Public](https://img.shields.io/badge/-Public-4CAF50?style=flat-square) | Email and password sign in |
| POST | `/api/v1/auth/verify-email` | ![Public](https://img.shields.io/badge/-Public-4CAF50?style=flat-square) | Confirm an email with the emailed token |
| POST | `/api/v1/auth/resend-verification` | ![Public](https://img.shields.io/badge/-Public-4CAF50?style=flat-square) | Ask for a new confirmation email |
| POST | `/api/v1/auth/forgot-password` | ![Public](https://img.shields.io/badge/-Public-4CAF50?style=flat-square) | Start a password reset |
| POST | `/api/v1/auth/reset-password` | ![Public](https://img.shields.io/badge/-Public-4CAF50?style=flat-square) | Complete a password reset |
| GET | `/api/v1/auth/social/providers` | ![Public](https://img.shields.io/badge/-Public-4CAF50?style=flat-square) | Providers that are on, with their public client IDs |
| POST | `/api/v1/auth/social/google` | ![Public](https://img.shields.io/badge/-Public-4CAF50?style=flat-square) | Sign up or sign in with a Google ID token: `{ "token": "..." }` |
| POST | `/api/v1/auth/social/facebook` | ![Public](https://img.shields.io/badge/-Public-4CAF50?style=flat-square) | Sign up or sign in with a Facebook access token: `{ "token": "..." }` |
| POST | `/api/v1/auth/social/github` | ![Public](https://img.shields.io/badge/-Public-4CAF50?style=flat-square) | Sign up or sign in with a GitHub code: `{ "token": "<code>" }` |
| POST | `/api/v1/auth/social/link/confirm` | ![Public](https://img.shields.io/badge/-Public-4CAF50?style=flat-square) | Open the emailed link that joins a provider to an existing account: `{ "token": "..." }`. Signs nobody in |

**Account** — `/api/v1/me`

| Method | Endpoint | Access | Description |
|---|---|---|---|
| GET | `/api/v1/me` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | The current developer |
| PUT | `/api/v1/me` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Update profile, address and username |
| GET | `/api/v1/me/username-available?username=` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Check a username before saving |
| PUT | `/api/v1/me/profile-picture` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Upload or replace the profile picture (the body is the image) |
| DELETE | `/api/v1/me/profile-picture` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Remove the profile picture |
| PUT | `/api/v1/me/password` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Change or first set a password |
| POST | `/api/v1/me/logout` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Revoke the current token |
| POST | `/api/v1/me/logout-all` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Revoke every token on every device |
| POST | `/api/v1/me/resend-verification` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Resend the confirmation email |
| GET | `/api/v1/me/connections` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | The providers joined to this account, and which are available |
| POST | `/api/v1/me/connections/{provider}` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Join a provider to the signed in account: `{ "token": "..." }` or `{ "code": "...", "redirectUri": "..." }` |
| DELETE | `/api/v1/me/connections/{provider}` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Remove a provider, unless it is the only way to sign in |

**Businesses** — `/api/v1/businesses`

| Method | Endpoint | Access | Description |
|---|---|---|---|
| POST | `/api/v1/businesses` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Apply for a business (needs a confirmed email). Send it again with another name for the next business |
| GET | `/api/v1/businesses` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Every business of the account, with its application summary and `nextStep` |
| GET | `/api/v1/businesses/{businessId}` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | One business |
| GET, PUT | `/api/v1/businesses/{businessId}/application` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Read or save the application form |
| POST | `/api/v1/businesses/{businessId}/application/documents` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Upload a document as form data: `file` and `type` |
| GET, DELETE | `/api/v1/businesses/{businessId}/application/documents/{documentId}` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Remove a document (`/content` downloads it) |
| POST | `/api/v1/businesses/{businessId}/application/submit` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Send the application for review |
| GET | `/api/v1/businesses/{businessId}/application/timeline` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | What has happened to the application |
| GET | `/api/v1/meta/test-merchant-numbers` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Merchant numbers usable in sandbox apps |

**Apps** — `/api/v1/apps`

| Method | Endpoint | Access | Description |
|---|---|---|---|
| POST | `/api/v1/apps` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Create an app, returns its first key and secret |
| GET | `/api/v1/apps` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | List apps (`businessId`, `environment`, `status`, `page`, `size`) |
| GET | `/api/v1/apps/{appId}` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | One app |
| PUT | `/api/v1/apps/{appId}` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Change name, methods, limits or callback URL |
| POST | `/api/v1/apps/{appId}/suspend` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Suspend the app |
| POST | `/api/v1/apps/{appId}/reactivate` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Lift a suspension the developer placed |
| DELETE | `/api/v1/apps/{appId}` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Delete the app and every key it has, for good. A production app gives up its wallet link |

**Transfers** — `/api/v1/apps/{appId}/transfer` and `/api/v1/transfers`

| Method | Endpoint | Access | Description |
|---|---|---|---|
| POST | `/api/v1/apps/{appId}/transfer` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Start moving a production app to another developer account. Emails the code to the address linked to the business |
| POST | `/api/v1/transfers/claim` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Ask to use an approved business by its merchant number. Same code |
| POST | `/api/v1/transfers/{transferId}/confirm` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Confirm with the six digit code the business owner shared |
| POST | `/api/v1/transfers/{transferId}/resend` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Email a new code for an open request |
| DELETE | `/api/v1/transfers/{transferId}` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Cancel a request that is not confirmed |
| GET | `/api/v1/transfers` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Requests the account started and apps on their way to it |
| GET | `/api/v1/transfers/{transferId}` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | One request |

**API Keys** — `/api/v1/apps/{appId}/keys`

| Method | Endpoint | Access | Description |
|---|---|---|---|
| GET | `/api/v1/apps/{appId}/keys` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | List keys, without secrets |
| GET | `/api/v1/apps/{appId}/keys/{key}` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | One key with its status, dates and the last four characters of the secret. The secret itself cannot be read back, so rotate the key to get a new one |
| POST | `/api/v1/apps/{appId}/keys` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Create a key, the secret is shown once |
| POST | `/api/v1/apps/{appId}/keys/{key}/rotate` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Issue a new key, the old one keeps working for the grace period |
| DELETE | `/api/v1/apps/{appId}/keys/{key}` | ![Auth](https://img.shields.io/badge/-Auth-EF5350?style=flat-square) | Revoke a key at once |

**Public API** — `/v1`

| Method | Endpoint | Access | Description |
|---|---|---|---|
| GET, POST, PUT, PATCH, DELETE | `/v1/live/**` | ![Key](https://img.shields.io/badge/-API%20Key-FB8C00?style=flat-square) | The wallet's commercial API, production |
| GET, POST, PUT, PATCH, DELETE | `/v1/sandbox/**` | ![Key](https://img.shields.io/badge/-API%20Key-FB8C00?style=flat-square) | The same API against sandbox data |

Authenticate with `Authorization: Basic base64(key:secret)` or with the headers `X-Client-Key` and `X-Client-Secret`. A `pk_sandbox_` key works on `/v1/sandbox` only, and a `pk_live_` key on `/v1/live` only. The payment operations themselves are documented in the wallet's `COMMERCIAL_API_ENDPOINTS.md`: a path such as `POST /payments` there is `POST /v1/live/payments` here.

**Admin** — `/api/v1/admin` and `/internal/admin`

Every path below works under both prefixes. `/api/v1/admin` takes the bearer token of an `ADMIN` account; `/internal/admin` takes the internal API key.

| Method | Endpoint | Access | Description |
|---|---|---|---|
| GET | `/admin/stats` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | Counts of developers, apps and transfers |
| GET | `/admin/audit` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | The trail of every admin change, filter by actor, target or action |
| GET | `/admin/developers` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | Search accounts by email, username, name, company or developer id, filter by status, paged |
| POST | `/admin/developers` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | Create an account with a role and send an invitation |
| GET | `/admin/administrators` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | The accounts whose role is ADMIN |
| GET | `/admin/developers/{developerId}` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | One account with lockout and business details |
| PUT | `/admin/developers/{developerId}` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | Change any profile |
| DELETE | `/admin/developers/{developerId}` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | Delete an account that owns nothing |
| PUT | `/admin/developers/{developerId}/status` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | Disable or enable |
| PUT | `/admin/developers/{developerId}/role` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | Make an account DEVELOPER or ADMIN |
| PUT | `/admin/developers/{developerId}/email` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | Change the sign in address |
| POST | `/admin/developers/{developerId}/verify-email` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | Count the address as confirmed |
| POST | `/admin/developers/{developerId}/unlock` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | Clear a lockout |
| POST | `/admin/developers/{developerId}/sign-out` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | End every session |
| POST | `/admin/developers/{developerId}/password-reset` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | Email a password reset link |
| GET | `/admin/developers/{developerId}/apps` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | Apps of one account |
| GET | `/admin/businesses` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | Find any business by name, trading name or merchant number (`q`), to share one. `developerId` marks the ones that account already has |
| GET | `/admin/developers/{developerId}/businesses` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | Businesses of one account |
| POST | `/admin/developers/{developerId}/businesses/{businessId}` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | Share a business with the account |
| DELETE | `/admin/developers/{developerId}/businesses/{businessId}` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | Take a shared business back |
| GET | `/admin/apps` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | Search every app by developer, business, environment, status or name |
| GET | `/admin/apps/{appId}` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | Any app |
| PUT | `/admin/apps/{appId}` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | Change any app |
| DELETE | `/admin/apps/{appId}` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | Delete an app and its keys |
| PUT | `/admin/apps/{appId}/status` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | Suspend or reactivate (a reason is required to suspend) |
| PUT | `/admin/apps/{appId}/owner` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | Hand the app to another account |
| GET | `/admin/apps/{appId}/keys` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | Keys of an app |
| POST | `/admin/apps/{appId}/keys` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | Issue a key |
| POST | `/admin/apps/{appId}/keys/{key}/rotate` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | Rotate a key |
| DELETE | `/admin/apps/{appId}/keys/{key}` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | Revoke a key |
| DELETE | `/admin/apps/{appId}/keys` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | Revoke every key of an app |
| GET | `/admin/transfers` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | Search app transfers and business claims |
| GET | `/admin/transfers/{transferId}` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | One request |
| DELETE | `/admin/transfers/{transferId}` | ![Admin](https://img.shields.io/badge/-Admin-D32F2F?style=flat-square) | Cancel a waiting request |

`Admin` endpoints need either the bearer token of an account whose role is `ADMIN` (on `/api/v1/admin`) or the `X-API-Key` header matching `DEVELOPER_INTERNAL_API_KEY` (on `/internal/admin`). With no internal key configured, every `/internal` call returns `401`; a developer account on `/api/v1/admin` gets `403`.

### Roles and Administration

Every account has a `role`: `DEVELOPER` (the default, also for accounts that existed before roles) or `ADMIN`. The role is read from the database on each request, so a demotion applies at once.

- **First administrator.** Put the address in `DEVELOPER_ADMIN_EMAILS`. When that account signs in with a confirmed email address it becomes an `ADMIN`. Afterwards administrators grant and remove the role with `PUT /admin/developers/{developerId}/role`. An address that stays on the list is promoted again at its next sign in, so take it off the list when you demote that person.
- **Two administrators at startup.** It is on by default (`DEVELOPER_SEED_ADMINS_ENABLED=false` switches it off). Fill in the `DEVELOPER_SEED_ADMIN1_*` and `DEVELOPER_SEED_ADMIN2_*` settings. At startup the service creates both accounts, active, with a confirmed address and the given password. If any administrator already exists, or either address is already used by an account, it logs that it skipped and creates nothing, so a restart never creates them twice and never touches an existing account. A missing or invalid setting also creates nothing and is logged with the name of the setting, unless an administrator already exists, in which case it skips quietly and the settings can be left empty. Neither case stops the service from starting. Each new administrator is emailed that the account exists and is shown the sign in address; the email never holds the password, and with mail off nothing is sent and the log says so. Passwords are hashed and never logged. Remove the passwords from `.env` once the accounts exist, and change them after the first sign in. The creation is written to the audit trail as the actor `startup-seed`.
- **No lockout.** An administrator cannot change their own role, disable or delete their own account, and the last active administrator can never be demoted, disabled or deleted.
- **Safe deletes.** A developer who still has apps, or who applied for a business, cannot be deleted; disable the account instead. An app is deleted only after the wallet service has been told it is closing.
- **Audit.** Every admin change is written to the `admin_actions` collection with who did it, what, to what and when, and is searchable with `GET /admin/audit`. Calls made with the internal key are recorded as the actor `internal-key`.

Request and response examples for every endpoint, plus the full list of error codes, are in [DEVELOPER_API.md](DEVELOPER_API.md). A ready-to-import Postman collection and environment are in `postman/`.

<br/>

<img src="docs/assets/divider.svg" alt="" width="100%"/>

## Where it sits

<img src="docs/assets/services.svg" alt="The Flutter app on the left and the seven Premisave services on the right with their ports and the setting that holds each address. This service is picked out." width="100%"/>

The developer service is the front door for people who build on Premisave. Developers sign in to it with their own accounts, and merchant servers call its public `/v1` entry, which forwards to the wallet service. The Flutter app carries a **Developer portal** for the account side.

| Caller | What for | Proves who it is with |
| --- | --- | --- |
| Flutter app | Developer portal: sign in, apps, API keys | the developer's own token |
| Merchant servers | the public `/v1/live` and `/v1/sandbox` entry | an API key and secret |
| wallet-service | called by this service to do the payments | `X-API-Key` internal key |

It listens on port **8091**. The Flutter app finds it with the setting `DEVELOPER_URL`.

<img src="docs/assets/divider.svg" alt="" width="100%"/>

## A request, step by step

<img src="docs/assets/flow.svg" alt="The request the Flutter app makes, step by step, and who answers each step." width="100%"/>

A developer is not a Premisave user. The key and secret are created here and shown once, and every merchant call enters here first, so the wallet is never exposed.

<img src="docs/assets/divider.svg" alt="" width="100%"/>

## Connected to the Flutter app

<img src="docs/assets/connect.svg" alt="A screen asks a provider, which asks the repository, which uses the API client to call this service." width="100%"/>

The Flutter app's **Developer portal** uses this service. It is on the Home screen for everyone signed in, because anyone may become a developer.

The code is in [`premisave_flutter_frontend`](https://github.com/peacemakerbill/premisave_flutter_frontend): the repository class is `lib/src/data/repositories/developer_repository.dart`, the providers are in `lib/src/state`, and every call below goes through one client built for this service.

### What the app does with it

| Screen | What it does | Calls |
| --- | --- | --- |
| Sign in and sign up | A developer account, separate from the person account | `POST /api/v1/auth/login`, `POST /api/v1/auth/signup`, `POST /api/v1/auth/forgot-password`, `GET /api/v1/me`, `POST /api/v1/me/logout` |
| Apps | List, create, suspend, reactivate and delete apps | `GET /api/v1/apps`, `POST /api/v1/apps`, `DELETE /api/v1/apps/{id}`, `POST /api/v1/apps/{id}/suspend`, `POST /api/v1/apps/{id}/reactivate` |
| API keys | List, open, create, rotate and revoke keys. A key and its secret are shown once, and only the last four characters are kept | `GET /api/v1/apps/{id}/keys`, `GET /api/v1/apps/{id}/keys/{key}`, `POST /api/v1/apps/{id}/keys`, `POST /api/v1/apps/{id}/keys/{key}/rotate`, `DELETE /api/v1/apps/{id}/keys/{key}` |

- Answers use the `{ success, message, data, timestamp }` envelope.
- The token is kept in secure storage under `ps_developer_token`, apart from the person sign in. There is no refresh: when it expires the portal asks for the password again.
- The portal copies a key and its secret with a button and never shows the secret again, because the service only keeps a hash.

### Settings

In the Flutter app, in `config/env/*.json` or passed with `--dart-define`:

| Key | Default | Meaning |
| --- | --- | --- |
| `DEVELOPER_URL` | `http://localhost:8091`, or `http://10.0.2.2:8091` on the Android emulator | Where this service lives, with no trailing slash |

On a real phone `localhost` is the phone itself, so use the computer's address on the network. Flutter reads these values only at launch: stop the app and run it again after a change.

In this service's `.env`:

| Variable | Why the app cares |
| --- | --- |
| `DEVELOPER_JWT_SECRET` | Signs the developer tokens. Not the auth-service secret |
| `DEVELOPER_PORTAL_ORIGINS` | Browser origins that may call the portal endpoints |
| `API_KEY_PEPPER` | Hashes the API keys |
| `WALLET_SERVICE_URL` | Where payments are forwarded |

### Showing and hiding the portal

A Premisave administrator can switch the whole developer portal off from the app: **Admin, Settings, Services, Developer portal**. Off means the sign in page, the dashboard and every endpoint are unreachable. The app hides the entry points and sends anyone who opens a developer link back to the start. On is the default, so nothing changes until someone flips it.

| What | Behaviour while the portal is off |
| --- | --- |
| `/api/v1/**`, the portal API, including sign in, sign up, social sign in, password reset and every admin call | `503 PORTAL_DISABLED` with the message "The developer portal is switched off for now. Please try again later." The check runs before the sign in check, so nobody can tell whether a token is good |
| `/v1/**`, the payments API businesses call with an API key | The same `503 PORTAL_DISABLED`. Businesses using the API are refused until it is switched on again |
| `/platform/v1/**`, the status call and the switch | Still answer. They are how it is switched back on |
| `/internal/**`, the wallet's service to service calls | Still answer with the internal key. They are not part of the portal anyone can reach |

Accounts, apps and keys are kept. Nothing is deleted, and everything works again the moment the switch is turned on.

| Call | Who | Notes |
| --- | --- | --- |
| `GET /platform/v1/developer-portal` | Anyone | `{ "enabled": true }`. The app asks it when it opens and every two minutes, to decide whether to show the portal |
| `GET /platform/v1/settings` | A Premisave administrator | The switch in the same shape the other services list their settings |
| `PUT /platform/v1/settings/feature.developer-portal` | A Premisave administrator | Body `{ "value": "false" }` or `"true"` |
| `DELETE /platform/v1/settings/feature.developer-portal` | A Premisave administrator | Goes back to `DEVELOPER_PORTAL_ENABLED` from `.env` |

The administrator calls carry the **Premisave** sign in token (not a developer token), which this service verifies with `JWT_SECRET`, the same secret as the auth and wallet services. Only the roles in `PLATFORM_ADMIN_ROLES` (default `ADMIN`) may use them. Without `JWT_SECRET` nobody can switch the portal from the app, and the answer says so. The saved value lives in the `runtime_settings` collection and is read at most every five seconds, so every running copy of the service follows a change within moments. If the database does not answer, the last known value stays.

### Signing and tokens

This service does **not** accept the auth-service token. A developer has an account here, signs in with `POST /api/v1/auth/login` and gets a token signed with `DEVELOPER_JWT_SECRET`. The app keeps it in secure storage under `ps_developer_token`, apart from the person sign in, sends it only to this service, and has no refresh: an expired token means signing in again.

### Browser rules (CORS)

A phone or desktop build is not stopped by CORS. A browser is, so for the web build this service must allow the address the app is served from, which is `http://localhost:3000` in development.

| Setting | Default | What to do |
| --- | --- | --- |
| `DEVELOPER_PORTAL_ORIGINS` | empty, nothing is allowed | **Set it for the web build.** Use `DEVELOPER_PORTAL_ORIGINS=http://localhost:3000`, or a comma separated list of every origin the portal is served from. |

### Run it together

Each command is run in its own terminal. Start the services this one needs first.

```bash
# 1. premisave-wallet-service
cd ~/MyProjects/premisave/premisave-wallet-service && ./mvnw spring-boot:run

# 2. this service
cd ~/MyProjects/premisave/premisave-developer-service && ./mvnw spring-boot:run

# 3. the app, on the port the backends allow for browsers
cd ~/MyProjects/premisave/premisave_flutter_frontend
flutter run -d chrome --web-port=3000 --dart-define-from-file=config/env/dev.local.json
```

Leave `DEVELOPER_URL` empty in the app's file and it finds this service on `localhost:8091`. The same walk through for every service is in [the app's docs](https://github.com/peacemakerbill/premisave_flutter_frontend/blob/main/docs/SERVICES.md).

### If it does not connect

| You see | Likely cause | Do this |
| --- | --- | --- |
| Works on a phone, blocked in Chrome | `DEVELOPER_PORTAL_ORIGINS` is empty | Set it to `http://localhost:3000` and restart the service |
| The portal asks for the password again | The developer token expired | Sign in again. It has no refresh |
| Sign in fails with a good password | The email is not confirmed yet | Confirm the email first, from the link the service sent |
| "Could not reach the server" | The service is not running, or `DEVELOPER_URL` points elsewhere | Start it, or set `DEVELOPER_URL` and restart the app |

<img src="docs/assets/divider.svg" alt="" width="100%"/>

## Getting Started

### Prerequisites

- Java 21+
- Maven 3.9+
- MongoDB running locally (or reachable through the URI you configure)
- The wallet service running, for anything that creates a business, creates a production app or calls `/v1`
- A Gmail account (or any SMTP service) for outbound email. Optional
- OAuth credentials for whichever social providers you want to enable. Optional

### Installation

```bash
cd premisave-developer-service
cp .env.example .env
```

Fill in `.env` (see [Environment Variables](#environment-variables)), then run:

```bash
mvn spring-boot:run
```

The service starts on `http://localhost:8091` by default. It refuses to start without `DEVELOPER_JWT_SECRET` and `API_KEY_PEPPER`. Without `INTERNAL_API_KEY` it starts, but every call that needs the wallet fails.

The service reads a file named `.env` from the folder it is started in (`spring.config.import` in `application.yml`), so start it from the project folder, which is where IntelliJ starts it too. Real environment variables win over the file. Keep the file in plain `KEY=value` lines with no quotes. `.env` holds secrets, so it must stay in `.gitignore` (the one in this repository already lists it, and keeps `.env.example` tracked).

You can also skip the file and export the variables instead:

```bash
export DEVELOPER_JWT_SECRET=...      # at least 32 characters
export API_KEY_PEPPER=...            # at least 16 characters
export INTERNAL_API_KEY=...          # same value as the wallet's INTERNAL_API_KEY
export WALLET_SERVICE_URL=http://localhost:8084
mvn spring-boot:run
```

### Generating Secrets

`DEVELOPER_JWT_SECRET` (at least 32 characters), `API_KEY_PEPPER` (at least 16) and `DEVELOPER_INTERNAL_API_KEY` should be random. Make each one with:

```bash
openssl rand -base64 32
```

Run it once per secret and paste the output after the `=` in `.env`. Use a different value for each, and do not reuse them across environments. Changing `API_KEY_PEPPER` later invalidates every API key, and changing `DEVELOPER_JWT_SECRET` signs everyone out.

<br/>

## Environment Variables

All settings live in `.env.example` and `src/main/resources/application.yml`.

| Variable | Purpose |
|---|---|
| `SERVER_PORT` | HTTP port, default `8091` |
| `MONGODB_URI` | MongoDB connection string, default `mongodb://localhost:27017/premisave_developers`. Use a database separate from the wallet's |
| `DEVELOPER_JWT_SECRET` | Signs portal tokens. Required, at least 32 characters |
| `API_KEY_PEPPER` | Keys the hash of every API secret and every email link. Required, at least 16 characters |
| `WALLET_SERVICE_URL` | Where the wallet service runs, default `http://localhost:8084` |
| `INTERNAL_API_KEY` | The wallet's internal key. Must equal the wallet's `INTERNAL_API_KEY` |
| `WALLET_SIGNING_SECRET` | Only when the wallet has request signing on. Must be one of its `commercial.signing.secrets` |
| `DEVELOPER_MAX_BUSINESSES` | How many businesses one account may apply for, default `10` |
| `DEVELOPER_INTERNAL_API_KEY` | Guards `/internal/admin`. Empty means those endpoints refuse every call |
| `DEVELOPER_ADMIN_EMAILS` | Comma separated addresses that become administrators when they sign in with a confirmed email. Empty creates none this way |
| `DEVELOPER_SEED_ADMINS_ENABLED` | Creates two administrators at startup from the settings below when none exists. Default `true`; `false` switches it off. See [Roles and Administration](#roles-and-administration) |
| `DEVELOPER_SEED_ADMIN1_EMAIL`, `_FIRST_NAME`, `_LAST_NAME`, `_PASSWORD` | The first administrator to create |
| `DEVELOPER_SEED_ADMIN2_EMAIL`, `_FIRST_NAME`, `_LAST_NAME`, `_PASSWORD` | The second administrator to create |
| `DEVELOPER_PORTAL_ORIGINS` | Browser origins allowed to call `/api/v1` and `/platform`, comma separated. `/v1` is never opened to browsers |
| `DEVELOPER_PORTAL_ENABLED` | Whether the developer portal is on, default `true`. An administrator can override it from the app until they reset it. See [Showing and hiding the portal](#showing-and-hiding-the-portal) |
| `JWT_SECRET` | The Premisave sign in secret, the same value as the auth and wallet services. Lets an administrator in the Premisave app switch the portal on and off. Empty means nobody can |
| `PLATFORM_ADMIN_ROLES` | Premisave roles that may switch the portal, comma separated, default `ADMIN` |
| `DEVELOPER_PORTAL_URL` | Where the portal runs, default `http://localhost:3000/developers`. Emails link to `/verify-email?token=` and `/reset-password?token=` under it, so for the Premisave app use the app address plus `/developers`. A production host must serve `index.html` for those paths |
| `DEVELOPER_MAIL_FROM` | Sender address on every email |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` | The SMTP server. Host defaults to `smtp.gmail.com` and port to `587`. An empty `MAIL_USERNAME` means no email is sent. See [Email Setup](#email-setup) |
| `MAIL_SMTP_AUTH`, `MAIL_SMTP_STARTTLS_ENABLE` | Both default to `true`, which is right for Gmail and most providers |
| `DEVELOPER_MAIL_NOTIFY_SIGN_IN` | Email the owner on every sign in, default `true` |
| `DEVELOPER_MAIL_LOG_LINKS` | Development only: write confirmation and reset links to the log when no mail server is set |
| `DEVELOPER_MAIL_STARTUP_CHECK` | Check the mail settings at every start and log the result, default `false`. See [Email Setup](#email-setup) |
| `DEVELOPER_MAIL_STARTUP_CHECK_SEND_TO` | With the check on, also send one test email to this address at every start. Empty means none |
| `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET` | Where profile pictures are stored, from the Cloudinary dashboard. With any of them empty, profile pictures are off and the rest of the service works. See [Profile Pictures](#profile-pictures) |
| `CLOUDINARY_FOLDER`, `CLOUDINARY_MAX_BYTES` | Folder for the pictures (default `premisave/developers`) and the largest picture accepted (default 5 MB, never more than 10 MB) |
| `GOOGLE_CLIENT_ID` | Google sign in. Only the client ID is needed, because Google ID tokens are checked against Google and this ID |
| `GOOGLE_CLIENT_SECRET` | Only for sign in from the Linux and Windows apps. They cannot get a Google ID token, so they send a one-time code and this service trades it, which needs the secret of the same OAuth client |
| `SUPPORT_EMAIL` | Support address printed in the footer of every email, default `thepeacemakerske@gmail.com`. The same setting the auth service uses |
| `FACEBOOK_CLIENT_ID`, `FACEBOOK_CLIENT_SECRET` | Facebook sign in. Both are needed, to ask Facebook which app a token was issued to |
| `GITHUB_CLIENT_ID`, `GITHUB_CLIENT_SECRET` | GitHub sign in. Both are needed, to trade the one-time code for an access token |

Further tuning is in `application.yml` under `developer.*`: token lifetime (`developer.jwt.access-ttl-minutes`, 60), key rotation grace (`developer.keys.rotation-grace-hours`, 24), rate limit (`developer.proxy.rate-limit-per-minute`, 600), apps per environment (10), keys per app (5), lockout (5 failures, 15 minutes), password length (10), link lifetimes (24 hours and 60 minutes) and the app sync interval (30 seconds).

<br/>

## Profile Pictures

A signed-in developer can set a profile picture. It is stored in Cloudinary, and the account shows its address as `profilePictureUrl`.

1. Create a Cloudinary account and copy the cloud name, API key and API secret from its dashboard.
2. Put them in `.env`:
   ```properties
   CLOUDINARY_CLOUD_NAME=
   CLOUDINARY_API_KEY=
   CLOUDINARY_API_SECRET=
   ```
3. Restart the service.

Things to know:

- **Upload:** `PUT /api/v1/me/profile-picture` with the image file itself as the request body and a matching `Content-Type` (`image/jpeg`, `image/png` or `image/webp`). It is not form data. In a browser: `fetch(url, { method: 'PUT', headers: { Authorization: 'Bearer ...', 'Content-Type': file.type }, body: file })`.
- **Checks:** the file is judged by its first bytes, not by its name or the type the caller claims, and must be a JPEG, PNG or WebP of at most 5 MB. Anything else is `400 VALIDATION_FAILED`, a larger file is `413 PAYLOAD_TOO_LARGE`.
- **Replacing:** each developer has one picture, stored as `premisave/developers/<developerId>`. A new upload overwrites it, so nothing is left behind, and the old address stops being served. Cloudinary keeps the picture within 1024 by 1024 pixels.
- **Removing:** `DELETE /api/v1/me/profile-picture` deletes it from Cloudinary and clears it from the account. It is safe to repeat.
- **Secret:** the API secret stays in this service. Uploads are signed here and sent to Cloudinary from the server, and the secret is never printed in logs or returned.
- **Not set up:** with the cloud name, key or secret empty, the two endpoints answer `503 UPSTREAM_UNAVAILABLE` and nothing else is affected. The same code is returned when Cloudinary cannot be reached.
- **Why not form data:** the public API proxy reads raw request bodies, and turning on Spring's form upload handling would consume them before the proxy sees them.

<br/>

## Email Setup

Email is optional and off until a mail username is set. With no `MAIL_USERNAME`, no email is sent, a warning is logged, and every endpoint still answers normally.

**Gmail**

1. Turn on 2-step verification for the Google account.
2. Create an App Password at <https://myaccount.google.com/apppasswords>. It has 16 characters. Your normal account password will not work.
3. Put these in `.env`:
   ```properties
   DEVELOPER_MAIL_FROM=you@gmail.com
   MAIL_HOST=smtp.gmail.com
   MAIL_PORT=587
   MAIL_USERNAME=you@gmail.com
   MAIL_PASSWORD=your16characterapppassword
   MAIL_SMTP_AUTH=true
   MAIL_SMTP_STARTTLS_ENABLE=true
   MAIL_SMTP_STARTTLS_REQUIRED=true
   ```
4. Restart the service and sign up. The confirmation email should arrive within seconds.

Things to know:

- `MAIL_HOST` is the server name, never an email address. It defaults to `smtp.gmail.com`, so for Gmail you can leave it out.
- A password pasted as `' yyyy nnnn bbbb kkkk'` still works: the service removes one pair of matching quotes and the spaces of a Google App Password before it logs in (and says so in the log, without showing the password). Any other password is used exactly as written. Plain `yyyynnnnbbbbkkkk` is still the clean form.
- The capital-letter `MAIL_*` names are the same style as the wallet service, and they work in `.env` and as real environment variables. The old `SPRING_MAIL_*` names are not read: if `.env` still has them, the startup check tells you to rename them.
- With no `MAIL_USERNAME`, mail is off. Spring itself switches mail on for any host value, and the Gmail default always gives it one, so the service decides: mail is on only when both a host and a username are set.
- Gmail sends as the signed-in account whatever `From` says, so keep `DEVELOPER_MAIL_FROM` equal to the username.
- A personal Gmail account allows about 500 messages a day. That is enough for development but not for a launch. Use a transactional email service (any SMTP provider) in production.
- For local work without a mail server, `DEVELOPER_MAIL_LOG_LINKS=true` writes the confirmation and reset links to the log. Links are credentials, so never use it in production.

**Check mail at startup**

Set `DEVELOPER_MAIL_STARTUP_CHECK=true` in `.env` and the service checks its mail settings every time it starts, a moment after it is ready, and writes the result to the log. Look for lines beginning `Mail check:`:

| Log line | Meaning |
|---|---|
| `mail is OFF. No mail username (or host) is set` | Mail is not configured. The same line then says why: no `.env` file in the folder the service started from (with the full path it looked in), no `MAIL_USERNAME` line, a line starting with `#`, or an empty value. Fix `.env` and restart |
| `mail is ON. Server smtp.gmail.com:587, user ..., password 16 characters` | Mail is configured. The password is never printed, only its length |
| `the mail server accepted the login` | The username and App Password are right |
| `the mail server did not accept the login` | Wrong username or password. For Gmail use the 16 character App Password |
| `test email sent to ...` | A test email was sent, designed like the other emails. Check the inbox and the spam folder |

To get a test email at every start, also set `DEVELOPER_MAIL_STARTUP_CHECK_SEND_TO=you@example.com`. Clear it, or set the check to `false`, once mail works, or every start sends a message. The check runs in the background, so a slow mail server never delays startup, and nothing it finds stops the service from starting. Mail server connections also time out after 10 seconds. To run the same check as a test instead, see [Testing](#testing).

**The emails**

| Email | When |
|---|---|
| Confirm your Premisave developer account | Sign up, and every resend |
| Welcome to Premisave | The moment the address becomes confirmed |
| New sign in to your account | Every successful sign in except the one that creates the account. Turn off with `DEVELOPER_MAIL_NOTIFY_SIGN_IN=false` |
| Reset your password | A forgot-password request for an active account |
| Link Facebook to your Premisave developer account | A provider that does not vouch for its address (Facebook) signs in with an address that already has an account |
| Your password was changed | After a password change or reset |

The emails are HTML files in `src/main/resources/email/` (`layout.html` is the frame, the others are the bodies), with `{{placeholders}}` and HTML-escaped values. They share the look of the auth service emails: an indigo header with the skyline, an amber accent, a rounded detail card, callouts, a primary button, a footer with the support address and a dark mode. Previews of all eleven are in `email-previews/`, so open them in a browser to see them. Behind a reverse proxy, set `server.forward-headers-strategy=native` so the sign-in notice shows the caller's address instead of the proxy's. More in [DEVELOPER_API.md](DEVELOPER_API.md) section 1.11.

<br/>

## Social Sign In Setup

Each provider has its own endpoint that takes a JSON body with the token, so the browser (or the test page) does the provider login and this service only checks the result:

| Provider | Endpoint | Body | What the browser gets |
|---|---|---|---|
| Google | `POST /api/v1/auth/social/google` | `{ "token": "<ID token>" }` | An ID token from Google Identity Services |
| Facebook | `POST /api/v1/auth/social/facebook` | `{ "token": "<access token>" }` | A user access token from the Facebook SDK |
| GitHub | `POST /api/v1/auth/social/github` | `{ "token": "<code>" }` | A one-time code from the GitHub redirect |

GitHub differs because a browser cannot get an access token without the client secret. The browser gets a one-time code and this service trades it. The secrets never reach the browser, and no provider access token is stored.

A provider is on when it has what it needs: Google needs the client ID, Facebook and GitHub need the client ID and the secret. The client IDs are public, and `GET /api/v1/auth/social/providers` returns them so a portal needs no ID of its own. There is no redirect allow list to configure. The portal's origin only has to be in `DEVELOPER_PORTAL_ORIGINS` so the browser may call these endpoints.

| Provider | Create the app in | Scopes requested | `.env` values |
|---|---|---|---|
| Google | Google Cloud console, APIs and Services, Credentials, OAuth client ID of type **Web application** | `openid email profile` | `GOOGLE_CLIENT_ID` |
| Facebook | Meta for Developers, an app with the Facebook Login use case | `email,public_profile` | `FACEBOOK_CLIENT_ID`, `FACEBOOK_CLIENT_SECRET` |
| GitHub | GitHub, Settings, Developer settings, OAuth Apps | `read:user user:email` | `GITHUB_CLIENT_ID`, `GITHUB_CLIENT_SECRET` |

Notes per provider:

- **Google.** Add the portal origin, for example `http://localhost:3000`, under **Authorized JavaScript origins**. No redirect address is needed for the browser sign in. The Linux and Windows apps are the exception: they open the browser, get a code on a local port and send it here, so also list `http://localhost:3000/auth.html` (the same address the app uses for GitHub) under **Authorized redirect URIs** and set `GOOGLE_CLIENT_SECRET`. For Facebook add the same address under Valid OAuth Redirect URIs. The service accepts an ID token only when Google says it was issued to `GOOGLE_CLIENT_ID`. While the consent screen is in Testing, add the accounts you sign in with under Test users.
- **Facebook.** Add the `email` permission to the Login use case, or tokens carry no email and sign in fails with `OAUTH_EMAIL_REQUIRED`. While the app is in Development mode, only accounts with a role on the app can sign in. Facebook never counts as vouching for an address, so a Facebook email that matches an existing account is not joined on Facebook's word. The answer is `409 ACCOUNT_EXISTS` with `next` set to `CONFIRM_LINK`, and a link goes to that address. Opening it joins Facebook to the account, and the next Facebook sign in goes straight in. With no mail server configured the plain message is given and nothing is sent. A first Facebook sign in creates the account as `PENDING`, sends the confirmation link and answers `403 ACCOUNT_PENDING` with no session; the developer signs in with Facebook again after opening the link. The service asks Facebook's `debug_token` endpoint whether the token is valid and was issued to this app, so a token from another app is refused. The default endpoints pin Graph API `v21.0`. Check it against Facebook's current version and override `developer.oauth.facebook.verify-url` and `user-info-url` if needed.
- **GitHub.** Set the Authorization callback URL to the page that receives the code, for example `http://localhost:3000/social-login-test.html`. Start the login with that same address as `redirect_uri`. The body sent to this service holds only the code. Only verified addresses from the account's email list are used, with the primary one preferred.

The check for a working setup is `GET /api/v1/auth/social/providers`, which lists the providers that are on. The full flow, matching rules and error codes are in [DEVELOPER_API.md](DEVELOPER_API.md) section 1.9.

### Trying It in a Browser

The `oauth-test` folder holds a single page, `social-login-test.html`, that gets the token from each provider in the browser and sends it to the matching endpoint, so you can test Google, Facebook and GitHub sign up and sign in without building the portal first. It needs no client ID or secret of its own: it asks `GET /api/v1/auth/social/providers` which providers are on and which public client IDs to use, and enables only those buttons.

1. Add the page's origin to `.env`, together with the provider values from the previous section, then restart the service:

```properties
DEVELOPER_PORTAL_ORIGINS=http://localhost:3000
```

2. In the provider consoles, add `http://localhost:3000` as an Authorized JavaScript origin for Google, and register `http://localhost:3000/social-login-test.html` as the Authorization callback URL for GitHub. It must match character for character. Facebook needs nothing extra beyond a development-mode app and an admin or tester account.
3. Serve the folder and open the page. Opening the file directly does not work, because the providers need a real origin:

```bash
cd oauth-test
python3 -m http.server 3000
```

Then open `http://localhost:3000/social-login-test.html`.

The page has two modes. **Sign in to Premisave** runs the flow to the end, shows the access token and the developer that came back, and lets you call `GET /api/v1/me` and `POST /api/v1/me/logout`. **Get the token only** stops when the provider returns, and shows the token with a ready request body, so you can send it from Postman (the collection has one request per provider, using the variables `google_id_token`, `facebook_access_token` and `github_code`). Provider tokens expire quickly, and a GitHub code works once. If the browser blocks the Facebook login popup on an http page, create a user token in the Graph API Explorer with the email permission and paste it into the page.

Run the first sign in with a new email to see the account created, then run it again to see the same account signed in. Check `newAccount` and `status` in the result.

<br/>

## Testing

```bash
mvn clean test
```

The tests use fakes for the repositories and a local HTTP server standing in for the wallet, so they need no database and no network. `MailIsAsynchronousTest` holds the mail server shut and checks that sign up, sign in, a reset request and a new confirmation link still answer at once, and that the email goes out when the server opens. This code base was compiled and its tests run only with `javac` against stubs, never with Maven or a real MongoDB, SMTP server, wallet or provider. Run this first on your machine.

To check that email is really switched on in your setup, run the mail check. It starts the application, reads your `.env`, and reports whether the mail host was picked up and whether the mail server accepts the login. It sends nothing unless you add an address, and it is skipped in a normal build:

```bash
mvn test -Dtest=MailConfigurationCheckTest -Dmail.check=true
mvn test -Dtest=MailConfigurationCheckTest -Dmail.check=true -Dmail.check.send-to=you@example.com
```

In IntelliJ, run `MailConfigurationCheckTest` with the VM option `-Dmail.check=true`, from the project folder. MongoDB must be running.

For manual testing, import both files from `postman/` into Postman: the collection has 109 requests grouped as account, email and password, social sign in, businesses and onboarding, apps, transfers and sharing, API keys, the public API and the admin API (internal key and administrator sign in).

To try Google, Facebook and GitHub sign in in a browser, use the page in `oauth-test`. See [Trying It in a Browser](#trying-it-in-a-browser).

<br/>

## Project Structure

```
src/main/java/com/premisave/developer
├── PremisaveDeveloperServiceApplication.java
├── controller    # REST endpoints: Auth, Me (profile, picture), Business, Business application, OAuth, App, Key, Admin, the public /v1 entry
├── service       # Business logic: accounts, email links, OAuth, apps, API keys, proxy, profile pictures, mail check
├── repository    # Spring Data MongoDB repositories, one per collection
├── model         # Mongo documents: Developer, DeveloperApp, ApiKey, EmailToken, RevokedToken, OAuthIdentity, AdminAction, Limits
├── enums         # Statuses, environments, method types, error codes, email token types, OAuth providers
├── dto           # Request bodies, the response envelope, and small value types passed between layers
├── view          # Turns models into the maps the API returns (developer, app, key, page)
├── client        # Calls to other systems: the wallet, sign in providers, Cloudinary, SMTP, and the HTTP transports
├── security      # Password hashing, JWT, the rate limiter, the sign in, internal key and admin role interceptors
├── config        # Properties (developer.*), web and security beans, mail and picture storage wiring
├── filter        # The request id filter
├── exception     # DeveloperException and the global error handler
└── util          # Ids, hashing, JSON reading, names, usernames, profile fields, password rules, email templates, response helpers

src/main/resources
├── application.yml
└── email         # layout.html and the eleven email bodies

postman           # Collection (105 requests) and local environment
oauth-test        # A browser page for trying Google, Facebook and GitHub sign in (see Social Sign In Setup)
email-previews    # The eleven emails rendered, open in a browser
```

<br/>

## Security Highlights

- **Passwords** use PBKDF2WithHmacSHA256 from the JDK with a per-password salt. An unknown email still pays for one hash, and the answer is the same as for a wrong password.
- **Stateless JWTs that can still be revoked.** Every token has a `jti`. Signing out stores it until the token would have expired, and signing out everywhere raises the account's token version. Changing or resetting a password does the same.
- **API secrets are shown once.** Only a keyed hash (HMAC-SHA256 with the pepper) and the last characters for display are stored. Secret and internal key comparisons are constant time, and unknown keys cost one hash so timing does not reveal which keys exist.
- **Email links are single use.** A link carries 32 random bytes, only a keyed hash is stored, and redeeming deletes the row in one atomic step, so two requests cannot both succeed with one link.
- **No account enumeration by answer.** Forgot password, resend confirmation and sign in give the same answer for known and unknown emails.
- **Tokens are checked, never trusted.** A Google ID token must be issued by Google to this service's client ID. A Facebook token must be valid for this app and belong to the profile it returns. A GitHub code is traded with the secret held here. Provider replies are capped at 256 KB, redirects are not followed, calls time out after 10 seconds, and the provider's access token is used once and not stored.
- **Safe account joining.** A social sign in joins an existing account only when the provider vouches for the email, or when the owner of that mailbox opens a single use link. A joined identity is also removed from Profile only while another way to sign in remains. If that account never confirmed its address, its password is removed and its sessions end, because whoever typed that password never proved they own the mailbox.
- **Strict public path handling.** `/v1` refuses dot segments, encoded dots and slashes, backslashes, semicolons, whitespace and control characters, caps bodies at 1 MB, forwards a small allow list of headers, and never forwards the client's credentials.
- **Usernames and profile text are checked.** ASCII-only usernames defeat look-alike letters, brand names are blocked through separators, and free text refuses `<`, `>` and control characters. Values placed in emails are HTML-escaped.
- **No plaintext secrets in source control.** Configuration comes from the environment or an ignored `.env`.
- **Staff access is checked on every request.** The role is read from the database, never from the token, so a demotion applies at once. The first administrator needs a confirmed address on `DEVELOPER_ADMIN_EMAILS`, administrators cannot lock themselves out, and every admin change goes to the audit trail.
- **Consistent, human-readable errors.** Every failure returns the same JSON envelope with a code and a request id, never a stack trace.
- **Browsers only reach the portal API.** CORS is opened for `/api/v1` and only for the configured origins, never for `/v1`.
- **The wallet must not be public.** The context headers sent to the wallet are protected by the internal key and network isolation, not by the request signature. Expose only this service to the internet.

<br/>

## Running More Than One Instance

The rate limiter counts per instance, so with N instances behind a load balancer the effective limit per key is N times `developer.proxy.rate-limit-per-minute`. The app sync job (every 30 seconds) is safe to run on several instances: the wallet ignores an app version it already holds, and an app is only cleared when its version did not change during the push. If this service is down, no merchant traffic gets through, so run at least two instances in production.

<br/>

## Database Indexes

Created at startup (`spring.data.mongodb.auto-index-creation: true`):

| Collection | Index |
|---|---|
| `developers` | `email` (unique), `username` (unique, sparse), `merchantId` (unique, sparse) |
| `apps` | `developerId`, `premisaveWalletId` (unique, sparse, the one-live-app-per-wallet guarantee), `contextSyncPending` |
| `api_keys` | `appId` |
| `transfer_requests` | `requesterId`, `toDeveloperId`, TTL on `purgeAt` (finished and refused requests clean themselves up) |
| `email_tokens` | `tokenHash` (unique), `developerId`, TTL on `expiresAt` |
| `revoked_tokens` | TTL on `expiresAt`, so revoked tokens clean themselves up |
| `oauth_identities` | Keyed by `provider:subject`, index on `developerId` |
| `admin_actions` | `actorId`, `targetId`, `createdAt` (the audit trail; kept, not purged) |

If your Mongo user cannot create indexes, create these by hand. The wallet guarantee and the username rule depend on the unique ones.

**Upgrading from one business per account.** The wallet service's `merchant_profiles` collection used to have a unique index on `developerAccountId`. It has to go, or a second business for the same account fails with a duplicate key error. In the wallet's database run `db.merchant_profiles.dropIndex("developerAccountId")`. The wallet then creates `developer_business_key` (account plus a normalised name and country), which is what stops the same business being added twice. A fresh database needs nothing. Accounts that already have a business keep it, with no data change.

<br/>

## Known Gaps

- `GET /api/v1/me/username-available` needs a sign in but has no rate limit of its own. Limit it at the gateway.
- There is no per-IP rate limit on sign in, sign up, forgot password and the social sign in endpoints. Put one at the gateway. Accounts are protected by lockout and per-account link limits, not by source address.
- Event and webhook delivery to merchant URLs is not built yet. Leave the wallet's `DEVELOPER_SERVICE_URL` empty so events wait in its outbox.
- One account of each provider can be joined to a developer at a time. To change it, remove it in Profile and join the other.
- A transfer or claim code goes to one address, the wallet account on the application or else the business contact email. If the owner has lost access to it there is no other route yet: contact Premisave support.
- Staff can list and cancel waiting transfer requests, but there is no staff route to reverse a completed transfer. Hand the app back with `PUT /admin/apps/{appId}/owner` instead.
- The GitHub login runs in the portal, so the portal must make and compare its own `state` value, as the test page does. This service never sees it.
- Emails have no plain-text part and no localisation. They were checked in a Chromium-based browser only, so Outlook on desktop will show them plainer and without dark mode.
- Nothing has been run against a real MongoDB, SMTP server, provider or wallet, and Maven has not been run on this code. See [Testing](#testing).

The complete list, with reasons, is in [DEVELOPER_SERVICE_SPLIT.md](DEVELOPER_SERVICE_SPLIT.md) sections 9 and 10.

<br/>

## Roadmap

- [ ] Event and webhook delivery to merchant callback URLs
- [x] Link and unlink a sign-in provider from account settings
- [ ] Two-factor authentication
- [ ] Per-IP and per-account rate limits on the account endpoints
- [ ] Refresh tokens
- [ ] A staff portal on top of `/api/v1/admin`
- [ ] OpenAPI documentation
- [ ] Integration tests against a real MongoDB and wallet

<br/>

<!-- deploy-kit:begin -->
## Deploy

Runs the same way on Coolify (self hosted), Docker Compose, Render, Heroku, Fly.io and Railway. The step by step guide is [deploy/README.md](deploy/README.md); every setting is in [deploy/env/production.env.example](deploy/env/production.env.example). To run all Premisave services together on Coolify, use `deploy/platform` in the [premisave-ai-service](https://github.com/peacemakerbill/premisave-ai-service) repository.

```bash
docker compose up --build        # local
```
<!-- deploy-kit:end -->

## Contributing

Contributions are welcome.

1. Fork the repository
2. Create a feature branch (`git checkout -b feature/something-great`)
3. Commit your changes (`git commit -m "Add something great"`)
4. Push to your branch (`git push origin feature/something-great`)
5. Open a Pull Request

Run `mvn clean test` before opening the request.

<br/>

## License

No license has been chosen yet. Add a `LICENSE` file to the repository root to make one official.

<br/>

## Author

<div align="center">

<img src="https://wsrv.nl/?url=github.com/peacemakerbill.png&w=100&h=100&fit=cover&mask=circle&output=png" width="100" height="100" alt="peacemakerbill"/>

**Bill Graham Peacemaker**

[![GitHub](https://img.shields.io/badge/GitHub-peacemakerbill-181717?style=for-the-badge&logo=github&logoColor=white)](https://github.com/peacemakerbill)

</div>

<br/>

<img src="https://capsule-render.vercel.app/api?type=waving&color=gradient&customColorList=6,11,20&height=120&section=footer" alt="footer" width="100%"/>