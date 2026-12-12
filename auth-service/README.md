# Auth Service JWT keys

The service signs access tokens with RS256 and validates them using the matching public key. The issuer defaults to `homeassist-auth` and access tokens expire after 15 minutes. A matching RSA private/public key pair is required for application startup; missing or invalid key configuration fails startup with a configuration error.

Generate a local key pair outside the repository:

```sh
mkdir -p "$HOME/.homeassist/keys"
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:3072 -out "$HOME/.homeassist/keys/auth-private.pem"
openssl pkey -in "$HOME/.homeassist/keys/auth-private.pem" -pubout -out "$HOME/.homeassist/keys/auth-public.pem"
```

Configure file paths before running the service:

```sh
export AUTH_JWT_PRIVATE_KEY_FILE="$HOME/.homeassist/keys/auth-private.pem"
export AUTH_JWT_PUBLIC_KEY_FILE="$HOME/.homeassist/keys/auth-public.pem"
```

Alternatively, provide PEM content through `AUTH_JWT_PRIVATE_KEY` and `AUTH_JWT_PUBLIC_KEY`. Escaped `\n` sequences are accepted for multiline environment values. For local key rotation or deployment-specific locations, configure `AUTH_JWT_ISSUER` and `AUTH_JWT_ACCESS_TOKEN_LIFETIME` as needed; the default lifetime is `PT15M`.

The private key must be PKCS#8 PEM (`BEGIN PRIVATE KEY`) and the public key must be X.509 PEM (`BEGIN PUBLIC KEY`). Keep private keys outside source control, restrict access to them, and never expose them in logs or API responses.

## Provisioning and authentication

`POST /api/auth/register` and `POST /api/auth/login` are public. Technician activation at `POST /api/auth/technician/activate` requires the `X-HomeAssist-Provisioning-Key` header. Set `HOMEASSIST_TECHNICIAN_ACTIVATION_KEY` to a random value of at least 32 UTF-8 bytes; the endpoint fails closed if it is missing or too short.

For local development, generate a provisioning key with `openssl rand -hex 32` and set it as `HOMEASSIST_TECHNICIAN_ACTIVATION_KEY`. Send that value only in the activation header; use TLS and a managed secret store outside local development.

To bootstrap an administrator, optionally set both `HOMEASSIST_ADMIN_EMAIL` and `HOMEASSIST_ADMIN_PASSWORD`. The account is created only when that email is not already present; subsequent starts do not replace its password. If either variable is set, both are required.

Profile service URLs default to `http://localhost:8081` and `http://localhost:8083`. Override them with `USER_SERVICE_BASE_URL` and `TECHNICIAN_SERVICE_BASE_URL` when needed.

Auth Service uses `HOMEASSIST_AUTH_SERVICE_TOKEN` when creating a resident profile in User Service or verifying a Technician profile. Configure the same secret in User Service and Technician Service. Maintenance Service uses the separate `HOMEASSIST_MAINTENANCE_SERVICE_TOKEN` to request automatic job assignment from Technician Service; configure it in both Maintenance and Technician Services. Generate distinct high-entropy values, keep them out of source control, and use a secret manager and TLS outside local development.

## Local maintenance-flow smoke test

From the project root, run:

```sh
python3 auth-service/scripts/local_maintenance_smoke_test.py
```

The script prompts for a password without echoing it, creates a fresh timestamped resident using the normal Auth Service registration flow, logs in, creates a plumbing request through the API Gateway, and retrieves the resident's requests. It does not reset or modify existing accounts, print the password or token, or accept a non-local gateway URL. Use a password of at least 12 characters and no more than 72 UTF-8 bytes.

Run the helper's tests with:

```sh
python3 -m unittest discover -s auth-service/scripts -p 'test_*.py'
```
