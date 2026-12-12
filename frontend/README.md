# HomeAssist frontend

The React/Vite frontend sends authentication and API requests through the API Gateway. During local development, Vite proxies `/api` to `http://localhost:8080`; set `VITE_API_BASE_URL` to a gateway URL ending in `/api` when using a different environment.

## Authentication

- Sign in with `POST /api/auth/login` and register with `POST /api/auth/register`.
- Auth Service returns an access token and an `account` containing the role and principal ID. The frontend routes `RESIDENT`, `TECHNICIAN`, and `ADMIN` accounts to their corresponding placeholder workspaces.
- The access token and minimal account details are kept in tab-scoped `sessionStorage` and cleared on logout or an expired-session response. Passwords are never stored. This is a browser-only session strategy; the backend continues to enforce authorization, and it does not make tokens safe from same-origin script execution.
- Configure server-side CORS for the deployed frontend origin when it is hosted separately from the gateway. The local Vite proxy avoids cross-origin requests during development.

## Development

```sh
npm run dev
npm run lint
npm run build
```
