# medlab-platform

[![CI](https://github.com/vdprogr/medlab-platform/actions/workflows/ci.yml/badge.svg)](https://github.com/vdprogr/medlab-platform/actions/workflows/ci.yml)

Backend for a medical clinic and lab network. A Maven monorepo of Spring Boot 3.5 services on Java 21.

## Build

```bash
./mvnw -B verify
```

On Windows PowerShell use `.\mvnw.cmd`.

## Run

Build first, then start any service from its jar:

```bash
./mvnw verify
java -jar <module>/target/<module>-*.jar
```

For example, `java -jar patient-service/target/patient-service-*.jar`.

## Health check

```bash
curl localhost:<port>/actuator/health
```

Expected response: `{"status":"UP"}`

## Modules

| Module | Port | Description |
| --- | --- | --- |
| `common` | n/a | Shared library, not runnable |
| `api-gateway` | 8080 | API entry point |
| `clinic-service` | 8081 | Clinics |
| `patient-service` | 8082 | Patients |
| `scheduling-service` | 8083 | Appointment scheduling |
| `lab-integration-service` | 8084 | Laboratory integration |
| `results-service` | 8085 | Test results |
| `notification-service` | 8086 | Notifications |
| `audit-service` | 8087 | Audit log |

## CI

GitHub Actions runs `./mvnw -B verify` on pull requests to `main` and on pushes to `main`.
