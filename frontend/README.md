# Dev Standup Bot frontend

React + TypeScript + Vite frontend for the supplied Dev Standup Bot Spring Boot API.

## Run locally

1. Install Node.js 18 or newer.
2. Copy `.env.example` to `.env` and set `VITE_API_BASE_URL` to the running backend URL. The supplied backend defaults to `http://localhost:8082`; the Vite proxy uses that port when the variable is blank.
3. Run `npm install` and `npm run dev`.

The frontend uses only API paths found in the supplied backend. API mapping, DTO fields, and unsupported product capabilities are documented in [docs/API_MAPPING.md](docs/API_MAPPING.md).

**Access note:** the supplied backend does not expose authentication or role-based authorization. Team Lead / Developer selection in this frontend changes presentation only and must not be treated as an access-control boundary.

The five proposed extensions have isolated, visibly labeled sample screens in `src/mock/proposedDemoData.ts`. Those records are fictional, are not persisted, and are not mixed with live team, standup, or blocker API responses.
