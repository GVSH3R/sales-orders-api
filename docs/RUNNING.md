# Running the Sales Orders API

This guide is the source of truth for running the API on macOS, Windows, and Linux. The main path uses Docker Compose, so you do not need to install Java or PostgreSQL yourself. Java 21 is only needed if you want to run the app or the tests outside Docker.

## 1. Install the prerequisites

### macOS

1. Install [Docker Desktop](https://www.docker.com/products/docker-desktop/) for Apple Silicon or Intel and open it. Wait until it says it is running.
2. Optional, only for running tests or the app without Docker: `brew install openjdk@21`.

### Windows

1. Install [Docker Desktop](https://www.docker.com/products/docker-desktop/) with the WSL 2 backend and open it.
2. Run every command in this guide from **PowerShell**, from the project folder.
3. Optional, only for running tests or the app without Docker: install a JDK 21 (for example Temurin 21).

### Linux (Ubuntu or Debian)

1. Install Docker Engine and the Compose plugin by following the [official instructions](https://docs.docker.com/engine/install/).
2. Let your user run Docker without `sudo`, then log out and back in:

   ```bash
   sudo usermod -aG docker "$USER"
   ```

3. Optional, only for running tests or the app without Docker: install a JDK 21 (for example `sudo apt install openjdk-21-jdk`).

## 2. Create the secrets

The API will not start without these two values. Export them in **every new terminal** you use, and never commit them.

- `APP_JWT_SECRET`: signing key for tokens, at least 32 bytes.
- `DB_PASSWORD`: password for the PostgreSQL user `sales_user`.

### macOS and Linux

```bash
export APP_JWT_SECRET="$(openssl rand -base64 48)"
export DB_PASSWORD="$(openssl rand -hex 16)"
```

### Windows (PowerShell)

```powershell
$jwtBytes = New-Object byte[] 48
[System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($jwtBytes)
$env:APP_JWT_SECRET = [Convert]::ToBase64String($jwtBytes)

$dbBytes = New-Object byte[] 16
[System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($dbBytes)
$env:DB_PASSWORD = -join ($dbBytes | ForEach-Object { $_.ToString("x2") })
```

If you change `APP_JWT_SECRET`, tokens issued earlier stop working. `DB_PASSWORD` only takes effect the first time the PostgreSQL volume is created. To change it later, run `docker compose down -v` to reset the data.

## 3. Start the API and the database

The same command works on all three systems:

```bash
docker compose up --build
```

This starts PostgreSQL 17 on `localhost:5432` and the API on `http://localhost:8080`, with sample catalog items and the dev token endpoint enabled.

Check that the API is up. On Windows PowerShell use `curl.exe` (not `curl`, which is an alias for a different command):

```bash
curl http://localhost:8080/actuator/health/readiness
```

## 4. Get a token

The dev token endpoint is only enabled in Docker Compose and in tests. Request a token with any username:

```bash
curl -X POST http://localhost:8080/api/auth/token \
  -H "Content-Type: application/json" \
  -d '{"username": "dev-user"}'
```

On Windows, quoting JSON in PowerShell is error-prone. Use Postman instead: import `postman/sales-orders-api.postman_collection.json` and run **Get dev JWT**. It saves the token for the other requests.

## 5. Stop the stack

```bash
docker compose down        # stops the containers and keeps the data
docker compose down -v     # stops them and deletes the database volume
```

## Running the tests

Unit tests do not need Docker:

```bash
./gradlew test --tests "com.example.salesorders.order.SalesOrderServiceTest" --tests "com.example.salesorders.item.ItemServiceTest" --tests "com.example.salesorders.common.RequestIdFilterTest"
```

On Windows, use `.\gradlew.bat` instead of `./gradlew`.

The full suite needs Docker running, because the integration tests start PostgreSQL with Testcontainers:

```bash
./gradlew check
```

## Troubleshooting

- **Compose says `Set APP_JWT_SECRET before starting` (or `DB_PASSWORD`):** the variable is missing in the current terminal. Export it again (step 2).
- **Port `8080` or `5432` is already in use:** stop the other process, or change the host port in `docker-compose.yml`.
- **Authentication fails with the database after changing `DB_PASSWORD`:** reset the volume with `docker compose down -v`, then start again.
- **Integration tests fail with a Docker error:** make sure Docker Desktop (or the Docker daemon on Linux) is running. On Linux, check that your user is in the `docker` group.
