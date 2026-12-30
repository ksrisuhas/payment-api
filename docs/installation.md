# Run locally

Clone `https://github.com/ksrisuhas/payment-api.git`. While PR #1 is open, switch to `feature/recruiter-ready-v2`. Run commands at the repository root.

## Docker Desktop or Docker Engine with Compose

```sh
docker compose up --build -d
docker compose ps
docker compose logs api
```

The first build downloads Maven dependencies. MySQL 8.4 starts on a private Compose network and the JVM waits for a healthy database. Visit [the demo](http://127.0.0.1:8080/demo.html) once the data has loaded. If port 8080 is occupied, stop that service or change the host port in compose.yml and set PAY_PORT for the smoke script. The database uses tmpfs. Stopping the database discards the demo state.

## Windows PowerShell

```powershell
docker compose up --build -d
Start-Process http://127.0.0.1:8080/demo.html
py -3 scripts/smoke.py
.\mvnw.cmd clean verify
```

Wait for the application to start before opening the demo. The last command needs JDK 17 with JAVA_HOME set and a running Docker engine.

## Run from source

Provide an empty MySQL 8.4 database with a dedicated account authorized to apply the migrations and read and write that schema. Set DB_URL, DB_USERNAME and DB_PASSWORD in your environment. Use the names in [the example](../.env.example). Spring does not load that file automatically. For the default profile set JWT_SECRET to at least 32 random bytes encoded as Base64 using your local secret manager. Never check the value in.

Run `./mvnw spring-boot:run` or `.\mvnw.cmd spring-boot:run`. The default profile starts without fictional data. For a separate disposable schema use SPRING_PROFILES_ACTIVE=demo. A missing signing key in demo mode produces an ephemeral key that invalidates tokens at restart. The sample accounts are created only when the users table is empty.

The application exposes only health over Actuator. Request logs include a correlation ID, status and method. The transfer counter groups service calls by created, replayed and failed outcomes. Validation failures before the service are outside that counter. See Spring's HTTP timer for request latency when attaching a registry.

If startup fails, check database permissions, profile, key configuration and schema history. Never enable Flyway clean or automatic schema creation to repair an existing database.
