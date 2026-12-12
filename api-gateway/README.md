# API Gateway authentication

The gateway accepts RS256 bearer tokens issued by `homeassist-auth`. It reads only the RSA public key from `HOMEASSIST_JWT_PUBLIC_KEY_FILE`, defaulting to `~/.homeassist/keys/public.pem`. The gateway never loads a private key. `HOMEASSIST_JWT_ISSUER` defaults to `homeassist-auth`.

## Route authorization

- `POST /api/auth/register` and `POST /api/auth/login` are public.
- `ADMIN` can access the user, maintenance, and technician APIs.
- `RESIDENT` can create maintenance requests, list requests by their own `principalId`, and read or update their own User Service profile.
- Authenticated residents and technicians can read the technician directory and search by availability or skill; technicians can update only their own profile, skills, and availability.
- `TECHNICIAN` can access their own technician job routes and invoke maintenance accept/start/complete operations.
- Other matched operations are denied unless the caller is an `ADMIN`.

The gateway compares resident/technician path IDs with the token `principalId` where those IDs occur in the route. It cannot establish ownership for maintenance IDs or inspect whether a maintenance-create body belongs to the caller. The backend services independently verify the bearer token and enforce profile/request ownership against their own database records.

## Trusted identity forwarding

After token validation, the gateway replaces the incoming `Authorization` header and spoofable identity headers, then forwards:

- `X-HomeAssist-Authenticated-Subject`
- `X-HomeAssist-Principal-Id` (omitted for an unlinked admin)
- `X-HomeAssist-Role`
- `X-HomeAssist-Principal-Type`
- The validated bearer token in `Authorization` for downstream services to independently verify.

Backend services authenticate with the forwarded bearer token; they must not treat identity headers as credentials. The gateway removes the internal service credential header from incoming requests. Direct access to service ports is still authenticated by each service; production deployments should also restrict service-to-service network access.

Auth Service profile provisioning and Maintenance Service automatic assignment use separate `X-HomeAssist-Internal-Service-Token` credentials. Set `HOMEASSIST_AUTH_SERVICE_TOKEN` to the same secret in Auth, User, and Technician Services, and set a distinct `HOMEASSIST_MAINTENANCE_SERVICE_TOKEN` in Maintenance and Technician Services. These opaque credentials are scoped to profile provisioning and job assignment respectively; store them in a secret manager and use TLS between services outside local development.

Backend JWT validation uses `HOMEASSIST_JWT_PUBLIC_KEY_FILE` (default `~/.homeassist/keys/public.pem`) and `HOMEASSIST_JWT_ISSUER` (default `homeassist-auth`).

Auth Service route defaults to `http://localhost:8084`; route destinations can be overridden using `HOMEASSIST_AUTH_SERVICE_URI`, `HOMEASSIST_USER_SERVICE_URI`, `HOMEASSIST_MAINTENANCE_SERVICE_URI`, and `HOMEASSIST_TECHNICIAN_SERVICE_URI`.
