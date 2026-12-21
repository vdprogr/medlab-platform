# CLAUDE.md

Guidance for Claude Code when working in this repository.

## Commands

Use the Maven wrapper. Java 21 is required.
Git Bash: `./mvnw` · PowerShell: `.\mvnw.cmd`

- Build and test everything: `./mvnw verify`
- Run a single test class: `./mvnw -pl patient-service -am -Dtest=PatientServiceApplicationTest -Dsurefire.failIfNoSpecifiedTests=false test`
  - Single method: `-Dtest=Class#method`
  - `-am` also builds `common`; without it `-pl` fails unless `common` is installed in `~/.m2`
  - `-Dsurefire.failIfNoSpecifiedTests=false` stops modules without that test from failing
- Run a service: `./mvnw verify`, then `java -jar <module>/target/<module>-*.jar`
- Health check: `curl localhost:<port>/actuator/health` → `{"status":"UP"}`

## Architecture

Maven multi-module monorepo. Root `pom.xml` (packaging `pom`) inherits from `spring-boot-starter-parent` and sets Java 21.

- `common` — shared plain library (domain model, DTOs, utilities). Never a runnable app.
- Service modules — Spring Boot apps, package `com.medlab.<name>`, main class `<Name>Application`.

| Module | Port |
| --- | --- |
| api-gateway | 8080 |
| clinic-service | 8081 |
| patient-service | 8082 |
| scheduling-service | 8083 |
| lab-integration-service | 8084 |
| results-service | 8085 |
| notification-service | 8086 |
| audit-service | 8087 |

## POM rules

- All dependency and plugin versions live only in the root POM or come from the Spring Boot BOM. Never add `<version>` in child POMs.
- A new module must be added to `<modules>` in the root POM.
- If other modules depend on it, add it to root `<dependencyManagement>` with `${project.version}`.
- `spring-boot-maven-plugin` only in service modules, never in `common`.
- Each service has `application.yml` with `spring.application.name` and its port from the table above.

## Rules

- Never commit to `main`. Branches: `feature/LAB-<n>-<slug>`.
- Commit messages start with the ticket key: `LAB-1: add clinic-service module`.
- Don't add dependencies that weren't asked for.
- Don't modify other modules unless the task requires it.
- After any change run `./mvnw verify` and make sure it passes.
- Show a plan before multi-file changes.