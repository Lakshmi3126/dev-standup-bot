# Dev Standup Bot frontend

React + TypeScript + Vite frontend for the supplied Dev Standup Bot Spring Boot API.

## Run locally

1. Install Node.js 18 or newer.
2. Start the supplied Spring Boot backend. It defaults to `http://localhost:8082`.
3. (Optional) Copy `.env.example` to `.env`. Leave `VITE_API_BASE_URL` blank for local development; the Vite `/api` proxy forwards requests to port 8082. For a deployed frontend, set it to the backend origin.
4. From this `frontend` folder, run `npm ci` to install the exact dependencies in `package-lock.json`, then run `npm run dev`.

The frontend uses only API paths found in the supplied backend. API mapping, DTO fields, and unsupported product capabilities are documented in [docs/API_MAPPING.md](docs/API_MAPPING.md).

Sign in with an account created in the backend. The frontend calls `/api/auth/login` and uses the JWT role (`ADMIN` or `EMPLOYEE`); Spring Security enforces role permissions on API requests. An ADMIN must create/update the member with the same email as the account to establish the existing `user_account_id` link. The backend resolves that persisted link for lifecycle requests.

Task assignment pages, blocker lifecycle, and GitHub activity use live backend APIs. Analytics is calculated from live standup, blocker, and task responses. Leave management has no backend endpoint in this project, so it displays the missing capability without fabricated leave records. No mock data module is used by the frontend.

Blocker list responses now include current lifecycle state, assignment, deadline, and resolution fields directly from the database. History remains available as the audit timeline.
