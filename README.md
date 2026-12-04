# SubHit

Know what you pay for, before it quietly adds up.

SubHit finds your recurring payments in your billing emails and puts every subscription in one calm view, with monthly and yearly totals. You connect Gmail with read-only Google sign-in, and an LLM reads your billing emails to pull out the merchant, amount, currency and billing cycle.

> **Status:** a finished portfolio project that runs locally. It is not a hosted service. Gmail's read-only scope is a restricted scope, so a public launch would need Google's OAuth verification and an annual third-party security assessment, and every user would add LLM costs.

<!-- Add screenshots here once you have them, for example:
![Dashboard](docs/screenshots/dashboard.png)
Blur any real email addresses first. -->

## What it does

- Sign up and log in (JWT).
- Connect one or more Gmail accounts through Google OAuth 2.0 with the read-only Gmail scope.
- Scan billing emails from the last year. Each scan reads up to 25 new emails per inbox.
- Extract merchant, amount, currency, billing cycle and email type (receipt, subscription start, cancellation, other) with an LLM on Groq.
- Show each subscription as Active, Lapsed or Cancelled, with monthly and yearly totals per currency.
- Animated dashboard: floating cards for the latest charges around a ring that shows each subscription's share of your monthly spend.
- Detail card per subscription with an estimated next charge and a link to the service's own cancel page.
- Disconnect an inbox at any time: access is revoked at Google and everything learned from that inbox is deleted.
- Reconnect flow when Google expires an inbox's access.

## Tech stack

| Part | Technology |
| --- | --- |
| Backend | Java, Spring Boot 3.5, Spring Security, JWT, Spring Data JPA (Hibernate), Maven |
| Database | PostgreSQL |
| Integrations | Google OAuth 2.0, Gmail API (read-only), Groq API (`gpt-oss-20b`) |
| Frontend | React 19, Vite, plain CSS (no UI or animation library) |
| Tests | JUnit |

## How it works

1. The browser (React) calls the Spring Boot REST API with a JWT.
2. The API sends the user through Google's consent screen, exchanges the code for tokens and stores one connection per Gmail address.
3. A scan searches Gmail for billing-related mail, skips emails already processed (unique constraint on connection + message id), and sends the text of each new email to Groq.
4. The parsed result is saved as one subscription per user, inbox and merchant. Email bodies are not stored.
5. Status is computed from the last charge, the billing cycle and a 5-day grace period. Weekly, quarterly and yearly plans are converted to a monthly equivalent.

Backend packages: `user`, `config`, `email`, `parsing`, `subscription`.

## Getting started

### Prerequisites

- Java 17 or newer
- Node.js 20 or newer
- PostgreSQL (create an empty database, for example `subhit`)
- A Groq API key from https://console.groq.com
- A Google Cloud OAuth client (below)

### 1. Google OAuth client

1. In Google Cloud Console, create a project and enable the **Gmail API**.
2. Configure the OAuth consent screen (External, in Testing mode) and add your own Gmail address under **Test users**.
3. Create credentials, **OAuth client ID**, application type **Web application**.
4. Add this authorized redirect URI: `http://localhost:8080/api/email/callback`
5. Copy the client ID and client secret.

While the app is in Testing mode, Google expires refresh tokens after about 7 days. SubHit shows a **Reconnect** button when that happens.

### 2. Environment variables

Copy `.env.example` and set these for the backend (in your IDE run configuration or your shell):

| Variable | Meaning |
| --- | --- |
| `DB_URL` | for example `jdbc:postgresql://localhost:5432/subhit` |
| `DB_USER` | database user |
| `DB_PASS` | database password |
| `GROQ_API_KEY` | your Groq key |
| `GOOGLE_CLIENT_ID` | from step 1 |
| `GOOGLE_CLIENT_SECRET` | from step 1 |
| `JWT_SECRET` | a random string of at least 32 characters, for example `openssl rand -base64 48` |

The frontend reads `VITE_API_URL` (see `frontend/.env.example`) and falls back to `http://localhost:8080`.

### 3. Run the backend

```bash
cd backend
./mvnw spring-boot:run
```

The API starts on http://localhost:8080 and creates the tables on first run.

### 4. Run the frontend

```bash
cd frontend
npm install
npm run dev
```

Open http://localhost:5173, sign up, connect a Gmail account that is on your test-user list, and run a scan.

### Tests

```bash
cd backend
./mvnw test
```

The full-application test needs the same environment variables as a normal run.

## Known limitations

This is a portfolio build, and these are known gaps:

- Gmail tokens are stored in plain text in the database (planned fix: AES-GCM encryption with a key from the environment).
- The OAuth `state` parameter carries the user's JWT (planned fix: a random one-time value).
- The Google redirect URI is hard-coded for localhost, and the schema relies on Hibernate `ddl-auto` instead of migrations.
- Only the latest charge per merchant is stored, so there is no spending-trend history.
- Extraction is not formally measured. One-time payments can be misread as subscriptions, and the same merchant can appear under two names.
- Scans run inside the HTTP request, 25 emails at a time, and the free Groq limits are shared by every user.
- Some errors are returned as 403 instead of 400 or 404.

## What I would do next

- A background job queue with a throttle and per-user daily caps.
- Simple rules for common merchants before calling the LLM, to cut tokens and cost.
- A charges table, so the dashboard can show trends.
- Gmail push notifications instead of manual scans.
- Google OAuth verification, a privacy policy and a delete-my-data endpoint before any public launch.

## Privacy

- Read-only Gmail access, and only billing-related mail is searched.
- Only the parsed fields are stored, not the emails.
- The text of billing emails is sent to Groq to extract those fields. Zero Data Retention is available in Groq's console and recommended.
- Gmail-derived data is not used to train models.
- Disconnecting an inbox revokes access at Google and deletes everything found in it.

## License

MIT. See [LICENSE](LICENSE).
